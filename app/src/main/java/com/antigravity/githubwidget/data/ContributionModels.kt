package com.antigravity.githubwidget.data

import java.time.LocalDate

/**
 * Single calendar day in a user's GitHub contribution graph.
 */
data class ContributionDay(
    val date: LocalDate,
    val count: Int,
    val level: Int // 0..4 intensity scale matching GitHub
)

/**
 * Aggregated metrics derived from the contribution calendar.
 */
data class ContributionStats(
    val totalContributions: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    val todayCount: Int,
    val bestDayDate: LocalDate?,
    val bestDayCount: Int,
    val activeDays: Int
)

/**
 * Complete fetched payload cached locally for instant widget rendering.
 */
data class ContributionSnapshot(
    val username: String,
    val days: List<ContributionDay>,
    val stats: ContributionStats,
    val fetchedAtEpochMillis: Long
)

/**
 * Selectable color themes for both dark and light Android home screens.
 */
enum class WidgetColorTheme(
    val id: String,
    val label: String,
    val darkLevels: IntArray,
    val lightLevels: IntArray,
    val accentDark: Int,
    val accentLight: Int
) {
    GITHUB_GREEN(
        id = "github_green",
        label = "GitHub Green",
        darkLevels = intArrayOf(
            0xFF161B22.toInt(),
            0xFF0E4429.toInt(),
            0xFF006D32.toInt(),
            0xFF26A641.toInt(),
            0xFF39D353.toInt()
        ),
        lightLevels = intArrayOf(
            0xFFEBEDF0.toInt(),
            0xFF9BE9A8.toInt(),
            0xFF40C463.toInt(),
            0xFF30A14E.toInt(),
            0xFF216E39.toInt()
        ),
        accentDark = 0xFF39D353.toInt(),
        accentLight = 0xFF216E39.toInt()
    ),
    OCEAN_BLUE(
        id = "ocean_blue",
        label = "Ocean Blue",
        darkLevels = intArrayOf(
            0xFF161B22.toInt(),
            0xFF0A3069.toInt(),
            0xFF0969DA.toInt(),
            0xFF2F81F7.toInt(),
            0xFF79C0FF.toInt()
        ),
        lightLevels = intArrayOf(
            0xFFEBEDF0.toInt(),
            0xFFB6E3FF.toInt(),
            0xFF54AEFF.toInt(),
            0xFF0969DA.toInt(),
            0xFF0550AE.toInt()
        ),
        accentDark = 0xFF58A6FF.toInt(),
        accentLight = 0xFF0969DA.toInt()
    ),
    ROYAL_PURPLE(
        id = "royal_purple",
        label = "Purple Glow",
        darkLevels = intArrayOf(
            0xFF161B22.toInt(),
            0xFF3B1F6E.toInt(),
            0xFF6E40C9.toInt(),
            0xFF8957E5.toInt(),
            0xFFD2A8FF.toInt()
        ),
        lightLevels = intArrayOf(
            0xFFEBEDF0.toInt(),
            0xFFECD8FF.toInt(),
            0xFFC297FF.toInt(),
            0xFF8250DF.toInt(),
            0xFF512A97.toInt()
        ),
        accentDark = 0xFFBC8CFF.toInt(),
        accentLight = 0xFF8250DF.toInt()
    ),
    AMBER_SUNSET(
        id = "amber_sunset",
        label = "Amber Glow",
        darkLevels = intArrayOf(
            0xFF161B22.toInt(),
            0xFF5A2E06.toInt(),
            0xFF9E4B0A.toInt(),
            0xFFD29922.toInt(),
            0xFFF2CC60.toInt()
        ),
        lightLevels = intArrayOf(
            0xFFEBEDF0.toInt(),
            0xFFFCE19C.toInt(),
            0xFFF6B44B.toInt(),
            0xFFD97706.toInt(),
            0xFF9A3412.toInt()
        ),
        accentDark = 0xFFF2CC60.toInt(),
        accentLight = 0xFFB45309.toInt()
    );

    companion object {
        fun fromId(id: String?): WidgetColorTheme =
            entries.firstOrNull { it.id == id } ?: GITHUB_GREEN
    }
}

enum class WidgetAppearance(val id: String, val label: String) {
    SYSTEM("system", "Auto"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromId(id: String?): WidgetAppearance =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class WidgetConfig(
    val username: String = "",
    val theme: WidgetColorTheme = WidgetColorTheme.GITHUB_GREEN,
    val appearance: WidgetAppearance = WidgetAppearance.SYSTEM,
    val weeksToShow: Int = 20
)
