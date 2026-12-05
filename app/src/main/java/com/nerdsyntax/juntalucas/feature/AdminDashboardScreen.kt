package com.nerdsyntax.juntalucas.feature.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
private val TextMuted = Color(0xFF94A3B8)
private val BorderLight = Color(0xFFE2E8F0)
private val GreenSuccess = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val BlueAccent = Color(0xFF1D4ED8)
private val BlueSoftBg = Color(0xFFEFF6FF)
private val RedDanger = Color(0xFFB91C1C)
private val RedSoftBg = Color(0xFFFEF2F2)
private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)
private val AmberWarn = Color(0xFFB45309)
private val AmberSoftBg = Color(0xFFFFFBEB)

data class AdminUserItem(
    val uid: String,
    val name: String,
    val email: String,
    val role: String,
    val status: String,
    val plan: String
)

private enum class AdminUserFilter(val label: String) {
    ALL("Todos"),
    ACTIVE("Activos"),
    SUBSCRIBED("Suscritos"),
    DISABLED("Desactivados")
}

@Composable
fun AdminDashboardScreen(
    onLogout: () -> Unit
) {
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    val clpFormat = remember {
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CL")).apply {
            maximumFractionDigits = 0
        }
    }

    var users by remember { mutableStateOf<List<AdminUserItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isMutating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var userToDelete by remember { mutableStateOf<AdminUserItem?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminUserFilter.ALL) }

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
                        plan = (billing?.getString("plan") ?: "FREE").uppercase(Locale.ROOT)
                    )
                }
                users = loaded
                    .filter { !it.role.equals("ADMIN", ignoreCase = true) }
                    .sortedBy { it.name.lowercase(Locale.ROOT) }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Error al cargar usuarios"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadAdminData() }

    val totalUsers = users.size
    val activeCount = users.count { it.status.equals("ACTIVE", ignoreCase = true) }
    val plusCount = users.count { it.status.equals("ACTIVE", ignoreCase = true) && it.plan == "PLUS" }
    val proCount = users.count { it.status.equals("ACTIVE", ignoreCase = true) && it.plan == "PRO" }
    val subscribedCount = plusCount + proCount
    val estimatedMpRevenue = (plusCount * 9990L) + (proCount * 19990L)

    val filteredUsers = remember(users, searchQuery, selectedFilter) {
        val query = searchQuery.trim().lowercase(Locale.ROOT)
        users.filter { user ->
            val matchesFilter = when (selectedFilter) {
                AdminUserFilter.ALL -> true
                AdminUserFilter.ACTIVE -> user.status.equals("ACTIVE", ignoreCase = true)
                AdminUserFilter.SUBSCRIBED -> user.plan == "PLUS" || user.plan == "PRO"
                AdminUserFilter.DISABLED -> user.status.equals("DISABLED", ignoreCase = true)
            }
            val matchesQuery = query.isEmpty() ||
                    user.name.lowercase(Locale.ROOT).contains(query) ||
                    user.email.lowercase(Locale.ROOT).contains(query)
            matchesFilter && matchesQuery
        }
    }

    userToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isMutating) userToDelete = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = RedDanger
                )
            },
            title = {
                Text(
                    text = "Eliminar cuenta",
                    fontWeight = FontWeight.Bold,
                    color = DarkBlue
                )
            },
            text = {
                Text(
                    text = "¿Seguro que deseas eliminar a ${target.email}? Esta acción borrará su registro de acceso en Firestore.",
                    color = TextGray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = {
                        userToDelete = null
                        scope.launch {
                            isMutating = true
                            runCatching {
                                db.collection("users").document(target.uid).delete().await()
                            }.onFailure {
                                errorMessage = it.localizedMessage ?: "No se pudo eliminar la cuenta"
                            }
                            isMutating = false
                            loadAdminData()
                        }
                    }
                ) {
                    Text("Eliminar", color = RedDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = { userToDelete = null }
                ) {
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
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                        onClick = { if (!isLoading) loadAdminData() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar",
                                tint = Color.White
                            )
                        }
                    }
                    Surface(
                        onClick = onLogout,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Cerrar sesión",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (isLoading || isMutating) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = BrandPurple,
                trackColor = LightPurple
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminKpiCard(
                            modifier = Modifier.weight(1f),
                            label = "Registrados",
                            value = totalUsers.toString(),
                            subtitle = "Cuentas totales",
                            valueColor = BlueAccent,
                            bgColor = BlueSoftBg,
                            icon = Icons.Default.People
                        )
                        AdminKpiCard(
                            modifier = Modifier.weight(1f),
                            label = "Usuarios activos",
                            value = activeCount.toString(),
                            subtitle = if (totalUsers > 0) "${(activeCount * 100) / totalUsers}% habilitados" else "Sin cuentas",
                            valueColor = GreenSuccess,
                            bgColor = GreenSoftBg,
                            icon = Icons.Default.CheckCircle
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminKpiCard(
                            modifier = Modifier.weight(1f),
                            label = "Suscripciones",
                            value = subscribedCount.toString(),
                            subtitle = "$plusCount Plus · $proCount Pro",
                            valueColor = AmberWarn,
                            bgColor = AmberSoftBg,
                            icon = Icons.Default.Star
                        )
                        AdminKpiCard(
                            modifier = Modifier.weight(1f),
                            label = "Ingresos / mes",
                            value = clpFormat.format(estimatedMpRevenue),
                            subtitle = "Estimado planes",
                            valueColor = BrandPurple,
                            bgColor = LightPurple,
                            icon = Icons.Default.AttachMoney
                        )
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RedSoftBg,
                        border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = RedDanger,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { loadAdminData() }) {
                                Text("Reintentar", color = RedDanger, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cuentas registradas",
                            color = DarkBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${filteredUsers.size} de $totalUsers",
                            color = TextGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = {
                            Text("Buscar por nombre o correo...", color = TextMuted, fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = TextGray)
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedTextColor = DarkBlue,
                            unfocusedTextColor = DarkBlue,
                            focusedBorderColor = BrandPurple,
                            unfocusedBorderColor = BorderLight,
                            cursorColor = BrandPurple
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminUserFilter.entries.forEach { filter ->
                            val selected = selectedFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White,
                                    labelColor = TextGray,
                                    selectedContainerColor = DarkBlue,
                                    selectedLabelColor = Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = BorderLight,
                                    selectedBorderColor = DarkBlue
                                )
                            )
                        }
                    }
                }
            }

            if (!isLoading && filteredUsers.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No se encontraron cuentas",
                                color = DarkBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Prueba cambiando el filtro o limpiando la búsqueda.",
                                color = TextGray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            items(filteredUsers, key = { it.uid }) { user ->
                AdminUserCard(
                    user = user,
                    enabled = !isMutating,
                    onToggleStatus = {
                        val isDisabled = user.status.equals("DISABLED", ignoreCase = true)
                        val nextStatus = if (isDisabled) "ACTIVE" else "DISABLED"
                        scope.launch {
                            isMutating = true
                            runCatching {
                                db.collection("users").document(user.uid)
                                    .update("status", nextStatus)
                                    .await()
                            }.onFailure {
                                errorMessage = it.localizedMessage ?: "No se pudo actualizar el estado"
                            }
                            isMutating = false
                            loadAdminData()
                        }
                    },
                    onDeleteClick = { userToDelete = user }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AdminKpiCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    bgColor: Color,
    icon: ImageVector
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, valueColor.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = TextGray,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = valueColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                color = valueColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = TextGray.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminUserCard(
    user: AdminUserItem,
    enabled: Boolean,
    onToggleStatus: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isDisabled = user.status.equals("DISABLED", ignoreCase = true)
    val initial = user.name.firstOrNull()?.uppercaseChar()?.toString()
        ?: user.email.firstOrNull()?.uppercaseChar()?.toString()
        ?: "?"

    val roleLabel = when (user.role.uppercase(Locale.ROOT)) {
        "OWNER" -> "Dueño"
        "EMPLOYEE" -> "Empleado"
        else -> user.role
    }

    val (planColor, planBg) = when (user.plan) {
        "PRO" -> DarkBlue to Color(0xFFE2E8F0)
        "PLUS" -> BrandPurple to LightPurple
        else -> TextGray to Color(0xFFF1F5F9)
    }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isDisabled) RedSoftBg else LightPurple),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = if (isDisabled) RedDanger else BrandPurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    color = DarkBlue,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = user.email,
                    color = TextGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (isDisabled) "Desactivada" else "Activa",
                        color = if (isDisabled) RedDanger else GreenSuccess,
                        bg = if (isDisabled) RedSoftBg else GreenSoftBg
                    )
                    StatusPill(
                        text = "$roleLabel · ${user.plan}",
                        color = planColor,
                        bg = planBg
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    enabled = enabled,
                    onClick = onToggleStatus
                ) {
                    Icon(
                        imageVector = if (isDisabled) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                        contentDescription = if (isDisabled) "Activar cuenta" else "Desactivar cuenta",
                        tint = if (isDisabled) GreenSuccess else RedDanger
                    )
                }
                IconButton(
                    enabled = enabled,
                    onClick = onDeleteClick
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Eliminar cuenta",
                        tint = TextGray
                    )
                }
            }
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