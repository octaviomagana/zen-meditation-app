package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TimelineCue
import com.example.model.TimelineCueType
import com.example.model.TimerPhase
import com.example.ui.theme.LocalZenColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Circular Zen meditation clock housing the meditating Buddha artwork inside a softly pulsing
 * concentric breathing aura, with interval bell tick markers along the bronze timer ring.
 */
@Composable
fun BuddhaTimerCanvas(
    phase: TimerPhase,
    isPaused: Boolean,
    progress: Float,
    totalMinutes: Int,
    cues: List<TimelineCue>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val zenColors = LocalZenColors.current

    val isBreathing = (phase == TimerPhase.MEDITATING && !isPaused) ||
        phase == TimerPhase.SETTLING_IN ||
        phase == TimerPhase.COMPLETED

    val infiniteTransition = rememberInfiniteTransition(label = "buddha_breath_aura")
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_cycle"
    )

    val activeBreath = if (isBreathing) breathPhase else 0.15f

    Box(
        modifier = modifier
            .sizeIn(maxWidth = 340.dp, maxHeight = 340.dp)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        // Outer breathing aura + clock track + interval ticks + bronze progress arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val ringRadius = minDim * 0.42f
            val strokeWidth = minDim * 0.022f

            // Subtle concentric breathing aura behind the Buddha medallion
            val auraBaseRadius = ringRadius * (0.86f + activeBreath * 0.14f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        zenColors.auraGlow.copy(alpha = if (isBreathing) 0.24f + activeBreath * 0.14f else 0.08f),
                        zenColors.auraGlow.copy(alpha = if (isBreathing) 0.08f + activeBreath * 0.06f else 0.02f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = auraBaseRadius * 1.18f
                ),
                radius = auraBaseRadius * 1.18f,
                center = center
            )

            // Secondary gentle breath ripple ring
            if (isBreathing) {
                drawCircle(
                    color = zenColors.auraGlow.copy(alpha = 0.22f * (1f - activeBreath * 0.4f)),
                    radius = ringRadius * (0.76f + activeBreath * 0.16f),
                    center = center,
                    style = Stroke(width = strokeWidth * 0.45f)
                )
            }

            // Base circular track
            drawCircle(
                color = zenColors.ringTrack.copy(alpha = 0.55f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokeWidth)
            )

            // Active progress arc
            val clampedProgress = progress.coerceIn(0f, 1f)
            if (clampedProgress > 0f) {
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
                val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                drawArc(
                    color = colorScheme.primary,
                    startAngle = -90f,
                    sweepAngle = 360f * clampedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.15f, cap = StrokeCap.Round)
                )
            }

            // Interval bell milestone dots around the ring
            val safeTotal = totalMinutes.coerceAtLeast(1).toFloat()
            cues.filter { it.minuteMark > 0 && it.type != TimelineCueType.END_TRIPLE }.forEach { cue ->
                val fraction = (cue.minuteMark / safeTotal).coerceIn(0f, 1f)
                val angleRad = (-90.0 + fraction * 360.0) * (PI / 180.0)
                val dotCenter = Offset(
                    x = center.x + (ringRadius * cos(angleRad)).toFloat(),
                    y = center.y + (ringRadius * sin(angleRad)).toFloat()
                )
                val isPassed = clampedProgress >= fraction
                drawCircle(
                    color = if (isPassed) colorScheme.primary else colorScheme.surface,
                    radius = strokeWidth * 0.72f,
                    center = dotCenter
                )
                drawCircle(
                    color = if (isPassed) colorScheme.primary else colorScheme.secondary,
                    radius = strokeWidth * 0.72f,
                    center = dotCenter,
                    style = Stroke(width = strokeWidth * 0.28f)
                )
            }
        }

        // Meditating Buddha inside the circular sanctuary medallion
        val scaleFactor = if (isBreathing) 0.99f + activeBreath * 0.025f else 1f
        Box(
            modifier = Modifier
                .fillMaxSize(0.67f * scaleFactor)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = zenColors.medallionRim.copy(alpha = 0.85f),
                    shape = CircleShape
                )
                .background(colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_buddha_meditating),
                contentDescription = stringResource(R.string.cd_buddha_meditating),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(CircleShape)
            )
            // Subtle night veil in Temple Dark mode so warm parchment art integrates smoothly
            if (zenColors.isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.14f),
                                    Color.Black.copy(alpha = 0.34f)
                                )
                            )
                        )
                )
            }
        }
    }
}
