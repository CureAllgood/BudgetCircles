package com.budgetcircles.app.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.budgetcircles.app.data.BudgetCsvCodec
import com.budgetcircles.app.data.BudgetRepository
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.CategoryMetrics
import com.budgetcircles.app.domain.RingSummary
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class ActiveOverlay {
    NONE,
    NUMPAD,
    HISTORY,
    SETTINGS
}

@Immutable
data class HistoryRowItem(
    val transaction: CircleTransaction,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorArgb: Long,
    val formattedTime: String,
    val dateGroupLabel: String
)

@Immutable
data class HistoryDateGroup(
    val label: String,
    val items: List<HistoryRowItem>
)

@Immutable
data class SnackbarNotice(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val canUndoDelete: Boolean = false
)

@Immutable
data class AppShellState(
    val isReady: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val activeMode: AppMode = AppMode.BUDGET,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val isCategoryListExpanded: Boolean = false,
    val snackbarNotice: SnackbarNotice? = null
)

@Immutable
data class DashboardUiState(
    val activeMode: AppMode = AppMode.BUDGET,
    val outerTimeframe: Timeframe = Timeframe.WEEK,
    val isCategoryListExpanded: Boolean = false,
    val outerRing: RingSummary = RingSummary(Timeframe.WEEK, AppMode.BUDGET, 0L, 0L, emptyList()),
    val innerRing: RingSummary = RingSummary(Timeframe.MONTH, AppMode.BUDGET, 0L, 0L, emptyList()),
    val dailySafeToSpendCents: Long = 0L,
    val activeMetrics: List<CategoryMetrics> = emptyList(),
    val selectedCategoryId: String? = null
)

@Immutable
data class NumpadUiState(
    val activeMode: AppMode = AppMode.BUDGET,
    val categories: List<BudgetCategory> = emptyList(),
    val selectedCategory: BudgetCategory? = null,
    val linkedSavingsForSelected: BudgetCategory? = null,
    val amountCents: Long = 0L,
    val isAddition: Boolean = false,
    val note: String = ""
)

@Immutable
data class HistoryUiState(
    val activeMode: AppMode = AppMode.BUDGET,
    val categories: List<BudgetCategory> = emptyList(),
    val selectedFilterCategoryId: String? = null,
    val groups: List<HistoryDateGroup> = emptyList(),
    val totalCount: Int = 0
)

@Immutable
data class SettingsUiState(
    val activeMode: AppMode = AppMode.BUDGET,
    val monthlyBudgetCapCents: Long = 0L,
    val allocatedMonthlyCents: Long = 0L,
    val weekResetDayOfWeek: Int = 1,
    val allBudgetMetrics: List<CategoryMetrics> = emptyList(),
    val allSavingsMetrics: List<CategoryMetrics> = emptyList(),
    val savingsCategories: List<BudgetCategory> = emptyList()
)

private data class ComputedStoreSnapshot(
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val outerTimeframe: Timeframe = Timeframe.WEEK,
    val monthlyBudgetCapCents: Long = 0L,
    val weekResetDayOfWeek: Int = 1,
    val allocatedMonthlyCents: Long = 0L,
    val budgetCategories: List<BudgetCategory> = emptyList(),
    val savingsCategories: List<BudgetCategory> = emptyList(),
    val budgetMetrics: List<CategoryMetrics> = emptyList(),
    val savingsMetrics: List<CategoryMetrics> = emptyList(),
    val budgetWeekRing: RingSummary = RingSummary(Timeframe.WEEK, AppMode.BUDGET, 0L, 0L, emptyList()),
    val budgetMonthRing: RingSummary = RingSummary(Timeframe.MONTH, AppMode.BUDGET, 0L, 0L, emptyList()),
    val savingsWeekRing: RingSummary = RingSummary(Timeframe.WEEK, AppMode.SAVINGS, 0L, 0L, emptyList()),
    val savingsMonthRing: RingSummary = RingSummary(Timeframe.MONTH, AppMode.SAVINGS, 0L, 0L, emptyList()),
    val budgetWeekDailySafe: Long = 0L,
    val budgetMonthDailySafe: Long = 0L
)

private data class NavInteractionState(
    val isReady: Boolean = false,
    val activeMode: AppMode = AppMode.BUDGET,
    val isCategoryListExpanded: Boolean = false,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val selectedBudgetCategoryId: String? = null,
    val selectedSavingsCategoryId: String? = null,
    val historyCategoryFilterId: String? = null,
    val snackbarNotice: SnackbarNotice? = null
)

private data class NumpadInputState(
    val cents: Long = 0L,
    val isAddition: Boolean = false,
    val note: String = ""
)

class BudgetViewModel(
    private val repository: BudgetRepository
) : ViewModel() {

    private val navState = MutableStateFlow(NavInteractionState())
    private val numpadInput = MutableStateFlow(NumpadInputState())
    private var lastDeletedTransactions: List<CircleTransaction> = emptyList()

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
    private val headerDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

    /**
     * Heavy metrics & ring geometry are computed off the main thread ONLY when store data mutates.
     * Typing digits, typing notes, expanding the drawer, or toggling modes do ZERO recomputation.
     */
    private val computedStore: StateFlow<ComputedStoreSnapshot> = repository.state
        .map { store ->
            val budgetCats = store.categories
                .filter { it.mode == AppMode.BUDGET }
                .sortedBy { it.sortOrder }
            val savingsCats = store.categories
                .filter { it.mode == AppMode.SAVINGS }
                .sortedBy { it.sortOrder }

            val today = LocalDate.now()
            val zoneId = ZoneId.systemDefault()
            val budgetMetrics = BudgetMath.computeMetrics(
                categories = store.categories,
                transactions = store.transactions,
                mode = AppMode.BUDGET,
                today = today,
                zoneId = zoneId,
                weekResetDayOfWeek = store.weekResetDayOfWeek
            )
            val savingsMetrics = BudgetMath.computeMetrics(
                categories = store.categories,
                transactions = store.transactions,
                mode = AppMode.SAVINGS,
                today = today,
                zoneId = zoneId,
                weekResetDayOfWeek = store.weekResetDayOfWeek
            )

            val budgetWeekRing = BudgetMath.buildRingSummary(budgetMetrics, Timeframe.WEEK, AppMode.BUDGET)
            val budgetMonthRing = BudgetMath.buildRingSummary(budgetMetrics, Timeframe.MONTH, AppMode.BUDGET)
            val savingsWeekRing = BudgetMath.buildRingSummary(savingsMetrics, Timeframe.WEEK, AppMode.SAVINGS)
            val savingsMonthRing = BudgetMath.buildRingSummary(savingsMetrics, Timeframe.MONTH, AppMode.SAVINGS)

            ComputedStoreSnapshot(
                hasCompletedOnboarding = store.hasCompletedOnboarding,
                hasSeenTutorial = store.hasSeenTutorial,
                outerTimeframe = store.outerTimeframe,
                monthlyBudgetCapCents = store.monthlyBudgetCapCents,
                weekResetDayOfWeek = store.weekResetDayOfWeek,
                allocatedMonthlyCents = BudgetMath.totalAllocatedMonthlyCents(budgetMetrics, savingsMetrics),
                budgetCategories = budgetCats,
                savingsCategories = savingsCats,
                budgetMetrics = budgetMetrics,
                savingsMetrics = savingsMetrics,
                budgetWeekRing = budgetWeekRing,
                budgetMonthRing = budgetMonthRing,
                savingsWeekRing = savingsWeekRing,
                savingsMonthRing = savingsMonthRing,
                budgetWeekDailySafe = BudgetMath.dailySafeToSpendCents(
                    budgetWeekRing.totalCurrentCents, Timeframe.WEEK, today, store.weekResetDayOfWeek
                ),
                budgetMonthDailySafe = BudgetMath.dailySafeToSpendCents(
                    budgetMonthRing.totalCurrentCents, Timeframe.MONTH, today, store.weekResetDayOfWeek
                )
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ComputedStoreSnapshot()
        )

    val shellState: StateFlow<AppShellState> = combine(computedStore, navState) { store, nav ->
        AppShellState(
            isReady = nav.isReady,
            hasCompletedOnboarding = store.hasCompletedOnboarding,
            hasSeenTutorial = store.hasSeenTutorial,
            activeMode = nav.activeMode,
            activeOverlay = nav.activeOverlay,
            isCategoryListExpanded = nav.isCategoryListExpanded,
            snackbarNotice = nav.snackbarNotice
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AppShellState())

    val dashboardState: StateFlow<DashboardUiState> = combine(computedStore, navState) { store, nav ->
        val isBudget = nav.activeMode == AppMode.BUDGET
        val outerIsWeek = store.outerTimeframe == Timeframe.WEEK
        val outerRing = when {
            isBudget && outerIsWeek -> store.budgetWeekRing
            isBudget -> store.budgetMonthRing
            outerIsWeek -> store.savingsWeekRing
            else -> store.savingsMonthRing
        }
        val innerRing = when {
            isBudget && outerIsWeek -> store.budgetMonthRing
            isBudget -> store.budgetWeekRing
            outerIsWeek -> store.savingsMonthRing
            else -> store.savingsWeekRing
        }
        val activeCats = if (isBudget) store.budgetCategories else store.savingsCategories
        val desiredId = if (isBudget) nav.selectedBudgetCategoryId else nav.selectedSavingsCategoryId
        val resolvedSelectedId = activeCats.find { it.id == desiredId }?.id ?: activeCats.firstOrNull()?.id

        DashboardUiState(
            activeMode = nav.activeMode,
            outerTimeframe = store.outerTimeframe,
            isCategoryListExpanded = nav.isCategoryListExpanded,
            outerRing = outerRing,
            innerRing = innerRing,
            dailySafeToSpendCents = if (!isBudget) 0L else if (outerIsWeek) store.budgetWeekDailySafe else store.budgetMonthDailySafe,
            activeMetrics = if (isBudget) store.budgetMetrics else store.savingsMetrics,
            selectedCategoryId = resolvedSelectedId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DashboardUiState())

    /**
     * Isolated numpad state: tapping digits or typing a note ONLY triggers recomposition inside NumpadPanel.
     */
    val numpadState: StateFlow<NumpadUiState> = combine(
        computedStore,
        navState,
        numpadInput
    ) { store, nav, input ->
        val isBudget = nav.activeMode == AppMode.BUDGET
        val activeCats = if (isBudget) store.budgetCategories else store.savingsCategories
        val desiredId = if (isBudget) nav.selectedBudgetCategoryId else nav.selectedSavingsCategoryId
        val selectedCat = activeCats.find { it.id == desiredId } ?: activeCats.firstOrNull()
        val linkedSavings = if (isBudget && selectedCat?.linkedSavingsCategoryId != null) {
            store.savingsCategories.find { it.id == selectedCat.linkedSavingsCategoryId }
        } else {
            null
        }
        NumpadUiState(
            activeMode = nav.activeMode,
            categories = activeCats,
            selectedCategory = selectedCat,
            linkedSavingsForSelected = linkedSavings,
            amountCents = input.cents,
            isAddition = input.isAddition,
            note = input.note
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), NumpadUiState())

    /**
     * History list & date formatting computed on Dispatchers.Default ONLY when History is active.
     */
    val historyState: StateFlow<HistoryUiState> = combine(repository.state, navState) { store, nav ->
        val isBudget = nav.activeMode == AppMode.BUDGET
        val activeCats = store.categories
            .filter { it.mode == nav.activeMode }
            .sortedBy { it.sortOrder }

        if (nav.activeOverlay != ActiveOverlay.HISTORY) {
            return@combine HistoryUiState(
                activeMode = nav.activeMode,
                categories = activeCats,
                selectedFilterCategoryId = nav.historyCategoryFilterId,
                groups = emptyList(),
                totalCount = 0
            )
        }

        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val zoneId = ZoneId.systemDefault()
        val catLookup = store.categories.associateBy { it.id }

        val filtered = store.transactions
            .asSequence()
            .filter { it.mode == nav.activeMode }
            .filter { tx -> nav.historyCategoryFilterId == null || tx.categoryId == nav.historyCategoryFilterId }
            .sortedByDescending { it.timestampEpochMillis }
            .map { tx ->
                val cat = catLookup[tx.categoryId]
                val zoned = Instant.ofEpochMilli(tx.timestampEpochMillis).atZone(zoneId)
                val date = zoned.toLocalDate()
                val groupLabel = when (date) {
                    today -> "Today"
                    yesterday -> "Yesterday"
                    else -> date.format(headerDateFormatter)
                }
                HistoryRowItem(
                    transaction = tx,
                    categoryName = cat?.name ?: "Unknown",
                    categoryIconKey = cat?.iconKey ?: "star",
                    categoryColorArgb = cat?.colorArgb ?: 0xFF94A3B8L,
                    formattedTime = zoned.toLocalTime().format(timeFormatter),
                    dateGroupLabel = groupLabel
                )
            }
            .toList()

        val groups = filtered
            .groupBy { it.dateGroupLabel }
            .map { (label, rows) -> HistoryDateGroup(label = label, items = rows) }

        HistoryUiState(
            activeMode = nav.activeMode,
            categories = activeCats,
            selectedFilterCategoryId = nav.historyCategoryFilterId,
            groups = groups,
            totalCount = filtered.size
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HistoryUiState())

    val settingsState: StateFlow<SettingsUiState> = combine(computedStore, navState) { store, nav ->
        SettingsUiState(
            activeMode = nav.activeMode,
            monthlyBudgetCapCents = store.monthlyBudgetCapCents,
            allocatedMonthlyCents = store.allocatedMonthlyCents,
            weekResetDayOfWeek = store.weekResetDayOfWeek,
            allBudgetMetrics = store.budgetMetrics,
            allSavingsMetrics = store.savingsMetrics,
            savingsCategories = store.savingsCategories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), SettingsUiState())

    init {
        viewModelScope.launch {
            repository.initialize()
            navState.update { it.copy(isReady = true) }
        }
    }

    fun completeOnboarding(
        monthlyBudgetCapCents: Long,
        weekResetDayOfWeek: Int,
        categories: List<BudgetCategory>
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(
                monthlyBudgetCapCents = monthlyBudgetCapCents,
                weekResetDayOfWeek = weekResetDayOfWeek,
                categories = categories
            )
            numpadInput.value = NumpadInputState(cents = 0L, isAddition = false, note = "")
            navState.update {
                it.copy(
                    activeMode = AppMode.BUDGET,
                    activeOverlay = ActiveOverlay.NONE,
                    isCategoryListExpanded = false
                )
            }
        }
    }

    fun skipOnboardingWithSampleBudget() {
        viewModelScope.launch {
            repository.loadSampleStarterBudget()
            numpadInput.value = NumpadInputState(cents = 0L, isAddition = false, note = "")
            navState.update {
                it.copy(
                    activeMode = AppMode.BUDGET,
                    activeOverlay = ActiveOverlay.NONE,
                    isCategoryListExpanded = false
                )
            }
        }
    }

    fun completeTutorial() {
        viewModelScope.launch {
            repository.markTutorialCompleted()
        }
    }

    fun replayTutorial() {
        viewModelScope.launch {
            repository.reopenTutorial()
            navState.update {
                it.copy(
                    activeOverlay = ActiveOverlay.NONE,
                    isCategoryListExpanded = false
                )
            }
        }
    }

    fun updateBudgetProfile(monthlyBudgetCapCents: Long, weekResetDayOfWeek: Int) {
        viewModelScope.launch {
            repository.updateBudgetProfile(monthlyBudgetCapCents, weekResetDayOfWeek)
            navState.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Budget settings updated"))
            }
        }
    }

    fun exportCsvText(): String = BudgetCsvCodec.encode(repository.state.value)

    fun decodeCsvImport(csvText: String): Result<BudgetCirclesStoreData> =
        BudgetCsvCodec.decode(csvText)

    fun confirmImportData(data: BudgetCirclesStoreData) {
        viewModelScope.launch {
            repository.importData(data)
            numpadInput.value = NumpadInputState(cents = 0L, isAddition = false, note = "")
            navState.update {
                it.copy(
                    activeMode = AppMode.BUDGET,
                    activeOverlay = ActiveOverlay.NONE,
                    isCategoryListExpanded = false,
                    selectedBudgetCategoryId = null,
                    selectedSavingsCategoryId = null,
                    historyCategoryFilterId = null,
                    snackbarNotice = SnackbarNotice(
                        message = "Imported ${data.categories.size} categories & ${data.transactions.size} entries"
                    )
                )
            }
        }
    }

    fun showNotice(message: String) {
        navState.update {
            it.copy(snackbarNotice = SnackbarNotice(message = message))
        }
    }

    fun toggleMode() {
        val nextMode = if (navState.value.activeMode == AppMode.BUDGET) AppMode.SAVINGS else AppMode.BUDGET
        numpadInput.update { it.copy(isAddition = nextMode == AppMode.SAVINGS) }
        navState.update { current ->
            current.copy(
                activeMode = nextMode,
                historyCategoryFilterId = null,
                activeOverlay = if (current.activeOverlay == ActiveOverlay.HISTORY) ActiveOverlay.NONE else current.activeOverlay
            )
        }
    }

    fun swapOuterAndInnerCircles() {
        val currentOuter = repository.state.value.outerTimeframe
        val nextOuter = if (currentOuter == Timeframe.WEEK) Timeframe.MONTH else Timeframe.WEEK
        viewModelScope.launch {
            repository.setOuterTimeframe(nextOuter)
        }
    }

    fun setCategoryListExpanded(expanded: Boolean) {
        navState.update { current ->
            if (current.isCategoryListExpanded == expanded) current else current.copy(isCategoryListExpanded = expanded)
        }
    }

    fun selectCategory(categoryId: String) {
        navState.update { current ->
            if (current.activeMode == AppMode.BUDGET) {
                if (current.selectedBudgetCategoryId == categoryId) current
                else current.copy(selectedBudgetCategoryId = categoryId)
            } else {
                if (current.selectedSavingsCategoryId == categoryId) current
                else current.copy(selectedSavingsCategoryId = categoryId)
            }
        }
    }

    fun openNumpad(categoryId: String? = null) {
        val currentMode = navState.value.activeMode
        numpadInput.update { it.copy(isAddition = currentMode == AppMode.SAVINGS) }
        navState.update { current ->
            val updated = if (categoryId != null) {
                if (current.activeMode == AppMode.BUDGET) {
                    current.copy(selectedBudgetCategoryId = categoryId)
                } else {
                    current.copy(selectedSavingsCategoryId = categoryId)
                }
            } else {
                current
            }
            updated.copy(activeOverlay = ActiveOverlay.NUMPAD)
        }
    }

    fun openHistory() {
        navState.update {
            it.copy(
                activeOverlay = ActiveOverlay.HISTORY,
                historyCategoryFilterId = null
            )
        }
    }

    fun openSettings() {
        navState.update { it.copy(activeOverlay = ActiveOverlay.SETTINGS) }
    }

    fun closeOverlay() {
        navState.update { it.copy(activeOverlay = ActiveOverlay.NONE) }
    }

    fun setHistoryCategoryFilter(categoryId: String?) {
        navState.update { it.copy(historyCategoryFilterId = categoryId) }
    }

    fun onNumpadDigit(digit: Int) {
        numpadInput.update { current ->
            val next = BudgetMath.appendAtmDigit(current.cents, digit)
            if (next == current.cents) current else current.copy(cents = next)
        }
    }

    fun onNumpadBackspace() {
        numpadInput.update { current ->
            val next = BudgetMath.backspaceAtmDigit(current.cents)
            if (next == current.cents) current else current.copy(cents = next)
        }
    }

    fun onNumpadClear() {
        numpadInput.update { current ->
            if (current.cents == 0L) current else current.copy(cents = 0L)
        }
    }

    fun onNumpadToggleSign() {
        numpadInput.update { it.copy(isAddition = !it.isAddition) }
    }

    fun onNumpadNoteChanged(note: String) {
        val trimmed = note.take(120)
        numpadInput.update { current ->
            if (current.note == trimmed) current else current.copy(note = trimmed)
        }
    }

    fun onNumpadEnter(closeOverlayAfter: Boolean) {
        val numpad = numpadState.value
        val category = numpad.selectedCategory ?: return
        val amount = numpad.amountCents
        if (amount <= 0L) return

        val mode = numpad.activeMode
        val isAddition = numpad.isAddition
        val note = numpad.note

        viewModelScope.launch {
            val result = repository.recordEntry(
                mode = mode,
                categoryId = category.id,
                amountCents = amount,
                isAddition = isAddition,
                note = note
            )
            if (result != null) {
                val formatted = BudgetMath.formatCents(amount)
                val msg = when {
                    result.linkedSavingsCategoryName != null ->
                        "-$formatted ${category.name} · +$formatted → ${result.linkedSavingsCategoryName}"
                    mode == AppMode.BUDGET && !isAddition ->
                        "Spent $formatted in ${category.name}"
                    mode == AppMode.BUDGET && isAddition ->
                        "Added +$formatted to ${category.name}"
                    mode == AppMode.SAVINGS && isAddition ->
                        "Saved +$formatted to ${category.name}"
                    else ->
                        "Withdrew -$formatted from ${category.name}"
                }

                numpadInput.value = NumpadInputState(
                    cents = 0L,
                    isAddition = (navState.value.activeMode == AppMode.SAVINGS),
                    note = ""
                )
                navState.update { current ->
                    current.copy(
                        activeOverlay = if (closeOverlayAfter && current.activeOverlay == ActiveOverlay.NUMPAD) {
                            ActiveOverlay.NONE
                        } else {
                            current.activeOverlay
                        },
                        snackbarNotice = SnackbarNotice(message = msg, canUndoDelete = false)
                    )
                }
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            val removed = repository.deleteTransaction(transactionId)
            if (removed.isNotEmpty()) {
                lastDeletedTransactions = removed
                val msg = if (removed.size > 1) {
                    "Deleted entry and linked savings transfer"
                } else {
                    "Entry deleted"
                }
                navState.update {
                    it.copy(snackbarNotice = SnackbarNotice(message = msg, canUndoDelete = true))
                }
            }
        }
    }

    fun undoLastDelete() {
        val toRestore = lastDeletedTransactions
        if (toRestore.isEmpty()) return
        lastDeletedTransactions = emptyList()
        viewModelScope.launch {
            repository.restoreTransactions(toRestore)
            navState.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Restored", canUndoDelete = false))
            }
        }
    }

    fun dismissSnackbar() {
        navState.update { it.copy(snackbarNotice = null) }
    }

    fun saveCategory(category: BudgetCategory) {
        viewModelScope.launch {
            repository.upsertCategory(category)
            navState.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Saved ${category.name}"))
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            navState.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Category removed"))
            }
        }
    }

    class Factory(private val repository: BudgetRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BudgetViewModel(repository) as T
        }
    }
}
