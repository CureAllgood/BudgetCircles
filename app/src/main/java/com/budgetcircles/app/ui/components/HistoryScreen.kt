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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.HistoryRowItem
import com.budgetcircles.app.ui.theme.BudgetPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

/**
 * Mode-aware history list opened by swiping right on the main screen:
 * - In Budget mode: shows Budget purchase & adjustment Transactions.
 * - In Savings mode: shows Savings Contributions (NOT all budget transactions).
 * Swipe left or tap back arrow to return to the circles.
 */
@Composable
fun HistoryScreen(
    mode: AppMode,
    categories: List<BudgetCategory>,
    selectedFilterCategoryId: String?,
    items: List<HistoryRowItem>,
    onSelectFilterCategory: (String?) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
    val today = remember { LocalDate.now() }
    val zoneId = remember { ZoneId.systemDefault() }

    val groupedByDate = remember(items) {
        items.groupBy { row ->
            BudgetMath.toLocalDate(row.transaction.timestampEpochMillis, zoneId)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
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
                        "${items.size} budget entries · swipe left to return"
                    } else {
                        "${items.size} savings contributions · swipe left to return"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = BudgetPalette.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Category Filter Chips
        if (categories.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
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
                        onClick = {
                            onSelectFilterCategory(if (selected) null else cat.id)
                        },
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

        if (items.isEmpty()) {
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
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                groupedByDate.forEach { (date, dayItems) ->
                    item(key = "header_$date") {
                        val headerText = when (date) {
                            today -> "Today"
                            today.minusDays(1) -> "Yesterday"
                            else -> date.format(headerDateFormatter)
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextSecondary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(dayItems, key = { it.transaction.id }) { row ->
                        TransactionCard(
                            row = row,
                            zoneId = zoneId,
                            onDelete = { onDeleteTransaction(row.transaction.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(
    row: HistoryRowItem,
    zoneId: ZoneId,
    onDelete: () -> Unit
) {
    val tx = row.transaction
    val catColor = Color(row.categoryColorArgb)
    val timeText = Instant.ofEpochMilli(tx.timestampEpochMillis)
        .atZone(zoneId)
        .toLocalTime()
        .format(timeFormatter)

    val signedText = if (tx.isAddition) {
        "+${BudgetMath.formatCents(tx.amountCents)}"
    } else {
        "-${BudgetMath.formatCents(tx.amountCents)}"
    }
    val amountColor = if (tx.isAddition) BudgetPalette.AddEmerald else BudgetPalette.SubtractCoral

    Surface(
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
                    text = timeText,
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
