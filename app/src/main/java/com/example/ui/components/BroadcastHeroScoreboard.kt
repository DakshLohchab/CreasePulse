package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BallEvent
import com.example.data.model.Match
import com.example.domain.CricketScoringEngine
import com.example.domain.HatTrickStatus
import com.example.domain.MatchIntelligenceSnapshot
import com.example.domain.MomentumTrend
import com.example.ui.theme.LocalCricketColors

@Composable
fun BroadcastHeroScoreboard(
    match: Match,
    battingTeamName: String,
    intelligence: MatchIntelligenceSnapshot,
    thisOverBalls: List<BallEvent>,
    isBeginnerMode: Boolean,
    minimalMotionEnabled: Boolean,
    onOpenOfflineQr: () -> Unit,
    ballPillContent: @Composable (BallEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val crr = CricketScoringEngine.currentRunRate(match.activeRuns, match.activeLegalBalls, match.ballsPerOver)

    val heroBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (cricketColors.isDark) 0.28f else 0.45f),
            MaterialTheme.colorScheme.surfaceVariant
        )
    )

    val batFraction by animateFloatAsState(
        targetValue = (intelligence.battingWinPct / 100f).coerceIn(0.03f, 0.97f),
        animationSpec = if (minimalMotionEnabled) snap() else tween(durationMillis = 360),
        label = "win_prob_fraction"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(heroBrush)
            .border(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
            .padding(16.dp)
            .testTag("broadcast_hero_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: Batting team + Free Hit + Coach QR
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$battingTeamName • ${if (match.currentInnings == 1L) "1st" else "2nd"} Inn",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (match.isFreeHit) {
                    Surface(
                        color = cricketColors.maximumSix,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "FREE HIT",
                            style = MaterialTheme.typography.labelSmall,
                            color = cricketColors.onAccentChip,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clickable { onOpenOfflineQr() }
                        .testTag("hero_offline_qr_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.QrCode2,
                            contentDescription = "Share Offline QR Score",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Coach QR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Rolling Score Ticker + Overs
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val scoreText = "${match.activeRuns}/${match.activeWickets}"
            AnimatedContent(
                targetState = scoreText,
                transitionSpec = {
                    if (minimalMotionEnabled) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (slideInVertically { -it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically { it / 2 } + fadeOut(tween(140)))
                    }
                },
                label = "rolling_score_ticker"
            ) { animatedScore ->
                Text(
                    text = animatedScore,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("live_score_text")
                )
            }
            Text(
                text = "(${CricketScoringEngine.formatOvers(match.activeLegalBalls, match.ballsPerOver)} / ${match.oversPerInnings} ov)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        // CRR / Chase Target Line
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isBeginnerMode) {
                    "Speed: ${CricketScoringEngine.formatRate(crr)} runs/over"
                } else {
                    "CRR: ${CricketScoringEngine.formatRate(crr)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (match.currentInnings == 2L && match.targetRuns > 0L) {
                val need = (match.targetRuns - match.activeRuns).coerceAtLeast(0L)
                val ballsLeft = ((match.oversPerInnings * match.ballsPerOver) - match.activeLegalBalls).coerceAtLeast(0L)
                val rrr = CricketScoringEngine.requiredRunRate(
                    match.targetRuns,
                    match.activeRuns,
                    match.activeLegalBalls,
                    match.oversPerInnings,
                    match.ballsPerOver
                )
                Text(
                    text = if (isBeginnerMode) {
                        "Need $need more runs in $ballsLeft balls"
                    } else {
                        "Need $need off $ballsLeft • RRR ${CricketScoringEngine.formatRate(rrr)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = cricketColors.boundaryFour
                )
            } else if (!isBeginnerMode) {
                Text(
                    text = "Partner: ${match.partnershipRuns} (${match.partnershipBalls})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // In Easy Beginner Mode, keep the scoreboard super clean by default with a 1-tap toggle for Win % & Analytics
        var showEasyAnalytics by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val displayFullAnalytics = !isBeginnerMode || showEasyAnalytics

        // Hat-Trick Radar Banner (Always shown when a bowler is on a Hat-Trick or completed one!)
        val spell = intelligence.bowlerSpell
        if (spell != null && spell.hatTrickStatus != HatTrickStatus.NONE) {
            val isCompleted = spell.hatTrickStatus == HatTrickStatus.HAT_TRICK_COMPLETED
            Surface(
                color = cricketColors.wicket.copy(alpha = if (isCompleted) 0.22f else 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, cricketColors.wicket, RoundedCornerShape(12.dp))
                    .testTag("hat_trick_alert_banner")
            ) {
                Text(
                    text = if (isCompleted) {
                        "🎩👑 HAT-TRICK COMPLETED by ${spell.bowlerName}! 3 wickets in 3 balls!"
                    } else {
                        "🎯 HAT-TRICK ALERT! ${spell.bowlerName} has 2 in 2 — Next ball for history!"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cricketColors.wicket,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }

        if (isBeginnerMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${intelligence.battingTeamShort} Win Chance: ${intelligence.battingWinPct}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clickable { showEasyAnalytics = !showEasyAnalytics }
                        .testTag("toggle_easy_stats_chip")
                ) {
                    Text(
                        text = if (showEasyAnalytics) "Hide Match Stats ▲" else "Show Win % & Stats ▼",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (displayFullAnalytics) {
            // Real-Time Win Probability Split Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${intelligence.battingTeamShort} ${intelligence.battingWinPct}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("win_prob_batting_text")
                    )
                    Text(
                        text = "WIN PROBABILITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${intelligence.bowlingTeamShort} ${intelligence.bowlingWinPct}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cricketColors.boundaryFour,
                        modifier = Modifier.testTag("win_prob_bowling_text")
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(cricketColors.boundaryFour.copy(alpha = 0.85f))
                        .testTag("win_probability_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(batFraction)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Text(
                    text = intelligence.winSummaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Momentum & Pressure Meter + Current Bowler Spell Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val momentumColor = when (intelligence.momentumTrend) {
                    MomentumTrend.BATTING_SURGE -> cricketColors.maximumSix
                    MomentumTrend.BOWLING_SQUEEZE -> cricketColors.wicket
                    MomentumTrend.BALANCED -> MaterialTheme.colorScheme.primary
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(momentumColor.copy(alpha = 0.12f))
                        .border(1.dp, momentumColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("momentum_streak_pill"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = intelligence.momentumBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = momentumColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LinearProgressIndicator(
                        progress = { intelligence.pressureMeterFraction },
                        color = momentumColor,
                        trackColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                if (spell != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cricketColors.boundaryFour.copy(alpha = 0.12f))
                            .border(1.dp, cricketColors.boundaryFour.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("bowler_spell_pill"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Spell: ${spell.spellOversText}-${spell.spellRuns}-${spell.spellWickets}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cricketColors.boundaryFour,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${spell.spellDots} dots • Econ ${CricketScoringEngine.formatRate(spell.spellEconomy)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // This Over Ball Pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Text(
                    text = "THIS OVER:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (thisOverBalls.isEmpty()) {
                item {
                    Text(
                        text = "New over starting",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(thisOverBalls, key = { it.sequence }) { ball ->
                    ballPillContent(ball)
                }
            }
        }
    }
}

@Composable
fun QuickTapScoringStrip(
    isCommitting: Boolean,
    soundCuesEnabled: Boolean,
    hapticsEnabled: Boolean,
    minimalMotionEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleMinimalMotion: () -> Unit,
    onScoreRun: (Int) -> Unit,
    onOpenWide: () -> Unit,
    onOpenWicket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Text(
                    text = "QUICK TAP:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                FilterChip(
                    selected = soundCuesEnabled,
                    onClick = onToggleSound,
                    leadingIcon = {
                        Icon(
                            imageVector = if (soundCuesEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Toggle stadium sound cues",
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text(if (soundCuesEnabled) "Sound On" else "Muted", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("sensory_sound_chip")
                )
            }
            item {
                FilterChip(
                    selected = hapticsEnabled,
                    onClick = onToggleHaptics,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = "Toggle haptics",
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text(if (hapticsEnabled) "Haptics" else "No Buzz", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("sensory_haptics_chip")
                )
            }
            item {
                FilterChip(
                    selected = minimalMotionEnabled,
                    onClick = onToggleMinimalMotion,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.BatterySaver,
                            contentDescription = "Toggle battery saver minimal motion",
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text(if (minimalMotionEnabled) "Eco Motion" else "Full FX", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(32.dp).testTag("sensory_minimal_motion_chip")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickTapChip(
                label = "• 0",
                bgColor = MaterialTheme.colorScheme.surface,
                fgColor = MaterialTheme.colorScheme.onSurface,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_0")
            ) { onScoreRun(0) }
            QuickTapChip(
                label = "1",
                bgColor = MaterialTheme.colorScheme.surface,
                fgColor = MaterialTheme.colorScheme.primary,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_1")
            ) { onScoreRun(1) }
            QuickTapChip(
                label = "4⚡",
                bgColor = cricketColors.boundaryFour.copy(alpha = 0.18f),
                fgColor = cricketColors.boundaryFour,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_4")
            ) { onScoreRun(4) }
            QuickTapChip(
                label = "6🚀",
                bgColor = cricketColors.maximumSix.copy(alpha = 0.20f),
                fgColor = cricketColors.maximumSix,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_6")
            ) { onScoreRun(6) }
            QuickTapChip(
                label = "WD",
                bgColor = cricketColors.extras.copy(alpha = 0.16f),
                fgColor = cricketColors.extras,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_wd")
            ) { onOpenWide() }
            QuickTapChip(
                label = "W☝️",
                bgColor = cricketColors.wicket.copy(alpha = 0.18f),
                fgColor = cricketColors.wicket,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f).testTag("quick_tap_wicket")
            ) { onOpenWicket() }
        }
    }
}

@Composable
private fun QuickTapChip(
    label: String,
    bgColor: Color,
    fgColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, fgColor.copy(alpha = 0.45f)),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}
