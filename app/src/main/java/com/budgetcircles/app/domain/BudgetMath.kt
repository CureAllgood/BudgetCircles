package com.budgetcircles.app.domain

import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

data class CategoryMetrics(
    val category: BudgetCategory,
    val weekTargetCents: Long,
    val monthTargetCents: Long,
    /**
     * In BUDGET mode: remaining budget for the current week (can be negative if overspent).
     * In SAVINGS mode: net amount saved during the current week.
     */
    val weekValueCents: Long,
    /**
     * In BUDGET mode: remaining budget for the current month (can be negative if overspent).
     * In SAVINGS mode: net amount saved during the current month.
     */
    val monthValueCents: Long,
    /** For SAVINGS mode: cumulative net amount saved across all time. */
    val totalSavedAllTimeCents: Long,
    /** For SAVINGS TARGET_DATE mode: remaining days until target date (can be <= 0). */
    val daysUntilTarget: Long? = null
) {
    fun targetFor(timeframe: Timeframe): Long = when (timeframe) {
        Timeframe.WEEK -> weekTargetCents
        Timeframe.MONTH -> monthTargetCents
    }

    fun valueFor(timeframe: Timeframe): Long = when (timeframe) {
        Timeframe.WEEK -> weekValueCents
        Timeframe.MONTH -> monthValueCents
    }

    /** Remaining needed in savings to hit the period target (0 if met/exceeded). */
    fun periodRemainingToGoal(timeframe: Timeframe): Long {
        val target = targetFor(timeframe)
        return max(0L, target - valueFor(timeframe))
    }

    /** Fraction in [0f, 1f] of this category's own period bar. */
    fun progressFraction(timeframe: Timeframe): Float {
        val target = targetFor(timeframe)
        if (target <= 0L) {
            return if (category.mode == AppMode.SAVINGS &&
                category.savingsGoalMode == SavingsGoalMode.TARGET_DATE &&
                category.targetTotalCents > 0L &&
                totalSavedAllTimeCents >= category.targetTotalCents
            ) 1f else 0f
        }
        val value = valueFor(timeframe).coerceAtLeast(0L)
        return (value.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }
}

data class RingSegment(
    val categoryId: String,
    val categoryName: String,
    val colorArgb: Long,
    val sweepFraction: Float,
    val amountCents: Long
)

data class RingSummary(
    val timeframe: Timeframe,
    val mode: AppMode,
    val totalTargetCents: Long,
    /** In BUDGET mode: total remaining; in SAVINGS mode: total saved in period. */
    val totalCurrentCents: Long,
    val segments: List<RingSegment>
) {
    val totalSweepFraction: Float
        get() = segments.sumOf { it.sweepFraction.toDouble() }.toFloat().coerceIn(0f, 1f)
}

object BudgetMath {

    private const val WEEKS_PER_YEAR = 52.0
    private const val MONTHS_PER_YEAR = 12.0
    private const val AVG_DAYS_PER_MONTH = 30.4375

    fun monthlyFromWeekly(weeklyCents: Long): Long {
        if (weeklyCents <= 0L) return 0L
        return ((weeklyCents * WEEKS_PER_YEAR) / MONTHS_PER_YEAR).roundToLong()
    }

    fun weeklyFromMonthly(monthlyCents: Long): Long {
        if (monthlyCents <= 0L) return 0L
        return ((monthlyCents * MONTHS_PER_YEAR) / WEEKS_PER_YEAR).roundToLong()
    }

    fun weekStartDate(today: LocalDate, weekResetDayOfWeek: Int = 1): LocalDate {
        val resetDay = DayOfWeek.of(weekResetDayOfWeek.coerceIn(1, 7))
        return today.with(TemporalAdjusters.previousOrSame(resetDay))
    }

    fun monthStartDate(today: LocalDate): LocalDate =
        today.withDayOfMonth(1)

    /** Inclusive days remaining in the current week (1..7). */
    fun daysRemainingInWeek(today: LocalDate, weekResetDayOfWeek: Int = 1): Long {
        val nextWeekStart = weekStartDate(today, weekResetDayOfWeek).plusDays(7)
        return max(1L, ChronoUnit.DAYS.between(today, nextWeekStart))
    }

    /** Inclusive days remaining in the current month (1..31). */
    fun daysRemainingInMonth(today: LocalDate): Long {
        val nextMonthStart = today.withDayOfMonth(1).plusMonths(1)
        return max(1L, ChronoUnit.DAYS.between(today, nextMonthStart))
    }

    /** Daily safe-to-spend pace for the active budget timeframe. */
    fun dailySafeToSpendCents(
        remainingCents: Long,
        timeframe: Timeframe,
        today: LocalDate = LocalDate.now(),
        weekResetDayOfWeek: Int = 1
    ): Long {
        if (remainingCents <= 0L) return 0L
        val daysLeft = when (timeframe) {
            Timeframe.WEEK -> daysRemainingInWeek(today, weekResetDayOfWeek)
            Timeframe.MONTH -> daysRemainingInMonth(today)
        }
        return remainingCents / daysLeft
    }

    fun computeMetrics(
        categories: List<BudgetCategory>,
        transactions: List<CircleTransaction>,
        mode: AppMode,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        weekResetDayOfWeek: Int = 1
    ): List<CategoryMetrics> {
        val weekStart = weekStartDate(today, weekResetDayOfWeek)
        val monthStart = monthStartDate(today)
        val weekStartMillis = weekStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val monthStartMillis = monthStart.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val modeCategories = categories
            .filter { it.mode == mode }
            .sortedBy { it.sortOrder }

        val txByCategory = transactions
            .filter { it.mode == mode }
            .groupBy { it.categoryId }

        return modeCategories.map { cat ->
            val catTxs = txByCategory[cat.id].orEmpty()
            if (mode == AppMode.BUDGET) {
                val weekNetSpent = catTxs
                    .filter { it.timestampEpochMillis >= weekStartMillis }
                    .sumOf { if (it.isAddition) -it.amountCents else it.amountCents }
                val monthNetSpent = catTxs
                    .filter { it.timestampEpochMillis >= monthStartMillis }
                    .sumOf { if (it.isAddition) -it.amountCents else it.amountCents }

                CategoryMetrics(
                    category = cat,
                    weekTargetCents = cat.weeklyAmountCents,
                    monthTargetCents = cat.monthlyAmountCents,
                    weekValueCents = cat.weeklyAmountCents - weekNetSpent,
                    monthValueCents = cat.monthlyAmountCents - monthNetSpent,
                    totalSavedAllTimeCents = 0L,
                    daysUntilTarget = null
                )
            } else {
                val totalSavedAllTime = catTxs.sumOf {
                    if (it.isAddition) it.amountCents else -it.amountCents
                }
                val savedThisWeek = catTxs
                    .filter { it.timestampEpochMillis >= weekStartMillis }
                    .sumOf { if (it.isAddition) it.amountCents else -it.amountCents }
                val savedThisMonth = catTxs
                    .filter { it.timestampEpochMillis >= monthStartMillis }
                    .sumOf { if (it.isAddition) it.amountCents else -it.amountCents }

                val (weekTarget, monthTarget, daysLeft) = computeSavingsPeriodTargets(
                    category = cat,
                    totalSavedAllTimeCents = totalSavedAllTime,
                    savedThisWeekCents = savedThisWeek,
                    savedThisMonthCents = savedThisMonth,
                    today = today,
                    weekStart = weekStart,
                    monthStart = monthStart
                )

                CategoryMetrics(
                    category = cat,
                    weekTargetCents = weekTarget,
                    monthTargetCents = monthTarget,
                    weekValueCents = savedThisWeek,
                    monthValueCents = savedThisMonth,
                    totalSavedAllTimeCents = totalSavedAllTime,
                    daysUntilTarget = daysLeft
                )
            }
        }
    }

    /**
     * Calculates effective weekly and monthly savings targets.
     * For TARGET_DATE goals, anchors the needed pace to the start of the current week/month
     * so the circle target stays stable as the user contributes during that period, while
     * automatically recalculating at each week / 1st-of-month reset.
     */
    fun computeSavingsPeriodTargets(
        category: BudgetCategory,
        totalSavedAllTimeCents: Long,
        savedThisWeekCents: Long,
        savedThisMonthCents: Long,
        today: LocalDate,
        weekStart: LocalDate = weekStartDate(today),
        monthStart: LocalDate = monthStartDate(today)
    ): Triple<Long, Long, Long?> {
        if (category.savingsGoalMode == SavingsGoalMode.RECURRING || category.targetDateEpochDay == null) {
            return Triple(category.weeklyAmountCents, category.monthlyAmountCents, null)
        }

        val targetDate = LocalDate.ofEpochDay(category.targetDateEpochDay)
        val daysUntilTarget = ChronoUnit.DAYS.between(today, targetDate)

        val savedBeforeWeek = (totalSavedAllTimeCents - savedThisWeekCents).coerceAtLeast(0L)
        val neededAtWeekStart = max(0L, category.targetTotalCents - savedBeforeWeek)
        val daysFromWeekStart = max(1L, ChronoUnit.DAYS.between(weekStart, targetDate))
        val weeksRemaining = max(1.0, daysFromWeekStart / 7.0)
        val weekTarget = if (neededAtWeekStart == 0L) 0L else {
            min(neededAtWeekStart, ceil(neededAtWeekStart / weeksRemaining).toLong())
        }

        val savedBeforeMonth = (totalSavedAllTimeCents - savedThisMonthCents).coerceAtLeast(0L)
        val neededAtMonthStart = max(0L, category.targetTotalCents - savedBeforeMonth)
        val daysFromMonthStart = max(1L, ChronoUnit.DAYS.between(monthStart, targetDate))
        val monthsRemaining = max(1.0, daysFromMonthStart / AVG_DAYS_PER_MONTH)
        val monthTarget = if (neededAtMonthStart == 0L) 0L else {
            min(neededAtMonthStart, ceil(neededAtMonthStart / monthsRemaining).toLong())
        }

        return Triple(weekTarget, monthTarget, daysUntilTarget)
    }

    /**
     * Preview helper for Category Editor & Onboarding when choosing a target amount + target date.
     */
    fun previewTargetDatePace(
        targetTotalCents: Long,
        alreadySavedCents: Long,
        targetDate: LocalDate,
        today: LocalDate = LocalDate.now()
    ): Pair<Long, Long> {
        val remaining = max(0L, targetTotalCents - max(0L, alreadySavedCents))
        if (remaining == 0L) return 0L to 0L
        val days = max(1L, ChronoUnit.DAYS.between(today, targetDate))
        val weeks = max(1.0, days / 7.0)
        val months = max(1.0, days / AVG_DAYS_PER_MONTH)
        val weekly = min(remaining, ceil(remaining / weeks).toLong())
        val monthly = min(remaining, ceil(remaining / months).toLong())
        return weekly to monthly
    }

    /**
     * Total monthly allocation across all Budget categories plus unlinked Savings goals
     * (linked Savings goals are already counted inside their linked Budget category).
     */
    fun totalAllocatedMonthlyCents(
        budgetMetrics: List<CategoryMetrics>,
        savingsMetrics: List<CategoryMetrics>
    ): Long {
        val budgetSum = budgetMetrics.sumOf { it.monthTargetCents.coerceAtLeast(0L) }
        val linkedSavingsIds = budgetMetrics
            .mapNotNull { it.category.linkedSavingsCategoryId }
            .toSet()
        val standaloneSavingsSum = savingsMetrics
            .filterNot { it.category.id in linkedSavingsIds }
            .sumOf { it.monthTargetCents.coerceAtLeast(0L) }
        return budgetSum + standaloneSavingsSum
    }

    fun buildRingSummary(
        metrics: List<CategoryMetrics>,
        timeframe: Timeframe,
        mode: AppMode
    ): RingSummary {
        val totalTarget = metrics.sumOf { it.targetFor(timeframe).coerceAtLeast(0L) }
        val totalCurrent = metrics.sumOf { it.valueFor(timeframe) }

        if (totalTarget <= 0L) {
            return RingSummary(
                timeframe = timeframe,
                mode = mode,
                totalTargetCents = 0L,
                totalCurrentCents = totalCurrent,
                segments = emptyList()
            )
        }

        val rawAmounts: List<Pair<CategoryMetrics, Long>> = if (mode == AppMode.BUDGET) {
            metrics.map { m ->
                m to m.valueFor(timeframe).coerceAtLeast(0L)
            }
        } else {
            metrics.map { m ->
                val target = m.targetFor(timeframe).coerceAtLeast(0L)
                val saved = m.valueFor(timeframe).coerceAtLeast(0L)
                m to min(saved, target)
            }
        }

        val sumRaw = rawAmounts.sumOf { it.second }
        val denominator = max(totalTarget, sumRaw).toFloat()

        val segments = rawAmounts.mapNotNull { (m, amount) ->
            if (amount <= 0L) return@mapNotNull null
            RingSegment(
                categoryId = m.category.id,
                categoryName = m.category.name,
                colorArgb = m.category.colorArgb,
                sweepFraction = (amount.toFloat() / denominator).coerceIn(0f, 1f),
                amountCents = amount
            )
        }

        return RingSummary(
            timeframe = timeframe,
            mode = mode,
            totalTargetCents = totalTarget,
            totalCurrentCents = totalCurrent,
            segments = segments
        )
    }

    fun formatCents(cents: Long, showPlusSign: Boolean = false): String {
        val negative = cents < 0L
        val absCents = abs(cents)
        val dollars = absCents / 100.0
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        val formatted = formatter.format(dollars)
        return when {
            negative -> "-$formatted"
            showPlusSign && cents > 0L -> "+$formatted"
            else -> formatted
        }
    }

    fun formatWholeOrExactCents(cents: Long): String {
        val negative = cents < 0L
        val absCents = abs(cents)
        val formatter = NumberFormat.getCurrencyInstance(Locale.US).apply {
            if (absCents % 100L == 0L) {
                maximumFractionDigits = 0
                minimumFractionDigits = 0
            } else {
                maximumFractionDigits = 2
                minimumFractionDigits = 2
            }
        }
        val formatted = formatter.format(absCents / 100.0)
        return if (negative) "-$formatted" else formatted
    }

    /**
     * ATM-style auto-cents digit append (capped at $999,999.99 to avoid overflow).
     */
    fun appendAtmDigit(currentCents: Long, digit: Int): Long {
        if (digit !in 0..9) return currentCents
        val next = currentCents * 10L + digit
        return if (next > 99_999_999L) currentCents else next
    }

    fun backspaceAtmDigit(currentCents: Long): Long = currentCents / 10L

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
}
