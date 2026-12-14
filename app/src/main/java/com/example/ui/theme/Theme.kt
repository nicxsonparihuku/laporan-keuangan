package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class FinancialColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val profit: Color,
    val profitContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val noteBorder: Color
)

val LocalFinancialColors = staticCompositionLocalOf {
    FinancialColors(
        income = IncomeGreen,
        incomeContainer = IncomeGreenLight,
        expense = ExpenseRed,
        expenseContainer = ExpenseRedLight,
        profit = ProfitPurple,
        profitContainer = ProfitPurpleLight,
        gold = GoldAccent,
        goldContainer = GoldWarmLight,
        noteBorder = NoteBorderGold
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = IceBlue,
    onPrimaryContainer = NavyPrimary,
    secondary = SlateBlue,
    onSecondary = Color.White,
    secondaryContainer = SurfaceSubtle,
    onSecondaryContainer = InkPrimary,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldWarmLight,
    onTertiaryContainer = Color(0xFF543F00),
    background = SurfaceCanvas,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkMuted,
    outline = BorderLine,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRedLight,
    onErrorContainer = ExpenseRed
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = NavyDeep,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = Color(0xFFD6E6FA),
    secondary = Color(0xFF93B4D8),
    onSecondary = NavyDeep,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFF0C44B),
    onTertiary = Color(0xFF2B2000),
    tertiaryContainer = DarkGoldContainer,
    onTertiaryContainer = Color(0xFFFFE082),
    background = DarkBackground,
    onBackground = Color(0xFFE6ECF5),
    surface = DarkSurface,
    onSurface = Color(0xFFE6ECF5),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA0AEC0),
    outline = DarkBorder,
    error = DarkExpenseRed,
    onError = Color(0xFF4A070B),
    errorContainer = DarkExpenseContainer,
    onErrorContainer = Color(0xFFFFDAD9)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun LaporanKeuanganTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financialColors = if (darkTheme) {
        FinancialColors(
            income = DarkIncomeGreen,
            incomeContainer = DarkIncomeContainer,
            expense = DarkExpenseRed,
            expenseContainer = DarkExpenseContainer,
            profit = DarkProfitPurple,
            profitContainer = DarkProfitContainer,
            gold = Color(0xFFF0C44B),
            goldContainer = DarkGoldContainer,
            noteBorder = Color(0xFF6B5618)
        )
    } else {
        FinancialColors(
            income = IncomeGreen,
            incomeContainer = IncomeGreenLight,
            expense = ExpenseRed,
            expenseContainer = ExpenseRedLight,
            profit = ProfitPurple,
            profitContainer = ProfitPurpleLight,
            gold = GoldAccent,
            goldContainer = GoldWarmLight,
            noteBorder = NoteBorderGold
        )
    }

    CompositionLocalProvider(LocalFinancialColors provides financialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
