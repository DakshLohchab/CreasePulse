package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.room.RoomSyncBadgeState
import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.domain.BatterMatchLine
import com.example.domain.BowlerMatchLine
import com.example.domain.CelebrationTier
import com.example.domain.CricketCelebrations
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryCelebration
import com.example.domain.DeliveryInput
import com.example.domain.MatchIntelligenceEngine
import com.example.domain.MatchIntelligenceSnapshot
import com.example.ui.components.ClassicBallScoringPad
import com.example.ui.components.CompactClassicScoreHeader
import com.example.ui.components.CreasePlayersCard
import com.example.ui.components.DeliveryCelebrationBanner
import com.example.ui.components.GuidedScoringCoachOverlay
import com.example.ui.components.GuidedScoringStep
import com.example.ui.components.LivePartnershipDashboard
import com.example.ui.components.ManhattanBarChart
import com.example.ui.components.MatchToolsSheetDialog
import com.example.ui.components.ProminentUndoBallButton
import com.example.ui.components.StadiumConfettiOverlay
import com.example.ui.components.WagonWheelCanvas
import com.example.ui.components.WinProbabilityMomentumMeter
import com.example.ui.components.WormComparisonChart
import com.example.ui.feedback.StadiumFeedbackController
import com.example.ui.theme.LocalCricketColors
import com.example.ui.viewmodel.MatchScoringViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchScoringScreen(
    viewModel: MatchScoringViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val league by viewModel.league.collectAsStateWithLifecycle()
    val match by viewModel.match.collectAsStateWithLifecycle()
    val innings1 by viewModel.innings1.collectAsStateWithLifecycle()
    val innings2 by viewModel.innings2.collectAsStateWithLifecycle()
    val players by viewModel.players.collectAsStateWithLifecycle()
    val teams by viewModel.teams.collectAsStateWithLifecycle()
    val isCommitting by viewModel.isCommitting.collectAsStateWithLifecycle()
    val promptNextBatter by viewModel.promptNextBatter.collectAsStateWithLifecycle()
    val promptNextBowler by viewModel.promptNextBowler.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBeginnerMode by viewModel.beginnerModeEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val allowConsecutiveBowler by viewModel.allowConsecutiveBowler.collectAsStateWithLifecycle()
    val singleBatterSoloMode by viewModel.singleBatterSoloMode.collectAsStateWithLifecycle()
    val declaredOneRunWallEnabled by viewModel.declaredOneRunWallEnabled.collectAsStateWithLifecycle()
    val roomSyncBadgeState by viewModel.roomSyncBadgeState.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val activeCelebration by viewModel.activeCelebration.collectAsStateWithLifecycle()
    val soundCuesEnabled by viewModel.soundCuesEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val minimalMotionEnabled by viewModel.minimalMotionEnabled.collectAsStateWithLifecycle()
    val sensoryTrigger by viewModel.sensoryTrigger.collectAsStateWithLifecycle()
    val guidedScoringCompleted by viewModel.guidedScoringCompleted.collectAsStateWithLifecycle()
    val liveIntelligence by viewModel.matchIntelligence.collectAsStateWithLifecycle()

    val haptic = LocalHapticFeedback.current
    var activeConfettiEventId by remember { mutableStateOf<Long?>(null) }
    var activeConfettiTier by remember { mutableStateOf<CelebrationTier?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissBanner()
        }
    }
    LaunchedEffect(activeCelebration?.eventId) {
        val current = activeCelebration ?: return@LaunchedEffect
        kotlinx.coroutines.delay(if (current.isMajorMilestone) 6500L else 3500L)
        viewModel.dismissCelebration()
    }
    LaunchedEffect(sensoryTrigger?.eventId) {
        val trigger = sensoryTrigger ?: return@LaunchedEffect
        if (hapticsEnabled) {
            haptic.performHapticFeedback(
                if (trigger.strongHaptic) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        if (soundCuesEnabled) {
            trigger.soundCue?.let { StadiumFeedbackController.playCue(it) }
        }
        if (!minimalMotionEnabled && trigger.confettiTier != null) {
            activeConfettiEventId = trigger.eventId
            activeConfettiTier = trigger.confettiTier
        }
        viewModel.consumeSensoryTrigger()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var captureShotWheel by remember { mutableStateOf(false) }
    var pendingShotRuns by remember { mutableStateOf<Int?>(null) }
    var showWicketDialog by remember { mutableStateOf(false) }
    var pendingExtraDialog by remember { mutableStateOf<ExtraType?>(null) }
    var showManualBatterPicker by remember { mutableStateOf(false) }
    var showManualBowlerPicker by remember { mutableStateOf(false) }
    var showSecondInningsSetup by remember { mutableStateOf(false) }
    var showTakeoverPinDialog by remember { mutableStateOf(false) }
    var showBeginnerGuideDialog by remember { mutableStateOf(false) }
    var showRuleBookDialog by remember { mutableStateOf(false) }
    var showDlsDialog by remember { mutableStateOf(false) }
    var showSuperOverDialog by remember { mutableStateOf(false) }
    var showShareScorecardDialog by remember { mutableStateOf(false) }
    var showManageAllNamesDialog by remember { mutableStateOf(false) }
    var showOfflineQrDialog by remember { mutableStateOf(false) }
    var showMatchToolsDialog by remember { mutableStateOf(false) }
    var playerToRename by remember { mutableStateOf<Player?>(null) }
    var inspectedPlayer by remember { mutableStateOf<Player?>(null) }

    val playersById = remember(players) { players.associateBy { it.id } }
    val teamsById = remember(teams) { teams.associateBy { it.id } }

    val currentMatch = match
    val currentLeague = league
    val isAuthorizedScorer = viewModel.isLocalGullyMatch ||
        currentLeague?.scorerUids?.contains(viewModel.currentUserId) == true
    val isActiveScorerOnMatch = viewModel.isLocalGullyMatch ||
        currentMatch?.activeScorerUid == viewModel.currentUserId

    // Guided Scoring Mode (coach-mark spotlight overlay + step-by-step tooltips for first-time scorers)
    var isGuidedTourActive by remember(currentMatch?.id) { mutableStateOf(false) }
    var autoTriggeredGuidedTour by remember(currentMatch?.id) { mutableStateOf(false) }
    var guidedStep by remember { mutableStateOf(GuidedScoringStep.SCOREBOARD) }
    var firstBallRecordedInTour by remember { mutableStateOf(false) }
    val guidedTargetBounds = remember { mutableStateMapOf<GuidedScoringStep, Rect>() }

    LaunchedEffect(
        currentMatch?.id,
        currentMatch?.status,
        guidedScoringCompleted,
        isBeginnerMode,
        isAuthorizedScorer
    ) {
        if (!autoTriggeredGuidedTour &&
            !guidedScoringCompleted &&
            isBeginnerMode &&
            isAuthorizedScorer &&
            currentMatch?.status == MatchStatus.LIVE.wireValue
        ) {
            autoTriggeredGuidedTour = true
            selectedTab = 0
            guidedStep = GuidedScoringStep.SCOREBOARD
            firstBallRecordedInTour = false
            isGuidedTourActive = true
        }
    }

    BackHandler(enabled = isGuidedTourActive) {
        isGuidedTourActive = false
        viewModel.setGuidedScoringCompleted(true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("match_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        if (isGuidedTourActive) {
                            Text(
                                text = "Guided Scoring Mode",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Step ${guidedStep.stepNumber} of 4 • First-ball walkthrough",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalCricketColors.current.liveEmerald
                            )
                        } else {
                            Text(
                                text = if (currentMatch != null) "${currentMatch.teamAShort} vs ${currentMatch.teamBShort}" else "Live Match",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (currentMatch != null) {
                                val syncSubtitle = when (roomSyncBadgeState) {
                                    RoomSyncBadgeState.ROOM_LOCAL_PERSISTED ->
                                        "Room DB Cached • ${currentMatch.ballsPerOver} balls/ov"
                                    RoomSyncBadgeState.SYNCING_TO_CLOUD ->
                                        "Syncing Room Queue (${pendingSyncCount}) to Cloud..."
                                    RoomSyncBadgeState.OFFLINE_SAVED_IN_ROOM ->
                                        if (pendingSyncCount > 0) {
                                            "Offline • $pendingSyncCount saved in Room DB (Tap to Sync)"
                                        } else {
                                            "Offline • Cached in Room DB"
                                        }
                                    RoomSyncBadgeState.CLOUD_AND_ROOM_SYNCED ->
                                        "Room Cached & Cloud Synced • ${currentMatch.activeScorerName}"
                                }
                                Text(
                                    text = syncSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (roomSyncBadgeState == RoomSyncBadgeState.OFFLINE_SAVED_IN_ROOM) {
                                        LocalCricketColors.current.maximumSix
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier
                                        .clickable(enabled = pendingSyncCount > 0) {
                                            viewModel.syncOfflineRoomQueueToCloud()
                                        }
                                        .testTag("room_sync_status_text")
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (isGuidedTourActive) {
                        TextButton(
                            onClick = {
                                isGuidedTourActive = false
                                viewModel.setGuidedScoringCompleted(true)
                            },
                            modifier = Modifier.testTag("top_bar_skip_guide_button")
                        ) {
                            Text(
                                text = "Skip Guide",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        if (currentMatch != null && currentMatch.status == MatchStatus.LIVE.wireValue) {
                            if (isAuthorizedScorer) {
                                IconButton(
                                    onClick = { viewModel.undoLastBall() },
                                    enabled = !isCommitting,
                                    modifier = Modifier.testTag("undo_ball_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last ball")
                                }
                                if (!isActiveScorerOnMatch && !viewModel.isLocalGullyMatch) {
                                    TextButton(onClick = { viewModel.claimActiveScoring() }) {
                                        Text("Claim", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            } else if (!viewModel.isLocalGullyMatch) {
                                OutlinedButton(
                                    onClick = { showTakeoverPinDialog = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.padding(end = 4.dp).testTag("match_takeover_button")
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Take Over", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        IconButton(
                            onClick = { showShareScorecardDialog = true },
                            modifier = Modifier.testTag("match_share_button")
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "Share scorecard summary or image",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showMatchToolsDialog = true },
                            modifier = Modifier.testTag("match_more_tools_button")
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "More match tools and settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (currentMatch == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Scaffold
        }

        val activeInnings = if (currentMatch.currentInnings == 1L) innings1 else innings2
        val bpo = currentMatch.ballsPerOver.toInt().coerceAtLeast(4)
        val battingLines = remember(activeInnings, playersById, currentMatch.strikerId, currentMatch.nonStrikerId) {
            CricketScoringEngine.extractBattingLines(
                activeInnings,
                playersById,
                currentMatch.strikerId,
                currentMatch.nonStrikerId
            )
        }
        val bowlingLines = remember(activeInnings, playersById, bpo) {
            CricketScoringEngine.extractBowlingLines(activeInnings, playersById, bpo)
        }
        val intelligence = liveIntelligence ?: remember(currentMatch, activeInnings, playersById) {
            MatchIntelligenceEngine.analyze(currentMatch, activeInnings, playersById)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isGuidedTourActive) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Live") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Scorecard") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Charts") })
                        Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Log") })
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                ) {
                    when (if (isGuidedTourActive) 0 else selectedTab) {
                        0 -> LiveScoringTab(
                            match = currentMatch,
                            activeInnings = activeInnings,
                            playersById = playersById,
                            battingLines = battingLines,
                            bowlingLines = bowlingLines,
                            intelligence = intelligence,
                            roomSyncBadgeState = roomSyncBadgeState,
                            isAuthorizedScorer = isAuthorizedScorer,
                            isCommitting = isCommitting,
                            isBeginnerMode = isBeginnerMode,
                            isGuidedTourActive = isGuidedTourActive,
                            guidedStep = guidedStep,
                            onRegisterGuidedTarget = { step, rect ->
                                guidedTargetBounds[step] = rect
                            },
                            minimalMotionEnabled = minimalMotionEnabled,
                            singleBatterSoloMode = singleBatterSoloMode,
                            activeCelebration = activeCelebration,
                            onDismissCelebration = { viewModel.dismissCelebration() },
                            onOpenMoreTools = { showMatchToolsDialog = true },
                            onOpenSuperOverSetup = { showSuperOverDialog = true },
                            onOpenShareScorecard = { showShareScorecardDialog = true },
                            onOpenManageNames = { showManageAllNamesDialog = true },
                            onRenameSinglePlayer = { p -> playerToRename = p },
                            onScoreRun = { runs ->
                                if (captureShotWheel && runs > 0) {
                                    pendingShotRuns = runs
                                } else {
                                    viewModel.scoreBall(DeliveryInput(runsOffBat = runs))
                                }
                            },
                            onOpenExtra = { pendingExtraDialog = it },
                            onOpenWicket = { showWicketDialog = true },
                            onSwapStrike = { viewModel.swapStrike() },
                            onPickBatter = { showManualBatterPicker = true },
                            onPickBowler = { showManualBowlerPicker = true },
                            onUndo = { viewModel.undoLastBall() },
                            onEndInnings = { viewModel.endInningsEarly() },
                            onStartSecondInnings = { showSecondInningsSetup = true },
                            onTakeOverScoring = { showTakeoverPinDialog = true }
                        )
                        1 -> ScorecardTab(
                            match = currentMatch,
                            innings1 = innings1,
                            innings2 = innings2,
                            playersById = playersById,
                            isAuthorizedScorer = isAuthorizedScorer,
                            onRenamePlayer = { playerToRename = it },
                            onInspectPlayer = { inspectedPlayer = it }
                        )
                        2 -> ChartsTab(
                            match = currentMatch,
                            innings1 = innings1,
                            innings2 = innings2,
                            playersById = playersById,
                            intelligence = intelligence,
                            roomSyncBadgeState = roomSyncBadgeState,
                            minimalMotionEnabled = minimalMotionEnabled,
                            isBeginnerMode = isBeginnerMode,
                            singleBatterSoloMode = singleBatterSoloMode
                        )
                        3 -> WagonWheelAndLogTab(
                            match = currentMatch,
                            innings1 = innings1,
                            innings2 = innings2,
                            playersById = playersById
                        )
                    }

                    StadiumConfettiOverlay(
                        burstEventId = activeConfettiEventId,
                        tier = activeConfettiTier,
                        minimalMotionEnabled = minimalMotionEnabled
                    )
                }
            }

            GuidedScoringCoachOverlay(
                visible = isGuidedTourActive && currentMatch.status == MatchStatus.LIVE.wireValue,
                currentStep = guidedStep,
                targetBoundsInRoot = guidedTargetBounds,
                strikerName = playersById[currentMatch.strikerId]?.name ?: "Striker",
                nonStrikerName = playersById[currentMatch.nonStrikerId]?.name ?: "Non-Striker",
                canSwapStrike = !singleBatterSoloMode &&
                    currentMatch.strikerId.isNotBlank() &&
                    currentMatch.nonStrikerId.isNotBlank(),
                firstBallRecordedInTour = firstBallRecordedInTour,
                minimalMotionEnabled = minimalMotionEnabled,
                onSwapStrikeDemo = { viewModel.swapStrike() },
                onScoreGuidedBall = { runs ->
                    viewModel.scoreBall(DeliveryInput(runsOffBat = runs))
                    firstBallRecordedInTour = true
                    guidedStep = GuidedScoringStep.UNDO_AND_READY
                },
                onUndoGuidedBall = {
                    viewModel.undoLastBall()
                    firstBallRecordedInTour = false
                },
                onNextStep = {
                    guidedStep.next()?.let { guidedStep = it }
                },
                onPrevStep = {
                    guidedStep.previous()?.let { guidedStep = it }
                },
                onSkip = {
                    isGuidedTourActive = false
                    viewModel.setGuidedScoringCompleted(true)
                },
                onFinish = {
                    isGuidedTourActive = false
                    viewModel.setGuidedScoringCompleted(true)
                }
            )
        }
    }

    // --- Interactive Scoring Modals & Sheets ---
    pendingShotRuns?.let { runs ->
        WagonWheelCaptureDialog(
            runsOffBat = runs,
            onDismiss = { pendingShotRuns = null },
            onConfirmZone = { zone ->
                pendingShotRuns = null
                viewModel.scoreBall(DeliveryInput(runsOffBat = runs, shotZone = zone))
            }
        )
    }

    val currentMatchVal = match
    if (showWicketDialog && currentMatchVal != null) {
        val fieldingSquad = players.filter { it.teamId == currentMatchVal.bowlingTeamId }
        WicketDetailsDialog(
            isFreeHit = currentMatchVal.isFreeHit,
            striker = playersById[currentMatchVal.strikerId],
            nonStriker = playersById[currentMatchVal.nonStrikerId],
            fieldingSquad = fieldingSquad,
            isBeginnerMode = isBeginnerMode,
            onDismiss = { showWicketDialog = false },
            onConfirmWicket = { input ->
                showWicketDialog = false
                viewModel.scoreBall(input)
            }
        )
    }

    pendingExtraDialog?.let { extra ->
        ExtrasDetailsDialog(
            initialType = extra,
            isBeginnerMode = isBeginnerMode,
            onDismiss = { pendingExtraDialog = null },
            onConfirmExtra = { input ->
                pendingExtraDialog = null
                viewModel.scoreBall(input)
            }
        )
    }

    if ((promptNextBatter || showManualBatterPicker) && currentMatchVal != null) {
        val activeInnings = if (currentMatchVal.currentInnings == 1L) innings1 else innings2
        // Retired Hurt batters are eligible to return to the crease later
        val outIds = activeInnings?.parsedBalls()
            ?.filter {
                it.isWicket &&
                    it.dismissedPlayerId.isNotBlank() &&
                    it.dismissalType != DismissalType.RETIRED_HURT.wireValue
            }
            ?.map { it.dismissedPlayerId }?.toSet().orEmpty()
        val availableBatters = players.filter {
            it.teamId == currentMatchVal.battingTeamId &&
                it.id != currentMatchVal.strikerId &&
                it.id != currentMatchVal.nonStrikerId &&
                it.id !in outIds
        }
        SelectPlayerDialog(
            title = "Select Next Batter (or Rename)",
            candidates = availableBatters,
            onRenamePlayer = { p -> playerToRename = p },
            onAddNewPlayer = { newName ->
                viewModel.addPlayerMidMatch(currentMatchVal.battingTeamId, newName)
            },
            onDismiss = {
                viewModel.dismissBatterPrompt()
                showManualBatterPicker = false
            },
            onSelect = { pid ->
                viewModel.selectNextBatter(pid)
                showManualBatterPicker = false
            }
        )
    }

    if ((promptNextBowler || showManualBowlerPicker) && currentMatchVal != null) {
        val lastBowler = playersById[currentMatchVal.bowlerId]
        val bowlingSquad = if (allowConsecutiveBowler) {
            players.filter { it.teamId == currentMatchVal.bowlingTeamId }
        } else {
            players.filter {
                it.teamId == currentMatchVal.bowlingTeamId && it.id != currentMatchVal.bowlerId
            }.ifEmpty {
                players.filter { it.teamId == currentMatchVal.bowlingTeamId }
            }
        }
        SelectPlayerDialog(
            title = "Select Bowler for Next Over",
            candidates = bowlingSquad,
            previousBowler = if (allowConsecutiveBowler) lastBowler else null,
            onRenamePlayer = { p -> playerToRename = p },
            onAddNewPlayer = { newName ->
                viewModel.addPlayerMidMatch(currentMatchVal.bowlingTeamId, newName)
            },
            onDismiss = {
                viewModel.dismissBowlerPrompt()
                showManualBowlerPicker = false
            },
            onSelect = { pid ->
                viewModel.selectBowler(pid)
                showManualBowlerPicker = false
            }
        )
    }

    if (showSecondInningsSetup && currentMatchVal != null) {
        val batting2 = players.filter { it.teamId == currentMatchVal.innings2TeamId }
        val bowling2 = players.filter { it.teamId == currentMatchVal.innings1TeamId }
        SecondInningsSetupDialog(
            battingSquad = batting2,
            bowlingSquad = bowling2,
            targetRuns = currentMatchVal.innings1Runs + 1L,
            singleBatterSoloMode = singleBatterSoloMode,
            onRenamePlayer = { p -> playerToRename = p },
            onDismiss = { showSecondInningsSetup = false },
            onStart = { s, ns, b ->
                showSecondInningsSetup = false
                viewModel.startSecondInnings(s, ns, b)
            }
        )
    }

    if (showTakeoverPinDialog && currentMatchVal != null) {
        ScorerTakeoverDialog(
            isBusy = isCommitting,
            currentScorerName = currentMatchVal.activeScorerName,
            onDismiss = { showTakeoverPinDialog = false },
            onSubmitPin = { pin ->
                viewModel.takeOverScoringWithPin(pin) {
                    showTakeoverPinDialog = false
                }
            }
        )
    }

    if (showBeginnerGuideDialog) {
        BeginnerScoringGuideDialog(
            onDismiss = { showBeginnerGuideDialog = false }
        )
    }

    if (showManageAllNamesDialog && currentMatchVal != null) {
        val teamAPlayers = players.filter { it.teamId == currentMatchVal.teamAId }
        val teamBPlayers = players.filter { it.teamId == currentMatchVal.teamBId }
        ManageMatchRosterNamesDialog(
            teamAName = currentMatchVal.teamAName,
            teamBName = currentMatchVal.teamBName,
            teamAPlayers = teamAPlayers,
            teamBPlayers = teamBPlayers,
            teamAId = currentMatchVal.teamAId,
            teamBId = currentMatchVal.teamBId,
            onRenamePlayer = { pid, newName ->
                viewModel.renamePlayer(pid, newName)
            },
            onAddFriendToTeam = { teamId, _, friendName ->
                viewModel.addPlayerMidMatch(teamId, friendName)
            },
            onDismiss = { showManageAllNamesDialog = false }
        )
    }

    playerToRename?.let { p ->
        RenamePlayerDialog(
            player = p,
            onDismiss = { playerToRename = null },
            onConfirmRename = { updatedName ->
                viewModel.renamePlayer(p.id, updatedName)
                playerToRename = null
            }
        )
    }

    inspectedPlayer?.let { p ->
        PlayerProfileSheet(
            player = p,
            team = teamsById[p.teamId],
            ballsPerOver = currentMatchVal?.ballsPerOver?.toInt() ?: 6,
            onDismiss = { inspectedPlayer = null }
        )
    }

    if (showOfflineQrDialog && currentMatchVal != null) {
        val activeInningsForQr = if (currentMatchVal.currentInnings == 1L) innings1 else innings2
        val bpoForQr = currentMatchVal.ballsPerOver.toInt().coerceAtLeast(4)
        val batLinesForQr = CricketScoringEngine.extractBattingLines(
            activeInningsForQr,
            playersById,
            currentMatchVal.strikerId,
            currentMatchVal.nonStrikerId
        )
        val bowlLinesForQr = CricketScoringEngine.extractBowlingLines(
            activeInningsForQr,
            playersById,
            bpoForQr
        )
        CoachOfflineQrGeneratorDialog(
            match = currentMatchVal,
            matchTitle = currentLeague?.name ?: "${currentMatchVal.teamAShort} vs ${currentMatchVal.teamBShort}",
            activeInnings = activeInningsForQr,
            playersById = playersById,
            battingLines = batLinesForQr,
            bowlingLines = bowlLinesForQr,
            onDismiss = { showOfflineQrDialog = false }
        )
    }

    if (showRuleBookDialog) {
        RuleBookAndChatDialog(onDismiss = { showRuleBookDialog = false })
    }

    if (showDlsDialog && currentMatchVal != null) {
        DlsCalculatorDialog(
            match = currentMatchVal,
            canApplyToMatch = isAuthorizedScorer,
            onApplyDlsTarget = { revTarget, revOvers ->
                viewModel.applyDlsTarget(revTarget, revOvers)
            },
            onDismiss = { showDlsDialog = false }
        )
    }

    if (showSuperOverDialog && currentMatchVal != null) {
        SuperOverSetupDialog(
            match = currentMatchVal,
            players = players,
            singleBatterSoloMode = singleBatterSoloMode,
            onStartSuperOver = { s, ns, b ->
                viewModel.startSuperOver(s, ns, b)
            },
            onDismiss = { showSuperOverDialog = false }
        )
    }

    if (showShareScorecardDialog && currentMatchVal != null) {
        ShareScorecardDialog(
            match = currentMatchVal,
            innings1 = innings1,
            innings2 = innings2,
            playersById = playersById,
            onDismiss = { showShareScorecardDialog = false }
        )
    }

    if (showMatchToolsDialog && currentMatchVal != null) {
        MatchToolsSheetDialog(
            isAuthorizedScorer = isAuthorizedScorer,
            isLive = currentMatchVal.status == MatchStatus.LIVE.wireValue,
            isCommitting = isCommitting,
            isBeginnerMode = isBeginnerMode,
            themeMode = themeMode,
            soundCuesEnabled = soundCuesEnabled,
            hapticsEnabled = hapticsEnabled,
            minimalMotionEnabled = minimalMotionEnabled,
            captureShotWheel = captureShotWheel,
            declaredOneRunWallEnabled = declaredOneRunWallEnabled,
            dlsApplied = currentMatchVal.dlsApplied,
            onDismiss = { showMatchToolsDialog = false },
            onScorePenaltyFive = {
                viewModel.scoreBall(DeliveryInput(extraType = ExtraType.PENALTY))
            },
            onScoreDeclaredWallRun = {
                viewModel.scoreBall(DeliveryInput(runsOffBat = 1))
            },
            onToggleShotWheel = { captureShotWheel = it },
            onToggleBeginnerMode = { viewModel.setBeginnerMode(!isBeginnerMode) },
            onCycleThemeMode = { viewModel.cycleThemeMode() },
            onToggleSound = { viewModel.setSoundCuesEnabled(!soundCuesEnabled) },
            onToggleHaptics = { viewModel.setHapticsEnabled(!hapticsEnabled) },
            onToggleMinimalMotion = { viewModel.setMinimalMotionEnabled(!minimalMotionEnabled) },
            onStartGuidedTour = {
                selectedTab = 0
                guidedStep = GuidedScoringStep.SCOREBOARD
                firstBallRecordedInTour = false
                isGuidedTourActive = true
            },
            onOpenBeginnerGuide = { showBeginnerGuideDialog = true },
            onOpenRuleBook = { showRuleBookDialog = true },
            onOpenDlsCalculator = { showDlsDialog = true },
            onOpenShareScorecard = { showShareScorecardDialog = true },
            onOpenOfflineQr = { showOfflineQrDialog = true },
            onOpenManageNames = { showManageAllNamesDialog = true }
        )
    }
}

@Composable
private fun LiveScoringTab(
    match: Match,
    activeInnings: InningsDoc?,
    playersById: Map<String, Player>,
    battingLines: List<BatterMatchLine>,
    bowlingLines: List<BowlerMatchLine>,
    intelligence: MatchIntelligenceSnapshot,
    roomSyncBadgeState: RoomSyncBadgeState,
    isAuthorizedScorer: Boolean,
    isCommitting: Boolean,
    isBeginnerMode: Boolean,
    isGuidedTourActive: Boolean,
    guidedStep: GuidedScoringStep,
    onRegisterGuidedTarget: (GuidedScoringStep, Rect) -> Unit,
    minimalMotionEnabled: Boolean,
    singleBatterSoloMode: Boolean,
    activeCelebration: DeliveryCelebration?,
    onDismissCelebration: () -> Unit,
    onOpenMoreTools: () -> Unit,
    onOpenSuperOverSetup: () -> Unit,
    onOpenShareScorecard: () -> Unit,
    onOpenManageNames: () -> Unit,
    onRenameSinglePlayer: (Player) -> Unit,
    onScoreRun: (Int) -> Unit,
    onOpenExtra: (ExtraType) -> Unit,
    onOpenWicket: () -> Unit,
    onSwapStrike: () -> Unit,
    onPickBatter: () -> Unit,
    onPickBowler: () -> Unit,
    onUndo: () -> Unit,
    onEndInnings: () -> Unit,
    onStartSecondInnings: () -> Unit,
    onTakeOverScoring: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    val coroutineScope = rememberCoroutineScope()
    val battingTeamName = if (match.battingTeamId == match.teamAId) match.teamAName else match.teamBName
    val thisOverBalls = remember(activeInnings, match.ballsPerOver) {
        CricketScoringEngine.currentOverBalls(activeInnings, match.ballsPerOver)
    }
    val lastRecordedBall = remember(activeInnings) {
        activeInnings?.parsedBalls()?.lastOrNull()
    }

    val strikerPlayer = playersById[match.strikerId]
    val nonStrikerPlayer = playersById[match.nonStrikerId]
    val bowlerPlayer = playersById[match.bowlerId]

    val strikerLine = battingLines.firstOrNull { it.playerId == match.strikerId }
    val nonStrikerLine = battingLines.firstOrNull { it.playerId == match.nonStrikerId }
    val bowlerLine = bowlingLines.firstOrNull { it.playerId == match.bowlerId }

    val listState = rememberLazyListState()
    LaunchedEffect(isGuidedTourActive, guidedStep, match.status) {
        if (isGuidedTourActive && match.status == MatchStatus.LIVE.wireValue) {
            val targetIdx = when (guidedStep) {
                GuidedScoringStep.SCOREBOARD -> 0
                GuidedScoringStep.STRIKER_CREASE -> 2
                GuidedScoringStep.FIRST_BALL_KEYPAD -> 3
                GuidedScoringStep.UNDO_AND_READY -> 3
            }
            listState.animateScrollToItem(targetIdx)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Compact Classic Score Header (Guided Step 1 Spotlight Target)
        item(key = "scoreboard") {
            CompactClassicScoreHeader(
                match = match,
                battingTeamName = battingTeamName,
                intelligence = intelligence,
                onTapWinProbPill = {
                    coroutineScope.launch {
                        val insightsIdx = if (isAuthorizedScorer) 4 else 3
                        listState.animateScrollToItem(insightsIdx)
                    }
                },
                modifier = Modifier.onGloballyPositioned { coords ->
                    onRegisterGuidedTarget(GuidedScoringStep.SCOREBOARD, coords.boundsInRoot())
                }
            )
        }

        // 2. Animated Milestone & Ball Event Emoji Appreciation Banner (collapses to 0dp when idle)
        item(key = "celebration") {
            DeliveryCelebrationBanner(
                celebration = activeCelebration,
                onDismiss = onDismissCelebration,
                minimalMotionEnabled = minimalMotionEnabled
            )
        }

        // 3. Completed / Innings Break Banners OR Classic Single-Screen Scoring Console
        if (match.status == MatchStatus.COMPLETED.wireValue) {
            item(key = "match_completed_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cricketColors.maximumSix.copy(alpha = 0.14f))
                        .border(1.dp, cricketColors.maximumSix, RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = cricketColors.maximumSix, modifier = Modifier.size(34.dp))
                    Text(match.resultText, style = MaterialTheme.typography.titleLarge, color = cricketColors.maximumSix, fontWeight = FontWeight.Bold)
                    if (match.mvpPlayerName.isNotBlank()) {
                        Text("Player of the Match: ${match.mvpPlayerName}", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        text = "✓ Saved automatically in Match Archives",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (match.winnerTeamId.isBlank() && !match.isSuperOver && isAuthorizedScorer) {
                        Button(
                            onClick = onOpenSuperOverSetup,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cricketColors.maximumSix,
                                contentColor = cricketColors.onAccentChip
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("play_super_over_button")
                        ) {
                            Icon(Icons.Filled.FlashOn, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Super Over Tie-Breaker!", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenShareScorecard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Final Result & Image")
                    }
                    if (isAuthorizedScorer && lastRecordedBall != null) {
                        ProminentUndoBallButton(
                            lastBall = lastRecordedBall,
                            isCommitting = isCommitting,
                            onUndo = onUndo,
                            headline = "MIS-TAP? UNDO FINAL BALL"
                        )
                    }
                }
            }
        } else if (match.status == MatchStatus.INNINGS_BREAK.wireValue) {
            item(key = "innings_break_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1st Innings Complete!", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Target to win: ${match.innings1Runs + 1} runs in ${match.oversPerInnings} overs.", style = MaterialTheme.typography.bodyLarge)
                    if (isAuthorizedScorer) {
                        Button(
                            onClick = onStartSecondInnings,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_second_innings_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start 2nd Innings", fontWeight = FontWeight.Bold)
                        }
                        if (lastRecordedBall != null) {
                            ProminentUndoBallButton(
                                lastBall = lastRecordedBall,
                                isCommitting = isCommitting,
                                onUndo = onUndo,
                                headline = "MIS-TAP? UNDO LAST BALL"
                            )
                        }
                    }
                }
            }
        } else {
            // Only show a focused 1-tap action CTA when a new batter or bowler is required right now
            if (isAuthorizedScorer && (match.strikerId.isBlank() || match.bowlerId.isBlank())) {
                item(key = "required_selection_prompt") {
                    val needsBatter = match.strikerId.isBlank()
                    Button(
                        onClick = if (needsBatter) onPickBatter else onPickBowler,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cricketColors.maximumSix,
                            contentColor = cricketColors.onAccentChip
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (needsBatter) "prompt_pick_next_batter_btn" else "prompt_pick_next_bowler_btn")
                    ) {
                        Text(
                            text = if (needsBatter) "Wicket Fell — Tap to Pick Next Batter" else "Over Complete — Tap to Pick Next Bowler",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Familiar Tabular Batters, Bowler & This Over Card (Guided Step 2 Spotlight Target)
            item(key = "crease_players") {
                CreasePlayersCard(
                    match = match,
                    strikerPlayer = strikerPlayer,
                    nonStrikerPlayer = nonStrikerPlayer,
                    bowlerPlayer = bowlerPlayer,
                    strikerLine = strikerLine,
                    nonStrikerLine = nonStrikerLine,
                    bowlerLine = bowlerLine,
                    isAuthorizedScorer = isAuthorizedScorer,
                    isBeginnerMode = isBeginnerMode,
                    singleBatterSoloMode = singleBatterSoloMode,
                    onSwapStrike = onSwapStrike,
                    onPickBatter = onPickBatter,
                    onPickBowler = onPickBowler,
                    onOpenManageNames = onOpenManageNames,
                    onRenameSinglePlayer = onRenameSinglePlayer,
                    thisOverBalls = thisOverBalls,
                    showThisOverStrip = true,
                    ballPillContent = { ball -> BallPill(ball) },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        onRegisterGuidedTarget(GuidedScoringStep.STRIKER_CREASE, coords.boundsInRoot())
                    }
                )
            }

            // Classic Single-Panel Scoring Pad OR Spectator Takeover View (Guided Step 3 & 4 Target)
            if (!isAuthorizedScorer) {
                item(key = "spectator_win_prob_meter") {
                    WinProbabilityMomentumMeter(
                        intelligence = intelligence,
                        syncBadgeState = roomSyncBadgeState,
                        minimalMotionEnabled = minimalMotionEnabled
                    )
                }
                item(key = "spectator_banner") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Live Spectator View", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Scorer's phone battery died or need to take over? Enter the 4-digit League Scorer PIN to unlock the ball pad immediately.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onTakeOverScoring,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Take Over Scoring with PIN", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                item(key = "ball_keypad") {
                    ClassicBallScoringPad(
                        isCommitting = isCommitting,
                        isBeginnerMode = isBeginnerMode,
                        singleBatterSoloMode = singleBatterSoloMode,
                        lastRecordedBall = lastRecordedBall,
                        onScoreRun = onScoreRun,
                        onOpenExtra = onOpenExtra,
                        onOpenWicket = onOpenWicket,
                        onSwapStrike = onSwapStrike,
                        onPickBowler = onPickBowler,
                        onEndInnings = onEndInnings,
                        onOpenMoreTools = onOpenMoreTools,
                        onUndo = onUndo,
                        onRegisterUndoTarget = { rect ->
                            onRegisterGuidedTarget(GuidedScoringStep.UNDO_AND_READY, rect)
                        },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            onRegisterGuidedTarget(GuidedScoringStep.FIRST_BALL_KEYPAD, coords.boundsInRoot())
                        }
                    )
                }
            }

            // Below-the-fold Live Insights (Real-Time Firestore Win % & Pressure Meter + Partnership)
            if (isAuthorizedScorer && !isGuidedTourActive) {
                item(key = "win_prob_pressure_meter") {
                    WinProbabilityMomentumMeter(
                        intelligence = intelligence,
                        syncBadgeState = roomSyncBadgeState,
                        minimalMotionEnabled = minimalMotionEnabled
                    )
                }
            }

            item(key = "partnership") {
                LivePartnershipDashboard(
                    match = match,
                    activeInnings = activeInnings,
                    strikerName = strikerPlayer?.name ?: "Striker",
                    nonStrikerName = nonStrikerPlayer?.name ?: "",
                    isBeginnerMode = isBeginnerMode,
                    singleBatterSoloMode = singleBatterSoloMode
                )
            }
        }
    }
}

@Composable
private fun BallPill(ball: BallEvent) {
    val cricketColors = LocalCricketColors.current
    val extra = ExtraType.fromWire(ball.extraType)
    val label = when {
        ball.isWicket -> "W☝️"
        extra == ExtraType.WIDE -> if (ball.extraRuns > 1) "${ball.extraRuns}WD🙅" else "WD🙅"
        extra == ExtraType.NO_BALL -> if (ball.runsOffBat > 0) "${ball.runsOffBat}NB🚨" else "NB🚨"
        extra == ExtraType.BYE -> "${ball.extraRuns}B"
        extra == ExtraType.LEG_BYE -> "${ball.extraRuns}LB"
        ball.runsOffBat >= 6L -> "6🚀"
        ball.runsOffBat == 4L -> "4⚡"
        ball.runsOffBat == 0L -> "•"
        else -> ball.runsOffBat.toString()
    }
    val bg = when {
        ball.isWicket -> cricketColors.wicket
        ball.runsOffBat >= 6L -> cricketColors.maximumSix
        ball.runsOffBat == 4L -> cricketColors.boundaryFour
        extra != ExtraType.NONE -> cricketColors.extras
        ball.runsOffBat == 0L -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val fg = when {
        ball.runsOffBat == 0L && !ball.isWicket && extra == ExtraType.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
        ball.isWicket || ball.runsOffBat >= 4L || extra != ExtraType.NONE -> cricketColors.onAccentChip
        else -> MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 32.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(50))
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScorecardTab(
    match: Match,
    innings1: InningsDoc?,
    innings2: InningsDoc?,
    playersById: Map<String, Player>,
    isAuthorizedScorer: Boolean,
    onRenamePlayer: (Player) -> Unit,
    onInspectPlayer: (Player) -> Unit
) {
    var innSelector by remember(match.currentInnings) { mutableIntStateOf(match.currentInnings.toInt()) }
    val selectedInnings = if (innSelector == 1) innings1 else innings2
    val batLines = remember(selectedInnings, playersById) {
        CricketScoringEngine.extractBattingLines(selectedInnings, playersById)
    }
    val bowlLines = remember(selectedInnings, playersById, match.ballsPerOver) {
        CricketScoringEngine.extractBowlingLines(selectedInnings, playersById, match.ballsPerOver.toInt())
    }
    val fowList = remember(selectedInnings, playersById, match.ballsPerOver) {
        CricketScoringEngine.extractFallOfWickets(selectedInnings, playersById, match.ballsPerOver)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = innSelector == 1,
                    onClick = { innSelector = 1 },
                    label = { Text("1st Innings (${match.innings1Runs}/${match.innings1Wickets})") }
                )
                if (innings2 != null) {
                    FilterChip(
                        selected = innSelector == 2,
                        onClick = { innSelector = 2 },
                        label = { Text("2nd Innings (${match.innings2Runs}/${match.innings2Wickets})") }
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("BATTING (TAP PLAYER FOR STATS OR PENCIL TO RENAME)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                batLines.forEach { row ->
                    val pObj = playersById[row.playerId]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { pObj?.let(onInspectPlayer) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.6f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.playerName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                if (isAuthorizedScorer && pObj != null) {
                                    IconButton(
                                        onClick = { onRenamePlayer(pObj) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Rename ${row.playerName}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(row.dismissalText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val batBadge = CricketCelebrations.batterMilestoneBadge(row.runs)
                        Text(
                            text = if (batBadge != null) "${row.runs} (${row.balls}) $batBadge" else "${row.runs} (${row.balls})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1.05f)
                        )
                        Text("${row.fours}x4 ${row.sixes}x6", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.85f))
                    }
                }
                if (selectedInnings != null) {
                    val totalExtras = selectedInnings.wides + selectedInnings.noBalls + selectedInnings.byes + selectedInnings.legByes + selectedInnings.penalties
                    Text(
                        text = "Extras: $totalExtras (WD ${selectedInnings.wides}, NB ${selectedInnings.noBalls}, B ${selectedInnings.byes}, LB ${selectedInnings.legByes})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("BOWLING", style = MaterialTheme.typography.labelMedium, color = LocalCricketColors.current.boundaryFour)
                bowlLines.forEach { row ->
                    val pObj = playersById[row.playerId]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { pObj?.let(onInspectPlayer) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text(row.playerName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            if (isAuthorizedScorer && pObj != null) {
                                IconButton(
                                    onClick = { onRenamePlayer(pObj) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Rename ${row.playerName}",
                                        tint = LocalCricketColors.current.boundaryFour,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        val bowlBadge = CricketCelebrations.bowlerMilestoneBadge(row.wickets)
                        Text(
                            text = if (bowlBadge != null) {
                                "${row.oversFormatted(match.ballsPerOver.toInt())}-${row.maidens}-${row.runsConceded}-${row.wickets} $bowlBadge"
                            } else {
                                "${row.oversFormatted(match.ballsPerOver.toInt())}-${row.maidens}-${row.runsConceded}-${row.wickets}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text("Econ ${CricketScoringEngine.formatRate(row.economy(match.ballsPerOver.toInt()))}", style = MaterialTheme.typography.labelSmall, color = LocalCricketColors.current.boundaryFour)
                    }
                }
            }
        }

        if (fowList.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("FALL OF WICKETS", style = MaterialTheme.typography.labelMedium, color = LocalCricketColors.current.wicket)
                    Text(
                        text = fowList.joinToString("  •  ") { "${it.wicketNumber}-${it.scoreAtFall} (${it.batterName}, ${it.overText})" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartsTab(
    match: Match,
    innings1: InningsDoc?,
    innings2: InningsDoc?,
    playersById: Map<String, Player>,
    intelligence: MatchIntelligenceSnapshot,
    roomSyncBadgeState: RoomSyncBadgeState,
    minimalMotionEnabled: Boolean,
    isBeginnerMode: Boolean,
    singleBatterSoloMode: Boolean
) {
    val activeInnings = if (match.currentInnings == 1L) innings1 else innings2
    val overs1 = remember(innings1) { CricketScoringEngine.extractOverBars(innings1) }
    val overs2 = remember(innings2) { CricketScoringEngine.extractOverBars(innings2) }
    val team1Short = if (match.innings1TeamId == match.teamAId) match.teamAShort else match.teamBShort
    val team2Short = if (match.innings2TeamId == match.teamAId) match.teamAShort else match.teamBShort

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            WinProbabilityMomentumMeter(
                intelligence = intelligence,
                syncBadgeState = roomSyncBadgeState,
                minimalMotionEnabled = minimalMotionEnabled
            )
        }
        if (match.status == MatchStatus.LIVE.wireValue || match.status == MatchStatus.INNINGS_BREAK.wireValue) {
            item {
                LivePartnershipDashboard(
                    match = match,
                    activeInnings = activeInnings,
                    strikerName = playersById[match.strikerId]?.name ?: "Striker",
                    nonStrikerName = playersById[match.nonStrikerId]?.name ?: "",
                    isBeginnerMode = isBeginnerMode,
                    singleBatterSoloMode = singleBatterSoloMode
                )
            }
        }
        item {
            WormComparisonChart(
                innings1Overs = overs1,
                innings2Overs = overs2,
                team1Short = team1Short,
                team2Short = team2Short
            )
        }
        item {
            Text(
                text = "$team1Short INNINGS MANHATTAN",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            ManhattanBarChart(overs = overs1)
        }
        if (innings2 != null) {
            item {
                Text(
                    text = "$team2Short INNINGS MANHATTAN",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalCricketColors.current.boundaryFour
                )
                Spacer(modifier = Modifier.height(6.dp))
                ManhattanBarChart(overs = overs2)
            }
        }
    }
}

@Composable
private fun WagonWheelAndLogTab(
    match: Match,
    innings1: InningsDoc?,
    innings2: InningsDoc?,
    playersById: Map<String, Player>
) {
    val activeInnings = if (match.currentInnings == 1L) innings1 else innings2
    val allBalls = remember(innings1, innings2, match.currentInnings) {
        (activeInnings?.parsedBalls().orEmpty()).reversed()
    }
    val wheelBalls = remember(innings1, innings2) {
        innings1?.parsedBalls().orEmpty() + innings2?.parsedBalls().orEmpty()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("MATCH WAGON WHEEL", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))
                WagonWheelCanvas(balls = wheelBalls)
            }
        }
        item {
            Text("BALL-BY-BALL COMMENTARY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (allBalls.isEmpty()) {
            item {
                Text(
                    text = "Ball-by-ball commentary will appear here as deliveries are scored.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(allBalls, key = { it.sequence }) { ball ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BallPill(ball)
                    Text(
                        text = ball.commentary.ifBlank {
                            "${playersById[ball.bowlerId]?.name ?: "Bowler"} to ${playersById[ball.strikerId]?.name ?: "Batter"}: ${ball.totalBallRuns} runs"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
