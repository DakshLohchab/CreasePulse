package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.room.RoomSyncBadgeState
import com.example.domain.CricketScoringEngine
import com.example.domain.MatchIntelligenceSnapshot
import com.example.domain.MomentumTrend
import com.example.ui.theme.LocalCricketColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WinProbabilityMomentumMeter(
    intelligence: MatchIntelligenceSnapshot,
    syncBadgeState: RoomSyncBadgeState,
    minimalMotionEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val bowlingColor = cricketColors.boundaryFour
    val pressureAccent = when {
        intelligence.pressureScorePct >= 70 -> cricketColors.wicket
        intelligence.pressureScorePct >= 45 -> cricketColors.maximumSix
        else -> cricketColors.liveEmerald
    }
    val momentumAccent = when (intelligence.momentumTrend) {
        MomentumTrend.BATTING_SURGE -> cricketColors.maximumSix
        MomentumTrend.BOWLING_SQUEEZE -> cricketColors.wicket
        MomentumTrend.BALANCED -> primaryColor
    }

    val animatedBatFraction by animateFloatAsState(
        targetValue = (intelligence.battingWinPct / 100f).coerceIn(0.03f, 0.97f),
        animationSpec = if (minimalMotionEnabled) {
            snap()
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        },
        label = "meter_win_prob_fraction"
    )

    val animatedPressureFraction by animateFloatAsState(
        targetValue = intelligence.pressureMeterFraction.coerceIn(0.04f, 0.98f),
        animationSpec = if (minimalMotionEnabled) {
            snap()
        } else {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        },
        label = "meter_pressure_fraction"
    )

    val liveDotAlpha = if (minimalMotionEnabled) {
        1f
    } else {
        val pulse = rememberInfiniteTransition(label = "firestore_live_pulse")
        val animatedAlpha by pulse.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
        animatedAlpha
    }

    val (syncLabel, syncColor) = when (syncBadgeState) {
        RoomSyncBadgeState.CLOUD_AND_ROOM_SYNCED -> "FIRESTORE LIVE" to cricketColors.liveEmerald
        RoomSyncBadgeState.SYNCING_TO_CLOUD -> "SYNCING CLOUD" to cricketColors.maximumSix
        RoomSyncBadgeState.OFFLINE_SAVED_IN_ROOM -> "OFFLINE CACHED" to cricketColors.extras
        RoomSyncBadgeState.ROOM_LOCAL_PERSISTED -> "LIVE MATCH" to primaryColor
    }

    val cardBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
            pressureAccent.copy(alpha = if (cricketColors.isDark) 0.14f else 0.10f)
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBrush)
            .border(1.2.dp, primaryColor.copy(alpha = 0.38f), RoundedCornerShape(20.dp))
            .padding(14.dp)
            .testTag("win_prob_momentum_meter_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row: Component Title + Live Firestore Sync Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = "Win Probability and Momentum Pressure Meter",
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "WIN PROB & PRESSURE",
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryColor,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = syncColor.copy(alpha = 0.15f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .border(1.dp, syncColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .semantics(mergeDescendants = true) {}
                    .testTag("firestore_live_sync_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(liveDotAlpha)
                            .clip(CircleShape)
                            .background(syncColor)
                    )
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = syncColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Win Probability Duel Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = intelligence.battingTeamShort,
                        style = MaterialTheme.typography.labelLarge,
                        color = primaryColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${intelligence.battingWinPct}%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = primaryColor,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("meter_win_prob_batting_pct")
                    )
                }

                // Live Swing Delta Pill (updates after every ball from Firestore)
                if (intelligence.winProbDeltaPct != 0) {
                    val isPositive = intelligence.winProbDeltaPct > 0
                    val deltaColor = if (isPositive) cricketColors.liveEmerald else cricketColors.wicket
                    val deltaPrefix = if (isPositive) "+" else ""
                    Surface(
                        color = deltaColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("meter_win_prob_delta_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isPositive) {
                                    Icons.AutoMirrored.Filled.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Filled.TrendingDown
                                },
                                contentDescription = "Win probability swing",
                                tint = deltaColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$deltaPrefix${intelligence.winProbDeltaPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = deltaColor,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                } else {
                    Text(
                        text = "LIVE ODDS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${intelligence.bowlingWinPct}%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = bowlingColor,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("meter_win_prob_bowling_pct")
                    )
                    Text(
                        text = intelligence.bowlingTeamShort,
                        style = MaterialTheme.typography.labelLarge,
                        color = bowlingColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Dual-Team Animated Win Probability Split Bar with 50% Midpoint Marker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(bowlingColor.copy(alpha = 0.85f))
                    .semantics {
                        contentDescription =
                            "${intelligence.battingTeamShort} ${intelligence.battingWinPct} percent, " +
                            "${intelligence.bowlingTeamShort} ${intelligence.bowlingWinPct} percent"
                    }
                    .testTag("meter_win_prob_bar")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedBatFraction)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    primaryColor.copy(alpha = 0.88f),
                                    primaryColor
                                )
                            )
                        )
                )
                // Crisp 50% Equilibrium Tick
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = intelligence.winSummaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val rateSummary = if (intelligence.requiredRunRate != null) {
                    "CRR ${CricketScoringEngine.formatRate(intelligence.currentRunRate)} • RRR ${CricketScoringEngine.formatRate(intelligence.requiredRunRate)}"
                } else {
                    "CRR ${CricketScoringEngine.formatRate(intelligence.currentRunRate)}"
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = rateSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Dual Telemetry Row: Semicircular Pressure Meter Gauge + Live Win-Prob Trend Sparkline
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Custom Canvas Semicircular Momentum Pressure Gauge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, pressureAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "PRESSURE METER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val lowColor = cricketColors.liveEmerald
                    val midColor = cricketColors.maximumSix
                    val highColor = cricketColors.wicket
                    val needleColor = MaterialTheme.colorScheme.onSurface

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .semantics {
                                contentDescription =
                                    "Pressure meter ${intelligence.pressureScorePct} percent, ${intelligence.pressureLevelLabel}"
                            }
                            .testTag("momentum_pressure_gauge_canvas")
                    ) {
                        val strokeWidth = 10.dp.toPx()
                        val diameter = minOf(size.width - strokeWidth, (size.height - strokeWidth / 2f) * 2f)
                            .coerceAtLeast(24f)
                        val left = (size.width - diameter) / 2f
                        val top = size.height - diameter / 2f - 4.dp.toPx()
                        val arcSize = Size(diameter, diameter)

                        // Background 180-degree track
                        drawArc(
                            color = trackColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(left, top),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        // Active pressure sweep with emerald -> gold -> crimson gradient
                        val sweep = (animatedPressureFraction * 180f).coerceIn(8f, 180f)
                        drawArc(
                            brush = Brush.horizontalGradient(
                                colors = listOf(lowColor, midColor, highColor),
                                startX = left,
                                endX = left + diameter
                            ),
                            startAngle = 180f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(left, top),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        // Indicator dot on the arc tip
                        val radius = diameter / 2f
                        val center = Offset(left + radius, top + radius)
                        val angleRad = ((180.0 + sweep) * PI) / 180.0
                        val tipX = center.x + (radius * cos(angleRad)).toFloat()
                        val tipY = center.y + (radius * sin(angleRad)).toFloat()
                        drawCircle(
                            color = needleColor,
                            radius = 5.5.dp.toPx(),
                            center = Offset(tipX, tipY)
                        )
                        drawCircle(
                            color = pressureAccent,
                            radius = 3.2.dp.toPx(),
                            center = Offset(tipX, tipY)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${intelligence.pressureScorePct}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = pressureAccent,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("momentum_pressure_pct_text")
                        )
                    }
                }

                Surface(
                    color = pressureAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = intelligence.pressureLevelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = pressureAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("momentum_pressure_level_text")
                    )
                }

                Text(
                    text = if (intelligence.consecutiveDots > 0) {
                        "${intelligence.consecutiveDots} dot${if (intelligence.consecutiveDots == 1) "" else "s"} in a row"
                    } else {
                        "Bat flow ${intelligence.battingMomentumPct}%"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right: Live Win-Probability Swing Sparkline & Last-6-Balls Momentum Readout
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, momentumAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MOMENTUM SWING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${intelligence.battingTeamShort} Trend",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val history = if (intelligence.winProbHistory.size >= 2) {
                    intelligence.winProbHistory
                } else {
                    listOf(50, intelligence.battingWinPct)
                }
                val guideColor = cricketColors.cardBorder

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .semantics {
                            contentDescription = "Win probability trend sparkline across recent deliveries"
                        }
                        .testTag("momentum_win_sparkline_canvas")
                ) {
                    val padX = 6.dp.toPx()
                    val padY = 6.dp.toPx()
                    val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val chartH = (size.height - padY * 2f).coerceAtLeast(1f)
                    val midY = padY + chartH * 0.5f

                    // 50% equilibrium dashed line
                    drawLine(
                        color = guideColor,
                        start = Offset(padX, midY),
                        end = Offset(padX + chartW, midY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )

                    val stepX = chartW / (history.size - 1).coerceAtLeast(1)
                    val linePath = Path()
                    val fillPath = Path()
                    var lastPoint = Offset(padX, midY)

                    history.forEachIndexed { idx, pct ->
                        val x = padX + idx * stepX
                        val norm = (pct.coerceIn(0, 100) / 100f)
                        val y = padY + (1f - norm) * chartH
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, padY + chartH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        lastPoint = Offset(x, y)
                    }
                    fillPath.lineTo(lastPoint.x, padY + chartH)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.28f), Color.Transparent),
                            startY = padY,
                            endY = padY + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = primaryColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = momentumAccent,
                        radius = 4.dp.toPx(),
                        center = lastPoint
                    )
                }

                Text(
                    text = intelligence.momentumBadgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = momentumAccent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Last 6: ${intelligence.last6Runs}r/${intelligence.last6Wickets}w • ${intelligence.last6Boundaries} bnd • ${intelligence.last6Dots} dots",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("momentum_last6_summary_text")
                )
            }
        }
    }
}

@Composable
fun CompactWinProbabilityStrip(
    intelligence: MatchIntelligenceSnapshot,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val bowlingColor = cricketColors.boundaryFour
    val animatedFraction by animateFloatAsState(
        targetValue = (intelligence.battingWinPct / 100f).coerceIn(0.03f, 0.97f),
        animationSpec = tween(durationMillis = 320),
        label = "compact_win_prob"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${intelligence.battingTeamShort} ${intelligence.battingWinPct}%",
                style = MaterialTheme.typography.labelSmall,
                color = primaryColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "LIVE WIN PROB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${intelligence.bowlingTeamShort} ${intelligence.bowlingWinPct}%",
                style = MaterialTheme.typography.labelSmall,
                color = bowlingColor,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(bowlingColor.copy(alpha = 0.8f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFraction)
                    .background(primaryColor)
            )
        }
    }
}

