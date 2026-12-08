package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BallEvent
import com.example.data.model.Match
import com.example.data.model.Player
import com.example.domain.BatterMatchLine
import com.example.domain.BowlerMatchLine
import com.example.domain.CricketCelebrations
import com.example.domain.CricketScoringEngine
import com.example.ui.theme.LocalCricketColors

val IsOnStrikeKey = SemanticsPropertyKey<Boolean>("IsOnStrike")
var SemanticsPropertyReceiver.isOnStrike by IsOnStrikeKey

/**
 * Familiar CricHeroes / Cricbuzz-style tabular Batting & Bowling pitch card.
 *
 * - Classic aligned columns: Batter | R | B | 4s | 6s | SR and Bowler | O | M | R | W | Eco.
 * - On-strike batter has a clear green highlight (`liveEmerald`) and `*` marker.
 * - Tapping either batter row swaps strike immediately.
 * - Optional integrated "This Over" ball strip right below the bowler row.
 */
@Composable
fun CreasePlayersCard(
    match: Match,
    strikerPlayer: Player?,
    nonStrikerPlayer: Player?,
    bowlerPlayer: Player?,
    strikerLine: BatterMatchLine?,
    nonStrikerLine: BatterMatchLine?,
    bowlerLine: BowlerMatchLine?,
    isAuthorizedScorer: Boolean,
    isBeginnerMode: Boolean,
    singleBatterSoloMode: Boolean,
    onSwapStrike: () -> Unit,
    onPickBatter: () -> Unit,
    onPickBowler: () -> Unit,
    onOpenManageNames: () -> Unit,
    onRenameSinglePlayer: (Player) -> Unit,
    modifier: Modifier = Modifier,
    thisOverBalls: List<BallEvent> = emptyList(),
    showThisOverStrip: Boolean = false,
    ballPillContent: @Composable (BallEvent) -> Unit = {}
) {
    val cricketColors = LocalCricketColors.current
    val bpo = match.ballsPerOver.toInt().coerceAtLeast(4)
    val canTapToSwap = isAuthorizedScorer &&
        !singleBatterSoloMode &&
        match.strikerId.isNotBlank() &&
        match.nonStrikerId.isNotBlank()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cricketColors.cardBorder),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("crease_players_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. Familiar Tabular Batter Header: Batter | R | B | 4s | 6s | SR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("crease_batter_table_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(2.45f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Batter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    if (canTapToSwap) {
                        Surface(
                            onClick = onSwapStrike,
                            shape = RoundedCornerShape(50),
                            color = cricketColors.liveEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("crease_swap_strike_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Swap strike",
                                    tint = cricketColors.liveEmerald,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Swap",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cricketColors.liveEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (isAuthorizedScorer) {
                        IconButton(
                            onClick = onOpenManageNames,
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("crease_edit_names_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit player names",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                TableHeaderCell("R", Modifier.weight(0.62f))
                TableHeaderCell("B", Modifier.weight(0.58f))
                TableHeaderCell("4s", Modifier.weight(0.52f))
                TableHeaderCell("6s", Modifier.weight(0.52f))
                TableHeaderCell("SR", Modifier.weight(0.82f))
            }

            // 2. Striker Batter Row (Green Background = On Strike; tap to swap strike!)
            CreaseBatterRow(
                name = strikerPlayer?.name ?: "Tap to Select Striker",
                line = strikerLine,
                isStriker = true,
                isBeginnerMode = isBeginnerMode,
                canTapToSwap = canTapToSwap,
                rowTestTag = "crease_striker_row",
                onClick = when {
                    !isAuthorizedScorer -> null
                    match.strikerId.isBlank() -> onPickBatter
                    canTapToSwap -> onSwapStrike
                    else -> null
                },
                onRename = if (isAuthorizedScorer && strikerPlayer != null) {
                    { onRenameSinglePlayer(strikerPlayer) }
                } else null
            )

            // 3. Non-Striker Batter Row (Tap anywhere to bring on strike!)
            if (!singleBatterSoloMode) {
                CreaseBatterRow(
                    name = nonStrikerPlayer?.name
                        ?: if (match.lastManBatting) "Last Man Solo Batting" else "Tap to Select Non-Striker",
                    line = nonStrikerLine,
                    isStriker = false,
                    isBeginnerMode = isBeginnerMode,
                    canTapToSwap = canTapToSwap,
                    rowTestTag = "crease_non_striker_row",
                    onClick = when {
                        !isAuthorizedScorer -> null
                        match.nonStrikerId.isBlank() && !match.lastManBatting -> onPickBatter
                        canTapToSwap -> onSwapStrike
                        else -> null
                    },
                    onRename = if (isAuthorizedScorer && nonStrikerPlayer != null) {
                        { onRenameSinglePlayer(nonStrikerPlayer) }
                    } else null
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 2.dp),
                color = cricketColors.cardBorder.copy(alpha = 0.7f)
            )

            // 4. Familiar Tabular Bowler Header: Bowler | O | M | R | W | Eco
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 1.dp)
                    .testTag("crease_bowler_table_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bowler",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(2.45f)
                )
                TableHeaderCell("O", Modifier.weight(0.62f))
                TableHeaderCell("M", Modifier.weight(0.52f))
                TableHeaderCell("R", Modifier.weight(0.58f))
                TableHeaderCell("W", Modifier.weight(0.52f))
                TableHeaderCell("Eco", Modifier.weight(0.82f))
            }

            // 5. Current Bowler Row (1-tap to switch bowler)
            val oversText = bowlerLine?.oversFormatted(bpo) ?: "0.0"
            val maidensText = (bowlerLine?.maidens ?: 0).toString()
            val runsConcededText = (bowlerLine?.runsConceded ?: 0).toString()
            val wicketsText = (bowlerLine?.wickets ?: 0).toString()
            val econText = CricketScoringEngine.formatRate(bowlerLine?.economy(bpo) ?: 0.0)
            val bowlerMilestone = CricketCelebrations.bowlerMilestoneBadge(bowlerLine?.wickets ?: 0)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .clickable(enabled = isAuthorizedScorer) { onPickBowler() }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("crease_bowler_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(2.45f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = bowlerPlayer?.name ?: "Select Bowler",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cricketColors.boundaryFour,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (bowlerMilestone != null) {
                        Surface(
                            color = cricketColors.wicket.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = bowlerMilestone,
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.wicket,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else if (isAuthorizedScorer) {
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TableValueCell(oversText, Modifier.weight(0.62f))
                TableValueCell(maidensText, Modifier.weight(0.52f))
                TableValueCell(runsConcededText, Modifier.weight(0.58f))
                TableValueCell(
                    text = wicketsText,
                    modifier = Modifier.weight(0.52f),
                    bold = (bowlerLine?.wickets ?: 0) > 0,
                    highlightColor = if ((bowlerLine?.wickets ?: 0) > 0) cricketColors.wicket else null
                )
                TableValueCell(econText, Modifier.weight(0.82f))
            }

            // 6. Optional Integrated "This Over" Strip (matches CricHeroes / Gully Scorer!)
            if (showThisOverStrip) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 2.dp),
                    color = cricketColors.cardBorder.copy(alpha = 0.6f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                        .testTag("crease_this_over_strip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "This over:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (thisOverBalls.isEmpty()) {
                        Text(
                            text = "New over • Tap runs below",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            items(thisOverBalls, key = { it.sequence }) { ball ->
                                ballPillContent(ball)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreaseBatterRow(
    name: String,
    line: BatterMatchLine?,
    isStriker: Boolean,
    isBeginnerMode: Boolean,
    canTapToSwap: Boolean,
    rowTestTag: String,
    onClick: (() -> Unit)?,
    onRename: (() -> Unit)? = null
) {
    val cricketColors = LocalCricketColors.current
    val bgColor by animateColorAsState(
        targetValue = if (isStriker) cricketColors.liveEmerald else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        animationSpec = tween(durationMillis = 200),
        label = "batter_strike_bg"
    )
    val contentColor = if (isStriker) cricketColors.onAccentChip else MaterialTheme.colorScheme.onSurface
    val subContentColor = if (isStriker) cricketColors.onAccentChip.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isStriker) cricketColors.liveEmerald else cricketColors.cardBorder.copy(alpha = 0.65f)

    val runs = line?.runs ?: 0
    val balls = line?.balls ?: 0
    val fours = line?.fours ?: 0
    val sixes = line?.sixes ?: 0
    val sr = CricketScoringEngine.formatRate(line?.strikeRate ?: 0.0)
    val milestoneBadge = CricketCelebrations.batterMilestoneBadge(runs)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (isStriker) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { isOnStrike = isStriker }
            .testTag(rowTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Batter Name + On-Strike Badge (green = facing)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(2.45f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isStriker) contentColor else MaterialTheme.colorScheme.outlineVariant
                        )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isStriker) "$name *" else name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isStriker) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (milestoneBadge != null) {
                            Text(
                                text = milestoneBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isStriker) contentColor else cricketColors.maximumSix,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    if (isStriker) {
                        Surface(
                            color = contentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("striker_on_strike_badge")
                        ) {
                            Text(
                                text = "ON STRIKE",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    } else if (canTapToSwap && isBeginnerMode) {
                        Text(
                            text = "Tap to put on strike",
                            style = MaterialTheme.typography.labelSmall,
                            color = subContentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onRename != null && !canTapToSwap) {
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Rename $name",
                            tint = contentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Right: Aligned Cricket Scorecard Columns (R | B | 4s | 6s | SR)
            Text(
                text = runs.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.62f)
            )
            Text(
                text = balls.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isStriker) FontWeight.SemiBold else FontWeight.Normal,
                color = subContentColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.58f)
            )
            Text(
                text = fours.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = subContentColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.52f)
            )
            Text(
                text = sixes.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = subContentColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.52f)
            )
            Text(
                text = sr,
                style = MaterialTheme.typography.labelSmall,
                color = subContentColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(0.82f)
            )
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.End,
        modifier = modifier
    )
}

@Composable
private fun TableValueCell(
    text: String,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    highlightColor: androidx.compose.ui.graphics.Color? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
        color = highlightColor ?: MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = modifier
    )
}
