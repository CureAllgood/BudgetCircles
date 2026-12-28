package com.budgetcircles.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class AppMode {
    BUDGET,
    SAVINGS
}

@Serializable
enum class Timeframe {
    WEEK,
    MONTH
}

@Serializable
enum class AmountInputPeriod {
    WEEKLY,
    MONTHLY
}

@Serializable
enum class SavingsGoalMode {
    TARGET_DATE,
    RECURRING
}

@Serializable
enum class CategorySortOption {
    CUSTOM,
    HIGH_TO_LOW,
    LOW_TO_HIGH,
    ALPHABETICAL
}

@Serializable
enum class CategoryBillFilter {
    ALL,
    FLEXIBLE,
    FIXED
}

@Immutable
@Serializable
data class BudgetCategory(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorArgb: Long,
    val mode: AppMode,
    val inputPeriod: AmountInputPeriod = AmountInputPeriod.WEEKLY,
    val weeklyAmountCents: Long = 0L,
    val monthlyAmountCents: Long = 0L,
    val savingsGoalMode: SavingsGoalMode = SavingsGoalMode.RECURRING,
    val targetTotalCents: Long = 0L,
    val targetDateEpochDay: Long? = null,
    val linkedSavingsCategoryId: String? = null,
    val sortOrder: Int = 0,
    /** Marks a Budget category as a Fixed Monthly Bill (excluded from weekly ring & daily pace). */
    val isFixedBill: Boolean = false,
    /** Optional day of month (1..31) to automatically deduct this fixed bill each month. */
    val autoDeductDayOfMonth: Int? = null,
    /** Tracks the last YYYY-MM month this bill was auto-deducted to prevent duplicates. */
    val lastAutoDeductYearMonth: String? = null
)

@Immutable
@Serializable
data class CircleTransaction(
    val id: String,
    val categoryId: String,
    val mode: AppMode,
    val amountCents: Long,
    val isAddition: Boolean,
    val note: String = "",
    val timestampEpochMillis: Long,
    val linkedTransactionId: String? = null,
    val isAutoLinkedTransfer: Boolean = false
)

@Immutable
@Serializable
data class BudgetCirclesStoreData(
    val categories: List<BudgetCategory> = emptyList(),
    val transactions: List<CircleTransaction> = emptyList(),
    val outerTimeframe: Timeframe = Timeframe.WEEK,
    val monthlyBudgetCapCents: Long = 0L,
    /** ISO day-of-week: 1 = Monday, 7 = Sunday. */
    val weekResetDayOfWeek: Int = 1,
    val hasCompletedOnboarding: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val categorySortOption: CategorySortOption = CategorySortOption.CUSTOM,
    val categoryBillFilter: CategoryBillFilter = CategoryBillFilter.ALL
)

object CategoryColorPalette {
    val swatches: List<Long> = listOf(
        0xFF34D399L, // Emerald
        0xFFFB7185L, // Coral Rose
        0xFF38BDF8L, // Sky Blue
        0xFFFBBF24L, // Warm Amber
        0xFFA78BFAL, // Soft Violet
        0xFF2DD4BFL, // Teal
        0xFFFB923CL, // Tangerine
        0xFF4ADE80L, // Mint Green
        0xFF818CF8L, // Periwinkle Indigo
        0xFFF472B6L, // Pink
        0xFF22D3EEL, // Cyan
        0xFFE879F9L, // Orchid
        0xFFA3E635L, // Lime
        0xFFF87171L  // Soft Red
    )
}
