package com.budgetcircles.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.CategoryMetrics
import com.budgetcircles.app.domain.RingSummary
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.CategoryBillFilter
import com.budgetcircles.app.model.CategorySortOption
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.theme.BudgetPalette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Main Opening Screen pane (also the Left Half on Galaxy Z Fold 8 inner screen).
 *
 * Includes a compact Filter Cone button hiding Sort (Custom, High-to-Low, Low-to-High, A-Z)
 * and Fixed vs Flexible Bill filters, while keeping GPU-accelerated 120 FPS swipe-up motion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CirclesDashboardPane(
    mode: AppMode,
    outerTimeframe: Timeframe,
    outerRing: RingSummary,
    innerRing: RingSummary,
    dailySafeToSpendCents: Long,
    metrics: List<CategoryMetrics>,
    totalUnfilteredCount: Int,
    selectedCategoryId: String?,
    sortOption: CategorySortOption,
    billFilter: CategoryBillFilter,
    isExpanded: Boolean,
    isDualPaneFold: Boolean,
    onSwapRings: () -> Unit,
    onCenterTapped: () -> Unit,
    onToggleExpanded: (Boolean) -> Unit,
    onCategoryClicked: (String) -> Unit,
    onSetSortAndFilter: (CategorySortOption, CategoryBillFilter) -> Unit,
    onSwipeLeftToggleMode: () -> Unit,
    onSwipeRightOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var showFilterSheet by remember { mutableStateOf(false) }

    val hasActiveFilterOrSort = sortOption != CategorySortOption.CUSTOM ||
        (mode == AppMode.BUDGET && billFilter != CategoryBillFilter.ALL)

    val expandProgressState = animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "expandProgress"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isExpanded) {
                var totalDx = 0f
                var totalDy = 0f
                var gestureHandled = false
                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                        gestureHandled = false
                    },
                    onDragEnd = {
                        totalDx = 0f
                        totalDy = 0f
                        gestureHandled = false
                    },
                    onDragCancel = {
                        totalDx = 0f
                        totalDy = 0f
                        gestureHandled = false
                    },
                    onDrag = { _, dragAmount ->
                        if (gestureHandled) return@detectDragGestures
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                        val threshold = 72f

                        if (abs(totalDx) > threshold && abs(totalDx) > abs(totalDy) * 1.25f) {
                            gestureHandled = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (totalDx < 0f) {
                                onSwipeLeftToggleMode()
                            } else {
                                onSwipeRightOpenHistory()
                            }
                        } else if (abs(totalDy) > threshold && abs(totalDy) > abs(totalDx) * 1.25f) {
                            gestureHandled = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (totalDy < 0f && !isExpanded) {
                                onToggleExpanded(true)
                            } else if (totalDy > 0f && isExpanded) {
                                onToggleExpanded(false)
                            }
                        }
                    }
                )
            }
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
    ) {
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val availableWidth = maxWidth
        val availableHeight = maxHeight

        val fullCircleSize = minOf(
            availableWidth - 36.dp,
            (availableHeight * 0.44f).coerceIn(190.dp, 280.dp)
        )
        val miniCircleSize = 58.dp

        val fullCirclePx = with(density) { fullCircleSize.toPx() }
        val miniScale = (with(density) { miniCircleSize.toPx() } / fullCirclePx).coerceIn(0.15f, 1f)

        val collapsedCircleX = with(density) {
            ((availableWidth - fullCircleSize) / 2f).coerceAtLeast(0.dp).toPx()
        }
        val collapsedCircleY = with(density) { 56.dp.toPx() }
        val expandedCircleY = with(density) { 2.dp.toPx() }

        val expandedListTopDp = 74.dp
        val collapsedListExtraDp = (56.dp + fullCircleSize + 18.dp) - expandedListTopDp
        val collapsedListExtraPx = with(density) { collapsedListExtraDp.toPx() }

        DashboardTopBar(
            mode = mode,
            outerTimeframe = outerTimeframe,
            outerRing = outerRing,
            dailySafeToSpendCents = dailySafeToSpendCents,
            isExpanded = isExpanded,
            onSwapRings = onSwapRings,
            onSwipeLeftToggleMode = onSwipeLeftToggleMode,
            onSwipeRightOpenHistory = onSwipeRightOpenHistory,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.TopCenter)
        )

        ConcentricBudgetCircles(
            outerRing = outerRing,
            innerRing = innerRing,
            size = fullCircleSize,
            expandProgress = { expandProgressState.value },
            isMiniInteractive = isExpanded,
            showTapKeypadHint = !isDualPaneFold,
            onRingsTapped = onSwapRings,
            onCenterTapped = {
                if (isExpanded) {
                    onToggleExpanded(false)
                } else {
                    onCenterTapped()
                }
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .graphicsLayer {
                    val p = expandProgressState.value
                    transformOrigin = TransformOrigin(0f, 0f)
                    val s = 1f + (miniScale - 1f) * p
                    scaleX = s
                    scaleY = s
                    translationX = collapsedCircleX * (1f - p)
                    translationY = collapsedCircleY + (expandedCircleY - collapsedCircleY) * p
                }
        )

        // Category List Section
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = expandedListTopDp)
                .offset {
                    val y = ((1f - expandProgressState.value) * collapsedListExtraPx).roundToInt()
                    IntOffset(0, y)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val timeframeWord = if (outerTimeframe == Timeframe.WEEK) "week" else "month"
                val accent = if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleExpanded(!isExpanded) }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    val headerTitle = when {
                        mode == AppMode.SAVINGS -> "Savings Goals"
                        billFilter == CategoryBillFilter.FLEXIBLE -> "Flexible Budget"
                        billFilter == CategoryBillFilter.FIXED -> "Fixed Bills"
                        else -> "Categories"
                    }
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = BudgetPalette.TextSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        contentDescription = if (isExpanded) "Collapse category list" else "Expand category list",
                        tint = BudgetPalette.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (mode == AppMode.BUDGET) "$ left for $timeframeWord" else "$ saved ($timeframeWord)",
                        style = MaterialTheme.typography.labelMedium,
                        color = BudgetPalette.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSwapRings() }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))

                    // Filter Cone button (hides High-to-Low, Low-to-High, Fixed vs Flexible, Alphabetical)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasActiveFilterOrSort) accent.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable { showFilterSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterAlt,
                            contentDescription = "Sort and filter categories",
                            tint = if (hasActiveFilterOrSort) accent else BudgetPalette.TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        if (hasActiveFilterOrSort) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (metrics.isEmpty()) {
                if (totalUnfilteredCount > 0 && mode == AppMode.BUDGET && billFilter != CategoryBillFilter.ALL) {
                    EmptyFilteredCard(
                        billFilter = billFilter,
                        onClearFilter = { onSetSortAndFilter(sortOption, CategoryBillFilter.ALL) }
                    )
                } else {
                    EmptyCategoriesCard(
                        mode = mode,
                        onOpenSettings = onOpenSettings
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val sheetNestedScroll = remember(isExpanded, onToggleExpanded) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!isExpanded && available.y < -14f) {
                                onToggleExpanded(true)
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource
                        ): Offset {
                            val atTop = listState.firstVisibleItemIndex == 0 &&
                                listState.firstVisibleItemScrollOffset == 0
                            if (isExpanded && atTop && available.y > 24f) {
                                onToggleExpanded(false)
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(sheetNestedScroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(
                        bottom = (if (isExpanded) 16.dp else collapsedListExtraDp + 16.dp) + navBarBottomDp
                    )
                ) {
                    items(
                        items = metrics,
                        key = { it.category.id },
                        contentType = { it.category.mode }
                    ) { item ->
                        CategoryBudgetRow(
                            metrics = item,
                            outerTimeframe = outerTimeframe,
                            isSelected = isDualPaneFold && item.category.id == selectedCategoryId,
                            onClick = { onCategoryClicked(item.category.id) }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val accent = if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = if (mode == AppMode.BUDGET) BudgetPalette.BudgetBgMid else BudgetPalette.SavingsBgMid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sort & Filter Categories",
                        style = MaterialTheme.typography.titleLarge,
                        color = BudgetPalette.TextPrimary
                    )
                    if (hasActiveFilterOrSort) {
                        TextButton(
                            onClick = {
                                onSetSortAndFilter(CategorySortOption.CUSTOM, CategoryBillFilter.ALL)
                                showFilterSheet = false
                            }
                        ) {
                            Text("Reset", color = accent)
                        }
                    }
                }

                // Sort section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sort By",
                        style = MaterialTheme.typography.labelLarge,
                        color = BudgetPalette.TextSecondary
                    )
                    val sortOptions = listOf(
                        CategorySortOption.CUSTOM to "Custom Order",
                        CategorySortOption.HIGH_TO_LOW to "High to Low",
                        CategorySortOption.LOW_TO_HIGH to "Low to High",
                        CategorySortOption.ALPHABETICAL to "Alphabetical (A–Z)"
                    )
                    sortOptions.forEach { (option, label) ->
                        val selected = sortOption == option
                        Surface(
                            onClick = {
                                onSetSortAndFilter(option, billFilter)
                                showFilterSheet = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent.copy(alpha = 0.22f) else BudgetPalette.CardGlass,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BudgetPalette.TextPrimary
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Filter section (Budget mode: All / Flexible / Fixed)
                if (mode == AppMode.BUDGET) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Bill Type Filter",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                CategoryBillFilter.ALL to "All",
                                CategoryBillFilter.FLEXIBLE to "Flexible",
                                CategoryBillFilter.FIXED to "Fixed Bills"
                            ).forEach { (filter, label) ->
                                val selected = billFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSetSortAndFilter(sortOption, filter)
                                        showFilterSheet = false
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.26f),
                                        selectedLabelColor = BudgetPalette.TextPrimary,
                                        containerColor = BudgetPalette.CardGlass,
                                        labelColor = BudgetPalette.TextSecondary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Shortcut to drag-reorder in Settings
                Surface(
                    onClick = {
                        showFilterSheet = false
                        onOpenSettings()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Drag & reorder custom category order in Settings",
                            style = MaterialTheme.typography.labelMedium,
                            color = BudgetPalette.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    mode: AppMode,
    outerTimeframe: Timeframe,
    outerRing: RingSummary,
    dailySafeToSpendCents: Long,
    isExpanded: Boolean,
    onSwapRings: () -> Unit,
    onSwipeLeftToggleMode: () -> Unit,
    onSwipeRightOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (isExpanded) {
            Spacer(modifier = Modifier.width(68.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onSwapRings)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (mode == AppMode.BUDGET) "Budget" else "Savings",
                        style = MaterialTheme.typography.titleMedium,
                        color = BudgetPalette.TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BudgetPalette.CardGlass
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (outerTimeframe == Timeframe.WEEK) "Week" else "Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = BudgetPalette.TextSecondary
                            )
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Swap week and month",
                                tint = BudgetPalette.TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                val summaryLine = if (mode == AppMode.BUDGET) {
                    val dailyNote = if (dailySafeToSpendCents > 0L) {
                        " · ~${BudgetMath.formatWholeOrExactCents(dailySafeToSpendCents)}/day"
                    } else ""
                    "${BudgetMath.formatCents(outerRing.totalCurrentCents)} left$dailyNote"
                } else {
                    "${BudgetMath.formatCents(outerRing.totalCurrentCents)} of ${BudgetMath.formatWholeOrExactCents(outerRing.totalTargetCents)}"
                }
                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BudgetPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            IconButton(
                onClick = onSwipeRightOpenHistory,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(BudgetPalette.CardGlass)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = if (mode == AppMode.BUDGET) "Transaction history" else "Savings contributions",
                    tint = BudgetPalette.TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            val accent = if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
            Surface(
                onClick = onSwipeLeftToggleMode,
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (mode == AppMode.BUDGET) "Budget Mode" else "Savings Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = BudgetPalette.TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Swipe left to switch mode",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(BudgetPalette.CardGlass)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Manage categories & amounts",
                tint = BudgetPalette.TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CategoryBudgetRow(
    metrics: CategoryMetrics,
    outerTimeframe: Timeframe,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val category = metrics.category
    val catColor = Color(category.colorArgb)
    val effectiveTimeframe = if (category.mode == AppMode.BUDGET && category.isFixedBill) {
        Timeframe.MONTH
    } else {
        outerTimeframe
    }
    val valueCents = metrics.valueFor(effectiveTimeframe)
    val targetCents = metrics.targetFor(effectiveTimeframe)
    val isBudget = category.mode == AppMode.BUDGET
    val isOverBudget = isBudget && valueCents < 0L
    val isSavingsPeriodDone = !isBudget && (
        (targetCents > 0L && valueCents >= targetCents) ||
            (category.savingsGoalMode == SavingsGoalMode.TARGET_DATE &&
                category.targetTotalCents > 0L &&
                metrics.totalSavedAllTimeCents >= category.targetTotalCents)
        )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isSelected) catColor.copy(alpha = 0.24f) else BudgetPalette.CardGlass,
            border = BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) catColor else Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier.weight(1.38f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(catColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIcons.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = BudgetPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val linkedName = metrics.linkedSavingsName
                    val formattedTargetDate = metrics.formattedTargetDate
                    if (isBudget && category.isFixedBill) {
                        val dueLabel = category.autoDeductDayOfMonth?.let { " · Auto day $it" } ?: ""
                        Text(
                            text = "Fixed bill$dueLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = BudgetPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (isBudget && linkedName != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowOutward,
                                contentDescription = null,
                                tint = BudgetPalette.AddEmerald,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Feeds $linkedName",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = BudgetPalette.AddEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (!isBudget && formattedTargetDate != null) {
                        Text(
                            text = "${BudgetMath.formatWholeOrExactCents(metrics.totalSavedAllTimeCents)}/${BudgetMath.formatWholeOrExactCents(category.targetTotalCents)} · $formattedTargetDate",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = BudgetPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (!isBudget) {
                        Text(
                            text = "Total saved: ${BudgetMath.formatWholeOrExactCents(metrics.totalSavedAllTimeCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = BudgetPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val rightBorderColor = when {
            isOverBudget -> BudgetPalette.SubtractCoral
            isSavingsPeriodDone -> BudgetPalette.AddEmerald
            else -> catColor.copy(alpha = 0.85f)
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = rightBorderColor.copy(alpha = 0.12f),
            border = BorderStroke(1.5.dp, rightBorderColor),
            modifier = Modifier.weight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSavingsPeriodDone) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Period goal met",
                            tint = BudgetPalette.AddEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = BudgetMath.formatCents(valueCents),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isOverBudget) BudgetPalette.SubtractCoral else BudgetPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                val tf = if (effectiveTimeframe == Timeframe.WEEK) "wk" else "mo"
                val subLabel = if (isBudget) {
                    if (isOverBudget) "over $tf" else "of ${BudgetMath.formatWholeOrExactCents(targetCents)}/$tf"
                } else {
                    "goal ${BudgetMath.formatWholeOrExactCents(targetCents)}/$tf"
                }
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = if (isOverBudget) BudgetPalette.SubtractCoral.copy(alpha = 0.9f) else BudgetPalette.TextSecondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                val progress = metrics.progressFraction(effectiveTimeframe)
                LinearProgressIndicator(
                    progress = { progress },
                    color = rightBorderColor,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun EmptyFilteredCard(
    billFilter: CategoryBillFilter,
    onClearFilter: () -> Unit
) {
    Surface(
        onClick = onClearFilter,
        shape = RoundedCornerShape(16.dp),
        color = BudgetPalette.CardGlass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (billFilter == CategoryBillFilter.FIXED) "No fixed bills tagged yet" else "No flexible categories",
                style = MaterialTheme.typography.titleMedium,
                color = BudgetPalette.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap to show all categories, or toggle Fixed Bill on any category in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = BudgetPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun EmptyCategoriesCard(
    mode: AppMode,
    onOpenSettings: () -> Unit
) {
    Surface(
        onClick = onOpenSettings,
        shape = RoundedCornerShape(16.dp),
        color = BudgetPalette.CardGlass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (mode == AppMode.BUDGET) "No budget categories yet" else "No savings goals yet",
                style = MaterialTheme.typography.titleMedium,
                color = BudgetPalette.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap the gear icon to add your first category.",
                style = MaterialTheme.typography.bodyMedium,
                color = BudgetPalette.TextSecondary
            )
        }
    }
}
