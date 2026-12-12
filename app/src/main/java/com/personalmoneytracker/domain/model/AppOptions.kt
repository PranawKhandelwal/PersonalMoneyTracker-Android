package com.personalmoneytracker.domain.model

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val displayName: String,
    val useIndianGrouping: Boolean
) {
    INR("INR", "₹", "Indian Rupee (₹)", true),
    USD("USD", "$", "US Dollar ($)", false),
    EUR("EUR", "€", "Euro (€)", false),
    GBP("GBP", "£", "British Pound (£)", false);

    companion object {
        fun fromCode(code: String?): CurrencyOption {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: INR
        }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String?): ThemeMode {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class DashboardLayout(val label: String) {
    APPLE_FINANCE("Apple Finance"),
    PROFESSIONAL("Professional"),
    MINIMAL("Minimal"),
    ANALYTICAL("Analytical"),
    PERSONAL_LEDGER("Personal ledger"),
    LIQUID_GLASS("Liquid Glass");

    companion object {
        fun fromName(value: String?): DashboardLayout = entries.firstOrNull { it.name == value } ?: APPLE_FINANCE
    }
}

enum class NavigationStyle(val label: String) {
    BOTTOM("Bottom"),
    FLOATING("Floating"),
    RAIL("Side rail"),
    DRAWER("Drawer");

    companion object {
        fun fromName(value: String?): NavigationStyle = entries.firstOrNull { it.name == value } ?: FLOATING
    }
}
