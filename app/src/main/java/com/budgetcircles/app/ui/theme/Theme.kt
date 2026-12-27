package com.budgetcircles.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BudgetPalette {
    // Budget Mode: Rich midnight-to-royal blue
    val BudgetBgTop = Color(0xFF07162B)
    val BudgetBgMid = Color(0xFF0E294D)
    val BudgetBgBottom = Color(0xFF081B36)
    val BudgetAccent = Color(0xFF38BDF8)
    val BudgetSurface = Color(0xFF123059)
    val BudgetSurfaceBorder = Color(0x387DD3FC)

    // Savings Mode: Rich deep forest-to-emerald green
    val SavingsBgTop = Color(0xFF062118)
    val SavingsBgMid = Color(0xFF0D3D2D)
    val SavingsBgBottom = Color(0xFF07261C)
    val SavingsAccent = Color(0xFF34D399)
    val SavingsSurface = Color(0xFF114635)
    val SavingsSurfaceBorder = Color(0x386EE7B7)

    // Semantic
    val SubtractCoral = Color(0xFFFB7185)
    val AddEmerald = Color(0xFF34D399)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xB8E2E8F0)
    val TextMuted = Color(0x7ACBD5E1)
    val TrackRing = Color(0x22FFFFFF)
    val CardGlass = Color(0x24FFFFFF)
    val CardGlassStrong = Color(0x33FFFFFF)
    val DividerSubtle = Color(0x22FFFFFF)
}

private val DarkColorScheme = darkColorScheme(
    primary = BudgetPalette.BudgetAccent,
    onPrimary = Color(0xFF041423),
    secondary = BudgetPalette.SavingsAccent,
    onSecondary = Color(0xFF042117),
    background = BudgetPalette.BudgetBgTop,
    onBackground = BudgetPalette.TextPrimary,
    surface = Color(0xFF0E223D),
    onSurface = BudgetPalette.TextPrimary,
    surfaceVariant = Color(0xFF153156),
    onSurfaceVariant = BudgetPalette.TextSecondary,
    error = BudgetPalette.SubtractCoral,
    onError = Color(0xFF2B060D)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun BudgetCirclesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
