package com.budgetcircles.app.data

import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import java.time.LocalDate
import java.time.ZoneId

object StarterData {

    fun create(
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BudgetCirclesStoreData {
        val savVacationId = "sav_vacation"
        val savEmergencyId = "sav_emergency"
        val savTechId = "sav_tech"

        val budGroceriesId = "bud_groceries"
        val budDiningId = "bud_dining"
        val budTransitId = "bud_transit"
        val budCoffeeId = "bud_coffee"
        val budShoppingId = "bud_shopping"
        val budVacationId = "bud_vacation"

        val categories = listOf(
            // Budget categories
            BudgetCategory(
                id = budGroceriesId,
                name = "Groceries",
                iconKey = "groceries",
                colorArgb = 0xFF34D399L,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 150_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(150_00L),
                sortOrder = 0
            ),
            BudgetCategory(
                id = budDiningId,
                name = "Dining Out",
                iconKey = "dining",
                colorArgb = 0xFFFB7185L,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 75_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(75_00L),
                sortOrder = 1
            ),
            BudgetCategory(
                id = budTransitId,
                name = "Gas & Transit",
                iconKey = "transit",
                colorArgb = 0xFF38BDF8L,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 60_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(60_00L),
                sortOrder = 2
            ),
            BudgetCategory(
                id = budCoffeeId,
                name = "Coffee & Fun",
                iconKey = "coffee",
                colorArgb = 0xFFFBBF24L,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 45_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(45_00L),
                sortOrder = 3
            ),
            BudgetCategory(
                id = budShoppingId,
                name = "Shopping",
                iconKey = "shopping",
                colorArgb = 0xFFA78BFAL,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.MONTHLY,
                weeklyAmountCents = BudgetMath.weeklyFromMonthly(260_00L),
                monthlyAmountCents = 260_00L,
                sortOrder = 4
            ),
            BudgetCategory(
                id = budVacationId,
                name = "Vacation",
                iconKey = "travel",
                colorArgb = 0xFF2DD4BFL,
                mode = AppMode.BUDGET,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 65_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(65_00L),
                linkedSavingsCategoryId = savVacationId,
                sortOrder = 5
            ),

            // Savings categories
            BudgetCategory(
                id = savVacationId,
                name = "Vacation",
                iconKey = "travel",
                colorArgb = 0xFF2DD4BFL,
                mode = AppMode.SAVINGS,
                savingsGoalMode = SavingsGoalMode.TARGET_DATE,
                targetTotalCents = 2400_00L,
                targetDateEpochDay = today.plusMonths(9).toEpochDay(),
                sortOrder = 0
            ),
            BudgetCategory(
                id = savEmergencyId,
                name = "Emergency Fund",
                iconKey = "savings",
                colorArgb = 0xFF4ADE80L,
                mode = AppMode.SAVINGS,
                inputPeriod = AmountInputPeriod.WEEKLY,
                weeklyAmountCents = 100_00L,
                monthlyAmountCents = BudgetMath.monthlyFromWeekly(100_00L),
                savingsGoalMode = SavingsGoalMode.RECURRING,
                sortOrder = 1
            ),
            BudgetCategory(
                id = savTechId,
                name = "New Tech",
                iconKey = "tech",
                colorArgb = 0xFF818CF8L,
                mode = AppMode.SAVINGS,
                savingsGoalMode = SavingsGoalMode.TARGET_DATE,
                targetTotalCents = 1200_00L,
                targetDateEpochDay = today.plusMonths(6).toEpochDay(),
                sortOrder = 2
            )
        )

        val nowMillis = today.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
        val weekStart = BudgetMath.weekStartDate(today)
        val earlierThisWeek = if (today.isAfter(weekStart)) {
            today.minusDays(1).atTime(14, 30).atZone(zoneId).toInstant().toEpochMilli()
        } else {
            nowMillis - 3_600_000L
        }

        val transactions = listOf(
            CircleTransaction(
                id = "tx_starter_1",
                categoryId = budGroceriesId,
                mode = AppMode.BUDGET,
                amountCents = 42_50L,
                isAddition = false,
                note = "Trader Joe's",
                timestampEpochMillis = earlierThisWeek
            ),
            CircleTransaction(
                id = "tx_starter_2",
                categoryId = budDiningId,
                mode = AppMode.BUDGET,
                amountCents = 18_75L,
                isAddition = false,
                note = "Lunch tacos",
                timestampEpochMillis = nowMillis - 1_800_000L
            ),
            CircleTransaction(
                id = "tx_starter_3",
                categoryId = budCoffeeId,
                mode = AppMode.BUDGET,
                amountCents = 6_50L,
                isAddition = false,
                note = "Iced latte",
                timestampEpochMillis = nowMillis - 900_000L
            ),
            // Linked Budget -> Savings transfer example
            CircleTransaction(
                id = "tx_starter_4_bud",
                categoryId = budVacationId,
                mode = AppMode.BUDGET,
                amountCents = 35_00L,
                isAddition = false,
                note = "Weekly travel set-aside",
                timestampEpochMillis = nowMillis - 600_000L,
                linkedTransactionId = "tx_starter_4_sav"
            ),
            CircleTransaction(
                id = "tx_starter_4_sav",
                categoryId = savVacationId,
                mode = AppMode.SAVINGS,
                amountCents = 35_00L,
                isAddition = true,
                note = "Weekly travel set-aside",
                timestampEpochMillis = nowMillis - 600_000L,
                linkedTransactionId = "tx_starter_4_bud",
                isAutoLinkedTransfer = true
            ),
            // Direct savings contribution
            CircleTransaction(
                id = "tx_starter_5",
                categoryId = savEmergencyId,
                mode = AppMode.SAVINGS,
                amountCents = 60_00L,
                isAddition = true,
                note = "Paycheck auto-save",
                timestampEpochMillis = earlierThisWeek
            )
        )

        return BudgetCirclesStoreData(
            categories = categories,
            transactions = transactions,
            outerTimeframe = Timeframe.WEEK
        )
    }
}
