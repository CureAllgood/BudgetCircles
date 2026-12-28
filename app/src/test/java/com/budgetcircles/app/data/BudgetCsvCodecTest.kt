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

    @Test
    fun fixedBillAndSortFilterFields_roundTripAndV1BackupsStillDecode() {
        val v1Csv = """
            SECTION,PROFILE,schema_version,monthly_budget_cap_dollars,week_reset_day,outer_timeframe,has_completed_onboarding,has_seen_tutorial
            PROFILE,1,2000.00,1,WEEK,true,true
            SECTION,CATEGORY,id,mode,name,icon_key,color_hex,input_period,weekly_dollars,monthly_dollars,savings_goal_mode,target_total_dollars,target_date,linked_savings_category_id,sort_order
            CATEGORY,c1,BUDGET,Groceries,groceries,#34D399,WEEKLY,100.00,433.33,RECURRING,0.00,,,0
        """.trimIndent()
        val decodedV1 = BudgetCsvCodec.decode(v1Csv).getOrThrow()
        assertEquals(1, decodedV1.categories.size)
        assertEquals(false, decodedV1.categories.single().isFixedBill)
        assertEquals(com.budgetcircles.app.model.CategorySortOption.CUSTOM, decodedV1.categorySortOption)

        val v2Data = BudgetCirclesStoreData(
            monthlyBudgetCapCents = 3000_00L,
            categorySortOption = com.budgetcircles.app.model.CategorySortOption.HIGH_TO_LOW,
            categoryBillFilter = com.budgetcircles.app.model.CategoryBillFilter.FLEXIBLE,
            categories = listOf(
                BudgetCategory(
                    id = "rent", name = "Rent", iconKey = "home", colorArgb = 0xFF38BDF8L,
                    mode = AppMode.BUDGET, monthlyAmountCents = 1950_00L, weeklyAmountCents = 450_00L,
                    isFixedBill = true, autoDeductDayOfMonth = 1, lastAutoDeductYearMonth = "2026-12"
                )
            )
        )
        val decodedV2 = BudgetCsvCodec.decode(BudgetCsvCodec.encode(v2Data)).getOrThrow()
        assertEquals(com.budgetcircles.app.model.CategorySortOption.HIGH_TO_LOW, decodedV2.categorySortOption)
        assertEquals(com.budgetcircles.app.model.CategoryBillFilter.FLEXIBLE, decodedV2.categoryBillFilter)
        assertEquals(true, decodedV2.categories.single().isFixedBill)
        assertEquals(1, decodedV2.categories.single().autoDeductDayOfMonth)
        assertEquals("2026-12", decodedV2.categories.single().lastAutoDeductYearMonth)
    }
}
