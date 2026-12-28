package com.budgetcircles.app.data

import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.CategoryBillFilter
import com.budgetcircles.app.model.CategorySortOption
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.Timeframe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

interface BudgetDataStore {
    suspend fun load(): BudgetCirclesStoreData?
    suspend fun save(data: BudgetCirclesStoreData)
}

class JsonFileBudgetDataStore(
    private val file: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BudgetDataStore {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun load(): BudgetCirclesStoreData? = withContext(ioDispatcher) {
        if (!file.exists()) return@withContext null
        runCatching {
            val content = file.readText()
            if (content.isBlank()) null else json.decodeFromString<BudgetCirclesStoreData>(content)
        }.getOrNull()
    }

    override suspend fun save(data: BudgetCirclesStoreData) = withContext(ioDispatcher) {
        file.parentFile?.mkdirs()
        val tempFile = File(file.parentFile, "${file.name}.tmp")
        val encoded = json.encodeToString(data)
        tempFile.writeText(encoded)
        if (!tempFile.renameTo(file)) {
            file.writeText(encoded)
            tempFile.delete()
        }
    }
}

class InMemoryBudgetDataStore(
    private var initial: BudgetCirclesStoreData? = null
) : BudgetDataStore {
    override suspend fun load(): BudgetCirclesStoreData? = initial
    override suspend fun save(data: BudgetCirclesStoreData) {
        initial = data
    }
}

data class RecordedEntryResult(
    val primary: CircleTransaction,
    val linkedSavingsTransaction: CircleTransaction?,
    val linkedSavingsCategoryName: String?
)

class BudgetRepository(
    private val dataStore: BudgetDataStore,
    private val starterFactory: () -> BudgetCirclesStoreData = { StarterData.create() },
    private val onDataPersisted: () -> Unit = {}
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(BudgetCirclesStoreData())
    val state: StateFlow<BudgetCirclesStoreData> = _state.asStateFlow()

    suspend fun initialize(
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        mutex.withLock {
            val loaded = dataStore.load()
            if (loaded != null) {
                val migrated = if (!loaded.hasCompletedOnboarding && loaded.categories.isNotEmpty()) {
                    loaded.copy(hasCompletedOnboarding = true)
                } else {
                    loaded
                }
                val (afterBills, didAutoDeduct) = applyAutoDeductBills(migrated, today, zoneId)
                _state.value = afterBills
                if (didAutoDeduct || afterBills != loaded) {
                    dataStore.save(afterBills)
                    onDataPersisted()
                }
            } else {
                _state.value = BudgetCirclesStoreData(
                    hasCompletedOnboarding = false,
                    hasSeenTutorial = false
                )
            }
        }
    }

    /**
     * Checks any Fixed Monthly Bill categories with an autoDeductDayOfMonth set.
     * If today is on or past that day in the current month and the bill has not yet been
     * auto-deducted for this YYYY-MM, automatically creates the monthly bill transaction once.
     */
    internal fun applyAutoDeductBills(
        data: BudgetCirclesStoreData,
        today: LocalDate,
        zoneId: ZoneId
    ): Pair<BudgetCirclesStoreData, Boolean> {
        val currentYm = YearMonth.from(today)
        val currentYmStr = currentYm.toString()
        val monthLength = currentYm.lengthOfMonth()

        var changed = false
        val newTransactions = mutableListOf<CircleTransaction>()
        val updatedCategories = data.categories.map { cat ->
            val dueDayRaw = cat.autoDeductDayOfMonth
            if (cat.mode == AppMode.BUDGET &&
                cat.isFixedBill &&
                dueDayRaw != null &&
                cat.monthlyAmountCents > 0L &&
                cat.lastAutoDeductYearMonth != currentYmStr
            ) {
                val effectiveDueDay = dueDayRaw.coerceIn(1, monthLength)
                if (today.dayOfMonth >= effectiveDueDay) {
                    val dueDate = LocalDate.of(today.year, today.month, effectiveDueDay)
                    val dueMillis = dueDate.atTime(9, 0).atZone(zoneId).toInstant().toEpochMilli()
                    newTransactions.add(
                        CircleTransaction(
                            id = "auto_bill_${cat.id}_$currentYmStr",
                            categoryId = cat.id,
                            mode = AppMode.BUDGET,
                            amountCents = cat.monthlyAmountCents,
                            isAddition = false,
                            note = "Auto monthly bill",
                            timestampEpochMillis = dueMillis
                        )
                    )
                    changed = true
                    cat.copy(lastAutoDeductYearMonth = currentYmStr)
                } else {
                    cat
                }
            } else {
                cat
            }
        }

        if (!changed) return data to false
        val mergedTxs = (newTransactions + data.transactions)
            .sortedByDescending { it.timestampEpochMillis }
        return data.copy(
            categories = updatedCategories,
            transactions = mergedTxs
        ) to true
    }

    suspend fun completeOnboarding(
        monthlyBudgetCapCents: Long,
        weekResetDayOfWeek: Int,
        categories: List<BudgetCategory>
    ) {
        mutateAndPersist { current ->
            val indexed = categories
                .groupBy { it.mode }
                .values
                .flatMap { modeList ->
                    modeList.mapIndexed { idx, cat -> cat.copy(sortOrder = idx) }
                }
            current.copy(
                categories = indexed,
                transactions = emptyList(),
                monthlyBudgetCapCents = monthlyBudgetCapCents.coerceAtLeast(0L),
                weekResetDayOfWeek = weekResetDayOfWeek.coerceIn(1, 7),
                hasCompletedOnboarding = true,
                hasSeenTutorial = false
            )
        }
    }

    suspend fun loadSampleStarterBudget() {
        mutateAndPersist {
            starterFactory().copy(
                monthlyBudgetCapCents = 2500_00L,
                hasCompletedOnboarding = true,
                hasSeenTutorial = false
            )
        }
    }

    suspend fun markTutorialCompleted() {
        mutateAndPersist { current -> current.copy(hasSeenTutorial = true) }
    }

    suspend fun reopenTutorial() {
        mutateAndPersist { current -> current.copy(hasSeenTutorial = false) }
    }

    suspend fun updateBudgetProfile(
        monthlyBudgetCapCents: Long,
        weekResetDayOfWeek: Int
    ) {
        mutateAndPersist { current ->
            current.copy(
                monthlyBudgetCapCents = monthlyBudgetCapCents.coerceAtLeast(0L),
                weekResetDayOfWeek = weekResetDayOfWeek.coerceIn(1, 7)
            )
        }
    }

    suspend fun setSortAndFilter(
        sortOption: CategorySortOption,
        billFilter: CategoryBillFilter
    ) {
        mutateAndPersist { current ->
            current.copy(
                categorySortOption = sortOption,
                categoryBillFilter = billFilter
            )
        }
    }

    suspend fun reorderCategories(mode: AppMode, orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        mutateAndPersist { current ->
            val orderIndex = orderedIds.withIndex().associate { (idx, id) -> id to idx }
            val updated = current.categories.map { cat ->
                if (cat.mode == mode) {
                    val newIdx = orderIndex[cat.id]
                    if (newIdx != null) cat.copy(sortOrder = newIdx) else cat
                } else {
                    cat
                }
            }
            current.copy(
                categories = updated,
                categorySortOption = CategorySortOption.CUSTOM
            )
        }
    }

    suspend fun importData(imported: BudgetCirclesStoreData) {
        mutateAndPersist {
            imported.copy(
                hasCompletedOnboarding = true,
                hasSeenTutorial = true
            )
        }
    }

    suspend fun setOuterTimeframe(timeframe: Timeframe) {
        mutateAndPersist { current -> current.copy(outerTimeframe = timeframe) }
    }

    suspend fun recordEntry(
        mode: AppMode,
        categoryId: String,
        amountCents: Long,
        isAddition: Boolean,
        note: String,
        timestampEpochMillis: Long = System.currentTimeMillis()
    ): RecordedEntryResult? {
        if (amountCents <= 0L) return null
        var result: RecordedEntryResult? = null

        mutateAndPersist { current ->
            val category = current.categories.find { it.id == categoryId && it.mode == mode }
                ?: return@mutateAndPersist current

            val trimmedNote = note.trim()
            val primaryId = UUID.randomUUID().toString()

            val linkedSavingsCat = if (mode == AppMode.BUDGET && !isAddition && category.linkedSavingsCategoryId != null) {
                current.categories.find {
                    it.id == category.linkedSavingsCategoryId && it.mode == AppMode.SAVINGS
                }
            } else {
                null
            }

            val linkedId = if (linkedSavingsCat != null) UUID.randomUUID().toString() else null

            val primaryTx = CircleTransaction(
                id = primaryId,
                categoryId = category.id,
                mode = mode,
                amountCents = amountCents,
                isAddition = isAddition,
                note = trimmedNote,
                timestampEpochMillis = timestampEpochMillis,
                linkedTransactionId = linkedId,
                isAutoLinkedTransfer = false
            )

            val linkedTx = linkedSavingsCat?.let { savingsCat ->
                CircleTransaction(
                    id = linkedId!!,
                    categoryId = savingsCat.id,
                    mode = AppMode.SAVINGS,
                    amountCents = amountCents,
                    isAddition = true,
                    note = trimmedNote.ifEmpty { "From ${category.name} budget" },
                    timestampEpochMillis = timestampEpochMillis,
                    linkedTransactionId = primaryId,
                    isAutoLinkedTransfer = true
                )
            }

            result = RecordedEntryResult(
                primary = primaryTx,
                linkedSavingsTransaction = linkedTx,
                linkedSavingsCategoryName = linkedSavingsCat?.name
            )

            val newTransactions = buildList {
                add(primaryTx)
                if (linkedTx != null) add(linkedTx)
                addAll(current.transactions)
            }.sortedByDescending { it.timestampEpochMillis }

            current.copy(transactions = newTransactions)
        }

        return result
    }

    /**
     * Edits an existing transaction (amount, category, sign, note, and/or timestamp).
     * If paired with an auto-linked savings transfer, synchronizes amount, note, and timestamp cleanly.
     */
    suspend fun updateTransaction(
        transactionId: String,
        newCategoryId: String,
        newAmountCents: Long,
        newIsAddition: Boolean,
        newNote: String,
        newTimestampEpochMillis: Long
    ) {
        if (newAmountCents <= 0L) return
        mutateAndPersist { current ->
            val existing = current.transactions.find { it.id == transactionId }
                ?: return@mutateAndPersist current
            val trimmedNote = newNote.trim()
            val pairedId = existing.linkedTransactionId

            val updatedList = current.transactions.map { tx ->
                when (tx.id) {
                    transactionId -> tx.copy(
                        categoryId = newCategoryId,
                        amountCents = newAmountCents,
                        isAddition = newIsAddition,
                        note = trimmedNote,
                        timestampEpochMillis = newTimestampEpochMillis
                    )
                    pairedId -> tx.copy(
                        amountCents = newAmountCents,
                        note = trimmedNote.ifEmpty { tx.note },
                        timestampEpochMillis = newTimestampEpochMillis
                    )
                    else -> tx
                }
            }.sortedByDescending { it.timestampEpochMillis }

            current.copy(transactions = updatedList)
        }
    }

    suspend fun deleteTransaction(transactionId: String): List<CircleTransaction> {
        var removed: List<CircleTransaction> = emptyList()
        mutateAndPersist { current ->
            val target = current.transactions.find { it.id == transactionId }
                ?: return@mutateAndPersist current
            val idsToRemove = buildSet {
                add(target.id)
                target.linkedTransactionId?.let { add(it) }
            }
            removed = current.transactions.filter { it.id in idsToRemove }
            current.copy(transactions = current.transactions.filterNot { it.id in idsToRemove })
        }
        return removed
    }

    suspend fun restoreTransactions(transactions: List<CircleTransaction>) {
        if (transactions.isEmpty()) return
        mutateAndPersist { current ->
            val existingIds = current.transactions.map { it.id }.toSet()
            val toAdd = transactions.filterNot { it.id in existingIds }
            val merged = (toAdd + current.transactions).sortedByDescending { it.timestampEpochMillis }
            current.copy(transactions = merged)
        }
    }

    suspend fun upsertCategory(category: BudgetCategory) {
        mutateAndPersist { current ->
            val exists = current.categories.any { it.id == category.id }
            val updatedCategories = if (exists) {
                current.categories.map { if (it.id == category.id) category else it }
            } else {
                val nextOrder = (current.categories
                    .filter { it.mode == category.mode }
                    .maxOfOrNull { it.sortOrder } ?: -1) + 1
                current.categories + category.copy(sortOrder = nextOrder)
            }
            current.copy(categories = updatedCategories)
        }
    }

    suspend fun deleteCategory(categoryId: String) {
        mutateAndPersist { current ->
            val remainingCategories = current.categories
                .filterNot { it.id == categoryId }
                .map { cat ->
                    if (cat.linkedSavingsCategoryId == categoryId) {
                        cat.copy(linkedSavingsCategoryId = null)
                    } else {
                        cat
                    }
                }
            val remainingTransactions = current.transactions.filterNot { it.categoryId == categoryId }
            current.copy(
                categories = remainingCategories,
                transactions = remainingTransactions
            )
        }
    }

    private suspend fun mutateAndPersist(
        transform: (BudgetCirclesStoreData) -> BudgetCirclesStoreData
    ) {
        mutex.withLock {
            val updated = transform(_state.value)
            _state.value = updated
            dataStore.save(updated)
            onDataPersisted()
        }
    }
}
