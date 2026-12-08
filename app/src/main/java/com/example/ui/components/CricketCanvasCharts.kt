package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BallEvent
import com.example.domain.CricketScoringEngine
import com.example.domain.OverSummaryBar
import com.example.ui.theme.LocalCricketColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Interactive 8-Sector Cricket Wagon Wheel.
 * When [onSectorSelected] is provided, tapping any sector invokes it with index 0..7.
 * Can display either ball-by-ball rays ([balls]) or aggregate sector counts ([zoneCounts]).
 */
@Composable
fun WagonWheelCanvas(
    modifier: Modifier = Modifier,
    balls: List<BallEvent> = emptyList(),
    zoneCounts: Map<String, Long> = emptyMap(),
    onSectorSelected: ((Int) -> Unit)? = null
) {
    val cricketColors = LocalCricketColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor = cricketColors.cardBorder
    val fourColor = cricketColors.boundaryFour
    val sixColor = cricketColors.maximumSix
    val labelMuted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.5.dp, borderColor, CircleShape)
                .then(
                    if (onSectorSelected != null) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val angleDeg = ((atan2(dy, dx) * 180.0 / PI) + 360.0 + 90.0) % 360.0
                                val sector = ((angleDeg / 45.0).toInt()).coerceIn(0, 7)
                                onSectorSelected(sector)
                            }
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Turf rings
                drawCircle(
                    color = primaryColor.copy(alpha = 0.08f),
                    radius = r,
                    center = center
                )
                drawCircle(
                    color = borderColor.copy(alpha = 0.6f),
                    radius = r * 0.56f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Pitch rectangle in the middle
                drawRoundRect(
                    color = Color(0xFFD6B98C).copy(alpha = 0.35f),
                    topLeft = Offset(center.x - r * 0.09f, center.y - r * 0.22f),
                    size = Size(r * 0.18f, r * 0.44f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // 8 sector dividers
                for (i in 0 until 8) {
                    val rad = Math.toRadians((i * 45.0) - 90.0)
                    val end = Offset(
                        center.x + (r * cos(rad)).toFloat(),
                        center.y + (r * sin(rad)).toFloat()
                    )
                    drawLine(
                        color = borderColor.copy(alpha = 0.45f),
                        start = center,
                        end = end,
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Draw aggregate zone heat wedges if zoneCounts provided
                val maxZoneCount = zoneCounts.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                zoneCounts.forEach { (key, count) ->
                    val sectorIdx = key.toIntOrNull() ?: return@forEach
                    if (sectorIdx !in 0..7 || count <= 0L) return@forEach
                    val intensity = (count.toFloat() / maxZoneCount.toFloat()).coerceIn(0.2f, 1f)
                    val startAngle = (sectorIdx * 45f) - 90f
                    drawArc(
                        color = primaryColor.copy(alpha = 0.16f + 0.38f * intensity),
                        startAngle = startAngle,
                        sweepAngle = 45f,
                        useCenter = true,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f)
                    )
                }

                // Draw ball-by-ball shot rays
                balls.filter { it.shotZone in 0..7 && it.runsOffBat > 0L }.forEach { ball ->
                    val z = ball.shotZone.toInt()
                    val jitter = ((ball.sequence % 5) - 2) * 5.5
                    val angleDeg = (z * 45.0) + 22.5 + jitter - 90.0
                    val rad = Math.toRadians(angleDeg)
                    val reach = when {
                        ball.runsOffBat >= 6L -> r * 0.96f
                        ball.runsOffBat == 4L -> r * 0.92f
                        ball.runsOffBat == 3L -> r * 0.72f
                        ball.runsOffBat == 2L -> r * 0.56f
                        else -> r * 0.40f
                    }
                    val color = when {
                        ball.runsOffBat >= 6L -> sixColor
                        ball.runsOffBat == 4L -> fourColor
                        else -> primaryColor
                    }
                    val end = Offset(
                        center.x + (reach * cos(rad)).toFloat(),
                        center.y + (reach * sin(rad)).toFloat()
                    )
                    drawLine(
                        color = color,
                        start = center,
                        end = end,
                        strokeWidth = if (ball.runsOffBat >= 4L) 2.6.dp.toPx() else 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = color,
                        radius = 3.dp.toPx(),
                        center = end
                    )
                }
            }

            // Center batter dot
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(labelMuted)
            )
        }

        if (onSectorSelected == null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = primaryColor, label = "1-3 Runs")
                LegendChip(color = fourColor, label = "4s")
                LegendChip(color = sixColor, label = "6s")
            }
        }
    }
}

@Composable
fun ManhattanBarChart(
    overs: List<OverSummaryBar>,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val wicketColor = cricketColors.wicket
    val gridColor = cricketColors.cardBorder

    if (overs.isEmpty()) {
        EmptyChartCard("Score the first over to unlock the Manhattan run-rate chart.", modifier)
        return
    }

    val maxRuns = max(overs.maxOf { it.runsInOver }, 10)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, gridColor, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MANHATTAN (RUNS / OVER)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LegendChip(color = wicketColor, label = "Wicket")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val count = overs.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.62f).coerceAtMost(24.dp.toPx())
            val chartBottom = size.height - 14.dp.toPx()
            val chartHeight = (chartBottom - 12.dp.toPx()).coerceAtLeast(20f)

            // Horizontal baseline
            drawLine(
                color = gridColor,
                start = Offset(0f, chartBottom),
                end = Offset(size.width, chartBottom),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(0f, chartBottom - chartHeight * 0.5f),
                end = Offset(size.width, chartBottom - chartHeight * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            overs.forEachIndexed { idx, bar ->
                val ratio = bar.runsInOver.toFloat() / maxRuns.toFloat()
                val h = (chartHeight * ratio).coerceAtLeast(4.dp.toPx())
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = chartBottom - h
                val barColor = if (bar.runsInOver >= 12) cricketColors.maximumSix else primaryColor

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Wicket dots above bar
                repeat(bar.wicketsInOver) { wIdx ->
                    drawCircle(
                        color = wicketColor,
                        radius = 4.dp.toPx(),
                        center = Offset(left + barWidth / 2f, (top - 8.dp.toPx() - wIdx * 10.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Ov 1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Peak: $maxRuns runs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text("Ov ${overs.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun WormComparisonChart(
    innings1Overs: List<OverSummaryBar>,
    innings2Overs: List<OverSummaryBar>,
    team1Short: String,
    team2Short: String,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val team1Color = MaterialTheme.colorScheme.primary
    val team2Color = cricketColors.boundaryFour
    val gridColor = cricketColors.cardBorder

    if (innings1Overs.isEmpty() && innings2Overs.isEmpty()) {
        EmptyChartCard("Cumulative Worm progression appears once play begins.", modifier)
        return
    }

    val maxOvers = max(innings1Overs.size, innings2Overs.size).coerceAtLeast(1)
    val maxTotal = max(
        innings1Overs.lastOrNull()?.cumulativeRuns ?: 0,
        innings2Overs.lastOrNull()?.cumulativeRuns ?: 0
    ).coerceAtLeast(20)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, gridColor, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WORM PROGRESSION",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendChip(color = team1Color, label = team1Short)
                if (innings2Overs.isNotEmpty()) {
                    LegendChip(color = team2Color, label = team2Short)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val h = size.height - 10.dp.toPx()
            val w = size.width

            drawLine(
                color = gridColor,
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 1.dp.toPx()
            )

            fun drawLineSeries(series: List<OverSummaryBar>, lineColor: Color) {
                if (series.isEmpty()) return
                val path = Path()
                path.moveTo(0f, h)
                series.forEachIndexed { idx, point ->
                    val x = ((idx + 1).toFloat() / maxOvers.toFloat()) * w
                    val y = h - ((point.cumulativeRuns.toFloat() / maxTotal.toFloat()) * (h - 8.dp.toPx()))
                    path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                series.forEachIndexed { idx, point ->
                    val x = ((idx + 1).toFloat() / maxOvers.toFloat()) * w
                    val y = h - ((point.cumulativeRuns.toFloat() / maxTotal.toFloat()) * (h - 8.dp.toPx()))
                    if (point.wicketsInOver > 0) {
                        drawCircle(color = cricketColors.wicket, radius = 4.5.dp.toPx(), center = Offset(x, y))
                    } else {
                        drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }

            drawLineSeries(innings1Overs, team1Color)
            drawLineSeries(innings2Overs, team2Color)
        }
    }
}

@Composable
fun FormSparkline(
    recentRuns: List<Long>,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val gold = LocalCricketColors.current.maximumSix
    val border = LocalCricketColors.current.cardBorder

    if (recentRuns.isEmpty()) {
        Text(
            text = "No completed innings yet",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    val maxScore = (recentRuns.maxOrNull() ?: 10L).coerceAtLeast(10L)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        recentRuns.forEach { score ->
            val ratio = (score.toFloat() / maxScore.toFloat()).coerceIn(0.15f, 1f)
            val color = if (score >= 30L) gold else primary
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = score.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((48 * ratio).dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(color.copy(alpha = 0.85f))
                )
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyChartCard(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(16.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
