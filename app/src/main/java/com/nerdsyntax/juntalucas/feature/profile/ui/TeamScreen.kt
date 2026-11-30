package com.nerdsyntax.juntalucas.feature.profile.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val DarkBlue = Color(0xFF0F2A4A)
private val TextGray = Color(0xFF475569)
private val TextMuted = Color(0xFF94A3B8)
private val BorderLight = Color(0xFFE2E8F0)
private val GreenSuccess = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val RedDanger = Color(0xFFB91C1C)
private val RedSoftBg = Color(0xFFFEF2F2)
private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)

data class EmployeeItem(
    val uid: String,
    val name: String,
    val email: String,
    val status: String
)

@Composable
fun EmployeesTabContent(
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onCanAddChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val ownerUid = remember { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }
    val scope = rememberCoroutineScope()

    var employees by remember { mutableStateOf<List<EmployeeItem>>(emptyList()) }
    var plan by remember { mutableStateOf("FREE") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    var employeeToToggle by remember { mutableStateOf<EmployeeItem?>(null) }
    var employeeToDelete by remember { mutableStateOf<EmployeeItem?>(null) }
    var isProcessingAction by remember { mutableStateOf(false) }

    val maxEmployees = when (plan.uppercase()) {
        "PLUS" -> 3
        "PRO" -> 10
        else -> 1
    }

    LaunchedEffect(isLoading, employees.size, maxEmployees) {
        onCanAddChange(!isLoading && employees.size < maxEmployees)
    }

    fun loadTeam() {
        if (ownerUid.isBlank()) return
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val billingDoc = db.collection("users").document(ownerUid)
                    .collection("billing").document("current").get().await()
                plan = billingDoc.getString("plan") ?: "FREE"

                val snap = db.collection("users")
                    .whereEqualTo("ownerUid", ownerUid)
                    .whereEqualTo("role", "EMPLOYEE")
                    .get().await()

                employees = snap.documents.map { doc ->
                    EmployeeItem(
                        uid = doc.id,
                        name = doc.getString("name").orEmpty().ifBlank { "Empleado" },
                        email = doc.getString("email").orEmpty(),
                        status = doc.getString("status") ?: "ACTIVE"
                    )
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Error al cargar el equipo"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadTeam() }

    if (showCreateDialog) {
        CreateEmployeeDialog(
            isCreating = isCreating,
            onDismiss = { if (!isCreating) onDismissCreateDialog() },
            onConfirm = { name, email, password ->
                scope.launch {
                    isCreating = true
                    errorMessage = null
                    val result = createEmployeeAccount(
                        context = context,
                        db = db,
                        ownerUid = ownerUid,
                        name = name,
                        email = email,
                        password = password
                    )
                    isCreating = false
                    result.onSuccess {
                        onDismissCreateDialog()
                        loadTeam()
                    }.onFailure { err ->
                        errorMessage = err.localizedMessage ?: "No se pudo crear el empleado"
                    }
                }
            }
        )
    }

    employeeToToggle?.let { emp ->
        val isDisabled = emp.status == "DISABLED"
        ToggleEmployeeStatusDialog(
            employeeName = emp.name,
            isCurrentlyDisabled = isDisabled,
            isProcessing = isProcessingAction,
            onDismiss = { if (!isProcessingAction) employeeToToggle = null },
            onConfirm = {
                val nextStatus = if (isDisabled) "ACTIVE" else "DISABLED"
                scope.launch {
                    isProcessingAction = true
                    val result = runCatching {
                        db.collection("users").document(emp.uid)
                            .update("status", nextStatus).await()
                    }
                    isProcessingAction = false
                    employeeToToggle = null
                    result.onFailure {
                        errorMessage = it.localizedMessage ?: "No se pudo actualizar el estado del empleado"
                    }
                    loadTeam()
                }
            }
        )
    }

    employeeToDelete?.let { emp ->
        DeleteEmployeeDialog(
            employeeName = emp.name,
            isProcessing = isProcessingAction,
            onDismiss = { if (!isProcessingAction) employeeToDelete = null },
            onConfirm = {
                scope.launch {
                    isProcessingAction = true
                    val result = runCatching {
                        db.collection("users").document(emp.uid).delete().await()
                    }
                    isProcessingAction = false
                    employeeToDelete = null
                    result.onFailure {
                        errorMessage = it.localizedMessage ?: "No se pudo eliminar el empleado"
                    }
                    loadTeam()
                }
            }
        )
    }

    if (isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BrandPurple)
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LightPurple,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (employees.size >= maxEmployees) {
                        "Plan $plan · Alcanzaste el límite ($maxEmployees de $maxEmployees cupos)."
                    } else {
                        "Plan $plan · ${employees.size} de $maxEmployees cupos usados"
                    },
                    color = BrandPurple,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (errorMessage != null) {
            item {
                Text(text = errorMessage.orEmpty(), color = RedDanger, fontSize = 13.sp)
            }
        }

        if (employees.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Aún no tienes empleados", color = DarkBlue, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Crea cuentas para que tu equipo venda usando tu inventario sin ver tus totales ni IA.",
                            color = TextGray,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        items(employees, key = { it.uid }) { emp ->
            val isDisabled = emp.status == "DISABLED"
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
                        Text(emp.name, color = DarkBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(emp.email, color = TextGray, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isDisabled) RedSoftBg else GreenSoftBg
                        ) {
                            Text(
                                text = if (isDisabled) "Desactivado" else "Activo",
                                color = if (isDisabled) RedDanger else GreenSuccess,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { employeeToToggle = emp }
                        ) {
                            Icon(
                                imageVector = if (isDisabled) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                                contentDescription = if (isDisabled) "Activar" else "Desactivar",
                                tint = if (isDisabled) GreenSuccess else RedDanger
                            )
                        }
                        IconButton(
                            onClick = { employeeToDelete = emp }
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Eliminar", tint = TextGray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleEmployeeStatusDialog(
    employeeName: String,
    isCurrentlyDisabled: Boolean,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isCurrentlyDisabled) "¿Activar empleado?" else "¿Desactivar empleado?",
                color = DarkBlue,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (isCurrentlyDisabled) {
                    "«$employeeName» volverá a tener acceso al Modo Empleado para registrar ventas."
                } else {
                    "«$employeeName» no podrá iniciar sesión ni registrar ventas hasta que lo vuelvas a activar."
                },
                color = TextGray,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentlyDisabled) GreenSuccess else RedDanger
                )
            ) {
                Text(
                    text = when {
                        isProcessing -> "Guardando..."
                        isCurrentlyDisabled -> "Activar"
                        else -> "Desactivar"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DeleteEmployeeDialog(
    employeeName: String,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "¿Eliminar empleado?",
                color = DarkBlue,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Se eliminará a «$employeeName» de tu equipo y perderá el acceso al negocio. Sus ventas ya registradas se conservarán.",
                color = TextGray,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
            ) {
                Text(
                    text = if (isProcessing) "Eliminando..." else "Eliminar",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun CreateEmployeeDialog(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, email: String, password: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BrandPurple,
        unfocusedBorderColor = BorderLight,
        focusedLabelColor = BrandPurple,
        unfocusedLabelColor = TextGray,
        focusedTextColor = DarkBlue,
        unfocusedTextColor = DarkBlue,
        cursorColor = BrandPurple
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Nuevo empleado", fontWeight = FontWeight.Bold, color = DarkBlue, fontSize = 19.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña (mín. 6 caracteres)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isCreating && name.isNotBlank() && email.contains("@") && password.length >= 6,
                onClick = { onConfirm(name.trim(), email.trim(), password) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DarkBlue)
            ) {
                Text(if (isCreating) "Creando..." else "Crear cuenta", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isCreating, onClick = onDismiss) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private suspend fun createEmployeeAccount(
    context: Context,
    db: FirebaseFirestore,
    ownerUid: String,
    name: String,
    email: String,
    password: String
): Result<Unit> {
    return try {
        val defaultApp = FirebaseApp.getInstance()
        val secondaryName = "EmployeeCreatorApp"
        val secondaryApp = FirebaseApp.getApps(context).firstOrNull { it.name == secondaryName }
            ?: FirebaseApp.initializeApp(context, defaultApp.options, secondaryName)

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        val authResult = secondaryAuth.createUserWithEmailAndPassword(email, password).await()
        val newUid = authResult.user?.uid ?: return Result.failure(Exception("No se obtuvo UID"))

        authResult.user?.sendEmailVerification()?.await()

        val data = hashMapOf(
            "name" to name,
            "email" to email,
            "role" to "EMPLOYEE",
            "status" to "ACTIVE",
            "ownerUid" to ownerUid
        )
        db.collection("users").document(newUid).set(data).await()
        secondaryAuth.signOut()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}