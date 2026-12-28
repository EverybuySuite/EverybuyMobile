package com.everybuy.mobile.ui.auth

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class AppFont { SYSTEM, POPPINS }

private const val LEGACY_AMOLED_THEME = "AMOLED"
private val THEME_KEY = stringPreferencesKey("theme")
private val FONT_KEY = stringPreferencesKey("font")
private val MATERIAL_COLORS_KEY = booleanPreferencesKey("material_colors")
private val AMOLED_DARK_MODE_KEY = booleanPreferencesKey("amoled_dark_mode")

private val Context.themeStore by preferencesDataStore(
    name = "everybuy_preferences",
    produceMigrations = { listOf(LegacyAmoledThemeMigration) },
)

internal fun readThemePreferenceValues(context: Context): ThemePreferenceValues = runBlocking {
    context.themeStore.data.first().let { prefs ->
        themePreferenceValues(
            themeValue = prefs[THEME_KEY],
            materialColors = prefs[MATERIAL_COLORS_KEY],
            amoledDarkMode = prefs[AMOLED_DARK_MODE_KEY],
        )
    }
}

internal data class ThemePreferenceValues(
    val theme: AppTheme,
    val materialColors: Boolean,
)

internal fun themePreferenceValues(
    themeValue: String?,
    materialColors: Boolean?,
    amoledDarkMode: Boolean? = null,
): ThemePreferenceValues {
    val legacyAmoled = themeValue == LEGACY_AMOLED_THEME
    val theme = if (legacyAmoled) {
        AppTheme.DARK
    } else {
        runCatching { AppTheme.valueOf(themeValue ?: AppTheme.SYSTEM.name) }.getOrDefault(AppTheme.SYSTEM)
    }
    val resolvedMaterialColors = materialColors ?: when {
        legacyAmoled -> false
        amoledDarkMode == true -> false
        else -> true
    }
    return ThemePreferenceValues(theme, materialColors = resolvedMaterialColors)
}

private object LegacyAmoledThemeMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[THEME_KEY] == LEGACY_AMOLED_THEME ||
            (currentData[MATERIAL_COLORS_KEY] == null && currentData.contains(AMOLED_DARK_MODE_KEY))

    override suspend fun migrate(currentData: Preferences): Preferences {
        val migrated = themePreferenceValues(
            themeValue = currentData[THEME_KEY],
            materialColors = currentData[MATERIAL_COLORS_KEY],
            amoledDarkMode = currentData[AMOLED_DARK_MODE_KEY],
        )
        return currentData.toMutablePreferences().apply {
            this[THEME_KEY] = migrated.theme.name
            this[MATERIAL_COLORS_KEY] = migrated.materialColors
            remove(AMOLED_DARK_MODE_KEY)
        }
    }

    override suspend fun cleanUp() = Unit
}

@Singleton class ThemePreferences @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.themeStore
    internal val initialValues = readThemePreferenceValues(context)
    private val values = store.data.map { prefs ->
        themePreferenceValues(
            themeValue = prefs[THEME_KEY],
            materialColors = prefs[MATERIAL_COLORS_KEY],
            amoledDarkMode = prefs[AMOLED_DARK_MODE_KEY],
        )
    }
    val theme = values.map { it.theme }
    val materialColors = values.map { it.materialColors }
    val font = store.data.map { prefs ->
        runCatching { AppFont.valueOf(prefs[FONT_KEY] ?: AppFont.POPPINS.name) }.getOrDefault(AppFont.POPPINS)
    }
    suspend fun set(theme: AppTheme) { store.edit { it[THEME_KEY] = theme.name } }
    suspend fun setMaterialColors(enabled: Boolean) { store.edit { it[MATERIAL_COLORS_KEY] = enabled } }
    suspend fun setFont(font: AppFont) { store.edit { it[FONT_KEY] = font.name } }
}
