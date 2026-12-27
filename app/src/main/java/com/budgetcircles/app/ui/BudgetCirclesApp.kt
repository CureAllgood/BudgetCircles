package com.budgetcircles.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.ui.components.CategorySettingsScreen
import com.budgetcircles.app.ui.components.CirclesDashboardPane
import com.budgetcircles.app.ui.components.HistoryScreen
import com.budgetcircles.app.ui.components.NumpadPanel
import com.budgetcircles.app.ui.components.OnboardingFlow
import com.budgetcircles.app.ui.components.TutorialOverlay
import com.budgetcircles.app.ui.theme.BudgetPalette

data class FoldLayoutMetrics(
    val isDualPaneInnerScreen: Boolean,
    val hingeWidthDp: Dp
)

@Composable
private fun rememberFoldLayoutMetrics(windowLayoutInfo: WindowLayoutInfo?): FoldLayoutMetrics {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val verticalFold = windowLayoutInfo?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull { it.orientation == FoldingFeature.Orientation.VERTICAL }

    // Galaxy Z Fold 8 inner screen is ~600dp+ wide (or reports a vertical FoldingFeature).
    // Outer cover screen is compact (< 600dp).
    val isExpandedWidth = configuration.screenWidthDp >= 600
    val isDualPane = isExpandedWidth || verticalFold != null
    val hingeDp = if (verticalFold != null) {
        with(density) { verticalFold.bounds.width().toDp() }.coerceAtLeast(16.dp)
    } else {
        12.dp
    }
    return FoldLayoutMetrics(
        isDualPaneInnerScreen = isDualPane,
        hingeWidthDp = hingeDp
    )
}

@Composable
fun BudgetCirclesApp(
    viewModel: BudgetViewModel,
    windowLayoutInfo: WindowLayoutInfo?
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val foldMetrics = rememberFoldLayoutMetrics(windowLayoutInfo)
    val snackbarHostState = remember { SnackbarHostState() }

    // Animated blue (Budget) <-> green (Savings) background gradient
    val bgTop by animateColorAsState(
        targetValue = if (state.activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgTop else BudgetPalette.SavingsBgTop,
        animationSpec = tween(durationMillis = 420),
        label = "bgTop"
    )
    val bgMid by animateColorAsState(
        targetValue = if (state.activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgMid else BudgetPalette.SavingsBgMid,
        animationSpec = tween(durationMillis = 420),
        label = "bgMid"
    )
    val bgBottom by animateColorAsState(
        targetValue = if (state.activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgBottom else BudgetPalette.SavingsBgBottom,
        animationSpec = tween(durationMillis = 420),
        label = "bgBottom"
    )

    val showTutorial = state.isReady && state.hasCompletedOnboarding && !state.hasSeenTutorial

    // System back button behavior
    BackHandler(enabled = showTutorial || state.activeOverlay != ActiveOverlay.NONE || state.isCategoryListExpanded) {
        when {
            showTutorial -> viewModel.completeTutorial()
            state.activeOverlay != ActiveOverlay.NONE -> viewModel.closeOverlay()
            state.isCategoryListExpanded -> viewModel.setCategoryListExpanded(false)
        }
    }

    // Snackbar feedback & Undo support
    LaunchedEffect(state.snackbarNotice?.id) {
        val notice = state.snackbarNotice ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = notice.message,
            actionLabel = if (notice.canUndoDelete) "Undo" else null,
            duration = if (notice.canUndoDelete) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && notice.canUndoDelete) {
            viewModel.undoLastDelete()
        }
        viewModel.dismissSnackbar()
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(bgTop, bgMid, bgBottom)
    )

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.imePadding()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .systemBarsPadding()
                .imePadding()
                .padding(innerPadding)
        ) {
            if (!state.isReady) {
                // Brief blank themed frame while loading local JSON store
            } else if (!state.hasCompletedOnboarding) {
                OnboardingFlow(
                    onComplete = viewModel::completeOnboarding,
                    onLoadSampleBudget = viewModel::skipOnboardingWithSampleBudget
                )
            } else {
                if (foldMetrics.isDualPaneInnerScreen) {
                    FoldInnerDualPaneLayout(
                        state = state,
                        hingeWidthDp = foldMetrics.hingeWidthDp,
                        viewModel = viewModel
                    )
                } else {
                    FoldOuterSinglePaneLayout(
                        state = state,
                        viewModel = viewModel
                    )
                }

                // First-launch interactive gesture tutorial overlay (and replayable from Settings)
                AnimatedVisibility(
                    visible = showTutorial,
                    enter = fadeIn(tween(240)),
                    exit = fadeOut(tween(200))
                ) {
                    TutorialOverlay(
                        isDualPaneFold = foldMetrics.isDualPaneInnerScreen,
                        onDismiss = viewModel::completeTutorial
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldInnerDualPaneLayout(
    state: BudgetUiState,
    hingeWidthDp: Dp,
    viewModel: BudgetViewModel
) {
    val activeCategories = if (state.activeMode == AppMode.BUDGET) {
        state.budgetCategories
    } else {
        state.savingsCategories
    }

    AnimatedContent(
        targetState = state.activeOverlay == ActiveOverlay.SETTINGS,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "foldSettingsTransition"
    ) { showSettings ->
        if (showSettings) {
            CategorySettingsScreen(
                initialMode = state.activeMode,
                monthlyBudgetCapCents = state.monthlyBudgetCapCents,
                allocatedMonthlyCents = state.allocatedMonthlyCents,
                weekResetDayOfWeek = state.weekResetDayOfWeek,
                budgetMetrics = state.allBudgetMetrics,
                savingsMetrics = state.allSavingsMetrics,
                savingsCategories = state.savingsCategories,
                onUpdateBudgetProfile = viewModel::updateBudgetProfile,
                onReplayTutorial = viewModel::replayTutorial,
                onSaveCategory = viewModel::saveCategory,
                onDeleteCategory = viewModel::deleteCategory,
                onBack = viewModel::closeOverlay,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    AnimatedContent(
                        targetState = state.activeOverlay == ActiveOverlay.HISTORY,
                        transitionSpec = {
                            if (targetState) {
                                (slideInHorizontally { -it / 2 } + fadeIn()) togetherWith
                                    (slideOutHorizontally { it / 3 } + fadeOut())
                            } else {
                                (slideInHorizontally { it / 2 } + fadeIn()) togetherWith
                                    (slideOutHorizontally { -it / 3 } + fadeOut())
                            }
                        },
                        label = "foldLeftPaneTransition"
                    ) { showHistory ->
                        if (showHistory) {
                            HistoryScreen(
                                mode = state.activeMode,
                                categories = activeCategories,
                                selectedFilterCategoryId = state.historyCategoryFilterId,
                                items = state.historyItems,
                                onSelectFilterCategory = viewModel::setHistoryCategoryFilter,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onBack = viewModel::closeOverlay
                            )
                        } else {
                            CirclesDashboardPane(
                                mode = state.activeMode,
                                outerTimeframe = state.outerTimeframe,
                                outerRing = state.outerRing,
                                innerRing = state.innerRing,
                                dailySafeToSpendCents = state.dailySafeToSpendCents,
                                metrics = state.activeMetrics,
                                allSavingsCategories = state.savingsCategories,
                                selectedCategoryId = state.selectedCategory?.id,
                                isExpanded = state.isCategoryListExpanded,
                                isDualPaneFold = true,
                                onSwapRings = viewModel::swapOuterAndInnerCircles,
                                onCenterTapped = {
                                    if (state.isCategoryListExpanded) {
                                        viewModel.setCategoryListExpanded(false)
                                    }
                                },
                                onToggleExpanded = viewModel::setCategoryListExpanded,
                                onCategoryClicked = viewModel::selectCategory,
                                onSwipeLeftToggleMode = viewModel::toggleMode,
                                onSwipeRightOpenHistory = viewModel::openHistory,
                                onOpenSettings = viewModel::openSettings
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(hingeWidthDp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.88f)
                            .background(BudgetPalette.DividerSubtle)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    NumpadPanel(
                        mode = state.activeMode,
                        categories = activeCategories,
                        selectedCategory = state.selectedCategory,
                        linkedSavingsCategory = state.linkedSavingsForSelected,
                        amountCents = state.numpadCents,
                        isAddition = state.numpadIsAddition,
                        note = state.numpadNote,
                        showBackButton = false,
                        onBack = {},
                        onSelectCategory = viewModel::selectCategory,
                        onNoteChanged = viewModel::onNumpadNoteChanged,
                        onDigit = viewModel::onNumpadDigit,
                        onBackspace = viewModel::onNumpadBackspace,
                        onClear = viewModel::onNumpadClear,
                        onToggleSign = viewModel::onNumpadToggleSign,
                        onEnter = { viewModel.onNumpadEnter(closeOverlayAfter = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldOuterSinglePaneLayout(
    state: BudgetUiState,
    viewModel: BudgetViewModel
) {
    val activeCategories = if (state.activeMode == AppMode.BUDGET) {
        state.budgetCategories
    } else {
        state.savingsCategories
    }

    AnimatedContent(
        targetState = state.activeOverlay,
        transitionSpec = {
            when {
                targetState == ActiveOverlay.HISTORY ->
                    (slideInHorizontally { -it } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 2 } + fadeOut())
                initialState == ActiveOverlay.HISTORY && targetState == ActiveOverlay.NONE ->
                    (slideInHorizontally { it / 2 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it } + fadeOut())
                targetState == ActiveOverlay.NUMPAD ->
                    (slideInVertically { it / 3 } + fadeIn()) togetherWith fadeOut(tween(150))
                initialState == ActiveOverlay.NUMPAD && targetState == ActiveOverlay.NONE ->
                    fadeIn(tween(180)) togetherWith (slideOutVertically { it / 3 } + fadeOut())
                else ->
                    fadeIn(tween(200)) togetherWith fadeOut(tween(180))
            }
        },
        label = "outerScreenOverlay"
    ) { overlay ->
        when (overlay) {
            ActiveOverlay.NONE -> {
                CirclesDashboardPane(
                    mode = state.activeMode,
                    outerTimeframe = state.outerTimeframe,
                    outerRing = state.outerRing,
                    innerRing = state.innerRing,
                    dailySafeToSpendCents = state.dailySafeToSpendCents,
                    metrics = state.activeMetrics,
                    allSavingsCategories = state.savingsCategories,
                    selectedCategoryId = state.selectedCategory?.id,
                    isExpanded = state.isCategoryListExpanded,
                    isDualPaneFold = false,
                    onSwapRings = viewModel::swapOuterAndInnerCircles,
                    onCenterTapped = { viewModel.openNumpad() },
                    onToggleExpanded = viewModel::setCategoryListExpanded,
                    onCategoryClicked = { categoryId -> viewModel.openNumpad(categoryId) },
                    onSwipeLeftToggleMode = viewModel::toggleMode,
                    onSwipeRightOpenHistory = viewModel::openHistory,
                    onOpenSettings = viewModel::openSettings
                )
            }

            ActiveOverlay.NUMPAD -> {
                NumpadPanel(
                    mode = state.activeMode,
                    categories = activeCategories,
                    selectedCategory = state.selectedCategory,
                    linkedSavingsCategory = state.linkedSavingsForSelected,
                    amountCents = state.numpadCents,
                    isAddition = state.numpadIsAddition,
                    note = state.numpadNote,
                    showBackButton = true,
                    onBack = viewModel::closeOverlay,
                    onSelectCategory = viewModel::selectCategory,
                    onNoteChanged = viewModel::onNumpadNoteChanged,
                    onDigit = viewModel::onNumpadDigit,
                    onBackspace = viewModel::onNumpadBackspace,
                    onClear = viewModel::onNumpadClear,
                    onToggleSign = viewModel::onNumpadToggleSign,
                    onEnter = { viewModel.onNumpadEnter(closeOverlayAfter = true) }
                )
            }

            ActiveOverlay.HISTORY -> {
                HistoryScreen(
                    mode = state.activeMode,
                    categories = activeCategories,
                    selectedFilterCategoryId = state.historyCategoryFilterId,
                    items = state.historyItems,
                    onSelectFilterCategory = viewModel::setHistoryCategoryFilter,
                    onDeleteTransaction = viewModel::deleteTransaction,
                    onBack = viewModel::closeOverlay
                )
            }

            ActiveOverlay.SETTINGS -> {
                CategorySettingsScreen(
                    initialMode = state.activeMode,
                    monthlyBudgetCapCents = state.monthlyBudgetCapCents,
                    allocatedMonthlyCents = state.allocatedMonthlyCents,
                    weekResetDayOfWeek = state.weekResetDayOfWeek,
                    budgetMetrics = state.allBudgetMetrics,
                    savingsMetrics = state.allSavingsMetrics,
                    savingsCategories = state.savingsCategories,
                    onUpdateBudgetProfile = viewModel::updateBudgetProfile,
                    onReplayTutorial = viewModel::replayTutorial,
                    onSaveCategory = viewModel::saveCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onBack = viewModel::closeOverlay
                )
            }
        }
    }
}
