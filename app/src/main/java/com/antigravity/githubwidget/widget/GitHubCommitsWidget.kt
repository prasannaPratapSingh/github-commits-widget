package com.antigravity.githubwidget.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.antigravity.githubwidget.MainActivity
import com.antigravity.githubwidget.R
import com.antigravity.githubwidget.data.ContributionSnapshot
import com.antigravity.githubwidget.data.ContributionStatsCalculator
import com.antigravity.githubwidget.data.GitHubRepository
import com.antigravity.githubwidget.data.WidgetAppearance
import com.antigravity.githubwidget.data.WidgetConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class GitHubCommitsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, DETAILED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = GitHubRepository(context)
        val config = repo.loadConfig()
        val cached = repo.loadCachedSnapshot()
        val lastError = repo.loadLastError()

        provideContent {
            val isDark = resolveIsDark(LocalContext.current, config.appearance)
            val size = LocalSize.current
            val isDetailed = size.height >= DETAILED_SIZE.height

            GitHubWidgetSurface(
                config = config,
                snapshot = cached,
                lastError = lastError,
                isDark = isDark,
                isDetailed = isDetailed
            )
        }
    }

    private fun resolveIsDark(context: Context, appearance: WidgetAppearance): Boolean =
        when (appearance) {
            WidgetAppearance.DARK -> true
            WidgetAppearance.LIGHT -> false
            WidgetAppearance.SYSTEM -> {
                val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                mask == Configuration.UI_MODE_NIGHT_YES
            }
        }

    companion object {
        val COMPACT_SIZE = DpSize(250.dp, 110.dp)
        val DETAILED_SIZE = DpSize(300.dp, 180.dp)
    }
}

@Composable
private fun GitHubWidgetSurface(
    config: WidgetConfig,
    snapshot: ContributionSnapshot?,
    lastError: String?,
    isDark: Boolean,
    isDetailed: Boolean
) {
    val bgColor = if (isDark) Color(0xFF0D1117) else Color(0xFFFFFFFF)
    val cardColor = if (isDark) Color(0xFF161B22) else Color(0xFFF6F8FA)
    val primaryText = if (isDark) Color(0xFFE6EDF3) else Color(0xFF1F2328)
    val secondaryText = if (isDark) Color(0xFF8B949E) else Color(0xFF656D76)
    val accentColor = Color(if (isDark) config.theme.accentDark else config.theme.accentLight)
    val errorColor = if (isDark) Color(0xFFF85149) else Color(0xFFCF222E)

    val effectiveSnapshot = snapshot ?: if (config.username.isBlank()) {
        ContributionStatsCalculator.generateSampleSnapshot(username = "setup-required")
    } else {
        null
    }

    val isUnconfigured = config.username.isBlank()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(20.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        // Header row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .background(accentColor)
                    .cornerRadius(4.dp)
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = if (isUnconfigured) "Tap to connect GitHub" else "@${config.username}",
                style = TextStyle(
                    color = ColorProvider(primaryText),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            if (effectiveSnapshot != null && !isUnconfigured) {
                Text(
                    text = formatSyncTime(effectiveSnapshot.fetchedAtEpochMillis),
                    style = TextStyle(
                        color = ColorProvider(secondaryText),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
            }
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(cardColor)
                    .cornerRadius(13.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Refresh commits",
                    colorFilter = ColorFilter.tint(ColorProvider(secondaryText)),
                    modifier = GlanceModifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (effectiveSnapshot == null) {
            // Error or initial loading state
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(cardColor)
                    .cornerRadius(12.dp)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = lastError ?: "Fetching @${config.username} commits...",
                        style = TextStyle(
                            color = ColorProvider(if (lastError != null) errorColor else secondaryText),
                            fontSize = 11.sp
                        ),
                        maxLines = 2
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = "Tap refresh to retry",
                        style = TextStyle(
                            color = ColorProvider(accentColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        } else {
            val bitmap = HeatmapBitmapRenderer.render(
                days = effectiveSnapshot.days,
                weekCount = if (isDetailed) config.weeksToShow else config.weeksToShow.coerceAtMost(20),
                theme = config.theme,
                isDark = isDark,
                showMonthLabels = isDetailed,
                showWeekdayLabels = isDetailed
            )

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = "GitHub contributions graph",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.fillMaxSize()
                )
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            // Detailed metrics row: Streak, Today, Best Day, Total
            val stats = effectiveSnapshot.stats
            val bestDaySub = stats.bestDayDate?.let { formatShortDate(it) } ?: "—"
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatChip(
                    label = "Streak",
                    value = "${stats.currentStreak}d",
                    sublabel = if (isDetailed) "Best ${stats.longestStreak}d" else null,
                    valueColor = accentColor,
                    labelColor = secondaryText,
                    bgColor = cardColor,
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                StatChip(
                    label = "Today",
                    value = "${stats.todayCount}",
                    sublabel = if (isDetailed) "commits" else null,
                    valueColor = primaryText,
                    labelColor = secondaryText,
                    bgColor = cardColor,
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                StatChip(
                    label = "Top Day",
                    value = "${stats.bestDayCount}",
                    sublabel = if (isDetailed) bestDaySub else null,
                    valueColor = primaryText,
                    labelColor = secondaryText,
                    bgColor = cardColor,
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                StatChip(
                    label = "Year",
                    value = formatCompactCount(stats.totalContributions),
                    sublabel = if (isDetailed) "${stats.activeDays}d active" else null,
                    valueColor = primaryText,
                    labelColor = secondaryText,
                    bgColor = cardColor,
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    sublabel: String?,
    valueColor: Color,
    labelColor: Color,
    bgColor: Color,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(bgColor)
            .cornerRadius(10.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(labelColor),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(
                color = ColorProvider(valueColor),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        if (sublabel != null) {
            Text(
                text = sublabel,
                style = TextStyle(
                    color = ColorProvider(labelColor),
                    fontSize = 9.sp
                ),
                maxLines = 1
            )
        }
    }
}

private fun formatShortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))

private fun formatCompactCount(count: Int): String = when {
    count >= 10_000 -> String.format(Locale.US, "%.0fk", count / 1000.0)
    count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1000.0)
    else -> count.toString()
}

private fun formatSyncTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val localTime = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
    return localTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
}
