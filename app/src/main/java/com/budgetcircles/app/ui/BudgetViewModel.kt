package com.budgetcircles.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.budgetcircles.app.data.BudgetRepository
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.CategoryMetrics
import com.budgetcircles.app.domain.RingSummary
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.Timeframe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveOverlay {
    NONE,
    NUMPAD,
    HISTORY,
    SETTINGS
}

data class HistoryRowItem(
    val transaction: CircleTransaction,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorArgb: Long
)

data class SnackbarNotice(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val canUndoDelete: Boolean = false
)

data class BudgetUiState(
    val isReady: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val monthlyBudgetCapCents: Long = 0L,
    val weekResetDayOfWeek: Int = 1,
    val allocatedMonthlyCents: Long = 0L,
    val dailySafeToSpendCents: Long = 0L,
    val activeMode: AppMode = AppMode.BUDGET,
    val outerTimeframe: Timeframe = Timeframe.WEEK,
    val innerTimeframe: Timeframe = Timeframe.MONTH,
    val isCategoryListExpanded: Boolean = false,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val budgetCategories: List<BudgetCategory> = emptyList(),
    val savingsCategories: List<BudgetCategory> = emptyList(),
    val activeMetrics: List<CategoryMetrics> = emptyList(),
    val allBudgetMetrics: List<CategoryMetrics> = emptyList(),
    val allSavingsMetrics: List<CategoryMetrics> = emptyList(),
    val outerRing: RingSummary = RingSummary(Timeframe.WEEK, AppMode.BUDGET, 0L, 0L, emptyList()),
    val innerRing: RingSummary = RingSummary(Timeframe.MONTH, AppMode.BUDGET, 0L, 0L, emptyList()),
    val selectedCategory: BudgetCategory? = null,
    val linkedSavingsForSelected: BudgetCategory? = null,
    val numpadCents: Long = 0L,
    val numpadIsAddition: Boolean = false,
    val numpadNote: String = "",
    val historyItems: List<HistoryRowItem> = emptyList(),
    val historyCategoryFilterId: String? = null,
    val snackbarNotice: SnackbarNotice? = null
)

private data class InteractionState(
    val isReady: Boolean = false,
    val activeMode: AppMode = AppMode.BUDGET,
    val isCategoryListExpanded: Boolean = false,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val selectedBudgetCategoryId: String? = null,
    val selectedSavingsCategoryId: String? = null,
    val numpadCents: Long = 0L,
    val numpadIsAddition: Boolean = false,
    val numpadNote: String = "",
    val historyCategoryFilterId: String? = null,
    val snackbarNotice: SnackbarNotice? = null
)

class BudgetViewModel(
    private val repository: BudgetRepository
) : ViewModel() {

    private val interaction = MutableStateFlow(InteractionState())
    private var lastDeletedTransactions: List<CircleTransaction> = emptyList()

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.state,
        interaction
    ) { store, ui ->
        val budgetCats = store.categories
            .filter { it.mode == AppMode.BUDGET }
            .sortedBy { it.sortOrder }
        val savingsCats = store.categories
            .filter { it.mode == AppMode.SAVINGS }
            .sortedBy { it.sortOrder }

        val budgetMetrics = BudgetMath.computeMetrics(
            categories = store.categories,
            transactions = store.transactions,
            mode = AppMode.BUDGET,
            weekResetDayOfWeek = store.weekResetDayOfWeek
        )
        val savingsMetrics = BudgetMath.computeMetrics(
            categories = store.categories,
            transactions = store.transactions,
            mode = AppMode.SAVINGS,
            weekResetDayOfWeek = store.weekResetDayOfWeek
        )
        val activeMetrics = if (ui.activeMode == AppMode.BUDGET) budgetMetrics else savingsMetrics

        val outerTf = store.outerTimeframe
        val innerTf = if (outerTf == Timeframe.WEEK) Timeframe.MONTH else Timeframe.WEEK

        val outerRing = BudgetMath.buildRingSummary(activeMetrics, outerTf, ui.activeMode)
        val innerRing = BudgetMath.buildRingSummary(activeMetrics, innerTf, ui.activeMode)

        val allocatedMonthly = BudgetMath.totalAllocatedMonthlyCents(budgetMetrics, savingsMetrics)
        val dailySafe = if (ui.activeMode == AppMode.BUDGET) {
            BudgetMath.dailySafeToSpendCents(
                remainingCents = outerRing.totalCurrentCents,
                timeframe = outerTf,
                weekResetDayOfWeek = store.weekResetDayOfWeek
            )
        } else {
            0L
        }

        val activeCats = if (ui.activeMode == AppMode.BUDGET) budgetCats else savingsCats
        val desiredCatId = if (ui.activeMode == AppMode.BUDGET) {
            ui.selectedBudgetCategoryId
        } else {
            ui.selectedSavingsCategoryId
        }
        val selectedCategory = activeCats.find { it.id == desiredCatId } ?: activeCats.firstOrNull()

        val linkedSavings = if (ui.activeMode == AppMode.BUDGET && selectedCategory?.linkedSavingsCategoryId != null) {
            savingsCats.find { it.id == selectedCategory.linkedSavingsCategoryId }
        } else {
            null
        }

        val categoryLookup = store.categories.associateBy { it.id }
        val modeTransactions = store.transactions
            .filter { it.mode == ui.activeMode }
            .filter { tx -> ui.historyCategoryFilterId == null || tx.categoryId == ui.historyCategoryFilterId }
            .sortedByDescending { it.timestampEpochMillis }
            .map { tx ->
                val cat = categoryLookup[tx.categoryId]
                HistoryRowItem(
                    transaction = tx,
                    categoryName = cat?.name ?: "Unknown",
                    categoryIconKey = cat?.iconKey ?: "star",
                    categoryColorArgb = cat?.colorArgb ?: 0xFF94A3B8L
                )
            }

        BudgetUiState(
            isReady = ui.isReady,
            hasCompletedOnboarding = store.hasCompletedOnboarding,
            hasSeenTutorial = store.hasSeenTutorial,
            monthlyBudgetCapCents = store.monthlyBudgetCapCents,
            weekResetDayOfWeek = store.weekResetDayOfWeek,
            allocatedMonthlyCents = allocatedMonthly,
            dailySafeToSpendCents = dailySafe,
            activeMode = ui.activeMode,
            outerTimeframe = outerTf,
            innerTimeframe = innerTf,
            isCategoryListExpanded = ui.isCategoryListExpanded,
            activeOverlay = ui.activeOverlay,
            budgetCategories = budgetCats,
            savingsCategories = savingsCats,
            activeMetrics = activeMetrics,
            allBudgetMetrics = budgetMetrics,
            allSavingsMetrics = savingsMetrics,
            outerRing = outerRing,
            innerRing = innerRing,
            selectedCategory = selectedCategory,
            linkedSavingsForSelected = linkedSavings,
            numpadCents = ui.numpadCents,
            numpadIsAddition = ui.numpadIsAddition,
            numpadNote = ui.numpadNote,
            historyItems = modeTransactions,
            historyCategoryFilterId = ui.historyCategoryFilterId,
            snackbarNotice = ui.snackbarNotice
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BudgetUiState()
    )

    init {
        viewModelScope.launch {
            repository.initialize()
            interaction.update { it.copy(isReady = true) }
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
            interaction.update {
                it.copy(
                    activeMode = AppMode.BUDGET,
                    numpadIsAddition = false,
                    activeOverlay = ActiveOverlay.NONE,
                    isCategoryListExpanded = false
                )
            }
        }
    }

    fun skipOnboardingWithSampleBudget() {
        viewModelScope.launch {
            repository.loadSampleStarterBudget()
            interaction.update {
                it.copy(
                    activeMode = AppMode.BUDGET,
                    numpadIsAddition = false,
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
            interaction.update {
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
            interaction.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Budget settings updated"))
            }
        }
    }

    fun toggleMode() {
        interaction.update { current ->
            val nextMode = if (current.activeMode == AppMode.BUDGET) AppMode.SAVINGS else AppMode.BUDGET
            current.copy(
                activeMode = nextMode,
                numpadIsAddition = (nextMode == AppMode.SAVINGS),
                historyCategoryFilterId = null,
                activeOverlay = if (current.activeOverlay == ActiveOverlay.HISTORY) ActiveOverlay.NONE else current.activeOverlay
            )
        }
    }

    fun setMode(mode: AppMode) {
        interaction.update { current ->
            if (current.activeMode == mode) return@update current
            current.copy(
                activeMode = mode,
                numpadIsAddition = (mode == AppMode.SAVINGS),
                historyCategoryFilterId = null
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
        interaction.update { it.copy(isCategoryListExpanded = expanded) }
    }

    fun selectCategory(categoryId: String) {
        interaction.update { current ->
            if (current.activeMode == AppMode.BUDGET) {
                current.copy(selectedBudgetCategoryId = categoryId)
            } else {
                current.copy(selectedSavingsCategoryId = categoryId)
            }
        }
    }

    fun openNumpad(categoryId: String? = null) {
        interaction.update { current ->
            val updated = if (categoryId != null) {
                if (current.activeMode == AppMode.BUDGET) {
                    current.copy(selectedBudgetCategoryId = categoryId)
                } else {
                    current.copy(selectedSavingsCategoryId = categoryId)
                }
            } else {
                current
            }
            updated.copy(
                activeOverlay = ActiveOverlay.NUMPAD,
                numpadIsAddition = (updated.activeMode == AppMode.SAVINGS)
            )
        }
    }

    fun openHistory() {
        interaction.update {
            it.copy(
                activeOverlay = ActiveOverlay.HISTORY,
                historyCategoryFilterId = null
            )
        }
    }

    fun openSettings() {
        interaction.update { it.copy(activeOverlay = ActiveOverlay.SETTINGS) }
    }

    fun closeOverlay() {
        interaction.update { it.copy(activeOverlay = ActiveOverlay.NONE) }
    }

    fun setHistoryCategoryFilter(categoryId: String?) {
        interaction.update { it.copy(historyCategoryFilterId = categoryId) }
    }

    fun onNumpadDigit(digit: Int) {
        interaction.update { current ->
            current.copy(numpadCents = BudgetMath.appendAtmDigit(current.numpadCents, digit))
        }
    }

    fun onNumpadBackspace() {
        interaction.update { current ->
            current.copy(numpadCents = BudgetMath.backspaceAtmDigit(current.numpadCents))
        }
    }

    fun onNumpadClear() {
        interaction.update { it.copy(numpadCents = 0L) }
    }

    fun onNumpadToggleSign() {
        interaction.update { it.copy(numpadIsAddition = !it.numpadIsAddition) }
    }

    fun onNumpadNoteChanged(note: String) {
        interaction.update { it.copy(numpadNote = note.take(120)) }
    }

    fun onNumpadEnter(closeOverlayAfter: Boolean) {
        val snapshot = uiState.value
        val category = snapshot.selectedCategory ?: return
        val amount = snapshot.numpadCents
        if (amount <= 0L) return

        val mode = snapshot.activeMode
        val isAddition = snapshot.numpadIsAddition
        val note = snapshot.numpadNote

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

                interaction.update { current ->
                    current.copy(
                        numpadCents = 0L,
                        numpadNote = "",
                        numpadIsAddition = (current.activeMode == AppMode.SAVINGS),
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
                interaction.update {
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
            interaction.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Restored", canUndoDelete = false))
            }
        }
    }

    fun dismissSnackbar() {
        interaction.update { it.copy(snackbarNotice = null) }
    }

    fun saveCategory(category: BudgetCategory) {
        viewModelScope.launch {
            repository.upsertCategory(category)
            interaction.update {
                it.copy(snackbarNotice = SnackbarNotice(message = "Saved ${category.name}"))
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            interaction.update {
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
