package com.budgetcircles.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.ui.components.CategorySettingsScreen
import com.budgetcircles.app.ui.components.CirclesDashboardPane
import com.budgetcircles.app.ui.components.HistoryScreen
import com.budgetcircles.app.ui.components.NumpadPanel
import com.budgetcircles.app.ui.components.OnboardingFlow
import com.budgetcircles.app.ui.components.TutorialOverlay
import com.budgetcircles.app.ui.theme.BudgetPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingImportData by remember { mutableStateOf<BudgetCirclesStoreData?>(null) }

    // Storage Access Framework Export CSV launcher (no storage permissions needed)
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csvText = viewModel.exportCsvText()
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open destination file.")
                    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(csvText)
                    }
                }
            }
            if (result.isSuccess) {
                viewModel.showNotice("Exported Budget Circles CSV backup")
            } else {
                viewModel.showNotice("Export failed: ${result.exceptionOrNull()?.message ?: "unknown error"}")
            }
        }
    }

    // Storage Access Framework Import CSV launcher
    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Unable to read selected file.")
                    val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    viewModel.decodeCsvImport(text).getOrThrow()
                }
            }
            parsed.onSuccess { data ->
                pendingImportData = data
            }.onFailure { err ->
                viewModel.showNotice("Import failed: ${err.message ?: "invalid CSV file"}")
            }
        }
    }

    val launchExportCsv = remember(exportCsvLauncher) {
        {
            val fileName = "budget_circles_${LocalDate.now()}.csv"
            exportCsvLauncher.launch(fileName)
        }
    }

    val launchImportCsv = remember(importCsvLauncher) {
        {
            importCsvLauncher.launch(
                arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
            )
        }
    }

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
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding)
            ) {
                if (!shell.isReady) {
                    // Blank themed frame while local JSON loads off-thread
                } else if (!shell.hasCompletedOnboarding) {
                    OnboardingFlow(
                        onComplete = viewModel::completeOnboarding,
                        onLoadSampleBudget = viewModel::skipOnboardingWithSampleBudget,
                        onImportCsv = launchImportCsv
                    )
                } else {
                    if (foldMetrics.isDualPaneInnerScreen) {
                        FoldInnerDualPaneLayout(
                            activeOverlay = shell.activeOverlay,
                            hingeWidthDp = foldMetrics.hingeWidthDp,
                            viewModel = viewModel,
                            onExportCsv = launchExportCsv,
                            onImportCsv = launchImportCsv
                        )
                    } else {
                        FoldOuterSinglePaneLayout(
                            activeOverlay = shell.activeOverlay,
                            viewModel = viewModel,
                            onExportCsv = launchExportCsv,
                            onImportCsv = launchImportCsv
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

    // Import confirmation dialog showing backup contents before replacing local data
    pendingImportData?.let { candidate ->
        val budgetCount = candidate.categories.count { it.mode == AppMode.BUDGET }
        val savingsCount = candidate.categories.count { it.mode == AppMode.SAVINGS }
        val txCount = candidate.transactions.size
        AlertDialog(
            onDismissRequest = { pendingImportData = null },
            containerColor = BudgetPalette.BudgetBgMid,
            title = {
                Text(
                    text = "Import CSV Backup?",
                    color = BudgetPalette.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = buildString {
                            append("Found:\n")
                            append("• $budgetCount budget categories\n")
                            append("• $savingsCount savings goals\n")
                            append("• $txCount transactions & contributions")
                            if (candidate.monthlyBudgetCapCents > 0L) {
                                append("\n• Monthly budget cap: ${BudgetMath.formatWholeOrExactCents(candidate.monthlyBudgetCapCents)}")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BudgetPalette.TextPrimary
                    )
                    if (shell.hasCompletedOnboarding) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "This will replace your current categories and transaction history.",
                            style = MaterialTheme.typography.labelMedium,
                            color = BudgetPalette.SubtractCoral
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmImportData(candidate)
                        pendingImportData = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BudgetPalette.AddEmerald,
                        contentColor = Color(0xFF041423)
                    )
                ) {
                    Text("Import", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportData = null }) {
                    Text("Cancel", color = BudgetPalette.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FoldInnerDualPaneLayout(
    activeOverlay: ActiveOverlay,
    hingeWidthDp: Dp,
    viewModel: BudgetViewModel,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit
) {
    AnimatedContent(
        targetState = activeOverlay == ActiveOverlay.SETTINGS,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
        label = "foldSettingsTransition"
    ) { showSettings ->
        if (showSettings) {
            SettingsHost(
                viewModel = viewModel,
                onExportCsv = onExportCsv,
                onImportCsv = onImportCsv,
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
    viewModel: BudgetViewModel,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit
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
            ActiveOverlay.SETTINGS -> SettingsHost(
                viewModel = viewModel,
                onExportCsv = onExportCsv,
                onImportCsv = onImportCsv
            )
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
        totalUnfilteredCount = dash.totalUnfilteredCount,
        selectedCategoryId = dash.selectedCategoryId,
        sortOption = dash.sortOption,
        billFilter = dash.billFilter,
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
        onSetSortAndFilter = viewModel::setSortAndFilter,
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
        recentNotes = numpad.recentNotes,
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
        onUpdateTransaction = viewModel::updateTransaction,
        onDeleteTransaction = viewModel::deleteTransaction,
        onBack = viewModel::closeOverlay
    )
}

@Composable
private fun SettingsHost(
    viewModel: BudgetViewModel,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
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
        onExportCsv = onExportCsv,
        onImportCsv = onImportCsv,
        onReorderCategories = viewModel::reorderCategories,
        onSaveCategory = viewModel::saveCategory,
        onDeleteCategory = viewModel::deleteCategory,
        onBack = viewModel::closeOverlay,
        modifier = modifier
    )
}
