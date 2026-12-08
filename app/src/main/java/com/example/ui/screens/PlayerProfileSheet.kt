package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.domain.CricketScoringEngine
import com.example.ui.components.FormSparkline
import com.example.ui.components.WagonWheelCanvas
import com.example.ui.theme.LocalCricketColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerProfileSheet(
    player: Player,
    team: Team?,
    ballsPerOver: Int = 6,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cricketColors = LocalCricketColors.current
    val role = PlayerRole.fromWire(player.role)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = player.name.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${team?.shortCode ?: "TEAM"} • ${role.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = cricketColors.maximumSix.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = cricketColors.maximumSix,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${player.mvpRounded} MVP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cricketColors.maximumSix
                                    )
                                }
                            }
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close player profile")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "BATTING CAREER",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile("RUNS", player.runs.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatTile("AVG", CricketScoringEngine.formatRate(player.battingAverage), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("SR", CricketScoringEngine.formatRate(player.strikeRate), cricketColors.boundaryFour, Modifier.weight(1f))
                StatTile("HS", "${player.highestScore}${if (player.highestScoreNotOut) "*" else ""}", cricketColors.maximumSix, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile("MAT", player.matchesPlayed.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("4s / 6s", "${player.fours} / ${player.sixes}", cricketColors.boundaryFour, Modifier.weight(1f))
                StatTile("50s / 100s", "${player.fifties} / ${player.hundreds}", cricketColors.maximumSix, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "BOWLING & FIELDING",
                style = MaterialTheme.typography.labelMedium,
                color = cricketColors.purpleCap
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile("WKTS", player.wickets.toString(), cricketColors.wicket, Modifier.weight(1f))
                StatTile("OVERS", player.oversBowledFormatted(ballsPerOver), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("ECON", CricketScoringEngine.formatRate(player.bowlingEconomy), cricketColors.purpleCap, Modifier.weight(1f))
                StatTile("BEST", player.bestBowlingFormatted, cricketColors.maximumSix, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile("CATCHES", player.catches.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("RUN OUTS", player.runOuts.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("STUMPINGS", player.stumpings.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "RECENT INNINGS FORM",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            FormSparkline(recentRuns = player.recentRuns)

            if (player.shotZones.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "CAREER SCORING ZONES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WagonWheelCanvas(zoneCounts = player.shotZones)
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
