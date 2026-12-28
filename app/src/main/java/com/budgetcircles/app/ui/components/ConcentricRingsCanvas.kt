package com.budgetcircles.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.domain.RingSegment
import com.budgetcircles.app.domain.RingSummary
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.Timeframe
import com.budgetcircles.app.ui.theme.BudgetPalette
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * High-performance multi-colored concentric budget/savings circles.
 *
 * Optimizations:
 * - Animated ring sweeps are read ONLY inside the Canvas draw phase (zero recomposition per frame).
 * - Center readout fades via GPU graphicsLayer using expandProgress() lambda (zero recomposition during swipe-up).
 * - Zero list allocations inside DrawScope.
 */
@Composable
fun ConcentricBudgetCircles(
    outerRing: RingSummary,
    innerRing: RingSummary,
    size: Dp,
    expandProgress: () -> Float,
    isMiniInteractive: Boolean,
    showTapKeypadHint: Boolean = true,
    onRingsTapped: () -> Unit,
    onCenterTapped: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val animatedOuterProgress: State<Float> = animateFloatAsState(
        targetValue = outerRing.totalSweepFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "outerProgress"
    )
    val animatedInnerProgress: State<Float> = animateFloatAsState(
        targetValue = innerRing.totalSweepFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "innerProgress"
    )

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(isMiniInteractive, onRingsTapped, onCenterTapped) {
                detectTapGestures { offset ->
                    if (isMiniInteractive) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCenterTapped()
                        return@detectTapGestures
                    }
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val dist = hypot(offset.x - cx, offset.y - cy)
                    val maxRadius = minOf(cx, cy)
                    if (dist < maxRadius * 0.56f) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCenterTapped()
                    } else if (dist <= maxRadius * 1.04f) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRingsTapped()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val exp = expandProgress()
            val canvasDim = minOf(this.size.width, this.size.height)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Slightly thicker relative stroke when scaled down to mini top-left so rings remain crisp
            val outerStroke = canvasDim * (0.072f + 0.036f * exp)
            val innerStroke = canvasDim * (0.062f + 0.032f * exp)
            val ringGap = canvasDim * (0.048f + 0.016f * exp)

            val outerRadius = (canvasDim / 2f) - outerStroke / 2f - 5f
            val innerRadius = outerRadius - outerStroke / 2f - ringGap - innerStroke / 2f

            val centerDiscAlpha = (1f - exp * 1.8f).coerceIn(0f, 1f) * 0.045f
            if (centerDiscAlpha > 0.002f) {
                drawCircle(
                    color = Color.White.copy(alpha = centerDiscAlpha),
                    radius = (innerRadius - innerStroke / 2f - 8f).coerceAtLeast(10f),
                    center = center
                )
            }

            val outerTarget = outerRing.totalSweepFraction
            val outerScale = if (outerTarget > 0.0001f) {
                (animatedOuterProgress.value / outerTarget).coerceIn(0f, 1.2f)
            } else 0f

            val innerTarget = innerRing.totalSweepFraction
            val innerScale = if (innerTarget > 0.0001f) {
                (animatedInnerProgress.value / innerTarget).coerceIn(0f, 1.2f)
            } else 0f

            drawSegmentedRing(
                center = center,
                radius = outerRadius,
                strokeWidth = outerStroke,
                segments = outerRing.segments,
                scaleFactor = outerScale,
                trackAlpha = 0.14f + 0.03f * exp,
                segmentGapDegrees = 2.2f + 1.2f * exp
            )

            drawSegmentedRing(
                center = center,
                radius = innerRadius,
                strokeWidth = innerStroke,
                segments = innerRing.segments,
                scaleFactor = innerScale,
                trackAlpha = 0.11f + 0.03f * exp,
                segmentGapDegrees = 2.6f + 1.2f * exp
            )

            // Crisp "Today" pace marker tick on both rings (fades out cleanly when shrunk to tiny top-left)
            val tickAlpha = (1f - exp * 2.0f).coerceIn(0f, 1f)
            if (tickAlpha > 0.02f) {
                if (outerRing.totalTargetCents > 0L) {
                    drawPaceMarkerTick(
                        center = center,
                        radius = outerRadius,
                        strokeWidth = outerStroke,
                        fraction = outerRing.paceMarkerFraction,
                        alpha = tickAlpha
                    )
                }
                if (innerRing.totalTargetCents > 0L) {
                    drawPaceMarkerTick(
                        center = center,
                        radius = innerRadius,
                        strokeWidth = innerStroke,
                        fraction = innerRing.paceMarkerFraction,
                        alpha = tickAlpha * 0.85f
                    )
                }
            }
        }

        CenterRingReadout(
            outerRing = outerRing,
            innerRing = innerRing,
            showTapKeypadHint = showTapKeypadHint,
            circleSize = size,
            modifier = Modifier.graphicsLayer {
                alpha = (1f - expandProgress() * 2.4f).coerceIn(0f, 1f)
            }
        )
    }
}

private fun DrawScope.drawSegmentedRing(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    segments: List<RingSegment>,
    scaleFactor: Float,
    trackAlpha: Float,
    segmentGapDegrees: Float
) {
    if (radius <= 0f) return
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)

    drawArc(
        color = Color.White.copy(alpha = trackAlpha),
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )

    if (segments.isEmpty() || scaleFactor <= 0.001f) return

    var activeCount = 0
    for (i in segments.indices) {
        if (segments[i].sweepFraction > 0.001f) activeCount++
    }
    if (activeCount == 0) return

    val multi = activeCount > 1
    val segStroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
    var currentAngle = -90f

    for (i in segments.indices) {
        val segment = segments[i]
        if (segment.sweepFraction <= 0.001f) continue
        val rawSweep = (segment.sweepFraction * 360f * scaleFactor).coerceAtLeast(0f)
        if (rawSweep > 0.4f) {
            val gap = if (multi && rawSweep > segmentGapDegrees * 2.2f) segmentGapDegrees else 0f
            val drawSweep = (rawSweep - gap).coerceAtLeast(0.8f)

            drawArc(
                color = Color(segment.colorArgb),
                startAngle = currentAngle + gap / 2f,
                sweepAngle = drawSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = segStroke
            )
        }
        currentAngle += rawSweep
    }
}

private fun DrawScope.drawPaceMarkerTick(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    fraction: Float,
    alpha: Float
) {
    val angleRad = Math.toRadians((-90.0 + fraction.coerceIn(0f, 1f) * 360.0))
    val cosA = cos(angleRad).toFloat()
    val sinA = sin(angleRad).toFloat()
    val overhang = strokeWidth * 0.22f
    val innerR = (radius - strokeWidth / 2f - overhang).coerceAtLeast(0f)
    val outerR = radius + strokeWidth / 2f + overhang
    val start = Offset(center.x + innerR * cosA, center.y + innerR * sinA)
    val end = Offset(center.x + outerR * cosA, center.y + outerR * sinA)

    drawLine(
        color = Color.Black.copy(alpha = 0.55f * alpha),
        start = start,
        end = end,
        strokeWidth = 6.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = 0.95f * alpha),
        start = start,
        end = end,
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

@Composable
private fun CenterRingReadout(
    outerRing: RingSummary,
    innerRing: RingSummary,
    showTapKeypadHint: Boolean,
    circleSize: Dp,
    modifier: Modifier = Modifier
) {
    val isCompact = circleSize < 225.dp
    val outerLabel = when (outerRing.mode) {
        AppMode.BUDGET -> if (outerRing.timeframe == Timeframe.WEEK) "WEEK LEFT" else "MONTH LEFT"
        AppMode.SAVINGS -> if (outerRing.timeframe == Timeframe.WEEK) "WEEK SAVED" else "MONTH SAVED"
    }
    val innerShortLabel = if (innerRing.timeframe == Timeframe.WEEK) "Wk" else "Mo"

    val mainAmountColor = when {
        outerRing.mode == AppMode.BUDGET && outerRing.totalCurrentCents < 0L -> BudgetPalette.SubtractCoral
        outerRing.mode == AppMode.SAVINGS && outerRing.totalTargetCents > 0L &&
            outerRing.totalCurrentCents >= outerRing.totalTargetCents -> BudgetPalette.AddEmerald
        else -> BudgetPalette.TextPrimary
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = if (isCompact) 24.dp else 34.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = outerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = BudgetPalette.TextSecondary,
                letterSpacing = 1.1.sp
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = "Tap rings to swap week and month",
                tint = BudgetPalette.TextMuted,
                modifier = Modifier.size(13.dp)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = BudgetMath.formatCents(outerRing.totalCurrentCents),
            fontSize = if (isCompact) 22.sp else 28.sp,
            fontWeight = FontWeight.Bold,
            color = mainAmountColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        if (outerRing.mode == AppMode.SAVINGS && outerRing.totalTargetCents > 0L) {
            Text(
                text = "of ${BudgetMath.formatWholeOrExactCents(outerRing.totalTargetCents)} goal",
                style = MaterialTheme.typography.labelMedium,
                color = BudgetPalette.TextSecondary,
                maxLines = 1
            )
        } else if (outerRing.mode == AppMode.BUDGET && outerRing.totalTargetCents > 0L) {
            Text(
                text = "of ${BudgetMath.formatWholeOrExactCents(outerRing.totalTargetCents)}",
                style = MaterialTheme.typography.labelMedium,
                color = BudgetPalette.TextMuted,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val innerSummaryText = if (innerRing.mode == AppMode.BUDGET) {
            "$innerShortLabel: ${BudgetMath.formatWholeOrExactCents(innerRing.totalCurrentCents)} left"
        } else {
            "$innerShortLabel: ${BudgetMath.formatWholeOrExactCents(innerRing.totalCurrentCents)} / ${BudgetMath.formatWholeOrExactCents(innerRing.totalTargetCents)}"
        }
        Text(
            text = innerSummaryText,
            style = MaterialTheme.typography.labelSmall,
            color = BudgetPalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (showTapKeypadHint && !isCompact) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dialpad,
                    contentDescription = null,
                    tint = BudgetPalette.TextMuted,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Tap for keypad",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = BudgetPalette.TextMuted
                )
            }
        }
    }
}
