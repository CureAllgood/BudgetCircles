package com.budgetcircles.app.data

import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BudgetCsvCodecTest {

    @Test
    fun roundTripEncodeDecode_preservesAllFieldsAndSpecialCharacters() {
        val targetDate = LocalDate.of(2027, 9, 15)
        val ts1 = Instant.parse("2026-12-27T18:30:00Z").toEpochMilli()
        val ts2 = Instant.parse("2026-12-26T12:15:45Z").toEpochMilli()

        val original = BudgetCirclesStoreData(
            monthlyBudgetCapCents = 3250_50L,
            weekResetDayOfWeek = 7,
            outerTimeframe = Timeframe.MONTH,
            hasCompletedOnboarding = true,
            hasSeenTutorial = true,
            categories = listOf(
                BudgetCategory(
                    id = "bud_1",
                    name = "Food, \"Fancy\" & Groceries",
                    iconKey = "groceries",
                    colorArgb = 0xFF34D399L,
                    mode = AppMode.BUDGET,
                    inputPeriod = AmountInputPeriod.WEEKLY,
                    weeklyAmountCents = 150_25L,
                    monthlyAmountCents = 651_08L,
                    linkedSavingsCategoryId = "sav_1",
                    sortOrder = 0
                ),
                BudgetCategory(
                    id = "sav_1",
                    name = "Japan Trip",
                    iconKey = "travel",
                    colorArgb = 0xFF2DD4BFL,
                    mode = AppMode.SAVINGS,
                    savingsGoalMode = SavingsGoalMode.TARGET_DATE,
                    targetTotalCents = 4500_00L,
                    targetDateEpochDay = targetDate.toEpochDay(),
                    sortOrder = 0
                ),
                BudgetCategory(
                    id = "sav_2",
                    name = "Emergency",
                    iconKey = "savings",
                    colorArgb = 0xFF4ADE80L,
                    mode = AppMode.SAVINGS,
                    inputPeriod = AmountInputPeriod.MONTHLY,
                    weeklyAmountCents = 92_31L,
                    monthlyAmountCents = 400_00L,
                    savingsGoalMode = SavingsGoalMode.RECURRING,
                    sortOrder = 1
                )
            ),
            transactions = listOf(
                CircleTransaction(
                    id = "tx_1",
                    categoryId = "bud_1",
                    mode = AppMode.BUDGET,
                    amountCents = 42_75L,
                    isAddition = false,
                    note = "Trader Joe's, \"organic\" apples\nline 2",
                    timestampEpochMillis = ts1,
                    linkedTransactionId = "tx_2",
                    isAutoLinkedTransfer = false
                ),
                CircleTransaction(
                    id = "tx_2",
                    categoryId = "sav_1",
                    mode = AppMode.SAVINGS,
                    amountCents = 42_75L,
                    isAddition = true,
                    note = "Auto transfer",
                    timestampEpochMillis = ts2,
                    linkedTransactionId = "tx_1",
                    isAutoLinkedTransfer = true
                )
            )
        )

        val csv = BudgetCsvCodec.encode(original)
        // Simulate Windows CRLF + UTF-8 BOM from Excel / Google Sheets
        val withBomAndCrlf = "\uFEFF" + csv.replace("\n", "\r\n")

        val decodedResult = BudgetCsvCodec.decode(withBomAndCrlf)
        assertTrue(decodedResult.isSuccess)
        val decoded = decodedResult.getOrThrow()

        assertEquals(original.monthlyBudgetCapCents, decoded.monthlyBudgetCapCents)
        assertEquals(original.weekResetDayOfWeek, decoded.weekResetDayOfWeek)
        assertEquals(original.outerTimeframe, decoded.outerTimeframe)
        assertEquals(original.hasCompletedOnboarding, decoded.hasCompletedOnboarding)
        assertEquals(original.hasSeenTutorial, decoded.hasSeenTutorial)
        assertEquals(original.categories, decoded.categories)
        assertEquals(original.transactions, decoded.transactions)
    }

    @Test
    fun decode_rejectsUnrelatedOrEmptyFile() {
        assertTrue(BudgetCsvCodec.decode("").isFailure)
        assertTrue(BudgetCsvCodec.decode("hello,world\n1,2").isFailure)
    }
}
