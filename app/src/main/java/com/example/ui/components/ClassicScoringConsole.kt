package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Rect
import com.example.data.model.BallEvent
import com.example.data.model.ExtraType
import com.example.data.model.Match
import com.example.domain.CricketScoringEngine
import com.example.domain.HatTrickStatus
import com.example.domain.MatchIntelligenceSnapshot
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalCricketColors

/**
 * Compact, high-contrast top score strip modeled on mainstream cricket scorers
 * (CricHeroes / CricClubs / Cricbuzz). Fits cleanly at the top of a single-screen
 * live scoring layout without pushing the batters or keypad below the fold.
 */
@Composable
fun CompactClassicScoreHeader(
    match: Match,
    battingTeamName: String,
    intelligence: MatchIntelligenceSnapshot,
    onTapWinProbPill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val bpo = match.ballsPerOver.coerceAtLeast(4L)
    val crr = CricketScoringEngine.currentRunRate(match.activeRuns, match.activeLegalBalls, bpo)
    val inningsLabel = when {
        match.isSuperOver -> "Super Over • Inn ${match.currentInnings}"
        match.currentInnings == 1L -> "1st Innings"
        else -> "2nd Innings"
    }

    val headerGradient = Brush.horizontalGradient(
        colors = if (cricketColors.isDark) {
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                MaterialTheme.colorScheme.surface
            )
        }
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, cricketColors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("classic_score_header")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerGradient)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Team Name + Score/Overs on Left, CRR / Target / RRR on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.3f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = battingTeamName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "• $inningsLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${match.activeRuns}/${match.activeWickets}",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("classic_score_runs_wickets")
                        )
                        Text(
                            text = "(${CricketScoringEngine.formatOvers(match.activeLegalBalls, bpo)} / ${match.oversPerInnings})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .testTag("classic_score_overs")
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "CRR ${CricketScoringEngine.formatRate(crr)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (match.currentInnings == 2L && match.targetRuns > 0L) {
                        val remRuns = (match.targetRuns - match.innings2Runs).coerceAtLeast(0L)
                        val remBalls = ((match.oversPerInnings * bpo) - match.innings2LegalBalls).coerceAtLeast(0L)
                        val rrr = intelligence.requiredRunRate ?: CricketScoringEngine.requiredRunRate(
                            targetRuns = match.targetRuns,
                            currentRuns = match.innings2Runs,
                            legalBalls = match.innings2LegalBalls,
                            oversPerInnings = match.oversPerInnings,
                            ballsPerOver = bpo
                        )
                        Text(
                            text = "Need $remRuns off $remBalls",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cricketColors.maximumSix
                        )
                        Text(
                            text = "RRR ${CricketScoringEngine.formatRate(rrr)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (match.dlsApplied) {
                        Text(
                            text = "DLS Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = cricketColors.boundaryFour,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom Slim Status Row: Active Alerts (Free Hit / Hat-Trick) + Live Win % Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (match.isFreeHit) {
                        Surface(
                            color = cricketColors.maximumSix,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("classic_free_hit_pill")
                        ) {
                            Text(
                                text = "FREE HIT",
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.onAccentChip,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val hatTrick = intelligence.bowlerSpell?.hatTrickStatus
                    if (hatTrick == HatTrickStatus.ON_HAT_TRICK || hatTrick == HatTrickStatus.HAT_TRICK_COMPLETED) {
                        Surface(
                            color = cricketColors.wicket,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("classic_hat_trick_pill")
                        ) {
                            Text(
                                text = if (hatTrick == HatTrickStatus.HAT_TRICK_COMPLETED) "🎩 HAT-TRICK!" else "🔥 ON HAT-TRICK",
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.onAccentChip,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    } else if (intelligence.consecutiveDots >= 3) {
                        Surface(
                            color = cricketColors.wicket.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "🔥 ${intelligence.consecutiveDots} dots in a row",
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.wicket,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else if (intelligence.last6Runs > 0) {
                        Text(
                            text = "Last 6 balls: ${intelligence.last6Runs} runs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onTapWinProbPill,
                    shape = RoundedCornerShape(50),
                    color = cricketColors.liveEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, cricketColors.liveEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("classic_win_prob_pill")
                ) {
                    Text(
                        text = "${intelligence.battingTeamShort} ${intelligence.battingWinPct}% • ${intelligence.bowlingTeamShort} ${intelligence.bowlingWinPct}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = cricketColors.liveEmerald,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/**
 * Familiar, clutter-free CricHeroes / Gully Cricket Scorer ball entry pad.
 *
 * - Row 1: 0, 1, 2, 3 (large unmistakable run tiles)
 * - Row 2: 4, 6, OUT (bold color-coded hero buttons)
 * - Row 3: Wide, No Ball, Bye, Leg Bye (1-tap classic extras strip)
 * - Row 4: Swap Strike, Change Bowler, End Inn, More Tools
 * - Row 5: Prominent Undo Last Ball button with last-ball preview
 */
@Composable
fun ClassicBallScoringPad(
    isCommitting: Boolean,
    isBeginnerMode: Boolean,
    singleBatterSoloMode: Boolean,
    lastRecordedBall: BallEvent?,
    onScoreRun: (Int) -> Unit,
    onOpenExtra: (ExtraType) -> Unit,
    onOpenWicket: () -> Unit,
    onSwapStrike: () -> Unit,
    onPickBowler: () -> Unit,
    onEndInnings: () -> Unit,
    onOpenMoreTools: () -> Unit,
    onUndo: () -> Unit,
    onRegisterUndoTarget: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, cricketColors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("classic_scoring_pad")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: 0, 1, 2, 3
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClassicRunTile(
                    mainText = "0",
                    subText = "Dot",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.onSurface,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_0"),
                    onClick = { onScoreRun(0) }
                )
                ClassicRunTile(
                    mainText = "1",
                    subText = "Single",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.primary,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_1"),
                    onClick = { onScoreRun(1) }
                )
                ClassicRunTile(
                    mainText = "2",
                    subText = "Two",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.primary,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_2"),
                    onClick = { onScoreRun(2) }
                )
                ClassicRunTile(
                    mainText = "3",
                    subText = "Three",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.primary,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_3"),
                    onClick = { onScoreRun(3) }
                )
            }

            // Row 2: 4, 6, OUT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClassicRunTile(
                    mainText = "4 ⚡",
                    subText = "FOUR",
                    bgColor = cricketColors.boundaryFour.copy(alpha = 0.16f),
                    fgColor = cricketColors.boundaryFour,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_4"),
                    onClick = { onScoreRun(4) }
                )
                ClassicRunTile(
                    mainText = "6 🚀",
                    subText = "SIX",
                    bgColor = cricketColors.maximumSix.copy(alpha = 0.18f),
                    fgColor = cricketColors.maximumSix,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_6"),
                    onClick = { onScoreRun(6) }
                )
                ClassicRunTile(
                    mainText = "OUT ☝️",
                    subText = "WICKET",
                    bgColor = cricketColors.wicket.copy(alpha = 0.18f),
                    fgColor = cricketColors.wicket,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1.2f).testTag("ball_wicket"),
                    onClick = onOpenWicket
                )
            }

            // Row 3: Classic Extras Bar (Wide | No Ball | Bye | Leg Bye)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClassicExtraTile(
                    label = if (isBeginnerMode) "Wide" else "WD",
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_wd"),
                    onClick = { onOpenExtra(ExtraType.WIDE) }
                )
                ClassicExtraTile(
                    label = if (isBeginnerMode) "No Ball" else "NB",
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_nb"),
                    onClick = { onOpenExtra(ExtraType.NO_BALL) }
                )
                ClassicExtraTile(
                    label = if (isBeginnerMode) "Bye" else "BYE",
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_bye"),
                    onClick = { onOpenExtra(ExtraType.BYE) }
                )
                ClassicExtraTile(
                    label = if (isBeginnerMode) "Leg Bye" else "LB",
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("ball_leg_bye"),
                    onClick = { onOpenExtra(ExtraType.LEG_BYE) }
                )
            }

            // Row 4: Clean Scorer Controls (Swap | Bowler | End Inn | More)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!singleBatterSoloMode) {
                    ClassicUtilityChip(
                        label = "Swap",
                        icon = Icons.Filled.SwapHoriz,
                        enabled = !isCommitting,
                        modifier = Modifier.weight(1f).testTag("pad_swap_strike_button"),
                        onClick = onSwapStrike
                    )
                }
                ClassicUtilityChip(
                    label = "Bowler",
                    icon = Icons.Filled.SportsCricket,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("pad_change_bowler_button"),
                    onClick = onPickBowler
                )
                ClassicUtilityChip(
                    label = "End Inn",
                    icon = Icons.Filled.Flag,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(1f).testTag("end_innings_button"),
                    onClick = onEndInnings
                )
                ClassicUtilityChip(
                    label = "More",
                    icon = Icons.Filled.MoreHoriz,
                    enabled = !isCommitting,
                    modifier = Modifier.weight(0.95f).testTag("scoring_more_actions_button"),
                    onClick = onOpenMoreTools
                )
            }

            // Row 5: Prominent Mistake-Proof Undo Button
            ProminentUndoBallButton(
                lastBall = lastRecordedBall,
                isCommitting = isCommitting,
                onUndo = onUndo,
                modifier = Modifier.onGloballyPositioned { coords ->
                    onRegisterUndoTarget(coords.boundsInRoot())
                }
            )
        }
    }
}

@Composable
private fun ClassicRunTile(
    mainText: String,
    subText: String,
    bgColor: Color,
    fgColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, fgColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = mainText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = fgColor,
            maxLines = 1
        )
        Text(
            text = subText,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

@Composable
private fun ClassicExtraTile(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val extrasColor = LocalCricketColors.current.extras
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(extrasColor.copy(alpha = 0.13f))
            .border(1.dp, extrasColor.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = extrasColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ClassicUtilityChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean categorized Match Tools & Settings dialog that keeps rare actions
 * (+5 Penalty, 1D Wall, Wagon Wheel toggle, DLS, Rules & AI, Guided Tour,
 * Theme, Sound/Haptics, Share, QR) neatly organized off the main scoring screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchToolsSheetDialog(
    isAuthorizedScorer: Boolean,
    isLive: Boolean,
    isCommitting: Boolean,
    isBeginnerMode: Boolean,
    themeMode: AppThemeMode,
    soundCuesEnabled: Boolean,
    hapticsEnabled: Boolean,
    minimalMotionEnabled: Boolean,
    captureShotWheel: Boolean,
    declaredOneRunWallEnabled: Boolean,
    dlsApplied: Boolean,
    onDismiss: () -> Unit,
    onScorePenaltyFive: () -> Unit,
    onScoreDeclaredWallRun: () -> Unit,
    onToggleShotWheel: (Boolean) -> Unit,
    onToggleBeginnerMode: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleMinimalMotion: () -> Unit,
    onStartGuidedTour: () -> Unit,
    onOpenBeginnerGuide: () -> Unit,
    onOpenRuleBook: () -> Unit,
    onOpenDlsCalculator: () -> Unit,
    onOpenShareScorecard: () -> Unit,
    onOpenOfflineQr: () -> Unit,
    onOpenManageNames: () -> Unit
) {
    val cricketColors = LocalCricketColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("match_tools_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Match Tools & Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isAuthorizedScorer && isLive) {
                    Text(
                        text = "Special Deliveries & Pitch",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onScorePenaltyFive()
                            },
                            enabled = !isCommitting,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ball_penalty_5")
                        ) {
                            Text("+5 Penalty Runs")
                        }
                        if (declaredOneRunWallEnabled) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onScoreDeclaredWallRun()
                                },
                                enabled = !isCommitting,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("1D Wall (+1)")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenManageNames()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_all_player_names_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Names")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wagon Wheel Shot Tag",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Ask shot direction after scoring runs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = captureShotWheel,
                            onCheckedChange = onToggleShotWheel
                        )
                    }
                    HorizontalDivider()
                }

                Text(
                    text = "Match Utilities",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isAuthorizedScorer && isLive) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onStartGuidedTour()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("start_guided_scoring_button")
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = cricketColors.liveEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Guided Tour", color = cricketColors.liveEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenBeginnerGuide()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("scoring_help_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("How to Score")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenRuleBook()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("match_rulebook_button")
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rules & AI")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenDlsCalculator()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("live_dls_pill")
                    ) {
                        Icon(Icons.Filled.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (dlsApplied) "DLS Applied" else "Rain / DLS")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenOfflineQr()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("match_offline_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Coach QR")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenShareScorecard()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("live_share_pill")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Card")
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Display & Feedback",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isBeginnerMode,
                        onClick = onToggleBeginnerMode,
                        label = { Text(if (isBeginnerMode) "Easy Labels" else "Pro Labels") },
                        modifier = Modifier.testTag("toggle_beginner_mode_chip")
                    )
                    FilterChip(
                        selected = true,
                        onClick = onCycleThemeMode,
                        leadingIcon = {
                            Icon(
                                imageVector = when (themeMode) {
                                    AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                    AppThemeMode.LIGHT -> Icons.Filled.LightMode
                                    AppThemeMode.DARK -> Icons.Filled.DarkMode
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Theme: ${themeMode.label}") },
                        modifier = Modifier.testTag("match_theme_toggle_button")
                    )
                    FilterChip(
                        selected = soundCuesEnabled,
                        onClick = onToggleSound,
                        label = { Text(if (soundCuesEnabled) "Sound: ON" else "Sound: OFF") }
                    )
                    FilterChip(
                        selected = hapticsEnabled,
                        onClick = onToggleHaptics,
                        label = { Text(if (hapticsEnabled) "Haptics: ON" else "Haptics: OFF") }
                    )
                    FilterChip(
                        selected = minimalMotionEnabled,
                        onClick = onToggleMinimalMotion,
                        label = { Text(if (minimalMotionEnabled) "Eco Motion: ON" else "Confetti: ON") }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}
