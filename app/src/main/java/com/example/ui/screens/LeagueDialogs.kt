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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FormatPreset
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateLeagueDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        season: String,
        preset: FormatPreset,
        overs: Int,
        playersPerSide: Int,
        lastManBatting: Boolean,
        wideRuns: Int,
        noBallRuns: Int,
        rebowlExtras: Boolean,
        scorerPin: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var season by remember { mutableStateOf("2026") }
    var preset by remember { mutableStateOf(FormatPreset.T20) }
    var overs by remember { mutableIntStateOf(FormatPreset.T20.defaultOvers) }
    var playersPerSide by remember { mutableIntStateOf(FormatPreset.T20.defaultPlayers) }
    var lastManBatting by remember { mutableStateOf(FormatPreset.T20.defaultLastMan) }
    var wideRuns by remember { mutableIntStateOf(1) }
    var noBallRuns by remember { mutableIntStateOf(1) }
    var rebowlExtras by remember { mutableStateOf(true) }
    var scorerPin by remember { mutableStateOf((1000 + Random.nextInt(9000)).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Local League", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("League Name") },
                    placeholder = { Text("e.g. Sunday Turf Premier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("league_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = season,
                        onValueChange = { season = it },
                        label = { Text("Season") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scorerPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) scorerPin = it },
                        label = { Text("4-Digit Scorer PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("scorer_pin_input")
                    )
                }
                Text(
                    text = "Share the 4-digit Scorer PIN with captains so any teammate can rescue scoring if your phone battery dies.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Format Preset", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FormatPreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = {
                                preset = p
                                overs = p.defaultOvers
                                playersPerSide = p.defaultPlayers
                                lastManBatting = p.defaultLastMan
                            },
                            label = { Text(p.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Overs / Innings: $overs", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 10, 15, 20).forEach { opt ->
                            FilterChip(
                                selected = overs == opt,
                                onClick = { overs = opt },
                                label = { Text("$opt") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Players / Side: $playersPerSide", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 8, 11).forEach { opt ->
                            FilterChip(
                                selected = playersPerSide == opt,
                                onClick = { playersPerSide = opt },
                                label = { Text("$opt") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Last-Man Batting", style = MaterialTheme.typography.bodyLarge)
                        Text("Allow final batter to bat solo (box/turf)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = lastManBatting, onCheckedChange = { lastManBatting = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Re-bowl Wides & No-Balls", style = MaterialTheme.typography.bodyLarge)
                        Text("Extra ball bowled on WD / NB", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = rebowlExtras, onCheckedChange = { rebowlExtras = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Wide / NB Penalty", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2).forEach { r ->
                            FilterChip(
                                selected = wideRuns == r,
                                onClick = {
                                    wideRuns = r
                                    noBallRuns = r
                                },
                                label = { Text("$r run${if (r > 1) "s" else ""}") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name,
                        season,
                        preset,
                        overs,
                        playersPerSide,
                        lastManBatting,
                        wideRuns,
                        noBallRuns,
                        rebowlExtras,
                        scorerPin.padStart(4, '0')
                    )
                },
                enabled = name.trim().length >= 2 && scorerPin.length == 4 && !isBusy,
                modifier = Modifier.testTag("confirm_create_league_button")
            ) {
                Text(if (isBusy) "Creating..." else "Create League")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun JoinLeagueDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join League via Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter the 6-character League Join Code to sync live scorecards, NRR standings, and player stats in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(8) },
                    label = { Text("Join Code") },
                    placeholder = { Text("e.g. TRP482") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4 && !isBusy,
                modifier = Modifier.testTag("confirm_join_league_button")
            ) {
                Text(if (isBusy) "Joining..." else "Join League")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ScorerTakeoverDialog(
    isBusy: Boolean,
    currentScorerName: String,
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Take Over Live Scoring") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (currentScorerName.isNotBlank()) {
                        "Currently scored by $currentScorerName. If their phone switched off or lost battery, enter the 4-digit League Scorer PIN to resume scoring immediately on the exact ball."
                    } else {
                        "Enter the 4-digit League Scorer PIN to unlock live ball-by-ball scoring."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4-Digit Scorer PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("takeover_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitPin(pin) },
                enabled = pin.length == 4 && !isBusy,
                modifier = Modifier.testTag("confirm_takeover_button")
            ) {
                Text(if (isBusy) "Unlocking..." else "Take Over Scoring")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddTeamDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAdd: (name: String, shortCode: String, colorHex: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var shortCode by remember { mutableStateOf("") }
    val palette = listOf("#10E88A", "#38BDF8", "#F59E0B", "#EF4444", "#A78BFA", "#FB7185")
    var selectedHex by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add League Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (shortCode.isBlank() || shortCode == name.dropLast(1).take(3).uppercase()) {
                            shortCode = it.filter(Char::isLetterOrDigit).take(3).uppercase()
                        }
                    },
                    label = { Text("Team Name") },
                    placeholder = { Text("e.g. Metro Strikers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_name_input")
                )
                OutlinedTextField(
                    value = shortCode,
                    onValueChange = { shortCode = it.uppercase().take(4) },
                    label = { Text("Short Code (2-4 letters)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_short_input")
                )
                Text("Jersey Accent", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedHex == hex) 3.dp else 1.dp,
                                    color = if (selectedHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, shortCode, selectedHex) },
                enabled = name.trim().length >= 2 && shortCode.trim().length >= 2 && !isBusy,
                modifier = Modifier.testTag("confirm_add_team_button")
            ) {
                Text(if (isBusy) "Saving..." else "Add Team")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPlayerDialog(
    teams: List<Team>,
    initialTeamId: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAdd: (teamId: String, name: String, role: PlayerRole) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedTeamId by remember { mutableStateOf(initialTeamId ?: teams.firstOrNull()?.id.orEmpty()) }
    var role by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Squad Player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Player Name") },
                    placeholder = { Text("e.g. Aarav Sharma") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("player_name_input")
                )
                Text("Select Team", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.forEach { team ->
                        FilterChip(
                            selected = selectedTeamId == team.id,
                            onClick = { selectedTeamId = team.id },
                            label = { Text(team.shortCode) }
                        )
                    }
                }
                Text("Player Role", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(selectedTeamId, name, role) },
                enabled = name.isNotBlank() && selectedTeamId.isNotBlank() && !isBusy,
                modifier = Modifier.testTag("confirm_add_player_button")
            ) {
                Text(if (isBusy) "Saving..." else "Add Player")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewMatchWizardDialog(
    teams: List<Team>,
    players: List<Player>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onStartMatch: (
        teamA: Team,
        teamB: Team,
        tossWinnerId: String,
        tossDecision: String,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String
    ) -> Unit
) {
    var teamA by remember { mutableStateOf(teams.getOrNull(0)) }
    var teamB by remember { mutableStateOf(teams.getOrNull(1)) }
    var tossWinnerId by remember { mutableStateOf(teamA?.id.orEmpty()) }
    var tossDecision by remember { mutableStateOf("bat") }

    val battingTeam = remember(teamA, teamB, tossWinnerId, tossDecision) {
        if (teamA == null || teamB == null) null
        else if ((tossWinnerId == teamA?.id && tossDecision == "bat") || (tossWinnerId == teamB?.id && tossDecision == "bowl")) teamA
        else teamB
    }
    val bowlingTeam = remember(teamA, teamB, battingTeam) {
        if (battingTeam?.id == teamA?.id) teamB else teamA
    }

    val battingSquad = remember(players, battingTeam) {
        players.filter { it.teamId == battingTeam?.id }
    }
    val bowlingSquad = remember(players, bowlingTeam) {
        players.filter { it.teamId == bowlingTeam?.id }
    }

    var strikerId by remember(battingSquad) { mutableStateOf(battingSquad.getOrNull(0)?.id.orEmpty()) }
    var nonStrikerId by remember(battingSquad) { mutableStateOf(battingSquad.getOrNull(1)?.id.orEmpty()) }
    var bowlerId by remember(bowlingSquad) { mutableStateOf(bowlingSquad.getOrNull(0)?.id.orEmpty()) }

    val canStart = teamA != null && teamB != null && teamA?.id != teamB?.id &&
        strikerId.isNotBlank() && nonStrikerId.isNotBlank() && strikerId != nonStrikerId && bowlerId.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Live Match") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Team A", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.forEach { t ->
                        FilterChip(
                            selected = teamA?.id == t.id,
                            onClick = {
                                teamA = t
                                if (tossWinnerId.isBlank() || (tossWinnerId != t.id && tossWinnerId != teamB?.id)) {
                                    tossWinnerId = t.id
                                }
                            },
                            label = { Text(t.name) }
                        )
                    }
                }
                Text("Team B", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.filter { it.id != teamA?.id }.forEach { t ->
                        FilterChip(
                            selected = teamB?.id == t.id,
                            onClick = { teamB = t },
                            label = { Text(t.name) }
                        )
                    }
                }

                if (teamA != null && teamB != null) {
                    Text("Toss Winner & Choice", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(teamA!!, teamB!!).forEach { t ->
                            FilterChip(
                                selected = tossWinnerId == t.id,
                                onClick = { tossWinnerId = t.id },
                                label = { Text(t.shortCode) }
                            )
                        }
                        FilterChip(
                            selected = tossDecision == "bat",
                            onClick = { tossDecision = "bat" },
                            label = { Text("Bat") }
                        )
                        FilterChip(
                            selected = tossDecision == "bowl",
                            onClick = { tossDecision = "bowl" },
                            label = { Text("Bowl") }
                        )
                    }

                    Text("Opening Striker (${battingTeam?.shortCode})", style = MaterialTheme.typography.labelLarge)
                    if (battingSquad.size < 2) {
                        Text(
                            "Add at least 2 players to ${battingTeam?.name} before starting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            battingSquad.forEach { p ->
                                FilterChip(
                                    selected = strikerId == p.id,
                                    onClick = {
                                        strikerId = p.id
                                        if (nonStrikerId == p.id) {
                                            nonStrikerId = battingSquad.firstOrNull { it.id != p.id }?.id.orEmpty()
                                        }
                                    },
                                    label = { Text(p.name) }
                                )
                            }
                        }
                        Text("Opening Non-Striker (${battingTeam?.shortCode})", style = MaterialTheme.typography.labelLarge)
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

                    Text("Opening Bowler (${bowlingTeam?.shortCode})", style = MaterialTheme.typography.labelLarge)
                    if (bowlingSquad.isEmpty()) {
                        Text(
                            "Add at least 1 player to ${bowlingTeam?.name} before starting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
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
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = teamA ?: return@Button
                    val b = teamB ?: return@Button
                    onStartMatch(a, b, tossWinnerId, tossDecision, strikerId, nonStrikerId, bowlerId)
                },
                enabled = canStart && !isBusy,
                modifier = Modifier.testTag("confirm_start_match_button")
            ) {
                Text(if (isBusy) "Starting..." else "Play Ball!")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
