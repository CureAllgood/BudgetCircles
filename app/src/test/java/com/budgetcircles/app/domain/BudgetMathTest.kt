package com.budgetcircles.app.domain

import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CategoryBillFilter
import com.budgetcircles.app.model.CategorySortOption
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BudgetMathTest {

    private val utc = ZoneOffset.UTC

    @Test
    fun weeklyMonthlyAutoConversion_isConsistent() {
        val monthly = BudgetMath.monthlyFromWeekly(100_00L) // $100/wk -> $433.33/mo
        assertEquals(433_33L, monthly)

        val weekly = BudgetMath.weeklyFromMonthly(433_33L) // -> $100.00/wk
        assertEquals(100_00L, weekly)
    }

    @Test
    fun atmAutoCents_appendsAndBackspacesCorrectly() {
        var cents = 0L
        cents = BudgetMath.appendAtmDigit(cents, 1)
        assertEquals(1L, cents)
        cents = BudgetMath.appendAtmDigit(cents, 2)
        assertEquals(12L, cents)
        cents = BudgetMath.appendAtmDigit(cents, 5)
        assertEquals(125L, cents)
        cents = BudgetMath.appendAtmDigit(cents, 0)
        assertEquals(1250L, cents)
        assertEquals("$12.50", BudgetMath.formatCents(cents))

        cents = BudgetMath.backspaceAtmDigit(cents)
        assertEquals(125L, cents)
        assertEquals("$1.25", BudgetMath.formatCents(cents))
    }

    @Test
    fun budgetMetrics_resetOnMondayAndFirstOfMonth() {
        // Wednesday, Dec 10, 2025 -> Week start = Monday Dec 8, Month start = Dec 1
        val today = LocalDate.of(2025, 12, 10)
        val cat = BudgetCategory(
            id = "groc",
            name = "Groceries",
            iconKey = "groceries",
            colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET,
            inputPeriod = AmountInputPeriod.WEEKLY,
            weeklyAmountCents = 100_00L,
            monthlyAmountCents = 400_00L
        )

        val prevMonthTx = CircleTransaction(
            id = "t1",
            categoryId = "groc",
            mode = AppMode.BUDGET,
            amountCents = 50_00L,
            isAddition = false,
            timestampEpochMillis = LocalDate.of(2025, 11, 29).atTime(12, 0).toInstant(utc).toEpochMilli()
        )
        val earlierThisMonthPrevWeekTx = CircleTransaction(
            id = "t2",
            categoryId = "groc",
            mode = AppMode.BUDGET,
            amountCents = 40_00L,
            isAddition = false,
            timestampEpochMillis = LocalDate.of(2025, 12, 5).atTime(12, 0).toInstant(utc).toEpochMilli()
        )
        val thisWeekTx = CircleTransaction(
            id = "t3",
            categoryId = "groc",
            mode = AppMode.BUDGET,
            amountCents = 25_00L,
            isAddition = false,
            timestampEpochMillis = LocalDate.of(2025, 12, 9).atTime(12, 0).toInstant(utc).toEpochMilli()
        )
        val thisWeekRefund = CircleTransaction(
            id = "t4",
            categoryId = "groc",
            mode = AppMode.BUDGET,
            amountCents = 5_00L,
            isAddition = true,
            timestampEpochMillis = LocalDate.of(2025, 12, 10).atTime(9, 0).toInstant(utc).toEpochMilli()
        )

        val metrics = BudgetMath.computeMetrics(
            categories = listOf(cat),
            transactions = listOf(prevMonthTx, earlierThisMonthPrevWeekTx, thisWeekTx, thisWeekRefund),
            mode = AppMode.BUDGET,
            today = today,
            zoneId = utc
        ).single()

        // Week spent = 25 - 5 = $20 -> Week left = $80
        assertEquals(80_00L, metrics.weekValueCents)
        // Month spent = 40 + 25 - 5 = $60 -> Month left = $340 (Nov tx ignored)
        assertEquals(340_00L, metrics.monthValueCents)
    }

    @Test
    fun savingsTargetDate_autoCalculatesStablePeriodTargetsAndClosesRing() {
        val today = LocalDate.of(2026, 1, 7) // Wednesday (weekStart = Jan 5, monthStart = Jan 1)
        val targetDate = LocalDate.of(2026, 3, 2) // Exactly 56 days (8 weeks) from Jan 5
        val savCat = BudgetCategory(
            id = "vac",
            name = "Vacation",
            iconKey = "travel",
            colorArgb = 0xFF2DD4BFL,
            mode = AppMode.SAVINGS,
            savingsGoalMode = SavingsGoalMode.TARGET_DATE,
            targetTotalCents = 800_00L,
            targetDateEpochDay = targetDate.toEpochDay()
        )

        val txThisWeek = CircleTransaction(
            id = "s1",
            categoryId = "vac",
            mode = AppMode.SAVINGS,
            amountCents = 100_00L,
            isAddition = true,
            timestampEpochMillis = today.atTime(10, 0).toInstant(utc).toEpochMilli()
        )

        val metrics = BudgetMath.computeMetrics(
            categories = listOf(savCat),
            transactions = listOf(txThisWeek),
            mode = AppMode.SAVINGS,
            today = today,
            zoneId = utc
        ).single()

        // $800 over 8 weeks = $100/week target; contributing $100 closes the week circle!
        assertEquals(100_00L, metrics.weekTargetCents)
        assertEquals(100_00L, metrics.weekValueCents)

        val weekRing = BudgetMath.buildRingSummary(listOf(metrics), Timeframe.WEEK, AppMode.SAVINGS)
        assertEquals(1.0f, weekRing.totalSweepFraction, 0.001f)
        assertTrue(metrics.monthTargetCents > metrics.weekTargetCents)
    }

    @Test
    fun budgetRingSummary_splitsSegmentsProportionallyByRemaining() {
        val catA = BudgetCategory(
            id = "a", name = "A", iconKey = "groceries", colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET, weeklyAmountCents = 100_00L, monthlyAmountCents = 400_00L
        )
        val catB = BudgetCategory(
            id = "b", name = "B", iconKey = "dining", colorArgb = 0xFFFB7185L,
            mode = AppMode.BUDGET, weeklyAmountCents = 100_00L, monthlyAmountCents = 400_00L
        )
        val today = LocalDate.of(2026, 5, 6)
        val spendA = CircleTransaction(
            id = "x1", categoryId = "a", mode = AppMode.BUDGET,
            amountCents = 50_00L, isAddition = false,
            timestampEpochMillis = today.atTime(12, 0).toInstant(utc).toEpochMilli()
        )

        val metrics = BudgetMath.computeMetrics(listOf(catA, catB), listOf(spendA), AppMode.BUDGET, today, utc)
        val ring = BudgetMath.buildRingSummary(metrics, Timeframe.WEEK, AppMode.BUDGET)

        // Total budget $200; A has $50 left (0.25), B has $100 left (0.50) -> total sweep = 0.75
        assertEquals(200_00L, ring.totalTargetCents)
        assertEquals(150_00L, ring.totalCurrentCents)
        assertEquals(0.75f, ring.totalSweepFraction, 0.001f)
        assertEquals(2, ring.segments.size)
        assertEquals(0.25f, ring.segments[0].sweepFraction, 0.001f)
        assertEquals(0.50f, ring.segments[1].sweepFraction, 0.001f)
    }

    @Test
    fun sundayResetDayAndDailySafeToSpend_computeCorrectly() {
        // Wednesday Jan 7, 2026:
        // Monday start -> Mon Jan 5, next Mon Jan 12 -> 5 days remaining (Wed..Sun)
        // Sunday start -> Sun Jan 4, next Sun Jan 11 -> 4 days remaining (Wed..Sat)
        val wed = LocalDate.of(2026, 1, 7)
        assertEquals(LocalDate.of(2026, 1, 5), BudgetMath.weekStartDate(wed, weekResetDayOfWeek = 1))
        assertEquals(LocalDate.of(2026, 1, 4), BudgetMath.weekStartDate(wed, weekResetDayOfWeek = 7))
        assertEquals(5L, BudgetMath.daysRemainingInWeek(wed, weekResetDayOfWeek = 1))
        assertEquals(4L, BudgetMath.daysRemainingInWeek(wed, weekResetDayOfWeek = 7))

        assertEquals(40_00L, BudgetMath.dailySafeToSpendCents(200_00L, Timeframe.WEEK, wed, weekResetDayOfWeek = 1))
        assertEquals(50_00L, BudgetMath.dailySafeToSpendCents(200_00L, Timeframe.WEEK, wed, weekResetDayOfWeek = 7))
    }

    @Test
    fun totalAllocatedMonthly_doesNotDoubleCountLinkedSavings() {
        val savLinked = BudgetCategory(
            id = "sav1", name = "Vacation", iconKey = "travel", colorArgb = 0xFF2DD4BFL,
            mode = AppMode.SAVINGS, savingsGoalMode = SavingsGoalMode.RECURRING,
            weeklyAmountCents = 50_00L, monthlyAmountCents = 200_00L
        )
        val savStandalone = BudgetCategory(
            id = "sav2", name = "Emergency", iconKey = "savings", colorArgb = 0xFF4ADE80L,
            mode = AppMode.SAVINGS, savingsGoalMode = SavingsGoalMode.RECURRING,
            weeklyAmountCents = 75_00L, monthlyAmountCents = 300_00L
        )
        val budLinked = BudgetCategory(
            id = "bud1", name = "Vacation", iconKey = "travel", colorArgb = 0xFF2DD4BFL,
            mode = AppMode.BUDGET, weeklyAmountCents = 50_00L, monthlyAmountCents = 200_00L,
            linkedSavingsCategoryId = "sav1"
        )
        val budOther = BudgetCategory(
            id = "bud2", name = "Groceries", iconKey = "groceries", colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET, weeklyAmountCents = 150_00L, monthlyAmountCents = 600_00L
        )
        val all = listOf(budLinked, budOther, savLinked, savStandalone)
        val today = LocalDate.of(2026, 5, 6)
        val bMetrics = BudgetMath.computeMetrics(all, emptyList(), AppMode.BUDGET, today, utc)
        val sMetrics = BudgetMath.computeMetrics(all, emptyList(), AppMode.SAVINGS, today, utc)

        // 200 (budLinked) + 600 (budOther) + 300 (savStandalone) = 1100 (savLinked not double counted)
        assertEquals(1100_00L, BudgetMath.totalAllocatedMonthlyCents(bMetrics, sMetrics))
    }

    @Test
    fun fastCurrencyFormatter_handlesEdgeCases() {
        assertEquals("$0.00", BudgetMath.formatCents(0L))
        assertEquals("$0.05", BudgetMath.formatCents(5L))
        assertEquals("+$1,234.50", BudgetMath.formatCents(1234_50L, showPlusSign = true))
        assertEquals("-$9,876.05", BudgetMath.formatCents(-9876_05L))
        assertEquals("$1,000,000.00", BudgetMath.formatCents(100_000_000L))

        assertEquals("$2,500", BudgetMath.formatWholeOrExactCents(2500_00L))
        assertEquals("$12.50", BudgetMath.formatWholeOrExactCents(12_50L))
        assertEquals("-$40", BudgetMath.formatWholeOrExactCents(-40_00L))
    }

    @Test
    fun paceMarkerAndFilterSortAndRecentNotes_workCorrectly() {
        // Thursday (dayIndex=3 of Mon-Sun week) -> elapsed = 3.5/7 = 0.5 -> Budget remaining = 0.5, Savings = 0.5
        val thu = LocalDate.of(2026, 1, 8)
        assertEquals(0.5f, BudgetMath.computePaceMarkerFraction(Timeframe.WEEK, AppMode.BUDGET, thu, 1), 0.01f)
        assertEquals(0.5f, BudgetMath.computePaceMarkerFraction(Timeframe.WEEK, AppMode.SAVINGS, thu, 1), 0.01f)

        val rent = BudgetCategory(
            id = "rent", name = "Rent", iconKey = "home", colorArgb = 0xFF38BDF8L,
            mode = AppMode.BUDGET, weeklyAmountCents = 450_00L, monthlyAmountCents = 1950_00L,
            isFixedBill = true, sortOrder = 0
        )
        val food = BudgetCategory(
            id = "food", name = "Groceries", iconKey = "groceries", colorArgb = 0xFF34D399L,
            mode = AppMode.BUDGET, weeklyAmountCents = 150_00L, monthlyAmountCents = 650_00L,
            isFixedBill = false, sortOrder = 1
        )
        val funCat = BudgetCategory(
            id = "fun", name = "Arcade", iconKey = "entertainment", colorArgb = 0xFFFB7185L,
            mode = AppMode.BUDGET, weeklyAmountCents = 50_00L, monthlyAmountCents = 200_00L,
            isFixedBill = false, sortOrder = 2
        )

        val metrics = BudgetMath.computeMetrics(listOf(rent, food, funCat), emptyList(), AppMode.BUDGET, thu, utc)

        // Weekly ring excluding fixed bills should only count Groceries ($150) + Arcade ($50) = $200
        val weekRing = BudgetMath.buildRingSummary(metrics, Timeframe.WEEK, AppMode.BUDGET, thu, 1, excludeFixedBills = true)
        assertEquals(200_00L, weekRing.totalTargetCents)

        // Filter & sort checks
        val flexOnly = BudgetMath.applyFilterAndSort(metrics, AppMode.BUDGET, Timeframe.MONTH, CategoryBillFilter.FLEXIBLE, CategorySortOption.ALPHABETICAL)
        assertEquals(listOf("Arcade", "Groceries"), flexOnly.map { it.category.name })

        val fixedOnly = BudgetMath.applyFilterAndSort(metrics, AppMode.BUDGET, Timeframe.MONTH, CategoryBillFilter.FIXED, CategorySortOption.CUSTOM)
        assertEquals(listOf("Rent"), fixedOnly.map { it.category.name })

        val lowToHigh = BudgetMath.applyFilterAndSort(metrics, AppMode.BUDGET, Timeframe.MONTH, CategoryBillFilter.ALL, CategorySortOption.LOW_TO_HIGH)
        assertEquals(listOf("Arcade", "Groceries", "Rent"), lowToHigh.map { it.category.name })

        val highToLow = BudgetMath.applyFilterAndSort(metrics, AppMode.BUDGET, Timeframe.MONTH, CategoryBillFilter.ALL, CategorySortOption.HIGH_TO_LOW)
        assertEquals(listOf("Rent", "Groceries", "Arcade"), highToLow.map { it.category.name })

        // Recent notes deduplicated case-insensitively in reverse chronological order
        val txs = listOf(
            CircleTransaction("1", "food", AppMode.BUDGET, 10_00L, false, "Trader Joe's", 1000L),
            CircleTransaction("2", "food", AppMode.BUDGET, 20_00L, false, "Costco", 2000L),
            CircleTransaction("3", "food", AppMode.BUDGET, 15_00L, false, "trader joe's", 3000L),
            CircleTransaction("4", "food", AppMode.BUDGET, 12_00L, false, "   ", 4000L)
        )
        assertEquals(listOf("trader joe's", "Costco"), BudgetMath.recentNotesForCategory(txs, "food", limit = 4))
    }
}
