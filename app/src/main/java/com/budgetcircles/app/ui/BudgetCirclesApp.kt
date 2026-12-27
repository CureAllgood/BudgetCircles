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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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

@Immutable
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

    val isExpandedWidth = configuration.screenWidthDp >= 600
    val isDualPane = isExpandedWidth || verticalFold != null
    val hingeDp = if (verticalFold != null) {
        with(density) { verticalFold.bounds.width().toDp() }.coerceAtLeast(16.dp)
    } else {
        12.dp
    }
    return remember(isDualPane, hingeDp) {
        FoldLayoutMetrics(
            isDualPaneInnerScreen = isDualPane,
            hingeWidthDp = hingeDp
        )
    }
}

/**
 * Isolated GPU-drawn animated gradient background.
 * Reading animated color values strictly inside drawBehind prevents the root app tree
 * from recomposing during Budget <-> Savings color transitions.
 */
@Composable
private fun AnimatedModeBackground(
    activeMode: AppMode,
    modifier: Modifier = Modifier
) {
    val bgTop = animateColorAsState(
        targetValue = if (activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgTop else BudgetPalette.SavingsBgTop,
        animationSpec = tween(durationMillis = 360),
        label = "bgTop"
    )
    val bgMid = animateColorAsState(
        targetValue = if (activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgMid else BudgetPalette.SavingsBgMid,
        animationSpec = tween(durationMillis = 360),
        label = "bgMid"
    )
    val bgBottom = animateColorAsState(
        targetValue = if (activeMode == AppMode.BUDGET) BudgetPalette.BudgetBgBottom else BudgetPalette.SavingsBgBottom,
        animationSpec = tween(durationMillis = 360),
        label = "bgBottom"
    )

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(bgTop.value, bgMid.value, bgBottom.value)
                    )
                )
            }
    )
}

@Composable
fun BudgetCirclesApp(
    viewModel: BudgetViewModel,
    windowLayoutInfo: WindowLayoutInfo?
) {
    val shell by viewModel.shellState.collectAsStateWithLifecycle()
    val foldMetrics = rememberFoldLayoutMetrics(windowLayoutInfo)
    val snackbarHostState = remember { SnackbarHostState() }

    val showTutorial = shell.isReady && shell.hasCompletedOnboarding && !shell.hasSeenTutorial

    BackHandler(enabled = showTutorial || shell.activeOverlay != ActiveOverlay.NONE || shell.isCategoryListExpanded) {
        when {
            showTutorial -> viewModel.completeTutorial()
            shell.activeOverlay != ActiveOverlay.NONE -> viewModel.closeOverlay()
            shell.isCategoryListExpanded -> viewModel.setCategoryListExpanded(false)
        }
    }

    LaunchedEffect(shell.snackbarNotice?.id) {
        val notice = shell.snackbarNotice ?: return@LaunchedEffect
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

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedModeBackground(activeMode = shell.activeMode)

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
                    .systemBarsPadding()
                    .imePadding()
                    .padding(innerPadding)
            ) {
                if (!shell.isReady) {
                    // Blank themed frame while local JSON loads off-thread
                } else if (!shell.hasCompletedOnboarding) {
                    OnboardingFlow(
                        onComplete = viewModel::completeOnboarding,
                        onLoadSampleBudget = viewModel::skipOnboardingWithSampleBudget
                    )
                } else {
                    if (foldMetrics.isDualPaneInnerScreen) {
                        FoldInnerDualPaneLayout(
                            activeOverlay = shell.activeOverlay,
                            hingeWidthDp = foldMetrics.hingeWidthDp,
                            viewModel = viewModel
                        )
                    } else {
                        FoldOuterSinglePaneLayout(
                            activeOverlay = shell.activeOverlay,
                            viewModel = viewModel
                        )
                    }

                    AnimatedVisibility(
                        visible = showTutorial,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180))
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
}

@Composable
private fun FoldInnerDualPaneLayout(
    activeOverlay: ActiveOverlay,
    hingeWidthDp: Dp,
    viewModel: BudgetViewModel
) {
    AnimatedContent(
        targetState = activeOverlay == ActiveOverlay.SETTINGS,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
        label = "foldSettingsTransition"
    ) { showSettings ->
        if (showSettings) {
            SettingsHost(viewModel = viewModel, modifier = Modifier.fillMaxSize())
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    AnimatedContent(
                        targetState = activeOverlay == ActiveOverlay.HISTORY,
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
                            HistoryHost(viewModel = viewModel)
                        } else {
                            DashboardHost(
                                viewModel = viewModel,
                                isDualPaneFold = true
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

                // Right Half: Isolated NumpadHost — typing never recomposes the left pane!
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    NumpadHost(
                        viewModel = viewModel,
                        showBackButton = false,
                        closeOverlayOnEnter = false
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldOuterSinglePaneLayout(
    activeOverlay: ActiveOverlay,
    viewModel: BudgetViewModel
) {
    AnimatedContent(
        targetState = activeOverlay,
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
                    fadeIn(tween(180)) togetherWith fadeOut(tween(160))
            }
        },
        label = "outerScreenOverlay"
    ) { overlay ->
        when (overlay) {
            ActiveOverlay.NONE -> DashboardHost(viewModel = viewModel, isDualPaneFold = false)
            ActiveOverlay.NUMPAD -> NumpadHost(
                viewModel = viewModel,
                showBackButton = true,
                closeOverlayOnEnter = true
            )
            ActiveOverlay.HISTORY -> HistoryHost(viewModel = viewModel)
            ActiveOverlay.SETTINGS -> SettingsHost(viewModel = viewModel)
        }
    }
}

@Composable
private fun DashboardHost(
    viewModel: BudgetViewModel,
    isDualPaneFold: Boolean
) {
    val dash by viewModel.dashboardState.collectAsStateWithLifecycle()
    CirclesDashboardPane(
        mode = dash.activeMode,
        outerTimeframe = dash.outerTimeframe,
        outerRing = dash.outerRing,
        innerRing = dash.innerRing,
        dailySafeToSpendCents = dash.dailySafeToSpendCents,
        metrics = dash.activeMetrics,
        selectedCategoryId = dash.selectedCategoryId,
        isExpanded = dash.isCategoryListExpanded,
        isDualPaneFold = isDualPaneFold,
        onSwapRings = viewModel::swapOuterAndInnerCircles,
        onCenterTapped = {
            if (isDualPaneFold) {
                if (dash.isCategoryListExpanded) viewModel.setCategoryListExpanded(false)
            } else {
                viewModel.openNumpad()
            }
        },
        onToggleExpanded = viewModel::setCategoryListExpanded,
        onCategoryClicked = { catId ->
            if (isDualPaneFold) viewModel.selectCategory(catId) else viewModel.openNumpad(catId)
        },
        onSwipeLeftToggleMode = viewModel::toggleMode,
        onSwipeRightOpenHistory = viewModel::openHistory,
        onOpenSettings = viewModel::openSettings
    )
}

@Composable
private fun NumpadHost(
    viewModel: BudgetViewModel,
    showBackButton: Boolean,
    closeOverlayOnEnter: Boolean
) {
    val numpad by viewModel.numpadState.collectAsStateWithLifecycle()
    NumpadPanel(
        mode = numpad.activeMode,
        categories = numpad.categories,
        selectedCategory = numpad.selectedCategory,
        linkedSavingsCategory = numpad.linkedSavingsForSelected,
        amountCents = numpad.amountCents,
        isAddition = numpad.isAddition,
        note = numpad.note,
        showBackButton = showBackButton,
        onBack = viewModel::closeOverlay,
        onSelectCategory = viewModel::selectCategory,
        onNoteChanged = viewModel::onNumpadNoteChanged,
        onDigit = viewModel::onNumpadDigit,
        onBackspace = viewModel::onNumpadBackspace,
        onClear = viewModel::onNumpadClear,
        onToggleSign = viewModel::onNumpadToggleSign,
        onEnter = { viewModel.onNumpadEnter(closeOverlayAfter = closeOverlayOnEnter) }
    )
}

@Composable
private fun HistoryHost(viewModel: BudgetViewModel) {
    val history by viewModel.historyState.collectAsStateWithLifecycle()
    HistoryScreen(
        mode = history.activeMode,
        categories = history.categories,
        selectedFilterCategoryId = history.selectedFilterCategoryId,
        groups = history.groups,
        totalCount = history.totalCount,
        onSelectFilterCategory = viewModel::setHistoryCategoryFilter,
        onDeleteTransaction = viewModel::deleteTransaction,
        onBack = viewModel::closeOverlay
    )
}

@Composable
private fun SettingsHost(
    viewModel: BudgetViewModel,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    CategorySettingsScreen(
        initialMode = settings.activeMode,
        monthlyBudgetCapCents = settings.monthlyBudgetCapCents,
        allocatedMonthlyCents = settings.allocatedMonthlyCents,
        weekResetDayOfWeek = settings.weekResetDayOfWeek,
        budgetMetrics = settings.allBudgetMetrics,
        savingsMetrics = settings.allSavingsMetrics,
        savingsCategories = settings.savingsCategories,
        onUpdateBudgetProfile = viewModel::updateBudgetProfile,
        onReplayTutorial = viewModel::replayTutorial,
        onSaveCategory = viewModel::saveCategory,
        onDeleteCategory = viewModel::deleteCategory,
        onBack = viewModel::closeOverlay,
        modifier = modifier
    )
}
