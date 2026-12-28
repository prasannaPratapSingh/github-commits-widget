package com.antigravity.githubwidget.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.antigravity.githubwidget.worker.RefreshWidgetWorker

class GitHubCommitsWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = GitHubCommitsWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshWidgetWorker.schedulePeriodicSync(context)
        RefreshWidgetWorker.enqueueImmediateSync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        RefreshWidgetWorker.cancelSync(context)
    }
}
