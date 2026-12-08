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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Match
import com.example.data.model.Player
import com.example.domain.BatterMatchLine
import com.example.domain.BowlerMatchLine
import com.example.domain.CricketCelebrations
import com.example.domain.CricketScoringEngine
import com.example.ui.theme.LocalCricketColors

val IsOnStrikeKey = SemanticsPropertyKey<Boolean>("IsOnStrike")
var SemanticsPropertyReceiver.isOnStrike by IsOnStrikeKey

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
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val bpo = match.ballsPerOver.toInt().coerceAtLeast(4)
    val canTapToSwap = isAuthorizedScorer &&
        !singleBatterSoloMode &&
        match.strikerId.isNotBlank() &&
        match.nonStrikerId.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("crease_players_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (canTapToSwap) {
                    "ON THE PITCH • GREEN = ON STRIKE (TAP BATTER TO SWAP)"
                } else {
                    "ON THE PITCH • GREEN = ON STRIKE"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isAuthorizedScorer) {
                TextButton(
                    onClick = onOpenManageNames,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Names", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Striker Batter Row (Green Background = On Strike; tap to swap strike!)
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

        // Non-Striker Batter Row (Tap to make this batter On Strike!)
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

        // Current Bowler Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(enabled = isAuthorizedScorer) { onPickBowler() }
                .padding(horizontal = 10.dp, vertical = 9.dp)
                .testTag("crease_bowler_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Bowler: ${bowlerPlayer?.name ?: "Tap to select"}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = cricketColors.boundaryFour,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val bowlerMilestone = CricketCelebrations.bowlerMilestoneBadge(bowlerLine?.wickets ?: 0)
                if (bowlerMilestone != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = cricketColors.wicket.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = bowlerMilestone,
                            style = MaterialTheme.typography.labelSmall,
                            color = cricketColors.wicket,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isAuthorizedScorer && bowlerPlayer != null) {
                    IconButton(
                        onClick = { onRenameSinglePlayer(bowlerPlayer) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Rename bowler",
                            tint = cricketColors.boundaryFour,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Text(
                text = if (bowlerLine != null) {
                    if (isBeginnerMode) {
                        "${bowlerLine.oversFormatted(bpo)} ov • ${bowlerLine.runsConceded}R • ${bowlerLine.wickets}W"
                    } else {
                        "${bowlerLine.oversFormatted(bpo)}-${bowlerLine.maidens}-${bowlerLine.runsConceded}-${bowlerLine.wickets}"
                    }
                } else if (isBeginnerMode) "0.0 ov • 0R • 0W" else "0.0-0-0-0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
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
        targetValue = if (isStriker) cricketColors.liveEmerald else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = 220),
        label = "batter_strike_bg"
    )
    val contentColor = if (isStriker) cricketColors.onAccentChip else MaterialTheme.colorScheme.onSurface
    val subContentColor = if (isStriker) cricketColors.onAccentChip.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isStriker) cricketColors.liveEmerald else cricketColors.cardBorder

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (isStriker) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { isOnStrike = isStriker }
            .testTag(rowTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (isStriker) contentColor else MaterialTheme.colorScheme.outlineVariant
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isStriker) "$name *" else name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isStriker) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isStriker) {
                            Surface(
                                color = contentColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("striker_on_strike_badge")
                            ) {
                                Text(
                                    text = "🏏 ON STRIKE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (canTapToSwap) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = subContentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isStriker) "Tap to swap strike" else "Tap to put on strike",
                                style = MaterialTheme.typography.labelSmall,
                                color = subContentColor
                            )
                        }
                    }
                }
                if (onRename != null) {
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Rename $name",
                            tint = contentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            val runs = line?.runs ?: 0
            val balls = line?.balls ?: 0
            val sr = line?.strikeRate ?: 0.0
            val milestoneBadge = CricketCelebrations.batterMilestoneBadge(runs)
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isBeginnerMode) {
                        "$runs runs ($balls balls)"
                    } else {
                        "$runs ($balls) • SR ${CricketScoringEngine.formatRate(sr)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor
                )
                if (milestoneBadge != null) {
                    Text(
                        text = milestoneBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isStriker) contentColor else LocalCricketColors.current.maximumSix,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
