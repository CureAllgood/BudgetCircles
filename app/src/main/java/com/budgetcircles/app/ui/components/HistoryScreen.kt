package com.budgetcircles.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.HistoryDateGroup
import com.budgetcircles.app.ui.HistoryRowItem
import com.budgetcircles.app.ui.theme.BudgetPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

private val editDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

/**
 * Mode-aware history list opened by swiping right on the main screen.
 * Tap any entry to edit its amount, note, category, sign, or custom date.
 */
@Composable
fun HistoryScreen(
    mode: AppMode,
    categories: List<BudgetCategory>,
    selectedFilterCategoryId: String?,
    groups: List<HistoryDateGroup>,
    totalCount: Int,
    onSelectFilterCategory: (String?) -> Unit,
    onUpdateTransaction: (
        transactionId: String,
        categoryId: String,
        amountCents: Long,
        isAddition: Boolean,
        note: String,
        timestampEpochMillis: Long
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
    var editingTransaction by remember { mutableStateOf<CircleTransaction?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(onBack) {
                var totalDx = 0f
                var handled = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        handled = false
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (handled) return@detectHorizontalDragGestures
                        totalDx += dragAmount
                        if (totalDx < -80f) {
                            handled = true
                            onBack()
                        }
                    }
                )
            }
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
    ) {
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(BudgetPalette.CardGlass)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = BudgetPalette.TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (mode == AppMode.BUDGET) "Transactions" else "Savings Contributions",
                    style = MaterialTheme.typography.titleLarge,
                    color = BudgetPalette.TextPrimary
                )
                Text(
                    text = if (mode == AppMode.BUDGET) {
                        "$totalCount budget entries · tap to edit"
                    } else {
                        "$totalCount savings contributions · tap to edit"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = BudgetPalette.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (categories.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "filter_all") {
                    FilterChip(
                        selected = selectedFilterCategoryId == null,
                        onClick = { onSelectFilterCategory(null) },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilterCategoryId == null,
                            borderColor = Color.White.copy(alpha = 0.14f),
                            selectedBorderColor = accent
                        )
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    val catColor = Color(cat.colorArgb)
                    val selected = selectedFilterCategoryId == cat.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilterCategory(if (selected) null else cat.id) },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = catColor.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color.White.copy(alpha = 0.14f),
                            selectedBorderColor = catColor
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (mode == AppMode.BUDGET) Icons.AutoMirrored.Rounded.ReceiptLong else Icons.Rounded.Savings,
                        contentDescription = null,
                        tint = BudgetPalette.TextMuted,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (mode == AppMode.BUDGET) "No transactions yet" else "No savings contributions yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = BudgetPalette.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (mode == AppMode.BUDGET) {
                            "Use the keypad to log purchases or refunds."
                        } else {
                            "Add contributions in Savings mode or via linked Budget categories."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BudgetPalette.TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp + navBarBottomDp)
            ) {
                groups.forEach { group ->
                    item(key = "header_${group.label}", contentType = "header") {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextSecondary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(
                        items = group.items,
                        key = { it.transaction.id },
                        contentType = { "tx" }
                    ) { row ->
                        TransactionCard(
                            row = row,
                            onEdit = { editingTransaction = row.transaction },
                            onDelete = { onDeleteTransaction(row.transaction.id) }
                        )
                    }
                }
            }
        }
    }

    editingTransaction?.let { tx ->
        EditTransactionSheet(
            transaction = tx,
            mode = mode,
            categories = categories,
            onDismiss = { editingTransaction = null },
            onDelete = {
                onDeleteTransaction(tx.id)
                editingTransaction = null
            },
            onSave = { catId, amountCents, isAddition, note, timestampMillis ->
                onUpdateTransaction(tx.id, catId, amountCents, isAddition, note, timestampMillis)
                editingTransaction = null
            }
        )
    }
}

@Composable
private fun TransactionCard(
    row: HistoryRowItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tx = row.transaction
    val catColor = Color(row.categoryColorArgb)

    val signedText = if (tx.isAddition) {
        "+${BudgetMath.formatCents(tx.amountCents)}"
    } else {
        "-${BudgetMath.formatCents(tx.amountCents)}"
    }
    val amountColor = if (tx.isAddition) BudgetPalette.AddEmerald else BudgetPalette.SubtractCoral

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(14.dp),
        color = BudgetPalette.CardGlass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIcons.iconFor(row.categoryIconKey),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = BudgetPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.isAutoLinkedTransfer) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BudgetPalette.AddEmerald.copy(alpha = 0.2f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowOutward,
                                    contentDescription = null,
                                    tint = BudgetPalette.AddEmerald,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "From Budget",
                                    fontSize = 9.sp,
                                    color = BudgetPalette.AddEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BudgetPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = row.formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = BudgetPalette.TextMuted
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = signedText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete entry",
                    tint = BudgetPalette.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTransactionSheet(
    transaction: CircleTransaction,
    mode: AppMode,
    categories: List<BudgetCategory>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (
        categoryId: String,
        amountCents: Long,
        isAddition: Boolean,
        note: String,
        timestampEpochMillis: Long
    ) -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val initialZoned = remember(transaction.timestampEpochMillis) {
        Instant.ofEpochMilli(transaction.timestampEpochMillis).atZone(zoneId)
    }

    var selectedCategoryId by remember { mutableStateOf(transaction.categoryId) }
    var amountText by remember {
        mutableStateOf(String.format("%.2f", transaction.amountCents / 100.0))
    }
    var isAddition by remember { mutableStateOf(transaction.isAddition) }
    var note by remember { mutableStateOf(transaction.note) }
    var selectedDateEpochDay by remember { mutableLongStateOf(initialZoned.toLocalDate().toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedCat = categories.find { it.id == selectedCategoryId }
    val accent = selectedCat?.let { Color(it.colorArgb) }
        ?: if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
    val parsedCents = (amountText.toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L).coerceAtLeast(0L)
    val selectedDate = LocalDate.ofEpochDay(selectedDateEpochDay)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (mode == AppMode.BUDGET) BudgetPalette.BudgetBgMid else BudgetPalette.SavingsBgMid
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (mode == AppMode.BUDGET) "Edit Transaction" else "Edit Contribution",
                    style = MaterialTheme.typography.titleLarge,
                    color = BudgetPalette.TextPrimary
                )
                TextButton(onClick = onDelete) {
                    Text("Delete", color = BudgetPalette.SubtractCoral, fontWeight = FontWeight.SemiBold)
                }
            }

            // Direction toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !isAddition,
                    onClick = { isAddition = false },
                    label = { Text(if (mode == AppMode.BUDGET) "− Subtract (Spend)" else "− Withdraw") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BudgetPalette.SubtractCoral.copy(alpha = 0.25f),
                        selectedLabelColor = BudgetPalette.TextPrimary,
                        containerColor = BudgetPalette.CardGlass,
                        labelColor = BudgetPalette.TextSecondary
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isAddition,
                    onClick = { isAddition = true },
                    label = { Text(if (mode == AppMode.BUDGET) "+ Add (Refund)" else "+ Contribute") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BudgetPalette.AddEmerald.copy(alpha = 0.25f),
                        selectedLabelColor = BudgetPalette.TextPrimary,
                        containerColor = BudgetPalette.CardGlass,
                        labelColor = BudgetPalette.TextSecondary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            // Amount
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    val dot = filtered.indexOf('.')
                    amountText = if (dot == -1) {
                        filtered.take(7)
                    } else {
                        filtered.substring(0, dot).take(7) + "." + filtered.substring(dot + 1).replace(".", "").take(2)
                    }
                },
                label = { Text("Amount ($)") },
                prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                    focusedTextColor = BudgetPalette.TextPrimary,
                    unfocusedTextColor = BudgetPalette.TextPrimary,
                    focusedLabelColor = accent,
                    unfocusedLabelColor = BudgetPalette.TextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text("Note") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                    focusedTextColor = BudgetPalette.TextPrimary,
                    unfocusedTextColor = BudgetPalette.TextPrimary,
                    focusedLabelColor = accent,
                    unfocusedLabelColor = BudgetPalette.TextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Category picker chips
            if (categories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = BudgetPalette.TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            val catColor = Color(cat.colorArgb)
                            val chosen = cat.id == selectedCategoryId
                            FilterChip(
                                selected = chosen,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.28f),
                                    selectedLabelColor = BudgetPalette.TextPrimary,
                                    containerColor = BudgetPalette.CardGlass,
                                    labelColor = BudgetPalette.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // Date selector + Today/Yesterday shortcuts
            Surface(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                color = BudgetPalette.CardGlass,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Date",
                            style = MaterialTheme.typography.labelSmall,
                            color = BudgetPalette.TextSecondary
                        )
                        Text(
                            text = selectedDate.format(editDateFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            color = BudgetPalette.TextPrimary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Change date",
                        tint = accent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val today = LocalDate.now()
                listOf("Today" to today, "Yesterday" to today.minusDays(1)).forEach { (label, d) ->
                    Surface(
                        onClick = { selectedDateEpochDay = d.toEpochDay() },
                        shape = RoundedCornerShape(10.dp),
                        color = BudgetPalette.CardGlass,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = BudgetPalette.TextPrimary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val newMillis = selectedDate
                        .atTime(initialZoned.toLocalTime())
                        .atZone(zoneId)
                        .toInstant()
                        .toEpochMilli()
                    onSave(selectedCategoryId, parsedCents, isAddition, note, newMillis)
                },
                enabled = parsedCents > 0L,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF041423)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Save Changes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDateEpochDay = Instant.ofEpochMilli(utcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
