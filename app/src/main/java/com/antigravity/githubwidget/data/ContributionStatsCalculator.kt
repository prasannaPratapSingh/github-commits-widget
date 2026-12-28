package com.antigravity.githubwidget.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Pure Kotlin calculator for contribution stats (total, current streak,
 * longest streak, today's commits, most active day) and Sunday-Saturday
 * week column slicing for heatmap rendering.
 */
object ContributionStatsCalculator {

    fun calculate(
        days: List<ContributionDay>,
        today: LocalDate = LocalDate.now()
    ): ContributionStats {
        if (days.isEmpty()) {
            return ContributionStats(
                totalContributions = 0,
                currentStreak = 0,
                longestStreak = 0,
                todayCount = 0,
                bestDayDate = null,
                bestDayCount = 0,
                activeDays = 0
            )
        }

        val sorted = days.sortedBy { it.date }
        val countByDate = sorted.associateBy({ it.date }, { it.count })

        var total = 0
        var activeDays = 0
        var bestDay: ContributionDay? = null

        for (day in sorted) {
            total += day.count
            if (day.count > 0) {
                activeDays++
            }
            if (bestDay == null || day.count > bestDay.count ||
                (day.count == bestDay.count && day.date.isAfter(bestDay.date))
            ) {
                bestDay = day
            }
        }

        val todayCount = countByDate[today] ?: 0

        // Current streak: if user has committed today, count backwards from today;
        // otherwise count backwards from yesterday so an ongoing streak stays alive
        // throughout the day until midnight.
        var currentStreak = 0
        var cursor = if (todayCount > 0) today else today.minusDays(1)
        while ((countByDate[cursor] ?: 0) > 0) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        // Longest streak across the full fetched window
        var longestStreak = 0
        var runningStreak = 0
        var prevDate: LocalDate? = null
        for (day in sorted) {
            if (day.count > 0) {
                runningStreak = if (prevDate != null && prevDate.plusDays(1) == day.date) {
                    runningStreak + 1
                } else {
                    1
                }
                if (runningStreak > longestStreak) {
                    longestStreak = runningStreak
                }
            } else {
                runningStreak = 0
            }
            prevDate = day.date
        }

        val effectiveBest = bestDay?.takeIf { it.count > 0 }

        return ContributionStats(
            totalContributions = total,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            todayCount = todayCount,
            bestDayDate = effectiveBest?.date,
            bestDayCount = effectiveBest?.count ?: 0,
            activeDays = activeDays
        )
    }

    /**
     * Organizes the most recent [weekCount] weeks into columns of 7 slots
     * (Sunday index 0 .. Saturday index 6). Future days after [today] in the
     * last column are `null`.
     */
    fun buildWeekColumns(
        days: List<ContributionDay>,
        weekCount: Int,
        today: LocalDate = LocalDate.now()
    ): List<List<ContributionDay?>> {
        val safeWeeks = weekCount.coerceIn(8, 52)
        val byDate = days.associateBy { it.date }

        val latestDate = days.maxOfOrNull { it.date }?.let { maxDay ->
            if (maxDay.isBefore(today)) today else maxDay
        } ?: today

        val currentWeekSunday = latestDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val firstSunday = currentWeekSunday.minusWeeks((safeWeeks - 1).toLong())

        return List(safeWeeks) { weekIndex ->
            val weekStart = firstSunday.plusWeeks(weekIndex.toLong())
            List(7) { dayOffset ->
                val date = weekStart.plusDays(dayOffset.toLong())
                if (date.isAfter(latestDate)) {
                    null
                } else {
                    byDate[date] ?: ContributionDay(date = date, count = 0, level = 0)
                }
            }
        }
    }

    /**
     * Generates realistic sample data for first-run preview before the user enters a username.
     */
    fun generateSampleSnapshot(
        username: String = "octocat",
        today: LocalDate = LocalDate.now()
    ): ContributionSnapshot {
        val days = mutableListOf<ContributionDay>()
        val start = today.minusDays(364)
        var cursor = start
        var idx = 0
        while (!cursor.isAfter(today)) {
            val wave = ((idx * 17 + cursor.dayOfWeek.value * 7 + cursor.monthValue * 13) % 19)
            val isRecentStreak = !cursor.isBefore(today.minusDays(6))
            val count = when {
                cursor == today -> 4
                isRecentStreak -> (wave % 6) + 2
                cursor == today.minusDays(23) -> 18
                wave < 6 -> 0
                wave < 11 -> (wave - 5)
                wave < 15 -> (wave - 6)
                else -> (wave - 4)
            }
            val level = when {
                count == 0 -> 0
                count <= 3 -> 1
                count <= 7 -> 2
                count <= 12 -> 3
                else -> 4
            }
            days += ContributionDay(date = cursor, count = count, level = level)
            cursor = cursor.plusDays(1)
            idx++
        }
        return ContributionSnapshot(
            username = username,
            days = days,
            stats = calculate(days, today),
            fetchedAtEpochMillis = System.currentTimeMillis()
        )
    }
}
