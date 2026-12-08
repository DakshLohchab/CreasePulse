package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GullyMatchBundle
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.local.room.RoomMatchCacheRepository
import com.example.data.local.room.RoomSyncBadgeState
import com.example.data.model.InningsDoc
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.data.repository.CricketRepository
import com.example.domain.CricketCelebrations
import com.example.domain.DeliveryCelebration
import com.example.domain.DeliveryInput
import com.example.domain.DeliveryOutcome
import com.example.domain.MatchIntelligenceEngine
import com.example.domain.MatchIntelligenceSnapshot
import com.example.ui.feedback.SensoryTriggerEvent
import com.example.ui.feedback.StadiumFeedbackController
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MatchScoringViewModel(
    private val repository: CricketRepository?,
    private val localRepository: LocalSessionAndGullyRepository,
    private val leagueId: String,
    private val matchId: String,
    val currentUserId: String,
    private val currentUserDisplayName: String
) : ViewModel() {

    private val roomCache: RoomMatchCacheRepository = localRepository.roomCacheRepository

    val isLocalGullyMatch: Boolean =
        leagueId == LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID || matchId.startsWith("gully_")

    val beginnerModeEnabled: StateFlow<Boolean> = localRepository.beginnerModeEnabled
    val guidedScoringCompleted: StateFlow<Boolean> = localRepository.guidedScoringCompleted
    val themeMode = localRepository.themeMode
    val soundCuesEnabled: StateFlow<Boolean> = localRepository.soundCuesEnabled
    val hapticsEnabled: StateFlow<Boolean> = localRepository.hapticsEnabled
    val minimalMotionEnabled: StateFlow<Boolean> = localRepository.minimalMotionEnabled

    private val roomCachedBundle: StateFlow<GullyMatchBundle?> =
        roomCache.observeCachedBundle(matchId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val pendingSyncCount: StateFlow<Int> =
        roomCache.observePendingSyncCountForMatch(matchId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val roomSyncBadgeState: StateFlow<RoomSyncBadgeState> = combine(
        roomCache.isNetworkOnline,
        roomCache.isSyncingNow,
        pendingSyncCount
    ) { isOnline, isSyncing, pendingCount ->
        when {
            isLocalGullyMatch -> RoomSyncBadgeState.ROOM_LOCAL_PERSISTED
            isSyncing -> RoomSyncBadgeState.SYNCING_TO_CLOUD
            !isOnline || pendingCount > 0 -> RoomSyncBadgeState.OFFLINE_SAVED_IN_ROOM
            else -> RoomSyncBadgeState.CLOUD_AND_ROOM_SYNCED
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        if (isLocalGullyMatch) RoomSyncBadgeState.ROOM_LOCAL_PERSISTED else RoomSyncBadgeState.CLOUD_AND_ROOM_SYNCED
    )

    val allowConsecutiveBowler: StateFlow<Boolean> = if (isLocalGullyMatch) {
        localRepository.gullyMatches
            .map { list -> list.firstOrNull { it.match.id == matchId }?.allowConsecutiveBowler ?: true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)
    } else {
        MutableStateFlow(false)
    }

    val singleBatterSoloMode: StateFlow<Boolean> = if (isLocalGullyMatch) {
        localRepository.gullyMatches
            .map { list -> list.firstOrNull { it.match.id == matchId }?.singleBatterSoloMode ?: false }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)
    } else {
        MutableStateFlow(false)
    }

    val declaredOneRunWallEnabled: StateFlow<Boolean> = if (isLocalGullyMatch) {
        localRepository.gullyMatches
            .map { list -> list.firstOrNull { it.match.id == matchId }?.declaredOneRunWallEnabled ?: true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)
    } else {
        MutableStateFlow(false)
    }

    val league: StateFlow<League?> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.league },
            roomCachedBundle.map { it?.league }
        ) { gullyLeague, roomLeague ->
            gullyLeague ?: roomLeague
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.league)
    } else {
        combine(
            repository.observeLeague(leagueId).catch { handleStreamError(it, "league"); emit(null) },
            roomCachedBundle.map { it?.league }
        ) { cloudLeague, cachedLeague ->
            cloudLeague ?: cachedLeague
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val match: StateFlow<Match?> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.match },
            roomCachedBundle.map { it?.match }
        ) { gullyMatch, roomMatch ->
            gullyMatch ?: roomMatch
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.match)
    } else {
        combine(
            repository.observeMatch(leagueId, matchId).catch { handleStreamError(it, "match"); emit(null) },
            roomCachedBundle.map { it?.match },
            pendingSyncCount
        ) { cloudMatch, cachedMatch, pending ->
            // When offline actions are pending sync, prefer the fresher local Room snapshot
            if (pending > 0 && cachedMatch != null) cachedMatch else (cloudMatch ?: cachedMatch)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val innings1: StateFlow<InningsDoc?> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.innings1 },
            roomCachedBundle.map { it?.innings1 }
        ) { gullyInn1, roomInn1 ->
            gullyInn1 ?: roomInn1
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.innings1)
    } else {
        combine(
            repository.observeInnings(leagueId, matchId, 1).catch { handleStreamError(it, "innings1"); emit(null) },
            roomCachedBundle.map { it?.innings1 },
            pendingSyncCount
        ) { cloudInn1, cachedInn1, pending ->
            if (pending > 0 && cachedInn1 != null) cachedInn1 else (cloudInn1 ?: cachedInn1)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val innings2: StateFlow<InningsDoc?> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.innings2 },
            roomCachedBundle.map { it?.innings2 }
        ) { gullyInn2, roomInn2 ->
            gullyInn2 ?: roomInn2
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.innings2)
    } else {
        combine(
            repository.observeInnings(leagueId, matchId, 2).catch { handleStreamError(it, "innings2"); emit(null) },
            roomCachedBundle.map { it?.innings2 },
            pendingSyncCount
        ) { cloudInn2, cachedInn2, pending ->
            if (pending > 0 && cachedInn2 != null) cachedInn2 else (cloudInn2 ?: cachedInn2)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val players: StateFlow<List<Player>> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.players.orEmpty() },
            roomCachedBundle.map { it?.players.orEmpty() }
        ) { gullyPlayers, roomPlayers ->
            gullyPlayers.ifEmpty { roomPlayers }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.players.orEmpty())
    } else {
        combine(
            repository.observePlayers(leagueId, currentUserId).catch { handleStreamError(it, "players"); emit(emptyList()) },
            roomCachedBundle.map { it?.players.orEmpty() },
            pendingSyncCount
        ) { cloudPlayers, cachedPlayers, pending ->
            if (pending > 0 && cachedPlayers.isNotEmpty()) cachedPlayers else cloudPlayers.ifEmpty { cachedPlayers }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val teams: StateFlow<List<Team>> = if (isLocalGullyMatch || repository == null) {
        combine(
            localRepository.gullyMatches.map { list -> list.firstOrNull { it.match.id == matchId }?.teams.orEmpty() },
            roomCachedBundle.map { it?.teams.orEmpty() }
        ) { gullyTeams, roomTeams ->
            gullyTeams.ifEmpty { roomTeams }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), localRepository.getBundle(matchId)?.teams.orEmpty())
    } else {
        combine(
            repository.observeTeams(leagueId, currentUserId).catch { handleStreamError(it, "teams"); emit(emptyList()) },
            roomCachedBundle.map { it?.teams.orEmpty() }
        ) { cloudTeams, cachedTeams ->
            cloudTeams.ifEmpty { cachedTeams }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    /**
     * Real-time Win Probability & Momentum Pressure stream derived directly from
     * live Firestore match & innings snapshot listeners (with Room offline continuity).
     */
    val matchIntelligence: StateFlow<MatchIntelligenceSnapshot?> = combine(
        match,
        innings1,
        innings2,
        players
    ) { currentMatch, inn1, inn2, playerList ->
        currentMatch?.let { m ->
            val activeInnings = if (m.currentInnings == 1L) inn1 else inn2
            MatchIntelligenceEngine.analyze(
                match = m,
                activeInnings = activeInnings,
                playersById = playerList.associateBy { it.id }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _isCommitting = MutableStateFlow(false)
    val isCommitting: StateFlow<Boolean> = _isCommitting.asStateFlow()

    private val _promptNextBatter = MutableStateFlow(false)
    val promptNextBatter: StateFlow<Boolean> = _promptNextBatter.asStateFlow()

    private val _promptNextBowler = MutableStateFlow(false)
    val promptNextBowler: StateFlow<Boolean> = _promptNextBowler.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _activeCelebration = MutableStateFlow<DeliveryCelebration?>(null)
    val activeCelebration: StateFlow<DeliveryCelebration?> = _activeCelebration.asStateFlow()

    private val _sensoryTrigger = MutableStateFlow<SensoryTriggerEvent?>(null)
    val sensoryTrigger: StateFlow<SensoryTriggerEvent?> = _sensoryTrigger.asStateFlow()

    init {
        // Mirror live Cloud League state into Room SQLite in real time for offline resilience
        if (!isLocalGullyMatch && repository != null) {
            viewModelScope.launch {
                combine(
                    league.filterNotNull(),
                    match.filterNotNull(),
                    innings1.filterNotNull(),
                    innings2,
                    players
                ) { l, m, i1, i2, pList ->
                    GullyMatchBundle(
                        league = l,
                        match = m,
                        innings1 = i1,
                        innings2 = i2,
                        teams = teams.value,
                        players = pList,
                        allowConsecutiveBowler = false,
                        singleBatterSoloMode = false,
                        declaredOneRunWallEnabled = false
                    )
                }.collect { bundle ->
                    if (pendingSyncCount.value == 0) {
                        roomCache.cacheMatchBundle(
                            bundle = bundle,
                            isLocalGully = false,
                            isPendingCloudSync = false
                        )
                    }
                }
            }

            // Automatically replay pending Room actions to Firestore when connectivity returns
            viewModelScope.launch {
                roomCache.isNetworkOnline
                    .collect { online ->
                        if (online && pendingSyncCount.value > 0) {
                            syncOfflineRoomQueueToCloud()
                        }
                    }
            }
        }
    }

    fun syncOfflineRoomQueueToCloud() {
        val cloudRepo = repository ?: return
        viewModelScope.launch {
            val report = roomCache.syncPendingActionsToCloud(cloudRepo)
            if (report.syncedActionsCount > 0) {
                _bannerMessage.value = "Synced ${report.syncedActionsCount} offline action(s) from Room DB to Cloud!"
            }
        }
    }

    fun setBeginnerMode(enabled: Boolean) {
        localRepository.setBeginnerMode(enabled)
    }

    fun setGuidedScoringCompleted(completed: Boolean) {
        localRepository.setGuidedScoringCompleted(completed)
    }

    fun cycleThemeMode() {
        localRepository.setThemeMode(themeMode.value.next())
    }

    fun setSoundCuesEnabled(enabled: Boolean) {
        localRepository.setSoundCuesEnabled(enabled)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        localRepository.setHapticsEnabled(enabled)
    }

    fun setMinimalMotionEnabled(enabled: Boolean) {
        localRepository.setMinimalMotionEnabled(enabled)
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun dismissCelebration() {
        _activeCelebration.value = null
    }

    fun consumeSensoryTrigger() {
        _sensoryTrigger.value = null
    }

    private fun emitDeliveryCelebration(
        beforeInnings: InningsDoc?,
        outcome: DeliveryOutcome,
        ballsPerOver: Int
    ) {
        val celebration = CricketCelebrations.evaluateDeliveryCelebration(
            beforeInnings = beforeInnings,
            outcome = outcome,
            playersById = players.value.associateBy { it.id },
            ballsPerOver = ballsPerOver
        )
        _activeCelebration.value = celebration
        val tier = celebration?.tier
        val cue = StadiumFeedbackController.cueForTier(tier)
        val strongHaptic = tier != null
        _sensoryTrigger.value = SensoryTriggerEvent(
            eventId = celebration?.eventId ?: System.nanoTime(),
            soundCue = cue,
            strongHaptic = strongHaptic,
            confettiTier = tier
        )
    }

    fun dismissBatterPrompt() {
        _promptNextBatter.value = false
    }

    fun dismissBowlerPrompt() {
        _promptNextBowler.value = false
    }

    fun scoreBall(input: DeliveryInput) {
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        val activeInnings = if (currentMatch.currentInnings == 1L) innings1.value else innings2.value
        if (activeInnings == null) {
            _bannerMessage.value = "Syncing innings data..."
            return
        }
        if (currentMatch.strikerId.isBlank() || currentMatch.bowlerId.isBlank()) {
            if (currentMatch.strikerId.isBlank()) _promptNextBatter.value = true
            if (currentMatch.bowlerId.isBlank()) _promptNextBowler.value = true
            return
        }

        val bpo = currentMatch.ballsPerOver.toInt().coerceAtLeast(4)
        if (isLocalGullyMatch) {
            val result = localRepository.scoreGullyBall(
                matchId = matchId,
                input = input,
                scorerName = currentUserDisplayName
            )
            result.onSuccess { outcome ->
                emitDeliveryCelebration(activeInnings, outcome, bpo)
                if (outcome.needsNextBatter) _promptNextBatter.value = true
                if (outcome.needsNextBowler) _promptNextBowler.value = true
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to record ball"
            }
            return
        }

        val cloudRepo = repository
        viewModelScope.launch {
            _isCommitting.value = true
            val isOnline = roomCache.isNetworkOnline.value && cloudRepo != null
            if (!isOnline) {
                val offlineResult = roomCache.scoreOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    input = input,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                offlineResult.onSuccess { outcome ->
                    emitDeliveryCelebration(activeInnings, outcome, bpo)
                    if (outcome.needsNextBatter) _promptNextBatter.value = true
                    if (outcome.needsNextBowler) _promptNextBowler.value = true
                    _bannerMessage.value = "Saved to Room DB offline • Will sync when online"
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to cache ball offline"
                }
                return@launch
            }

            val result = cloudRepo!!.commitDelivery(
                league = currentLeague,
                match = currentMatch,
                innings = activeInnings,
                innings1 = innings1.value,
                playersById = players.value.associateBy { it.id },
                teamsById = teams.value.associateBy { it.id },
                input = input,
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            result.onSuccess { outcome ->
                emitDeliveryCelebration(activeInnings, outcome, bpo)
                if (outcome.needsNextBatter) _promptNextBatter.value = true
                if (outcome.needsNextBowler) _promptNextBowler.value = true
            }.onFailure {
                // Fallback to local Room offline queue if cloud write fails mid-delivery
                val fallback = roomCache.scoreOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    input = input,
                    scorerName = currentUserDisplayName
                )
                fallback.onSuccess { outcome ->
                    emitDeliveryCelebration(activeInnings, outcome, bpo)
                    if (outcome.needsNextBatter) _promptNextBatter.value = true
                    if (outcome.needsNextBowler) _promptNextBowler.value = true
                    _bannerMessage.value = "Network drop: Ball saved to Room DB & queued for Cloud Sync"
                }
            }
        }
    }

    fun undoLastBall() {
        _activeCelebration.value = null
        _sensoryTrigger.value = null
        if (isLocalGullyMatch) {
            localRepository.undoGullyBall(matchId)
                .onSuccess { _bannerMessage.value = "Reverted last ball & restored player stats" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Nothing to undo" }
            return
        }
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        val activeInnings = (if (currentMatch.currentInnings == 1L) innings1.value else innings2.value) ?: return
        val cloudRepo = repository
        viewModelScope.launch {
            _isCommitting.value = true
            val isOnline = roomCache.isNetworkOnline.value && cloudRepo != null
            if (!isOnline) {
                val offlineRes = roomCache.undoOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                offlineRes.onSuccess {
                    _bannerMessage.value = "Reverted in Room DB (queued for Cloud sync)"
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Nothing to undo"
                }
                return@launch
            }
            val result = cloudRepo!!.undoLastBall(
                league = currentLeague,
                match = currentMatch,
                innings = activeInnings,
                playersById = players.value.associateBy { it.id },
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            result.onSuccess {
                _bannerMessage.value = "Reverted last ball & restored player stats"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Nothing to undo"
            }
        }
    }

    fun swapStrike() {
        val currentMatch = match.value ?: return
        if (currentMatch.nonStrikerId.isBlank()) {
            _bannerMessage.value = "Single-batter mode active — no non-striker to swap with"
            return
        }
        if (isLocalGullyMatch) {
            localRepository.updateGullyCreasePlayers(matchId = matchId, swapEnds = true)
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        viewModelScope.launch {
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    swapEnds = true,
                    scorerName = currentUserDisplayName
                )
                return@launch
            }
            cloudRepo.updateCreasePlayers(
                league = currentLeague,
                match = currentMatch,
                swapEnds = true
            ).onFailure {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    swapEnds = true,
                    scorerName = currentUserDisplayName
                )
            }
        }
    }

    fun selectNextBatter(playerId: String) {
        val currentMatch = match.value ?: return
        val updateStriker = currentMatch.strikerId.isBlank() || singleBatterSoloMode.value
        val sId = if (updateStriker) playerId else null
        val nsId = if (!updateStriker) playerId else null
        if (isLocalGullyMatch) {
            localRepository.updateGullyCreasePlayers(
                matchId = matchId,
                strikerId = sId,
                nonStrikerId = nsId
            )
            _promptNextBatter.value = false
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        viewModelScope.launch {
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    strikerId = sId,
                    nonStrikerId = nsId,
                    scorerName = currentUserDisplayName
                )
                _promptNextBatter.value = false
                return@launch
            }
            cloudRepo.updateCreasePlayers(
                league = currentLeague,
                match = currentMatch,
                strikerId = sId,
                nonStrikerId = nsId
            ).onFailure {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    strikerId = sId,
                    nonStrikerId = nsId,
                    scorerName = currentUserDisplayName
                )
            }
            _promptNextBatter.value = false
        }
    }

    fun selectBowler(playerId: String) {
        if (isLocalGullyMatch) {
            localRepository.updateGullyCreasePlayers(matchId = matchId, bowlerId = playerId)
            _promptNextBowler.value = false
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        viewModelScope.launch {
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    bowlerId = playerId,
                    scorerName = currentUserDisplayName
                )
                _promptNextBowler.value = false
                return@launch
            }
            cloudRepo.updateCreasePlayers(
                league = currentLeague,
                match = currentMatch,
                bowlerId = playerId
            ).onFailure {
                roomCache.updateCreaseOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    bowlerId = playerId,
                    scorerName = currentUserDisplayName
                )
            }
            _promptNextBowler.value = false
        }
    }

    fun renamePlayer(playerId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        if (isLocalGullyMatch) {
            localRepository.renameGullyPlayer(matchId, playerId, clean)
                .onSuccess { _bannerMessage.value = "Player renamed to \"$clean\"" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
            return
        }
        val cloudRepo = repository
        viewModelScope.launch {
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.queueOfflinePlayerRename(
                    matchId = matchId,
                    leagueId = leagueId,
                    playerId = playerId,
                    newName = clean,
                    scorerName = currentUserDisplayName
                )
                _bannerMessage.value = "Renamed to \"$clean\" in Room DB (queued for Cloud sync)"
                return@launch
            }
            cloudRepo.renamePlayer(leagueId, playerId, clean)
                .onSuccess { _bannerMessage.value = "Player renamed to \"$clean\"" }
                .onFailure {
                    roomCache.queueOfflinePlayerRename(
                        matchId = matchId,
                        leagueId = leagueId,
                        playerId = playerId,
                        newName = clean,
                        scorerName = currentUserDisplayName
                    )
                    _bannerMessage.value = "Renamed to \"$clean\" in Room DB (queued for Cloud sync)"
                }
        }
    }

    fun addPlayerMidMatch(teamId: String, name: String, role: PlayerRole = PlayerRole.ALL_ROUNDER) {
        val clean = name.trim()
        if (clean.isBlank()) return
        if (isLocalGullyMatch) {
            localRepository.addGullyPlayerMidMatch(matchId, teamId, clean, role)
                .onSuccess { _bannerMessage.value = "Added $clean to squad" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
            return
        }
        val cloudRepo = repository ?: return
        val currentLeague = league.value ?: return
        viewModelScope.launch {
            cloudRepo.addPlayer(currentLeague, teamId, clean, role)
                .onSuccess { _bannerMessage.value = "Added $clean to squad" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun startSecondInnings(strikerId: String, nonStrikerId: String, bowlerId: String) {
        _activeCelebration.value = null
        if (isLocalGullyMatch) {
            localRepository.startGullySecondInnings(matchId, strikerId, nonStrikerId, bowlerId)
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        val inn1 = innings1.value ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.startSecondInningsOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = inn1,
                    teams = teams.value,
                    players = players.value,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    bowlerId = bowlerId,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                _bannerMessage.value = "2nd Innings started in Room DB (queued for Cloud sync)"
                return@launch
            }
            val result = cloudRepo.startSecondInnings(
                league = currentLeague,
                match = currentMatch,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                bowlerId = bowlerId,
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            result.onFailure {
                roomCache.startSecondInningsOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = inn1,
                    teams = teams.value,
                    players = players.value,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    bowlerId = bowlerId,
                    scorerName = currentUserDisplayName
                )
                _bannerMessage.value = "2nd Innings saved offline in Room DB"
            }
        }
    }

    fun endInningsEarly() {
        _activeCelebration.value = null
        if (isLocalGullyMatch) {
            localRepository.endGullyInningsEarly(matchId)
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        val activeInnings = (if (currentMatch.currentInnings == 1L) innings1.value else innings2.value) ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.endInningsOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                _bannerMessage.value = "Innings closed in Room DB (queued for Cloud sync)"
                return@launch
            }
            val result = cloudRepo.endCurrentInningsEarly(
                league = currentLeague,
                match = currentMatch,
                innings = activeInnings,
                innings1 = innings1.value,
                playersById = players.value.associateBy { it.id },
                teamsById = teams.value.associateBy { it.id },
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            result.onFailure {
                roomCache.endInningsOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    scorerName = currentUserDisplayName
                )
                _bannerMessage.value = "Innings closed offline in Room DB"
            }
        }
    }

    fun applyDlsTarget(revisedTarget: Long, revisedOvers: Long) {
        if (isLocalGullyMatch) {
            localRepository.applyGullyDlsTarget(matchId, revisedTarget, revisedOvers)
            _bannerMessage.value = "DLS Target applied: $revisedTarget runs in $revisedOvers overs"
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.applyDlsOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    innings1 = innings1.value,
                    innings2 = innings2.value,
                    teams = teams.value,
                    players = players.value,
                    revisedTarget = revisedTarget,
                    revisedOvers = revisedOvers,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                _bannerMessage.value = "DLS Target ($revisedTarget in $revisedOvers ov) saved in Room DB"
                return@launch
            }
            val res = cloudRepo.applyDlsTarget(
                league = currentLeague,
                match = currentMatch,
                revisedTarget = revisedTarget,
                revisedOvers = revisedOvers,
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            res.onSuccess {
                _bannerMessage.value = "DLS Target applied: $revisedTarget runs in $revisedOvers overs"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to update DLS target"
            }
        }
    }

    fun startSuperOver(strikerId: String, nonStrikerId: String, bowlerId: String) {
        _activeCelebration.value = null
        if (isLocalGullyMatch) {
            localRepository.startGullySuperOver(matchId, strikerId, nonStrikerId, bowlerId)
            _bannerMessage.value = "Super Over Started! 1 Over • 2 Wickets Max"
            return
        }
        val cloudRepo = repository
        val currentLeague = league.value ?: return
        val currentMatch = match.value ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            if (cloudRepo == null || !roomCache.isNetworkOnline.value) {
                roomCache.startSuperOverOfflineAndQueueForCloudSync(
                    league = currentLeague,
                    match = currentMatch,
                    teams = teams.value,
                    players = players.value,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    bowlerId = bowlerId,
                    scorerName = currentUserDisplayName
                )
                _isCommitting.value = false
                _bannerMessage.value = "Super Over started in Room DB (queued for Cloud sync)"
                return@launch
            }
            val res = cloudRepo.startSuperOver(
                league = currentLeague,
                match = currentMatch,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                bowlerId = bowlerId,
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            res.onSuccess {
                _bannerMessage.value = "Super Over Started! 1 Over • 2 Wickets Max"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to start Super Over"
            }
        }
    }

    fun takeOverScoringWithPin(pin: String, onSuccess: () -> Unit = {}) {
        val cloudRepo = repository ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            val result = cloudRepo.takeOverScoringWithPin(
                leagueId = leagueId,
                pin = pin,
                scorerName = currentUserDisplayName,
                activeMatchId = matchId
            )
            _isCommitting.value = false
            result.onSuccess {
                _bannerMessage.value = "Handoff complete! You are now the live scorer."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Incorrect Scorer PIN"
            }
        }
    }

    fun claimActiveScoring() {
        val cloudRepo = repository ?: return
        viewModelScope.launch {
            _isCommitting.value = true
            val result = cloudRepo.claimActiveScoring(
                leagueId = leagueId,
                matchId = matchId,
                scorerName = currentUserDisplayName
            )
            _isCommitting.value = false
            result.onSuccess {
                _bannerMessage.value = "You are now the active scorer on this match."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to claim scoring"
            }
        }
    }

    private fun handleStreamError(error: Throwable, label: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing $label", fsError ?: error)
    }

    private companion object {
        const val TAG = "MatchScoringVM"
    }
}
