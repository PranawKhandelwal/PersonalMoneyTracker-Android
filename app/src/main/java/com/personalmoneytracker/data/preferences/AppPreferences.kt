package com.personalmoneytracker.data.preferences

import android.content.Context
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GlassIntensity(val label: String) {
    CLEAR("Clear Glass"), BALANCED("Balanced"), TINTED("Tinted Glass")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currency: CurrencyOption = CurrencyOption.INR,
    val selfName: String = "Me",
    val glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    val reducedTransparency: Boolean = false,
    val highContrast: Boolean = false,
    val dashboardLayout: DashboardLayout = DashboardLayout.APPLE_FINANCE,
    val navigationStyle: NavigationStyle = NavigationStyle.FLOATING,
    val bottomNavigationRoutes: List<String> = defaultNavigationRoutes,
    val hideBalancesOnDashboard: Boolean = false,
    val hideAmountsInRecents: Boolean = false,
    val showDashboardCharts: Boolean = true,
    val showDashboardStatistics: Boolean = true,
    val display: DisplayOptions = DisplayOptions(),
    val showDashboardRecent: Boolean = true
)

val defaultNavigationRoutes = listOf("dashboard", "people", "transactions", "accounts")
val configurableNavigationRoutes = listOf("dashboard", "people", "transactions", "accounts", "analytics", "planning", "calendar", "reports", "recurring", "settings")

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("pmt_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserSettings {
        val theme = ThemeMode.fromName(prefs.getString(KEY_THEME, ThemeMode.LIGHT.name))
        val currency = CurrencyOption.fromCode(prefs.getString(KEY_CURRENCY, CurrencyOption.INR.code))
        val selfName = prefs.getString(KEY_SELF_NAME, "Me")?.takeIf { it.isNotBlank() } ?: "Me"
        val glassIntensity = GlassIntensity.entries.firstOrNull { it.name == prefs.getString(KEY_GLASS, GlassIntensity.BALANCED.name) } ?: GlassIntensity.BALANCED
        val navRoutes = prefs.getString(KEY_NAV_ROUTES, null)
            ?.split('|')?.filter { it in configurableNavigationRoutes }?.distinct()
            ?.takeIf { it.isNotEmpty() } ?: defaultNavigationRoutes
        return UserSettings(
            display = DisplayOptions.decode(prefs.getString("display_options", null)),
            themeMode = theme,
            currency = currency,
            selfName = selfName,
            glassIntensity = glassIntensity,
            reducedTransparency = prefs.getBoolean(KEY_REDUCED_TRANSPARENCY, false),
            highContrast = prefs.getBoolean(KEY_HIGH_CONTRAST, false),
            dashboardLayout = DashboardLayout.fromName(prefs.getString(KEY_DASHBOARD_LAYOUT, null)),
            navigationStyle = NavigationStyle.fromName(prefs.getString(KEY_NAVIGATION_STYLE, null)),
            bottomNavigationRoutes = navRoutes,
            hideBalancesOnDashboard = prefs.getBoolean(KEY_HIDE_BALANCES, false),
            hideAmountsInRecents = prefs.getBoolean(KEY_HIDE_RECENTS, false),
            showDashboardCharts = prefs.getBoolean(KEY_DASHBOARD_CHARTS, true),
            showDashboardStatistics = prefs.getBoolean(KEY_DASHBOARD_STATS, true),
            showDashboardRecent = prefs.getBoolean(KEY_DASHBOARD_RECENT, true)
        )
    }

    fun setDisplay(value: DisplayOptions) {
        prefs.edit().putString("display_options", value.encode()).apply()
        _settings.value = _settings.value.copy(display = value)
    }

    fun setThemeMode(themeMode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, themeMode.name).apply()
        _settings.value = _settings.value.copy(themeMode = themeMode)
    }

    fun setCurrency(currency: CurrencyOption) {
        prefs.edit().putString(KEY_CURRENCY, currency.code).apply()
        _settings.value = _settings.value.copy(currency = currency)
    }

    fun setSelfName(name: String) {
        val cleaned = name.trim().ifBlank { "Me" }
        prefs.edit().putString(KEY_SELF_NAME, cleaned).apply()
        _settings.value = _settings.value.copy(selfName = cleaned)
    }

    fun setGlassIntensity(value: GlassIntensity) {
        prefs.edit().putString(KEY_GLASS, value.name).apply()
        _settings.value = _settings.value.copy(glassIntensity = value)
    }

    fun setReducedTransparency(value: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_TRANSPARENCY, value).apply()
        _settings.value = _settings.value.copy(reducedTransparency = value)
    }

    fun setHighContrast(value: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_CONTRAST, value).apply()
        _settings.value = _settings.value.copy(highContrast = value)
    }

    fun setDashboardLayout(value: DashboardLayout) {
        prefs.edit().putString(KEY_DASHBOARD_LAYOUT, value.name).apply()
        _settings.value = _settings.value.copy(dashboardLayout = value)
    }

    fun setNavigationStyle(value: NavigationStyle) {
        prefs.edit().putString(KEY_NAVIGATION_STYLE, value.name).apply()
        _settings.value = _settings.value.copy(navigationStyle = value)
    }

    fun setBottomNavigationRoutes(value: List<String>) {
        val cleaned = value.filter { it in configurableNavigationRoutes }.distinct().take(5)
            .ifEmpty { listOf("dashboard") }
        prefs.edit().putString(KEY_NAV_ROUTES, cleaned.joinToString("|")).apply()
        _settings.value = _settings.value.copy(bottomNavigationRoutes = cleaned)
    }

    fun setHideBalancesOnDashboard(value: Boolean) = updateBoolean(KEY_HIDE_BALANCES, value) { it.copy(hideBalancesOnDashboard = value) }
    fun setHideAmountsInRecents(value: Boolean) = updateBoolean(KEY_HIDE_RECENTS, value) { it.copy(hideAmountsInRecents = value) }
    fun setShowDashboardCharts(value: Boolean) = updateBoolean(KEY_DASHBOARD_CHARTS, value) { it.copy(showDashboardCharts = value) }
    fun setShowDashboardStatistics(value: Boolean) = updateBoolean(KEY_DASHBOARD_STATS, value) { it.copy(showDashboardStatistics = value) }
    fun setShowDashboardRecent(value: Boolean) = updateBoolean(KEY_DASHBOARD_RECENT, value) { it.copy(showDashboardRecent = value) }

    private inline fun updateBoolean(key: String, value: Boolean, transform: (UserSettings) -> UserSettings) {
        prefs.edit().putBoolean(key, value).apply()
        _settings.value = transform(_settings.value)
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        _settings.value = UserSettings()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_CURRENCY = "currency_code"
        private const val KEY_SELF_NAME = "self_name"
        private const val KEY_GLASS = "glass_intensity"
        private const val KEY_REDUCED_TRANSPARENCY = "reduced_transparency"
        private const val KEY_HIGH_CONTRAST = "high_contrast"
        private const val KEY_DASHBOARD_LAYOUT = "dashboard_layout"
        private const val KEY_NAVIGATION_STYLE = "navigation_style"
        private const val KEY_NAV_ROUTES = "bottom_navigation_routes"
        private const val KEY_HIDE_BALANCES = "hide_balances_on_dashboard"
        private const val KEY_HIDE_RECENTS = "hide_amounts_in_recents"
        private const val KEY_DASHBOARD_CHARTS = "show_dashboard_charts"
        private const val KEY_DASHBOARD_STATS = "show_dashboard_statistics"
        private const val KEY_DASHBOARD_RECENT = "show_dashboard_recent"
    }
}
