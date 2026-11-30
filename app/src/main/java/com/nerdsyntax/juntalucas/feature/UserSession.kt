package com.nerdsyntax.juntalucas.feature

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

enum class UserRole { ADMIN, OWNER, EMPLOYEE }

data class UserSessionData(
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val role: UserRole = UserRole.OWNER,
    val status: String = "ACTIVE",
    val activeBusinessUid: String = ""
)

object UserSessionManager {
    var current: UserSessionData? = null
        private set

    suspend fun loadCurrentUser(): Result<UserSessionData> {
        val authUser = FirebaseAuth.getInstance().currentUser
            ?: return Result.failure(Exception("No hay sesión activa"))

        return try {
            val doc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(authUser.uid)
                .get()
                .await()

            val status = doc.getString("status") ?: "ACTIVE"
            if (status == "DISABLED") {
                FirebaseAuth.getInstance().signOut()
                current = null
                return Result.failure(Exception("Tu cuenta fue desactivada por un administrador."))
            }

            val roleStr = doc.getString("role") ?: "OWNER"
            val role = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.OWNER)
            val ownerUid = doc.getString("ownerUid")?.takeIf { it.isNotBlank() } ?: authUser.uid

            val session = UserSessionData(
                uid = authUser.uid,
                email = doc.getString("email") ?: authUser.email.orEmpty(),
                name = doc.getString("name") ?: authUser.displayName.orEmpty(),
                role = role,
                status = status,
                activeBusinessUid = if (role == UserRole.EMPLOYEE) ownerUid else authUser.uid
            )

            current = session
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun clear() {
        current = null
    }
}