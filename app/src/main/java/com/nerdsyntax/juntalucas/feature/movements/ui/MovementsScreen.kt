package com.nerdsyntax.juntalucas.feature.movements.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nerdsyntax.juntalucas.feature.movements.domain.PaymentMethod
import com.nerdsyntax.juntalucas.feature.movements.domain.SaleDates

private val DarkBlue = Color(0xFF0F2A4A)
private val LightBg = Color(0xFFF8FAFC)
private val TextGray = Color(0xFF475569)
private val TextMuted = Color(0xFF94A3B8)
private val BorderLight = Color(0xFFE2E8F0)

private val GreenPos = Color(0xFF15803D)
private val GreenSoftBg = Color(0xFFF0FDF4)
private val RedNeg = Color(0xFFB91C1C)
private val RedSoftBg = Color(0xFFFEF2F2)

private val GradientPurpleStart = Color(0xFF6366F1)
private val GradientPurpleEnd = Color(0xFF9333EA)
private val BrandPurple = Color(0xFF7C3AED)
private val LightPurple = Color(0xFFF3E8FF)

private val PrimaryPurpleGradient = Brush.horizontalGradient(
    colors = listOf(GradientPurpleStart, GradientPurpleEnd)
)

@Composable
fun MovementsScreen(
    state: MovementsUiState,
    onTabSelected: (MovementTab) -> Unit = {},
    onSearchChange: (String) -> Unit = {},
    onFilterSelected: (String) -> Unit = {},
    onAddClick: (Boolean) -> Unit = {},
    onRetry: () -> Unit = {},
    onChangeMonth: (Int) -> Unit = {},
    showMovementTabs: Boolean = true,
    onEditExpense: ((String) -> Unit)? = null,
    onDeleteExpense: ((String) -> Unit)? = null,
    expenseDeletion: ExpenseDeletionState = ExpenseDeletionState(),
    onClearExpenseDeletion: () -> Unit = {},
    onEditSale: ((String) -> Unit)? = null,
    onDeleteSale: ((String) -> Unit)? = null,
    saleDeletion: SaleDeletionState = SaleDeletionState(),
    onClearSaleDeletion: () -> Unit = {}
) {
    val isSalesTab = state.selectedTab == MovementTab.VENTAS
    val currentMonthLabel = SaleDates.monthLabel(state.month).replaceFirstChar { it.uppercase() }

    val selectedMovement = remember { mutableStateOf<MovementItem?>(null) }

    selectedMovement.value?.let { movement ->
        key(movement.isIncome, movement.id) {
            val showDeleteConfirmation = remember { mutableStateOf(false) }
            val expenseResult = expenseDeletion.takeIf {
                !movement.isIncome && it.expenseId == movement.id
            }
            val saleResult = saleDeletion.takeIf {
                movement.isIncome && it.saleId == movement.id
            }
            val isDeleting = expenseResult?.isDeleting == true || saleResult?.isDeleting == true
            val deleted = expenseResult?.isSuccess == true || saleResult?.isSuccess == true
            val errorMessage = saleResult?.errorMessage ?: expenseResult?.errorMessage
            val edit = if (movement.isIncome) onEditSale else onEditExpense
            val delete = if (movement.isIncome) onDeleteSale else onDeleteExpense
            val clearDeletion = if (movement.isIncome) onClearSaleDeletion else onClearExpenseDeletion

            val closeDetail: () -> Unit = {
                selectedMovement.value = null
                clearDeletion()
            }

            LaunchedEffect(deleted) {
                if (deleted) closeDetail()
            }

            MovementDetailSheet(
                movement = movement,
                onDismiss = {
                    if (!isDeleting && !showDeleteConfirmation.value) closeDetail()
                },
                actionsEnabled = !isDeleting && !showDeleteConfirmation.value,
                onEdit = if (edit == null) null else { targetId ->
                    closeDetail()
                    edit(targetId)
                },
                onRequestDelete = if (delete == null) null else {
                    {
                        clearDeletion()
                        showDeleteConfirmation.value = true
                    }
                }
            )

            if (showDeleteConfirmation.value && delete != null) {
                DeleteMovementDialog(
                    title = movement.title,
                    isSale = movement.isIncome,
                    itemCount = movement.saleIds.size,
                    isDeleting = isDeleting,
                    errorMessage = errorMessage,
                    onConfirm = { delete(movement.id) },
                    onDismiss = {
                        if (!isDeleting) {
                            showDeleteConfirmation.value = false
                            clearDeletion()
                        }
                    }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LightBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = DarkBlue,
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .padding(
                        top = if (showMovementTabs) 48.dp else 16.dp,
                        bottom = 24.dp,
                        start = 20.dp,
                        end = 20.dp
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "REGISTRO FINANCIERO",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (showMovementTabs) "Movimientos" else "Gastos",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(
                                onClick = { onChangeMonth(-1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Mes anterior",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = currentMonthLabel,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { onChangeMonth(1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Mes siguiente",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (showMovementTabs) {
                    Spacer(modifier = Modifier.height(20.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SegmentedTabItem(
                                modifier = Modifier.weight(1f),
                                text = "Ventas",
                                isSelected = isSalesTab,
                                onClick = { onTabSelected(MovementTab.VENTAS) }
                            )
                            SegmentedTabItem(
                                modifier = Modifier.weight(1f),
                                text = "Gastos",
                                isSelected = !isSalesTab,
                                onClick = { onTabSelected(MovementTab.GASTOS) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isSalesTab) "Total vendido" else "Total gastado",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isSalesTab) state.totalVendido else state.totalGastos,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isSalesTab) "Ticket promedio" else "Gasto promedio",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = state.ticketPromedio,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PrimaryPurpleGradient)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = if (isSalesTab) "Buscar venta por producto o vendedor..." else "Buscar gasto por descripción...",
                                color = TextGray.copy(alpha = 0.6f),
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = BrandPurple
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotBlank()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar",
                                        tint = TextGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedTextColor = DarkBlue,
                            unfocusedTextColor = DarkBlue,
                            cursorColor = BrandPurple,
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = BrandPurple
                        ),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf("Todos") + PaymentMethod.entries.map { it.label }
                    filters.forEach { filter ->
                        val isSelected = state.selectedFilter == filter
                        Surface(
                            onClick = { onFilterSelected(filter) },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) DarkBlue else Color.White,
                            border = BorderStroke(1.dp, if (isSelected) DarkBlue else BorderLight),
                            shadowElevation = if (isSelected) 1.dp else 0.dp
                        ) {
                            Text(
                                text = filter,
                                color = if (isSelected) Color.White else TextGray,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (state.fromCache && state.errorMessage == null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LightPurple,
                        border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = BrandPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Datos locales pendientes de sincronizar.",
                                    color = DarkBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            TextButton(onClick = onRetry) {
                                Text("Actualizar", color = BrandPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.5.dp, BorderLight)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        when {
                            state.isLoading -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = BrandPurple, strokeWidth = 3.dp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (isSalesTab) "Cargando ventas..." else "Cargando gastos...",
                                        color = TextGray,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            state.errorMessage != null -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = state.errorMessage,
                                        color = RedNeg,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = onRetry,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Reintentar")
                                    }
                                }
                            }

                            state.movements.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp, horizontal = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(LightBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ReceiptLong,
                                            contentDescription = null,
                                            tint = TextGray.copy(alpha = 0.6f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (state.searchQuery.isNotBlank() || state.selectedFilter != "Todos") {
                                            if (isSalesTab) "Sin resultados para tu búsqueda de ventas"
                                            else "Sin resultados para tu búsqueda de gastos"
                                        } else {
                                            if (isSalesTab) "Aún no registras ventas este mes"
                                            else "Aún no registras gastos este mes"
                                        },
                                        color = DarkBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isSalesTab) "Usa el botón '+ Nueva venta' para comenzar."
                                        else "Usa el botón '+ Nuevo gasto' para registrar tus egresos.",
                                        color = TextGray,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            else -> {
                                state.movements.forEachIndexed { index, mov ->
                                    val iconColor = if (mov.isIncome) GreenPos else RedNeg
                                    val bgColor = if (mov.isIncome) GreenSoftBg else RedSoftBg

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClickLabel = "Ver detalle") {
                                                if (mov.isIncome) onClearSaleDeletion() else onClearExpenseDeletion()
                                                selectedMovement.value = mov
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(bgColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (mov.isIncome) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                contentDescription = null,
                                                tint = iconColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mov.title,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkBlue,
                                                fontSize = 15.sp
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = mov.date,
                                                    color = TextGray,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = " · ",
                                                    color = TextGray,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = LightBg
                                                ) {
                                                    Text(
                                                        text = mov.paymentMethod,
                                                        color = DarkBlue,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Text(
                                            text = mov.amount,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = iconColor,
                                            fontSize = 16.sp
                                        )
                                    }

                                    if (index < state.movements.lastIndex) {
                                        HorizontalDivider(color = Color(0xFFF1F5F9))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(100.dp))
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp)
        ) {
            Surface(
                onClick = { onAddClick(isSalesTab) },
                shape = RoundedCornerShape(50),
                shadowElevation = 6.dp,
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .background(PrimaryPurpleGradient)
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSalesTab) "Nueva venta" else "Nuevo gasto",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabItem(
    modifier: Modifier = Modifier,
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color.White else Color.Transparent,
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier.height(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (isSelected) DarkBlue else Color.White.copy(alpha = 0.75f),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MovementDetailSheet(
    movement: MovementItem,
    onDismiss: () -> Unit,
    actionsEnabled: Boolean,
    onEdit: ((String) -> Unit)?,
    onRequestDelete: (() -> Unit)?
) {
    val accentColor = if (movement.isIncome) GreenPos else RedNeg
    val badgeBg = if (movement.isIncome) GreenSoftBg else RedSoftBg
    val sellerName = remember(movement.soldByName) { formatShortName(movement.soldByName) }
    val isMultiItemSale = movement.isIncome && movement.items.size > 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderLight) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeBg
            ) {
                Text(
                    text = when {
                        isMultiItemSale -> "Boleta · ${movement.items.size} productos"
                        movement.isIncome -> "Detalle de venta"
                        else -> "Detalle de gasto"
                    },
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Text(
                text = movement.title,
                color = DarkBlue,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = movement.amount,
                color = accentColor,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )

            if (movement.isIncome && movement.items.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightBg,
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = "Productos",
                            color = TextGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        movement.items.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.quantity}x ${item.productName}",
                                    color = DarkBlue,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = item.amount,
                                    color = DarkBlue,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isMultiItemSale && onEdit != null) {
                                    IconButton(
                                        onClick = { onEdit(item.saleId) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Editar producto",
                                            tint = BrandPurple,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            if (index < movement.items.lastIndex) {
                                HorizontalDivider(color = BorderLight)
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LightBg,
                border = BorderStroke(1.dp, BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    DetailInfoRow(
                        icon = Icons.Outlined.CalendarToday,
                        label = "Fecha",
                        value = movement.date
                    )
                    HorizontalDivider(color = BorderLight)
                    DetailInfoRow(
                        icon = Icons.Outlined.Payments,
                        label = "Medio de pago",
                        value = movement.paymentMethod
                    )
                    if (movement.isIncome && sellerName != null) {
                        HorizontalDivider(color = BorderLight)
                        DetailInfoRow(
                            icon = Icons.Outlined.Person,
                            label = "Registrado por",
                            value = sellerName
                        )
                    }
                    if (movement.note.isNotBlank()) {
                        HorizontalDivider(color = BorderLight)
                        DetailInfoRow(
                            icon = Icons.Outlined.Notes,
                            label = "Nota",
                            value = movement.note
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (onEdit != null && !isMultiItemSale) {
                Button(
                    onClick = { onEdit(movement.id) },
                    enabled = actionsEnabled,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = if (movement.isIncome) "Editar venta" else "Editar gasto",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            if (onRequestDelete != null) {
                OutlinedButton(
                    onClick = onRequestDelete,
                    enabled = actionsEnabled,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, RedNeg.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedNeg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = when {
                            isMultiItemSale -> "Eliminar venta completa"
                            movement.isIncome -> "Eliminar venta"
                            else -> "Eliminar gasto"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = BrandPurple,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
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
private fun DeleteMovementDialog(
    title: String,
    isSale: Boolean,
    itemCount: Int,
    isDeleting: Boolean,
    errorMessage: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isSale) "¿Eliminar venta?" else "¿Eliminar gasto?",
                color = DarkBlue,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isSale && itemCount > 1) {
                        "Se eliminará esta boleta completa ($itemCount productos) y se actualizarán los totales."
                    } else {
                        "Se eliminará «$title» y se actualizarán los totales."
                    },
                    color = TextGray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                if (isSale) {
                    Text(
                        text = "Si la venta descontó stock, se devolverán sus unidades.",
                        color = TextGray,
                        fontSize = 13.sp
                    )
                }
                if (errorMessage != null) {
                    Text(errorMessage, color = RedNeg, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RedNeg)
            ) {
                Text(
                    text = if (isDeleting) "Eliminando…" else "Eliminar",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text("Cancelar", color = TextMuted, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatShortName(fullName: String?): String? {
    val parts = fullName?.trim()?.split(Regex("\\s+"))?.filter { it.isNotBlank() }.orEmpty()
    return when {
        parts.isEmpty() -> null
        parts.size == 1 -> parts[0]
        else -> "${parts[0]} ${parts[1].first().uppercaseChar()}."
    }
}