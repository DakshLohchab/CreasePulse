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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.local.SavedSquadPlayer
import com.example.data.local.SavedTeamSquad
import com.example.data.model.PlayerRole
import com.example.ui.theme.LocalCricketColors

private val SQUAD_ACCENT_HEX_OPTIONS = listOf(
    "#10E88A" to "Emerald",
    "#38BDF8" to "Sky Blue",
    "#FFB800" to "Gold",
    "#FF4D6D" to "Crimson",
    "#A78BFA" to "Violet"
)

fun shortRoleLabel(role: PlayerRole): String = when (role) {
    PlayerRole.BATTER -> "BAT"
    PlayerRole.BOWLER -> "BOWL"
    PlayerRole.ALL_ROUNDER -> "AR"
    PlayerRole.WICKETKEEPER -> "WK"
}

private fun nextRole(role: PlayerRole): PlayerRole = when (role) {
    PlayerRole.BATTER -> PlayerRole.BOWLER
    PlayerRole.BOWLER -> PlayerRole.ALL_ROUNDER
    PlayerRole.ALL_ROUNDER -> PlayerRole.WICKETKEEPER
    PlayerRole.WICKETKEEPER -> PlayerRole.BATTER
}

private fun parseAccentColor(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedSquadsSection(
    savedSquads: List<SavedTeamSquad>,
    canImportToCloudLeague: Boolean,
    activeLeagueName: String?,
    onSaveOrUpdateSquad: (id: String?, name: String, shortCode: String, colorHex: String, players: List<SavedSquadPlayer>) -> Unit,
    onQuickAddPlayer: (squadId: String, playerName: String, role: PlayerRole) -> Unit,
    onDeleteSquad: (squadId: String) -> Unit,
    onImportToCloudLeague: (SavedTeamSquad) -> Unit,
    onStartMatchWithSquads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    var searchQuery by remember { mutableStateOf("") }
    var editingSquad by remember { mutableStateOf<SavedTeamSquad?>(null) }
    var showCreateSquadDialog by remember { mutableStateOf(false) }
    var quickAddPlayerForSquad by remember { mutableStateOf<SavedTeamSquad?>(null) }

    val filteredSquads = remember(savedSquads, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) savedSquads
        else savedSquads.filter { sq ->
            sq.name.lowercase().contains(q) ||
                sq.shortCode.lowercase().contains(q) ||
                sq.players.any { it.name.lowercase().contains(q) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("saved_squads_section"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("saved_squads_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header Card
            item(key = "squads_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved Team Squads (${savedSquads.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Save regular teams once — then pick players in 1 tap when starting any match!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateSquadDialog = true },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("create_saved_squad_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Squad", fontWeight = FontWeight.Bold)
                        }
                        if (savedSquads.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onStartMatchWithSquads,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("squads_start_match_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play Match", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (savedSquads.size >= 3) {
                item(key = "squads_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search saved team or player...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_squads_search_input")
                    )
                }
            }

            if (filteredSquads.isEmpty()) {
                item(key = "squads_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(18.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (savedSquads.isEmpty()) "No Saved Squads Yet" else "No Matching Squads",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (savedSquads.isEmpty()) {
                                "Create your Sunday XI, Colony Stars, or Office Blazers roster once — next time just tap to select players without re-typing names."
                            } else {
                                "Try a different team or player name."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (savedSquads.isEmpty()) {
                            Button(
                                onClick = { showCreateSquadDialog = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("empty_create_squad_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create Your First Squad", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(filteredSquads, key = { it.id }) { squad ->
                    SavedSquadCard(
                        squad = squad,
                        canImportToCloudLeague = canImportToCloudLeague,
                        activeLeagueName = activeLeagueName,
                        onQuickAddPlayer = { quickAddPlayerForSquad = squad },
                        onEdit = { editingSquad = squad },
                        onDelete = { onDeleteSquad(squad.id) },
                        onImportToLeague = { onImportToCloudLeague(squad) }
                    )
                }
            }
        }
    }

    if (showCreateSquadDialog) {
        SquadEditorDialog(
            initialSquad = null,
            onDismiss = { showCreateSquadDialog = false },
            onSave = { name, shortCode, colorHex, players ->
                onSaveOrUpdateSquad(null, name, shortCode, colorHex, players)
                showCreateSquadDialog = false
            }
        )
    }

    editingSquad?.let { sq ->
        SquadEditorDialog(
            initialSquad = sq,
            onDismiss = { editingSquad = null },
            onSave = { name, shortCode, colorHex, players ->
                onSaveOrUpdateSquad(sq.id, name, shortCode, colorHex, players)
                editingSquad = null
            }
        )
    }

    quickAddPlayerForSquad?.let { sq ->
        QuickAddPlayerToSquadDialog(
            squadName = sq.name,
            onDismiss = { quickAddPlayerForSquad = null },
            onConfirm = { playerName, role ->
                onQuickAddPlayer(sq.id, playerName, role)
                quickAddPlayerForSquad = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedSquadCard(
    squad: SavedTeamSquad,
    canImportToCloudLeague: Boolean,
    activeLeagueName: String?,
    onQuickAddPlayer: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onImportToLeague: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    val accent = parseAccentColor(squad.colorHex, MaterialTheme.colorScheme.primary)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("saved_squad_card_${squad.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = squad.shortCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = squad.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${squad.players.size} saved player${if (squad.players.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("squad_delete_${squad.id}")
            ) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = "Delete ${squad.name}",
                    tint = cricketColors.wicket
                )
            }
        }

        if (squad.players.isEmpty()) {
            Text(
                text = "No players added yet — tap '+ Add Player' or 'Edit Squad' to build this roster.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                squad.players.forEach { player ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cricketColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = shortRoleLabel(player.role),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onQuickAddPlayer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("squad_quick_add_player_${squad.id}")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Player", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onEdit,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("squad_edit_${squad.id}")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit Squad", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }

        if (canImportToCloudLeague) {
            OutlinedButton(
                onClick = onImportToLeague,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("squad_import_to_league_${squad.id}")
            ) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Import to ${activeLeagueName ?: "Active League"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SquadEditorDialog(
    initialSquad: SavedTeamSquad?,
    onDismiss: () -> Unit,
    onSave: (name: String, shortCode: String, colorHex: String, players: List<SavedSquadPlayer>) -> Unit
) {
    val cricketColors = LocalCricketColors.current
    var teamName by remember(initialSquad?.id) { mutableStateOf(initialSquad?.name.orEmpty()) }
    var shortCode by remember(initialSquad?.id) { mutableStateOf(initialSquad?.shortCode.orEmpty()) }
    var colorHex by remember(initialSquad?.id) { mutableStateOf(initialSquad?.colorHex ?: "#10E88A") }
    var singlePlayerInput by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
    var bulkPasteMode by remember { mutableStateOf(false) }
    var bulkText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val players = remember(initialSquad?.id) {
        mutableStateListOf<SavedSquadPlayer>().apply {
            if (initialSquad != null) addAll(initialSquad.players)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSquad == null) "Create Team Squad" else "Edit ${initialSquad.name}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamName,
                        onValueChange = {
                            teamName = it
                            errorText = null
                        },
                        label = { Text("Team Name") },
                        placeholder = { Text("e.g., Sunday Strikers") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("squad_name_input")
                    )
                    OutlinedTextField(
                        value = shortCode,
                        onValueChange = { if (it.length <= 4) shortCode = it.uppercase() },
                        label = { Text("Code") },
                        placeholder = { Text("SUN") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("squad_short_input")
                    )
                }

                // Accent Color Picker
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SQUAD_ACCENT_HEX_OPTIONS.forEach { (hex, label) ->
                        val chipColor = parseAccentColor(hex, MaterialTheme.colorScheme.primary)
                        FilterChip(
                            selected = colorHex == hex,
                            onClick = { colorHex = hex },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(chipColor)
                                )
                            }
                        )
                    }
                }

                // Add Players Section Header + Bulk Paste Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SQUAD PLAYERS (${players.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { bulkPasteMode = !bulkPasteMode },
                        modifier = Modifier.testTag("squad_bulk_paste_toggle")
                    ) {
                        Text(
                            text = if (bulkPasteMode) "Add 1-by-1" else "Bulk Paste List",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (bulkPasteMode) {
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it },
                        label = { Text("Paste player names (comma or new line)") },
                        placeholder = { Text("Virat, Rohit, Gill, Hardik, Bumrah...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("squad_bulk_paste_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val parsed = LocalSessionAndGullyRepository.parseBulkPlayerNames(bulkText, selectedRole)
                            parsed.forEach { candidate ->
                                if (players.none { it.name.equals(candidate.name, ignoreCase = true) }) {
                                    players.add(candidate)
                                }
                            }
                            bulkText = ""
                            bulkPasteMode = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("squad_bulk_paste_confirm")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Pasted Players to Squad", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = singlePlayerInput,
                            onValueChange = { singlePlayerInput = it },
                            label = { Text("Player Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("squad_add_player_input")
                        )
                        Button(
                            onClick = {
                                val clean = singlePlayerInput.trim()
                                if (clean.isNotBlank() && players.none { it.name.equals(clean, ignoreCase = true) }) {
                                    players.add(SavedSquadPlayer(name = clean, role = selectedRole))
                                    singlePlayerInput = ""
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("squad_add_player_confirm")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add player")
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerRole.entries.forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Current Roster List (tap role chip to cycle role, tap X to remove)
                if (players.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tap role tag to change (BAT / BOWL / AR / WK)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        players.forEachIndexed { idx, player ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}. ${player.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        modifier = Modifier.clickable {
                                            players[idx] = player.copy(role = nextRole(player.role))
                                        }
                                    ) {
                                        Text(
                                            text = shortRoleLabel(player.role),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { players.removeAt(idx) },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("squad_remove_player_${player.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove ${player.name}",
                                            tint = cricketColors.wicket,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = teamName.trim()
                    if (cleanName.length < 2) {
                        errorText = "Enter a team name (at least 2 characters)"
                        return@Button
                    }
                    // Also include any pending typed player name so scorer doesn't lose it
                    val pendingSingle = singlePlayerInput.trim()
                    val finalList = players.toMutableList()
                    if (pendingSingle.isNotBlank() && finalList.none { it.name.equals(pendingSingle, ignoreCase = true) }) {
                        finalList.add(SavedSquadPlayer(name = pendingSingle, role = selectedRole))
                    }
                    onSave(cleanName, shortCode, colorHex, finalList)
                },
                modifier = Modifier.testTag("save_squad_confirm_button")
            ) {
                Text("Save Squad", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddPlayerToSquadDialog(
    squadName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, PlayerRole) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Player to $squadName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Player Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_squad_player_input")
                )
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
                onClick = { if (name.trim().isNotBlank()) onConfirm(name.trim(), role) },
                enabled = name.trim().isNotBlank(),
                modifier = Modifier.testTag("quick_add_squad_player_confirm")
            ) {
                Text("Add Player", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
