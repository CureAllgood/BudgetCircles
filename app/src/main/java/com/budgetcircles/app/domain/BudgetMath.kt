package com.budgetcircles.app.domain

import androidx.compose.runtime.Immutable
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CategoryBillFilter
import com.budgetcircles.app.model.CategorySortOption
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

@Immutable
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
    val daysUntilTarget: Long? = null,
    /** Pre-formatted target date string so rows never allocate DateTimeFormatter work during composition. */
    val formattedTargetDate: String? = null,
    /** Pre-resolved linked Savings category name for Budget categories. */
    val linkedSavingsName: String? = null
) {
    fun targetFor(timeframe: Timeframe): Long = when (timeframe) {
        Timeframe.WEEK -> weekTargetCents
        Timeframe.MONTH -> monthTargetCents
    }

    fun valueFor(timeframe: Timeframe): Long = when (timeframe) {
        Timeframe.WEEK -> weekValueCents
        Timeframe.MONTH -> monthValueCents
    }

    fun periodRemainingToGoal(timeframe: Timeframe): Long {
        val target = targetFor(timeframe)
        return max(0L, target - valueFor(timeframe))
    }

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

@Immutable
data class RingSegment(
    val categoryId: String,
    val categoryName: String,
    val colorArgb: Long,
    val sweepFraction: Float,
    val amountCents: Long
)

@Immutable
data class RingSummary(
    val timeframe: Timeframe,
    val mode: AppMode,
    val totalTargetCents: Long,
    /** In BUDGET mode: total remaining; in SAVINGS mode: total saved in period. */
    val totalCurrentCents: Long,
    val segments: List<RingSegment>,
    /**
     * Normalized position in [0f, 1f] clockwise from 12 o'clock for the "Today" pace tick:
     * - BUDGET mode: fraction of the week/month REMAINING (if colored arc extends past tick, you're under budget!).
     * - SAVINGS mode: fraction of the week/month ELAPSED (if colored arc extends past tick, you're ahead of savings pace!).
     */
    val paceMarkerFraction: Float = 0.5f
) {
    val totalSweepFraction: Float = segments
        .sumOf { it.sweepFraction.toDouble() }
        .toFloat()
        .coerceIn(0f, 1f)
}

object BudgetMath {

    private const val WEEKS_PER_YEAR = 52.0
    private const val MONTHS_PER_YEAR = 12.0
    private const val AVG_DAYS_PER_MONTH = 30.4375
    private val targetDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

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

    /**
     * Computes the "Today" pace tick position in [0f, 1f] clockwise from 12 o'clock.
     * Uses mid-day (dayIndex + 0.5) so even on the 1st or last day the tick is cleanly visible.
     */
    fun computePaceMarkerFraction(
        timeframe: Timeframe,
        mode: AppMode,
        today: LocalDate = LocalDate.now(),
        weekResetDayOfWeek: Int = 1
    ): Float {
        val elapsedFraction = when (timeframe) {
            Timeframe.WEEK -> {
                val start = weekStartDate(today, weekResetDayOfWeek)
                val dayIndex = ChronoUnit.DAYS.between(start, today).coerceIn(0L, 6L)
                ((dayIndex + 0.5f) / 7f).coerceIn(0.03f, 0.97f)
            }
            Timeframe.MONTH -> {
                val totalDays = today.lengthOfMonth().coerceAtLeast(28).toFloat()
                val dayIndex = (today.dayOfMonth - 1).coerceAtLeast(0)
                ((dayIndex + 0.5f) / totalDays).coerceIn(0.03f, 0.97f)
            }
        }
        return if (mode == AppMode.BUDGET) {
            (1f - elapsedFraction).coerceIn(0.03f, 0.97f)
        } else {
            elapsedFraction
        }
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

    /**
     * Filters and sorts CategoryMetrics according to the user's Filter Cone selections.
     */
    fun applyFilterAndSort(
        metrics: List<CategoryMetrics>,
        mode: AppMode,
        outerTimeframe: Timeframe,
        billFilter: CategoryBillFilter,
        sortOption: CategorySortOption
    ): List<CategoryMetrics> {
        val filtered = if (mode == AppMode.BUDGET) {
            when (billFilter) {
                CategoryBillFilter.ALL -> metrics
                CategoryBillFilter.FLEXIBLE -> metrics.filter { !it.category.isFixedBill }
                CategoryBillFilter.FIXED -> metrics.filter { it.category.isFixedBill }
            }
        } else {
            metrics
        }

        return when (sortOption) {
            CategorySortOption.CUSTOM -> filtered.sortedBy { it.category.sortOrder }
            CategorySortOption.HIGH_TO_LOW -> filtered.sortedByDescending { it.valueFor(outerTimeframe) }
            CategorySortOption.LOW_TO_HIGH -> filtered.sortedBy { it.valueFor(outerTimeframe) }
            CategorySortOption.ALPHABETICAL -> filtered.sortedBy { it.category.name.lowercase() }
        }
    }

    /**
     * Extracts up to [limit] most recent unique non-blank notes for a category (for 1-tap note chips).
     */
    fun recentNotesForCategory(
        transactions: List<CircleTransaction>,
        categoryId: String?,
        limit: Int = 4
    ): List<String> {
        if (categoryId == null) return emptyList()
        val seen = LinkedHashSet<String>(limit)
        val result = ArrayList<String>(limit)
        val sorted = transactions
            .asSequence()
            .filter { it.categoryId == categoryId && it.note.isNotBlank() && !it.isAutoLinkedTransfer }
            .sortedByDescending { it.timestampEpochMillis }
        for (tx in sorted) {
            val trimmed = tx.note.trim()
            val key = trimmed.lowercase()
            if (seen.add(key)) {
                result.add(trimmed)
                if (result.size >= limit) break
            }
        }
        return result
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

        val savingsNamesById = if (mode == AppMode.BUDGET) {
            categories
                .filter { it.mode == AppMode.SAVINGS }
                .associate { it.id to it.name }
        } else {
            emptyMap()
        }

        val modeCategories = categories
            .filter { it.mode == mode }
            .sortedBy { it.sortOrder }

        val txByCategory = transactions
            .filter { it.mode == mode }
            .groupBy { it.categoryId }

        return modeCategories.map { cat ->
            val catTxs = txByCategory[cat.id].orEmpty()
            if (mode == AppMode.BUDGET) {
                var weekNetSpent = 0L
                var monthNetSpent = 0L
                for (tx in catTxs) {
                    val delta = if (tx.isAddition) -tx.amountCents else tx.amountCents
                    if (tx.timestampEpochMillis >= monthStartMillis) {
                        monthNetSpent += delta
                    }
                    if (tx.timestampEpochMillis >= weekStartMillis) {
                        weekNetSpent += delta
                    }
                }

                CategoryMetrics(
                    category = cat,
                    weekTargetCents = cat.weeklyAmountCents,
                    monthTargetCents = cat.monthlyAmountCents,
                    weekValueCents = cat.weeklyAmountCents - weekNetSpent,
                    monthValueCents = cat.monthlyAmountCents - monthNetSpent,
                    totalSavedAllTimeCents = 0L,
                    daysUntilTarget = null,
                    formattedTargetDate = null,
                    linkedSavingsName = cat.linkedSavingsCategoryId?.let { savingsNamesById[it] }
                )
            } else {
                var totalSavedAllTime = 0L
                var savedThisWeek = 0L
                var savedThisMonth = 0L
                for (tx in catTxs) {
                    val delta = if (tx.isAddition) tx.amountCents else -tx.amountCents
                    totalSavedAllTime += delta
                    if (tx.timestampEpochMillis >= monthStartMillis) {
                        savedThisMonth += delta
                    }
                    if (tx.timestampEpochMillis >= weekStartMillis) {
                        savedThisWeek += delta
                    }
                }

                val (weekTarget, monthTarget, daysLeft) = computeSavingsPeriodTargets(
                    category = cat,
                    totalSavedAllTimeCents = totalSavedAllTime,
                    savedThisWeekCents = savedThisWeek,
                    savedThisMonthCents = savedThisMonth,
                    today = today,
                    weekStart = weekStart,
                    monthStart = monthStart
                )

                val formattedDate = if (cat.savingsGoalMode == SavingsGoalMode.TARGET_DATE && cat.targetDateEpochDay != null) {
                    LocalDate.ofEpochDay(cat.targetDateEpochDay).format(targetDateFormatter)
                } else {
                    null
                }

                CategoryMetrics(
                    category = cat,
                    weekTargetCents = weekTarget,
                    monthTargetCents = monthTarget,
                    weekValueCents = savedThisWeek,
                    monthValueCents = savedThisMonth,
                    totalSavedAllTimeCents = totalSavedAllTime,
                    daysUntilTarget = daysLeft,
                    formattedTargetDate = formattedDate,
                    linkedSavingsName = null
                )
            }
        }
    }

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
        mode: AppMode,
        today: LocalDate = LocalDate.now(),
        weekResetDayOfWeek: Int = 1,
        excludeFixedBills: Boolean = false
    ): RingSummary {
        val paceFraction = computePaceMarkerFraction(timeframe, mode, today, weekResetDayOfWeek)
        val eligible = if (mode == AppMode.BUDGET && excludeFixedBills) {
            metrics.filter { !it.category.isFixedBill }
        } else {
            metrics
        }

        var totalTarget = 0L
        var totalCurrent = 0L
        for (m in eligible) {
            totalTarget += m.targetFor(timeframe).coerceAtLeast(0L)
            totalCurrent += m.valueFor(timeframe)
        }

        if (totalTarget <= 0L) {
            return RingSummary(
                timeframe = timeframe,
                mode = mode,
                totalTargetCents = 0L,
                totalCurrentCents = totalCurrent,
                segments = emptyList(),
                paceMarkerFraction = paceFraction
            )
        }

        val rawAmounts = ArrayList<Pair<CategoryMetrics, Long>>(eligible.size)
        var sumRaw = 0L
        for (m in eligible) {
            val amount = if (mode == AppMode.BUDGET) {
                m.valueFor(timeframe).coerceAtLeast(0L)
            } else {
                val target = m.targetFor(timeframe).coerceAtLeast(0L)
                val saved = m.valueFor(timeframe).coerceAtLeast(0L)
                min(saved, target)
            }
            if (amount > 0L) {
                rawAmounts.add(m to amount)
                sumRaw += amount
            }
        }

        val denominator = max(totalTarget, sumRaw).toFloat()
        val segments = rawAmounts.map { (m, amount) ->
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
            segments = segments,
            paceMarkerFraction = paceFraction
        )
    }

    /**
     * Zero-ICU fast currency formatter (avoids NumberFormat.getCurrencyInstance overhead on UI thread).
     */
    fun formatCents(cents: Long, showPlusSign: Boolean = false): String {
        val negative = cents < 0L
        val absCents = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
        val dollars = absCents / 100L
        val remCents = (absCents % 100L).toInt()
        val sb = StringBuilder(16)
        if (negative) {
            sb.append('-')
        } else if (showPlusSign && cents > 0L) {
            sb.append('+')
        }
        sb.append('$')
        appendWithCommas(sb, dollars)
        sb.append('.')
        if (remCents < 10) sb.append('0')
        sb.append(remCents)
        return sb.toString()
    }

    fun formatWholeOrExactCents(cents: Long): String {
        val negative = cents < 0L
        val absCents = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
        val dollars = absCents / 100L
        val remCents = (absCents % 100L).toInt()
        val sb = StringBuilder(16)
        if (negative) sb.append('-')
        sb.append('$')
        appendWithCommas(sb, dollars)
        if (remCents != 0) {
            sb.append('.')
            if (remCents < 10) sb.append('0')
            sb.append(remCents)
        }
        return sb.toString()
    }

    private fun appendWithCommas(sb: StringBuilder, value: Long) {
        val raw = value.toString()
        val len = raw.length
        val firstGroup = len % 3
        var i = 0
        if (firstGroup > 0) {
            sb.append(raw, 0, firstGroup)
            i = firstGroup
        }
        while (i < len) {
            if (i > 0) sb.append(',')
            sb.append(raw, i, i + 3)
            i += 3
        }
    }

    fun appendAtmDigit(currentCents: Long, digit: Int): Long {
        if (digit !in 0..9) return currentCents
        val next = currentCents * 10L + digit
        return if (next > 99_999_999L) currentCents else next
    }

    fun backspaceAtmDigit(currentCents: Long): Long = currentCents / 10L

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
}
