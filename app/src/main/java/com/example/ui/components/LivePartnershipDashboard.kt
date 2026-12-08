package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.domain.CricketCalculators
import com.example.domain.CricketScoringEngine
import com.example.ui.theme.LocalCricketColors

@Composable
fun LivePartnershipDashboard(
    match: Match,
    activeInnings: InningsDoc?,
    strikerName: String,
    nonStrikerName: String,
    isBeginnerMode: Boolean,
    singleBatterSoloMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val bpo = match.ballsPerOver.coerceAtLeast(4L)
    val partnership = remember(match, activeInnings) {
        CricketCalculators.extractLivePartnership(match, activeInnings)
    }
    val crr = CricketScoringEngine.currentRunRate(match.activeRuns, match.activeLegalBalls, bpo)
    val projectedScores = remember(
        match.activeRuns,
        match.activeLegalBalls,
        match.oversPerInnings,
        bpo
    ) {
        CricketCalculators.calculateProjectedScores(
            currentRuns = match.activeRuns,
            legalBalls = match.activeLegalBalls,
            oversPerInnings = match.oversPerInnings,
            ballsPerOver = bpo
        )
    }
    val crrProjectedTotal = projectedScores.firstOrNull { it.rateLabel == "CRR" }?.projectedRuns ?: 0L
    val standRunRate = CricketScoringEngine.currentRunRate(partnership.totalRuns, partnership.totalBalls, bpo)
    val wicketNumber = (match.activeWickets + 1L).toInt()
    val totalBallsQuota = (match.oversPerInnings * bpo).coerceAtLeast(1L)
    val remainingBalls = (totalBallsQuota - match.activeLegalBalls).coerceAtLeast(0L)
    val remainingOversText = CricketScoringEngine.formatOvers(remainingBalls, bpo)

    val sDisplay = strikerName.ifBlank { "Striker" }
    val nsDisplay = if (singleBatterSoloMode || nonStrikerName.isBlank()) {
        if (match.lastManBatting || singleBatterSoloMode) "Solo Mode" else "Partner"
    } else {
        nonStrikerName
    }

    val totalSplitRuns = (partnership.strikerRuns + partnership.nonStrikerRuns + partnership.extrasInPartnership)
        .coerceAtLeast(1L)
    val targetStrikerFraction = if (partnership.totalRuns > 0L) {
        (partnership.strikerRuns.toFloat() / totalSplitRuns.toFloat()).coerceIn(0f, 1f)
    } else {
        0.5f
    }
    val targetNonStrikerFraction = if (partnership.totalRuns > 0L && !singleBatterSoloMode) {
        (partnership.nonStrikerRuns.toFloat() / totalSplitRuns.toFloat()).coerceIn(0f, 1f - targetStrikerFraction)
    } else {
        0f
    }

    val animatedStrikerFraction by animateFloatAsState(
        targetValue = targetStrikerFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "strikerShare"
    )
    val animatedNonStrikerFraction by animateFloatAsState(
        targetValue = targetNonStrikerFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nonStrikerShare"
    )

    val cardBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (cricketColors.isDark) 0.22f else 0.35f)
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBrush)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("live_partnership_dashboard"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Dashboard Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = "Live Partnership",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "LIVE PARTNERSHIP",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${ordinalSuffix(wicketNumber)} Wkt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = if (partnership.totalBalls > 0L) {
                    if (isBeginnerMode) {
                        "${CricketScoringEngine.formatRate(standRunRate)} runs/ov"
                    } else {
                        "Stand RR ${CricketScoringEngine.formatRate(standRunRate)}"
                    }
                } else {
                    "Stand Ready"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }

        // Primary Dual KPI Cards: Standing Partnership vs Projected Total (CRR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left KPI: Standing Partnership Runs & Balls Faced
            Column(
                modifier = Modifier
                    .weight(1.08f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "CURRENT STAND",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = partnership.totalRuns.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("partnership_runs_text")
                    )
                    Text(
                        text = "runs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${partnership.totalBalls} ball${if (partnership.totalBalls == 1L) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag("partnership_balls_text")
                        )
                    }
                    if (partnership.extrasInPartnership > 0L) {
                        Text(
                            text = "+${partnership.extrasInPartnership} ext",
                            style = MaterialTheme.typography.labelSmall,
                            color = cricketColors.extras,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Right KPI: Projected Total Score @ Current Run Rate (CRR)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = cricketColors.boundaryFour,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "PROJECTED (CRR)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (match.activeLegalBalls > 0L) crrProjectedTotal.toString() else "--",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cricketColors.boundaryFour,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("projected_total_crr_text")
                    )
                    if (match.activeLegalBalls > 0L) {
                        Text(
                            text = "in ${match.oversPerInnings} ov",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                val paceSubtitle = when {
                    match.activeLegalBalls == 0L -> "Bowl 1st legal ball"
                    match.currentInnings == 2L && match.targetRuns > 0L -> {
                        val diff = crrProjectedTotal - match.targetRuns
                        if (diff >= 0L) {
                            "Ahead by +$diff @ ${CricketScoringEngine.formatRate(crr)}"
                        } else {
                            "Short by ${-diff} @ ${CricketScoringEngine.formatRate(crr)}"
                        }
                    }
                    else -> "@ ${CricketScoringEngine.formatRate(crr)} RPO • $remainingOversText ov left"
                }
                Text(
                    text = paceSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (match.currentInnings == 2L && match.targetRuns > 0L && match.activeLegalBalls > 0L) {
                        if (crrProjectedTotal >= match.targetRuns) MaterialTheme.colorScheme.primary else cricketColors.wicket
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Partner Contribution Split Bar & Labels
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$sDisplay ${partnership.strikerRuns} (${partnership.strikerBalls})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!singleBatterSoloMode && nonStrikerName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "$nsDisplay ${partnership.nonStrikerRuns} (${partnership.nonStrikerBalls})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(cricketColors.boundaryFour)
                        )
                    }
                }
            }

            // Proportional split bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val hasContributionSplit = (partnership.strikerRuns + partnership.nonStrikerRuns + partnership.extrasInPartnership) > 0L
                if (partnership.totalRuns == 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(cricketColors.cardBorder)
                    )
                } else if (!hasContributionSplit) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                } else {
                    val sWeight = animatedStrikerFraction.coerceIn(0f, 1f)
                    val nsWeight = animatedNonStrikerFraction.coerceIn(0f, 1f - sWeight)
                    val extWeight = (1f - sWeight - nsWeight).coerceAtLeast(0f)
                    if (sWeight > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(sWeight)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (nsWeight > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(nsWeight)
                                .fillMaxHeight()
                                .background(cricketColors.boundaryFour)
                        )
                    }
                    if (extWeight > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(extWeight)
                                .fillMaxHeight()
                                .background(cricketColors.extras)
                        )
                    }
                }
            }
        }

        // Alternative Run-Rate Projections Strip (once at least 1 legal ball is bowled)
        if (!isBeginnerMode && match.activeLegalBalls > 0L && remainingBalls > 0L) {
            val rateChips = projectedScores.drop(1) // 8, 10, 12 RPO benchmarks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rateChips.forEach { est ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = est.rateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = est.projectedRuns.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ordinalSuffix(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}
