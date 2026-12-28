package com.antigravity.githubwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import com.antigravity.githubwidget.data.ContributionSnapshot
import com.antigravity.githubwidget.data.ContributionStatsCalculator
import com.antigravity.githubwidget.data.GitHubRepository
import com.antigravity.githubwidget.data.WidgetAppearance
import com.antigravity.githubwidget.data.WidgetColorTheme
import com.antigravity.githubwidget.data.WidgetConfig
import com.antigravity.githubwidget.widget.GitHubCommitsWidget
import com.antigravity.githubwidget.widget.GitHubCommitsWidgetReceiver
import com.antigravity.githubwidget.widget.HeatmapBitmapRenderer
import com.antigravity.githubwidget.worker.RefreshWidgetWorker
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dual-purpose launcher & Android AppWidget configuration activity.
 * Lets the user set their GitHub username, preview the live widget in real time,
 * customize theme & week span, and pin the widget directly to their home screen.
 */
class MainActivity : ComponentActivity() {

    private var configuringWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configuringWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED)
        }

        val repo = GitHubRepository(this)

        setContent {
            val systemDark = isSystemInDarkTheme()
            MaterialTheme(
                colorScheme = if (systemDark) darkColorScheme() else lightColorScheme()
            ) {
                WidgetConfigScreen(
                    repo = repo,
                    isWidgetConfigureFlow = configuringWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                    onFinishConfigure = {
                        val resultIntent = Intent().putExtra(
                            AppWidgetManager.EXTRA_APPWIDGET_ID,
                            configuringWidgetId
                        )
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    repo: GitHubRepository,
    isWidgetConfigureFlow: Boolean,
    onFinishConfigure: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()

    val initialConfig = remember { repo.loadConfig() }
    var username by remember { mutableStateOf(initialConfig.username) }
    var selectedTheme by remember { mutableStateOf(initialConfig.theme) }
    var selectedAppearance by remember { mutableStateOf(initialConfig.appearance) }
    var weeksToShow by remember { mutableIntStateOf(initialConfig.weeksToShow) }

    var snapshot by remember { mutableStateOf(repo.loadCachedSnapshot()) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val previewIsDark = when (selectedAppearance) {
        WidgetAppearance.DARK -> true
        WidgetAppearance.LIGHT -> false
        WidgetAppearance.SYSTEM -> systemDark
    }

    val previewSnapshot = snapshot ?: remember {
        ContributionStatsCalculator.generateSampleSnapshot(
            username = username.ifBlank { "octocat" }
        )
    }

    fun persistAndSync(fetchRemote: Boolean) {
        val cleanUser = username.trim().removePrefix("@")
        val updatedConfig = WidgetConfig(
            username = cleanUser,
            theme = selectedTheme,
            appearance = selectedAppearance,
            weeksToShow = weeksToShow
        )
        repo.saveConfig(updatedConfig)
        RefreshWidgetWorker.schedulePeriodicSync(context)

        scope.launch {
            if (fetchRemote && cleanUser.isNotBlank()) {
                isLoading = true
                statusMessage = null
                isError = false
                val result = repo.fetchAndCache(cleanUser)
                isLoading = false
                result.onSuccess { fetched ->
                    snapshot = fetched
                    statusMessage = "Loaded ${fetched.stats.totalContributions} public contributions for @$cleanUser"
                    isError = false
                    GitHubCommitsWidget().updateAll(context)
                    if (isWidgetConfigureFlow) {
                        onFinishConfigure()
                    }
                }.onFailure { err ->
                    statusMessage = err.message ?: "Could not load GitHub contributions"
                    isError = true
                }
            } else {
                GitHubCommitsWidget().updateAll(context)
                if (isWidgetConfigureFlow && cleanUser.isNotBlank()) {
                    onFinishConfigure()
                }
            }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GitHub Commits Widget",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Public contribution heatmap, streak, today's commits, and top day right on your Android home screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live widget preview card
            LiveWidgetPreviewCard(
                username = username.trim().removePrefix("@").ifBlank { "octocat (preview)" },
                snapshot = previewSnapshot,
                theme = selectedTheme,
                isDark = previewIsDark,
                weeksToShow = weeksToShow
            )

            // GitHub Username Input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "GitHub Username",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("e.g. torvalds") },
                    prefix = { Text("@") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { persistAndSync(fetchRemote = true) })
                )

                Button(
                    onClick = { persistAndSync(fetchRemote = true) },
                    enabled = !isLoading && username.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fetching GitHub Graph...")
                    } else {
                        Icon(
                            imageVector = if (isWidgetConfigureFlow) Icons.Rounded.Check else Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isWidgetConfigureFlow) "Save & Apply to Widget" else "Fetch & Update Widget")
                    }
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Color Palette Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Heatmap Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetColorTheme.entries.forEach { theme ->
                        val isSelected = theme == selectedTheme
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = if (isSelected) 4.dp else 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(theme.accentDark) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedTheme = theme
                                    persistAndSync(fetchRemote = false)
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    val palette = if (previewIsDark) theme.darkLevels else theme.lightLevels
                                    for (lvl in 1..4) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(palette[lvl]))
                                        )
                                    }
                                }
                                Text(
                                    text = theme.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Appearance & Weeks Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetAppearance.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedAppearance == mode,
                                onClick = {
                                    selectedAppearance = mode
                                    persistAndSync(fetchRemote = false)
                                },
                                label = { Text(mode.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "History Window",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(16, 20, 26).forEach { w ->
                        FilterChip(
                            selected = weeksToShow == w,
                            onClick = {
                                weeksToShow = w
                                persistAndSync(fetchRemote = false)
                            },
                            label = { Text("$w weeks") }
                        )
                    }
                }
            }

            // One-tap Pin Widget button (outside configure flow)
            if (!isWidgetConfigureFlow) {
                OutlinedButton(
                    onClick = {
                        val appWidgetManager = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, GitHubCommitsWidgetReceiver::class.java)
                        if (appWidgetManager.isRequestPinAppWidgetSupported) {
                            appWidgetManager.requestPinAppWidget(provider, null, null)
                        } else {
                            Toast.makeText(
                                context,
                                "Long-press your home screen -> Widgets -> GitHub Commits",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pin Widget to Home Screen")
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetPreviewCard(
    username: String,
    snapshot: ContributionSnapshot,
    theme: WidgetColorTheme,
    isDark: Boolean,
    weeksToShow: Int
) {
    val bgColor = if (isDark) Color(0xFF0D1117) else Color(0xFFFFFFFF)
    val cardColor = if (isDark) Color(0xFF161B22) else Color(0xFFF6F8FA)
    val borderColor = if (isDark) Color(0xFF30363D) else Color(0xFFD0D7DE)
    val primaryText = if (isDark) Color(0xFFE6EDF3) else Color(0xFF1F2328)
    val secondaryText = if (isDark) Color(0xFF8B949E) else Color(0xFF656D76)
    val accentColor = Color(if (isDark) theme.accentDark else theme.accentLight)

    val bitmap = remember(snapshot, theme, isDark, weeksToShow) {
        HeatmapBitmapRenderer.render(
            days = snapshot.days,
            weekCount = weeksToShow,
            theme = theme,
            isDark = isDark,
            showMonthLabels = true,
            showWeekdayLabels = true
        )
    }

    val stats = snapshot.stats
    val bestDateLabel = stats.bestDayDate?.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) ?: "—"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "@$username",
                color = primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "4x3 preview",
                color = secondaryText,
                fontSize = 11.sp
            )
        }

        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Contribution heatmap preview",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PreviewStatTile("Streak", "${stats.currentStreak}d", "Best ${stats.longestStreak}d", accentColor, secondaryText, cardColor, Modifier.weight(1f))
            PreviewStatTile("Today", "${stats.todayCount}", "commits", primaryText, secondaryText, cardColor, Modifier.weight(1f))
            PreviewStatTile("Top Day", "${stats.bestDayCount}", bestDateLabel, primaryText, secondaryText, cardColor, Modifier.weight(1f))
            PreviewStatTile("Year", "${stats.totalContributions}", "${stats.activeDays}d active", primaryText, secondaryText, cardColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PreviewStatTile(
    label: String,
    value: String,
    sublabel: String,
    valueColor: Color,
    labelColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = labelColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Text(text = value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(text = sublabel, color = labelColor, fontSize = 10.sp)
    }
}
