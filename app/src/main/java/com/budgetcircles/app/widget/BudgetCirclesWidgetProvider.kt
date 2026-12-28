package com.budgetcircles.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.widget.RemoteViews
import com.budgetcircles.app.MainActivity
import com.budgetcircles.app.R
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.RingSummary
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCirclesStoreData
import com.budgetcircles.app.model.Timeframe
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight 2x2 Concentric Circles home-screen widget tailored for the Galaxy Z Fold 8
 * cover screen. Displays live multi-colored Week & Month rings with Today pace ticks, and
 * launches straight into the ATM keypad on tap.
 */
class BudgetCirclesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, BudgetCirclesWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val store = loadStoreSynchronously(context)
            val today = LocalDate.now()
            val zone = ZoneId.systemDefault()

            val budgetMetrics = BudgetMath.computeMetrics(
                categories = store.categories,
                transactions = store.transactions,
                mode = AppMode.BUDGET,
                today = today,
                zoneId = zone,
                weekResetDayOfWeek = store.weekResetDayOfWeek
            )
            val outerRing = BudgetMath.buildRingSummary(
                metrics = budgetMetrics,
                timeframe = Timeframe.WEEK,
                mode = AppMode.BUDGET,
                today = today,
                weekResetDayOfWeek = store.weekResetDayOfWeek,
                excludeFixedBills = true
            )
            val innerRing = BudgetMath.buildRingSummary(
                metrics = budgetMetrics,
                timeframe = Timeframe.MONTH,
                mode = AppMode.BUDGET,
                today = today,
                weekResetDayOfWeek = store.weekResetDayOfWeek,
                excludeFixedBills = false
            )

            val bitmap = renderWidgetBitmap(outerRing, innerRing)
            val views = RemoteViews(context.packageName, R.layout.widget_budget_circles)
            views.setImageViewBitmap(R.id.widget_rings_image, bitmap)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_NUMPAD, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun loadStoreSynchronously(context: Context): BudgetCirclesStoreData {
            val file = File(context.filesDir, "budget_circles_data.json")
            if (!file.exists()) return BudgetCirclesStoreData()
            return runCatching {
                val text = file.readText()
                if (text.isBlank()) BudgetCirclesStoreData()
                else json.decodeFromString<BudgetCirclesStoreData>(text)
            }.getOrDefault(BudgetCirclesStoreData())
        }

        private fun renderWidgetBitmap(
            outerRing: RingSummary,
            innerRing: RingSummary
        ): Bitmap {
            val size = 384
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val pad = 8f
            val cardRect = RectF(pad, pad, size - pad, size - pad)

            // Deep blue card gradient background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, size.toFloat(),
                    intArrayOf(0xFF07162B.toInt(), 0xFF0E294D.toInt(), 0xFF081B36.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(cardRect, 56f, 56f, bgPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = 0x387DD3FC
            }
            canvas.drawRoundRect(cardRect, 56f, 56f, borderPaint)

            val cx = size / 2f
            val cy = size / 2f
            val outerStroke = 22f
            val innerStroke = 18f
            val ringGap = 14f
            val outerRadius = (size / 2f) - 34f
            val innerRadius = outerRadius - outerStroke / 2f - ringGap - innerStroke / 2f

            drawRing(canvas, cx, cy, outerRadius, outerStroke, outerRing)
            drawRing(canvas, cx, cy, innerRadius, innerStroke, innerRing)

            if (outerRing.totalTargetCents > 0L) {
                drawPaceTick(canvas, cx, cy, outerRadius, outerStroke, outerRing.paceMarkerFraction)
            }
            if (innerRing.totalTargetCents > 0L) {
                drawPaceTick(canvas, cx, cy, innerRadius, innerStroke, innerRing.paceMarkerFraction)
            }

            // Center readout
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB8E2E8F0.toInt()
                textSize = 20f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (outerRing.totalCurrentCents < 0L) 0xFFFB7185.toInt() else Color.WHITE
                textSize = 44f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x99CBD5E1.toInt()
                textSize = 20f
                textAlign = Paint.Align.CENTER
            }

            canvas.drawText("WEEK LEFT", cx, cy - 30f, labelPaint)
            val mainText = BudgetMath.formatWholeOrExactCents(outerRing.totalCurrentCents)
            if (mainText.length >= 8) amountPaint.textSize = 34f
            canvas.drawText(mainText, cx, cy + 16f, amountPaint)
            canvas.drawText("Tap to log", cx, cy + 48f, subPaint)

            return bmp
        }

        private fun drawRing(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            radius: Float,
            strokeWidth: Float,
            ring: RingSummary
        ) {
            val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = 0x24FFFFFF
            }
            canvas.drawArc(oval, 0f, 360f, false, trackPaint)

            val active = ring.segments.filter { it.sweepFraction > 0.001f }
            if (active.isEmpty()) return

            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.BUTT
            }
            val gapDeg = if (active.size > 1) 2.5f else 0f
            var currentAngle = -90f
            for (seg in active) {
                val rawSweep = seg.sweepFraction * 360f
                if (rawSweep > 0.5f) {
                    val gap = if (rawSweep > gapDeg * 2.2f) gapDeg else 0f
                    segPaint.color = seg.colorArgb.toInt()
                    canvas.drawArc(oval, currentAngle + gap / 2f, (rawSweep - gap).coerceAtLeast(1f), false, segPaint)
                }
                currentAngle += rawSweep
            }
        }

        private fun drawPaceTick(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            radius: Float,
            strokeWidth: Float,
            fraction: Float
        ) {
            val rad = Math.toRadians(-90.0 + fraction.coerceIn(0f, 1f) * 360.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val overhang = strokeWidth * 0.24f
            val r1 = radius - strokeWidth / 2f - overhang
            val r2 = radius + strokeWidth / 2f + overhang
            val x1 = cx + r1 * cosA
            val y1 = cy + r1 * sinA
            val x2 = cx + r2 * cosA
            val y2 = cy + r2 * sinA

            val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x88000000.toInt()
                this.strokeWidth = 7f
                strokeCap = Paint.Cap.ROUND
            }
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                this.strokeWidth = 3.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(x1, y1, x2, y2, darkPaint)
            canvas.drawLine(x1, y1, x2, y2, whitePaint)
        }
    }
}
