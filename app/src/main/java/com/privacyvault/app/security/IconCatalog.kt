package com.privacyvault.app.security

import androidx.annotation.DrawableRes
import com.privacyvault.app.R

/**
 * mode 0 = normal, 1 = calculator, 2 = hidden (no icon), 3..7 = other disguises.
 * Each icon is a launcher "activity-alias" declared in the manifest; only one is enabled at a time.
 */
data class IconOption(
    val mode: Int,
    val label: String,
    val aliasName: String?,
    @DrawableRes val foreground: Int,
    val background: Long,
    val background2: Long,
    val subtitle: String
)

object IconCatalog {
    val options: List<IconOption> = listOf(
        IconOption(0, "Lockr", "VaultAlias", R.drawable.ic_vault_fg, 0xFF2563EB, 0xFF6D28D9, "Default"),
        IconOption(1, "Calculator", "CalculatorAlias", R.drawable.ic_calc_fg, 0xFF546E7A, 0xFF1C2A31, "Looks like a calculator"),
        IconOption(3, "Notes", "NotesAlias", R.drawable.ic_notes_fg, 0xFFFFCA28, 0xFFFB8C00, "Looks like a notes app"),
        IconOption(4, "Clock", "ClockAlias", R.drawable.ic_clock_fg, 0xFF1DE9B6, 0xFF00796B, "Looks like a clock app"),
        IconOption(5, "Weather", "WeatherAlias", R.drawable.ic_weather_fg, 0xFF4FC3F7, 0xFF0277BD, "Looks like a weather app"),
        IconOption(6, "Compass", "CompassAlias", R.drawable.ic_compass_fg, 0xFFAB47BC, 0xFF4A148C, "Looks like a compass"),
        IconOption(7, "Files", "FilesAlias", R.drawable.ic_files_fg, 0xFF81C784, 0xFF2E7D32, "Looks like a file manager"),
        IconOption(2, "Hidden", null, 0, 0xFF607D8B, 0xFF263238, "No icon · open with *#*#7777#*#*")
    )

    val aliasNames: List<String> = options.mapNotNull { it.aliasName }

    fun byMode(mode: Int): IconOption = options.firstOrNull { it.mode == mode } ?: options.first()
}
