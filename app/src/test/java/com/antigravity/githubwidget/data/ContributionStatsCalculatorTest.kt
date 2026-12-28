package com.antigravity.githubwidget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ContributionStatsCalculatorTest {

    @Test
    fun calculatesStreakTodayBestDayAndTotal() {
        val today = LocalDate.of(2026, 12, 27)
        val days = listOf(
            ContributionDay(today.minusDays(6), 2, 1),
            ContributionDay(today.minusDays(5), 5, 2),
            ContributionDay(today.minusDays(4), 14, 4),
            ContributionDay(today.minusDays(3), 0, 0),
            ContributionDay(today.minusDays(2), 3, 1),
            ContributionDay(today.minusDays(1), 6, 2),
            ContributionDay(today, 4, 2)
        )

        val stats = ContributionStatsCalculator.calculate(days, today)

        assertEquals(34, stats.totalContributions)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(4, stats.todayCount)
        assertEquals(today.minusDays(4), stats.bestDayDate)
        assertEquals(14, stats.bestDayCount)
        assertEquals(6, stats.activeDays)
    }

    @Test
    fun preservesActiveStreakWhenTodayHasZeroCommitsSoFar() {
        val today = LocalDate.of(2026, 12, 27)
        val days = listOf(
            ContributionDay(today.minusDays(3), 0, 0),
            ContributionDay(today.minusDays(2), 2, 1),
            ContributionDay(today.minusDays(1), 8, 3),
            ContributionDay(today, 0, 0)
        )

        val stats = ContributionStatsCalculator.calculate(days, today)

        assertEquals(2, stats.currentStreak)
        assertEquals(0, stats.todayCount)
        assertEquals(8, stats.bestDayCount)
    }

    @Test
    fun buildsSundayAlignedWeekColumnsWithNullFutureSlots() {
        // 2026-12-23 is a Wednesday
        val today = LocalDate.of(2026, 12, 23)
        val columns = ContributionStatsCalculator.buildWeekColumns(emptyList(), weekCount = 12, today = today)

        assertEquals(12, columns.size)
        assertEquals(DayOfWeek.SUNDAY, columns.first().first()!!.date.dayOfWeek)
        // Last column should have Sun..Wed populated (indices 0..3) and Thu..Sat null (indices 4..6)
        val lastCol = columns.last()
        assertEquals(today, lastCol[3]?.date)
        assertNull(lastCol[4])
        assertNull(lastCol[5])
        assertNull(lastCol[6])
    }
}
