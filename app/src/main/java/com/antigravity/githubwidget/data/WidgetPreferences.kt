package com.antigravity.githubwidget.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Lightweight SharedPreferences store for widget configuration, cached
 * contribution snapshot, and last sync error message.
 */
class WidgetPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(): WidgetConfig = WidgetConfig(
        username = prefs.getString(KEY_USERNAME, "")?.trim().orEmpty(),
        theme = WidgetColorTheme.fromId(prefs.getString(KEY_THEME, WidgetColorTheme.GITHUB_GREEN.id)),
        appearance = WidgetAppearance.fromId(prefs.getString(KEY_APPEARANCE, WidgetAppearance.SYSTEM.id)),
        weeksToShow = prefs.getInt(KEY_WEEKS, 20).coerceIn(12, 26)
    )

    fun saveConfig(config: WidgetConfig) {
        prefs.edit()
            .putString(KEY_USERNAME, config.username.trim().removePrefix("@"))
            .putString(KEY_THEME, config.theme.id)
            .putString(KEY_APPEARANCE, config.appearance.id)
            .putInt(KEY_WEEKS, config.weeksToShow.coerceIn(12, 26))
            .apply()
    }

    fun saveSnapshot(snapshot: ContributionSnapshot) {
        val root = JSONObject().apply {
            put("username", snapshot.username)
            put("fetchedAt", snapshot.fetchedAtEpochMillis)
            val arr = JSONArray()
            for (day in snapshot.days) {
                arr.put(
                    JSONObject().apply {
                        put("d", day.date.toString())
                        put("c", day.count)
                        put("l", day.level)
                    }
                )
            }
            put("days", arr)
        }
        prefs.edit()
            .putString(KEY_SNAPSHOT_JSON, root.toString())
            .remove(KEY_LAST_ERROR)
            .apply()
    }

    fun loadSnapshot(): ContributionSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val username = root.getString("username")
            val fetchedAt = root.optLong("fetchedAt", 0L)
            val arr = root.getJSONArray("days")
            val days = ArrayList<ContributionDay>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                days += ContributionDay(
                    date = LocalDate.parse(obj.getString("d")),
                    count = obj.getInt("c"),
                    level = obj.getInt("l")
                )
            }
            ContributionSnapshot(
                username = username,
                days = days,
                stats = ContributionStatsCalculator.calculate(days),
                fetchedAtEpochMillis = fetchedAt
            )
        }.getOrNull()
    }

    fun saveLastError(message: String?) {
        val editor = prefs.edit()
        if (message.isNullOrBlank()) {
            editor.remove(KEY_LAST_ERROR)
        } else {
            editor.putString(KEY_LAST_ERROR, message)
        }
        editor.apply()
    }

    fun loadLastError(): String? = prefs.getString(KEY_LAST_ERROR, null)

    companion object {
        private const val PREFS_NAME = "github_commits_widget_prefs"
        private const val KEY_USERNAME = "username"
        private const val KEY_THEME = "theme"
        private const val KEY_APPEARANCE = "appearance"
        private const val KEY_WEEKS = "weeks_to_show"
        private const val KEY_SNAPSHOT_JSON = "snapshot_json"
        private const val KEY_LAST_ERROR = "last_error"
    }
}
