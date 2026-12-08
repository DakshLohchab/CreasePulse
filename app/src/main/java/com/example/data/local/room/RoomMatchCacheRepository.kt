package com.example.data.local.room

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.local.GullyMatchBundle
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.FormatPreset
import com.example.data.model.InningsDoc
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.Team
import com.example.data.repository.CricketRepository
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryInput
import com.example.domain.DeliveryOutcome
import com.example.domain.PlayerDelta
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import kotlin.math.max

enum class RoomSyncBadgeState {
    ROOM_LOCAL_PERSISTED,
    CLOUD_AND_ROOM_SYNCED,
    OFFLINE_SAVED_IN_ROOM,
    SYNCING_TO_CLOUD
}

data class SyncReport(
    val syncedActionsCount: Int,
    val remainingPendingCount: Int
)

class RoomMatchCacheRepository(
    private val dao: MatchCacheDao,
    context: Context? = null
) {
    private val _isNetworkOnline = MutableStateFlow(checkInitialConnectivity(context))
    val isNetworkOnline: StateFlow<Boolean> = _isNetworkOnline.asStateFlow()

    private val _isSyncingNow = MutableStateFlow(false)
    val isSyncingNow: StateFlow<Boolean> = _isSyncingNow.asStateFlow()

    val allCachedMatchesFlow: Flow<List<CachedMatchStateEntity>> = dao.observeAllCachedMatches()
    val totalPendingSyncCountFlow: Flow<Int> = dao.observeTotalPendingSyncCount()

    init {
        registerConnectivityMonitor(context)
    }

    fun observeCachedBundle(matchId: String): Flow<GullyMatchBundle?> =
        dao.observeCachedMatch(matchId).map { entity ->
            entity?.let { runCatching { deserializeBundleJson(JSONObject(it.bundleJson)) }.getOrNull() }
        }

    fun observeCachedMatchEntity(matchId: String): Flow<CachedMatchStateEntity?> =
        dao.observeCachedMatch(matchId)

    fun observePendingSyncCountForMatch(matchId: String): Flow<Int> =
        dao.observePendingSyncCountForMatch(matchId)

    fun observeCachedPlayerStatsForLeague(leagueId: String): Flow<List<CachedPlayerStatEntity>> =
        dao.observeCachedPlayerStatsForLeague(leagueId)

    fun setNetworkOnlineForTesting(online: Boolean) {
        _isNetworkOnline.value = online
    }

    suspend fun getCachedBundleOnce(matchId: String): GullyMatchBundle? {
        val entity = dao.getMatchStateOnce(matchId) ?: return null
        return runCatching { deserializeBundleJson(JSONObject(entity.bundleJson)) }.getOrNull()
    }

    suspend fun getAllCachedBundlesOnce(onlyGully: Boolean = false): List<GullyMatchBundle> {
        return dao.getAllMatchStatesOnce()
            .filter { !onlyGully || it.isLocalGully }
            .mapNotNull { entity ->
                runCatching { deserializeBundleJson(JSONObject(entity.bundleJson)) }.getOrNull()
            }
    }

    suspend fun cacheMatchBundle(
        bundle: GullyMatchBundle,
        isLocalGully: Boolean,
        isPendingCloudSync: Boolean = false
    ) {
        val nowMs = System.currentTimeMillis()
        val pendingList = dao.getPendingSyncActionsForMatchOnce(bundle.match.id)
        val effectivePending = isPendingCloudSync || pendingList.isNotEmpty()
        val m = bundle.match
        val entity = CachedMatchStateEntity(
            matchId = m.id,
            leagueId = m.leagueId,
            matchTitle = bundle.league.name.ifBlank { "${m.teamAShort} vs ${m.teamBShort}" },
            teamAName = m.teamAName,
            teamAShort = m.teamAShort,
            teamBName = m.teamBName,
            teamBShort = m.teamBShort,
            status = m.status,
            currentInnings = m.currentInnings,
            innings1Runs = m.innings1Runs,
            innings1Wickets = m.innings1Wickets,
            innings1LegalBalls = m.innings1LegalBalls,
            innings2Runs = m.innings2Runs,
            innings2Wickets = m.innings2Wickets,
            innings2LegalBalls = m.innings2LegalBalls,
            isLocalGully = isLocalGully,
            isPendingCloudSync = effectivePending,
            pendingDeliveriesCount = pendingList.size,
            bundleJson = serializeBundleJson(bundle).toString(),
            updatedAtEpochMs = nowMs,
            lastSyncedAtEpochMs = if (!effectivePending) nowMs else 0L
        )
        dao.upsertMatchState(entity)

        val playerEntities = bundle.players.map { p ->
            CachedPlayerStatEntity(
                playerKey = "${m.leagueId}_${p.id}",
                playerId = p.id,
                leagueId = m.leagueId,
                matchId = m.id,
                teamId = p.teamId,
                name = p.name,
                role = p.role,
                matchesPlayed = p.matchesPlayed,
                inningsBatted = p.inningsBatted,
                runs = p.runs,
                ballsFaced = p.ballsFaced,
                fours = p.fours,
                sixes = p.sixes,
                highestScore = p.highestScore,
                inningsBowled = p.inningsBowled,
                ballsBowled = p.ballsBowled,
                runsConceded = p.runsConceded,
                wickets = p.wickets,
                catches = p.catches,
                runOuts = p.runOuts,
                stumpings = p.stumpings,
                mvpPoints = p.mvpPoints,
                isPendingSync = effectivePending,
                updatedAtEpochMs = nowMs
            )
        }
        if (playerEntities.isNotEmpty()) {
            dao.upsertPlayerStats(playerEntities)
        }
    }

    suspend fun deleteCachedMatch(matchId: String) {
        dao.clearPendingActionsForMatch(matchId)
        dao.deleteCachedPlayersForMatch(matchId)
        dao.deleteCachedMatch(matchId)
    }

    /**
     * Scores a delivery locally into Room when the user is offline (or when cloud commit fails)
     * and enqueues the delivery in `pending_sync_actions` so it automatically syncs to Firestore
     * once connectivity is restored.
     */
    suspend fun scoreOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        teams: List<Team>,
        players: List<Player>,
        input: DeliveryInput,
        scorerName: String
    ): Result<DeliveryOutcome> {
        val activeInnings = (if (match.currentInnings == 1L) innings1 else innings2)
            ?: return Result.failure(IllegalStateException("Active innings not available in local Room cache"))
        val playersById = players.associateBy { it.id }

        val outcome = CricketScoringEngine.applyDelivery(
            match = match,
            innings = activeInnings,
            playersById = playersById,
            input = input
        )

        val updatedPlayers = applyDeltasToPlayers(
            players = players,
            deltas = outcome.playerDeltas,
            matchCompleted = outcome.matchCompleted,
            innings1 = if (activeInnings.inningsNumber == 1L) outcome.updatedInnings else innings1,
            innings2 = if (activeInnings.inningsNumber == 2L) outcome.updatedInnings else innings2,
            ballsPerOver = match.ballsPerOver.toInt().coerceAtLeast(4)
        )

        var updatedMatch = outcome.updatedMatch.copy(
            activeScorerName = scorerName.ifBlank { match.activeScorerName },
            updatedAt = Timestamp.now()
        )
        if (outcome.matchCompleted) {
            val topMvp = updatedPlayers.maxByOrNull { it.mvpPoints }
            if (topMvp != null) {
                updatedMatch = updatedMatch.copy(
                    mvpPlayerId = topMvp.id,
                    mvpPlayerName = topMvp.name
                )
            }
        }

        val actionJson = JSONObject().apply {
            put("runsOffBat", input.runsOffBat)
            put("extraType", input.extraType.wireValue)
            put("additionalExtraRuns", input.additionalExtraRuns)
            put("isWicket", input.isWicket)
            put("dismissalType", input.dismissalType.wireValue)
            put("dismissedPlayerId", input.dismissedPlayerId)
            put("fielderId", input.fielderId)
            put("shotZone", input.shotZone)
        }

        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_DELIVERY,
                payloadJson = actionJson.toString(),
                scorerName = scorerName
            )
        )

        val updatedBundle = GullyMatchBundle(
            league = league,
            match = updatedMatch,
            innings1 = if (activeInnings.inningsNumber == 1L) outcome.updatedInnings else (innings1 ?: outcome.updatedInnings),
            innings2 = if (activeInnings.inningsNumber == 2L) outcome.updatedInnings else innings2,
            teams = teams,
            players = updatedPlayers
        )
        cacheMatchBundle(
            bundle = updatedBundle,
            isLocalGully = false,
            isPendingCloudSync = true
        )

        return Result.success(outcome.copy(updatedMatch = updatedMatch))
    }

    suspend fun queueOfflinePlayerRename(
        matchId: String,
        leagueId: String,
        playerId: String,
        newName: String,
        scorerName: String
    ) {
        val currentBundle = getCachedBundleOnce(matchId)
        if (currentBundle != null) {
            val updatedPlayers = currentBundle.players.map { p ->
                if (p.id == playerId) p.copy(name = newName, updatedAt = Timestamp.now()) else p
            }
            cacheMatchBundle(
                bundle = currentBundle.copy(players = updatedPlayers),
                isLocalGully = false,
                isPendingCloudSync = true
            )
        }
        val payload = JSONObject().apply {
            put("playerId", playerId)
            put("newName", newName)
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = leagueId,
                matchId = matchId,
                actionType = ACTION_RENAME_PLAYER,
                payloadJson = payload.toString(),
                scorerName = scorerName
            )
        )
    }

    suspend fun undoOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        teams: List<Team>,
        players: List<Player>,
        scorerName: String
    ): Result<Unit> {
        val activeInnings = (if (match.currentInnings == 1L) innings1 else innings2)
            ?: return Result.failure(IllegalStateException("Nothing to undo"))
        val undo = CricketScoringEngine.undoLastDelivery(match, activeInnings)
            ?: return Result.failure(IllegalStateException("No deliveries to undo in this innings"))

        val updatedPlayers = applyDeltasToPlayers(
            players = players,
            deltas = undo.playerDeltas,
            matchCompleted = false,
            innings1 = if (activeInnings.inningsNumber == 1L) undo.updatedInnings else innings1,
            innings2 = if (activeInnings.inningsNumber == 2L) undo.updatedInnings else innings2,
            ballsPerOver = match.ballsPerOver.toInt().coerceAtLeast(4)
        )
        val updatedMatch = undo.updatedMatch.copy(
            activeScorerName = scorerName.ifBlank { match.activeScorerName },
            updatedAt = Timestamp.now()
        )
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_UNDO,
                payloadJson = "{}",
                scorerName = scorerName
            )
        )
        cacheMatchBundle(
            bundle = GullyMatchBundle(
                league = league,
                match = updatedMatch,
                innings1 = if (activeInnings.inningsNumber == 1L) undo.updatedInnings else (innings1 ?: undo.updatedInnings),
                innings2 = if (activeInnings.inningsNumber == 2L) undo.updatedInnings else innings2,
                teams = teams,
                players = updatedPlayers
            ),
            isLocalGully = false,
            isPendingCloudSync = true
        )
        return Result.success(Unit)
    }

    suspend fun updateCreaseOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        teams: List<Team>,
        players: List<Player>,
        strikerId: String? = null,
        nonStrikerId: String? = null,
        bowlerId: String? = null,
        swapEnds: Boolean = false,
        scorerName: String
    ) {
        val inn1 = innings1 ?: return
        val nextStriker = if (swapEnds && match.nonStrikerId.isNotBlank()) match.nonStrikerId else (strikerId ?: match.strikerId)
        val nextNonStriker = if (swapEnds && match.nonStrikerId.isNotBlank()) match.strikerId else (nonStrikerId ?: match.nonStrikerId)
        val nextBowler = bowlerId ?: match.bowlerId
        val updatedMatch = match.copy(
            strikerId = nextStriker,
            nonStrikerId = nextNonStriker,
            bowlerId = nextBowler,
            updatedAt = Timestamp.now()
        )
        val payload = JSONObject().apply {
            put("strikerId", nextStriker)
            put("nonStrikerId", nextNonStriker)
            put("bowlerId", nextBowler)
            put("swapEnds", swapEnds)
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_UPDATE_CREASE,
                payloadJson = payload.toString(),
                scorerName = scorerName
            )
        )
        cacheMatchBundle(
            bundle = GullyMatchBundle(
                league = league,
                match = updatedMatch,
                innings1 = inn1,
                innings2 = innings2,
                teams = teams,
                players = players
            ),
            isLocalGully = false,
            isPendingCloudSync = true
        )
    }

    suspend fun startSecondInningsOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc,
        teams: List<Team>,
        players: List<Player>,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        scorerName: String
    ) {
        val now = Timestamp.now()
        val innings2 = InningsDoc(
            id = "2",
            leagueId = league.id,
            matchId = match.id,
            ownerId = league.ownerId,
            inningsNumber = 2L,
            battingTeamId = match.innings2TeamId,
            bowlingTeamId = match.innings1TeamId,
            createdAt = now,
            updatedAt = now
        )
        val updatedMatch = match.copy(
            status = MatchStatus.LIVE.wireValue,
            currentInnings = 2L,
            battingTeamId = match.innings2TeamId,
            bowlingTeamId = match.innings1TeamId,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId,
            bowlerId = bowlerId,
            isFreeHit = false,
            targetRuns = match.innings1Runs + 1L,
            partnershipRuns = 0L,
            partnershipBalls = 0L,
            activeScorerName = scorerName.ifBlank { match.activeScorerName },
            updatedAt = now
        )
        val payload = JSONObject().apply {
            put("strikerId", strikerId)
            put("nonStrikerId", nonStrikerId)
            put("bowlerId", bowlerId)
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_START_SECOND_INNINGS,
                payloadJson = payload.toString(),
                scorerName = scorerName
            )
        )
        cacheMatchBundle(
            bundle = GullyMatchBundle(
                league = league,
                match = updatedMatch,
                innings1 = innings1,
                innings2 = innings2,
                teams = teams,
                players = players
            ),
            isLocalGully = false,
            isPendingCloudSync = true
        )
    }

    suspend fun endInningsOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        teams: List<Team>,
        players: List<Player>,
        scorerName: String
    ) {
        val inn1 = innings1 ?: return
        val now = Timestamp.now()
        val updatedBundle = if (match.currentInnings == 1L) {
            GullyMatchBundle(
                league = league,
                match = match.copy(
                    status = MatchStatus.INNINGS_BREAK.wireValue,
                    isFreeHit = false,
                    updatedAt = now
                ),
                innings1 = inn1.copy(isCompleted = true, updatedAt = now),
                innings2 = innings2,
                teams = teams,
                players = players
            )
        } else {
            val maxWkts = if (match.isSuperOver) 2L else CricketScoringEngine.maxWickets(match.playersPerSide, match.lastManBatting)
            val (winnerId, resultText) = CricketScoringEngine.computeMatchResult(
                match = match,
                innings1Runs = match.innings1Runs,
                innings2Runs = match.innings2Runs,
                innings2Wickets = match.innings2Wickets,
                maxWickets = maxWkts
            )
            val topMvp = players.maxByOrNull { it.mvpPoints }
            GullyMatchBundle(
                league = league,
                match = match.copy(
                    status = MatchStatus.COMPLETED.wireValue,
                    isFreeHit = false,
                    winnerTeamId = winnerId,
                    resultText = resultText,
                    mvpPlayerId = topMvp?.id.orEmpty(),
                    mvpPlayerName = topMvp?.name.orEmpty(),
                    updatedAt = now
                ),
                innings1 = inn1,
                innings2 = innings2?.copy(isCompleted = true, updatedAt = now),
                teams = teams,
                players = players
            )
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_END_INNINGS_EARLY,
                payloadJson = "{}",
                scorerName = scorerName
            )
        )
        cacheMatchBundle(updatedBundle, isLocalGully = false, isPendingCloudSync = true)
    }

    suspend fun applyDlsOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        teams: List<Team>,
        players: List<Player>,
        revisedTarget: Long,
        revisedOvers: Long,
        scorerName: String
    ) {
        val inn1 = innings1 ?: return
        val orig = if (match.dlsOriginalOvers > 0L) match.dlsOriginalOvers else match.oversPerInnings
        val updatedMatch = match.copy(
            targetRuns = revisedTarget.coerceAtLeast(1L),
            oversPerInnings = revisedOvers.coerceIn(1L, orig),
            dlsApplied = true,
            dlsOriginalOvers = orig,
            dlsRevisedOvers = revisedOvers.coerceIn(1L, orig),
            updatedAt = Timestamp.now()
        )
        val payload = JSONObject().apply {
            put("revisedTarget", updatedMatch.targetRuns)
            put("revisedOvers", updatedMatch.oversPerInnings)
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_APPLY_DLS,
                payloadJson = payload.toString(),
                scorerName = scorerName
            )
        )
        cacheMatchBundle(
            bundle = GullyMatchBundle(league, updatedMatch, inn1, innings2, teams, players),
            isLocalGully = false,
            isPendingCloudSync = true
        )
    }

    suspend fun startSuperOverOfflineAndQueueForCloudSync(
        league: League,
        match: Match,
        teams: List<Team>,
        players: List<Player>,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        scorerName: String
    ) {
        val now = Timestamp.now()
        val battingFirstSo = match.innings2TeamId.ifBlank { match.teamBId }
        val bowlingFirstSo = match.innings1TeamId.ifBlank { match.teamAId }
        val updatedMatch = match.copy(
            status = MatchStatus.LIVE.wireValue,
            oversPerInnings = 1L,
            currentInnings = 1L,
            battingTeamId = battingFirstSo,
            bowlingTeamId = bowlingFirstSo,
            innings1TeamId = battingFirstSo,
            innings2TeamId = bowlingFirstSo,
            innings1Runs = 0L,
            innings1Wickets = 0L,
            innings1LegalBalls = 0L,
            innings2Runs = 0L,
            innings2Wickets = 0L,
            innings2LegalBalls = 0L,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId,
            bowlerId = bowlerId,
            isFreeHit = false,
            targetRuns = 0L,
            partnershipRuns = 0L,
            partnershipBalls = 0L,
            winnerTeamId = "",
            resultText = "",
            isSuperOver = true,
            superOverSourceResult = match.resultText.ifBlank { "Match Tied" },
            dlsApplied = false,
            activeScorerName = scorerName.ifBlank { match.activeScorerName },
            updatedAt = now
        )
        val inn1 = InningsDoc(
            id = "1",
            leagueId = league.id,
            matchId = match.id,
            ownerId = league.ownerId,
            inningsNumber = 1L,
            battingTeamId = battingFirstSo,
            bowlingTeamId = bowlingFirstSo,
            createdAt = now,
            updatedAt = now
        )
        val payload = JSONObject().apply {
            put("strikerId", strikerId)
            put("nonStrikerId", nonStrikerId)
            put("bowlerId", bowlerId)
        }
        dao.insertPendingSyncAction(
            PendingSyncActionEntity(
                leagueId = league.id,
                matchId = match.id,
                actionType = ACTION_START_SUPER_OVER,
                payloadJson = payload.toString(),
                scorerName = scorerName
            )
        )
        cacheMatchBundle(
            bundle = GullyMatchBundle(league, updatedMatch, inn1, null, teams, players),
            isLocalGully = false,
            isPendingCloudSync = true
        )
    }

    /**
     * Replays all queued offline actions stored in Room's `pending_sync_actions` table
     * against the live [CricketRepository] once connectivity is restored.
     */
    suspend fun syncPendingActionsToCloud(cloudRepository: CricketRepository?): SyncReport {
        if (cloudRepository == null) {
            val remaining = dao.getAllPendingSyncActionsOnce().size
            return SyncReport(syncedActionsCount = 0, remainingPendingCount = remaining)
        }
        val allPending = dao.getAllPendingSyncActionsOnce()
        if (allPending.isEmpty()) {
            return SyncReport(syncedActionsCount = 0, remainingPendingCount = 0)
        }

        _isSyncingNow.value = true
        var syncedCount = 0
        try {
            val byMatch = allPending.groupBy { it.matchId }
            for ((matchId, actions) in byMatch) {
                // Start replay from the latest cached state for crease/metadata, but note that
                // if multiple offline actions exist, we should synchronize the full snapshot or replay cleanly.
                // Rebuilding progressive state requires starting cleanly or syncing incrementally:
                var currentBundle = getCachedBundleOnce(matchId)
                var allSucceededForMatch = true
                for (action in actions) {
                    val bundle = currentBundle
                    val success = when (action.actionType) {
                        ACTION_RENAME_PLAYER -> {
                            val obj = JSONObject(action.payloadJson)
                            val pid = obj.optString("playerId")
                            val newName = obj.optString("newName")
                            val res = cloudRepository.renamePlayer(action.leagueId, pid, newName)
                            if (res.isSuccess && bundle != null) {
                                currentBundle = bundle.copy(
                                    players = bundle.players.map { if (it.id == pid) it.copy(name = newName) else it }
                                )
                            }
                            res.isSuccess
                        }
                        ACTION_DELIVERY -> {
                            if (bundle != null) {
                                val obj = JSONObject(action.payloadJson)
                                val input = DeliveryInput(
                                    runsOffBat = obj.optInt("runsOffBat", 0),
                                    extraType = ExtraType.fromWire(obj.optString("extraType", "none")),
                                    additionalExtraRuns = obj.optInt("additionalExtraRuns", 0),
                                    isWicket = obj.optBoolean("isWicket", false),
                                    dismissalType = DismissalType.fromWire(obj.optString("dismissalType", "none")),
                                    dismissedPlayerId = obj.optString("dismissedPlayerId", ""),
                                    fielderId = obj.optString("fielderId", ""),
                                    shotZone = obj.optInt("shotZone", -1)
                                )
                                val activeInn = if (bundle.match.currentInnings == 1L) bundle.innings1 else (bundle.innings2 ?: bundle.innings1)
                                val res = cloudRepository.commitDelivery(
                                    league = bundle.league,
                                    match = bundle.match,
                                    innings = activeInn,
                                    innings1 = bundle.innings1,
                                    playersById = bundle.players.associateBy { it.id },
                                    teamsById = bundle.teams.associateBy { it.id },
                                    input = input,
                                    scorerName = action.scorerName
                                )
                                res.getOrNull()?.let { outcome ->
                                    val nextPlayers = applyDeltasToPlayers(
                                        players = bundle.players,
                                        deltas = outcome.playerDeltas,
                                        matchCompleted = outcome.matchCompleted,
                                        innings1 = if (activeInn.inningsNumber == 1L) outcome.updatedInnings else bundle.innings1,
                                        innings2 = if (activeInn.inningsNumber == 2L) outcome.updatedInnings else bundle.innings2,
                                        ballsPerOver = bundle.match.ballsPerOver.toInt().coerceAtLeast(4)
                                    )
                                    currentBundle = bundle.copy(
                                        match = outcome.updatedMatch,
                                        innings1 = if (activeInn.inningsNumber == 1L) outcome.updatedInnings else bundle.innings1,
                                        innings2 = if (activeInn.inningsNumber == 2L) outcome.updatedInnings else bundle.innings2,
                                        players = nextPlayers
                                    )
                                }
                                res.isSuccess
                            } else {
                                false
                            }
                        }
                        ACTION_UNDO -> {
                            if (bundle != null) {
                                val activeInn = if (bundle.match.currentInnings == 1L) bundle.innings1 else (bundle.innings2 ?: bundle.innings1)
                                val res = cloudRepository.undoLastBall(
                                    league = bundle.league,
                                    match = bundle.match,
                                    innings = activeInn,
                                    playersById = bundle.players.associateBy { it.id },
                                    scorerName = action.scorerName
                                )
                                if (res.isSuccess) {
                                    CricketScoringEngine.undoLastDelivery(bundle.match, activeInn)?.let { undo ->
                                        val nextPlayers = applyDeltasToPlayers(
                                            players = bundle.players,
                                            deltas = undo.playerDeltas,
                                            matchCompleted = false,
                                            innings1 = if (activeInn.inningsNumber == 1L) undo.updatedInnings else bundle.innings1,
                                            innings2 = if (activeInn.inningsNumber == 2L) undo.updatedInnings else bundle.innings2,
                                            ballsPerOver = bundle.match.ballsPerOver.toInt().coerceAtLeast(4)
                                        )
                                        currentBundle = bundle.copy(
                                            match = undo.updatedMatch,
                                            innings1 = if (activeInn.inningsNumber == 1L) undo.updatedInnings else bundle.innings1,
                                            innings2 = if (activeInn.inningsNumber == 2L) undo.updatedInnings else bundle.innings2,
                                            players = nextPlayers
                                        )
                                    }
                                }
                                res.isSuccess
                            } else false
                        }
                        ACTION_UPDATE_CREASE -> {
                            if (bundle != null) {
                                val obj = JSONObject(action.payloadJson)
                                val sId = obj.optString("strikerId").takeIf { it.isNotBlank() }
                                val nsId = obj.optString("nonStrikerId").takeIf { it.isNotBlank() }
                                val bId = obj.optString("bowlerId").takeIf { it.isNotBlank() }
                                val swap = obj.optBoolean("swapEnds", false)
                                val res = cloudRepository.updateCreasePlayers(
                                    league = bundle.league,
                                    match = bundle.match,
                                    strikerId = if (swap) null else sId,
                                    nonStrikerId = if (swap) null else nsId,
                                    bowlerId = if (swap) null else bId,
                                    swapEnds = swap
                                )
                                if (res.isSuccess) {
                                    currentBundle = bundle.copy(
                                        match = bundle.match.copy(
                                            strikerId = sId ?: bundle.match.strikerId,
                                            nonStrikerId = nsId ?: bundle.match.nonStrikerId,
                                            bowlerId = bId ?: bundle.match.bowlerId
                                        )
                                    )
                                }
                                res.isSuccess
                            } else false
                        }
                        ACTION_START_SECOND_INNINGS -> {
                            if (bundle != null) {
                                val obj = JSONObject(action.payloadJson)
                                val sId = obj.optString("strikerId")
                                val nsId = obj.optString("nonStrikerId")
                                val bId = obj.optString("bowlerId")
                                val res = cloudRepository.startSecondInnings(
                                    league = bundle.league,
                                    match = bundle.match,
                                    strikerId = sId,
                                    nonStrikerId = nsId,
                                    bowlerId = bId,
                                    scorerName = action.scorerName
                                )
                                res.isSuccess
                            } else false
                        }
                        ACTION_END_INNINGS_EARLY -> {
                            if (bundle != null) {
                                val activeInn = if (bundle.match.currentInnings == 1L) bundle.innings1 else (bundle.innings2 ?: bundle.innings1)
                                cloudRepository.endCurrentInningsEarly(
                                    league = bundle.league,
                                    match = bundle.match,
                                    innings = activeInn,
                                    innings1 = bundle.innings1,
                                    playersById = bundle.players.associateBy { it.id },
                                    teamsById = bundle.teams.associateBy { it.id },
                                    scorerName = action.scorerName
                                ).isSuccess
                            } else false
                        }
                        ACTION_APPLY_DLS -> {
                            if (bundle != null) {
                                val obj = JSONObject(action.payloadJson)
                                cloudRepository.applyDlsTarget(
                                    league = bundle.league,
                                    match = bundle.match,
                                    revisedTarget = obj.optLong("revisedTarget", bundle.match.targetRuns),
                                    revisedOvers = obj.optLong("revisedOvers", bundle.match.oversPerInnings),
                                    scorerName = action.scorerName
                                ).isSuccess
                            } else false
                        }
                        ACTION_START_SUPER_OVER -> {
                            if (bundle != null) {
                                val obj = JSONObject(action.payloadJson)
                                cloudRepository.startSuperOver(
                                    league = bundle.league,
                                    match = bundle.match,
                                    strikerId = obj.optString("strikerId"),
                                    nonStrikerId = obj.optString("nonStrikerId"),
                                    bowlerId = obj.optString("bowlerId"),
                                    scorerName = action.scorerName
                                ).isSuccess
                            } else false
                        }
                        else -> true
                    }
                    if (success) {
                        dao.deletePendingSyncActionById(action.id)
                        syncedCount++
                    } else {
                        allSucceededForMatch = false
                        break
                    }
                }
                if (allSucceededForMatch) {
                    val nowMs = System.currentTimeMillis()
                    dao.markMatchSynced(matchId, nowMs)
                    dao.markPlayersSyncedForMatch(matchId)
                }
            }
        } finally {
            _isSyncingNow.value = false
        }

        val remaining = dao.getAllPendingSyncActionsOnce().size
        return SyncReport(syncedActionsCount = syncedCount, remainingPendingCount = remaining)
    }

    private fun applyDeltasToPlayers(
        players: List<Player>,
        deltas: List<PlayerDelta>,
        matchCompleted: Boolean,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        ballsPerOver: Int
    ): List<Player> {
        val grouped = deltas.groupBy { it.playerId }
        val playersById = players.associateBy { it.id }
        val batLines = if (matchCompleted) {
            (CricketScoringEngine.extractBattingLines(innings1, playersById) +
                CricketScoringEngine.extractBattingLines(innings2, playersById)).associateBy { it.playerId }
        } else emptyMap()
        val bowlLines = if (matchCompleted) {
            (CricketScoringEngine.extractBowlingLines(innings1, playersById, ballsPerOver) +
                CricketScoringEngine.extractBowlingLines(innings2, playersById, ballsPerOver)).associateBy { it.playerId }
        } else emptyMap()

        return players.map { p ->
            val pDeltas = grouped[p.id].orEmpty()
            val runsD = pDeltas.sumOf { it.runsDelta }
            val ballsFacedD = pDeltas.sumOf { it.ballsFacedDelta }
            val foursD = pDeltas.sumOf { it.foursDelta }
            val sixesD = pDeltas.sumOf { it.sixesDelta }
            val ballsBowledD = pDeltas.sumOf { it.ballsBowledDelta }
            val runsConcededD = pDeltas.sumOf { it.runsConcededDelta }
            val wicketsD = pDeltas.sumOf { it.wicketsDelta }
            val catchesD = pDeltas.sumOf { it.catchesDelta }
            val runOutsD = pDeltas.sumOf { it.runOutsDelta }
            val stumpingsD = pDeltas.sumOf { it.stumpingsDelta }
            val mvpD = pDeltas.sumOf { it.mvpPointsDelta }

            val newRuns = (p.runs + runsD).coerceAtLeast(0L)
            val batLine = batLines[p.id]
            val bowlLine = bowlLines[p.id]
            val isHigherScore = batLine != null && (
                batLine.runs > p.highestScore ||
                    (batLine.runs.toLong() == p.highestScore && !batLine.isOut && !p.highestScoreNotOut)
                )
            val newHighest = if (isHigherScore && batLine != null) batLine.runs.toLong() else p.highestScore
            val newHighestNotOut = if (isHigherScore && batLine != null) !batLine.isOut else p.highestScoreNotOut
            p.copy(
                matchesPlayed = p.matchesPlayed + if (matchCompleted) 1L else 0L,
                inningsBatted = p.inningsBatted + if (matchCompleted && batLine != null) 1L else 0L,
                runs = newRuns,
                ballsFaced = (p.ballsFaced + ballsFacedD).coerceAtLeast(0L),
                fours = (p.fours + foursD).coerceAtLeast(0L),
                sixes = (p.sixes + sixesD).coerceAtLeast(0L),
                notOuts = p.notOuts + if (matchCompleted && batLine != null && !batLine.isOut) 1L else 0L,
                highestScore = max(newHighest, newRuns),
                highestScoreNotOut = newHighestNotOut,
                inningsBowled = p.inningsBowled + if (matchCompleted && bowlLine != null) 1L else 0L,
                ballsBowled = (p.ballsBowled + ballsBowledD).coerceAtLeast(0L),
                runsConceded = (p.runsConceded + runsConcededD).coerceAtLeast(0L),
                wickets = (p.wickets + wicketsD).coerceAtLeast(0L),
                catches = (p.catches + catchesD).coerceAtLeast(0L),
                runOuts = (p.runOuts + runOutsD).coerceAtLeast(0L),
                stumpings = (p.stumpings + stumpingsD).coerceAtLeast(0L),
                mvpPoints = max(0.0, p.mvpPoints + mvpD)
            )
        }
    }

    private fun checkInitialConnectivity(context: Context?): Boolean {
        if (context == null) return true
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching true
            val net = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun registerConnectivityMonitor(context: Context?) {
        if (context == null) return
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                req,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        _isNetworkOnline.value = true
                    }

                    override fun onLost(network: Network) {
                        _isNetworkOnline.value = checkInitialConnectivity(context)
                    }
                }
            )
        }
    }

    companion object {
        const val ACTION_DELIVERY = "DELIVERY"
        const val ACTION_RENAME_PLAYER = "RENAME_PLAYER"
        const val ACTION_UNDO = "UNDO"
        const val ACTION_UPDATE_CREASE = "UPDATE_CREASE"
        const val ACTION_START_SECOND_INNINGS = "START_SECOND_INNINGS"
        const val ACTION_END_INNINGS_EARLY = "END_INNINGS_EARLY"
        const val ACTION_APPLY_DLS = "APPLY_DLS"
        const val ACTION_START_SUPER_OVER = "START_SUPER_OVER"

        @Volatile
        private var INSTANCE: RoomMatchCacheRepository? = null

        fun getInstance(context: Context): RoomMatchCacheRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: RoomMatchCacheRepository(
                    dao = CreasePulseRoomDatabase.getInstance(context).matchCacheDao(),
                    context = context.applicationContext
                ).also { INSTANCE = it }
            }

        fun serializeBundleJson(b: GullyMatchBundle): JSONObject = JSONObject().apply {
            put("allowConsecutiveBowler", b.allowConsecutiveBowler)
            put("singleBatterSoloMode", b.singleBatterSoloMode)
            put("declaredOneRunWallEnabled", b.declaredOneRunWallEnabled)
            put("leagueId", b.league.id)
            put("leagueName", b.league.name)
            put("match", serializeMatch(b.match))
            put("innings1", serializeInnings(b.innings1))
            if (b.innings2 != null) {
                put("innings2", serializeInnings(b.innings2))
            }
            val teamsArr = JSONArray()
            b.teams.forEach { t ->
                teamsArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("leagueId", t.leagueId)
                        put("name", t.name)
                        put("shortCode", t.shortCode)
                        put("colorHex", t.colorHex)
                        put("played", t.played)
                        put("won", t.won)
                        put("lost", t.lost)
                        put("tied", t.tied)
                        put("points", t.points)
                        put("runsScored", t.runsScored)
                        put("ballsFaced", t.ballsFaced)
                        put("runsConceded", t.runsConceded)
                        put("ballsBowled", t.ballsBowled)
                        put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            put("teams", teamsArr)
            val playersArr = JSONArray()
            b.players.forEach { p ->
                playersArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("leagueId", p.leagueId)
                        put("teamId", p.teamId)
                        put("name", p.name)
                        put("role", p.role)
                        put("matchesPlayed", p.matchesPlayed)
                        put("inningsBatted", p.inningsBatted)
                        put("runs", p.runs)
                        put("ballsFaced", p.ballsFaced)
                        put("fours", p.fours)
                        put("sixes", p.sixes)
                        put("notOuts", p.notOuts)
                        put("highestScore", p.highestScore)
                        put("highestScoreNotOut", p.highestScoreNotOut)
                        put("inningsBowled", p.inningsBowled)
                        put("ballsBowled", p.ballsBowled)
                        put("runsConceded", p.runsConceded)
                        put("wickets", p.wickets)
                        put("catches", p.catches)
                        put("runOuts", p.runOuts)
                        put("stumpings", p.stumpings)
                        put("mvpPoints", p.mvpPoints)
                        put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            put("players", playersArr)
        }

        fun deserializeBundleJson(obj: JSONObject): GullyMatchBundle {
            val match = deserializeMatch(obj.getJSONObject("match"))
            val innings1 = deserializeInnings(obj.getJSONObject("innings1"))
            val innings2 = if (obj.has("innings2")) deserializeInnings(obj.getJSONObject("innings2")) else null

            val teamsArr = obj.optJSONArray("teams") ?: JSONArray()
            val teams = (0 until teamsArr.length()).map { idx ->
                val t = teamsArr.getJSONObject(idx)
                val tCreated = t.optLong("createdAtMs", 0L).let { if (it > 0L) Timestamp(Date(it)) else Timestamp.now() }
                Team(
                    id = t.optString("id"),
                    leagueId = t.optString("leagueId", match.leagueId),
                    ownerId = match.ownerId,
                    memberUids = match.memberUids,
                    name = t.optString("name"),
                    shortCode = t.optString("shortCode"),
                    colorHex = t.optString("colorHex", "#10E88A"),
                    played = t.optLong("played", 0L),
                    won = t.optLong("won", 0L),
                    lost = t.optLong("lost", 0L),
                    tied = t.optLong("tied", 0L),
                    points = t.optLong("points", 0L),
                    runsScored = t.optLong("runsScored", 0L),
                    ballsFaced = t.optLong("ballsFaced", 0L),
                    runsConceded = t.optLong("runsConceded", 0L),
                    ballsBowled = t.optLong("ballsBowled", 0L),
                    createdAt = tCreated,
                    updatedAt = Timestamp.now()
                )
            }

            val playersArr = obj.optJSONArray("players") ?: JSONArray()
            val players = (0 until playersArr.length()).map { idx ->
                val p = playersArr.getJSONObject(idx)
                val pCreated = p.optLong("createdAtMs", 0L).let { if (it > 0L) Timestamp(Date(it)) else Timestamp.now() }
                Player(
                    id = p.optString("id"),
                    leagueId = p.optString("leagueId", match.leagueId),
                    teamId = p.optString("teamId"),
                    ownerId = match.ownerId,
                    memberUids = match.memberUids,
                    name = p.optString("name"),
                    role = p.optString("role", "all_rounder"),
                    matchesPlayed = p.optLong("matchesPlayed", 0L),
                    inningsBatted = p.optLong("inningsBatted", 0L),
                    runs = p.optLong("runs", 0L),
                    ballsFaced = p.optLong("ballsFaced", 0L),
                    fours = p.optLong("fours", 0L),
                    sixes = p.optLong("sixes", 0L),
                    notOuts = p.optLong("notOuts", 0L),
                    highestScore = p.optLong("highestScore", 0L),
                    highestScoreNotOut = p.optBoolean("highestScoreNotOut", false),
                    inningsBowled = p.optLong("inningsBowled", 0L),
                    ballsBowled = p.optLong("ballsBowled", 0L),
                    runsConceded = p.optLong("runsConceded", 0L),
                    wickets = p.optLong("wickets", 0L),
                    catches = p.optLong("catches", 0L),
                    runOuts = p.optLong("runOuts", 0L),
                    stumpings = p.optLong("stumpings", 0L),
                    mvpPoints = p.optDouble("mvpPoints", 0.0),
                    createdAt = pCreated,
                    updatedAt = Timestamp.now()
                )
            }

            val league = League(
                id = obj.optString("leagueId", match.leagueId),
                ownerId = match.ownerId,
                name = obj.optString("leagueName", "Cached Match"),
                season = "2026",
                joinCode = "LOCAL",
                formatPreset = FormatPreset.CUSTOM.wireValue,
                oversPerInnings = match.oversPerInnings,
                ballsPerOver = match.ballsPerOver,
                playersPerSide = match.playersPerSide,
                lastManBatting = match.lastManBatting,
                wideRuns = match.wideRuns,
                noBallRuns = match.noBallRuns,
                rebowlExtras = match.rebowlExtras,
                memberUids = match.memberUids,
                scorerUids = match.memberUids,
                activeScorerUid = match.activeScorerUid,
                activeScorerName = match.activeScorerName,
                teamIds = teams.map { it.id },
                playerIds = players.map { it.id },
                matchIds = listOf(match.id)
            )

            return GullyMatchBundle(
                league = league,
                match = match,
                innings1 = innings1,
                innings2 = innings2,
                teams = teams,
                players = players,
                allowConsecutiveBowler = obj.optBoolean("allowConsecutiveBowler", true),
                singleBatterSoloMode = obj.optBoolean("singleBatterSoloMode", false),
                declaredOneRunWallEnabled = obj.optBoolean("declaredOneRunWallEnabled", true)
            )
        }

        private fun serializeMatch(m: Match): JSONObject = JSONObject().apply {
            put("id", m.id)
            put("leagueId", m.leagueId)
            put("ownerId", m.ownerId)
            put("teamAId", m.teamAId)
            put("teamBId", m.teamBId)
            put("teamAName", m.teamAName)
            put("teamBName", m.teamBName)
            put("teamAShort", m.teamAShort)
            put("teamBShort", m.teamBShort)
            put("status", m.status)
            put("oversPerInnings", m.oversPerInnings)
            put("ballsPerOver", m.ballsPerOver)
            put("playersPerSide", m.playersPerSide)
            put("lastManBatting", m.lastManBatting)
            put("wideRuns", m.wideRuns)
            put("noBallRuns", m.noBallRuns)
            put("rebowlExtras", m.rebowlExtras)
            put("tossWinnerTeamId", m.tossWinnerTeamId)
            put("tossDecision", m.tossDecision)
            put("currentInnings", m.currentInnings)
            put("battingTeamId", m.battingTeamId)
            put("bowlingTeamId", m.bowlingTeamId)
            put("strikerId", m.strikerId)
            put("nonStrikerId", m.nonStrikerId)
            put("bowlerId", m.bowlerId)
            put("isFreeHit", m.isFreeHit)
            put("targetRuns", m.targetRuns)
            put("innings1Runs", m.innings1Runs)
            put("innings1Wickets", m.innings1Wickets)
            put("innings1LegalBalls", m.innings1LegalBalls)
            put("innings1TeamId", m.innings1TeamId)
            put("innings2Runs", m.innings2Runs)
            put("innings2Wickets", m.innings2Wickets)
            put("innings2LegalBalls", m.innings2LegalBalls)
            put("innings2TeamId", m.innings2TeamId)
            put("partnershipRuns", m.partnershipRuns)
            put("partnershipBalls", m.partnershipBalls)
            put("winnerTeamId", m.winnerTeamId)
            put("resultText", m.resultText)
            put("mvpPlayerId", m.mvpPlayerId)
            put("mvpPlayerName", m.mvpPlayerName)
            put("isSuperOver", m.isSuperOver)
            put("superOverSourceResult", m.superOverSourceResult)
            put("dlsApplied", m.dlsApplied)
            put("dlsOriginalOvers", m.dlsOriginalOvers)
            put("dlsRevisedOvers", m.dlsRevisedOvers)
            put("activeScorerUid", m.activeScorerUid)
            put("activeScorerName", m.activeScorerName)
            put("createdAtMs", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        }

        private fun deserializeMatch(o: JSONObject): Match {
            val ownerId = o.optString("ownerId", "local_scorer")
            val createdMs = o.optLong("createdAtMs", 0L)
            return Match(
                id = o.optString("id"),
                leagueId = o.optString("leagueId"),
                ownerId = ownerId,
                memberUids = listOf(ownerId),
                teamAId = o.optString("teamAId"),
                teamBId = o.optString("teamBId"),
                teamAName = o.optString("teamAName"),
                teamBName = o.optString("teamBName"),
                teamAShort = o.optString("teamAShort"),
                teamBShort = o.optString("teamBShort"),
                status = o.optString("status", MatchStatus.LIVE.wireValue),
                oversPerInnings = o.optLong("oversPerInnings", 6L),
                ballsPerOver = o.optLong("ballsPerOver", 6L),
                playersPerSide = o.optLong("playersPerSide", 6L),
                lastManBatting = o.optBoolean("lastManBatting", true),
                wideRuns = o.optLong("wideRuns", 1L),
                noBallRuns = o.optLong("noBallRuns", 1L),
                rebowlExtras = o.optBoolean("rebowlExtras", true),
                tossWinnerTeamId = o.optString("tossWinnerTeamId"),
                tossDecision = o.optString("tossDecision", "bat"),
                currentInnings = o.optLong("currentInnings", 1L),
                battingTeamId = o.optString("battingTeamId"),
                bowlingTeamId = o.optString("bowlingTeamId"),
                strikerId = o.optString("strikerId"),
                nonStrikerId = o.optString("nonStrikerId"),
                bowlerId = o.optString("bowlerId"),
                isFreeHit = o.optBoolean("isFreeHit", false),
                targetRuns = o.optLong("targetRuns", 0L),
                innings1Runs = o.optLong("innings1Runs", 0L),
                innings1Wickets = o.optLong("innings1Wickets", 0L),
                innings1LegalBalls = o.optLong("innings1LegalBalls", 0L),
                innings1TeamId = o.optString("innings1TeamId"),
                innings2Runs = o.optLong("innings2Runs", 0L),
                innings2Wickets = o.optLong("innings2Wickets", 0L),
                innings2LegalBalls = o.optLong("innings2LegalBalls", 0L),
                innings2TeamId = o.optString("innings2TeamId"),
                partnershipRuns = o.optLong("partnershipRuns", 0L),
                partnershipBalls = o.optLong("partnershipBalls", 0L),
                winnerTeamId = o.optString("winnerTeamId"),
                resultText = o.optString("resultText"),
                mvpPlayerId = o.optString("mvpPlayerId"),
                mvpPlayerName = o.optString("mvpPlayerName"),
                isSuperOver = o.optBoolean("isSuperOver", false),
                superOverSourceResult = o.optString("superOverSourceResult"),
                dlsApplied = o.optBoolean("dlsApplied", false),
                dlsOriginalOvers = o.optLong("dlsOriginalOvers", 0L),
                dlsRevisedOvers = o.optLong("dlsRevisedOvers", 0L),
                activeScorerUid = o.optString("activeScorerUid", ownerId),
                activeScorerName = o.optString("activeScorerName", "Scorer"),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }

        private fun serializeInnings(inn: InningsDoc): JSONObject = JSONObject().apply {
            put("id", inn.id)
            put("leagueId", inn.leagueId)
            put("matchId", inn.matchId)
            put("ownerId", inn.ownerId)
            put("inningsNumber", inn.inningsNumber)
            put("battingTeamId", inn.battingTeamId)
            put("bowlingTeamId", inn.bowlingTeamId)
            put("totalRuns", inn.totalRuns)
            put("wickets", inn.wickets)
            put("legalBalls", inn.legalBalls)
            put("wides", inn.wides)
            put("noBalls", inn.noBalls)
            put("byes", inn.byes)
            put("legByes", inn.legByes)
            put("penalties", inn.penalties)
            put("isCompleted", inn.isCompleted)
            put("createdAtMs", inn.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            val ballsArr = JSONArray()
            inn.balls.forEach { map ->
                val bObj = JSONObject()
                map.forEach { (k, v) -> bObj.put(k, v) }
                ballsArr.put(bObj)
            }
            put("balls", ballsArr)
        }

        private fun deserializeInnings(o: JSONObject): InningsDoc {
            val ballsArr = o.optJSONArray("balls") ?: JSONArray()
            val ballsList = (0 until ballsArr.length()).map { idx ->
                val bObj = ballsArr.getJSONObject(idx)
                val map = mutableMapOf<String, Any?>()
                val keys = bObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = bObj.opt(k)
                }
                map.toMap()
            }
            val createdMs = o.optLong("createdAtMs", 0L)
            return InningsDoc(
                id = o.optString("id", "1"),
                leagueId = o.optString("leagueId"),
                matchId = o.optString("matchId"),
                ownerId = o.optString("ownerId"),
                inningsNumber = o.optLong("inningsNumber", 1L),
                battingTeamId = o.optString("battingTeamId"),
                bowlingTeamId = o.optString("bowlingTeamId"),
                totalRuns = o.optLong("totalRuns", 0L),
                wickets = o.optLong("wickets", 0L),
                legalBalls = o.optLong("legalBalls", 0L),
                wides = o.optLong("wides", 0L),
                noBalls = o.optLong("noBalls", 0L),
                byes = o.optLong("byes", 0L),
                legByes = o.optLong("legByes", 0L),
                penalties = o.optLong("penalties", 0L),
                isCompleted = o.optBoolean("isCompleted", false),
                balls = ballsList,
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
    }
}
