package dev.mateux.caparao.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class TypographyTest {
    @Test
    fun everyStyleUsesRobotoFlex() {
        listOf(
            AppTypography.displayLarge, AppTypography.displayMedium, AppTypography.displaySmall,
            AppTypography.headlineLarge, AppTypography.headlineMedium, AppTypography.headlineSmall,
            AppTypography.titleLarge, AppTypography.titleMedium, AppTypography.titleSmall,
            AppTypography.bodyLarge, AppTypography.bodyMedium, AppTypography.bodySmall,
            AppTypography.labelLarge, AppTypography.labelMedium, AppTypography.labelSmall,
            AppTypography.titleLargeEmphasized, AppTypography.titleMediumEmphasized, AppTypography.titleSmallEmphasized,
            AppTypography.labelLargeEmphasized, AppTypography.labelMediumEmphasized, AppTypography.labelSmallEmphasized,
        ).forEach { assertEquals(RobotoFlex, it.fontFamily) }
    }
}
