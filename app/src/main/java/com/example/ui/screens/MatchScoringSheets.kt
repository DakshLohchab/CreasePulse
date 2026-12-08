package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.Player
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryInput
import com.example.ui.components.WagonWheelCanvas

@Composable
fun WagonWheelCaptureDialog(
    runsOffBat: Int,
    onDismiss: () -> Unit,
    onConfirmZone: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tap Shot Direction ($runsOffBat run${if (runsOffBat == 1) "" else "s"})",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tap any field sector for real-time Wagon Wheel analytics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                WagonWheelCanvas(onSectorSelected = { sector -> onConfirmZone(sector) })
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = CricketScoringEngine.shotZoneLabels.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmZone(-1) }) {
                Text("Skip Zone")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel Ball")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WicketDetailsDialog(
    isFreeHit: Boolean,
    striker: Player?,
    nonStriker: Player?,
    fieldingSquad: List<Player>,
    isBeginnerMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmWicket: (DeliveryInput) -> Unit
) {
    val allowedTypes = remember(isFreeHit) {
        if (isFreeHit) listOf(DismissalType.RUN_OUT, DismissalType.RETIRED_HURT, DismissalType.RETIRED_OUT)
        else DismissalType.entries.filter { it != DismissalType.NONE }
    }
    var dismissalType by remember { mutableStateOf(allowedTypes.first()) }
    var dismissedPlayerId by remember { mutableStateOf(striker?.id.orEmpty()) }
    var fielderId by remember { mutableStateOf("") }
    var runsBeforeRunOut by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Wicket (OUT)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isFreeHit) {
                    Text(
                        text = "FREE HIT ACTIVE: Only Run Out or Retired allowed!",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (isBeginnerMode) {
                    val tip = when (dismissalType) {
                        DismissalType.BOWLED -> "Bowled: The ball hit the stumps directly."
                        DismissalType.CAUGHT -> "Caught: A fielder caught the ball before it bounced."
                        DismissalType.LBW -> "LBW: The ball hit the batter's leg in front of the stumps."
                        DismissalType.RUN_OUT -> "Run Out: Fielder broke the stumps while batters were running."
                        DismissalType.STUMPED -> "Stumped: Wicketkeeper broke the stumps while batter stepped out."
                        DismissalType.HIT_WICKET -> "Hit Wicket: Batter accidentally hit their own stumps."
                        DismissalType.RETIRED_HURT -> "Retired Hurt: Injured batter leaves (NOT a wicket; can return to bat later!)."
                        DismissalType.RETIRED_OUT -> "Retired Out: Tactical exit without injury (counts as a wicket; no bowler credit)."
                        DismissalType.NONE -> ""
                    }
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text("How did the batter get out?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedTypes.forEach { dt ->
                        FilterChip(
                            selected = dismissalType == dt,
                            onClick = { dismissalType = dt },
                            label = { Text(dt.label) }
                        )
                    }
                }

                if (dismissalType == DismissalType.RUN_OUT && nonStriker != null && striker != null) {
                    Text("Which batter was Run Out?", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = dismissedPlayerId == striker.id,
                            onClick = { dismissedPlayerId = striker.id },
                            label = { Text("${striker.name} (Striker)") }
                        )
                        FilterChip(
                            selected = dismissedPlayerId == nonStriker.id,
                            onClick = { dismissedPlayerId = nonStriker.id },
                            label = { Text(nonStriker.name) }
                        )
                    }
                    Text("Completed Runs Before Run Out", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2).forEach { r ->
                            FilterChip(
                                selected = runsBeforeRunOut == r,
                                onClick = { runsBeforeRunOut = r },
                                label = { Text("$r") }
                            )
                        }
                    }
                }

                if (dismissalType in setOf(DismissalType.CAUGHT, DismissalType.STUMPED, DismissalType.RUN_OUT)) {
                    Text("Who caught / fielded the ball? (Optional)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = fielderId.isBlank(),
                            onClick = { fielderId = "" },
                            label = { Text("Skip") }
                        )
                        fieldingSquad.forEach { f ->
                            FilterChip(
                                selected = fielderId == f.id,
                                onClick = { fielderId = f.id },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmWicket(
                        DeliveryInput(
                            runsOffBat = if (dismissalType == DismissalType.RUN_OUT) runsBeforeRunOut else 0,
                            isWicket = true,
                            dismissalType = dismissalType,
                            dismissedPlayerId = dismissedPlayerId,
                            fielderId = fielderId
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Confirm OUT", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtrasDetailsDialog(
    initialType: ExtraType,
    isBeginnerMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmExtra: (DeliveryInput) -> Unit
) {
    var extraType by remember { mutableStateOf(initialType) }
    var extraRuns by remember { mutableIntStateOf(if (initialType == ExtraType.BYE || initialType == ExtraType.LEG_BYE) 1 else 0) }
    var runsOffBat by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Extra Runs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isBeginnerMode) {
                    val helper = when (extraType) {
                        ExtraType.WIDE -> "Wide (WD): Ball bowled too wide to hit. Adds +1 penalty run & ball is re-bowled."
                        ExtraType.NO_BALL -> "No-Ball (NB): Illegal delivery. Adds +1 penalty run, any runs hit off the bat, & triggers a FREE HIT next ball!"
                        ExtraType.BYE -> "Bye (B): Batter missed the ball,wicketkeeper missed it too, and batters ran."
                        ExtraType.LEG_BYE -> "Leg-Bye (LB): Ball hit the batter's body/pad (not bat) and batters ran."
                        ExtraType.PENALTY -> "Penalty (+5): Umpire awards 5 penalty runs."
                        ExtraType.NONE -> ""
                    }
                    Text(
                        text = helper,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text("Extra Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ExtraType.WIDE to "Wide (WD)",
                        ExtraType.NO_BALL to "No-Ball (NB)",
                        ExtraType.BYE to "Bye (B)",
                        ExtraType.LEG_BYE to "Leg-Bye (LB)",
                        ExtraType.PENALTY to "Penalty (+5)"
                    ).forEach { (et, label) ->
                        FilterChip(
                            selected = extraType == et,
                            onClick = {
                                extraType = et
                                if ((et == ExtraType.BYE || et == ExtraType.LEG_BYE) && extraRuns == 0) {
                                    extraRuns = 1
                                }
                            },
                            label = { Text(if (isBeginnerMode) label else et.shortLabel) }
                        )
                    }
                }

                if (extraType == ExtraType.NO_BALL) {
                    Text("Did the batter hit runs off the bat on this No-Ball?", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2, 3, 4, 6).forEach { r ->
                            FilterChip(
                                selected = runsOffBat == r,
                                onClick = { runsOffBat = r },
                                label = { Text("$r") }
                            )
                        }
                    }
                }

                if (extraType != ExtraType.PENALTY) {
                    Text(
                        text = if (extraType == ExtraType.WIDE || extraType == ExtraType.NO_BALL) {
                            "Extra Overthrows / Additional Runs Ran"
                        } else {
                            "How many Bye / Leg-Bye runs were run?"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val range = if (extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) listOf(1, 2, 3, 4) else listOf(0, 1, 2, 3, 4)
                        range.forEach { r ->
                            FilterChip(
                                selected = extraRuns == r,
                                onClick = { extraRuns = r },
                                label = { Text("+$r") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmExtra(
                        DeliveryInput(
                            runsOffBat = if (extraType == ExtraType.NO_BALL) runsOffBat else 0,
                            extraType = extraType,
                            additionalExtraRuns = if (extraType == ExtraType.PENALTY) 0 else extraRuns
                        )
                    )
                }
            ) {
                Text("Record ${extraType.shortLabel}", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SelectPlayerDialog(
    title: String,
    candidates: List<Player>,
    previousBowler: Player? = null,
    onRenamePlayer: ((Player) -> Unit)? = null,
    onAddNewPlayer: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var quickAddName by remember { mutableStateOf("") }
    var showQuickAdd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (previousBowler != null) {
                    Button(
                        onClick = { onSelect(previousBowler.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bowl Again: ${previousBowler.name} (Gully Rule)", fontWeight = FontWeight.Bold)
                    }
                }

                if (onRenamePlayer != null) {
                    Text(
                        text = "Tip: Tap a player's name to select them, or tap the Edit pencil icon to rename auto-generated players.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (candidates.isEmpty()) {
                    Text("No available players remaining in this squad. Add a player below:")
                } else {
                    candidates.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onSelect(p.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (onRenamePlayer != null) {
                                IconButton(
                                    onClick = { onRenamePlayer(p) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Rename ${p.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onAddNewPlayer != null) {
                    if (!showQuickAdd && candidates.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showQuickAdd = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add New Friend to Team")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = quickAddName,
                                onValueChange = { quickAddName = it },
                                label = { Text("New Player Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (quickAddName.trim().isNotBlank()) {
                                        onAddNewPlayer(quickAddName.trim())
                                        quickAddName = ""
                                    }
                                },
                                enabled = quickAddName.trim().isNotBlank()
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecondInningsSetupDialog(
    battingSquad: List<Player>,
    bowlingSquad: List<Player>,
    targetRuns: Long,
    singleBatterSoloMode: Boolean = false,
    onRenamePlayer: ((Player) -> Unit)? = null,
    onDismiss: () -> Unit,
    onStart: (strikerId: String, nonStrikerId: String, bowlerId: String) -> Unit
) {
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
        title = { Text("Start 2nd Innings • Target $targetRuns") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Opening Striker", style = MaterialTheme.typography.labelLarge)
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
                            label = { Text(p.name) },
                            trailingIcon = if (onRenamePlayer != null) {
                                {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Rename ${p.name}",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onRenamePlayer(p) }
                                    )
                                }
                            } else null
                        )
                    }
                }
                if (!singleBatterSoloMode) {
                    Text("Opening Non-Striker", style = MaterialTheme.typography.labelLarge)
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
                Text("Opening Bowler", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bowlingSquad.forEach { p ->
                        FilterChip(
                            selected = bowlerId == p.id,
                            onClick = { bowlerId = p.id },
                            label = { Text(p.name) },
                            trailingIcon = if (onRenamePlayer != null) {
                                {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Rename ${p.name}",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onRenamePlayer(p) }
                                    )
                                }
                            } else null
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStart(strikerId, if (singleBatterSoloMode) "" else nonStrikerId, bowlerId) },
                enabled = valid
            ) {
                Text("Begin Chase", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
