package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.Player
import com.example.domain.CricketCalculators
import com.example.ui.theme.LocalCricketColors
import kotlin.math.roundToInt

@Composable
fun DlsCalculatorDialog(
    match: Match,
    canApplyToMatch: Boolean,
    onApplyDlsTarget: (revisedTarget: Long, revisedOvers: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    val origMax = (if (match.dlsOriginalOvers > 0L) match.dlsOriginalOvers else match.oversPerInnings)
        .toInt().coerceAtLeast(2)
    val oversBowledSoFar = if (match.currentInnings == 2L) {
        match.innings2LegalBalls.toDouble() / match.ballsPerOver.coerceAtLeast(1L).toDouble()
    } else 0.0
    val minRevOvers = oversBowledSoFar.toInt().coerceAtLeast(1).coerceAtMost(origMax)

    var revisedOversFloat by remember(match.oversPerInnings) {
        mutableFloatStateOf(match.oversPerInnings.toFloat().coerceIn(minRevOvers.toFloat(), origMax.toFloat()))
    }
    var wicketsLost by remember(match.innings2Wickets) {
        mutableIntStateOf(if (match.currentInnings == 2L) match.innings2Wickets.toInt().coerceIn(0, 9) else 0)
    }

    val revisedOversInt = revisedOversFloat.roundToInt().coerceIn(minRevOvers, origMax)
    val dls = remember(match.innings1Runs, origMax, revisedOversInt, oversBowledSoFar, wicketsLost) {
        CricketCalculators.calculateDlsTarget(
            team1Runs = match.innings1Runs,
            originalMaxOvers = origMax,
            revisedTeam2Overs = revisedOversInt,
            team2OversBowledSoFar = oversBowledSoFar,
            team2WicketsLostAtInterruption = wicketsLost
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Cloud, contentDescription = null, tint = cricketColors.boundaryFour)
                Spacer(modifier = Modifier.width(8.dp))
                Text("DLS Rain-Target Calculator")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1st Innings Score: ${match.innings1Runs} runs in $origMax overs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Revised Team 2 Overs: $revisedOversInt / $origMax",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (origMax > minRevOvers) {
                        Slider(
                            value = revisedOversFloat,
                            onValueChange = { revisedOversFloat = it },
                            valueRange = minRevOvers.toFloat()..origMax.toFloat(),
                            steps = (origMax - minRevOvers - 1).coerceAtLeast(0)
                        )
                    }
                    Text(
                        text = "Team 2 Wickets Lost at Interruption: $wicketsLost",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = wicketsLost.toFloat(),
                        onValueChange = { wicketsLost = it.roundToInt().coerceIn(0, 9) },
                        valueRange = 0f..9f,
                        steps = 8
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("REVISED DLS RESULT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Revised Target: ${dls.revisedTargetRuns} runs in $revisedOversInt ov",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Par Score (Tie): ${dls.parScore} • Team 2 Resource: ${String.format(java.util.Locale.US, "%.1f", dls.team2ResourcePct)}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (canApplyToMatch && match.currentInnings == 2L) {
                Button(
                    onClick = {
                        onApplyDlsTarget(dls.revisedTargetRuns, revisedOversInt.toLong())
                        onDismiss()
                    },
                    modifier = Modifier.testTag("apply_dls_target_button")
                ) {
                    Text("Apply Target (${dls.revisedTargetRuns})", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Done")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperOverSetupDialog(
    match: Match,
    players: List<Player>,
    singleBatterSoloMode: Boolean = false,
    onStartSuperOver: (strikerId: String, nonStrikerId: String, bowlerId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    // Team batting 2nd in the tied match bats 1st in the Super Over (ICC rule)
    val firstSoBattingTeamId = match.innings2TeamId.ifBlank { match.teamBId }
    val firstSoBowlingTeamId = match.innings1TeamId.ifBlank { match.teamAId }
    val battingTeamName = if (firstSoBattingTeamId == match.teamAId) match.teamAName else match.teamBName
    val bowlingTeamName = if (firstSoBowlingTeamId == match.teamAId) match.teamAName else match.teamBName

    val battingSquad = remember(players, firstSoBattingTeamId) { players.filter { it.teamId == firstSoBattingTeamId } }
    val bowlingSquad = remember(players, firstSoBowlingTeamId) { players.filter { it.teamId == firstSoBowlingTeamId } }

    var strikerId by remember(battingSquad) { mutableStateOf(battingSquad.getOrNull(0)?.id.orEmpty()) }
    var nonStrikerId by remember(battingSquad, singleBatterSoloMode) {
        mutableStateOf(if (singleBatterSoloMode) "" else battingSquad.getOrNull(1)?.id.orEmpty())
    }
    var bowlerId by remember(bowlingSquad) { mutableStateOf(bowlingSquad.getOrNull(0)?.id.orEmpty()) }

    val valid = strikerId.isNotBlank() &&
        (singleBatterSoloMode || (nonStrikerId.isNotBlank() && strikerId != nonStrikerId)) &&
        bowlerId.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FlashOn, contentDescription = null, tint = cricketColors.maximumSix)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Super Over Tie-Breaker")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1 Over per side • Max 2 Wickets (ICC Super Over rule). $battingTeamName bats 1st vs $bowlingTeamName.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("$battingTeamName — Opening Striker", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    battingSquad.forEach { p ->
                        FilterChip(
                            selected = strikerId == p.id,
                            onClick = {
                                strikerId = p.id
                                if (!singleBatterSoloMode && nonStrikerId == p.id) {
                                    nonStrikerId = battingSquad.firstOrNull { it.id != p.id }?.id.orEmpty()
                                }
                            },
                            label = { Text(p.name) }
                        )
                    }
                }
                if (!singleBatterSoloMode) {
                    Text("$battingTeamName — Non-Striker", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        battingSquad.filter { it.id != strikerId }.forEach { p ->
                            FilterChip(
                                selected = nonStrikerId == p.id,
                                onClick = { nonStrikerId = p.id },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }
                Text("$bowlingTeamName — Super Over Bowler", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bowlingSquad.forEach { p ->
                        FilterChip(
                            selected = bowlerId == p.id,
                            onClick = { bowlerId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onStartSuperOver(strikerId, if (singleBatterSoloMode) "" else nonStrikerId, bowlerId)
                    onDismiss()
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cricketColors.maximumSix,
                    contentColor = cricketColors.onAccentChip
                ),
                modifier = Modifier.testTag("confirm_super_over_button")
            ) {
                Text("Start Super Over", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ShareScorecardDialog(
    match: Match,
    innings1: InningsDoc?,
    innings2: InningsDoc?,
    playersById: Map<String, Player>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cricketColors = LocalCricketColors.current
    val summaryText = remember(match, innings1, innings2, playersById) {
        CricketCalculators.buildShareableTextSummary(match, innings1, innings2, playersById)
    }
    var shareError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Match Scorecard")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (shareError != null) {
                    Text(
                        text = shareError ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        CricketCalculators.renderAndShareScorecardImage(
                            context = context,
                            match = match,
                            innings1 = innings1,
                            innings2 = innings2,
                            playersById = playersById,
                            isDarkStyle = cricketColors.isDark
                        ).onSuccess { intent ->
                            context.startActivity(Intent.createChooser(intent, "Share Scorecard Image"))
                            onDismiss()
                        }.onFailure { err ->
                            shareError = err.localizedMessage ?: "Failed to generate scorecard image"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("share_scorecard_image_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Scorecard PNG Image", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val textIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, summaryText)
                        }
                        context.startActivity(Intent.createChooser(textIntent, "Share Text Summary"))
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("share_scorecard_text_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share WhatsApp / Text Summary")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
