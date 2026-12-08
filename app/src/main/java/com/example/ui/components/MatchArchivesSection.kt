package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GullyMatchBundle
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.domain.CricketScoringEngine
import com.example.ui.theme.LocalCricketColors

enum class ArchiveFilterTab(val label: String) {
    ALL("All Archives"),
    COMPLETED("Finished Matches"),
    MANUALLY_ARCHIVED("Saved to Archive"),
    GULLY("Gully & Sunday"),
    LEAGUE("League Matches")
}

data class ArchivedMatchEntry(
    val match: Match,
    val leagueId: String,
    val leagueName: String,
    val isGully: Boolean,
    val isManuallyArchived: Boolean,
    val gullyBundle: GullyMatchBundle? = null
)

@Composable
fun MatchArchivesSection(
    gullyMatches: List<GullyMatchBundle>,
    leagueMatches: List<Match>,
    activeLeagueName: String?,
    archivedMatchIds: Set<String>,
    onOpenMatch: (leagueId: String, matchId: String) -> Unit,
    onToggleArchiveMatch: (matchId: String) -> Unit,
    onShareGullyQr: (GullyMatchBundle) -> Unit,
    onDeleteGullyMatch: (matchId: String) -> Unit,
    onStartNewMatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ArchiveFilterTab.ALL) }

    val allArchiveEntries = remember(gullyMatches, leagueMatches, archivedMatchIds, activeLeagueName) {
        val entries = mutableListOf<ArchivedMatchEntry>()
        val seenIds = mutableSetOf<String>()

        gullyMatches.forEach { bundle ->
            val m = bundle.match
            val isCompleted = m.status == MatchStatus.COMPLETED.wireValue
            val isArchived = m.id in archivedMatchIds
            if (isCompleted || isArchived) {
                seenIds.add(m.id)
                entries.add(
                    ArchivedMatchEntry(
                        match = m,
                        leagueId = LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID,
                        leagueName = bundle.league.name.ifBlank { "Gully & Sunday Cricket" },
                        isGully = true,
                        isManuallyArchived = isArchived,
                        gullyBundle = bundle
                    )
                )
            }
        }

        leagueMatches.forEach { m ->
            if (m.id !in seenIds) {
                val isCompleted = m.status == MatchStatus.COMPLETED.wireValue
                val isArchived = m.id in archivedMatchIds
                if (isCompleted || isArchived) {
                    seenIds.add(m.id)
                    entries.add(
                        ArchivedMatchEntry(
                            match = m,
                            leagueId = m.leagueId,
                            leagueName = activeLeagueName ?: "Local League",
                            isGully = false,
                            isManuallyArchived = isArchived,
                            gullyBundle = null
                        )
                    )
                }
            }
        }
        entries
    }

    // Active matches that aren't archived or completed yet so user can archive them with 1 tap if desired
    val activeUnarchivedEntries = remember(gullyMatches, leagueMatches, archivedMatchIds, activeLeagueName) {
        val list = mutableListOf<ArchivedMatchEntry>()
        gullyMatches.forEach { bundle ->
            val m = bundle.match
            if (m.status != MatchStatus.COMPLETED.wireValue && m.id !in archivedMatchIds) {
                list.add(
                    ArchivedMatchEntry(
                        match = m,
                        leagueId = LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID,
                        leagueName = bundle.league.name.ifBlank { "Gully & Sunday" },
                        isGully = true,
                        isManuallyArchived = false,
                        gullyBundle = bundle
                    )
                )
            }
        }
        leagueMatches.forEach { m ->
            if (m.status != MatchStatus.COMPLETED.wireValue && m.id !in archivedMatchIds) {
                list.add(
                    ArchivedMatchEntry(
                        match = m,
                        leagueId = m.leagueId,
                        leagueName = activeLeagueName ?: "League Match",
                        isGully = false,
                        isManuallyArchived = false,
                        gullyBundle = null
                    )
                )
            }
        }
        list
    }

    val filteredEntries = remember(allArchiveEntries, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        allArchiveEntries.filter { entry ->
            val m = entry.match
            val matchesFilter = when (selectedFilter) {
                ArchiveFilterTab.ALL -> true
                ArchiveFilterTab.COMPLETED -> m.status == MatchStatus.COMPLETED.wireValue
                ArchiveFilterTab.MANUALLY_ARCHIVED -> entry.isManuallyArchived
                ArchiveFilterTab.GULLY -> entry.isGully
                ArchiveFilterTab.LEAGUE -> !entry.isGully
            }
            val matchesQuery = if (q.isBlank()) {
                true
            } else {
                m.teamAName.lowercase().contains(q) ||
                    m.teamBName.lowercase().contains(q) ||
                    m.teamAShort.lowercase().contains(q) ||
                    m.teamBShort.lowercase().contains(q) ||
                    m.resultText.lowercase().contains(q) ||
                    m.mvpPlayerName.lowercase().contains(q) ||
                    entry.leagueName.lowercase().contains(q)
            }
            matchesFilter && matchesQuery
        }
    }

    val totalRunsInArchives = remember(allArchiveEntries) {
        allArchiveEntries.sumOf { it.match.innings1Runs + it.match.innings2Runs }
    }
    val totalWicketsInArchives = remember(allArchiveEntries) {
        allArchiveEntries.sumOf { it.match.innings1Wickets + it.match.innings2Wickets }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("match_archives_section"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("match_archives_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Archives Hero Summary Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "MATCH ARCHIVES & PAST GAMES",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "All finished & archived scorecards saved safely on your phone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArchiveStatPill(
                            label = "Archived Games",
                            value = "${allArchiveEntries.size}",
                            modifier = Modifier.weight(1f)
                        )
                        ArchiveStatPill(
                            label = "Total Runs",
                            value = "$totalRunsInArchives",
                            modifier = Modifier.weight(1f)
                        )
                        ArchiveStatPill(
                            label = "Total Wickets",
                            value = "$totalWicketsInArchives",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Search & Filter Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by team name, winner, or MVP player...") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Search archives")
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("archive_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(ArchiveFilterTab.entries) { tab ->
                            FilterChip(
                                selected = selectedFilter == tab,
                                onClick = { selectedFilter = tab },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("archive_filter_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(18.dp))
                            .padding(20.dp)
                            .testTag("empty_archives_card"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No archived matches match \"$searchQuery\""
                            } else {
                                "No Archived or Finished Matches Yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "When a match finishes — or whenever you tap 'Archive' on any match card — its full ball-by-ball scorecard, charts, and MVP stats are stored here automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onStartNewMatch,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.SportsCricket, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start a New Match", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "SHOWING ${filteredEntries.size} ARCHIVED MATCH${if (filteredEntries.size == 1) "" else "ES"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(filteredEntries, key = { it.match.id }) { entry ->
                    ArchivedMatchCard(
                        entry = entry,
                        onOpenScorecard = { onOpenMatch(entry.leagueId, entry.match.id) },
                        onToggleArchive = { onToggleArchiveMatch(entry.match.id) },
                        onShareQr = entry.gullyBundle?.let { bundle -> { onShareGullyQr(bundle) } },
                        onDelete = if (entry.isGully) {
                            { onDeleteGullyMatch(entry.match.id) }
                        } else null
                    )
                }
            }

            // Quick Archive Helper for Active/Unfinished Matches
            if (activeUnarchivedEntries.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ACTIVE MATCHES YOU CAN MOVE TO ARCHIVE (${activeUnarchivedEntries.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Want to clean up your Home screen? Tap 'Move to Archive' on any live or unfinished match below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        activeUnarchivedEntries.forEach { activeEntry ->
                            val m = activeEntry.match
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${m.teamAName} vs ${m.teamBName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${m.innings1Runs}/${m.innings1Wickets} • ${m.oversPerInnings} ov",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onToggleArchiveMatch(m.id) },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("quick_archive_active_${m.id}")
                                ) {
                                    Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Move to Archive", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ArchivedMatchCard(
    entry: ArchivedMatchEntry,
    onOpenScorecard: () -> Unit,
    onToggleArchive: () -> Unit,
    onShareQr: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val match = entry.match
    val cricketColors = LocalCricketColors.current
    val bpo = match.ballsPerOver
    val isCompleted = match.status == MatchStatus.COMPLETED.wireValue

    val team1Name = if (match.innings1TeamId == match.teamBId) match.teamBName else match.teamAName
    val team2Name = if (match.innings1TeamId == match.teamBId) match.teamAName else match.teamBName

    val inn1Text = "${match.innings1Runs}/${match.innings1Wickets} (${CricketScoringEngine.formatOvers(match.innings1LegalBalls, bpo)} ov)"
    val inn2Text = if (match.currentInnings == 2L || isCompleted || match.innings2LegalBalls > 0L || match.innings2Runs > 0L) {
        "${match.innings2Runs}/${match.innings2Wickets} (${CricketScoringEngine.formatOvers(match.innings2LegalBalls, bpo)} ov)"
    } else {
        "Did not bat"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("archive_match_card_${match.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header badge row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = if (isCompleted) cricketColors.maximumSix.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isCompleted) "FINAL RESULT" else "ARCHIVED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCompleted) cricketColors.maximumSix else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${if (entry.isGully) "Gully / Sunday" else entry.leagueName} • ${match.oversPerInnings} ov",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("archive_delete_match_${match.id}")
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete archived match",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Team 1 & Team 2 Score rows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = team1Name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = inn1Text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = team2Name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = inn2Text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cricketColors.boundaryFour
            )
        }

        // Result & MVP Banner
        if (match.resultText.isNotBlank() || match.mvpPlayerName.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (match.resultText.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = cricketColors.maximumSix,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = match.resultText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cricketColors.maximumSix,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (match.mvpPlayerName.isNotBlank()) {
                    Text(
                        text = "⭐ Player of the Match: ${match.mvpPlayerName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Action Buttons Row (View Scorecard, Unarchive/Archive toggle, Share QR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onOpenScorecard,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("archive_open_match_${match.id}")
            ) {
                Text("View Scorecard", fontWeight = FontWeight.Bold)
            }

            if (entry.isManuallyArchived) {
                OutlinedButton(
                    onClick = onToggleArchive,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_archive_match_${match.id}")
                ) {
                    Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                OutlinedButton(
                    onClick = onToggleArchive,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_archive_match_${match.id}")
                ) {
                    Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pin Archive", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (onShareQr != null) {
                OutlinedButton(
                    onClick = onShareQr,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("archive_share_qr_${match.id}")
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = "Share QR Scorecard", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
