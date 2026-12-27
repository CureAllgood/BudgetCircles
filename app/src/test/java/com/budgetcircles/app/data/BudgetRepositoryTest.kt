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
}
