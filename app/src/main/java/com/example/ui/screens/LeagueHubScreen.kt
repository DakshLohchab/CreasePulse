package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.GullyMatchBundle
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.model.FormatPreset
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.domain.CricketScoringEngine
import com.example.domain.MatchIntelligenceEngine
import com.example.domain.OfflineQrCodeCodec
import com.example.ui.components.CompactWinProbabilityStrip
import com.example.ui.components.MatchArchivesSection
import com.example.ui.components.SavedSquadsSection
import com.example.ui.state.UiState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalCricketColors
import com.example.ui.viewmodel.LeagueViewModel
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueHubScreen(
    viewModel: LeagueViewModel?,
    localRepository: LocalSessionAndGullyRepository,
    isGoogleSignedIn: Boolean,
    currentUserId: String,
    currentUserDisplayName: String,
    onOpenMatch: (leagueId: String, matchId: String) -> Unit,
    onSignOut: () -> Unit
) {
    val emptyLeaguesFlow = remember { MutableStateFlow<UiState<List<League>>>(UiState.Success(emptyList())) }
    val nullLeagueFlow = remember { MutableStateFlow<League?>(null) }
    val nullStringFlow = remember { MutableStateFlow<String?>(null) }
    val emptyTeamsFlow = remember { MutableStateFlow<UiState<List<Team>>>(UiState.Success(emptyList())) }
    val emptyPlayersFlow = remember { MutableStateFlow<UiState<List<Player>>>(UiState.Success(emptyList())) }
    val emptyMatchesFlow = remember { MutableStateFlow<UiState<List<Match>>>(UiState.Success(emptyList())) }
    val falseFlow = remember { MutableStateFlow(false) }

    val leaguesState by (viewModel?.leaguesState ?: emptyLeaguesFlow).collectAsStateWithLifecycle()
    val activeLeague by (viewModel?.activeLeague ?: nullLeagueFlow).collectAsStateWithLifecycle()
    val ownerPin by (viewModel?.ownerScorerPin ?: nullStringFlow).collectAsStateWithLifecycle()
    val teamsState by (viewModel?.teamsState ?: emptyTeamsFlow).collectAsStateWithLifecycle()
    val playersState by (viewModel?.playersState ?: emptyPlayersFlow).collectAsStateWithLifecycle()
    val matchesState by (viewModel?.matchesState ?: emptyMatchesFlow).collectAsStateWithLifecycle()
    val statusMessage by (viewModel?.statusMessage ?: nullStringFlow).collectAsStateWithLifecycle()
    val isBusy by (viewModel?.isBusy ?: falseFlow).collectAsStateWithLifecycle()

    val gullyMatches by localRepository.gullyMatches.collectAsStateWithLifecycle()
    val savedSquads by localRepository.savedSquads.collectAsStateWithLifecycle()
    val archivedMatchIds by localRepository.archivedMatchIds.collectAsStateWithLifecycle()
    val beginnerMode by localRepository.beginnerModeEnabled.collectAsStateWithLifecycle()
    val themeMode by localRepository.themeMode.collectAsStateWithLifecycle()
    val activeOtpProfile by localRepository.activeOtpSession.collectAsState()

    // 0 = Gully & Sunday Pickup Mode, 1 = Cloud League Mode, 2 = Match Archives, 3 = Saved Team Squads
    var hubMode by remember(isGoogleSignedIn) {
        mutableIntStateOf(if (isGoogleSignedIn) 1 else 0)
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateLeague by remember { mutableStateOf(false) }
    var showJoinLeague by remember { mutableStateOf(false) }
    var showTakeoverPin by remember { mutableStateOf(false) }
    var showAddTeam by remember { mutableStateOf(false) }
    var addPlayerForTeamId by remember { mutableStateOf<String?>(null) }
    var showNewMatchWizard by remember { mutableStateOf(false) }
    var showGullyWizard by remember { mutableStateOf(false) }
    var showBeginnerGuide by remember { mutableStateOf(false) }
    var showRuleBookDialog by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showScanCoachQr by remember { mutableStateOf(false) }
    var inspectedPlayer by remember { mutableStateOf<Player?>(null) }
    var playerToRenameInCloud by remember { mutableStateOf<Player?>(null) }
    var gullyBundleForRosterEdit by remember { mutableStateOf<GullyMatchBundle?>(null) }
    var gullyBundleForQrShare by remember { mutableStateOf<GullyMatchBundle?>(null) }
    var revealPin by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel?.clearStatusMessage()
        }
    }

    val leagues = (leaguesState as? UiState.Success)?.data.orEmpty()
    val teams = (teamsState as? UiState.Success)?.data.orEmpty()
    val players = (playersState as? UiState.Success)?.data.orEmpty()
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val teamsById = remember(teams) { teams.associateBy { it.id } }
    val isScorer = activeLeague?.scorerUids?.contains(currentUserId) == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = when (hubMode) {
                                    0 -> "Gully & Sunday Cricket"
                                    2 -> "Match Archives"
                                    3 -> "Team Squads"
                                    else -> activeLeague?.name ?: "CreasePulse"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    hubMode == 0 -> "Easy 1-Tap Cricket Scorer • Works Offline"
                                    hubMode == 2 -> "Past Scorecards, Stats & Saved Matches"
                                    hubMode == 3 -> "Save & Manage Reusable Player Rosters"
                                    activeLeague != null -> "${FormatPreset.fromWire(activeLeague!!.formatPreset).label} • ${activeLeague!!.oversPerInnings} ov"
                                    else -> "Local League & Sunday Scorer"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { localRepository.setThemeMode(themeMode.next()) },
                            modifier = Modifier.testTag("toggle_theme_hub_button")
                        ) {
                            Icon(
                                imageVector = when (themeMode) {
                                    AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                    AppThemeMode.LIGHT -> Icons.Filled.LightMode
                                    AppThemeMode.DARK -> Icons.Filled.DarkMode
                                },
                                contentDescription = "Switch theme (${themeMode.label})",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showRuleBookDialog = true },
                            modifier = Modifier.testTag("open_rulebook_hub_button")
                        ) {
                            Icon(
                                Icons.Filled.MenuBook,
                                contentDescription = "Cricket Rule Book & Umpire AI",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showScanCoachQr = true },
                            modifier = Modifier.testTag("scan_coach_qr_hub_button")
                        ) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "Scan Coach QR Live Score Offline",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showBeginnerGuide = true },
                            modifier = Modifier.testTag("open_beginner_guide_hub_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "First-time scorer guide",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showProfileSheet = true },
                            modifier = Modifier.testTag("open_profile_sheet_button")
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = "Scorer profile and beginner mode"
                            )
                        }
                        if (hubMode == 1 && isGoogleSignedIn) {
                            IconButton(
                                onClick = { showJoinLeague = true },
                                modifier = Modifier.testTag("join_league_action")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = "Join league with code")
                            }
                            IconButton(
                                onClick = { showCreateLeague = true },
                                modifier = Modifier.testTag("create_league_action")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Create league")
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            floatingActionButton = {
                if (hubMode == 0) {
                    ExtendedFloatingActionButton(
                        onClick = { showGullyWizard = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Filled.Bolt, contentDescription = null) },
                        text = { Text("Quick Gully / Sunday Match", fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .windowInsetsPadding(if (isWideScreen) WindowInsets.navigationBars else WindowInsets(0))
                            .testTag("quick_gully_fab")
                    )
                } else if (hubMode == 1 && activeLeague != null && isScorer && selectedTab == 0 && teams.size >= 2) {
                    ExtendedFloatingActionButton(
                        onClick = { showNewMatchWizard = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                        text = { Text("New League Match", fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .windowInsetsPadding(if (isWideScreen) WindowInsets.navigationBars else WindowInsets(0))
                            .testTag("new_match_fab")
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && hubMode == 1 && activeLeague != null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    if (selectedTab == 0) Icons.Filled.SportsCricket else Icons.Outlined.SportsCricket,
                                    contentDescription = "Matches"
                                )
                            },
                            label = { Text("Matches") },
                            modifier = Modifier.testTag("nav_matches")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups,
                                    contentDescription = "Teams"
                                )
                            },
                            label = { Text("Squads") },
                            modifier = Modifier.testTag("nav_squads")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    if (selectedTab == 2) Icons.Filled.BarChart else Icons.Outlined.BarChart,
                                    contentDescription = "Stats"
                                )
                            },
                            label = { Text("Stats & NRR") },
                            modifier = Modifier.testTag("nav_stats")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Top Mode Switcher: Gully & Sunday Pickup vs Match Archives vs Local Leagues
                val archiveCount = remember(gullyMatches, matches, archivedMatchIds) {
                    val ids = mutableSetOf<String>()
                    gullyMatches.forEach { b ->
                        if (b.match.status == MatchStatus.COMPLETED.wireValue || b.match.id in archivedMatchIds) {
                            ids.add(b.match.id)
                        }
                    }
                    matches.forEach { m ->
                        if (m.status == MatchStatus.COMPLETED.wireValue || m.id in archivedMatchIds) {
                            ids.add(m.id)
                        }
                    }
                    ids.size
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isGullySelected = hubMode == 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isGullySelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { hubMode = 0 }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("mode_gully_sunday_tab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isGullySelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val isSquadsSelected = hubMode == 3
                    Box(
                        modifier = Modifier
                            .weight(1.1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSquadsSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { hubMode = 3 }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("mode_saved_squads_tab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (savedSquads.isNotEmpty()) "Squads (${savedSquads.size})" else "Squads",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSquadsSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val isArchivesSelected = hubMode == 2
                    Box(
                        modifier = Modifier
                            .weight(1.15f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isArchivesSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { hubMode = 2 }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("mode_match_archives_tab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (archiveCount > 0) "Archives ($archiveCount)" else "Archives",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isArchivesSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val isLeagueSelected = hubMode == 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isLeagueSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { hubMode = 1 }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("mode_cloud_league_tab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Leagues",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isLeagueSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (hubMode == 3) {
                    SavedSquadsSection(
                        savedSquads = savedSquads,
                        canImportToCloudLeague = isGoogleSignedIn && activeLeague != null && isScorer,
                        activeLeagueName = activeLeague?.name,
                        onSaveOrUpdateSquad = { id, name, shortCode, colorHex, sqPlayers ->
                            localRepository.saveOrUpdateSquad(
                                id = id,
                                name = name,
                                shortCode = shortCode,
                                colorHex = colorHex,
                                players = sqPlayers
                            )
                        },
                        onQuickAddPlayer = { sqId, pName, role ->
                            localRepository.addPlayerToSavedSquad(sqId, pName, role)
                        },
                        onDeleteSquad = { sqId ->
                            localRepository.deleteSavedSquad(sqId)
                        },
                        onImportToCloudLeague = { sq ->
                            viewModel?.importSavedSquadToLeague(sq)
                        },
                        onStartMatchWithSquads = {
                            hubMode = 0
                            showGullyWizard = true
                        }
                    )
                } else if (hubMode == 2) {
                    MatchArchivesSection(
                        gullyMatches = gullyMatches,
                        leagueMatches = matches,
                        activeLeagueName = activeLeague?.name,
                        archivedMatchIds = archivedMatchIds,
                        onOpenMatch = onOpenMatch,
                        onToggleArchiveMatch = { matchId ->
                            localRepository.toggleArchiveMatch(matchId)
                        },
                        onShareGullyQr = { bundle ->
                            gullyBundleForQrShare = bundle
                        },
                        onDeleteGullyMatch = { matchId ->
                            localRepository.deleteGullyMatch(matchId)
                        },
                        onStartNewMatch = {
                            hubMode = 0
                            showGullyWizard = true
                        }
                    )
                } else if (hubMode == 0) {
                    GullySundayHubContent(
                        gullyMatches = gullyMatches,
                        archivedMatchIds = archivedMatchIds,
                        savedSquadsCount = savedSquads.size,
                        beginnerMode = beginnerMode,
                        onToggleBeginnerMode = { localRepository.setBeginnerMode(!beginnerMode) },
                        onOpenBeginnerGuide = { showBeginnerGuide = true },
                        onOpenRuleBook = { showRuleBookDialog = true },
                        onOpenMatchArchives = { hubMode = 2 },
                        onOpenSavedSquads = { hubMode = 3 },
                        onScanCoachQr = { showScanCoachQr = true },
                        onStartNewGullyMatch = { showGullyWizard = true },
                        onOpenGullyMatch = { matchId ->
                            onOpenMatch(LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID, matchId)
                        },
                        onToggleArchiveGullyMatch = { matchId ->
                            localRepository.toggleArchiveMatch(matchId)
                        },
                        onShareGullyQr = { bundle ->
                            gullyBundleForQrShare = bundle
                        },
                        onEditGullyRosterNames = { bundle ->
                            gullyBundleForRosterEdit = bundle
                        },
                        onDeleteGullyMatch = { matchId ->
                            localRepository.deleteGullyMatch(matchId)
                        }
                    )
                } else if (!isGoogleSignedIn) {
                    OfflineOtpCloudLeagueNotice(
                        onSwitchToGully = { hubMode = 0 },
                        onSignInWithGoogle = onSignOut
                    )
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWideScreen && activeLeague != null) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                NavigationRailItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Filled.SportsCricket, contentDescription = "Matches") },
                                    label = { Text("Matches") }
                                )
                                NavigationRailItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Squads") },
                                    label = { Text("Squads") }
                                )
                                NavigationRailItem(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    icon = { Icon(Icons.Filled.BarChart, contentDescription = "Stats") },
                                    label = { Text("Stats") }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            when (leaguesState) {
                                is UiState.Loading -> {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                is UiState.Error -> {
                                    EmptyLeagueWelcome(
                                        message = (leaguesState as UiState.Error).message,
                                        onCreateLeague = { showCreateLeague = true },
                                        onJoinLeague = { showJoinLeague = true },
                                        onStartQuickGullyMatch = { showGullyWizard = true }
                                    )
                                }
                                is UiState.Success -> {
                                    if (leagues.isEmpty() || activeLeague == null) {
                                        EmptyLeagueWelcome(
                                            message = "Create a full multi-team league in 20 seconds, join with a 6-character code, or start an instant Sunday / Gully match with zero setup.",
                                            onCreateLeague = { showCreateLeague = true },
                                            onJoinLeague = { showJoinLeague = true },
                                            onStartQuickGullyMatch = { showGullyWizard = true }
                                        )
                                    } else {
                                        val league = activeLeague!!
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .widthIn(max = 760.dp),
                                            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (leagues.size > 1) {
                                                item {
                                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        items(leagues, key = { it.id }) { itemLeague ->
                                                            FilterChip(
                                                                selected = itemLeague.id == league.id,
                                                                onClick = { viewModel?.selectLeague(itemLeague.id) },
                                                                label = { Text(itemLeague.name) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            item {
                                                LeagueControlBanner(
                                                    league = league,
                                                    isScorer = isScorer,
                                                    ownerPin = ownerPin,
                                                    revealPin = revealPin,
                                                    onTogglePin = { revealPin = !revealPin },
                                                    onTakeOverScoring = { showTakeoverPin = true }
                                                )
                                            }

                                            when (selectedTab) {
                                                0 -> {
                                                    if (teams.size < 2) {
                                                        item {
                                                            SetupNextStepCard(
                                                                teamsCount = teams.size,
                                                                isScorer = isScorer,
                                                                onGoToSquads = { selectedTab = 1 },
                                                                onAddTeam = { showAddTeam = true }
                                                            )
                                                        }
                                                    }
                                                    if (matches.isEmpty()) {
                                                        item {
                                                            EmptySectionCard(
                                                                title = "No League Matches Scored Yet",
                                                                subtitle = if (teams.size >= 2 && isScorer) {
                                                                    "Tap New League Match below to record the toss and launch the live ball pad."
                                                                } else {
                                                                    "Add at least 2 teams and 2 batters per side in the Squads tab to start scoring."
                                                                }
                                                            )
                                                        }
                                                    } else {
                                                        items(matches, key = { it.id }) { match ->
                                                            MatchSummaryCard(
                                                                match = match,
                                                                isArchived = match.id in archivedMatchIds,
                                                                onToggleArchive = { localRepository.toggleArchiveMatch(match.id) },
                                                                onClick = { onOpenMatch(league.id, match.id) }
                                                            )
                                                        }
                                                    }
                                                }
                                                1 -> {
                                                    item {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "TEAMS & SQUADS (${teams.size})",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                            if (isScorer) {
                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    OutlinedButton(
                                                                        onClick = { hubMode = 3 },
                                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                                        modifier = Modifier.testTag("cloud_import_saved_squads_button")
                                                                    ) {
                                                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text("Saved (${savedSquads.size})")
                                                                    }
                                                                    OutlinedButton(
                                                                        onClick = { showAddTeam = true },
                                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                                        modifier = Modifier.testTag("add_team_button")
                                                                    ) {
                                                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text("Add Team")
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    if (teams.isEmpty()) {
                                                        item {
                                                            EmptySectionCard(
                                                                title = "No Teams Registered",
                                                                subtitle = "Add your local league teams and players to track live career stats."
                                                            )
                                                        }
                                                    } else {
                                                        items(teams, key = { it.id }) { team ->
                                                            val teamPlayers = players.filter { it.teamId == team.id }
                                                            TeamSquadCard(
                                                                team = team,
                                                                players = teamPlayers,
                                                                isScorer = isScorer,
                                                                onAddPlayer = { addPlayerForTeamId = team.id },
                                                                onInspectPlayer = { inspectedPlayer = it },
                                                                onRenamePlayer = { playerToRenameInCloud = it }
                                                            )
                                                        }
                                                    }
                                                }
                                                2 -> {
                                                    item {
                                                        PointsTableCard(
                                                            teams = teams,
                                                            ballsPerOver = league.ballsPerOver.toInt()
                                                        )
                                                    }
                                                    item {
                                                        LeaderboardSection(
                                                            title = "ORANGE CAP • TOP RUNS",
                                                            accent = LocalCricketColors.current.orangeCap,
                                                            players = players.sortedByDescending { it.runs }.take(5),
                                                            teamsById = teamsById,
                                                            statSelector = { "${it.runs} runs (${CricketScoringEngine.formatRate(it.strikeRate)} SR)" },
                                                            onPlayerClick = { inspectedPlayer = it }
                                                        )
                                                    }
                                                    item {
                                                        LeaderboardSection(
                                                            title = "PURPLE CAP • TOP WICKETS",
                                                            accent = LocalCricketColors.current.purpleCap,
                                                            players = players.sortedByDescending { it.wickets }.take(5),
                                                            teamsById = teamsById,
                                                            statSelector = { "${it.wickets} wkts (${CricketScoringEngine.formatRate(it.bowlingEconomy)} econ)" },
                                                            onPlayerClick = { inspectedPlayer = it }
                                                        )
                                                    }
                                                    item {
                                                        LeaderboardSection(
                                                            title = "MVP IMPACT INDEX",
                                                            accent = LocalCricketColors.current.maximumSix,
                                                            players = players.sortedByDescending { it.mvpPoints }.take(5),
                                                            teamsById = teamsById,
                                                            statSelector = { "${it.mvpRounded} pts • ${it.sixes}x6s" },
                                                            onPlayerClick = { inspectedPlayer = it }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGullyWizard) {
        GullyQuickMatchWizardDialog(
            savedSquads = savedSquads,
            onOpenSquadsManager = {
                showGullyWizard = false
                hubMode = 3
            },
            onSaveTeamsAsSquads = { aName, aShort, aPlayers, bName, bShort, bPlayers ->
                localRepository.saveOrUpdateSquad(
                    name = aName,
                    shortCode = aShort,
                    colorHex = "#10E88A",
                    players = aPlayers
                )
                localRepository.saveOrUpdateSquad(
                    name = bName,
                    shortCode = bShort,
                    colorHex = "#38BDF8",
                    players = bPlayers
                )
            },
            onDismiss = { showGullyWizard = false },
            onStartGullyMatch = { config ->
                val bundle = localRepository.createQuickGullyMatch(
                    rules = config,
                    scorerUid = currentUserId,
                    scorerName = currentUserDisplayName
                )
                showGullyWizard = false
                onOpenMatch(LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID, bundle.match.id)
            }
        )
    }

    gullyBundleForRosterEdit?.let { bundle ->
        val freshBundle = gullyMatches.firstOrNull { it.match.id == bundle.match.id } ?: bundle
        val teamAId = freshBundle.match.teamAId
        val teamBId = freshBundle.match.teamBId
        ManageMatchRosterNamesDialog(
            teamAName = freshBundle.match.teamAName,
            teamBName = freshBundle.match.teamBName,
            teamAPlayers = freshBundle.players.filter { it.teamId == teamAId },
            teamBPlayers = freshBundle.players.filter { it.teamId == teamBId },
            onRenamePlayer = { pid, newName ->
                localRepository.renameGullyPlayer(freshBundle.match.id, pid, newName)
            },
            onAddFriendToTeam = { tid, _, name ->
                localRepository.addGullyPlayerMidMatch(freshBundle.match.id, tid, name, PlayerRole.ALL_ROUNDER)
            },
            teamAId = teamAId,
            teamBId = teamBId,
            onDismiss = { gullyBundleForRosterEdit = null }
        )
    }

    playerToRenameInCloud?.let { player ->
        RenamePlayerDialog(
            player = player,
            onDismiss = { playerToRenameInCloud = null },
            onConfirmRename = { newName ->
                viewModel?.renamePlayer(player.id, newName)
                playerToRenameInCloud = null
            }
        )
    }

    if (showBeginnerGuide) {
        BeginnerScoringGuideDialog(onDismiss = { showBeginnerGuide = false })
    }

    if (showRuleBookDialog) {
        RuleBookAndChatDialog(onDismiss = { showRuleBookDialog = false })
    }

    if (showProfileSheet) {
        UserProfileAndModeSheetDialog(
            profile = activeOtpProfile,
            googleDisplayName = currentUserDisplayName,
            googleEmail = null,
            isGoogleSignedIn = isGoogleSignedIn,
            beginnerModeEnabled = beginnerMode,
            onToggleBeginnerMode = { localRepository.setBeginnerMode(it) },
            themeMode = themeMode,
            onSelectThemeMode = { localRepository.setThemeMode(it) },
            onSaveProfile = { fullName, age, phone, email, role ->
                localRepository.updateActiveProfileDetails(
                    fullName = fullName,
                    age = age,
                    contactPhone = phone,
                    email = email,
                    preferredRole = role
                )
                showProfileSheet = false
            },
            onSignOut = {
                showProfileSheet = false
                onSignOut()
            },
            onDismiss = { showProfileSheet = false }
        )
    }

    if (showCreateLeague && viewModel != null) {
        CreateLeagueDialog(
            isBusy = isBusy,
            onDismiss = { showCreateLeague = false },
            onCreate = { name, season, preset, overs, playersPerSide, lastMan, wideRuns, nbRuns, rebowl, pin ->
                viewModel.createLeague(
                    name = name,
                    season = season,
                    preset = preset,
                    oversPerInnings = overs,
                    playersPerSide = playersPerSide,
                    lastManBatting = lastMan,
                    wideRuns = wideRuns,
                    noBallRuns = nbRuns,
                    rebowlExtras = rebowl,
                    scorerPin = pin
                ) {
                    showCreateLeague = false
                }
            }
        )
    }

    if (showJoinLeague && viewModel != null) {
        JoinLeagueDialog(
            isBusy = isBusy,
            onDismiss = { showJoinLeague = false },
            onJoin = { code ->
                viewModel.joinLeague(code) {
                    showJoinLeague = false
                }
            }
        )
    }

    if (showTakeoverPin && activeLeague != null && viewModel != null) {
        ScorerTakeoverDialog(
            isBusy = isBusy,
            currentScorerName = activeLeague!!.activeScorerName,
            onDismiss = { showTakeoverPin = false },
            onSubmitPin = { pin ->
                viewModel.takeOverScoringWithPin(activeLeague!!.id, pin) {
                    showTakeoverPin = false
                }
            }
        )
    }

    if (showAddTeam && viewModel != null) {
        AddTeamDialog(
            isBusy = isBusy,
            onDismiss = { showAddTeam = false },
            onAdd = { name, shortCode, colorHex ->
                viewModel.addTeam(name, shortCode, colorHex) {
                    showAddTeam = false
                }
            }
        )
    }

    if (addPlayerForTeamId != null && teams.isNotEmpty() && viewModel != null) {
        AddPlayerDialog(
            teams = teams,
            initialTeamId = addPlayerForTeamId,
            isBusy = isBusy,
            onDismiss = { addPlayerForTeamId = null },
            onAdd = { teamId, name, role ->
                viewModel.addPlayer(teamId, name, role) {
                    addPlayerForTeamId = null
                }
            }
        )
    }

    if (showNewMatchWizard && teams.size >= 2 && viewModel != null) {
        NewMatchWizardDialog(
            teams = teams,
            players = players,
            isBusy = isBusy,
            onDismiss = { showNewMatchWizard = false },
            onStartMatch = { teamA, teamB, tossWinner, decision, striker, nonStriker, bowler ->
                viewModel.startNewMatch(
                    teamA = teamA,
                    teamB = teamB,
                    tossWinnerTeamId = tossWinner,
                    tossDecision = decision,
                    strikerId = striker,
                    nonStrikerId = nonStriker,
                    bowlerId = bowler
                ) { matchId ->
                    showNewMatchWizard = false
                    activeLeague?.id?.let { lid -> onOpenMatch(lid, matchId) }
                }
            }
        )
    }

    inspectedPlayer?.let { player ->
        PlayerProfileSheet(
            player = player,
            team = teamsById[player.teamId],
            ballsPerOver = activeLeague?.ballsPerOver?.toInt() ?: 6,
            onDismiss = { inspectedPlayer = null }
        )
    }

    gullyBundleForQrShare?.let { bundle ->
        val freshBundle = gullyMatches.firstOrNull { it.match.id == bundle.match.id } ?: bundle
        val m = freshBundle.match
        val activeInn = if (m.currentInnings == 1L) freshBundle.innings1 else freshBundle.innings2
        val pById = freshBundle.players.associateBy { it.id }
        val bpo = m.ballsPerOver.toInt().coerceAtLeast(4)
        CoachOfflineQrGeneratorDialog(
            match = m,
            matchTitle = freshBundle.league.name,
            activeInnings = activeInn,
            playersById = pById,
            battingLines = CricketScoringEngine.extractBattingLines(activeInn, pById, m.strikerId, m.nonStrikerId),
            bowlingLines = CricketScoringEngine.extractBowlingLines(activeInn, pById, bpo),
            onDismiss = { gullyBundleForQrShare = null },
            onSimulatePlayerScan = { snap ->
                gullyBundleForQrShare = null
                val imported = localRepository.importOfflineQrSnapshot(snap, currentUserId)
                onOpenMatch(LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID, imported.match.id)
            }
        )
    }

    if (showScanCoachQr) {
        val localSnapshots = remember(gullyMatches) {
            gullyMatches.map { b ->
                val m = b.match
                val activeInn = if (m.currentInnings == 1L) b.innings1 else b.innings2
                val pById = b.players.associateBy { it.id }
                val bpo = m.ballsPerOver.toInt().coerceAtLeast(4)
                OfflineQrCodeCodec.buildSnapshot(
                    match = m,
                    matchTitle = b.league.name,
                    activeInnings = activeInn,
                    playersById = pById,
                    battingLines = CricketScoringEngine.extractBattingLines(activeInn, pById, m.strikerId, m.nonStrikerId),
                    bowlingLines = CricketScoringEngine.extractBowlingLines(activeInn, pById, bpo)
                )
            }
        }
        PlayerScanCoachQrDialog(
            recentLocalSnapshots = localSnapshots,
            onImportAndOpenMatch = { snap ->
                showScanCoachQr = false
                val imported = localRepository.importOfflineQrSnapshot(snap, currentUserId)
                onOpenMatch(LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID, imported.match.id)
            },
            onDismiss = { showScanCoachQr = false }
        )
    }
}

@Composable
private fun GullySundayHubContent(
    gullyMatches: List<GullyMatchBundle>,
    archivedMatchIds: Set<String>,
    savedSquadsCount: Int,
    beginnerMode: Boolean,
    onToggleBeginnerMode: () -> Unit,
    onOpenBeginnerGuide: () -> Unit,
    onOpenRuleBook: () -> Unit,
    onOpenMatchArchives: () -> Unit,
    onOpenSavedSquads: () -> Unit,
    onScanCoachQr: () -> Unit,
    onStartNewGullyMatch: () -> Unit,
    onOpenGullyMatch: (String) -> Unit,
    onToggleArchiveGullyMatch: (String) -> Unit,
    onShareGullyQr: (GullyMatchBundle) -> Unit,
    onEditGullyRosterNames: (GullyMatchBundle) -> Unit,
    onDeleteGullyMatch: (String) -> Unit
) {
    val cricketColors = LocalCricketColors.current
    val activeMatches = remember(gullyMatches, archivedMatchIds) {
        gullyMatches.filter { b ->
            b.match.id !in archivedMatchIds && b.match.status != MatchStatus.COMPLETED.wireValue
        }
    }
    val archivedOrCompletedMatches = remember(gullyMatches, archivedMatchIds) {
        gullyMatches.filter { b ->
            b.match.id in archivedMatchIds || b.match.status == MatchStatus.COMPLETED.wireValue
        }
    }
    val latestLiveMatch = activeMatches.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Instant 1-Tap Resume Banner if a match is currently live
            if (latestLiveMatch != null) {
                item {
                    val m = latestLiveMatch.match
                    val bpo = m.ballsPerOver
                    val scoreSummary = if (m.currentInnings == 1L) {
                        "${m.teamAShort}: ${m.innings1Runs}/${m.innings1Wickets} (${CricketScoringEngine.formatOvers(m.innings1LegalBalls, bpo)}/${m.oversPerInnings} ov)"
                    } else {
                        "${m.teamBShort}: ${m.innings2Runs}/${m.innings2Wickets} chasing ${m.targetRuns}"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                            .clickable { onOpenGullyMatch(m.id) }
                            .padding(14.dp)
                            .testTag("resume_live_match_banner"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "LIVE MATCH IN PROGRESS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = scoreSummary,
                                style = MaterialTheme.typography.labelLarge,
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
                                text = "${m.teamAName} vs ${m.teamBName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onOpenGullyMatch(m.id) },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Continue Scoring", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Hero Quick-Start Card with 1-2-3 First-Time Scorer Steps
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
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
                                Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = cricketColors.maximumSix,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "EASY 1-2-3 CRICKET SCORER",
                                style = MaterialTheme.typography.labelLarge,
                                color = cricketColors.maximumSix,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clickable { onToggleBeginnerMode() }
                                .testTag("hub_easy_mode_switch")
                        ) {
                            Text(
                                text = if (beginnerMode) "Easy Mode: ON" else "Pro Mode: ON",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = "Never used a cricket scoring app before? It takes just 3 simple steps:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // 1-2-3 Step Pills
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "1️⃣ Tap 'Start Match Now' — players are created automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "2️⃣ On each ball, tap 0, 1, 2, 4, 6, Wide, or OUT (tap Undo anytime!).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "3️⃣ Past & finished games are saved in 'Match Archives' above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartNewGullyMatch,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("start_gully_match_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Match Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenBeginnerGuide,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("hub_how_to_score_button")
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("How to Score")
                        }
                    }

                    // Labeled Quick Tools Row (Saved Squads, Match Archives, Rule Book & AI)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSavedSquads,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_saved_squads_banner_button")
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Squads ($savedSquadsCount)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMatchArchives,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_match_archives_banner_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Archives (${archivedOrCompletedMatches.size})",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenRuleBook,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Rules & AI",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onScanCoachQr,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("gully_scan_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan Coach's QR Score (Works Offline)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (gullyMatches.isEmpty()) {
                item {
                    EmptySectionCard(
                        title = "No Matches Yet — Ready When You Are!",
                        subtitle = "Tap 'Start Match Now' above to start a match in 10 seconds. Players are auto-created and can be renamed anytime."
                    )
                }
            } else {
                if (activeMatches.isNotEmpty()) {
                    item {
                        Text(
                            text = "LIVE & ACTIVE MATCHES (${activeMatches.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(activeMatches, key = { it.match.id }) { bundle ->
                        GullyMatchCard(
                            bundle = bundle,
                            isArchived = false,
                            onOpen = { onOpenGullyMatch(bundle.match.id) },
                            onToggleArchive = { onToggleArchiveGullyMatch(bundle.match.id) },
                            onShareQr = { onShareGullyQr(bundle) },
                            onEditNames = { onEditGullyRosterNames(bundle) },
                            onDelete = { onDeleteGullyMatch(bundle.match.id) }
                        )
                    }
                }

                if (archivedOrCompletedMatches.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "FINISHED & ARCHIVED MATCHES (${archivedOrCompletedMatches.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = onOpenMatchArchives,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open Full Archives", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    items(archivedOrCompletedMatches, key = { it.match.id }) { bundle ->
                        GullyMatchCard(
                            bundle = bundle,
                            isArchived = bundle.match.id in archivedMatchIds,
                            onOpen = { onOpenGullyMatch(bundle.match.id) },
                            onToggleArchive = { onToggleArchiveGullyMatch(bundle.match.id) },
                            onShareQr = { onShareGullyQr(bundle) },
                            onEditNames = { onEditGullyRosterNames(bundle) },
                            onDelete = { onDeleteGullyMatch(bundle.match.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GullyMatchCard(
    bundle: GullyMatchBundle,
    isArchived: Boolean,
    onOpen: () -> Unit,
    onToggleArchive: () -> Unit,
    onShareQr: () -> Unit,
    onEditNames: () -> Unit,
    onDelete: () -> Unit
) {
    val match = bundle.match
    val cricketColors = LocalCricketColors.current
    val isLive = match.status == MatchStatus.LIVE.wireValue || match.status == MatchStatus.INNINGS_BREAK.wireValue
    val bpo = match.ballsPerOver

    val inn1Text = if (match.innings1LegalBalls > 0L || match.innings1Runs > 0L || match.status != MatchStatus.UPCOMING.wireValue) {
        "${match.innings1Runs}/${match.innings1Wickets} (${CricketScoringEngine.formatOvers(match.innings1LegalBalls, bpo)})"
    } else "Yet to bat"
    val inn2Text = if (match.currentInnings == 2L || match.status == MatchStatus.COMPLETED.wireValue) {
        "${match.innings2Runs}/${match.innings2Wickets} (${CricketScoringEngine.formatOvers(match.innings2LegalBalls, bpo)})"
    } else if (match.status == MatchStatus.INNINGS_BREAK.wireValue) "Target ${match.innings1Runs + 1}" else "Yet to bat"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 1.dp,
                color = if (isLive) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else cricketColors.cardBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onOpen)
            .padding(16.dp)
            .testTag("gully_match_card_${match.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = (if (isArchived) "ARCHIVED • " else "") +
                        "${match.oversPerInnings} OV • ${match.ballsPerOver} BALLS/OV" +
                        (if (bundle.singleBatterSoloMode) " • SOLO BAT" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleArchive,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("archive_match_button_${match.id}")
                ) {
                    Icon(
                        imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        contentDescription = if (isArchived) "Restore from archive" else "Move to archive",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onShareQr,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("share_gully_qr_${match.id}")
                ) {
                    Icon(
                        Icons.Filled.QrCode2,
                        contentDescription = "Share offline QR score",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedButton(
                    onClick = onEditNames,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("edit_gully_roster_${match.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Rename players", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rename Players", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete match",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(match.teamAName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(inn1Text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(match.teamBName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(inn2Text, style = MaterialTheme.typography.labelLarge, color = cricketColors.boundaryFour, fontWeight = FontWeight.Bold)
        }

        if (match.resultText.isNotBlank()) {
            Text(
                text = match.resultText,
                style = MaterialTheme.typography.bodyMedium,
                color = cricketColors.maximumSix,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun OfflineOtpCloudLeagueNotice(
    onSwitchToGully: () -> Unit,
    onSignInWithGoogle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.SportsCricket,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text("Signed in with Offline OTP Mode", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "You are currently using Offline OTP Sign-In for low-network grounds. All Gully, Box, and Sunday T20 matches work 100% offline! To sync multi-phone Cloud Leagues, sign in with Google when you have internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onSwitchToGully,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Go to Gully / Sunday Matches", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSignInWithGoogle,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Switch to Google Sign-In")
        }
    }
}

@Composable
private fun LeagueControlBanner(
    league: League,
    isScorer: Boolean,
    ownerPin: String?,
    revealPin: Boolean,
    onTogglePin: () -> Unit,
    onTakeOverScoring: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "JOIN CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = league.joinCode,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (ownerPin != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "SCORER HANDOFF PIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (revealPin) ownerPin else "••••",
                            style = MaterialTheme.typography.titleLarge,
                            color = cricketColors.maximumSix,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (revealPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle Scorer PIN visibility",
                            tint = cricketColors.maximumSix
                        )
                    }
                }
            } else if (!isScorer) {
                OutlinedButton(
                    onClick = onTakeOverScoring,
                    modifier = Modifier.testTag("unlock_scoring_button")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Over Scoring")
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "SCORER ACCESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Text(
            text = "Active Scorer: ${league.activeScorerName} • ${league.memberUids.size} member${if (league.memberUids.size == 1) "" else "s"} synced",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MatchSummaryCard(
    match: Match,
    isArchived: Boolean = false,
    onToggleArchive: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    val isLive = match.status == MatchStatus.LIVE.wireValue || match.status == MatchStatus.INNINGS_BREAK.wireValue
    val bpo = match.ballsPerOver

    val inn1Text = if (match.innings1LegalBalls > 0L || match.innings1Runs > 0L || match.status != MatchStatus.UPCOMING.wireValue) {
        "${match.innings1Runs}/${match.innings1Wickets} (${CricketScoringEngine.formatOvers(match.innings1LegalBalls, bpo)})"
    } else "Yet to bat"
    val inn2Text = if (match.currentInnings == 2L || match.status == MatchStatus.COMPLETED.wireValue) {
        "${match.innings2Runs}/${match.innings2Wickets} (${CricketScoringEngine.formatOvers(match.innings2LegalBalls, bpo)})"
    } else if (match.status == MatchStatus.INNINGS_BREAK.wireValue) "Target ${match.innings1Runs + 1}" else "Yet to bat"

    val team1Name = if (match.innings1TeamId == match.teamAId) match.teamAName else match.teamBName
    val team2Name = if (match.innings2TeamId == match.teamAId) match.teamAName else match.teamBName

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = 1.dp,
                color = if (isLive) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else cricketColors.cardBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("match_card_${match.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = (if (isArchived) "ARCHIVED • " else "") + when (match.status) {
                        MatchStatus.LIVE.wireValue -> "LIVE • ${match.oversPerInnings} OV"
                        MatchStatus.INNINGS_BREAK.wireValue -> "INNINGS BREAK"
                        MatchStatus.COMPLETED.wireValue -> "FINAL"
                        else -> "UPCOMING"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Scorer: ${match.activeScorerName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onToggleArchive != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onToggleArchive,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("archive_match_button_${match.id}")
                    ) {
                        Icon(
                            imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = if (isArchived) "Restore from archive" else "Move to archive",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(team1Name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(inn1Text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(team2Name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(inn2Text, style = MaterialTheme.typography.labelMedium, color = cricketColors.boundaryFour, fontWeight = FontWeight.Bold)
        }

        if (isLive) {
            val liveIntel = remember(match) {
                MatchIntelligenceEngine.analyze(match, null, emptyMap())
            }
            CompactWinProbabilityStrip(
                intelligence = liveIntel,
                modifier = Modifier.testTag("match_card_win_prob_${match.id}")
            )
        }

        if (match.resultText.isNotBlank()) {
            Text(
                text = match.resultText,
                style = MaterialTheme.typography.bodyMedium,
                color = cricketColors.maximumSix,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TeamSquadCard(
    team: Team,
    players: List<Player>,
    isScorer: Boolean,
    onAddPlayer: () -> Unit,
    onInspectPlayer: (Player) -> Unit,
    onRenamePlayer: (Player) -> Unit
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(team.colorHex)) }
        .getOrElse { MaterialTheme.colorScheme.primary }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.dp, accent, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = team.shortCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(team.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${players.size} players • ${team.played}P ${team.won}W • ${team.points} pts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isScorer) {
                OutlinedButton(
                    onClick = onAddPlayer,
                    modifier = Modifier.testTag("add_player_team_${team.shortCode}")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Player")
                }
            }
        }

        if (players.isEmpty()) {
            Text(
                text = "Tap + Player to add squad members.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            players.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onInspectPlayer(p) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = PlayerRole.fromWire(p.role).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isScorer) {
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = { onRenamePlayer(p) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("rename_cloud_player_${p.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Rename ${p.name}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${p.runs}R • ${p.wickets}W • ${p.mvpRounded} MVP",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun PointsTableCard(
    teams: List<Team>,
    ballsPerOver: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "LEAGUE POINTS TABLE & NRR",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (teams.isEmpty()) {
            Text(
                text = "Add teams to generate live league standings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("TEAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(2.2f))
                Text("P", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
                Text("W", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
                Text("L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
                Text("PTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                Text("NRR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f))
            }
            teams.forEachIndexed { idx, t ->
                val nrr = t.netRunRate(ballsPerOver)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (idx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${idx + 1}. ${t.shortCode}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(2.2f))
                    Text("${t.played}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.6f))
                    Text("${t.won}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.6f))
                    Text("${t.lost}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.6f))
                    Text("${t.points}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f))
                    Text(
                        CricketScoringEngine.formatNrr(nrr),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (nrr >= 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardSection(
    title: String,
    accent: Color,
    players: List<Player>,
    teamsById: Map<String, Team>,
    statSelector: (Player) -> String,
    onPlayerClick: (Player) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        if (players.isEmpty()) {
            Text("No player stats recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            players.forEachIndexed { idx, player ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onPlayerClick(player) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${idx + 1}. ${player.name} (${teamsById[player.teamId]?.shortCode ?: ""})",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = statSelector(player),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupNextStepCard(
    teamsCount: Int,
    isScorer: Boolean,
    onGoToSquads: () -> Unit,
    onAddTeam: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Step ${if (teamsCount == 0) "1" else "2"}: Register Teams & Squads",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Add at least 2 teams ($teamsCount/2 ready) and 2 batters per team to begin scoring.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (isScorer) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onAddTeam) { Text("Add Team") }
                OutlinedButton(onClick = onGoToSquads) { Text("Open Squads") }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(18.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.SportsCricket,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp)
        )
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyLeagueWelcome(
    message: String,
    onCreateLeague: () -> Unit,
    onJoinLeague: () -> Unit,
    onStartQuickGullyMatch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SportsCricket,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text("Local Leagues & Sunday Cricket", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onStartQuickGullyMatch,
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalCricketColors.current.maximumSix,
                contentColor = LocalCricketColors.current.onAccentChip
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("empty_quick_gully_button")
        ) {
            Icon(Icons.Filled.Bolt, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Quick Gully / Sunday Match (10s)", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onCreateLeague,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("empty_create_league_button")
        ) {
            Text("Create Multi-Team League", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onJoinLeague,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("empty_join_league_button")
        ) {
            Text("Join League via 6-Char Code")
        }
    }
}
