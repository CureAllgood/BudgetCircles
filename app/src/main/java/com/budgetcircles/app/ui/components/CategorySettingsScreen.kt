package com.budgetcircles.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.CategoryMetrics
import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CategoryColorPalette
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.theme.BudgetPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToLong

private val settingsDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

/**
 * Category & Budget/Savings Manager opened by the top-right gear button (Slide 2).
 * Supports:
 * - Budget categories: enter Weekly or Monthly amount (auto-calculates the other) + optional "Link to Savings".
 * - Savings categories: choose Target Date (auto-calculates weekly/monthly pace) OR Recurring weekly/monthly contribution.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySettingsScreen(
    initialMode: AppMode,
    monthlyBudgetCapCents: Long,
    allocatedMonthlyCents: Long,
    weekResetDayOfWeek: Int,
    budgetMetrics: List<CategoryMetrics>,
    savingsMetrics: List<CategoryMetrics>,
    savingsCategories: List<BudgetCategory>,
    onUpdateBudgetProfile: (monthlyCapCents: Long, weekResetDayOfWeek: Int) -> Unit,
    onReplayTutorial: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onReorderCategories: (AppMode, List<String>) -> Unit,
    onSaveCategory: (BudgetCategory) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember(initialMode) { mutableStateOf(initialMode) }
    var editingCategory by remember { mutableStateOf<BudgetCategory?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var showBudgetProfileEditor by remember { mutableStateOf(false) }

    val savingsLookup = remember(savingsCategories) { savingsCategories.associateBy { it.id } }
    val activeList = if (activeTab == AppMode.BUDGET) budgetMetrics else savingsMetrics
    val accent = if (activeTab == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
    val resetDayLabel = if (weekResetDayOfWeek == 7) "Sundays" else "Mondays"

    Box(modifier = modifier.fillMaxSize()) {
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
        ) {
            // Top bar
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
                        text = "Categories & Amounts",
                        style = MaterialTheme.typography.titleLarge,
                        color = BudgetPalette.TextPrimary
                    )
                    Text(
                        text = "Weekly resets $resetDayLabel · Monthly resets 1st",
                        style = MaterialTheme.typography.labelSmall,
                        color = BudgetPalette.TextSecondary
                    )
                }
                IconButton(
                    onClick = onReplayTutorial,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(BudgetPalette.CardGlass)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = "Replay gesture tutorial",
                        tint = BudgetPalette.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Monthly Budget Cap & Allocation Summary Card
            Surface(
                onClick = { showBudgetProfileEditor = true },
                shape = RoundedCornerShape(14.dp),
                color = BudgetPalette.CardGlass,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (monthlyBudgetCapCents > 0L) {
                                    "Monthly Budget: ${BudgetMath.formatWholeOrExactCents(monthlyBudgetCapCents)}"
                                } else {
                                    "Set Monthly Budget Cap"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = BudgetPalette.TextPrimary
                            )
                            val allocText = if (monthlyBudgetCapCents > 0L) {
                                val diff = monthlyBudgetCapCents - allocatedMonthlyCents
                                if (diff >= 0L) {
                                    "Allocated ${BudgetMath.formatWholeOrExactCents(allocatedMonthlyCents)} · ${BudgetMath.formatWholeOrExactCents(diff)} unallocated"
                                } else {
                                    "Allocated ${BudgetMath.formatWholeOrExactCents(allocatedMonthlyCents)} · ${BudgetMath.formatWholeOrExactCents(-diff)} over cap"
                                }
                            } else {
                                "Total allocated: ${BudgetMath.formatWholeOrExactCents(allocatedMonthlyCents)}/mo"
                            }
                            Text(
                                text = allocText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monthlyBudgetCapCents > 0L && allocatedMonthlyCents > monthlyBudgetCapCents) {
                                    BudgetPalette.SubtractCoral
                                } else {
                                    BudgetPalette.TextSecondary
                                }
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit monthly budget cap",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (monthlyBudgetCapCents > 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val progress = (allocatedMonthlyCents.toFloat() / monthlyBudgetCapCents.toFloat()).coerceIn(0f, 1f)
                        val over = allocatedMonthlyCents > monthlyBudgetCapCents
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (over) BudgetPalette.SubtractCoral else accent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // CSV Backup & Restore Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(12.dp),
                    color = BudgetPalette.CardGlass,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Export CSV",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextPrimary
                        )
                    }
                }

                Surface(
                    onClick = onImportCsv,
                    shape = RoundedCornerShape(12.dp),
                    color = BudgetPalette.CardGlass,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = null,
                            tint = BudgetPalette.AddEmerald,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Import CSV",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mode Tabs: Budget vs Savings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeTabButton(
                    label = "Budget (${budgetMetrics.size})",
                    selected = activeTab == AppMode.BUDGET,
                    accent = BudgetPalette.BudgetAccent,
                    onClick = { activeTab = AppMode.BUDGET },
                    modifier = Modifier.weight(1f)
                )
                ModeTabButton(
                    label = "Savings (${savingsMetrics.size})",
                    selected = activeTab == AppMode.SAVINGS,
                    accent = BudgetPalette.SavingsAccent,
                    onClick = { activeTab = AppMode.SAVINGS },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val haptic = LocalHapticFeedback.current
            val rowHeightPx = with(LocalDensity.current) { 80.dp.toPx() }
            val reorderList = remember { mutableStateListOf<CategoryMetrics>() }
            var draggingId by remember { mutableStateOf<String?>(null) }
            var draggingOffsetY by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(activeList, activeTab) {
                if (draggingId == null) {
                    reorderList.clear()
                    reorderList.addAll(activeList)
                }
            }

            if (reorderList.size > 1) {
                Text(
                    text = "Drag ≡ handle to reorder categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = BudgetPalette.TextMuted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp + navBarBottomDp)
            ) {
                itemsIndexed(reorderList, key = { _, it -> it.category.id }) { _, item ->
                    val isDragging = draggingId == item.category.id
                    SettingsCategoryCard(
                        metrics = item,
                        linkedSavingsName = item.category.linkedSavingsCategoryId?.let { savingsLookup[it]?.name },
                        isDragging = isDragging,
                        onEdit = {
                            isCreatingNew = false
                            editingCategory = item.category
                        },
                        onDelete = { onDeleteCategory(item.category.id) },
                        dragHandleModifier = Modifier.pointerInput(item.category.id, activeTab) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingId = item.category.id
                                    draggingOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    val newOrder = reorderList.map { it.category.id }
                                    draggingId = null
                                    draggingOffsetY = 0f
                                    onReorderCategories(activeTab, newOrder)
                                },
                                onDragCancel = {
                                    draggingId = null
                                    draggingOffsetY = 0f
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    draggingOffsetY += dragAmount
                                    val currentIdx = reorderList.indexOfFirst { it.category.id == item.category.id }
                                    if (currentIdx == -1) return@detectVerticalDragGestures
                                    if (draggingOffsetY > rowHeightPx * 0.65f && currentIdx < reorderList.lastIndex) {
                                        val moved = reorderList.removeAt(currentIdx)
                                        reorderList.add(currentIdx + 1, moved)
                                        draggingOffsetY -= rowHeightPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (draggingOffsetY < -rowHeightPx * 0.65f && currentIdx > 0) {
                                        val moved = reorderList.removeAt(currentIdx)
                                        reorderList.add(currentIdx - 1, moved)
                                        draggingOffsetY += rowHeightPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            )
                        },
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = draggingOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                }
                            }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                isCreatingNew = true
                val nextColor = CategoryColorPalette.swatches[
                    activeList.size % CategoryColorPalette.swatches.size
                ]
                editingCategory = BudgetCategory(
                    id = UUID.randomUUID().toString(),
                    name = "",
                    iconKey = if (activeTab == AppMode.BUDGET) "shopping" else "savings",
                    colorArgb = nextColor,
                    mode = activeTab,
                    inputPeriod = AmountInputPeriod.WEEKLY,
                    weeklyAmountCents = 50_00L,
                    monthlyAmountCents = BudgetMath.monthlyFromWeekly(50_00L),
                    savingsGoalMode = if (activeTab == AppMode.SAVINGS) {
                        SavingsGoalMode.TARGET_DATE
                    } else {
                        SavingsGoalMode.RECURRING
                    },
                    targetTotalCents = 1000_00L,
                    targetDateEpochDay = LocalDate.now().plusMonths(6).toEpochDay()
                )
            },
            containerColor = accent,
            contentColor = Color(0xFF041423),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add category"
            )
        }
    }

    editingCategory?.let { cat ->
        val existingSaved = savingsMetrics.find { it.category.id == cat.id }?.totalSavedAllTimeCents ?: 0L
        CategoryEditorSheet(
            initialCategory = cat,
            isNew = isCreatingNew,
            alreadySavedCents = existingSaved,
            savingsCategories = savingsCategories,
            onDismiss = { editingCategory = null },
            onConfirm = { updated ->
                onSaveCategory(updated)
                editingCategory = null
            }
        )
    }

    if (showBudgetProfileEditor) {
        BudgetProfileEditorSheet(
            initialCapCents = monthlyBudgetCapCents,
            initialResetDay = weekResetDayOfWeek,
            onDismiss = { showBudgetProfileEditor = false },
            onSave = { newCap, newDay ->
                onUpdateBudgetProfile(newCap, newDay)
                showBudgetProfileEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetProfileEditorSheet(
    initialCapCents: Long,
    initialResetDay: Int,
    onDismiss: () -> Unit,
    onSave: (Long, Int) -> Unit
) {
    var capText by remember { mutableStateOf(formatInputDollars(initialCapCents)) }
    var resetDay by remember { mutableIntStateOf(initialResetDay) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BudgetPalette.BudgetBgMid
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Monthly Budget & Reset Day",
                style = MaterialTheme.typography.titleLarge,
                color = BudgetPalette.TextPrimary
            )

            OutlinedTextField(
                value = capText,
                onValueChange = { capText = sanitizeDecimalInput(it) },
                label = { Text("Monthly Budget Cap ($)") },
                prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BudgetPalette.BudgetAccent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedTextColor = BudgetPalette.TextPrimary,
                    unfocusedTextColor = BudgetPalette.TextPrimary,
                    focusedLabelColor = BudgetPalette.BudgetAccent,
                    unfocusedLabelColor = BudgetPalette.TextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Weekly Circle Resets Every",
                    style = MaterialTheme.typography.labelLarge,
                    color = BudgetPalette.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = resetDay == 1,
                        onClick = { resetDay = 1 },
                        label = { Text("Monday") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BudgetPalette.BudgetAccent.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = resetDay == 7,
                        onClick = { resetDay = 7 },
                        label = { Text("Sunday") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BudgetPalette.BudgetAccent.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Button(
                onClick = { onSave(parseDollarsToCents(capText), resetDay) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BudgetPalette.BudgetAccent,
                    contentColor = Color(0xFF041423)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Save Budget Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.24f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.7f)) else null,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) BudgetPalette.TextPrimary else BudgetPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    metrics: CategoryMetrics,
    linkedSavingsName: String?,
    isDragging: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    dragHandleModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val cat = metrics.category
    val catColor = Color(cat.colorArgb)

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = if (isDragging) catColor.copy(alpha = 0.24f) else BudgetPalette.CardGlass,
        border = BorderStroke(if (isDragging) 2.dp else 1.dp, catColor.copy(alpha = if (isDragging) 0.9f else 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Touch Drag Handle
            Box(
                modifier = dragHandleModifier
                    .size(34.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = if (isDragging) catColor else BudgetPalette.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIcons.iconFor(cat.iconKey),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cat.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = BudgetPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val detailLine = if (cat.mode == AppMode.BUDGET && cat.isFixedBill) {
                    val autoStr = cat.autoDeductDayOfMonth?.let { " · Auto day $it" } ?: ""
                    "Fixed ${BudgetMath.formatWholeOrExactCents(cat.monthlyAmountCents)}/mo$autoStr"
                } else if (cat.mode == AppMode.BUDGET) {
                    "${BudgetMath.formatWholeOrExactCents(cat.weeklyAmountCents)}/wk · ${BudgetMath.formatWholeOrExactCents(cat.monthlyAmountCents)}/mo"
                } else if (cat.savingsGoalMode == SavingsGoalMode.TARGET_DATE && cat.targetDateEpochDay != null) {
                    val dateStr = LocalDate.ofEpochDay(cat.targetDateEpochDay).format(settingsDateFormatter)
                    "Goal ${BudgetMath.formatWholeOrExactCents(cat.targetTotalCents)} by $dateStr"
                } else {
                    "Recurring ${BudgetMath.formatWholeOrExactCents(cat.weeklyAmountCents)}/wk · ${BudgetMath.formatWholeOrExactCents(cat.monthlyAmountCents)}/mo"
                }
                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BudgetPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (cat.mode == AppMode.SAVINGS && cat.savingsGoalMode == SavingsGoalMode.TARGET_DATE) {
                    Text(
                        text = "Auto pace: ${BudgetMath.formatCents(metrics.weekTargetCents)}/wk · ${BudgetMath.formatCents(metrics.monthTargetCents)}/mo",
                        style = MaterialTheme.typography.labelSmall,
                        color = BudgetPalette.SavingsAccent
                    )
                }

                if (cat.mode == AppMode.BUDGET && linkedSavingsName != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowOutward,
                            contentDescription = null,
                            tint = BudgetPalette.AddEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Linked to Savings: $linkedSavingsName",
                            style = MaterialTheme.typography.labelSmall,
                            color = BudgetPalette.AddEmerald
                        )
                    }
                }
            }

            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit category",
                    tint = BudgetPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete category",
                    tint = BudgetPalette.SubtractCoral.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryEditorSheet(
    initialCategory: BudgetCategory,
    isNew: Boolean,
    alreadySavedCents: Long,
    savingsCategories: List<BudgetCategory>,
    onDismiss: () -> Unit,
    onConfirm: (BudgetCategory) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory.name) }
    var iconKey by remember { mutableStateOf(initialCategory.iconKey) }
    var colorArgb by remember { mutableLongStateOf(initialCategory.colorArgb) }

    // Budget / Recurring Savings input period + amount string
    var inputPeriod by remember { mutableStateOf(initialCategory.inputPeriod) }
    var recurringAmountText by remember {
        val initialCents = if (initialCategory.inputPeriod == AmountInputPeriod.WEEKLY) {
            initialCategory.weeklyAmountCents
        } else {
            initialCategory.monthlyAmountCents
        }
        mutableStateOf(formatInputDollars(initialCents))
    }

    // Savings Goal mode: Target Date vs Recurring
    var savingsGoalMode by remember { mutableStateOf(initialCategory.savingsGoalMode) }
    var targetTotalText by remember { mutableStateOf(formatInputDollars(initialCategory.targetTotalCents)) }
    var targetDateEpochDay by remember {
        mutableLongStateOf(initialCategory.targetDateEpochDay ?: LocalDate.now().plusMonths(6).toEpochDay())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    // Budget -> Savings link & Fixed Monthly Bill settings
    var linkedSavingsId by remember { mutableStateOf(initialCategory.linkedSavingsCategoryId) }
    var isFixedBill by remember { mutableStateOf(initialCategory.isFixedBill) }
    var autoDeductEnabled by remember { mutableStateOf(initialCategory.autoDeductDayOfMonth != null) }
    var autoDeductDay by remember { mutableIntStateOf(initialCategory.autoDeductDayOfMonth ?: 1) }

    val selectedColor = Color(colorArgb)
    val parsedRecurringCents = parseDollarsToCents(recurringAmountText)
    val computedWeeklyCents = if (inputPeriod == AmountInputPeriod.WEEKLY) {
        parsedRecurringCents
    } else {
        BudgetMath.weeklyFromMonthly(parsedRecurringCents)
    }
    val computedMonthlyCents = if (inputPeriod == AmountInputPeriod.MONTHLY) {
        parsedRecurringCents
    } else {
        BudgetMath.monthlyFromWeekly(parsedRecurringCents)
    }

    val parsedTargetTotalCents = parseDollarsToCents(targetTotalText)
    val targetDate = LocalDate.ofEpochDay(targetDateEpochDay)
    val (autoDateWeekly, autoDateMonthly) = BudgetMath.previewTargetDatePace(
        targetTotalCents = parsedTargetTotalCents,
        alreadySavedCents = alreadySavedCents,
        targetDate = targetDate
    )

    val canSave = name.isNotBlank() && when {
        initialCategory.mode == AppMode.BUDGET -> parsedRecurringCents > 0L
        savingsGoalMode == SavingsGoalMode.TARGET_DATE -> parsedTargetTotalCents > 0L
        else -> parsedRecurringCents > 0L
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (initialCategory.mode == AppMode.BUDGET) {
            BudgetPalette.BudgetBgMid
        } else {
            BudgetPalette.SavingsBgMid
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = when {
                    isNew && initialCategory.mode == AppMode.BUDGET -> "New Budget Category"
                    isNew && initialCategory.mode == AppMode.SAVINGS -> "New Savings Goal"
                    initialCategory.mode == AppMode.BUDGET -> "Edit Budget Category"
                    else -> "Edit Savings Goal"
                },
                style = MaterialTheme.typography.titleLarge,
                color = BudgetPalette.TextPrimary
            )

            // Name Field
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36) },
                label = { Text("Category Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = selectedColor,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedTextColor = BudgetPalette.TextPrimary,
                    unfocusedTextColor = BudgetPalette.TextPrimary,
                    focusedLabelColor = selectedColor,
                    unfocusedLabelColor = BudgetPalette.TextSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Savings Goal Type Selector (Target Date vs Recurring Contribution)
            if (initialCategory.mode == AppMode.SAVINGS) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "How should this savings goal calculate targets?",
                        style = MaterialTheme.typography.labelLarge,
                        color = BudgetPalette.TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = savingsGoalMode == SavingsGoalMode.TARGET_DATE,
                            onClick = { savingsGoalMode = SavingsGoalMode.TARGET_DATE },
                            label = { Text("Target Date") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedColor.copy(alpha = 0.25f),
                                selectedLabelColor = BudgetPalette.TextPrimary,
                                containerColor = BudgetPalette.CardGlass,
                                labelColor = BudgetPalette.TextSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = savingsGoalMode == SavingsGoalMode.RECURRING,
                            onClick = { savingsGoalMode = SavingsGoalMode.RECURRING },
                            label = { Text("Weekly / Monthly") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedColor.copy(alpha = 0.25f),
                                selectedLabelColor = BudgetPalette.TextPrimary,
                                containerColor = BudgetPalette.CardGlass,
                                labelColor = BudgetPalette.TextSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Amount configuration
            if (initialCategory.mode == AppMode.SAVINGS && savingsGoalMode == SavingsGoalMode.TARGET_DATE) {
                OutlinedTextField(
                    value = targetTotalText,
                    onValueChange = { targetTotalText = sanitizeDecimalInput(it) },
                    label = { Text("Total Savings Goal ($)") },
                    prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = selectedColor,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = BudgetPalette.TextPrimary,
                        unfocusedTextColor = BudgetPalette.TextPrimary,
                        focusedLabelColor = selectedColor,
                        unfocusedLabelColor = BudgetPalette.TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Target Date Picker Row + Quick Chips
                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = BudgetPalette.CardGlass,
                    border = BorderStroke(1.dp, selectedColor.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Target Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = BudgetPalette.TextSecondary
                            )
                            Text(
                                text = targetDate.format(settingsDateFormatter),
                                style = MaterialTheme.typography.titleMedium,
                                color = BudgetPalette.TextPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Pick target date",
                            tint = selectedColor
                        )
                    }
                }

                // Quick date presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "+3 mo" to LocalDate.now().plusMonths(3),
                        "+6 mo" to LocalDate.now().plusMonths(6),
                        "+1 yr" to LocalDate.now().plusYears(1)
                    ).forEach { (label, presetDate) ->
                        Surface(
                            onClick = { targetDateEpochDay = presetDate.toEpochDay() },
                            shape = RoundedCornerShape(10.dp),
                            color = BudgetPalette.CardGlass,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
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

                // Live auto-calculated pace preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BudgetPalette.SavingsAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, BudgetPalette.SavingsAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Auto-calculated savings pace",
                            style = MaterialTheme.typography.labelMedium,
                            color = BudgetPalette.SavingsAccent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${BudgetMath.formatCents(autoDateWeekly)} / week  ·  ${BudgetMath.formatCents(autoDateMonthly)} / month",
                            style = MaterialTheme.typography.titleMedium,
                            color = BudgetPalette.TextPrimary
                        )
                    }
                }
            } else {
                // Weekly or Monthly amount entry -> auto-calculates the other
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = inputPeriod == AmountInputPeriod.WEEKLY,
                        onClick = {
                            if (inputPeriod != AmountInputPeriod.WEEKLY) {
                                inputPeriod = AmountInputPeriod.WEEKLY
                                recurringAmountText = formatInputDollars(computedWeeklyCents)
                            }
                        },
                        label = { Text("Enter Weekly") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedColor.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = inputPeriod == AmountInputPeriod.MONTHLY,
                        onClick = {
                            if (inputPeriod != AmountInputPeriod.MONTHLY) {
                                inputPeriod = AmountInputPeriod.MONTHLY
                                recurringAmountText = formatInputDollars(computedMonthlyCents)
                            }
                        },
                        label = { Text("Enter Monthly") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedColor.copy(alpha = 0.25f),
                            selectedLabelColor = BudgetPalette.TextPrimary,
                            containerColor = BudgetPalette.CardGlass,
                            labelColor = BudgetPalette.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = recurringAmountText,
                    onValueChange = { recurringAmountText = sanitizeDecimalInput(it) },
                    label = {
                        val periodWord = if (inputPeriod == AmountInputPeriod.WEEKLY) "Weekly" else "Monthly"
                        val kindWord = if (initialCategory.mode == AppMode.BUDGET) "Budget" else "Contribution Goal"
                        Text("$periodWord $kindWord ($)")
                    },
                    prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = selectedColor,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = BudgetPalette.TextPrimary,
                        unfocusedTextColor = BudgetPalette.TextPrimary,
                        focusedLabelColor = selectedColor,
                        unfocusedLabelColor = BudgetPalette.TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val autoText = if (inputPeriod == AmountInputPeriod.WEEKLY) {
                    "Auto monthly equivalent: ${BudgetMath.formatCents(computedMonthlyCents)} / month"
                } else {
                    "Auto weekly equivalent: ${BudgetMath.formatCents(computedWeeklyCents)} / week"
                }
                Text(
                    text = autoText,
                    style = MaterialTheme.typography.labelMedium,
                    color = selectedColor
                )
            }

            // Fixed Monthly Bill + optional Auto-Deduct Day (Budget mode)
            if (initialCategory.mode == AppMode.BUDGET) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BudgetPalette.CardGlass,
                    border = BorderStroke(
                        1.dp,
                        if (isFixedBill) selectedColor.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fixed Monthly Bill",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BudgetPalette.TextPrimary
                                )
                                Text(
                                    text = "Excluded from weekly ring & daily safe-to-spend so rent/bills don't skew everyday spending.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BudgetPalette.TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isFixedBill,
                                onCheckedChange = { checked ->
                                    isFixedBill = checked
                                    if (checked && inputPeriod != AmountInputPeriod.MONTHLY) {
                                        inputPeriod = AmountInputPeriod.MONTHLY
                                        recurringAmountText = formatInputDollars(computedMonthlyCents)
                                    }
                                    if (!checked) autoDeductEnabled = false
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = selectedColor)
                            )
                        }

                        if (isFixedBill) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Deduct Each Month",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BudgetPalette.TextPrimary
                                    )
                                    Text(
                                        text = "Automatically logs this bill once per month on its due day.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BudgetPalette.TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = autoDeductEnabled,
                                    onCheckedChange = { autoDeductEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = selectedColor)
                                )
                            }

                            if (autoDeductEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Due day of month",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BudgetPalette.TextSecondary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { autoDeductDay = (autoDeductDay - 1).coerceIn(1, 31) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.25f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = "Earlier day",
                                                tint = BudgetPalette.TextPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "Day $autoDeductDay",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = selectedColor,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                        IconButton(
                                            onClick = { autoDeductDay = (autoDeductDay + 1).coerceIn(1, 31) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.25f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Later day",
                                                tint = BudgetPalette.TextPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1 to "1st", 15 to "15th", 28 to "28th").forEach { (day, label) ->
                                        val picked = autoDeductDay == day
                                        Surface(
                                            onClick = { autoDeductDay = day },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (picked) selectedColor.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.2f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (picked) selectedColor else Color.White.copy(alpha = 0.14f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 6.dp),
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
                            }
                        }
                    }
                }

                // Explicit "Link to Savings" option for Budget categories
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Link to Savings Category (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = BudgetPalette.TextPrimary
                    )
                    Text(
                        text = "When linked, subtracting from this budget automatically adds that amount to Savings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BudgetPalette.TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = linkedSavingsId == null,
                                onClick = { linkedSavingsId = null },
                                label = { Text("None") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BudgetPalette.BudgetAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = BudgetPalette.TextPrimary,
                                    containerColor = BudgetPalette.CardGlass,
                                    labelColor = BudgetPalette.TextSecondary
                                )
                            )
                        }
                        items(savingsCategories, key = { it.id }) { savCat ->
                            val isLinked = linkedSavingsId == savCat.id
                            val savColor = Color(savCat.colorArgb)
                            FilterChip(
                                selected = isLinked,
                                onClick = { linkedSavingsId = savCat.id },
                                label = { Text(savCat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = savColor.copy(alpha = 0.28f),
                                    selectedLabelColor = BudgetPalette.TextPrimary,
                                    containerColor = BudgetPalette.CardGlass,
                                    labelColor = BudgetPalette.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // Color Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Circle Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = BudgetPalette.TextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(CategoryColorPalette.swatches) { swatch ->
                        val isChosen = swatch == colorArgb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (isChosen) 3.dp else 1.dp,
                                    color = if (isChosen) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = swatch },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color(0xFF041423),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelLarge,
                    color = BudgetPalette.TextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CategoryIcons.all, key = { it.key }) { opt ->
                        val isChosen = opt.key == iconKey
                        Surface(
                            onClick = { iconKey = opt.key },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChosen) selectedColor.copy(alpha = 0.28f) else BudgetPalette.CardGlass,
                            border = BorderStroke(
                                width = if (isChosen) 2.dp else 1.dp,
                                color = if (isChosen) selectedColor else Color.White.copy(alpha = 0.14f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = opt.icon,
                                    contentDescription = opt.label,
                                    tint = if (isChosen) selectedColor else BudgetPalette.TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BudgetPalette.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Save button
            Button(
                onClick = {
                    val savedCategory = initialCategory.copy(
                        name = name.trim(),
                        iconKey = iconKey,
                        colorArgb = colorArgb,
                        inputPeriod = inputPeriod,
                        weeklyAmountCents = computedWeeklyCents,
                        monthlyAmountCents = computedMonthlyCents,
                        savingsGoalMode = if (initialCategory.mode == AppMode.SAVINGS) {
                            savingsGoalMode
                        } else {
                            SavingsGoalMode.RECURRING
                        },
                        targetTotalCents = if (initialCategory.mode == AppMode.SAVINGS && savingsGoalMode == SavingsGoalMode.TARGET_DATE) {
                            parsedTargetTotalCents
                        } else {
                            0L
                        },
                        targetDateEpochDay = if (initialCategory.mode == AppMode.SAVINGS && savingsGoalMode == SavingsGoalMode.TARGET_DATE) {
                            targetDateEpochDay
                        } else {
                            null
                        },
                        linkedSavingsCategoryId = if (initialCategory.mode == AppMode.BUDGET) {
                            linkedSavingsId
                        } else {
                            null
                        },
                        isFixedBill = initialCategory.mode == AppMode.BUDGET && isFixedBill,
                        autoDeductDayOfMonth = if (initialCategory.mode == AppMode.BUDGET && isFixedBill && autoDeductEnabled) {
                            autoDeductDay
                        } else {
                            null
                        }
                    )
                    onConfirm(savedCategory)
                },
                enabled = canSave,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = selectedColor,
                    contentColor = Color(0xFF041423)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (isNew) "Add Category" else "Save Changes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = targetDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            val picked = Instant.ofEpochMilli(utcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            targetDateEpochDay = picked.toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun formatInputDollars(cents: Long): String {
    if (cents <= 0L) return ""
    return if (cents % 100L == 0L) {
        (cents / 100L).toString()
    } else {
        String.format("%.2f", cents / 100.0)
    }
}

private fun sanitizeDecimalInput(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    if (firstDot == -1) return filtered.take(7)
    val intPart = filtered.substring(0, firstDot).take(7)
    val decPart = filtered.substring(firstDot + 1).replace(".", "").take(2)
    return "$intPart.$decPart"
}

private fun parseDollarsToCents(input: String): Long {
    val parsed = input.toDoubleOrNull() ?: return 0L
    if (parsed <= 0.0) return 0L
    return (parsed * 100.0).roundToLong()
}
