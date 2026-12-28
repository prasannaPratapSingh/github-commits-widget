package com.antigravity.githubwidget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.antigravity.githubwidget.data.GitHubRepository

/**
 * Triggered when the user taps the Refresh button on the home screen widget.
 */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val repo = GitHubRepository(context)
        val config = repo.loadConfig()
        if (config.username.isNotBlank()) {
            repo.fetchAndCache(config.username)
        }
        GitHubCommitsWidget().updateAll(context)
    }
}
