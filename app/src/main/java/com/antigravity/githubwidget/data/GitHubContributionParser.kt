package com.antigravity.githubwidget.data

import java.time.LocalDate

/**
 * Parses the public GitHub contribution calendar HTML fragment returned by
 * `https://github.com/users/{username}/contributions`.
 *
 * Uses pure regex parsing with zero external dependencies so it runs cleanly on
 * Android and in JVM unit tests.
 */
object GitHubContributionParser {

    private val tdTagRegex = Regex(
        pattern = """<td\b[^>]*ContributionCalendar-day[^>]*>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val tooltipRegex = Regex(
        pattern = """<tool-tip\b[^>]*for="([^"]+)"[^>]*>(.*?)</tool-tip>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val dateAttrRegex = Regex("""data-date="(\d{4}-\d{2}-\d{2})"""")
    private val levelAttrRegex = Regex("""data-level="(\d+)"""")
    private val idAttrRegex = Regex("""\bid="([^"]+)"""")
    private val countTextRegex = Regex("""^(\d[\d,]*)\s+contribution""")

    fun parse(html: String): List<ContributionDay> {
        if (html.isBlank()) return emptyList()

        // Map component element id -> exact contribution count from <tool-tip>
        val countByElementId = HashMap<String, Int>(400)
        for (match in tooltipRegex.findAll(html)) {
            val targetId = match.groupValues[1]
            val text = match.groupValues[2].trim()
            val count = parseTooltipCount(text)
            if (count != null) {
                countByElementId[targetId] = count
            }
        }

        val byDate = LinkedHashMap<LocalDate, ContributionDay>(400)
        for (match in tdTagRegex.findAll(html)) {
            val tag = match.value
            val dateStr = dateAttrRegex.find(tag)?.groupValues?.get(1) ?: continue
            val level = levelAttrRegex.find(tag)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 4) ?: 0
            val elementId = idAttrRegex.find(tag)?.groupValues?.get(1)

            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: continue
            val count = when {
                elementId != null && countByElementId.containsKey(elementId) ->
                    countByElementId[elementId]!!
                else -> estimateCountFromLevel(level)
            }

            byDate[date] = ContributionDay(
                date = date,
                count = count,
                level = if (count == 0) 0 else level.coerceAtLeast(1)
            )
        }

        return byDate.values.sortedBy { it.date }
    }

    internal fun parseTooltipCount(rawText: String): Int? {
        val text = rawText.trim()
        if (text.startsWith("No contributions", ignoreCase = true)) {
            return 0
        }
        val numMatch = countTextRegex.find(text) ?: return null
        return numMatch.groupValues[1].replace(",", "").toIntOrNull()
    }

    private fun estimateCountFromLevel(level: Int): Int = when (level) {
        0 -> 0
        1 -> 1
        2 -> 4
        3 -> 8
        else -> 12
    }
}
