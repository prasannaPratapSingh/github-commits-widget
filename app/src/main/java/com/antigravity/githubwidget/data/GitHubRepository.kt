package com.antigravity.githubwidget.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Fetches public GitHub contributions directly from GitHub's contributions
 * fragment endpoint (`https://github.com/users/{username}/contributions`) —
 * no OAuth or API token required.
 */
class GitHubRepository(context: Context) {

    private val prefs = WidgetPreferences(context)

    fun loadConfig(): WidgetConfig = prefs.loadConfig()

    fun saveConfig(config: WidgetConfig) = prefs.saveConfig(config)

    fun loadCachedSnapshot(): ContributionSnapshot? = prefs.loadSnapshot()

    fun loadLastError(): String? = prefs.loadLastError()

    suspend fun fetchAndCache(rawUsername: String): Result<ContributionSnapshot> =
        withContext(Dispatchers.IO) {
            val username = rawUsername.trim().removePrefix("@")
            if (username.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter a GitHub username"))
            }
            if (!USERNAME_REGEX.matches(username)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid GitHub username \"$username\"")
                )
            }

            runCatching {
                val encoded = URLEncoder.encode(username, Charsets.UTF_8.name())
                val url = URL("https://github.com/users/$encoded/contributions")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "GitHubCommitsWidget/1.0 (Android)")
                    setRequestProperty("Accept", "text/html")
                    setRequestProperty("X-Requested-With", "XMLHttpRequest")
                }

                try {
                    val code = conn.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        throw IOException("GitHub user \"$username\" not found")
                    }
                    if (code !in 200..299) {
                        throw IOException("GitHub returned HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val days = GitHubContributionParser.parse(body)
                    if (days.isEmpty()) {
                        throw IOException("Could not parse contribution graph for \"$username\"")
                    }

                    val snapshot = ContributionSnapshot(
                        username = username,
                        days = days,
                        stats = ContributionStatsCalculator.calculate(days),
                        fetchedAtEpochMillis = System.currentTimeMillis()
                    )
                    prefs.saveSnapshot(snapshot)
                    snapshot
                } finally {
                    conn.disconnect()
                }
            }.onFailure { err ->
                prefs.saveLastError(err.message ?: "Unable to refresh GitHub activity")
            }
        }

    companion object {
        // GitHub usernames: 1-39 alphanumeric characters or single hyphens, not starting/ending with hyphen
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9](?:[a-zA-Z0-9]|-(?=[a-zA-Z0-9])){0,38}$")
    }
}
