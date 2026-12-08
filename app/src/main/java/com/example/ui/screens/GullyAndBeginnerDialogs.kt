package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.local.AuthMethodType
import com.example.data.local.GullyMatchRules
import com.example.data.local.LocalUserProfile
import com.example.data.local.SavedSquadPlayer
import com.example.data.local.SavedTeamSquad
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.ui.components.shortRoleLabel
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalCricketColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GullyQuickMatchWizardDialog(
    savedSquads: List<SavedTeamSquad> = emptyList(),
    onOpenSquadsManager: () -> Unit = {},
    onSaveTeamsAsSquads: (
        teamAName: String,
        teamAShort: String,
        teamAPlayers: List<SavedSquadPlayer>,
        teamBName: String,
        teamBShort: String,
        teamBPlayers: List<SavedSquadPlayer>
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDismiss: () -> Unit,
    onStartGullyMatch: (GullyMatchRules) -> Unit
) {
    val cricketColors = LocalCricketColors.current
    var matchTitle by remember { mutableStateOf("Sunday Pickup Match") }
    var teamAName by remember { mutableStateOf("Sunday Strikers") }
    var teamBName by remember { mutableStateOf("Gully Titans") }
    var oversPerInnings by remember { mutableIntStateOf(6) }
    var customOversText by remember { mutableStateOf("6") }
    var ballsPerOver by remember { mutableIntStateOf(6) }
    var playersPerSide by remember { mutableIntStateOf(6) }
    var singleBatterSoloMode by remember { mutableStateOf(false) }
    var lastManBatting by remember { mutableStateOf(true) }
    var allowConsecutiveBowler by remember { mutableStateOf(true) }
    var declaredOneRunWallEnabled by remember { mutableStateOf(true) }
    var rebowlExtras by remember { mutableStateOf(true) }
    var wideRuns by remember { mutableIntStateOf(1) }
    var tossWinnerSide by remember { mutableStateOf("A") }
    var tossDecision by remember { mutableStateOf("bat") }
    var customizePlayerNamesNow by remember { mutableStateOf(false) }
    var saveCustomTeamsForFuture by remember { mutableStateOf(false) }

    // Pre-defined Saved Squad selection state (Team A & Team B)
    var selectedSquadAId by remember { mutableStateOf<String?>(null) }
    var selectedSquadBId by remember { mutableStateOf<String?>(null) }
    val selectedPlayerIdsA = remember { mutableStateListOf<String>() }
    val selectedPlayerIdsB = remember { mutableStateListOf<String>() }

    val selectedSquadA = savedSquads.firstOrNull { it.id == selectedSquadAId }
    val selectedSquadB = savedSquads.firstOrNull { it.id == selectedSquadBId }

    val teamAPlayerNames = remember {
        mutableStateListOf(
            "SUN Player 1", "SUN Player 2", "SUN Player 3", "SUN Player 4",
            "SUN Player 5", "SUN Player 6", "SUN Player 7", "SUN Player 8",
            "SUN Player 9", "SUN Player 10", "SUN Player 11"
        )
    }
    val teamBPlayerNames = remember {
        mutableStateListOf(
            "GUL Player 1", "GUL Player 2", "GUL Player 3", "GUL Player 4",
            "GUL Player 5", "GUL Player 6", "GUL Player 7", "GUL Player 8",
            "GUL Player 9", "GUL Player 10", "GUL Player 11"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gully & Sunday Match Setup", style = MaterialTheme.typography.titleLarge)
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
                    text = "Start in 10 seconds with auto-named players, or customize team & player names right here (or anytime during the live match!).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick Format Presets
                Text("Quick Format Preset", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("Gully 5 Ov", 5, 6),
                        Triple("Box 6 Ov", 6, 6),
                        Triple("Sunday T10", 10, 8),
                        Triple("Sunday T20", 20, 11)
                    ).forEach { (label, ov, pCount) ->
                        FilterChip(
                            selected = oversPerInnings == ov && playersPerSide == pCount,
                            onClick = {
                                oversPerInnings = ov
                                customOversText = ov.toString()
                                playersPerSide = pCount
                                matchTitle = label
                            },
                            label = { Text(label) }
                        )
                    }
                }

                // 1-Tap Saved Squads Picker (No Manual Player Entry Needed!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                        .testTag("match_setup_saved_squads_box"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                Icons.Filled.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Quick Pick Saved Squads",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = onOpenSquadsManager,
                            modifier = Modifier.testTag("wizard_manage_squads_button")
                        ) {
                            Text(
                                text = if (savedSquads.isEmpty()) "+ Create Squad" else "Manage (${savedSquads.size})",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (savedSquads.isEmpty()) {
                        Text(
                            text = "No saved squads yet. Tap '+ Create Squad' to save your regular rosters once and pick players in 1 tap!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        // Team A Saved Squad Row
                        Text(
                            text = "Team A Squad:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedSquadAId == null,
                                onClick = {
                                    selectedSquadAId = null
                                    selectedPlayerIdsA.clear()
                                },
                                label = { Text("Manual") }
                            )
                            savedSquads.forEach { squad ->
                                val isPicked = selectedSquadAId == squad.id
                                FilterChip(
                                    selected = isPicked,
                                    onClick = {
                                        selectedSquadAId = squad.id
                                        teamAName = squad.name
                                        selectedPlayerIdsA.clear()
                                        selectedPlayerIdsA.addAll(squad.players.map { it.id })
                                        if (squad.players.size >= 2) {
                                            val maxPicked = maxOf(
                                                squad.players.size,
                                                selectedPlayerIdsB.size
                                            ).coerceIn(2, 15)
                                            playersPerSide = maxPicked
                                        }
                                    },
                                    label = { Text("${squad.name} (${squad.players.size})") },
                                    modifier = Modifier.testTag("pick_squad_a_${squad.id}")
                                )
                            }
                        }

                        if (selectedSquadA != null && selectedSquadA.players.isNotEmpty()) {
                            Text(
                                text = "Tap players playing for ${selectedSquadA.name} (${selectedPlayerIdsA.size}/${selectedSquadA.players.size} selected):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                selectedSquadA.players.forEach { sp ->
                                    val checked = sp.id in selectedPlayerIdsA
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            if (checked) {
                                                if (selectedPlayerIdsA.size > 2) selectedPlayerIdsA.remove(sp.id)
                                            } else {
                                                selectedPlayerIdsA.add(sp.id)
                                            }
                                        },
                                        leadingIcon = if (checked) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                        } else null,
                                        label = { Text("${sp.name} • ${shortRoleLabel(sp.role)}", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("select_player_a_${sp.id}")
                                    )
                                }
                            }
                        }

                        // Team B Saved Squad Row
                        Text(
                            text = "Team B Squad:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedSquadBId == null,
                                onClick = {
                                    selectedSquadBId = null
                                    selectedPlayerIdsB.clear()
                                },
                                label = { Text("Manual") }
                            )
                            savedSquads.forEach { squad ->
                                val isPicked = selectedSquadBId == squad.id
                                FilterChip(
                                    selected = isPicked,
                                    onClick = {
                                        selectedSquadBId = squad.id
                                        teamBName = squad.name
                                        selectedPlayerIdsB.clear()
                                        selectedPlayerIdsB.addAll(squad.players.map { it.id })
                                        if (squad.players.size >= 2) {
                                            val maxPicked = maxOf(
                                                squad.players.size,
                                                selectedPlayerIdsA.size
                                            ).coerceIn(2, 15)
                                            playersPerSide = maxPicked
                                        }
                                    },
                                    label = { Text("${squad.name} (${squad.players.size})") },
                                    modifier = Modifier.testTag("pick_squad_b_${squad.id}")
                                )
                            }
                        }

                        if (selectedSquadB != null && selectedSquadB.players.isNotEmpty()) {
                            Text(
                                text = "Tap players playing for ${selectedSquadB.name} (${selectedPlayerIdsB.size}/${selectedSquadB.players.size} selected):",
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.boundaryFour
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                selectedSquadB.players.forEach { sp ->
                                    val checked = sp.id in selectedPlayerIdsB
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            if (checked) {
                                                if (selectedPlayerIdsB.size > 2) selectedPlayerIdsB.remove(sp.id)
                                            } else {
                                                selectedPlayerIdsB.add(sp.id)
                                            }
                                        },
                                        leadingIcon = if (checked) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                        } else null,
                                        label = { Text("${sp.name} • ${shortRoleLabel(sp.role)}", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("select_player_b_${sp.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamAName,
                        onValueChange = { teamAName = it },
                        label = { Text("Team A Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("gully_team_a_input")
                    )
                    OutlinedTextField(
                        value = teamBName,
                        onValueChange = { teamBName = it },
                        label = { Text("Team B Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("gully_team_b_input")
                    )
                }

                // Any Overs + Balls per Over
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customOversText,
                        onValueChange = { txt ->
                            if (txt.length <= 2 && txt.all(Char::isDigit)) {
                                customOversText = txt
                                txt.toIntOrNull()?.coerceIn(1, 50)?.let { oversPerInnings = it }
                            }
                        },
                        label = { Text("Overs (1-50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("gully_overs_input")
                    )
                    OutlinedTextField(
                        value = playersPerSide.toString(),
                        onValueChange = { txt ->
                            txt.toIntOrNull()?.coerceIn(2, 15)?.let { playersPerSide = it }
                        },
                        label = { Text("Players/Side") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Balls per Over (Gully Custom)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5, 6, 8).forEach { bpo ->
                        FilterChip(
                            selected = ballsPerOver == bpo,
                            onClick = { ballsPerOver = bpo },
                            label = { Text("$bpo balls") }
                        )
                    }
                }

                Text("Toss & Batting First", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = tossWinnerSide == "A",
                        onClick = { tossWinnerSide = "A" },
                        label = { Text(teamAName.take(10)) }
                    )
                    FilterChip(
                        selected = tossWinnerSide == "B",
                        onClick = { tossWinnerSide = "B" },
                        label = { Text(teamBName.take(10)) }
                    )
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

                // Gully Rule Toggles
                RuleSwitchRow(
                    title = "Single-Batter Solo Mode",
                    subtitle = "One batter bats alone without needing a non-striker",
                    checked = singleBatterSoloMode,
                    onCheckedChange = {
                        singleBatterSoloMode = it
                        if (it) lastManBatting = true
                    }
                )
                RuleSwitchRow(
                    title = "Last-Man Batting Allowed",
                    subtitle = "Final remaining batter continues batting solo until out",
                    checked = lastManBatting,
                    onCheckedChange = { lastManBatting = it }
                )
                RuleSwitchRow(
                    title = "Same Bowler Consecutive Overs",
                    subtitle = "Allow the same bowler to bowl back-to-back overs",
                    checked = allowConsecutiveBowler,
                    onCheckedChange = { allowConsecutiveBowler = it }
                )
                RuleSwitchRow(
                    title = "1D Wall / Declared Gully Run Button",
                    subtitle = "Show quick 1D / Overthrow buttons on the scoring pad",
                    checked = declaredOneRunWallEnabled,
                    onCheckedChange = { declaredOneRunWallEnabled = it }
                )
                RuleSwitchRow(
                    title = "Re-Bowl Wide & No-Ball",
                    subtitle = "Uncheck if Wides/No-Balls count as legal balls in short games",
                    checked = rebowlExtras,
                    onCheckedChange = { rebowlExtras = it }
                )

                // Optional Pre-Match Player Name Customization (in addition to live mid-match renaming)
                OutlinedButton(
                    onClick = { customizePlayerNamesNow = !customizePlayerNamesNow },
                    modifier = Modifier.fillMaxWidth().testTag("toggle_customize_names_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (customizePlayerNamesNow) "Hide Player Name Editor"
                        else "Edit Auto-Generated Player Names ($playersPerSide per team)"
                    )
                }

                if (customizePlayerNamesNow) {
                    RuleSwitchRow(
                        title = "Save Teams for Future Matches",
                        subtitle = "Store these rosters in Saved Squads so you can pick them in 1 tap next time",
                        checked = saveCustomTeamsForFuture,
                        onCheckedChange = { saveCustomTeamsForFuture = it }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$teamAName Squad (Tap any name to change; can also rename live!)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        for (idx in 0 until playersPerSide.coerceAtMost(11)) {
                            OutlinedTextField(
                                value = teamAPlayerNames[idx],
                                onValueChange = { teamAPlayerNames[idx] = it },
                                label = { Text("${teamAName.take(8)} #${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$teamBName Squad",
                            style = MaterialTheme.typography.labelMedium,
                            color = cricketColors.boundaryFour
                        )
                        for (idx in 0 until playersPerSide.coerceAtMost(11)) {
                            OutlinedTextField(
                                value = teamBPlayerNames[idx],
                                onValueChange = { teamBPlayerNames[idx] = it },
                                label = { Text("${teamBName.take(8)} #${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shortA = selectedSquadA?.shortCode?.takeIf { it.isNotBlank() }
                        ?: teamAName.trim().filter(Char::isLetterOrDigit).take(3).uppercase().ifBlank { "SUN" }
                    val shortB = selectedSquadB?.shortCode?.takeIf { it.isNotBlank() }
                        ?: teamBName.trim().filter(Char::isLetterOrDigit).take(3).uppercase().ifBlank { "GUL" }

                    val pickedPlayersA = selectedSquadA?.players?.filter { it.id in selectedPlayerIdsA }.orEmpty()
                    val pickedPlayersB = selectedSquadB?.players?.filter { it.id in selectedPlayerIdsB }.orEmpty()

                    val effectivePlayersPerSide = maxOf(
                        playersPerSide,
                        pickedPlayersA.size,
                        pickedPlayersB.size
                    ).coerceIn(2, 15)

                    val finalANames = if (pickedPlayersA.isNotEmpty()) {
                        pickedPlayersA.map { it.name }
                    } else {
                        (0 until effectivePlayersPerSide).map { idx ->
                            val raw = teamAPlayerNames.getOrNull(idx).orEmpty()
                            if (raw.startsWith("SUN Player ")) "$shortA Player ${idx + 1}" else raw
                        }
                    }
                    val finalBNames = if (pickedPlayersB.isNotEmpty()) {
                        pickedPlayersB.map { it.name }
                    } else {
                        (0 until effectivePlayersPerSide).map { idx ->
                            val raw = teamBPlayerNames.getOrNull(idx).orEmpty()
                            if (raw.startsWith("GUL Player ")) "$shortB Player ${idx + 1}" else raw
                        }
                    }

                    val finalARoles = pickedPlayersA.map { it.role }
                    val finalBRoles = pickedPlayersB.map { it.role }

                    if (saveCustomTeamsForFuture) {
                        onSaveTeamsAsSquads(
                            teamAName,
                            shortA,
                            finalANames.mapIndexed { i, n ->
                                SavedSquadPlayer(name = n, role = finalARoles.getOrElse(i) { PlayerRole.ALL_ROUNDER })
                            },
                            teamBName,
                            shortB,
                            finalBNames.mapIndexed { i, n ->
                                SavedSquadPlayer(name = n, role = finalBRoles.getOrElse(i) { PlayerRole.ALL_ROUNDER })
                            }
                        )
                    }

                    onStartGullyMatch(
                        GullyMatchRules(
                            matchTitle = matchTitle,
                            teamAName = teamAName,
                            teamAShort = shortA,
                            teamBName = teamBName,
                            teamBShort = shortB,
                            oversPerInnings = oversPerInnings.coerceIn(1, 50),
                            ballsPerOver = ballsPerOver,
                            playersPerSide = effectivePlayersPerSide,
                            singleBatterSoloMode = singleBatterSoloMode,
                            lastManBatting = lastManBatting,
                            allowConsecutiveBowler = allowConsecutiveBowler,
                            declaredOneRunWallEnabled = declaredOneRunWallEnabled,
                            wideRuns = wideRuns,
                            noBallRuns = wideRuns,
                            rebowlExtras = rebowlExtras,
                            tossWinnerSide = tossWinnerSide,
                            tossDecision = tossDecision,
                            teamAPlayerNames = finalANames,
                            teamBPlayerNames = finalBNames,
                            teamAPlayerRoles = finalARoles,
                            teamBPlayerRoles = finalBRoles
                        )
                    )
                },
                modifier = Modifier.testTag("start_gully_match_confirm_button")
            ) {
                Text("Start Match Now!", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RuleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun RenamePlayerDialog(
    player: Player,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    var newName by remember(player.id) { mutableStateOf(player.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rename Player")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Update this player's name — all live scorecards, batting/bowling figures, and commentary will reflect the new name immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Player Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_player_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRename(newName.trim()) },
                enabled = newName.trim().isNotBlank(),
                modifier = Modifier.testTag("confirm_rename_player_button")
            ) {
                Text("Save Name", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ManageMatchRosterNamesDialog(
    teamAName: String,
    teamBName: String,
    teamAPlayers: List<Player>,
    teamBPlayers: List<Player>,
    onRenamePlayer: (playerId: String, newName: String) -> Unit,
    onAddFriendToTeam: (teamId: String, teamAId: String, name: String) -> Unit,
    teamAId: String,
    teamBId: String,
    onDismiss: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    var selectedTeamTab by remember { mutableIntStateOf(0) }
    val activePlayers = if (selectedTeamTab == 0) teamAPlayers else teamBPlayers
    val activeTeamId = if (selectedTeamTab == 0) teamAId else teamBId
    val activeTeamLabel = if (selectedTeamTab == 0) teamAName else teamBName
    var newFriendName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Customize Team Player Names")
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
                    text = "Rename any auto-generated player or add a friend who just joined the game.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTeamTab == 0,
                        onClick = { selectedTeamTab = 0 },
                        label = { Text("$teamAName (${teamAPlayers.size})") }
                    )
                    FilterChip(
                        selected = selectedTeamTab == 1,
                        onClick = { selectedTeamTab = 1 },
                        label = { Text("$teamBName (${teamBPlayers.size})") }
                    )
                }

                activePlayers.forEachIndexed { idx, p ->
                    var edited by remember(p.id, p.name) { mutableStateOf(p.name) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = edited,
                            onValueChange = { edited = it },
                            label = { Text("$activeTeamLabel #${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (edited.trim().isNotBlank() && edited.trim() != p.name) {
                            Button(
                                onClick = { onRenamePlayer(p.id, edited.trim()) }
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Add Another Friend to $activeTeamLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = cricketColors.boundaryFour
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newFriendName,
                        onValueChange = { newFriendName = it },
                        label = { Text("New Player Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newFriendName.trim().isNotBlank()) {
                                onAddFriendToTeam(activeTeamId, teamAId, newFriendName.trim())
                                newFriendName = ""
                            }
                        },
                        enabled = newFriendName.trim().isNotBlank()
                    ) {
                        Text("+ Add")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileAndModeSheetDialog(
    profile: LocalUserProfile?,
    googleDisplayName: String?,
    googleEmail: String?,
    isGoogleSignedIn: Boolean,
    beginnerModeEnabled: Boolean,
    onToggleBeginnerMode: (Boolean) -> Unit,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSaveProfile: (fullName: String, age: Int, contactPhone: String, email: String, role: PlayerRole) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember(profile, googleDisplayName) {
        mutableStateOf(profile?.fullName?.ifBlank { googleDisplayName.orEmpty() } ?: googleDisplayName.orEmpty())
    }
    var ageText by remember(profile) { mutableStateOf((profile?.age ?: 22).toString()) }
    var contactPhone by remember(profile) { mutableStateOf(profile?.contactPhone.orEmpty()) }
    var email by remember(profile, googleEmail) {
        mutableStateOf(profile?.email?.ifBlank { googleEmail.orEmpty() } ?: googleEmail.orEmpty())
    }
    var role by remember(profile) { mutableStateOf(profile?.preferredRole ?: PlayerRole.ALL_ROUNDER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cricketer Profile & Scoring Mode")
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
                    text = if (isGoogleSignedIn) {
                        "Signed in via Google Cloud Sync"
                    } else {
                        "Signed in via Offline Local OTP (${profile?.authMethod?.wire ?: "Offline"})"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Beginner Guided Scoring UI", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Plain-English labels & step-by-step coach tips", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = beginnerModeEnabled, onCheckedChange = onToggleBeginnerMode)
                }

                Text("Appearance Theme", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) ageText = it },
                        label = { Text("Age") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it.take(16) },
                        label = { Text("Contact Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1.6f)
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Preferred Playing Role", style = MaterialTheme.typography.labelLarge)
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
                onClick = {
                    onSaveProfile(
                        fullName.ifBlank { "Cricketer" },
                        ageText.toIntOrNull() ?: 22,
                        contactPhone,
                        email,
                        role
                    )
                    onDismiss()
                }
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    }
                ) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
fun BeginnerScoringGuideDialog(
    onDismiss: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.School, contentDescription = null, tint = cricketColors.maximumSix)
                Spacer(modifier = Modifier.width(8.dp))
                Text("First-Time Scorer's Quick Guide")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GuideExplainCard(
                    badge = "0 • 1 • 2 • 3",
                    badgeColor = MaterialTheme.colorScheme.primary,
                    title = "Normal Runs Off the Bat",
                    body = "Tap 0 (Dot Ball) when no run is scored. Tap 1, 2, or 3 when batters run between the wickets. On odd runs (1 or 3), CreasePulse automatically swaps the Striker!"
                )
                GuideExplainCard(
                    badge = "4 & 6",
                    badgeColor = cricketColors.boundaryFour,
                    title = "Boundaries (Four & Six)",
                    body = "Tap 4 when the ball touches the boundary rope along the ground. Tap 6 when it flies over the boundary without bouncing."
                )
                GuideExplainCard(
                    badge = "WD (Wide)",
                    badgeColor = cricketColors.extras,
                    title = "Wide Ball — Too Far to Hit",
                    body = "Tap WD when the bowler bowls too wide for the batter to reach. Adds +1 extra run to the team and the bowler must bowl that ball again."
                )
                GuideExplainCard(
                    badge = "NB & FREE HIT",
                    badgeColor = cricketColors.maximumSix,
                    title = "No-Ball & Free Hit",
                    body = "Tap NB when the bowler oversteps the crease or bowls above waist height. Adds +1 extra run, re-bowls the ball, and activates a FREE HIT on the next ball (batter can only be Run Out!)."
                )
                GuideExplainCard(
                    badge = "OUT (Wicket)",
                    badgeColor = cricketColors.wicket,
                    title = "When a Batter Gets Out",
                    body = "Tap OUT and pick how they got out: Bowled (hit stumps), Caught (fielder caught it), Run Out (stumps broken while running), or Stumped."
                )
                GuideExplainCard(
                    badge = "RENAME & UNDO",
                    badgeColor = MaterialTheme.colorScheme.primary,
                    title = "Made a Mistake or Want to Rename Players?",
                    body = "Tap Undo anytime to reverse the last ball 100% cleanly! Tap the Edit icon next to any batter or bowler's name to rename auto-generated players right on the pitch."
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got It, Let's Score!")
            }
        }
    )
}

@Composable
private fun GuideExplainCard(
    badge: String,
    badgeColor: Color,
    title: String,
    body: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = badgeColor,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
