package com.everybuy.mobile.ui.theme

import com.everybuy.mobile.ui.auth.AppTheme

internal enum class ThemeAppearance {
    LIGHT,
    DARK,
    DEFAULT_LIGHT,
    DEFAULT_DARK,
}

internal val ThemeAppearance.isDark: Boolean
    get() = this == ThemeAppearance.DARK || this == ThemeAppearance.DEFAULT_DARK

internal fun resolveThemeAppearance(
    theme: AppTheme,
    materialColors: Boolean,
    systemDark: Boolean,
): ThemeAppearance {
    val useDark = when (theme) {
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
        AppTheme.SYSTEM -> systemDark
    }
    return when {
        useDark && materialColors -> ThemeAppearance.DARK
        useDark && !materialColors -> ThemeAppearance.DEFAULT_DARK
        !useDark && materialColors -> ThemeAppearance.LIGHT
        else -> ThemeAppearance.DEFAULT_LIGHT
    }
}
