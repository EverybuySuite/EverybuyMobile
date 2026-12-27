package com.everybuy.mobile.ui.theme

import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.auth.ThemePreferenceValues
import com.everybuy.mobile.ui.auth.themePreferenceValues
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeResolutionTest {
    @Test
    fun `light preference resolves to material or default light`() {
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.LIGHT, materialColors = true, systemDark = false))
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.LIGHT, materialColors = true, systemDark = true))
        assertEquals(ThemeAppearance.DEFAULT_LIGHT, resolveThemeAppearance(AppTheme.LIGHT, materialColors = false, systemDark = false))
        assertEquals(ThemeAppearance.DEFAULT_LIGHT, resolveThemeAppearance(AppTheme.LIGHT, materialColors = false, systemDark = true))
    }

    @Test
    fun `dark preference resolves to material or default dark`() {
        assertEquals(ThemeAppearance.DARK, resolveThemeAppearance(AppTheme.DARK, materialColors = true, systemDark = false))
        assertEquals(ThemeAppearance.DARK, resolveThemeAppearance(AppTheme.DARK, materialColors = true, systemDark = true))
        assertEquals(ThemeAppearance.DEFAULT_DARK, resolveThemeAppearance(AppTheme.DARK, materialColors = false, systemDark = false))
        assertEquals(ThemeAppearance.DEFAULT_DARK, resolveThemeAppearance(AppTheme.DARK, materialColors = false, systemDark = true))
    }

    @Test
    fun `system preference resolves light and dark with material colors on and off`() {
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.SYSTEM, materialColors = true, systemDark = false))
        assertEquals(ThemeAppearance.DARK, resolveThemeAppearance(AppTheme.SYSTEM, materialColors = true, systemDark = true))
        assertEquals(ThemeAppearance.DEFAULT_LIGHT, resolveThemeAppearance(AppTheme.SYSTEM, materialColors = false, systemDark = false))
        assertEquals(ThemeAppearance.DEFAULT_DARK, resolveThemeAppearance(AppTheme.SYSTEM, materialColors = false, systemDark = true))
    }

    @Test
    fun `fresh install defaults to system theme with material colors enabled`() {
        assertEquals(
            ThemePreferenceValues(theme = AppTheme.SYSTEM, materialColors = true),
            themePreferenceValues(themeValue = null, materialColors = null, amoledDarkMode = null),
        )
    }

    @Test
    fun `amoled preference migrates cleanly to material colors`() {
        assertEquals(
            ThemePreferenceValues(theme = AppTheme.DARK, materialColors = false),
            themePreferenceValues(themeValue = "DARK", materialColors = null, amoledDarkMode = true),
        )
        assertEquals(
            ThemePreferenceValues(theme = AppTheme.DARK, materialColors = true),
            themePreferenceValues(themeValue = "DARK", materialColors = null, amoledDarkMode = false),
        )
        assertEquals(
            ThemePreferenceValues(theme = AppTheme.DARK, materialColors = false),
            themePreferenceValues(themeValue = "AMOLED", materialColors = null, amoledDarkMode = null),
        )
    }

    @Test
    fun `material colors preference is retained across theme mode switches`() {
        val light = themePreferenceValues(themeValue = "LIGHT", materialColors = false, amoledDarkMode = null)
        assertEquals(ThemePreferenceValues(theme = AppTheme.LIGHT, materialColors = false), light)
        assertEquals(
            ThemeAppearance.DEFAULT_LIGHT,
            resolveThemeAppearance(light.theme, light.materialColors, systemDark = true),
        )

        val system = themePreferenceValues(themeValue = "SYSTEM", materialColors = false, amoledDarkMode = null)
        assertEquals(ThemePreferenceValues(theme = AppTheme.SYSTEM, materialColors = false), system)
        assertEquals(
            ThemeAppearance.DEFAULT_DARK,
            resolveThemeAppearance(system.theme, system.materialColors, systemDark = true),
        )
    }
}
