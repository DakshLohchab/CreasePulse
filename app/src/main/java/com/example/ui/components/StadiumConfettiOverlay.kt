package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import com.example.domain.CelebrationTier
import com.example.ui.theme.LocalCricketColors
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val startXFraction: Float,
    val startYFraction: Float,
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val colorIndex: Int,
    val rotationSpeed: Float,
    val isCircle: Boolean
)

@Composable
fun StadiumConfettiOverlay(
    burstEventId: Long?,
    tier: CelebrationTier?,
    minimalMotionEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (minimalMotionEnabled || burstEventId == null || tier == null) return
    val cricketColors = LocalCricketColors.current

    val palette = when (tier) {
        CelebrationTier.SIX,
        CelebrationTier.BATTER_50,
        CelebrationTier.BATTER_100,
        CelebrationTier.BATTER_150 -> listOf(
            cricketColors.maximumSix,
            cricketColors.liveEmerald,
            cricketColors.boundaryFour,
            Color.White
        )
        CelebrationTier.FOUR -> listOf(
            cricketColors.boundaryFour,
            cricketColors.liveEmerald,
            cricketColors.maximumSix
        )
        CelebrationTier.WICKET,
        CelebrationTier.BOWLER_3W,
        CelebrationTier.BOWLER_5W,
        CelebrationTier.BOWLER_HAT_TRICK -> listOf(
            cricketColors.wicket,
            cricketColors.maximumSix,
            cricketColors.boundaryFour,
            Color.White
        )
        CelebrationTier.WIDE,
        CelebrationTier.NO_BALL -> return
    }

    val count = if (tier.isMajorMilestone) 52 else 28
    val particles = remember(burstEventId, count) {
        val rng = Random(burstEventId)
        (0 until count).map { idx ->
            val angle = -Math.PI * (0.15 + rng.nextDouble() * 0.70)
            val speed = 0.45f + rng.nextFloat() * 0.85f
            ConfettiParticle(
                startXFraction = 0.2f + rng.nextFloat() * 0.6f,
                startYFraction = 0.18f + rng.nextFloat() * 0.14f,
                vx = (cos(angle) * speed * 0.85f).toFloat(),
                vy = (sin(angle) * speed).toFloat(),
                sizePx = 10f + rng.nextFloat() * 12f,
                colorIndex = idx,
                rotationSpeed = -360f + rng.nextFloat() * 720f,
                isCircle = idx % 3 == 0
            )
        }
    }

    var progress by remember(burstEventId) { mutableFloatStateOf(0f) }

    LaunchedEffect(burstEventId) {
        val steps = 42
        for (i in 1..steps) {
            progress = i / steps.toFloat()
            delay(28L)
        }
        progress = 1.1f
    }

    if (progress <= 1.0f) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .testTag("stadium_confetti_overlay")
        ) {
            val alpha = (1f - (progress * progress)).coerceIn(0f, 1f)
            val t = progress
            particles.forEach { p ->
                val x = (p.startXFraction + p.vx * t * 0.65f) * size.width
                val gravity = 0.85f * t * t
                val y = (p.startYFraction + p.vy * t * 0.55f + gravity) * size.height
                val color = palette[p.colorIndex % palette.size].copy(alpha = alpha)
                if (x in -20f..(size.width + 20f) && y in -20f..(size.height + 20f)) {
                    if (p.isCircle) {
                        drawCircle(color = color, radius = p.sizePx * 0.5f, center = Offset(x, y))
                    } else {
                        rotate(degrees = p.rotationSpeed * t, pivot = Offset(x, y)) {
                            drawRect(
                                color = color,
                                topLeft = Offset(x - p.sizePx * 0.5f, y - p.sizePx * 0.35f),
                                size = Size(p.sizePx, p.sizePx * 0.6f)
                            )
                        }
                    }
                }
            }
        }
    }
}
