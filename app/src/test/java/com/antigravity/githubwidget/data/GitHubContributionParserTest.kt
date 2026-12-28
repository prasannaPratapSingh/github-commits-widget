package com.antigravity.githubwidget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GitHubContributionParserTest {

    @Test
    fun parsesContributionCellsAndTooltipsAccurately() {
        val sampleHtml = """
            <table>
              <tbody>
                <tr>
                  <td tabindex="0" data-ix="0" data-date="2026-12-25" id="contribution-day-component-0-0" data-level="0" class="ContributionCalendar-day"></td>
                  <tool-tip for="contribution-day-component-0-0">No contributions on December 25th.</tool-tip>
                  <td tabindex="0" data-ix="1" data-date="2026-12-26" id="contribution-day-component-0-1" data-level="1" class="ContributionCalendar-day"></td>
                  <tool-tip for="contribution-day-component-0-1">1 contribution on December 26th.</tool-tip>
                  <td tabindex="0" data-ix="2" data-date="2026-12-27" id="contribution-day-component-0-2" data-level="4" class="ContributionCalendar-day"></td>
                  <tool-tip for="contribution-day-component-0-2">26 contributions on December 27th.</tool-tip>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val days = GitHubContributionParser.parse(sampleHtml)

        assertEquals(3, days.size)
        assertEquals(ContributionDay(LocalDate.of(2026, 12, 25), 0, 0), days[0])
        assertEquals(ContributionDay(LocalDate.of(2026, 12, 26), 1, 1), days[1])
        assertEquals(ContributionDay(LocalDate.of(2026, 12, 27), 26, 4), days[2])
    }

    @Test
    fun sortsUnorderedDatesAndHandlesEmptyInput() {
        assertTrue(GitHubContributionParser.parse("").isEmpty())

        val html = """
            <td data-date="2026-03-02" id="c2" data-level="2" class="ContributionCalendar-day"></td>
            <tool-tip for="c2">1,024 contributions on March 2nd.</tool-tip>
            <td data-date="2026-03-01" id="c1" data-level="1" class="ContributionCalendar-day"></td>
            <tool-tip for="c1">3 contributions on March 1st.</tool-tip>
        """.trimIndent()

        val days = GitHubContributionParser.parse(html)
        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 3, 1), days[0].date)
        assertEquals(3, days[0].count)
        assertEquals(LocalDate.of(2026, 3, 2), days[1].date)
        assertEquals(1024, days[1].count)
    }
}
