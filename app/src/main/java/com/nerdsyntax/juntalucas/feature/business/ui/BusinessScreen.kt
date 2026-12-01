package com.nerdsyntax.juntalucas.feature.business.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.nerdsyntax.juntalucas.core.format.formatClp
import com.nerdsyntax.juntalucas.feature.business.ui.product.StoredProductPhoto
import com.nerdsyntax.juntalucas.feature.movements.domain.Expense
import com.nerdsyntax.juntalucas.feature.movements.domain.SaleDates
import com.nerdsyntax.juntalucas.feature.profile.ui.EmployeesTabContent
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val DarkBlue = Color(0xFF0F2A4A)
private val HeaderGradientEnd = Color(0xFF2E1A68)
private val LightBg = Color(0xFFF8FAFC)
private val PurpleAi = Color(0xFF8B5CF6)
private val LightPurple = Color(0xFFEDE9FE)
private val GradientStart = Color(0xFF6366F1)
private val GradientEnd = Color(0xFF9333EA)
private val TextGray = Color(0xFF475569)
private val TextMuted = Color(0xFF94A3B8)
private val BorderGray = Color(0xFFE2E8F0)
private val DividerGray = Color(0xFFF1F5F9)
private val GreenText = Color(0xFF15803D)
private val GreenBg = Color(0xFFF0FDF4)
private val RedText = Color(0xFFB91C1C)
private val RedBg = Color(0xFFFEF2F2)
private val BlueText = Color(0xFF1D4ED8)
private val BlueBg = Color(0xFFEFF6FF)
private val PurpleText = Color(0xFF6D28D9)
private val PurpleBg = Color(0xFFF5F3FF)
private val SlateBg = Color(0xFFF1F5F9)

data class RegisteredExpensesUiState(
    val items: List<Expense> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val fromCache: Boolean = false
)

@Composable
fun BusinessScreen(
    state: BusinessUiState,
    onTabSelected: (BusinessTab) -> Unit = {},
    onSearchChange: (String) -> Unit = {},
    onFilterSelected: (String) -> Unit = {},
    onAddClick: () -> Unit = {},
    onEditProduct: (String) -> Unit = {},
    onDeactivateProduct: (String) -> Unit = {},
    onRetry: () -> Unit = {},
    onStartEditingBusiness: () -> Unit = {},
    onCancelEditingBusiness: () -> Unit = {},
    onSaveBusiness: () -> Unit = {},
    onBusinessNameChange: (String) -> Unit = {},
    onBusinessRubroChange: (String) -> Unit = {},
    onBusinessRegionChange: (String) -> Unit = {},
    onBusinessComunaChange: (String) -> Unit = {},
    onBusinessMetaChange: (String) -> Unit = {},
    registeredExpensesState: RegisteredExpensesUiState = RegisteredExpensesUiState(),
    onRetryRegisteredExpenses: () -> Unit = {},
    onEditRegisteredExpense: ((String) -> Unit)? = null,
    onAddRegisteredExpense: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }

    var showCreateEmployeeDialog by remember { mutableStateOf(false) }
    var canAddEmployee by remember { mutableStateOf(false) }
    var productToRestock by remember { mutableStateOf<ProductItem?>(null) }
    var isRestocking by remember { mutableStateOf(false) }

    productToRestock?.let { product ->
        QuickRestockDialog(
            product = product,
            isSaving = isRestocking,
            onDismiss = { if (!isRestocking) productToRestock = null },
            onConfirm = { delta ->
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    Toast.makeText(context, "Sesión no válida", Toast.LENGTH_SHORT).show()
                    return@QuickRestockDialog
                }
                scope.launch {
                    isRestocking = true
                    val result = addProductStock(db, uid, product.id, delta)
                    isRestocking = false
                    result.onSuccess { newStock ->
                        productToRestock = null
                        Toast.makeText(
                            context,
                            "Stock actualizado: " + newStock + " unidades",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "No se pudo actualizar el stock",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LightBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BusinessHeader(
                selectedTab = state.selectedTab,
                onTabSelected = onTabSelected,
                stockAlerts = state.stockAlerts,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onEditProduct = onEditProduct,
                onQuickRestock = { productToRestock = it },
                onRetry = onRetry
            )

            when (state.selectedTab) {
                BusinessTab.GASTOS -> {
                    BusinessExpensesTab(
                        registered = registeredExpensesState,
                        onRetryRegistered = onRetryRegisteredExpenses,
                        onEditRegistered = onEditRegisteredExpense,
                        modifier = Modifier.weight(1f)
                    )
                }

                BusinessTab.EMPLEADOS -> {
                    EmployeesTabContent(
                        showCreateDialog = showCreateEmployeeDialog,
                        onDismissCreateDialog = { showCreateEmployeeDialog = false },
                        onCanAddChange = { canAddEmployee = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        if (state.selectedTab == BusinessTab.PRODUCTOS) {
                            ProductsTabContent(
                                state = state,
                                onSearchChange = onSearchChange,
                                onFilterSelected = onFilterSelected,
                                onEditProduct = onEditProduct,
                                onQuickRestock = { productToRestock = it },
                                onDeactivateProduct = onDeactivateProduct,
                                onRetry = onRetry
                            )
                        } else {
                            InfoTabContent(
                                state = state,
                                onRetry = onRetry,
                                onStartEditing = onStartEditingBusiness,
                                onCancelEditing = onCancelEditingBusiness,
                                onSave = onSaveBusiness,
                                onNameChange = onBusinessNameChange,
                                onRubroChange = onBusinessRubroChange,
                                onRegionChange = onBusinessRegionChange,
                                onComunaChange = onBusinessComunaChange,
                                onMetaChange = onBusinessMetaChange
                            )
                        }

                        Spacer(modifier = Modifier.height(90.dp))
                    }
                }
            }
        }

        if (state.selectedTab == BusinessTab.PRODUCTOS) {
            GradientButton(
                text = "Agregar",
                icon = Icons.Default.Add,
                onClick = onAddClick,
                elevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
            )
        } else if (state.selectedTab == BusinessTab.GASTOS) {
            GradientButton(
                text = "Agregar",
                icon = Icons.Default.Add,
                onClick = { onAddRegisteredExpense?.invoke() },
                enabled = onAddRegisteredExpense != null,
                elevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
            )
        } else if (state.selectedTab == BusinessTab.EMPLEADOS && canAddEmployee) {
            GradientButton(
                text = "Agregar",
                icon = Icons.Default.Add,
                onClick = { showCreateEmployeeDialog = true },
                elevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
            )
        }
    }
}

@Composable
private fun QuickRestockDialog(
    product: ProductItem,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var addText by remember { mutableStateOf("") }
    val currentStock = remember(product.stock) {
        Regex("\\d+").find(product.stock)?.value?.toLongOrNull() ?: 0L
    }
    val delta = addText.toLongOrNull() ?: 0L
    val newStock = currentStock + delta

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(
                    text = "Reponer stock",
                    color = DarkBlue,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = product.name,
                    color = TextGray,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LightBg, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Stock actual", color = TextGray, fontSize = 11.sp)
                        Text(
                            text = currentStock.toString(),
                            color = DarkBlue,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Nuevo stock", color = TextGray, fontSize = 11.sp)
                        Text(
                            text = newStock.toString(),
                            color = if (delta > 0) GreenText else DarkBlue,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1L, 5L, 10L, 20L).forEach { step ->
                        Surface(
                            onClick = {
                                if (!isSaving) {
                                    addText = (delta + step).coerceAtMost(999_999L).toString()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = LightPurple,
                            border = BorderStroke(1.dp, PurpleAi.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = "+" + step,
                                    color = PurpleText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = addText,
                    onValueChange = { addText = it.filter(Char::isDigit).take(6) },
                    enabled = !isSaving,
                    label = { Text("Unidades a sumar") },
                    placeholder = { Text("Ej: 15", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleAi,
                        unfocusedBorderColor = BorderGray,
                        focusedLabelColor = PurpleAi,
                        focusedTextColor = DarkBlue,
                        unfocusedTextColor = DarkBlue,
                        cursorColor = PurpleAi
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && delta > 0L,
                onClick = { onConfirm(delta) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DarkBlue)
            ) {
                Text(
                    text = if (isSaving) "Guardando..." else "Sumar stock",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss
            ) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private suspend fun addProductStock(
    db: FirebaseFirestore,
    ownerUid: String,
    productId: String,
    delta: Long
): Result<Long> {
    return try {
        if (delta <= 0L) return Result.failure(IllegalArgumentException("Ingresa una cantidad mayor a 0"))
        val ref = db.collection("users")
            .document(ownerUid)
            .collection("products")
            .document(productId)

        val updatedStock = db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (!snap.exists() || snap.getString("userId") != ownerUid) {
                throw IllegalStateException("El producto ya no existe")
            }
            val current = snap.getLong("stock") ?: 0L
            val next = Math.addExact(current, delta)
            tx.update(
                ref,
                mapOf(
                    "stock" to next,
                    "trackStock" to true
                )
            )
            next
        }.await()

        Result.success(updatedStock)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

@Composable
private fun BusinessHeader(
    selectedTab: BusinessTab,
    onTabSelected: (BusinessTab) -> Unit,
    stockAlerts: List<ProductItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onEditProduct: (String) -> Unit,
    onQuickRestock: (ProductItem) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = DarkBlue,
                shape = RoundedCornerShape(
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp
                )
            )
            .padding(
                top = 48.dp,
                bottom = 24.dp,
                start = 24.dp,
                end = 24.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mi Negocio",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            StockAlertsButton(
                alerts = stockAlerts,
                isLoading = isLoading,
                errorMessage = errorMessage,
                onEditProduct = onEditProduct,
                onQuickRestock = onQuickRestock,
                onRetry = onRetry
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Administra tu catálogo y la información de tu negocio",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Color.White.copy(alpha = 0.1f),
                    RoundedCornerShape(16.dp)
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TabPill(
                text = "Productos",
                isSelected = selectedTab == BusinessTab.PRODUCTOS,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(BusinessTab.PRODUCTOS) }
            )

            TabPill(
                text = "Gastos",
                isSelected = selectedTab == BusinessTab.GASTOS,
                modifier = Modifier.weight(0.85f),
                onClick = { onTabSelected(BusinessTab.GASTOS) }
            )

            TabPill(
                text = "Empleados",
                isSelected = selectedTab == BusinessTab.EMPLEADOS,
                modifier = Modifier.weight(1.1f),
                onClick = { onTabSelected(BusinessTab.EMPLEADOS) }
            )

            TabPill(
                text = "Info",
                isSelected = selectedTab == BusinessTab.INFORMACION,
                modifier = Modifier.weight(0.75f),
                onClick = { onTabSelected(BusinessTab.INFORMACION) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockAlertsButton(
    alerts: List<ProductItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onEditProduct: (String) -> Unit,
    onQuickRestock: ((ProductItem) -> Unit)? = null,
    onRetry: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }

    var showAlerts by rememberSaveable {
        mutableStateOf(false)
    }
    var localProductToRestock by remember { mutableStateOf<ProductItem?>(null) }
    var isLocalRestocking by remember { mutableStateOf(false) }

    localProductToRestock?.let { product ->
        QuickRestockDialog(
            product = product,
            isSaving = isLocalRestocking,
            onDismiss = { if (!isLocalRestocking) localProductToRestock = null },
            onConfirm = { delta ->
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    Toast.makeText(context, "Sesión no válida", Toast.LENGTH_SHORT).show()
                    return@QuickRestockDialog
                }
                scope.launch {
                    isLocalRestocking = true
                    val result = addProductStock(db, uid, product.id, delta)
                    isLocalRestocking = false
                    result.onSuccess { newStock ->
                        localProductToRestock = null
                        Toast.makeText(
                            context,
                            "Stock actualizado: " + newStock + " unidades",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "No se pudo actualizar el stock",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    val canShowCount = !isLoading && errorMessage == null

    val description = when {
        isLoading -> "Cargando alertas de inventario"
        errorMessage != null -> "Revisar error al cargar las alertas"
        alerts.isEmpty() -> "Inventario sin alertas"
        else -> alerts.size.toString() + " productos requieren reposición"
    }

    IconButton(
        onClick = {
            showAlerts = true
        },
        modifier = Modifier
            .size(44.dp)
            .background(
                color = Color.White.copy(alpha = 0.12f),
                shape = CircleShape
            )
    ) {
        BadgedBox(
            badge = {
                if (canShowCount && alerts.isNotEmpty()) {
                    Badge(
                        containerColor = RedText,
                        contentColor = Color.White
                    ) {
                        Text(
                            text = if (alerts.size > 99) {
                                "99+"
                            } else {
                                alerts.size.toString()
                            }
                        )
                    }
                }
            }
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = description,
                tint = Color.White
            )
        }
    }

    if (showAlerts) {
        AlertDialog(
            onDismissRequest = {
                showAlerts = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = PurpleAi
                )
            },
            title = {
                Text(
                    text = "Alertas de inventario",
                    color = DarkBlue,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        isLoading -> {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = PurpleAi,
                                trackColor = LightPurple
                            )

                            Text(
                                text = "Consultando tu inventario...",
                                color = TextGray
                            )
                        }

                        errorMessage != null -> {
                            Text(
                                text = errorMessage,
                                color = RedText
                            )

                            TextButton(onClick = onRetry) {
                                Text(
                                    text = "Reintentar",
                                    color = PurpleText
                                )
                            }
                        }

                        alerts.isEmpty() -> {
                            Text(
                                text = "No hay productos que requieran reposición.",
                                color = TextGray
                            )
                        }

                        else -> {
                            Text(
                                text = "Estos productos están en su mínimo " +
                                        "o por debajo. Repón stock rápido o toca para editar.",
                                color = TextGray
                            )

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = alerts,
                                    key = { it.id }
                                ) { product ->
                                    Surface(
                                        onClick = {
                                            showAlerts = false
                                            onEditProduct(product.id)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = RedBg
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = product.name,
                                                    color = DarkBlue,
                                                    fontWeight = FontWeight.Bold
                                                )

                                                Text(
                                                    text = if (product.outOfStock) {
                                                        "Sin stock"
                                                    } else {
                                                        "Stock bajo"
                                                    },
                                                    color = RedText,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp
                                                )

                                                Text(
                                                    text = "Disp: " + product.stock + " · Mín: " + product.stockMinimum,
                                                    color = TextGray,
                                                    fontSize = 12.sp
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Button(
                                                onClick = {
                                                    showAlerts = false
                                                    if (onQuickRestock != null) {
                                                        onQuickRestock(product)
                                                    } else {
                                                        localProductToRestock = product
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = DarkBlue),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Stock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAlerts = false
                    }
                ) {
                    Text(
                        text = "Cerrar",
                        color = PurpleText
                    )
                }
            },
            containerColor = Color.White
        )
    }
}

@Composable
private fun TabPill(
    text: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) {
                    Color.White.copy(alpha = 0.2f)
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isSelected) {
                Color.White
            } else {
                Color.White.copy(alpha = 0.6f)
            },
            fontWeight = if (isSelected) {
                FontWeight.Bold
            } else {
                FontWeight.Medium
            },
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProductsTabContent(
    state: BusinessUiState,
    onSearchChange: (String) -> Unit,
    onFilterSelected: (String) -> Unit,
    onEditProduct: (String) -> Unit,
    onQuickRestock: (ProductItem) -> Unit,
    onDeactivateProduct: (String) -> Unit,
    onRetry: () -> Unit
) {
    Column {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text("Buscar productos o servicios...", color = TextMuted)
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = TextMuted
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color.White,
                focusedTextColor = DarkBlue,
                unfocusedTextColor = DarkBlue,
                disabledTextColor = TextMuted,
                cursorColor = PurpleAi,
                focusedContainerColor = Color.White,
                unfocusedBorderColor = BorderGray,
                focusedBorderColor = PurpleAi
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Todos", "Productos", "Servicios", "Activos", "Stock bajo")
                .forEach { filter ->
                    FilterPill(
                        text = filter,
                        isSelected = state.selectedFilter == filter,
                        onClick = { onFilterSelected(filter) }
                    )
                }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (state.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp)),
                color = PurpleAi,
                trackColor = LightPurple
            )

            Spacer(modifier = Modifier.height(14.dp))
        }

        state.errorMessage?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = RedBg),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = message,
                        color = RedText,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = "Reintentar",
                            color = PurpleText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        if (!state.isLoading && state.errorMessage == null && state.products.isEmpty()) {
            val hasSearch = state.searchQuery.isNotBlank()

            val title = when {
                hasSearch -> "Sin resultados"
                state.selectedFilter == "Stock bajo" -> "Inventario sin alertas"
                state.selectedFilter != "Todos" -> "Sin resultados"
                else -> "Tu catálogo está vacío"
            }

            val message = when {
                hasSearch -> "No encontramos productos con esa búsqueda."
                state.selectedFilter == "Stock bajo" ->
                    "No hay productos activos que requieran reposición."
                state.selectedFilter != "Todos" ->
                    "No hay registros para este filtro."
                else ->
                    "Agrega tus productos o servicios para registrar ventas y ver tu margen."
            }

            EmptyCatalogCard(title = title, message = message)
        }

        state.products.forEach { product ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .alpha(if (product.active) 1f else 0.65f),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.name,
                                fontWeight = FontWeight.Bold,
                                color = DarkBlue,
                                fontSize = 16.sp
                            )

                            product.photoStoragePath
                                ?.takeIf { it.isNotBlank() }
                                ?.let { path ->
                                    Spacer(modifier = Modifier.height(6.dp))

                                    StoredProductPhoto(
                                        path = path,
                                        description = "Foto de " + product.name,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TypeBadge(product.type)

                                if (!product.active) {
                                    StatusBadge("Inactivo")
                                }
                            }

                            if (product.lowStock) {
                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = if (product.outOfStock) {
                                        "Sin stock · Mínimo: " + product.stockMinimum
                                    } else {
                                        "Stock bajo · Mínimo: " + product.stockMinimum
                                    },
                                    color = RedText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!product.type.contains("serv", ignoreCase = true)) {
                                Surface(
                                    onClick = { onQuickRestock(product) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (product.lowStock) RedBg else LightPurple,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (product.lowStock) RedText.copy(alpha = 0.35f)
                                        else PurpleAi.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = if (product.lowStock) RedText else PurpleText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Stock",
                                            color = if (product.lowStock) RedText else PurpleText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            ProductActionsMenu(
                                isActive = product.active,
                                onEdit = { onEditProduct(product.id) },
                                onToggleActive = { onDeactivateProduct(product.id) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Precio venta",
                            value = product.price,
                            color = GreenText,
                            background = GreenBg,
                            modifier = Modifier.weight(1f)
                        )

                        MetricTile(
                            label = "Costo",
                            value = product.cost,
                            color = TextGray,
                            background = SlateBg,
                            modifier = Modifier.weight(1f)
                        )

                        MetricTile(
                            label = "Margen",
                            value = product.margin,
                            color = PurpleText,
                            background = PurpleBg,
                            modifier = Modifier.weight(1f)
                        )

                        MetricTile(
                            label = "Stock",
                            value = product.stock,
                            color = if (product.lowStock) RedText else BlueText,
                            background = if (product.lowStock) RedBg else BlueBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (isSelected) LightPurple else Color.White
            )
            .border(
                width = 1.dp,
                color = if (isSelected) PurpleAi else BorderGray,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp
            )
    ) {
        Text(
            text = text,
            color = if (isSelected) PurpleText else TextGray,
            fontWeight = if (isSelected) {
                FontWeight.Bold
            } else {
                FontWeight.Medium
            },
            fontSize = 13.sp
        )
    }
}

@Composable
private fun ProductActionsMenu(
    isActive: Boolean,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    Box {
        IconButton(
            onClick = {
                expanded = true
            },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Más opciones",
                tint = TextMuted
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            },
            containerColor = Color.White
        ) {
            DropdownMenuItem(
                text = {
                    Text("Editar", color = DarkBlue)
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = TextGray
                    )
                },
                onClick = {
                    expanded = false
                    onEdit()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isActive) "Desactivar" else "Activar",
                        color = if (isActive) RedText else GreenText
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isActive) {
                            Icons.Default.Block
                        } else {
                            Icons.Default.CheckCircle
                        },
                        contentDescription = null,
                        tint = if (isActive) RedText else GreenText
                    )
                },
                onClick = {
                    expanded = false
                    onToggleActive()
                }
            )
        }
    }
}

@Composable
private fun TypeBadge(type: String) {
    val isService = type.contains(
        other = "serv",
        ignoreCase = true
    )

    Box(
        modifier = Modifier
            .background(
                color = if (isService) PurpleBg else BlueBg,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(
                horizontal = 8.dp,
                vertical = 3.dp
            )
    ) {
        Text(
            text = type,
            color = if (isService) PurpleText else BlueText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StatusBadge(text: String) {
    Box(
        modifier = Modifier
            .background(
                color = SlateBg,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(
                horizontal = 8.dp,
                vertical = 3.dp
            )
    ) {
        Text(
            text = text,
            color = TextGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                background,
                RoundedCornerShape(12.dp)
            )
            .padding(
                horizontal = 8.dp,
                vertical = 10.dp
            )
    ) {
        Text(
            text = label,
            color = TextGray,
            fontSize = 10.sp,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = value,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun EmptyCatalogCard(
    title: String,
    message: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        LightPurple,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = PurpleAi,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                color = DarkBlue,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = message,
                color = TextGray,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun InfoTabContent(
    state: BusinessUiState,
    onRetry: () -> Unit,
    onStartEditing: () -> Unit,
    onCancelEditing: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onRubroChange: (String) -> Unit,
    onRegionChange: (String) -> Unit,
    onComunaChange: (String) -> Unit,
    onMetaChange: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(DarkBlue, HeaderGradientEnd)
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                Color.White.copy(alpha = 0.15f),
                                RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Store,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }

                    Spacer(
                        modifier = Modifier.width(12.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = state.businessName,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(
                            modifier = Modifier.height(2.dp)
                        )

                        Text(
                            text = state.businessDetails,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.height(18.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {
                    HeroStat(
                        value = state.productCount,
                        label = "Productos",
                        modifier = Modifier.weight(1f)
                    )

                    HeroStat(
                        value = state.serviceCount,
                        label = "Servicios",
                        modifier = Modifier.weight(1f)
                    )

                    HeroStat(
                        value = state.assetCount,
                        label = "Activos",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 1.dp
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.SpaceBetween,
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        text = "Meta mensual de ventas",
                        color = TextGray,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Box(
                        modifier = Modifier
                            .background(
                                LightPurple,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(
                                horizontal = 10.dp,
                                vertical = 4.dp
                            )
                    ) {
                        Text(
                            text = (state.goalPercentage * 100).toInt().toString() + "%",
                            color = PurpleText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    text = state.goalTotal,
                    color = DarkBlue,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                LinearProgressIndicator(
                    progress = {
                        state.goalPercentage
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = PurpleAi,
                    trackColor = BorderGray
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    text = state.goalProgressText,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 1.dp
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Información del negocio",
                    color = DarkBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                if (state.isEditingBusiness) {
                    Column(
                        verticalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {
                        BusinessTextField(
                            value = state.businessName,
                            onValueChange = onNameChange,
                            label = "Nombre"
                        )

                        BusinessTextField(
                            value = state.rubro,
                            onValueChange = onRubroChange,
                            label = "Rubro"
                        )

                        BusinessTextField(
                            value = state.region,
                            onValueChange = onRegionChange,
                            label = "Región"
                        )

                        BusinessTextField(
                            value = state.comuna,
                            onValueChange = onComunaChange,
                            label = "Comuna"
                        )

                        BusinessTextField(
                            value = state.metaMensual,
                            onValueChange = onMetaChange,
                            label = "Meta mensual de ventas (CLP)",
                            isNumber = true,
                            prefix = "$",
                            supportingText =
                                metaPreview(state.metaMensual)
                        )
                    }

                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )
                } else {
                    InfoDetailRow(
                        icon = Icons.Default.Folder,
                        label = "Rubro",
                        value = state.rubro.ifBlank { "—" }
                    )

                    HorizontalDivider(color = DividerGray)

                    InfoDetailRow(
                        icon = Icons.Default.Work,
                        label = "Actividad",
                        value = state.actividad.ifBlank { "—" }
                    )

                    HorizontalDivider(color = DividerGray)

                    InfoDetailRow(
                        icon = Icons.Default.Place,
                        label = "Región",
                        value = state.region.ifBlank { "—" }
                    )

                    HorizontalDivider(color = DividerGray)

                    InfoDetailRow(
                        icon = Icons.Default.LocationCity,
                        label = "Comuna",
                        value = state.comuna.ifBlank { "—" }
                    )

                    HorizontalDivider(color = DividerGray)
                }

                InfoDetailRow(
                    icon = Icons.Default.Payments,
                    label = "Moneda",
                    value = state.moneda
                )

                HorizontalDivider(color = DividerGray)

                InfoDetailRow(
                    icon = Icons.Default.CalendarMonth,
                    label = "Registrado desde",
                    value = state.registro
                )
            }
        }

        state.errorMessage?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = RedBg
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = message,
                        color = RedText,
                        fontSize = 14.sp
                    )

                    if (!state.isEditingBusiness) {
                        Spacer(
                            modifier = Modifier.height(4.dp)
                        )

                        TextButton(
                            onClick = onRetry,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "Reintentar",
                                color = PurpleText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (state.isEditingBusiness) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelEditing,
                    enabled = !state.isSavingBusiness,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = BorderGray
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextGray
                    )
                ) {
                    Text(
                        text = "Cancelar",
                        fontWeight = FontWeight.Bold
                    )
                }

                GradientButton(
                    text = if (state.isSavingBusiness) {
                        "Guardando..."
                    } else {
                        "Guardar"
                    },
                    onClick = onSave,
                    enabled = !state.isSavingBusiness,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                )
            }
        } else {
            GradientButton(
                text = "Editar información del negocio",
                icon = Icons.Default.Edit,
                onClick = onStartEditing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            )
        }
    }
}

@Composable
private fun BusinessTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isNumber: Boolean = false,
    prefix: String? = null,
    supportingText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(label)
        },
        prefix = prefix?.let { text ->
            {
                Text(
                    text = text,
                    color = TextGray
                )
            }
        },
        supportingText = supportingText?.let { text ->
            {
                Text(
                    text = text,
                    color = TextMuted
                )
            }
        },
        keyboardOptions = if (isNumber) {
            KeyboardOptions(
                keyboardType = KeyboardType.Number
            )
        } else {
            KeyboardOptions.Default
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = Color.White,
            focusedTextColor = DarkBlue,
            unfocusedTextColor = DarkBlue,
            disabledTextColor = TextMuted,
            cursorColor = PurpleAi,
            focusedContainerColor = Color.White,
            unfocusedBorderColor = BorderGray,
            focusedBorderColor = PurpleAi,
            focusedLabelColor = PurpleAi
        )
    )
}

private fun metaPreview(digits: String): String {
    val amount = digits.toLongOrNull()

    if (amount == null || amount <= 0L) {
        return "Déjalo vacío si no quieres definir una meta"
    }

    val symbols = DecimalFormatSymbols().apply {
        groupingSeparator = '.'
    }

    return "$" + DecimalFormat(
        "#,###",
        symbols
    ).format(amount)
}

@Composable
private fun HeroStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(
                Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(14.dp)
            )
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = label,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun InfoDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    LightPurple,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PurpleAi,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(
            modifier = Modifier.width(12.dp)
        )

        Text(
            text = label,
            color = TextGray,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            color = DarkBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    elevation: Dp = 0.dp
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        shadowElevation = elevation
    ) {
        Row(
            modifier = Modifier
                .alpha(
                    if (enabled) 1f else 0.55f
                )
                .background(
                    Brush.horizontalGradient(
                        listOf(GradientStart, GradientEnd)
                    )
                )
                .padding(
                    horizontal = 20.dp,
                    vertical = 14.dp
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(
                    modifier = Modifier.width(8.dp)
                )
            }

            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
private fun BusinessExpensesTab(
    registered: RegisteredExpensesUiState,
    onRetryRegistered: () -> Unit,
    onEditRegistered: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    var byCategory by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !byCategory,
                onClick = { byCategory = false },
                label = { Text("Registrados") }
            )
            FilterChip(
                selected = byCategory,
                onClick = { byCategory = true },
                label = { Text("Categorías") }
            )
        }

        RegisteredExpensesList(
            state = registered,
            byCategory = byCategory,
            onRetry = onRetryRegistered,
            onEdit = onEditRegistered,
            modifier = Modifier.weight(1f)
        )
    }
}

private data class ExpenseCategoryGroup(
    val key: String,
    val name: String,
    val expenses: List<Expense>
)

private val categoryWhitespace = Regex("\\s+")

private fun normalizedCategory(text: String): String =
    text.trim().replace(categoryWhitespace, " ").lowercase(Locale.ROOT)

private fun groupExpensesByCategory(expenses: List<Expense>): List<ExpenseCategoryGroup> =
    expenses.groupBy { normalizedCategory(it.draft.category) }
        .map { (key, group) ->
            ExpenseCategoryGroup(
                key = key,
                name = group.first().draft.category.trim().replace(categoryWhitespace, " "),
                expenses = group
            )
        }
        .sortedBy { it.key }

@Composable
private fun RegisteredExpensesList(
    state: RegisteredExpensesUiState,
    byCategory: Boolean,
    onRetry: () -> Unit,
    onEdit: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    var registeredQuery by rememberSaveable { mutableStateOf("") }
    var categoryQuery by rememberSaveable { mutableStateOf("") }
    var expandedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    val searchQuery = if (byCategory) categoryQuery else registeredQuery
    val query = normalizedCategory(searchQuery)
    val visible = remember(state.items, query, byCategory) {
        when {
            byCategory -> emptyList()
            query.isBlank() -> state.items
            else -> state.items.filter { expense ->
                normalizedCategory(expense.draft.description).contains(query) ||
                        normalizedCategory(expense.draft.category).contains(query)
            }
        }
    }
    val groups = remember(state.items, byCategory) {
        if (byCategory) groupExpensesByCategory(state.items) else emptyList()
    }
    val visibleGroups = remember(groups, query) {
        if (query.isBlank()) groups
        else groups.filter { group ->
            group.key.contains(query) || group.expenses.any {
                normalizedCategory(it.draft.description).contains(query)
            }
        }
    }
    val hasResults = if (byCategory) visibleGroups.isNotEmpty() else visible.isNotEmpty()

    key(byCategory) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { if (byCategory) categoryQuery = it else registeredQuery = it },
                    placeholder = {
                        Text(
                            if (byCategory) "Buscar categoría o gasto…" else "Buscar gastos registrados…",
                            color = TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
            }

            when {
                state.isLoading -> item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                state.errorMessage != null -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.errorMessage, color = RedText)
                        OutlinedButton(onClick = onRetry) { Text("Reintentar") }
                    }
                }
                state.fromCache && state.items.isEmpty() -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No se pudo confirmar el historial. Revisa tu conexión.", color = TextGray)
                        OutlinedButton(onClick = onRetry) { Text("Reintentar") }
                    }
                }
                !hasResults -> item {
                    Text(
                        text = when {
                            query.isBlank() -> "Aún no hay gastos registrados."
                            byCategory -> "No encontramos categorías con esa búsqueda."
                            else -> "No encontramos gastos con esa búsqueda."
                        },
                        color = TextGray
                    )
                }
            }

            if (state.fromCache && hasResults) {
                item { Text("Mostrando los últimos datos disponibles.", color = TextGray) }
            }

            if (byCategory) {
                visibleGroups.forEach { group ->
                    val expanded = expandedCategory == group.key
                    item(key = "category:" + group.key) {
                        ExpenseCategoryCard(
                            group = group,
                            expanded = expanded,
                            onToggle = { expandedCategory = if (expanded) null else group.key }
                        )
                    }
                    if (expanded) {
                        items(group.expenses, key = { "expense:" + it.draft.id }) { expense ->
                            RegisteredExpenseCard(
                                expense = expense,
                                onEdit = onEdit,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    }
                }
            } else {
                items(visible, key = { it.draft.id }) { expense ->
                    RegisteredExpenseCard(expense, onEdit)
                }
            }
        }
    }
}

@Composable
private fun ExpenseCategoryCard(
    group: ExpenseCategoryGroup,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(
            onClickLabel = if (expanded) "Ocultar gastos de la categoría"
            else "Ver gastos de la categoría",
            onClick = onToggle
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (expanded) PurpleBg else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(group.name, color = DarkBlue, fontWeight = FontWeight.Bold)
                val count = group.expenses.size
                Text(
                    text = if (count == 1) "1 gasto" else count.toString() + " gastos",
                    color = TextGray,
                    fontSize = 12.sp
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp
                else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = PurpleText
            )
        }
    }
}

@Composable
private fun RegisteredExpenseCard(
    expense: Expense,
    onEdit: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val draft = expense.draft
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onEdit != null) Modifier.clickable(onClickLabel = "Editar gasto") {
                    onEdit(draft.id)
                } else Modifier
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(draft.description, color = DarkBlue, fontWeight = FontWeight.Bold)
                Text(draft.category, color = TextGray, fontSize = 12.sp)
                Text(
                    text = SaleDates.display(draft.expenseDate) + " · " + draft.paymentMethod.label,
                    color = TextGray,
                    fontSize = 12.sp
                )
            }
            Text(
                text = formatClp(draft.amount),
                color = RedText,
                fontWeight = FontWeight.Bold
            )
        }
    }
}