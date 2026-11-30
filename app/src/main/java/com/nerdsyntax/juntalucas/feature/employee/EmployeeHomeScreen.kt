package com.nerdsyntax.juntalucas.feature.employee.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val DarkBlue = Color(0xFF0F2A4A)
private val BgGray = Color(0xFFF8FAFC)
private val TextGray = Color(0xFF475569)
private val TextMuted = Color(0xFF94A3B8)
private val BorderLight = Color(0xFFE2E8F0)
private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)
private val GreenSuccess = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val RedDanger = Color(0xFFDC2626)

data class EmployeeProductItem(
    val id: String,
    val name: String,
    val price: Long,
    val stock: Long,
    val active: Boolean
)

data class CartEntry(
    val product: EmployeeProductItem,
    val quantity: Int
)

@Composable
fun EmployeeHomeScreen(
    ownerUid: String,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }
    val scope = rememberCoroutineScope()
    val clpFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "CL")).apply { maximumFractionDigits = 0 }
    }

    var businessName by remember { mutableStateOf("Mi Negocio") }
    var employeeName by remember { mutableStateOf("Empleado") }
    var products by remember { mutableStateOf<List<EmployeeProductItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var cart by remember { mutableStateOf(emptyMap<String, Int>()) }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isSavingSale by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) products else products.filter { it.name.lowercase().contains(q) }
    }

    val cartEntries = remember(cart, products) {
        cart.mapNotNull { (productId, qty) ->
            if (qty <= 0) return@mapNotNull null
            val prod = products.find { it.id == productId } ?: return@mapNotNull null
            CartEntry(prod, qty)
        }
    }
    val totalItemsInCart = cartEntries.sumOf { it.quantity }
    val totalCartAmount = cartEntries.sumOf { it.quantity * it.product.price }

    fun loadInventory() {
        if (ownerUid.isBlank()) return
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val currentUid = auth.currentUser?.uid
                if (!currentUid.isNullOrBlank()) {
                    val empDoc = runCatching {
                        db.collection("users").document(currentUid).get().await()
                    }.getOrNull()
                    employeeName = empDoc?.getString("name")?.takeIf { it.isNotBlank() }
                        ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                                ?: "Empleado"
                }

                val profileDoc = runCatching {
                    db.collection("users").document(ownerUid)
                        .collection("business").document("profile").get().await()
                }.getOrNull()
                businessName = profileDoc?.getString("nombreNegocio")?.takeIf { it.isNotBlank() }
                    ?: "Negocio asignado"

                val snap = db.collection("users").document(ownerUid)
                    .collection("products").get().await()

                products = snap.documents.mapNotNull { doc ->
                    val active = doc.getBoolean("active") ?: true
                    if (!active) return@mapNotNull null
                    EmployeeProductItem(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        price = doc.getLong("price") ?: 0L,
                        stock = doc.getLong("stock") ?: 0L,
                        active = active
                    )
                }.sortedBy { it.name.lowercase() }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "No se pudo cargar el inventario"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(ownerUid) { loadInventory() }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "¿Cerrar sesión?",
                    color = DarkBlue,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Saldrás del Modo Empleado y volverás a la pantalla de inicio de sesión.",
                    color = TextGray,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) {
                    Text("Cerrar sesión", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Volver", color = TextMuted, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showCheckoutDialog && cartEntries.isNotEmpty()) {
        CartCheckoutDialog(
            entries = cartEntries,
            totalAmount = totalCartAmount,
            isSaving = isSavingSale,
            clpFormat = clpFormat,
            onDismiss = { if (!isSavingSale) showCheckoutDialog = false },
            onConfirm = { paymentMethod, note ->
                scope.launch {
                    isSavingSale = true
                    val result = registerCartSales(
                        db = db,
                        ownerUid = ownerUid,
                        soldByUid = auth.currentUser?.uid.orEmpty(),
                        soldByName = employeeName,
                        entries = cartEntries,
                        paymentMethod = paymentMethod,
                        note = note
                    )
                    isSavingSale = false
                    result.onSuccess {
                        cart = emptyMap()
                        showCheckoutDialog = false
                        Toast.makeText(context, "Venta registrada correctamente", Toast.LENGTH_SHORT).show()
                        loadInventory()
                    }.onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Error al registrar venta", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgGray)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = DarkBlue,
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                    )
                    .padding(top = 48.dp, bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MODO EMPLEADO · ${employeeName.uppercase()}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = businessName,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { loadInventory() },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar", tint = Color.White)
                            }
                        }
                        Surface(
                            onClick = { showLogoutDialog = true },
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
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = if (totalItemsInCart > 0) 104.dp else 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar producto...", color = TextMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = TextMuted)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = BrandPurple,
                            unfocusedBorderColor = BorderLight,
                            focusedTextColor = DarkBlue,
                            unfocusedTextColor = DarkBlue,
                            cursorColor = BrandPurple
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMessage != null) {
                    item {
                        Text(text = errorMessage.orEmpty(), color = RedDanger, fontSize = 13.sp)
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = DarkBlue, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Inventario disponible (${filteredProducts.size})",
                            color = DarkBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "No encontramos productos con \"$searchQuery\"."
                                } else {
                                    "Este negocio aún no tiene productos activos en su inventario."
                                },
                                color = TextGray,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }

                items(filteredProducts, key = { it.id }) { product ->
                    val qtyInCart = cart[product.id] ?: 0
                    val maxStock = product.stock.toInt()
                    val outOfStock = maxStock <= 0
                    val canAddMore = !outOfStock && qtyInCart < maxStock

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(
                            width = if (qtyInCart > 0) 1.5.dp else 1.dp,
                            color = if (qtyInCart > 0) BrandPurple else BorderLight
                        ),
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
                                    text = product.name,
                                    color = DarkBlue,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = clpFormat.format(product.price),
                                        color = BrandPurple,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (outOfStock) Color(0xFFFEF2F2) else GreenSoftBg
                                    ) {
                                        Text(
                                            text = if (outOfStock) "Sin stock" else "Stock: ${product.stock}",
                                            color = if (outOfStock) RedDanger else GreenSuccess,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (qtyInCart == 0) {
                                Button(
                                    enabled = !outOfStock,
                                    onClick = { cart = cart + (product.id to 1) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Agregar", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            cart = if (qtyInCart <= 1) cart - product.id
                                            else cart + (product.id to (qtyInCart - 1))
                                        },
                                        shape = CircleShape,
                                        color = LightPurple,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Remove, contentDescription = "Quitar", tint = BrandPurple, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = qtyInCart.toString(),
                                        color = DarkBlue,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        onClick = {
                                            if (canAddMore) cart = cart + (product.id to (qtyInCart + 1))
                                        },
                                        enabled = canAddMore,
                                        shape = CircleShape,
                                        color = if (canAddMore) BrandPurple else BorderLight,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "Sumar", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (totalItemsInCart > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = DarkBlue,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (totalItemsInCart == 1) "1 producto" else "$totalItemsInCart productos",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = clpFormat.format(totalCartAmount),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { showCheckoutDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple)
                    ) {
                        Icon(Icons.Outlined.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cobrar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CartCheckoutDialog(
    entries: List<CartEntry>,
    totalAmount: Long,
    isSaving: Boolean,
    clpFormat: NumberFormat,
    onDismiss: () -> Unit,
    onConfirm: (paymentMethod: String, note: String) -> Unit
) {
    var paymentMethod by remember { mutableStateOf("CASH") }
    var note by remember { mutableStateOf("") }

    val paymentOptions = listOf(
        "CASH" to "Efectivo",
        "DEBIT" to "Débito",
        "CREDIT" to "Crédito",
        "TRANSFER" to "Transf."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Confirmar venta",
                color = DarkBlue,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    entries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${entry.quantity}x ${entry.product.name}",
                                color = DarkBlue,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = clpFormat.format(entry.quantity * entry.product.price),
                                color = TextGray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderLight)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total a cobrar", color = DarkBlue, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(clpFormat.format(totalAmount), color = BrandPurple, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Text("Medio de pago", color = DarkBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    paymentOptions.forEach { (code, label) ->
                        val selected = paymentMethod == code
                        Surface(
                            onClick = { paymentMethod = code },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) LightPurple else BgGray,
                            border = BorderStroke(1.dp, if (selected) BrandPurple else BorderLight),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) BrandPurple else TextGray,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Nota (opcional)", color = TextGray) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandPurple,
                        unfocusedBorderColor = BorderLight,
                        focusedTextColor = DarkBlue,
                        unfocusedTextColor = DarkBlue,
                        cursorColor = BrandPurple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onConfirm(paymentMethod, note.trim()) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DarkBlue)
            ) {
                Text(if (isSaving) "Guardando..." else "Confirmar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private suspend fun registerCartSales(
    db: FirebaseFirestore,
    ownerUid: String,
    soldByUid: String,
    soldByName: String,
    entries: List<CartEntry>,
    paymentMethod: String,
    note: String
): Result<Unit> {
    return try {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val cartGroupId = UUID.randomUUID().toString()

        db.runTransaction { tx ->
            val snapshots = entries.map { entry ->
                val ref = db.collection("users").document(ownerUid)
                    .collection("products").document(entry.product.id)
                val snap = tx.get(ref)
                Triple(entry, ref, snap)
            }

            snapshots.forEach { (entry, _, snap) ->
                val currentStock = snap.getLong("stock") ?: 0L
                if (currentStock < entry.quantity) {
                    throw IllegalStateException("Stock insuficiente para ${entry.product.name}")
                }
            }

            snapshots.forEach { (entry, prodRef, snap) ->
                val saleRef = db.collection("users").document(ownerUid)
                    .collection("sales").document()
                val currentStock = snap.getLong("stock") ?: 0L
                val stockTracked = true

                tx.update(
                    prodRef,
                    mapOf(
                        "stock" to (currentStock - entry.quantity),
                        "lastSaleId" to saleRef.id
                    )
                )

                val total = entry.quantity.toLong() * entry.product.price
                val unitCost = snap.getLong("unitCost")
                val saleData = hashMapOf(
                    "id" to saleRef.id,
                    "userId" to ownerUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "saleDate" to today,
                    "productId" to entry.product.id,
                    "productName" to entry.product.name,
                    "quantity" to entry.quantity,
                    "unitPrice" to entry.product.price,
                    "unitCost" to unitCost,
                    "discount" to 0L,
                    "total" to total,
                    "paymentMethod" to paymentMethod,
                    "note" to note,
                    "stockTracked" to stockTracked,
                    "soldByUid" to soldByUid,
                    "soldByName" to soldByName,
                    "cartGroupId" to cartGroupId
                )
                tx.set(saleRef, saleData)
            }
        }.await()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}