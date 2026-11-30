package com.nerdsyntax.juntalucas.feature.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.NumberFormat
import java.util.Locale

private val DarkBlue = Color(0xFF0F2A4A)
private val BgGray = Color(0xFFF8FAFC)
private val TextGray = Color(0xFF475569)
private val BorderLight = Color(0xFFE2E8F0)
private val GreenSuccess = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val RedDanger = Color(0xFFB91C1C)
private val RedSoftBg = Color(0xFFFEF2F2)
private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)

data class AdminUserItem(
    val uid: String,
    val name: String,
    val email: String,
    val role: String,
    val status: String,
    val plan: String
)

@Composable
fun AdminDashboardScreen(
    onLogout: () -> Unit
) {
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    val clpFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "CL")).apply { maximumFractionDigits = 0 }
    }

    var users by remember { mutableStateOf<List<AdminUserItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var userToDelete by remember { mutableStateOf<AdminUserItem?>(null) }

    fun loadAdminData() {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val snapshot = db.collection("users").get().await()
                val loaded = snapshot.documents.map { doc ->
                    val uid = doc.id
                    val billing = runCatching {
                        db.collection("users").document(uid)
                            .collection("billing").document("current")
                            .get().await()
                    }.getOrNull()

                    AdminUserItem(
                        uid = uid,
                        name = doc.getString("name").orEmpty().ifBlank { "Sin nombre" },
                        email = doc.getString("email").orEmpty().ifBlank { uid },
                        role = doc.getString("role") ?: "OWNER",
                        status = doc.getString("status") ?: "ACTIVE",
                        plan = billing?.getString("plan") ?: "FREE"
                    )
                }
                users = loaded.filter { it.role != "ADMIN" }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Error al cargar usuarios"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadAdminData() }

    val activeCount = users.count { it.status == "ACTIVE" }
    val plusCount = users.count { it.status == "ACTIVE" && it.plan.equals("PLUS", ignoreCase = true) }
    val proCount = users.count { it.status == "ACTIVE" && it.plan.equals("PRO", ignoreCase = true) }
    val estimatedMpRevenue = (plusCount * 9990L) + (proCount * 19990L)

    if (userToDelete != null) {
        val target = userToDelete!!
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            title = { Text("Eliminar cuenta", fontWeight = FontWeight.Bold, color = DarkBlue) },
            text = { Text("¿Seguro que deseas eliminar a ${target.email}? Esta acción borrará su registro de acceso.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        userToDelete = null
                        scope.launch {
                            runCatching {
                                db.collection("users").document(target.uid).delete().await()
                            }
                            loadAdminData()
                        }
                    }
                ) {
                    Text("Eliminar", color = RedDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Cancelar", color = TextGray)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgGray)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = DarkBlue,
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PANEL ADMINISTRADOR",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "AutonomIA Control",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { loadAdminData() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar", tint = Color.White)
                        }
                    }
                    Surface(
                        onClick = onLogout,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Salir", tint = Color.White)
                        }
                    }
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandPurple)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AdminMetricCard(
                        modifier = Modifier.weight(1f),
                        label = "Usuarios activos",
                        value = "$activeCount / ${users.size}",
                        valueColor = GreenSuccess,
                        bgColor = GreenSoftBg
                    )
                    AdminMetricCard(
                        modifier = Modifier.weight(1f),
                        label = "Mercado Pago (est.)",
                        value = clpFormat.format(estimatedMpRevenue),
                        valueColor = BrandPurple,
                        bgColor = LightPurple
                    )
                }
            }

            if (errorMessage != null) {
                item {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = RedDanger,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            item {
                Text(
                    text = "Cuentas registradas (${users.size})",
                    color = DarkBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(users, key = { it.uid }) { user ->
                val isDisabled = user.status == "DISABLED"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.name,
                                color = DarkBlue,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = user.email,
                                color = TextGray,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = if (isDisabled) "Desactivada" else "Activa",
                                    color = if (isDisabled) RedDanger else GreenSuccess,
                                    bg = if (isDisabled) RedSoftBg else GreenSoftBg
                                )
                                StatusPill(
                                    text = "${user.role} · ${user.plan}",
                                    color = BrandPurple,
                                    bg = LightPurple
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    val nextStatus = if (isDisabled) "ACTIVE" else "DISABLED"
                                    scope.launch {
                                        runCatching {
                                            db.collection("users").document(user.uid)
                                                .update("status", nextStatus)
                                                .await()
                                        }
                                        loadAdminData()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isDisabled) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                                    contentDescription = if (isDisabled) "Activar" else "Desactivar",
                                    tint = if (isDisabled) GreenSuccess else RedDanger
                                )
                            }
                            IconButton(onClick = { userToDelete = user }) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Eliminar",
                                    tint = TextGray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMetricCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color,
    bgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderLight),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .background(bgColor.copy(alpha = 0.55f))
                .padding(14.dp)
        ) {
            Text(text = label, color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = value, color = valueColor, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: Color,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}