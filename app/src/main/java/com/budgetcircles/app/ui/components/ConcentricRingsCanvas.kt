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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.hypot

/**
 * Multi-colored concentric budget/savings circles.
 *
 * Interaction model matching the spec:
 * - Tapping on the concentric rings themselves swaps the outer and inner circle (Week <-> Month).
 * - Tapping inside the center of the circles opens the numpad (or focuses it on Fold inner screen).
 * - In miniMode (swiped-up top-left state), renders a crisp compact version without inner labels.
 */
@Composable
fun ConcentricBudgetCircles(
    outerRing: RingSummary,
    innerRing: RingSummary,
    size: Dp,
    miniMode: Boolean = false,
    showTapKeypadHint: Boolean = true,
    onRingsTapped: () -> Unit,
    onCenterTapped: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val animatedOuterProgress by animateFloatAsState(
        targetValue = outerRing.totalSweepFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "outerProgress"
    )
    val animatedInnerProgress by animateFloatAsState(
        targetValue = innerRing.totalSweepFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "innerProgress"
    )

    val outerScale = if (outerRing.totalSweepFraction > 0.0001f) {
        (animatedOuterProgress / outerRing.totalSweepFraction).coerceIn(0f, 1.2f)
    } else 0f

    val innerScale = if (innerRing.totalSweepFraction > 0.0001f) {
        (animatedInnerProgress / innerRing.totalSweepFraction).coerceIn(0f, 1.2f)
    } else 0f

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(miniMode, onRingsTapped, onCenterTapped) {
                detectTapGestures { offset ->
                    if (miniMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCenterTapped()
                        return@detectTapGestures
                    }
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val dist = hypot(offset.x - cx, offset.y - cy)
                    val maxRadius = minOf(cx, cy)
                    // Inner boundary: inside ~56% of radius is center (opens numpad);
                    // annulus between 56% and 100% is the concentric circles (swaps week <-> month).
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
            val canvasDim = minOf(this.size.width, this.size.height)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            val outerStroke = if (miniMode) canvasDim * 0.11f else canvasDim * 0.072f
            val innerStroke = if (miniMode) canvasDim * 0.095f else canvasDim * 0.062f
            val ringGap = if (miniMode) canvasDim * 0.065f else canvasDim * 0.048f

            val outerRadius = (canvasDim / 2f) - outerStroke / 2f - (if (miniMode) 2f else 6f)
            val innerRadius = outerRadius - outerStroke / 2f - ringGap - innerStroke / 2f

            // Subtle inner center disc to hint tappable area in full mode
            if (!miniMode) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = (innerRadius - innerStroke / 2f - 8f).coerceAtLeast(10f),
                    center = center
                )
            }

            // Draw outer ring track & multi-colored segments
            drawSegmentedRing(
                center = center,
                radius = outerRadius,
                strokeWidth = outerStroke,
                segments = outerRing.segments,
                scaleFactor = outerScale,
                trackAlpha = if (miniMode) 0.16f else 0.14f,
                segmentGapDegrees = if (miniMode) 3.5f else 2.2f
            )

            // Draw inner ring track & multi-colored segments
            drawSegmentedRing(
                center = center,
                radius = innerRadius,
                strokeWidth = innerStroke,
                segments = innerRing.segments,
                scaleFactor = innerScale,
                trackAlpha = if (miniMode) 0.14f else 0.11f,
                segmentGapDegrees = if (miniMode) 4.0f else 2.6f
            )
        }

        if (!miniMode) {
            CenterRingReadout(
                outerRing = outerRing,
                innerRing = innerRing,
                showTapKeypadHint = showTapKeypadHint,
                circleSize = size
            )
        }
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

    // Background 360 track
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

    var currentAngle = -90f // Start at 12 o'clock
    val activeSegments = segments.filter { it.sweepFraction > 0.001f }
    val multi = activeSegments.size > 1

    activeSegments.forEach { segment ->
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
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }
        currentAngle += rawSweep
    }
}

@Composable
private fun CenterRingReadout(
    outerRing: RingSummary,
    innerRing: RingSummary,
    showTapKeypadHint: Boolean,
    circleSize: Dp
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
        modifier = Modifier.padding(horizontal = if (isCompact) 24.dp else 34.dp)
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
