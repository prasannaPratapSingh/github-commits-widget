package com.antigravity.githubwidget.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.antigravity.githubwidget.data.ContributionDay
import com.antigravity.githubwidget.data.ContributionStatsCalculator
import com.antigravity.githubwidget.data.WidgetColorTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders an anti-aliased, high-DPI Android Bitmap of the GitHub contribution
 * heatmap with month headers, weekday labels, rounded tiles, and a highlight
 * ring on today's cell.
 */
object HeatmapBitmapRenderer {

    fun render(
        days: List<ContributionDay>,
        weekCount: Int,
        theme: WidgetColorTheme,
        isDark: Boolean,
        showMonthLabels: Boolean = true,
        showWeekdayLabels: Boolean = true,
        targetWidthPx: Int = 900,
        today: LocalDate = LocalDate.now()
    ): Bitmap {
        val columns = ContributionStatsCalculator.buildWeekColumns(days, weekCount, today)
        val numCols = columns.size.coerceAtLeast(1)
        val numRows = 7

        val palette = if (isDark) theme.darkLevels else theme.lightLevels
        val labelColor = if (isDark) 0xFF8B949E.toInt() else 0xFF57606A.toInt()
        val todayRingColor = if (isDark) 0xFFE6EDF3.toInt() else 0xFF24292F.toInt()
        val emptyBorderColor = if (isDark) 0x1AFFFFFF else 0x14000000

        val leftLabelWidth = if (showWeekdayLabels) (targetWidthPx * 0.048f) else 0f
        val topLabelHeight = if (showMonthLabels) (targetWidthPx * 0.046f) else 0f
        val horizontalPad = 4f
        val bottomPad = 4f

        val gridWidth = targetWidthPx - leftLabelWidth - horizontalPad * 2f
        val gapRatio = 0.22f
        val cellSize = gridWidth / (numCols + (numCols - 1) * gapRatio)
        val gap = cellSize * gapRatio
        val cornerRadius = cellSize * 0.24f

        val gridHeight = numRows * cellSize + (numRows - 1) * gap
        val totalHeightPx = max(1, (topLabelHeight + gridHeight + bottomPad).roundToInt())

        val bitmap = Bitmap.createBitmap(targetWidthPx, totalHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, cellSize * 0.06f)
            color = emptyBorderColor
        }
        val todayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, cellSize * 0.11f)
            color = todayRingColor
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor
            textSize = (cellSize * 0.72f).coerceIn(18f, 28f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val gridOriginX = horizontalPad + leftLabelWidth
        val gridOriginY = topLabelHeight

        // Month labels across top
        if (showMonthLabels) {
            var lastLabeledMonth = -1
            var lastLabelRightX = -1000f
            val labelY = topLabelHeight - textPaint.fontMetrics.descent - 4f

            for (colIdx in columns.indices) {
                val firstValidDay = columns[colIdx].firstOrNull { it != null } ?: continue
                val month = firstValidDay.date.monthValue
                if (month != lastLabeledMonth) {
                    val x = gridOriginX + colIdx * (cellSize + gap)
                    val label = firstValidDay.date.month.getDisplayName(TextStyle.SHORT, Locale.US)
                    val labelWidth = textPaint.measureText(label)
                    if (x >= lastLabelRightX + cellSize * 0.45f && x + labelWidth <= targetWidthPx) {
                        canvas.drawText(label, x, labelY, textPaint)
                        lastLabelRightX = x + labelWidth
                        lastLabeledMonth = month
                    }
                }
            }
        }

        // Weekday labels (Mon, Wed, Fri) on left
        if (showWeekdayLabels) {
            val weekdayPaint = Paint(textPaint).apply {
                textAlign = Paint.Align.LEFT
                textSize = (cellSize * 0.66f).coerceIn(16f, 24f)
            }
            val fm = weekdayPaint.fontMetrics
            val verticalOffset = (fm.descent - fm.ascent) / 2f - fm.descent
            val dayLabels = mapOf(1 to "M", 3 to "W", 5 to "F")
            for ((rowIdx, label) in dayLabels) {
                val centerY = gridOriginY + rowIdx * (cellSize + gap) + cellSize / 2f
                canvas.drawText(label, horizontalPad, centerY + verticalOffset, weekdayPaint)
            }
        }

        // Contribution grid cells
        val rect = RectF()
        for (colIdx in columns.indices) {
            val col = columns[colIdx]
            val x = gridOriginX + colIdx * (cellSize + gap)
            for (rowIdx in 0 until numRows) {
                val day = col[rowIdx] ?: continue
                val y = gridOriginY + rowIdx * (cellSize + gap)
                rect.set(x, y, x + cellSize, y + cellSize)

                val levelIdx = day.level.coerceIn(0, 4)
                cellPaint.color = palette[levelIdx]
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, cellPaint)

                if (levelIdx == 0) {
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
                }

                if (day.date == today) {
                    val inset = todayPaint.strokeWidth / 2f
                    rect.inset(inset, inset)
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, todayPaint)
                }
            }
        }

        return bitmap
    }
}
