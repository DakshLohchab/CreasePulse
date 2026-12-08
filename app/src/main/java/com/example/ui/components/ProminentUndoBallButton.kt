package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.ui.theme.LocalCricketColors

fun formatLastBallUndoSummary(ball: BallEvent): String {
    val ballTag = "Ball ${ball.overNumber}.${ball.ballInOver}"
    val extra = ExtraType.fromWire(ball.extraType)
    val eventText = when {
        ball.isWicket -> {
            val dismissal = DismissalType.fromWire(ball.dismissalType).label
            "OUT ☝️ ($dismissal)"
        }
        extra == ExtraType.WIDE -> "Wide 🙅 (+${ball.totalBallRuns})"
        extra == ExtraType.NO_BALL -> "No-Ball 🚨 (+${ball.totalBallRuns})"
        extra == ExtraType.PENALTY -> "+5 Penalty Runs"
        extra == ExtraType.BYE -> "Bye (+${ball.totalBallRuns})"
        extra == ExtraType.LEG_BYE -> "Leg-Bye (+${ball.totalBallRuns})"
        ball.runsOffBat >= 6L -> "6 🚀 SIX"
        ball.runsOffBat == 4L -> "4 ⚡ FOUR"
        ball.runsOffBat == 0L -> "0 Dot Ball"
        else -> "${ball.runsOffBat} Run${if (ball.runsOffBat == 1L) "" else "s"}"
    }
    return "$ballTag • $eventText"
}

@Composable
fun ProminentUndoBallButton(
    lastBall: BallEvent?,
    isCommitting: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    headline: String = "UNDO LAST BALL"
) {
    val cricketColors = LocalCricketColors.current
    val canUndo = lastBall != null && !isCommitting
    val accent = cricketColors.wicket

    val containerColor = if (canUndo) {
        accent.copy(alpha = if (cricketColors.isDark) 0.18f else 0.11f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (canUndo) {
        accent.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val subtitle = if (lastBall != null) {
        "Revert: ${formatLastBallUndoSummary(lastBall)}"
    } else {
        "No balls bowled yet in this innings"
    }

    Surface(
        onClick = onUndo,
        enabled = canUndo,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (canUndo) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (canUndo) 3.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics {
                contentDescription = if (lastBall != null) {
                    "Undo last ball: ${formatLastBallUndoSummary(lastBall)}"
                } else {
                    "Undo last ball disabled, no balls bowled yet"
                }
            }
            .testTag("prominent_undo_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (canUndo) accent else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    tint = if (canUndo) cricketColors.onAccentChip else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canUndo) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (canUndo) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("prominent_undo_last_ball_summary")
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (canUndo) accent else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = if (isCommitting) "..." else "UNDO",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canUndo) cricketColors.onAccentChip else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
