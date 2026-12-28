package com.budgetcircles.app.data

import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.SavingsGoalMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetRepositoryTest {

    @Test
    fun subtractingFromLinkedBudgetCategory_automaticallyAddsToSavings() = runTest {
        val savCat = BudgetCategory(
            id = "sav_vac",
            name = "Vacation",
            iconKey = "travel",
            colorArgb = 0xFF2DD4BFL,
            mode = AppMode.SAVINGS,
            savingsGoalMode = SavingsGoalMode.RECURRING,
            weeklyAmountCents = 50_00L,
            monthlyAmountCents = 216_67L
        )
        val budCat = BudgetCategory(
            id = "bud_vac",
            name = "Vacation",
            iconKey = "travel",
            colorArgb = 0xFF2DD4BFL,
            mode = AppMode.BUDGET,
            weeklyAmountCents = 50_00L,
            monthlyAmountCents = 216_67L,
            linkedSavingsCategoryId = "sav_vac"
        )
        val repo = BudgetRepository(
            dataStore = InMemoryBudgetDataStore(
                BudgetCirclesStoreData(categories = listOf(budCat, savCat))
            )
        )
        repo.initialize()

        // Subtract $25.00 from Budget -> should auto-create +$25.00 Savings contribution!
        val result = repo.recordEntry(
            mode = AppMode.BUDGET,
            categoryId = "bud_vac",
            amountCents = 25_00L,
            isAddition = false,
            note = "Hotel fund"
        )
        assertNotNull(result)
        assertNotNull(result!!.linkedSavingsTransaction)
        assertEquals("Vacation", result.linkedSavingsCategoryName)

        val allTxs = repo.state.value.transactions
        assertEquals(2, allTxs.size)

        val budgetTxs = allTxs.filter { it.mode == AppMode.BUDGET }
        val savingsTxs = allTxs.filter { it.mode == AppMode.SAVINGS }
        assertEquals(1, budgetTxs.size)
        assertEquals(1, savingsTxs.size)
        assertEquals(false, budgetTxs.single().isAddition)
        assertEquals(true, savingsTxs.single().isAddition)
        assertTrue(savingsTxs.single().isAutoLinkedTransfer)
        assertEquals(25_00L, savingsTxs.single().amountCents)

        // Adding (+) to Budget should NOT auto-add to Savings
        val refundResult = repo.recordEntry(
            mode = AppMode.BUDGET,
            categoryId = "bud_vac",
            amountCents = 10_00L,
            isAddition = true,
            note = "Refund"
        )
        assertNotNull(refundResult)
        assertNull(refundResult!!.linkedSavingsTransaction)
        assertEquals(1, repo.state.value.transactions.count { it.mode == AppMode.SAVINGS })

        // Deleting the linked budget transaction removes both paired entries & undo restores both
        val removed = repo.deleteTransaction(result.primary.id)
        assertEquals(2, removed.size)
        assertEquals(1, repo.state.value.transactions.size)

        repo.restoreTransactions(removed)
        assertEquals(3, repo.state.value.transactions.size)
    }

    @Test
    fun freshLaunch_requiresOnboardingThenTutorial() = runTest {
        val repo = BudgetRepository(dataStore = InMemoryBudgetDataStore(initial = null))
        repo.initialize()

        assertEquals(false, repo.state.value.hasCompletedOnboarding)
        assertEquals(false, repo.state.value.hasSeenTutorial)
        assertTrue(repo.state.value.categories.isEmpty())

        val budCat = BudgetCategory(
            id = "b1", name = "Groceries", iconKey = "groceries", colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET, weeklyAmountCents = 150_00L, monthlyAmountCents = 650_00L
        )
        val savCat = BudgetCategory(
            id = "s1", name = "Emergency", iconKey = "savings", colorArgb = 0xFF4ADE80L,
            mode = AppMode.SAVINGS, savingsGoalMode = SavingsGoalMode.RECURRING,
            weeklyAmountCents = 50_00L, monthlyAmountCents = 216_67L
        )

        repo.completeOnboarding(
            monthlyBudgetCapCents = 2500_00L,
            weekResetDayOfWeek = 7,
            categories = listOf(budCat, savCat)
        )

        assertTrue(repo.state.value.hasCompletedOnboarding)
        assertEquals(false, repo.state.value.hasSeenTutorial)
        assertEquals(2500_00L, repo.state.value.monthlyBudgetCapCents)
        assertEquals(7, repo.state.value.weekResetDayOfWeek)
        assertEquals(2, repo.state.value.categories.size)

        repo.markTutorialCompleted()
        assertTrue(repo.state.value.hasSeenTutorial)

        repo.reopenTutorial()
        assertEquals(false, repo.state.value.hasSeenTutorial)
    }

    @Test
    fun fixedBillAutoDeduct_runsOncePerMonthAndUpdatesAndReordersWork() = runTest {
        val rent = BudgetCategory(
            id = "rent", name = "Rent", iconKey = "home", colorArgb = 0xFF38BDF8L,
            mode = AppMode.BUDGET, monthlyAmountCents = 1950_00L, weeklyAmountCents = 450_00L,
            isFixedBill = true, autoDeductDayOfMonth = 1, sortOrder = 0
        )
        val food = BudgetCategory(
            id = "food", name = "Groceries", iconKey = "groceries", colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET, monthlyAmountCents = 500_00L, weeklyAmountCents = 115_38L,
            sortOrder = 1
        )
        val store = InMemoryBudgetDataStore(
            BudgetCirclesStoreData(
                categories = listOf(rent, food),
                hasCompletedOnboarding = true,
                hasSeenTutorial = true
            )
        )
        val repo = BudgetRepository(dataStore = store)
        val jan5 = java.time.LocalDate.of(2027, 1, 5)

        // First init on Jan 5 -> auto-deducts Rent once for 2027-01
        repo.initialize(today = jan5, zoneId = java.time.ZoneOffset.UTC)
        assertEquals(1, repo.state.value.transactions.size)
        assertEquals(1950_00L, repo.state.value.transactions.single().amountCents)
        assertEquals("2027-01", repo.state.value.categories.first { it.id == "rent" }.lastAutoDeductYearMonth)

        // Second init in same month -> does NOT duplicate auto-deduct
        repo.initialize(today = jan5.plusDays(3), zoneId = java.time.ZoneOffset.UTC)
        assertEquals(1, repo.state.value.transactions.size)

        // Edit transaction amount, note, and category
        val txId = repo.state.value.transactions.single().id
        repo.updateTransaction(
            transactionId = txId,
            newCategoryId = "food",
            newAmountCents = 88_50L,
            newIsAddition = false,
            newNote = "Edited note",
            newTimestampEpochMillis = 123456789L
        )
        val edited = repo.state.value.transactions.single()
        assertEquals("food", edited.categoryId)
        assertEquals(88_50L, edited.amountCents)
        assertEquals("Edited note", edited.note)
        assertEquals(123456789L, edited.timestampEpochMillis)

        // Reorder categories
        repo.reorderCategories(AppMode.BUDGET, listOf("food", "rent"))
        val orderedNames = repo.state.value.categories.sortedBy { it.sortOrder }.map { it.name }
        assertEquals(listOf("Groceries", "Rent"), orderedNames)
    }
}
