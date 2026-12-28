package com.budgetcircles.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AmountInputPeriod
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.model.CategoryColorPalette
import com.budgetcircles.app.model.SavingsGoalMode
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.theme.BudgetPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

private val onboardingDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

private data class QuickCategoryTemplate(
    val name: String,
    val iconKey: String,
    val colorArgb: Long,
    val suggestedShareOfRemaining: Double
)

private val budgetCategorySuggestions = listOf(
    QuickCategoryTemplate("Groceries", "groceries", 0xFF34D399L, 0.30),
    QuickCategoryTemplate("Dining Out", "dining", 0xFFFB7185L, 0.16),
    QuickCategoryTemplate("Gas & Transit", "transit", 0xFF38BDF8L, 0.14),
    QuickCategoryTemplate("Shopping", "shopping", 0xFFA78BFAL, 0.15),
    QuickCategoryTemplate("Coffee & Fun", "coffee", 0xFFFBBF24L, 0.10),
    QuickCategoryTemplate("Health & Fitness", "fitness", 0xFF22D3EEL, 0.10)
)

private val savingsGoalSuggestions = listOf(
    QuickCategoryTemplate("Emergency Fund", "savings", 0xFF4ADE80L, 0.25),
    QuickCategoryTemplate("Vacation", "travel", 0xFF2DD4BFL, 0.20),
    QuickCategoryTemplate("New Tech", "tech", 0xFF818CF8L, 0.15),
    QuickCategoryTemplate("New Car", "transit", 0xFF38BDF8L, 0.25),
    QuickCategoryTemplate("Home Fund", "home", 0xFFFBBF24L, 0.30)
)

/**
 * First-launch onboarding wizard where the user builds their real budget:
 * - Step 1: Monthly Budget + optional Fixed Bills + Week Reset Day (Mon/Sun)
 * - Step 2: Build 1st Budget Category (name, icon, color, weekly/monthly amount)
 * - Step 3: Build 1st Savings Goal (Target Date OR Recurring + optional Budget->Savings link)
 * - Step 4: Budget Review & optional 1-tap extra categories (smartly scaled to remaining budget)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingFlow(
    onComplete: (monthlyBudgetCapCents: Long, weekResetDayOfWeek: Int, categories: List<BudgetCategory>) -> Unit,
    onLoadSampleBudget: () -> Unit,
    onImportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 4

    // Step 1 state: Monthly Budget, optional Fixed Bills, Week Reset Day
    var monthlyBudgetText by remember { mutableStateOf("2500") }
    var fixedBillsText by remember { mutableStateOf("") }
    var trackFixedBillsCategory by remember { mutableStateOf(false) }
    var weekResetDay by remember { mutableIntStateOf(1) } // 1 = Monday, 7 = Sunday

    // Step 2 state: First Budget Category
    var budName by remember { mutableStateOf("Groceries") }
    var budIconKey by remember { mutableStateOf("groceries") }
    var budColorArgb by remember { mutableLongStateOf(0xFF34D399L) }
    var budInputPeriod by remember { mutableStateOf(AmountInputPeriod.WEEKLY) }
    var budAmountText by remember { mutableStateOf("150") }

    // Step 3 state: First Savings Goal
    var savName by remember { mutableStateOf("Emergency Fund") }
    var savIconKey by remember { mutableStateOf("savings") }
    var savColorArgb by remember { mutableLongStateOf(0xFF2DD4BFL) }
    var savGoalMode by remember { mutableStateOf(SavingsGoalMode.TARGET_DATE) }
    var savTargetTotalText by remember { mutableStateOf("2400") }
    var savTargetDateEpochDay by remember { mutableLongStateOf(LocalDate.now().plusMonths(9).toEpochDay()) }
    var savRecurringPeriod by remember { mutableStateOf(AmountInputPeriod.WEEKLY) }
    var savRecurringText by remember { mutableStateOf("75") }
    var linkSavingsToBudget by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Step 4 state: Optional extra budget categories toggled by user
    var selectedExtraNames by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Computed cents values
    val monthlyBudgetCents = parseOnboardingDollars(monthlyBudgetText)
    val fixedBillsCents = parseOnboardingDollars(fixedBillsText)

    val budRawCents = parseOnboardingDollars(budAmountText)
    val budWeeklyCents = if (budInputPeriod == AmountInputPeriod.WEEKLY) {
        budRawCents
    } else {
        BudgetMath.weeklyFromMonthly(budRawCents)
    }
    val budMonthlyCents = if (budInputPeriod == AmountInputPeriod.MONTHLY) {
        budRawCents
    } else {
        BudgetMath.monthlyFromWeekly(budRawCents)
    }

    val savTargetTotalCents = parseOnboardingDollars(savTargetTotalText)
    val savTargetDate = LocalDate.ofEpochDay(savTargetDateEpochDay)
    val (savDateWeekly, savDateMonthly) = BudgetMath.previewTargetDatePace(
        targetTotalCents = savTargetTotalCents,
        alreadySavedCents = 0L,
        targetDate = savTargetDate
    )
    val savRecRawCents = parseOnboardingDollars(savRecurringText)
    val savRecWeekly = if (savRecurringPeriod == AmountInputPeriod.WEEKLY) {
        savRecRawCents
    } else {
        BudgetMath.weeklyFromMonthly(savRecRawCents)
    }
    val savRecMonthly = if (savRecurringPeriod == AmountInputPeriod.MONTHLY) {
        savRecRawCents
    } else {
        BudgetMath.monthlyFromWeekly(savRecRawCents)
    }

    val effectiveSavWeekly = if (savGoalMode == SavingsGoalMode.TARGET_DATE) savDateWeekly else savRecWeekly
    val effectiveSavMonthly = if (savGoalMode == SavingsGoalMode.TARGET_DATE) savDateMonthly else savRecMonthly

    val baseAllocatedMonthly = (if (trackFixedBillsCategory) fixedBillsCents else 0L) +
        budMonthlyCents + effectiveSavMonthly

    val availableExtras = remember(budName, savName) {
        val taken = setOf(budName.trim().lowercase(), savName.trim().lowercase())
        budgetCategorySuggestions.filterNot { it.name.lowercase() in taken }
    }

    fun suggestedMonthlyForExtra(template: QuickCategoryTemplate): Long {
        val flexibleRemaining = max(
            400_00L,
            monthlyBudgetCents - (if (trackFixedBillsCategory) fixedBillsCents else fixedBillsCents) - budMonthlyCents - effectiveSavMonthly
        )
        val rawDollars = ((flexibleRemaining / 100.0) * template.suggestedShareOfRemaining)
        val roundedFive = ((rawDollars / 5.0).roundToLong() * 5L).coerceIn(40L, 800L)
        return roundedFive * 100L
    }

    val extrasAllocatedMonthly = availableExtras
        .filter { it.name in selectedExtraNames }
        .sumOf { suggestedMonthlyForExtra(it) }

    val totalAllocatedMonthly = baseAllocatedMonthly + extrasAllocatedMonthly

    val canAdvance = when (step) {
        0 -> monthlyBudgetCents > 0L
        1 -> budName.isNotBlank() && budRawCents > 0L
        2 -> savName.isNotBlank() && (
            (savGoalMode == SavingsGoalMode.TARGET_DATE && savTargetTotalCents > 0L) ||
                (savGoalMode == SavingsGoalMode.RECURRING && savRecRawCents > 0L)
            )
        else -> true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
        ) {
            // Top step progress header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniLogoRings(modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Budget Circles Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = BudgetPalette.TextPrimary
                        )
                        Text(
                            text = "Step ${step + 1} of $totalSteps",
                            style = MaterialTheme.typography.labelSmall,
                            color = BudgetPalette.TextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onImportCsv) {
                        Text(
                            text = "Import CSV",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.AddEmerald
                        )
                    }
                    TextButton(onClick = onLoadSampleBudget) {
                        Text(
                            text = "Sample",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.BudgetAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4-segment step bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(totalSteps) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= step) {
                                    if (step == 2) BudgetPalette.SavingsAccent else BudgetPalette.BudgetAccent
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                }
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main scrollable step body
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                modifier = Modifier.weight(1f),
                label = "onboardingStep"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Text(
                                text = "What's your monthly budget?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = BudgetPalette.TextPrimary
                            )
                            Text(
                                text = "Set your monthly spending cap and weekly reset day. You can change these anytime in settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BudgetPalette.TextSecondary
                            )

                            OutlinedTextField(
                                value = monthlyBudgetText,
                                onValueChange = { monthlyBudgetText = sanitizeOnboardingDecimal(it) },
                                label = { Text("Monthly Budget ($)") },
                                prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                colors = onboardingFieldColors(BudgetPalette.BudgetAccent),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Quick monthly budget presets
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("1500", "2500", "4000", "6000").forEach { preset ->
                                    val selected = monthlyBudgetText == preset
                                    Surface(
                                        onClick = { monthlyBudgetText = preset },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) BudgetPalette.BudgetAccent.copy(alpha = 0.25f) else BudgetPalette.CardGlass,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) BudgetPalette.BudgetAccent else Color.White.copy(alpha = 0.14f)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$${preset.toInt().let { String.format("%,d", it) }}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BudgetPalette.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            if (monthlyBudgetCents > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BudgetPalette.BudgetAccent.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, BudgetPalette.BudgetAccent.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Weekly budget pace",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BudgetPalette.TextSecondary
                                        )
                                        Text(
                                            text = "${BudgetMath.formatCents(BudgetMath.weeklyFromMonthly(monthlyBudgetCents))} / wk",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BudgetPalette.BudgetAccent
                                        )
                                    }
                                }
                            }

                            // Optional Fixed Monthly Bills (Rent, Utilities, Subscriptions)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BudgetPalette.CardGlass,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Fixed Monthly Bills (Optional)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BudgetPalette.TextPrimary
                                    )
                                    Text(
                                        text = "Rent, utilities, or subscriptions. Helps calculate how much flexible money you have for everyday categories.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BudgetPalette.TextSecondary
                                    )
                                    OutlinedTextField(
                                        value = fixedBillsText,
                                        onValueChange = { fixedBillsText = sanitizeOnboardingDecimal(it) },
                                        placeholder = { Text("e.g. 1200 (leave blank to skip)", color = BudgetPalette.TextMuted) },
                                        prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = onboardingFieldColors(BudgetPalette.BudgetAccent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (fixedBillsCents > 0L) {
                                        val flexibleLeft = monthlyBudgetCents - fixedBillsCents
                                        Text(
                                            text = "Flexible spending left: ${BudgetMath.formatCents(flexibleLeft)} / mo",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (flexibleLeft >= 0L) BudgetPalette.AddEmerald else BudgetPalette.SubtractCoral
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Include \"Bills & Housing\" as a budget category",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = BudgetPalette.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Switch(
                                                checked = trackFixedBillsCategory,
                                                onCheckedChange = { trackFixedBillsCategory = it },
                                                colors = SwitchDefaults.colors(
                                                    checkedTrackColor = BudgetPalette.BudgetAccent
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            // Week reset day picker
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Weekly Circle Resets Every",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BudgetPalette.TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = weekResetDay == 1,
                                        onClick = { weekResetDay = 1 },
                                        label = { Text("Monday") },
                                        colors = onboardingChipColors(BudgetPalette.BudgetAccent),
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = weekResetDay == 7,
                                        onClick = { weekResetDay = 7 },
                                        label = { Text("Sunday") },
                                        colors = onboardingChipColors(BudgetPalette.BudgetAccent),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        1 -> {
                            AllocationProgressBanner(
                                monthlyCapCents = monthlyBudgetCents,
                                allocatedCents = (if (trackFixedBillsCategory) fixedBillsCents else 0L) + budMonthlyCents,
                                accent = Color(budColorArgb)
                            )

                            Text(
                                text = "Build your first budget category",
                                style = MaterialTheme.typography.headlineSmall,
                                color = BudgetPalette.TextPrimary
                            )
                            Text(
                                text = "Each category gets its own colored segment on your weekly & monthly budget circles.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BudgetPalette.TextSecondary
                            )

                            // Quick suggestion chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(budgetCategorySuggestions) { tmpl ->
                                    val active = budName.equals(tmpl.name, ignoreCase = true)
                                    FilterChip(
                                        selected = active,
                                        onClick = {
                                            budName = tmpl.name
                                            budIconKey = tmpl.iconKey
                                            budColorArgb = tmpl.colorArgb
                                        },
                                        label = { Text(tmpl.name) },
                                        colors = onboardingChipColors(Color(tmpl.colorArgb))
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = budName,
                                onValueChange = { budName = it.take(36) },
                                label = { Text("Category Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = onboardingFieldColors(Color(budColorArgb)),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = budInputPeriod == AmountInputPeriod.WEEKLY,
                                    onClick = {
                                        if (budInputPeriod != AmountInputPeriod.WEEKLY) {
                                            budInputPeriod = AmountInputPeriod.WEEKLY
                                            budAmountText = formatOnboardingDollars(budWeeklyCents)
                                        }
                                    },
                                    label = { Text("Weekly Amount") },
                                    colors = onboardingChipColors(Color(budColorArgb)),
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = budInputPeriod == AmountInputPeriod.MONTHLY,
                                    onClick = {
                                        if (budInputPeriod != AmountInputPeriod.MONTHLY) {
                                            budInputPeriod = AmountInputPeriod.MONTHLY
                                            budAmountText = formatOnboardingDollars(budMonthlyCents)
                                        }
                                    },
                                    label = { Text("Monthly Amount") },
                                    colors = onboardingChipColors(Color(budColorArgb)),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = budAmountText,
                                onValueChange = { budAmountText = sanitizeOnboardingDecimal(it) },
                                label = {
                                    Text(
                                        if (budInputPeriod == AmountInputPeriod.WEEKLY) {
                                            "Weekly Budget ($)"
                                        } else {
                                            "Monthly Budget ($)"
                                        }
                                    )
                                },
                                prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                colors = onboardingFieldColors(Color(budColorArgb)),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = if (budInputPeriod == AmountInputPeriod.WEEKLY) {
                                    "Auto monthly equivalent: ${BudgetMath.formatCents(budMonthlyCents)} / mo"
                                } else {
                                    "Auto weekly equivalent: ${BudgetMath.formatCents(budWeeklyCents)} / wk"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(budColorArgb)
                            )

                            ColorSwatchPickerRow(
                                selectedColorArgb = budColorArgb,
                                onSelect = { budColorArgb = it }
                            )

                            IconPickerRow(
                                selectedIconKey = budIconKey,
                                accentColor = Color(budColorArgb),
                                onSelect = { budIconKey = it }
                            )
                        }

                        2 -> {
                            AllocationProgressBanner(
                                monthlyCapCents = monthlyBudgetCents,
                                allocatedCents = baseAllocatedMonthly,
                                accent = Color(savColorArgb)
                            )

                            Text(
                                text = "Build your first savings goal",
                                style = MaterialTheme.typography.headlineSmall,
                                color = BudgetPalette.TextPrimary
                            )
                            Text(
                                text = "In Savings Mode, your goal is to close the circles. Pick a target date or a recurring contribution.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BudgetPalette.TextSecondary
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(savingsGoalSuggestions) { tmpl ->
                                    val active = savName.equals(tmpl.name, ignoreCase = true)
                                    FilterChip(
                                        selected = active,
                                        onClick = {
                                            savName = tmpl.name
                                            savIconKey = tmpl.iconKey
                                            savColorArgb = tmpl.colorArgb
                                        },
                                        label = { Text(tmpl.name) },
                                        colors = onboardingChipColors(Color(tmpl.colorArgb))
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = savName,
                                onValueChange = { savName = it.take(36) },
                                label = { Text("Savings Goal Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = onboardingFieldColors(Color(savColorArgb)),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = savGoalMode == SavingsGoalMode.TARGET_DATE,
                                    onClick = { savGoalMode = SavingsGoalMode.TARGET_DATE },
                                    label = { Text("Target Date") },
                                    colors = onboardingChipColors(Color(savColorArgb)),
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = savGoalMode == SavingsGoalMode.RECURRING,
                                    onClick = { savGoalMode = SavingsGoalMode.RECURRING },
                                    label = { Text("Weekly / Monthly") },
                                    colors = onboardingChipColors(Color(savColorArgb)),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (savGoalMode == SavingsGoalMode.TARGET_DATE) {
                                OutlinedTextField(
                                    value = savTargetTotalText,
                                    onValueChange = { savTargetTotalText = sanitizeOnboardingDecimal(it) },
                                    label = { Text("Total Savings Target ($)") },
                                    prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = onboardingFieldColors(Color(savColorArgb)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Surface(
                                    onClick = { showDatePicker = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = BudgetPalette.CardGlass,
                                    border = BorderStroke(1.dp, Color(savColorArgb).copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "Need it saved by",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BudgetPalette.TextSecondary
                                            )
                                            Text(
                                                text = savTargetDate.format(onboardingDateFormatter),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = BudgetPalette.TextPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = "Choose target date",
                                            tint = Color(savColorArgb)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "+3 mo" to LocalDate.now().plusMonths(3),
                                        "+6 mo" to LocalDate.now().plusMonths(6),
                                        "+1 yr" to LocalDate.now().plusYears(1)
                                    ).forEach { (label, preset) ->
                                        Surface(
                                            onClick = { savTargetDateEpochDay = preset.toEpochDay() },
                                            shape = RoundedCornerShape(10.dp),
                                            color = BudgetPalette.CardGlass,
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = BudgetPalette.TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BudgetPalette.SavingsAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, BudgetPalette.SavingsAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Auto-calculated pace to reach goal",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BudgetPalette.SavingsAccent
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${BudgetMath.formatCents(savDateWeekly)} / wk  ·  ${BudgetMath.formatCents(savDateMonthly)} / mo",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BudgetPalette.TextPrimary
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = savRecurringPeriod == AmountInputPeriod.WEEKLY,
                                        onClick = {
                                            if (savRecurringPeriod != AmountInputPeriod.WEEKLY) {
                                                savRecurringPeriod = AmountInputPeriod.WEEKLY
                                                savRecurringText = formatOnboardingDollars(savRecWeekly)
                                            }
                                        },
                                        label = { Text("Weekly Goal") },
                                        colors = onboardingChipColors(Color(savColorArgb)),
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = savRecurringPeriod == AmountInputPeriod.MONTHLY,
                                        onClick = {
                                            if (savRecurringPeriod != AmountInputPeriod.MONTHLY) {
                                                savRecurringPeriod = AmountInputPeriod.MONTHLY
                                                savRecurringText = formatOnboardingDollars(savRecMonthly)
                                            }
                                        },
                                        label = { Text("Monthly Goal") },
                                        colors = onboardingChipColors(Color(savColorArgb)),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                OutlinedTextField(
                                    value = savRecurringText,
                                    onValueChange = { savRecurringText = sanitizeOnboardingDecimal(it) },
                                    label = {
                                        Text(
                                            if (savRecurringPeriod == AmountInputPeriod.WEEKLY) {
                                                "Weekly Contribution ($)"
                                            } else {
                                                "Monthly Contribution ($)"
                                            }
                                        )
                                    },
                                    prefix = { Text("$", color = BudgetPalette.TextSecondary) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = onboardingFieldColors(Color(savColorArgb)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = if (savRecurringPeriod == AmountInputPeriod.WEEKLY) {
                                        "Auto monthly equivalent: ${BudgetMath.formatCents(savRecMonthly)} / mo"
                                    } else {
                                        "Auto weekly equivalent: ${BudgetMath.formatCents(savRecWeekly)} / wk"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(savColorArgb)
                                )
                            }

                            // Auto-feed Budget -> Savings link toggle
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BudgetPalette.AddEmerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, BudgetPalette.AddEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowOutward,
                                                contentDescription = null,
                                                tint = BudgetPalette.AddEmerald,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Link with Budget Mode",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = BudgetPalette.TextPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Adds a matching \"${savName.ifBlank { "Savings" }}\" budget category so subtracting from it automatically adds to Savings.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = BudgetPalette.TextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = linkSavingsToBudget,
                                        onCheckedChange = { linkSavingsToBudget = it },
                                        colors = SwitchDefaults.colors(
                                            checkedTrackColor = BudgetPalette.AddEmerald
                                        )
                                    )
                                }
                            }

                            ColorSwatchPickerRow(
                                selectedColorArgb = savColorArgb,
                                onSelect = { savColorArgb = it }
                            )

                            IconPickerRow(
                                selectedIconKey = savIconKey,
                                accentColor = Color(savColorArgb),
                                onSelect = { savIconKey = it }
                            )
                        }

                        else -> {
                            // Step 4: Budget Review & optional 1-tap essentials
                            AllocationProgressBanner(
                                monthlyCapCents = monthlyBudgetCents,
                                allocatedCents = totalAllocatedMonthly,
                                accent = BudgetPalette.BudgetAccent
                            )

                            Text(
                                text = "Round out your budget",
                                style = MaterialTheme.typography.headlineSmall,
                                color = BudgetPalette.TextPrimary
                            )
                            Text(
                                text = "Here's what you built. Tap any optional essentials below to add them now, or jump straight in and add more anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BudgetPalette.TextSecondary
                            )

                            // Summary of built categories
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BudgetPalette.CardGlass,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Your Starter Setup",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BudgetPalette.TextPrimary
                                    )
                                    ReviewItemRow(
                                        iconKey = budIconKey,
                                        colorArgb = budColorArgb,
                                        title = budName.trim(),
                                        subtitle = "Budget · ${BudgetMath.formatWholeOrExactCents(budWeeklyCents)}/wk (${BudgetMath.formatWholeOrExactCents(budMonthlyCents)}/mo)"
                                    )
                                    ReviewItemRow(
                                        iconKey = savIconKey,
                                        colorArgb = savColorArgb,
                                        title = savName.trim(),
                                        subtitle = buildString {
                                            append("Savings · ${BudgetMath.formatWholeOrExactCents(effectiveSavWeekly)}/wk")
                                            if (linkSavingsToBudget) append(" · Linked to Budget")
                                        }
                                    )
                                    if (trackFixedBillsCategory && fixedBillsCents > 0L) {
                                        ReviewItemRow(
                                            iconKey = "bills",
                                            colorArgb = 0xFFFB923CL,
                                            title = "Bills & Housing",
                                            subtitle = "Budget · ${BudgetMath.formatWholeOrExactCents(fixedBillsCents)}/mo"
                                        )
                                    }
                                    val unallocated = monthlyBudgetCents - totalAllocatedMonthly
                                    if (unallocated > 0L) {
                                        Text(
                                            text = "Unallocated buffer: ${BudgetMath.formatCents(unallocated)} / mo (~${BudgetMath.formatWholeOrExactCents(unallocated / 30L)}/day)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BudgetPalette.AddEmerald
                                        )
                                    } else if (unallocated < 0L) {
                                        Text(
                                            text = "Allocated ${BudgetMath.formatCents(-unallocated)} above monthly cap — you can adjust anytime.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BudgetPalette.SubtractCoral
                                        )
                                    }
                                }
                            }

                            // Optional 1-tap budget extras
                            if (availableExtras.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Optional Quick-Add Categories",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BudgetPalette.TextSecondary
                                    )
                                    availableExtras.forEach { tmpl ->
                                        val isAdded = tmpl.name in selectedExtraNames
                                        val estMonthly = suggestedMonthlyForExtra(tmpl)
                                        val estWeekly = BudgetMath.weeklyFromMonthly(estMonthly)
                                        val tmplColor = Color(tmpl.colorArgb)
                                        Surface(
                                            onClick = {
                                                selectedExtraNames = if (isAdded) {
                                                    selectedExtraNames - tmpl.name
                                                } else {
                                                    selectedExtraNames + tmpl.name
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isAdded) tmplColor.copy(alpha = 0.22f) else BudgetPalette.CardGlass,
                                            border = BorderStroke(
                                                width = if (isAdded) 1.5.dp else 1.dp,
                                                color = if (isAdded) tmplColor else Color.White.copy(alpha = 0.14f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(tmplColor.copy(alpha = 0.22f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = CategoryIcons.iconFor(tmpl.iconKey),
                                                        contentDescription = null,
                                                        tint = tmplColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tmpl.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = BudgetPalette.TextPrimary
                                                    )
                                                    Text(
                                                        text = "${BudgetMath.formatWholeOrExactCents(estWeekly)}/wk · ${BudgetMath.formatWholeOrExactCents(estMonthly)}/mo",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BudgetPalette.TextSecondary
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (isAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                                    contentDescription = if (isAdded) "Added" else "Add category",
                                                    tint = if (isAdded) tmplColor else BudgetPalette.TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(0.42f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = BudgetPalette.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back", color = BudgetPalette.TextPrimary)
                    }
                }

                val isLastStep = step == totalSteps - 1
                val ctaAccent = if (step == 2) BudgetPalette.SavingsAccent else BudgetPalette.BudgetAccent
                Button(
                    onClick = {
                        if (!isLastStep) {
                            step += 1
                        } else {
                            val savingsId = UUID.randomUUID().toString()
                            val builtCategories = buildList {
                                // 1. User's primary budget category
                                add(
                                    BudgetCategory(
                                        id = UUID.randomUUID().toString(),
                                        name = budName.trim(),
                                        iconKey = budIconKey,
                                        colorArgb = budColorArgb,
                                        mode = AppMode.BUDGET,
                                        inputPeriod = budInputPeriod,
                                        weeklyAmountCents = budWeeklyCents,
                                        monthlyAmountCents = budMonthlyCents
                                    )
                                )
                                // 2. Optional Fixed Bills category
                                if (trackFixedBillsCategory && fixedBillsCents > 0L) {
                                    add(
                                        BudgetCategory(
                                            id = UUID.randomUUID().toString(),
                                            name = "Bills & Housing",
                                            iconKey = "bills",
                                            colorArgb = 0xFFFB923CL,
                                            mode = AppMode.BUDGET,
                                            inputPeriod = AmountInputPeriod.MONTHLY,
                                            weeklyAmountCents = BudgetMath.weeklyFromMonthly(fixedBillsCents),
                                            monthlyAmountCents = fixedBillsCents,
                                            isFixedBill = true
                                        )
                                    )
                                }
                                // 3. Optional extra selected categories
                                availableExtras
                                    .filter { it.name in selectedExtraNames }
                                    .forEach { tmpl ->
                                        val monthly = suggestedMonthlyForExtra(tmpl)
                                        add(
                                            BudgetCategory(
                                                id = UUID.randomUUID().toString(),
                                                name = tmpl.name,
                                                iconKey = tmpl.iconKey,
                                                colorArgb = tmpl.colorArgb,
                                                mode = AppMode.BUDGET,
                                                inputPeriod = AmountInputPeriod.MONTHLY,
                                                weeklyAmountCents = BudgetMath.weeklyFromMonthly(monthly),
                                                monthlyAmountCents = monthly
                                            )
                                        )
                                    }
                                // 4. Optional linked Budget category feeding the Savings goal
                                if (linkSavingsToBudget && effectiveSavWeekly > 0L) {
                                    add(
                                        BudgetCategory(
                                            id = UUID.randomUUID().toString(),
                                            name = savName.trim(),
                                            iconKey = savIconKey,
                                            colorArgb = savColorArgb,
                                            mode = AppMode.BUDGET,
                                            inputPeriod = AmountInputPeriod.WEEKLY,
                                            weeklyAmountCents = effectiveSavWeekly,
                                            monthlyAmountCents = effectiveSavMonthly,
                                            linkedSavingsCategoryId = savingsId
                                        )
                                    )
                                }
                                // 5. User's primary Savings Goal
                                add(
                                    BudgetCategory(
                                        id = savingsId,
                                        name = savName.trim(),
                                        iconKey = savIconKey,
                                        colorArgb = savColorArgb,
                                        mode = AppMode.SAVINGS,
                                        inputPeriod = savRecurringPeriod,
                                        weeklyAmountCents = effectiveSavWeekly,
                                        monthlyAmountCents = effectiveSavMonthly,
                                        savingsGoalMode = savGoalMode,
                                        targetTotalCents = if (savGoalMode == SavingsGoalMode.TARGET_DATE) savTargetTotalCents else 0L,
                                        targetDateEpochDay = if (savGoalMode == SavingsGoalMode.TARGET_DATE) savTargetDateEpochDay else null
                                    )
                                )
                            }
                            onComplete(monthlyBudgetCents, weekResetDay, builtCategories)
                        }
                    },
                    enabled = canAdvance,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ctaAccent,
                        contentColor = Color(0xFF041423)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text(
                        text = if (isLastStep) "Build My Circles" else "Continue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (isLastStep) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = savTargetDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            savTargetDateEpochDay = Instant.ofEpochMilli(utcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun AllocationProgressBanner(
    monthlyCapCents: Long,
    allocatedCents: Long,
    accent: Color
) {
    if (monthlyCapCents <= 0L) return
    val ratio = (allocatedCents.toFloat() / monthlyCapCents.toFloat()).coerceIn(0f, 1f)
    val over = allocatedCents > monthlyCapCents
    val barColor = if (over) BudgetPalette.SubtractCoral else accent
    val diff = monthlyCapCents - allocatedCents

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BudgetPalette.CardGlass,
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Allocated ${BudgetMath.formatWholeOrExactCents(allocatedCents)} / ${BudgetMath.formatWholeOrExactCents(monthlyCapCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BudgetPalette.TextPrimary
                )
                Text(
                    text = if (diff >= 0L) {
                        "${BudgetMath.formatWholeOrExactCents(diff)} left"
                    } else {
                        "${BudgetMath.formatWholeOrExactCents(-diff)} over"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (over) BudgetPalette.SubtractCoral else BudgetPalette.AddEmerald
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = barColor,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun ReviewItemRow(
    iconKey: String,
    colorArgb: Long,
    title: String,
    subtitle: String
) {
    val catColor = Color(colorArgb)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(catColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CategoryIcons.iconFor(iconKey),
                contentDescription = null,
                tint = catColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = BudgetPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = BudgetPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ColorSwatchPickerRow(
    selectedColorArgb: Long,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Circle Color",
            style = MaterialTheme.typography.labelMedium,
            color = BudgetPalette.TextSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CategoryColorPalette.swatches) { swatch ->
                val chosen = swatch == selectedColorArgb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (chosen) 2.5.dp else 1.dp,
                            color = if (chosen) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(swatch) },
                    contentAlignment = Alignment.Center
                ) {
                    if (chosen) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color(0xFF041423),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconPickerRow(
    selectedIconKey: String,
    accentColor: Color,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Icon",
            style = MaterialTheme.typography.labelMedium,
            color = BudgetPalette.TextSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CategoryIcons.all, key = { it.key }) { opt ->
                val chosen = opt.key == selectedIconKey
                Surface(
                    onClick = { onSelect(opt.key) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (chosen) accentColor.copy(alpha = 0.26f) else BudgetPalette.CardGlass,
                    border = BorderStroke(
                        width = if (chosen) 1.5.dp else 1.dp,
                        color = if (chosen) accentColor else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = opt.icon,
                            contentDescription = opt.label,
                            tint = if (chosen) accentColor else BudgetPalette.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniLogoRings(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val dim = minOf(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = dim * 0.42f
        val innerR = dim * 0.26f
        val strokeOuter = dim * 0.11f
        val strokeInner = dim * 0.10f

        drawArc(
            color = Color(0xFF34D399),
            startAngle = -90f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(center.x - outerR, center.y - outerR),
            size = Size(outerR * 2, outerR * 2),
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFF38BDF8),
            startAngle = 72f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(center.x - outerR, center.y - outerR),
            size = Size(outerR * 2, outerR * 2),
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFFFB7185),
            startAngle = -90f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(center.x - innerR, center.y - innerR),
            size = Size(innerR * 2, innerR * 2),
            style = Stroke(width = strokeInner, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun onboardingFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
    focusedTextColor = BudgetPalette.TextPrimary,
    unfocusedTextColor = BudgetPalette.TextPrimary,
    focusedLabelColor = accent,
    unfocusedLabelColor = BudgetPalette.TextSecondary,
    cursorColor = accent,
    focusedContainerColor = Color.Black.copy(alpha = 0.22f),
    unfocusedContainerColor = Color.Black.copy(alpha = 0.14f)
)

@Composable
private fun onboardingChipColors(accent: Color) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = accent.copy(alpha = 0.26f),
    selectedLabelColor = BudgetPalette.TextPrimary,
    containerColor = BudgetPalette.CardGlass,
    labelColor = BudgetPalette.TextSecondary
)

private fun sanitizeOnboardingDecimal(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    if (firstDot == -1) return filtered.take(7)
    val intPart = filtered.substring(0, firstDot).take(7)
    val decPart = filtered.substring(firstDot + 1).replace(".", "").take(2)
    return "$intPart.$decPart"
}

private fun parseOnboardingDollars(input: String): Long {
    val parsed = input.toDoubleOrNull() ?: return 0L
    if (parsed <= 0.0) return 0L
    return (parsed * 100.0).roundToLong()
}

private fun formatOnboardingDollars(cents: Long): String {
    if (cents <= 0L) return ""
    return if (cents % 100L == 0L) {
        (cents / 100L).toString()
    } else {
        String.format("%.2f", cents / 100.0)
    }
}
