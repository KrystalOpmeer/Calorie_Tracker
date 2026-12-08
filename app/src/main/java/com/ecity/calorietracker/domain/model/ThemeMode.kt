package com.ecity.calorietracker.domain.model

/** Appearance setting: follow the system, or force light or dark. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    /** Resolves to dark/light given whether the system is currently dark. */
    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemIsDark
        LIGHT -> false
        DARK -> true
    }
}
