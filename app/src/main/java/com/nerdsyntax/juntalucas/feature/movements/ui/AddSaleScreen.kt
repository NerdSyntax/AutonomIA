package com.nerdsyntax.juntalucas.feature.movements.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.nerdsyntax.juntalucas.core.format.formatClp
import com.nerdsyntax.juntalucas.feature.movements.domain.PaymentMethod
import com.nerdsyntax.juntalucas.feature.movements.domain.SaleDates
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

private val DarkBlue = Color(0xFF0F2A4A)
private val HeaderGradientEnd = Color(0xFF1E3A5F)
private val LightBg = Color(0xFFF8FAFC)
private val TextGray = Color(0xFF475569)
private val TextMuted = Color(0xFF94A3B8)
private val BorderLight = Color(0xFFE2E8F0)

private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)
private val GreenPos = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val RedDanger = Color(0xFFDC2626)

private val SalePurpleGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF6366F1), Color(0xFF9333EA))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSaleScreen(
    state: AddSaleUiState,
    onDateChange: (String) -> Unit,
    onProductSelected: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onPaymentChange: (PaymentMethod) -> Unit,
    onNoteChange: (String) -> Unit,
    onRetryCatalog: () -> Unit,
    onCreateProduct: () -> Unit,
    onSave: () -> Unit,
    onNavigateBack: () -> Unit,
    editingProductName: String? = null
) {
    if (editingProductName != null) {
        EditSaleForm(
            state = state,
            editingProductName = editingProductName,
            onDateChange = onDateChange,
            onQuantityChange = onQuantityChange,
            onPriceChange = onPriceChange,
            onDiscountChange = onDiscountChange,
            onPaymentChange = onPaymentChange,
            onNoteChange = onNoteChange,
            onSave = onSave,
            onNavigateBack = onNavigateBack
        )
    } else {
        OwnerCartSaleScreen(
            state = state,
            onDateChange = onDateChange,
            onRetryCatalog = onRetryCatalog,
            onCreateProduct = onCreateProduct,
            onNavigateBack = onNavigateBack
        )
    }
}

@Composable
private fun OwnerCartSaleScreen(
    state: AddSaleUiState,
    onDateChange: (String) -> Unit,
    onRetryCatalog: () -> Unit,
    onCreateProduct: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }

    var searchQuery by remember { mutableStateOf("") }
    var cart by remember { mutableStateOf(emptyMap<String, Int>()) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var isSavingCart by remember { mutableStateOf(false) }

    BackHandler(enabled = isSavingCart) { }

    val filteredProducts = remember(state.products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) state.products else state.products.filter { it.name.lowercase().contains(q) }
    }

    val cartEntries = remember(cart, state.products) {
        cart.mapNotNull { (productId, qty) ->
            if (qty <= 0) return@mapNotNull null
            val product = state.products.find { it.id == productId } ?: return@mapNotNull null
            product to qty
        }
    }
    val totalItems = cartEntries.sumOf { it.second }
    val totalAmount = cartEntries.sumOf { (prod, qty) -> prod.price.toLong() * qty }

    if (showCheckoutDialog && cartEntries.isNotEmpty()) {
        OwnerCartCheckoutDialog(
            entries = cartEntries.map { (p, q) -> Triple(p.name, p.price.toLong(), q) },
            subtotal = totalAmount,
            date = state.date,
            isSaving = isSavingCart,
            onDateChange = onDateChange,
            onDismiss = { if (!isSavingCart) showCheckoutDialog = false },
            onConfirm = { paymentMethod, discount, note ->
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    Toast.makeText(context, "Sesión no válida", Toast.LENGTH_SHORT).show()
                    return@OwnerCartCheckoutDialog
                }
                scope.launch {
                    isSavingCart = true
                    val result = saveOwnerCartSales(
                        db = db,
                        ownerUid = uid,
                        saleDate = state.date,
                        entries = cartEntries.map { (p, q) ->
                            OwnerCartLine(
                                productId = p.id,
                                productName = p.name,
                                unitPrice = p.price.toLong(),
                                quantity = q
                            )
                        },
                        paymentMethod = paymentMethod.name,
                        totalDiscount = discount,
                        note = note
                    )
                    isSavingCart = false
                    result.onSuccess {
                        showCheckoutDialog = false
                        Toast.makeText(context, "Venta registrada correctamente", Toast.LENGTH_SHORT).show()
                        onNavigateBack()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "No se pudo registrar la venta",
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
            SaleTopHeader(
                subtitle = "NUEVO INGRESO",
                title = "Registrar venta",
                enabled = !isSavingCart,
                onNavigateBack = onNavigateBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = if (totalItems > 0) 108.dp else 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar producto o servicio...", color = TextMuted) },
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

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Catálogo (${filteredProducts.size})",
                            color = DarkBlue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            onClick = { if (!isSavingCart) onCreateProduct() },
                            shape = RoundedCornerShape(12.dp),
                            color = LightPurple,
                            border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = BrandPurple,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Nuevo producto",
                                    color = BrandPurple,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (state.isCatalogLoading) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50)),
                            color = BrandPurple
                        )
                    }
                }

                state.catalogError?.let { error ->
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(error, color = RedDanger, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = onRetryCatalog) {
                                Text("Reintentar", color = BrandPurple, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (!state.isCatalogLoading && state.catalogError == null && filteredProducts.isEmpty()) {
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
                                    "No tienes productos activos. Toca \"Nuevo producto\" para crear uno."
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
                                        text = formatClp(product.price),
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
                                            color = if (outOfStock) RedDanger else GreenPos,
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

        if (totalItems > 0) {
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
                            text = if (totalItems == 1) "1 producto" else "$totalItems productos",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = formatClp(totalAmount),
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
private fun OwnerCartCheckoutDialog(
    entries: List<Triple<String, Long, Int>>,
    subtotal: Long,
    date: String,
    isSaving: Boolean,
    onDateChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (paymentMethod: PaymentMethod, discount: Long, note: String) -> Unit
) {
    val context = LocalContext.current
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var showExtras by remember { mutableStateOf(false) }
    var discountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val discount = (discountText.toLongOrNull() ?: 0L).coerceIn(0L, subtotal)
    val finalTotal = (subtotal - discount).coerceAtLeast(0L)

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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    entries.forEach { (name, price, qty) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${qty}x $name",
                                color = DarkBlue,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatClp(price * qty),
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total a cobrar", color = DarkBlue, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(formatClp(finalTotal), color = BrandPurple, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = TextGray, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Fecha: ${SaleDates.display(date)}",
                            color = TextGray,
                            fontSize = 13.sp
                        )
                    }
                    TextButton(
                        enabled = !isSaving,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        onClick = {
                            val parts = date.split("-").map(String::toInt)
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    onDateChange(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day))
                                },
                                parts[0],
                                parts[1] - 1,
                                parts[2]
                            ).show()
                        }
                    ) {
                        Text("Cambiar", color = BrandPurple, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text("Medio de pago", color = DarkBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                PaymentMethodChips(
                    selected = paymentMethod,
                    onSelect = { paymentMethod = it }
                )

                TextButton(
                    onClick = { showExtras = !showExtras },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (showExtras) "Ocultar descuento y nota" else "+ Agregar descuento o nota",
                        color = BrandPurple,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showExtras) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Descuento en CLP", color = TextGray) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onConfirm(paymentMethod, discount, note.trim()) },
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

@Composable
private fun EditSaleForm(
    state: AddSaleUiState,
    editingProductName: String,
    onDateChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onPaymentChange: (PaymentMethod) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val totalFormateado = state.total?.let(::formatClp) ?: "—"
    BackHandler(enabled = state.isSaving) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightBg)
            .verticalScroll(rememberScrollState())
    ) {
        SaleTopHeader(
            subtitle = "VENTA REGISTRADA",
            title = "Editar venta",
            enabled = !state.isSaving,
            onNavigateBack = onNavigateBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                border = BorderStroke(0.5.dp, BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Producto y fecha", color = DarkBlue, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    SaleSelectionField(
                        label = "Fecha *",
                        value = SaleDates.display(state.date),
                        enabled = !state.isSaving,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = BrandPurple,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        val parts = state.date.split("-").map(String::toInt)
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                onDateChange(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day))
                            },
                            parts[0],
                            parts[1] - 1,
                            parts[2]
                        ).show()
                    }

                    Text("Producto o servicio", color = TextGray, fontSize = 12.sp)
                    Text(editingProductName, color = DarkBlue, fontWeight = FontWeight.Bold)
                    Text("Se conserva el producto original.", color = TextGray, fontSize = 12.sp)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                border = BorderStroke(0.5.dp, BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Valores y condiciones", color = DarkBlue, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MovementTextField(
                            label = "Cantidad *",
                            value = state.quantity,
                            onValueChange = onQuantityChange,
                            enabled = !state.isSaving,
                            isNumber = true,
                            modifier = Modifier.weight(0.85f)
                        )
                        MovementTextField(
                            label = "Precio unitario (CLP) *",
                            value = state.unitPrice,
                            onValueChange = onPriceChange,
                            enabled = !state.isSaving,
                            isNumber = true,
                            modifier = Modifier.weight(1.15f)
                        )
                    }

                    MovementTextField(
                        label = "Descuento en CLP (opcional)",
                        value = state.discount,
                        onValueChange = onDiscountChange,
                        enabled = !state.isSaving,
                        isNumber = true
                    )

                    Text("Medio de pago *", color = TextGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    PaymentMethodChips(
                        selected = state.paymentMethod,
                        onSelect = onPaymentChange
                    )

                    OutlinedTextField(
                        value = state.note,
                        onValueChange = onNoteChange,
                        enabled = !state.isSaving,
                        label = { Text("Nota (opcional)", color = TextGray) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = BorderLight,
                            focusedBorderColor = BrandPurple,
                            focusedTextColor = DarkBlue,
                            unfocusedTextColor = DarkBlue,
                            unfocusedContainerColor = LightBg.copy(alpha = 0.5f),
                            focusedContainerColor = Color.White
                        ),
                        minLines = 2
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(DarkBlue, HeaderGradientEnd)))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TOTAL CALCULADO",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Monto neto de la operación",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = totalFormateado,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            state.errorMessage?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = it,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val canSave = !state.isSaving && !state.isSuccess
            Surface(
                onClick = { if (canSave) onSave() },
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                shadowElevation = if (canSave) 4.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (canSave) SalePurpleGradient
                            else Brush.horizontalGradient(listOf(BorderLight, BorderLight))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.isSaving) "Guardando..." else "Guardar cambios",
                        color = if (canSave) Color.White else TextGray,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SaleTopHeader(
    subtitle: String,
    title: String,
    enabled: Boolean,
    onNavigateBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = DarkBlue,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            )
            .padding(top = 48.dp, bottom = 22.dp, start = 20.dp, end = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { if (enabled) onNavigateBack() },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Volver",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SalePurpleGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PaymentMethodChips(
    selected: PaymentMethod?,
    onSelect: (PaymentMethod) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PaymentMethod.entries.forEach { method ->
            val isSelected = selected == method
            val shortLabel = when (method) {
                PaymentMethod.CASH -> "Efectivo"
                PaymentMethod.DEBIT -> "Débito"
                PaymentMethod.CREDIT -> "Crédito"
                PaymentMethod.TRANSFER -> "Transf."
            }
            Surface(
                onClick = { onSelect(method) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) LightPurple else LightBg,
                border = BorderStroke(1.dp, if (isSelected) BrandPurple else BorderLight),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 9.dp)
                ) {
                    Text(
                        text = shortLabel,
                        color = if (isSelected) BrandPurple else TextGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SaleSelectionField(
    label: String,
    value: String,
    enabled: Boolean,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Column {
        Text(
            text = label,
            color = TextGray,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            color = LightBg.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, BorderLight),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = value,
                    color = DarkBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = TextGray
                )
            }
        }
    }
}

private data class OwnerCartLine(
    val productId: String,
    val productName: String,
    val unitPrice: Long,
    val quantity: Int
)

private suspend fun saveOwnerCartSales(
    db: FirebaseFirestore,
    ownerUid: String,
    saleDate: String,
    entries: List<OwnerCartLine>,
    paymentMethod: String,
    totalDiscount: Long,
    note: String
): Result<Unit> {
    return try {
        val ownerDoc = runCatching {
            db.collection("users").document(ownerUid).get().await()
        }.getOrNull()
        val soldByName = ownerDoc?.getString("name")?.takeIf { it.isNotBlank() }
            ?: FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Dueño"

        val cartGroupId = UUID.randomUUID().toString()
        db.runTransaction { tx ->
            val snapshots = entries.map { entry ->
                val ref = db.collection("users").document(ownerUid)
                    .collection("products").document(entry.productId)
                val snap = tx.get(ref)
                Triple(entry, ref, snap)
            }

            snapshots.forEach { (entry, _, snap) ->
                val currentStock = snap.getLong("stock") ?: 0L
                if (currentStock < entry.quantity) {
                    throw IllegalStateException("Stock insuficiente para ${entry.productName}")
                }
            }

            var remainingDiscount = totalDiscount.coerceAtLeast(0L)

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

                val lineSubtotal = entry.quantity.toLong() * entry.unitPrice
                val lineDiscount = minOf(remainingDiscount, lineSubtotal)
                remainingDiscount -= lineDiscount
                val lineTotal = lineSubtotal - lineDiscount
                val unitCost = snap.getLong("unitCost")

                val saleData = hashMapOf(
                    "id" to saleRef.id,
                    "userId" to ownerUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "saleDate" to saleDate,
                    "productId" to entry.productId,
                    "productName" to entry.productName,
                    "quantity" to entry.quantity,
                    "unitPrice" to entry.unitPrice,
                    "unitCost" to unitCost,
                    "discount" to lineDiscount,
                    "total" to lineTotal,
                    "paymentMethod" to paymentMethod,
                    "note" to note,
                    "stockTracked" to stockTracked,
                    "soldByUid" to ownerUid,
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