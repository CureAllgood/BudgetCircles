package com.budgetcircles.app.data

import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.CategoryBillFilter
import com.budgetcircles.app.model.CategorySortOption
import com.budgetcircles.app.model.CircleTransaction
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.model.Timeframe
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Lossless, human-readable, RFC 4180 comma-delimited (.csv) encoder/decoder for Budget Circles.
 * Backward-compatible with v1 CSV exports (new trailing columns default safely when absent).
 */
object BudgetCsvCodec {

    private const val SCHEMA_VERSION = 2

    fun encode(data: BudgetCirclesStoreData): String {
        val sb = StringBuilder(2048)

        // Profile section
        sb.appendLine(
            csvRow(
                "SECTION",
                "PROFILE",
                "schema_version",
                "monthly_budget_cap_dollars",
                "week_reset_day",
                "outer_timeframe",
                "has_completed_onboarding",
                "has_seen_tutorial",
                "category_sort_option",
                "category_bill_filter"
            )
        )
        sb.appendLine(
            csvRow(
                "PROFILE",
                SCHEMA_VERSION.toString(),
                centsToDecimalString(data.monthlyBudgetCapCents),
                data.weekResetDayOfWeek.toString(),
                data.outerTimeframe.name,
                data.hasCompletedOnboarding.toString(),
                data.hasSeenTutorial.toString(),
                data.categorySortOption.name,
                data.categoryBillFilter.name
            )
        )
        sb.appendLine()

        // Categories section
        sb.appendLine(
            csvRow(
                "SECTION",
                "CATEGORY",
                "id",
                "mode",
                "name",
                "icon_key",
                "color_hex",
                "input_period",
                "weekly_dollars",
                "monthly_dollars",
                "savings_goal_mode",
                "target_total_dollars",
                "target_date",
                "linked_savings_category_id",
                "sort_order",
                "is_fixed_bill",
                "auto_deduct_day",
                "last_auto_deduct_ym"
            )
        )
        data.categories
            .sortedWith(compareBy<BudgetCategory> { it.mode.ordinal }.thenBy { it.sortOrder })
            .forEach { cat ->
                val targetDateStr = cat.targetDateEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: ""
                sb.appendLine(
                    csvRow(
                        "CATEGORY",
                        cat.id,
                        cat.mode.name,
                        cat.name,
                        cat.iconKey,
                        colorArgbToHex(cat.colorArgb),
                        cat.inputPeriod.name,
                        centsToDecimalString(cat.weeklyAmountCents),
                        centsToDecimalString(cat.monthlyAmountCents),
                        cat.savingsGoalMode.name,
                        centsToDecimalString(cat.targetTotalCents),
                        targetDateStr,
                        cat.linkedSavingsCategoryId ?: "",
                        cat.sortOrder.toString(),
                        cat.isFixedBill.toString(),
                        cat.autoDeductDayOfMonth?.toString() ?: "",
                        cat.lastAutoDeductYearMonth ?: ""
                    )
                )
            }
        sb.appendLine()

        // Transactions section
        sb.appendLine(
            csvRow(
                "SECTION",
                "TRANSACTION",
                "id",
                "category_id",
                "mode",
                "amount_dollars",
                "direction",
                "note",
                "timestamp_iso",
                "linked_transaction_id",
                "is_auto_linked_transfer"
            )
        )
        data.transactions
            .sortedByDescending { it.timestampEpochMillis }
            .forEach { tx ->
                sb.appendLine(
                    csvRow(
                        "TRANSACTION",
                        tx.id,
                        tx.categoryId,
                        tx.mode.name,
                        centsToDecimalString(tx.amountCents),
                        if (tx.isAddition) "ADD" else "SUBTRACT",
                        tx.note,
                        Instant.ofEpochMilli(tx.timestampEpochMillis).toString(),
                        tx.linkedTransactionId ?: "",
                        tx.isAutoLinkedTransfer.toString()
                    )
                )
            }

        return sb.toString()
    }

    fun decode(csvText: String): Result<BudgetCirclesStoreData> = runCatching {
        val cleaned = csvText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val rows = parseCsvRecords(cleaned)

        var sawRecognizedRecord = false
        var monthlyCapCents = 0L
        var weekResetDay = 1
        var outerTimeframe = Timeframe.WEEK
        var hasCompletedOnboarding = true
        var hasSeenTutorial = true
        var categorySortOption = CategorySortOption.CUSTOM
        var categoryBillFilter = CategoryBillFilter.ALL

        val categories = mutableListOf<BudgetCategory>()
        val transactions = mutableListOf<CircleTransaction>()

        for (fields in rows) {
            if (fields.isEmpty() || fields.all { it.isBlank() }) continue
            val recordType = fields[0].trim().uppercase()
            when (recordType) {
                "SECTION", "" -> continue
                else -> if (recordType.startsWith("#")) continue
            }

            when (recordType) {
                "PROFILE" -> {
                    sawRecognizedRecord = true
                    monthlyCapCents = parseDecimalDollarsToCents(fields.getOrNull(2))
                    weekResetDay = (fields.getOrNull(3)?.trim()?.toIntOrNull() ?: 1).coerceIn(1, 7)
                    outerTimeframe = parseEnumOrDefault(fields.getOrNull(4), Timeframe.WEEK)
                    hasCompletedOnboarding = fields.getOrNull(5)?.trim()?.toBooleanStrictOrNull() ?: true
                    hasSeenTutorial = fields.getOrNull(6)?.trim()?.toBooleanStrictOrNull() ?: true
                    categorySortOption = parseEnumOrDefault(fields.getOrNull(7), CategorySortOption.CUSTOM)
                    categoryBillFilter = parseEnumOrDefault(fields.getOrNull(8), CategoryBillFilter.ALL)
                }

                "CATEGORY" -> {
                    sawRecognizedRecord = true
                    val id = fields.getOrNull(1)?.trim().orEmpty()
                    val name = fields.getOrNull(3)?.trim().orEmpty()
                    if (id.isEmpty() || name.isEmpty()) {
                        throw IllegalArgumentException("Invalid CATEGORY row: missing id or name.")
                    }
                    val mode = parseEnumOrDefault(fields.getOrNull(2), AppMode.BUDGET)
                    val iconKey = fields.getOrNull(4)?.trim().orEmpty().ifEmpty { "star" }
                    val colorArgb = parseHexColor(fields.getOrNull(5), defaultColor = 0xFF38BDF8L)
                    val inputPeriod = parseEnumOrDefault(fields.getOrNull(6), AmountInputPeriod.WEEKLY)
                    val weeklyCents = parseDecimalDollarsToCents(fields.getOrNull(7))
                    val monthlyCents = parseDecimalDollarsToCents(fields.getOrNull(8))
                    val savingsGoalMode = parseEnumOrDefault(fields.getOrNull(9), SavingsGoalMode.RECURRING)
                    val targetTotalCents = parseDecimalDollarsToCents(fields.getOrNull(10))
                    val targetDateEpochDay = fields.getOrNull(11)?.trim()?.takeIf { it.isNotEmpty() }?.let { rawDate ->
                        runCatching { LocalDate.parse(rawDate).toEpochDay() }.getOrNull()
                            ?: rawDate.toLongOrNull()
                    }
                    val linkedSavingsId = fields.getOrNull(12)?.trim()?.takeIf { it.isNotEmpty() }
                    val sortOrder = fields.getOrNull(13)?.trim()?.toIntOrNull() ?: categories.size
                    val isFixedBill = fields.getOrNull(14)?.trim()?.toBooleanStrictOrNull() ?: false
                    val autoDeductDay = fields.getOrNull(15)?.trim()?.toIntOrNull()?.coerceIn(1, 31)
                    val lastAutoDeductYm = fields.getOrNull(16)?.trim()?.takeIf { it.isNotEmpty() }

                    categories.add(
                        BudgetCategory(
                            id = id,
                            name = name,
                            iconKey = iconKey,
                            colorArgb = colorArgb,
                            mode = mode,
                            inputPeriod = inputPeriod,
                            weeklyAmountCents = weeklyCents,
                            monthlyAmountCents = monthlyCents,
                            savingsGoalMode = savingsGoalMode,
                            targetTotalCents = targetTotalCents,
                            targetDateEpochDay = targetDateEpochDay,
                            linkedSavingsCategoryId = linkedSavingsId,
                            sortOrder = sortOrder,
                            isFixedBill = isFixedBill,
                            autoDeductDayOfMonth = if (isFixedBill) autoDeductDay else null,
                            lastAutoDeductYearMonth = if (isFixedBill) lastAutoDeductYm else null
                        )
                    )
                }

                "TRANSACTION" -> {
                    sawRecognizedRecord = true
                    val id = fields.getOrNull(1)?.trim().orEmpty()
                    val categoryId = fields.getOrNull(2)?.trim().orEmpty()
                    if (id.isEmpty() || categoryId.isEmpty()) {
                        throw IllegalArgumentException("Invalid TRANSACTION row: missing id or category_id.")
                    }
                    val mode = parseEnumOrDefault(fields.getOrNull(3), AppMode.BUDGET)
                    val amountCents = parseDecimalDollarsToCents(fields.getOrNull(4))
                    val directionRaw = fields.getOrNull(5)?.trim()?.uppercase().orEmpty()
                    val isAddition = when (directionRaw) {
                        "ADD", "TRUE", "+" -> true
                        "SUBTRACT", "SUB", "FALSE", "-" -> false
                        else -> mode == AppMode.SAVINGS
                    }
                    val note = fields.getOrNull(6).orEmpty()
                    val timestampRaw = fields.getOrNull(7)?.trim().orEmpty()
                    val timestampMillis = runCatching { Instant.parse(timestampRaw).toEpochMilli() }.getOrNull()
                        ?: timestampRaw.toLongOrNull()
                        ?: System.currentTimeMillis()
                    val linkedTxId = fields.getOrNull(8)?.trim()?.takeIf { it.isNotEmpty() }
                    val isAutoLinked = fields.getOrNull(9)?.trim()?.toBooleanStrictOrNull() ?: false

                    if (amountCents > 0L) {
                        transactions.add(
                            CircleTransaction(
                                id = id,
                                categoryId = categoryId,
                                mode = mode,
                                amountCents = amountCents,
                                isAddition = isAddition,
                                note = note,
                                timestampEpochMillis = timestampMillis,
                                linkedTransactionId = linkedTxId,
                                isAutoLinkedTransfer = isAutoLinked
                            )
                        )
                    }
                }
            }
        }

        if (!sawRecognizedRecord) {
            throw IllegalArgumentException("This file does not look like a Budget Circles CSV backup.")
        }

        BudgetCirclesStoreData(
            categories = categories,
            transactions = transactions.sortedByDescending { it.timestampEpochMillis },
            outerTimeframe = outerTimeframe,
            monthlyBudgetCapCents = monthlyCapCents,
            weekResetDayOfWeek = weekResetDay,
            hasCompletedOnboarding = hasCompletedOnboarding || categories.isNotEmpty(),
            hasSeenTutorial = hasSeenTutorial,
            categorySortOption = categorySortOption,
            categoryBillFilter = categoryBillFilter
        )
    }

    private fun csvRow(vararg fields: String): String =
        fields.joinToString(",") { escapeCsvField(it) }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuotes) {
            value
        } else {
            buildString(value.length + 4) {
                append('"')
                for (ch in value) {
                    if (ch == '"') append("\"\"") else append(ch)
                }
                append('"')
            }
        }
    }

    internal fun parseCsvRecords(input: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var currentRecord = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = input.length

        while (i < len) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRecord.add(field.toString())
                        field.setLength(0)
                    }
                    '\n' -> {
                        currentRecord.add(field.toString())
                        field.setLength(0)
                        records.add(currentRecord)
                        currentRecord = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRecord.isNotEmpty()) {
            currentRecord.add(field.toString())
            records.add(currentRecord)
        }
        return records
    }

    private fun centsToDecimalString(cents: Long): String {
        val negative = cents < 0L
        val absCents = abs(cents)
        val dollars = absCents / 100L
        val rem = (absCents % 100L).toInt()
        val sb = StringBuilder(12)
        if (negative) sb.append('-')
        sb.append(dollars).append('.')
        if (rem < 10) sb.append('0')
        sb.append(rem)
        return sb.toString()
    }

    private fun parseDecimalDollarsToCents(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace("$", "").replace(",", "")
        val parsed = cleaned.toDoubleOrNull() ?: return 0L
        return (parsed * 100.0).roundToLong().coerceAtLeast(0L)
    }

    private fun colorArgbToHex(argb: Long): String {
        val rgb = argb and 0xFFFFFFL
        return String.format("#%06X", rgb)
    }

    private fun parseHexColor(raw: String?, defaultColor: Long): Long {
        if (raw.isNullOrBlank()) return defaultColor
        val hex = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return when (hex.length) {
            6 -> hex.toLongOrNull(16)?.let { 0xFF000000L or it } ?: defaultColor
            8 -> hex.toLongOrNull(16) ?: defaultColor
            else -> raw.trim().toLongOrNull() ?: defaultColor
        }
    }

    private inline fun <reified T : Enum<T>> parseEnumOrDefault(raw: String?, defaultValue: T): T {
        if (raw.isNullOrBlank()) return defaultValue
        val normalized = raw.trim().uppercase()
        return enumValues<T>().firstOrNull { it.name == normalized } ?: defaultValue
    }
}
