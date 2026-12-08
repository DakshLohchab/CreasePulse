package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FormatPreset
import com.example.data.model.InningsDoc
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryInput
import com.example.domain.PlayerDelta
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.random.Random

class CricketRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(displayName: String) {
        val uid = requireUserId()
        val cleanName = displayName.trim().ifBlank { "League Scorer" }.take(80)
        val ref = db.collection("users").document(uid)
        try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existing = snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                if (existing != null && existing.displayName != cleanName) {
                    ref.update(
                        mapOf(
                            "displayName" to cleanName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    fun observeLeagues(uid: String): Flow<List<League>> = flow {
        val path = "leagues"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(League::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeague(leagueId: String): Flow<League?> = flow {
        val path = "leagues/$leagueId"
        emitAll(
            db.collection("leagues").document(leagueId)
                .snapshots()
                .map { it.toObject(League::class.java, ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeOwnerScorerPin(uid: String, leagueId: String): Flow<String?> = flow {
        val path = "users/$uid/leaguePins/$leagueId"
        emitAll(
            db.collection("users").document(uid).collection("leaguePins").document(leagueId)
                .snapshots()
                .map { it.getString("scorerPin") }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTeams(leagueId: String, uid: String): Flow<List<Team>> = flow {
        val path = "leagues/$leagueId/teams"
        emitAll(
            db.collection("leagues").document(leagueId).collection("teams")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Team::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Team> { it.points }
                                .thenByDescending { it.netRunRate() }
                                .thenBy { it.name }
                        )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlayers(leagueId: String, uid: String): Flow<List<Player>> = flow {
        val path = "leagues/$leagueId/players"
        emitAll(
            db.collection("leagues").document(leagueId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Player::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.mvpPoints }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatches(leagueId: String, uid: String): Flow<List<Match>> = flow {
        val path = "leagues/$leagueId/matches"
        emitAll(
            db.collection("leagues").document(leagueId).collection("matches")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Match::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<Match> {
                                when (it.status) {
                                    MatchStatus.LIVE.wireValue, MatchStatus.INNINGS_BREAK.wireValue -> 0
                                    MatchStatus.UPCOMING.wireValue -> 1
                                    else -> 2
                                }
                            }.thenByDescending { it.updatedAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatch(leagueId: String, matchId: String): Flow<Match?> = flow {
        val path = "leagues/$leagueId/matches/$matchId"
        emitAll(
            db.collection("leagues").document(leagueId).collection("matches").document(matchId)
                .snapshots()
                .map { it.toObject(Match::class.java, ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeInnings(leagueId: String, matchId: String, inningsNumber: Int): Flow<InningsDoc?> = flow {
        val docId = inningsNumber.toString()
        val path = "leagues/$leagueId/matches/$matchId/innings/$docId"
        emitAll(
            db.collection("leagues").document(leagueId)
                .collection("matches").document(matchId)
                .collection("innings").document(docId)
                .snapshots()
                .map { it.toObject(InningsDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createLeague(
        name: String,
        season: String,
        preset: FormatPreset,
        oversPerInnings: Int,
        playersPerSide: Int,
        lastManBatting: Boolean,
        wideRuns: Int,
        noBallRuns: Int,
        rebowlExtras: Boolean,
        scorerPin: String,
        creatorName: String
    ): Result<String> {
        val uid = requireUserId()
        val cleanName = name.trim().take(80)
        val cleanSeason = season.trim().ifBlank { "2026" }.take(40)
        val cleanPin = scorerPin.filter { it.isDigit() }.take(4).padStart(4, '0')
        val cleanCreator = creatorName.trim().ifBlank { "Captain" }.take(80)
        val leagueRef = db.collection("leagues").document()
        val leagueId = leagueRef.id
        val joinCode = generateJoinCode()

        val codeRef = db.collection("leagueCodes").document(joinCode)
        val keyRef = db.collection("leagueScorerKeys").document("${leagueId}_$cleanPin")
        val pinRef = db.collection("users").document(uid).collection("leaguePins").document(leagueId)

        return try {
            val batch = db.batch()
            batch.set(
                leagueRef,
                mapOf(
                    "ownerId" to uid,
                    "name" to cleanName,
                    "season" to cleanSeason,
                    "joinCode" to joinCode,
                    "formatPreset" to preset.wireValue,
                    "oversPerInnings" to oversPerInnings.coerceIn(1, 50),
                    "ballsPerOver" to 6,
                    "playersPerSide" to playersPerSide.coerceIn(2, 15),
                    "lastManBatting" to lastManBatting,
                    "wideRuns" to wideRuns.coerceIn(0, 5),
                    "noBallRuns" to noBallRuns.coerceIn(0, 5),
                    "rebowlExtras" to rebowlExtras,
                    "memberUids" to listOf(uid),
                    "scorerUids" to listOf(uid),
                    "activeScorerUid" to uid,
                    "activeScorerName" to cleanCreator,
                    "teamIds" to emptyList<String>(),
                    "playerIds" to emptyList<String>(),
                    "matchIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                codeRef,
                mapOf(
                    "leagueId" to leagueId,
                    "ownerId" to uid,
                    "leagueName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                keyRef,
                mapOf(
                    "leagueId" to leagueId,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                pinRef,
                mapOf(
                    "userId" to uid,
                    "leagueId" to leagueId,
                    "scorerPin" to cleanPin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(leagueId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, leagueRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinLeagueByCode(rawCode: String): Result<String> {
        val uid = requireUserId()
        val code = rawCode.trim().uppercase()
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid league join code"))
        }
        val codePath = "leagueCodes/$code"
        return try {
            val codeSnap = db.collection("leagueCodes").document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("No league found for code $code"))
            }
            val leagueId = codeSnap.getString("leagueId")
                ?: return Result.failure(IllegalStateException("Invalid league invite record"))

            val leagueRef = db.collection("leagues").document(leagueId)
            leagueRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Sync current user onto existing teams, players, and matches so list queries work immediately
            // even if the original scorer's phone is switched off!
            val leagueSnap = leagueRef.get().await()
            val league = leagueSnap.toObject(League::class.java, ServerTimestampBehavior.ESTIMATE)
            if (league != null) {
                syncMemberUidAcrossLeagueChildren(league, uid)
            }
            Result.success(leagueId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, codePath)
            Result.failure(e)
        }
    }

    private suspend fun syncMemberUidAcrossLeagueChildren(league: League, uid: String) {
        val leagueRef = db.collection("leagues").document(league.id)
        val batch = db.batch()
        var opCount = 0

        fun addSync(ref: com.google.firebase.firestore.DocumentReference) {
            batch.update(
                ref,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            opCount++
        }

        league.teamIds.forEach { tid ->
            addSync(leagueRef.collection("teams").document(tid))
        }
        league.playerIds.forEach { pid ->
            addSync(leagueRef.collection("players").document(pid))
        }
        league.matchIds.forEach { mid ->
            addSync(leagueRef.collection("matches").document(mid))
        }
        if (opCount > 0) {
            batch.commit().await()
        }
    }

    suspend fun takeOverScoringWithPin(
        leagueId: String,
        pin: String,
        scorerName: String,
        activeMatchId: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanPin = pin.trim()
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Scorer PIN must be 4 digits"))
        }
        val cleanName = scorerName.trim().ifBlank { "Co-Scorer" }.take(80)
        val leagueRef = db.collection("leagues").document(leagueId)

        return try {
            leagueRef.update(
                mapOf(
                    "scorerUids" to FieldValue.arrayUnion(uid),
                    "activeScorerUid" to uid,
                    "activeScorerName" to cleanName,
                    "handoffPin" to cleanPin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!activeMatchId.isNullOrBlank()) {
                val matchRef = leagueRef.collection("matches").document(activeMatchId)
                val matchSnap = matchRef.get().await()
                val status = matchSnap.getString("status")
                if (status != MatchStatus.COMPLETED.wireValue) {
                    matchRef.update(
                        mapOf(
                            "activeScorerUid" to uid,
                            "activeScorerName" to cleanName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, leagueRef.path)
            val msg = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Incorrect 4-digit Scorer PIN. Ask your league organizer or captain."
            } else {
                e.localizedMessage ?: "Failed to take over scoring"
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun claimActiveScoring(
        leagueId: String,
        matchId: String,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanName = scorerName.trim().ifBlank { "Co-Scorer" }.take(80)
        val leagueRef = db.collection("leagues").document(leagueId)
        val matchRef = leagueRef.collection("matches").document(matchId)
        return try {
            val batch = db.batch()
            batch.update(
                leagueRef,
                mapOf(
                    "activeScorerUid" to uid,
                    "activeScorerName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                matchRef,
                mapOf(
                    "activeScorerUid" to uid,
                    "activeScorerName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun addTeam(
        league: League,
        name: String,
        shortCode: String,
        colorHex: String
    ): Result<String> {
        requireUserId()
        val leagueRef = db.collection("leagues").document(league.id)
        val teamRef = leagueRef.collection("teams").document()
        val cleanName = name.trim().take(60)
        val cleanShort = shortCode.trim().uppercase().ifBlank { cleanName.take(3).uppercase() }.take(5)
        return try {
            val batch = db.batch()
            batch.set(
                teamRef,
                mapOf(
                    "leagueId" to league.id,
                    "ownerId" to league.ownerId,
                    "memberUids" to league.memberUids,
                    "name" to cleanName,
                    "shortCode" to cleanShort,
                    "colorHex" to colorHex,
                    "played" to 0L,
                    "won" to 0L,
                    "lost" to 0L,
                    "tied" to 0L,
                    "points" to 0L,
                    "runsScored" to 0L,
                    "ballsFaced" to 0L,
                    "runsConceded" to 0L,
                    "ballsBowled" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                leagueRef,
                mapOf(
                    "teamIds" to FieldValue.arrayUnion(teamRef.id),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(teamRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, teamRef.path)
            Result.failure(e)
        }
    }

    suspend fun addPlayer(
        league: League,
        teamId: String,
        name: String,
        role: PlayerRole
    ): Result<String> {
        requireUserId()
        val leagueRef = db.collection("leagues").document(league.id)
        val playerRef = leagueRef.collection("players").document()
        val cleanName = name.trim().take(60)
        return try {
            val batch = db.batch()
            batch.set(
                playerRef,
                mapOf(
                    "leagueId" to league.id,
                    "teamId" to teamId,
                    "ownerId" to league.ownerId,
                    "memberUids" to league.memberUids,
                    "name" to cleanName,
                    "role" to role.wireValue,
                    "matchesPlayed" to 0L,
                    "inningsBatted" to 0L,
                    "runs" to 0L,
                    "ballsFaced" to 0L,
                    "fours" to 0L,
                    "sixes" to 0L,
                    "notOuts" to 0L,
                    "highestScore" to 0L,
                    "highestScoreNotOut" to false,
                    "fifties" to 0L,
                    "hundreds" to 0L,
                    "inningsBowled" to 0L,
                    "ballsBowled" to 0L,
                    "runsConceded" to 0L,
                    "wickets" to 0L,
                    "maidens" to 0L,
                    "bestBowlingWickets" to 0L,
                    "bestBowlingRuns" to 0L,
                    "catches" to 0L,
                    "runOuts" to 0L,
                    "stumpings" to 0L,
                    "mvpPoints" to 0.0,
                    "recentRuns" to emptyList<Long>(),
                    "shotZones" to emptyMap<String, Long>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                leagueRef,
                mapOf(
                    "playerIds" to FieldValue.arrayUnion(playerRef.id),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(playerRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, playerRef.path)
            Result.failure(e)
        }
    }

    suspend fun renamePlayer(
        leagueId: String,
        playerId: String,
        newName: String
    ): Result<Unit> {
        requireUserId()
        val cleanName = newName.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Player name cannot be empty"))
        }
        val playerRef = db.collection("leagues").document(leagueId)
            .collection("players").document(playerId)
        return try {
            playerRef.update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, playerRef.path)
            Result.failure(e)
        }
    }

    suspend fun createAndStartMatch(
        league: League,
        teamA: Team,
        teamB: Team,
        tossWinnerTeamId: String,
        tossDecision: String,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        scorerName: String
    ): Result<String> {
        val uid = requireUserId()
        val leagueRef = db.collection("leagues").document(league.id)
        val matchRef = leagueRef.collection("matches").document()
        val innings1Ref = matchRef.collection("innings").document("1")

        val teamABatsFirst = (tossWinnerTeamId == teamA.id && tossDecision == "bat") ||
            (tossWinnerTeamId == teamB.id && tossDecision == "bowl")
        val battingTeamId = if (teamABatsFirst) teamA.id else teamB.id
        val bowlingTeamId = if (teamABatsFirst) teamB.id else teamA.id

        return try {
            val batch = db.batch()
            batch.set(
                matchRef,
                mapOf(
                    "leagueId" to league.id,
                    "ownerId" to league.ownerId,
                    "memberUids" to league.memberUids,
                    "teamAId" to teamA.id,
                    "teamBId" to teamB.id,
                    "teamAName" to teamA.name,
                    "teamBName" to teamB.name,
                    "teamAShort" to teamA.shortCode,
                    "teamBShort" to teamB.shortCode,
                    "status" to MatchStatus.LIVE.wireValue,
                    "oversPerInnings" to league.oversPerInnings,
                    "ballsPerOver" to league.ballsPerOver,
                    "playersPerSide" to league.playersPerSide,
                    "lastManBatting" to league.lastManBatting,
                    "wideRuns" to league.wideRuns,
                    "noBallRuns" to league.noBallRuns,
                    "rebowlExtras" to league.rebowlExtras,
                    "tossWinnerTeamId" to tossWinnerTeamId,
                    "tossDecision" to tossDecision,
                    "currentInnings" to 1L,
                    "battingTeamId" to battingTeamId,
                    "bowlingTeamId" to bowlingTeamId,
                    "strikerId" to strikerId,
                    "nonStrikerId" to nonStrikerId,
                    "bowlerId" to bowlerId,
                    "isFreeHit" to false,
                    "targetRuns" to 0L,
                    "innings1Runs" to 0L,
                    "innings1Wickets" to 0L,
                    "innings1LegalBalls" to 0L,
                    "innings1TeamId" to battingTeamId,
                    "innings2Runs" to 0L,
                    "innings2Wickets" to 0L,
                    "innings2LegalBalls" to 0L,
                    "innings2TeamId" to bowlingTeamId,
                    "partnershipRuns" to 0L,
                    "partnershipBalls" to 0L,
                    "winnerTeamId" to "",
                    "resultText" to "",
                    "mvpPlayerId" to "",
                    "mvpPlayerName" to "",
                    "isSuperOver" to false,
                    "superOverSourceResult" to "",
                    "dlsApplied" to false,
                    "dlsOriginalOvers" to league.oversPerInnings,
                    "dlsRevisedOvers" to league.oversPerInnings,
                    "activeScorerUid" to uid,
                    "activeScorerName" to scorerName.ifBlank { "Scorer" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                innings1Ref,
                mapOf(
                    "leagueId" to league.id,
                    "matchId" to matchRef.id,
                    "ownerId" to league.ownerId,
                    "inningsNumber" to 1L,
                    "battingTeamId" to battingTeamId,
                    "bowlingTeamId" to bowlingTeamId,
                    "totalRuns" to 0L,
                    "wickets" to 0L,
                    "legalBalls" to 0L,
                    "wides" to 0L,
                    "noBalls" to 0L,
                    "byes" to 0L,
                    "legByes" to 0L,
                    "penalties" to 0L,
                    "isCompleted" to false,
                    "balls" to emptyList<Map<String, Any>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                leagueRef,
                mapOf(
                    "matchIds" to FieldValue.arrayUnion(matchRef.id),
                    "activeScorerUid" to uid,
                    "activeScorerName" to scorerName.ifBlank { "Scorer" }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(matchRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun commitDelivery(
        league: League,
        match: Match,
        innings: InningsDoc,
        innings1: InningsDoc?,
        playersById: Map<String, Player>,
        teamsById: Map<String, Team>,
        input: DeliveryInput,
        scorerName: String
    ): Result<com.example.domain.DeliveryOutcome> {
        val uid = requireUserId()
        val outcome = CricketScoringEngine.applyDelivery(match, innings, playersById, input)
        val leagueRef = db.collection("leagues").document(league.id)
        val matchRef = leagueRef.collection("matches").document(match.id)
        val inningsRef = matchRef.collection("innings").document(innings.inningsNumber.toString())

        return try {
            val batch = db.batch()
            var updatedMatch = outcome.updatedMatch.copy(
                memberUids = league.memberUids,
                activeScorerUid = uid,
                activeScorerName = scorerName.ifBlank { "Scorer" }.take(80)
            )

            // If match completed on this delivery, compute MVP + commit standings & career milestones
            val completedInnings1 = if (innings.inningsNumber == 1L) outcome.updatedInnings else innings1
            val completedInnings2 = if (innings.inningsNumber == 2L) outcome.updatedInnings else null
            if (outcome.matchCompleted) {
                updatedMatch = applyMatchCompletionToBatch(
                    batch = batch,
                    leagueRef = leagueRef,
                    match = updatedMatch,
                    innings1 = completedInnings1,
                    innings2 = completedInnings2,
                    playersById = playersById,
                    teamsById = teamsById,
                    pendingDeltas = outcome.playerDeltas
                )
            } else {
                // Apply real-time per-ball player stats deltas immediately
                applyPlayerDeltasToBatch(batch, leagueRef, playersById, outcome.playerDeltas)
            }

            requireNotNull(match.createdAt) { "Match createdAt must not be null on update" }
            requireNotNull(innings.createdAt) { "Innings createdAt must not be null on update" }

            batch.set(matchRef, updatedMatch.copy(updatedAt = null))
            batch.set(inningsRef, outcome.updatedInnings.copy(updatedAt = null))
            batch.commit().await()
            Result.success(outcome.copy(updatedMatch = updatedMatch))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun undoLastBall(
        league: League,
        match: Match,
        innings: InningsDoc,
        playersById: Map<String, Player>,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        if (match.status == MatchStatus.COMPLETED.wireValue) {
            return Result.failure(IllegalStateException("Completed matches are locked"))
        }
        val undo = CricketScoringEngine.undoLastDelivery(match, innings)
            ?: return Result.failure(IllegalStateException("No deliveries to undo in this innings"))

        val leagueRef = db.collection("leagues").document(league.id)
        val matchRef = leagueRef.collection("matches").document(match.id)
        val inningsRef = matchRef.collection("innings").document(innings.inningsNumber.toString())

        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null on update" }
            requireNotNull(innings.createdAt) { "Innings createdAt must not be null on update" }
            val batch = db.batch()
            val updatedMatch = undo.updatedMatch.copy(
                memberUids = league.memberUids,
                activeScorerUid = uid,
                activeScorerName = scorerName.ifBlank { "Scorer" }.take(80)
            )
            batch.set(matchRef, updatedMatch.copy(updatedAt = null))
            batch.set(inningsRef, undo.updatedInnings.copy(updatedAt = null))
            applyPlayerDeltasToBatch(batch, leagueRef, playersById, undo.playerDeltas)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun startSecondInnings(
        league: League,
        match: Match,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val leagueRef = db.collection("leagues").document(league.id)
        val matchRef = leagueRef.collection("matches").document(match.id)
        val innings2Ref = matchRef.collection("innings").document("2")

        val batting2 = match.innings2TeamId
        val bowling2 = match.innings1TeamId
        val target = match.innings1Runs + 1L

        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null" }
            val batch = db.batch()
            val updatedMatch = match.copy(
                memberUids = league.memberUids,
                status = MatchStatus.LIVE.wireValue,
                currentInnings = 2L,
                battingTeamId = batting2,
                bowlingTeamId = bowling2,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                bowlerId = bowlerId,
                isFreeHit = false,
                targetRuns = target,
                partnershipRuns = 0L,
                partnershipBalls = 0L,
                activeScorerUid = uid,
                activeScorerName = scorerName.ifBlank { "Scorer" }.take(80)
            )
            batch.set(matchRef, updatedMatch.copy(updatedAt = null))
            batch.set(
                innings2Ref,
                mapOf(
                    "leagueId" to league.id,
                    "matchId" to match.id,
                    "ownerId" to league.ownerId,
                    "inningsNumber" to 2L,
                    "battingTeamId" to batting2,
                    "bowlingTeamId" to bowling2,
                    "totalRuns" to 0L,
                    "wickets" to 0L,
                    "legalBalls" to 0L,
                    "wides" to 0L,
                    "noBalls" to 0L,
                    "byes" to 0L,
                    "legByes" to 0L,
                    "penalties" to 0L,
                    "isCompleted" to false,
                    "balls" to emptyList<Map<String, Any>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCreasePlayers(
        league: League,
        match: Match,
        strikerId: String? = null,
        nonStrikerId: String? = null,
        bowlerId: String? = null,
        swapEnds: Boolean = false
    ): Result<Unit> {
        requireUserId()
        val matchRef = db.collection("leagues").document(league.id).collection("matches").document(match.id)
        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null" }
            val nextStriker = if (swapEnds) match.nonStrikerId else (strikerId ?: match.strikerId)
            val nextNonStriker = if (swapEnds) match.strikerId else (nonStrikerId ?: match.nonStrikerId)
            val nextBowler = bowlerId ?: match.bowlerId
            matchRef.set(
                match.copy(
                    memberUids = league.memberUids,
                    strikerId = nextStriker,
                    nonStrikerId = nextNonStriker,
                    bowlerId = nextBowler,
                    updatedAt = null
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun endCurrentInningsEarly(
        league: League,
        match: Match,
        innings: InningsDoc,
        innings1: InningsDoc?,
        playersById: Map<String, Player>,
        teamsById: Map<String, Team>,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val leagueRef = db.collection("leagues").document(league.id)
        val matchRef = leagueRef.collection("matches").document(match.id)
        val inningsRef = matchRef.collection("innings").document(innings.inningsNumber.toString())

        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null" }
            requireNotNull(innings.createdAt) { "Innings createdAt must not be null" }
            val batch = db.batch()
            val closedInnings = innings.copy(isCompleted = true)
            batch.set(inningsRef, closedInnings.copy(updatedAt = null))

            val updatedMatch = if (match.currentInnings == 1L) {
                match.copy(
                    memberUids = league.memberUids,
                    status = MatchStatus.INNINGS_BREAK.wireValue,
                    isFreeHit = false,
                    activeScorerUid = uid,
                    activeScorerName = scorerName.ifBlank { "Scorer" }.take(80)
                )
            } else {
                val maxWkts = CricketScoringEngine.maxWickets(match.playersPerSide, match.lastManBatting)
                val (winnerId, resultText) = CricketScoringEngine.computeMatchResult(
                    match = match,
                    innings1Runs = match.innings1Runs,
                    innings2Runs = match.innings2Runs,
                    innings2Wickets = match.innings2Wickets,
                    maxWickets = maxWkts
                )
                val rawCompleted = match.copy(
                    memberUids = league.memberUids,
                    status = MatchStatus.COMPLETED.wireValue,
                    isFreeHit = false,
                    winnerTeamId = winnerId,
                    resultText = resultText,
                    activeScorerUid = uid,
                    activeScorerName = scorerName.ifBlank { "Scorer" }.take(80)
                )
                applyMatchCompletionToBatch(
                    batch = batch,
                    leagueRef = leagueRef,
                    match = rawCompleted,
                    innings1 = innings1,
                    innings2 = closedInnings,
                    playersById = playersById,
                    teamsById = teamsById,
                    pendingDeltas = emptyList()
                )
            }
            batch.set(matchRef, updatedMatch.copy(updatedAt = null))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun applyDlsTarget(
        league: League,
        match: Match,
        revisedTarget: Long,
        revisedOvers: Long,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val matchRef = db.collection("leagues").document(league.id).collection("matches").document(match.id)
        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null" }
            val originalOvers = if (match.dlsOriginalOvers > 0L) match.dlsOriginalOvers else match.oversPerInnings
            val updatedMatch = match.copy(
                memberUids = league.memberUids,
                targetRuns = revisedTarget.coerceAtLeast(1L),
                oversPerInnings = revisedOvers.coerceIn(1L, originalOvers),
                dlsApplied = true,
                dlsOriginalOvers = originalOvers,
                dlsRevisedOvers = revisedOvers.coerceIn(1L, originalOvers),
                activeScorerUid = uid,
                activeScorerName = scorerName.ifBlank { "Scorer" }.take(80),
                updatedAt = null
            )
            matchRef.set(updatedMatch).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun startSuperOver(
        league: League,
        match: Match,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String,
        scorerName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val matchRef = db.collection("leagues").document(league.id).collection("matches").document(match.id)
        val innings1Ref = matchRef.collection("innings").document("1")
        val innings2Ref = matchRef.collection("innings").document("2")

        // Per ICC rules, team batting 2nd in the tied match bats 1st in the Super Over
        val battingFirstSo = match.innings2TeamId.ifBlank { match.teamBId }
        val bowlingFirstSo = match.innings1TeamId.ifBlank { match.teamAId }

        return try {
            requireNotNull(match.createdAt) { "Match createdAt must not be null" }
            val existingInn1CreatedAt = innings1Ref.get().await().getTimestamp("createdAt") ?: match.createdAt
            val batch = db.batch()
            val updatedMatch = match.copy(
                memberUids = league.memberUids,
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
                activeScorerUid = uid,
                activeScorerName = scorerName.ifBlank { "Scorer" }.take(80),
                updatedAt = null
            )
            batch.set(matchRef, updatedMatch)
            batch.set(
                innings1Ref,
                mapOf(
                    "leagueId" to league.id,
                    "matchId" to match.id,
                    "ownerId" to league.ownerId,
                    "inningsNumber" to 1L,
                    "battingTeamId" to battingFirstSo,
                    "bowlingTeamId" to bowlingFirstSo,
                    "totalRuns" to 0L,
                    "wickets" to 0L,
                    "legalBalls" to 0L,
                    "wides" to 0L,
                    "noBalls" to 0L,
                    "byes" to 0L,
                    "legByes" to 0L,
                    "penalties" to 0L,
                    "isCompleted" to false,
                    "balls" to emptyList<Map<String, Any>>(),
                    "createdAt" to existingInn1CreatedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(innings2Ref)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    private fun applyPlayerDeltasToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        leagueRef: com.google.firebase.firestore.DocumentReference,
        playersById: Map<String, Player>,
        deltas: List<PlayerDelta>
    ) {
        val grouped = deltas.groupBy { it.playerId }
        grouped.forEach { (pid, pDeltas) ->
            val player = playersById[pid] ?: return@forEach
            if (player.createdAt == null) return@forEach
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

            val updatedZones = player.shotZones.toMutableMap()
            pDeltas.forEach { d ->
                d.shotZoneToIncrement?.let { z ->
                    val k = z.toString()
                    updatedZones[k] = (updatedZones[k] ?: 0L) + 1L
                }
                d.shotZoneToDecrement?.let { z ->
                    val k = z.toString()
                    val nextVal = ((updatedZones[k] ?: 0L) - 1L).coerceAtLeast(0L)
                    if (nextVal == 0L) updatedZones.remove(k) else updatedZones[k] = nextVal
                }
            }

            val updatedPlayer = player.copy(
                runs = (player.runs + runsD).coerceAtLeast(0L),
                ballsFaced = (player.ballsFaced + ballsFacedD).coerceAtLeast(0L),
                fours = (player.fours + foursD).coerceAtLeast(0L),
                sixes = (player.sixes + sixesD).coerceAtLeast(0L),
                ballsBowled = (player.ballsBowled + ballsBowledD).coerceAtLeast(0L),
                runsConceded = (player.runsConceded + runsConcededD).coerceAtLeast(0L),
                wickets = (player.wickets + wicketsD).coerceAtLeast(0L),
                catches = (player.catches + catchesD).coerceAtLeast(0L),
                runOuts = (player.runOuts + runOutsD).coerceAtLeast(0L),
                stumpings = (player.stumpings + stumpingsD).coerceAtLeast(0L),
                mvpPoints = max(0.0, player.mvpPoints + mvpD),
                shotZones = updatedZones,
                updatedAt = null
            )
            batch.set(leagueRef.collection("players").document(pid), updatedPlayer)
        }
    }

    private fun applyMatchCompletionToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        leagueRef: com.google.firebase.firestore.DocumentReference,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        playersById: Map<String, Player>,
        teamsById: Map<String, Team>,
        pendingDeltas: List<PlayerDelta>
    ): Match {
        val maxWkts = CricketScoringEngine.maxWickets(match.playersPerSide, match.lastManBatting)
        val fullQuotaBalls = match.oversPerInnings * match.ballsPerOver

        // ICC NRR rule: if all out, effective balls faced = full quota overs
        val inn1EffectiveBalls = if (match.innings1Wickets >= maxWkts) fullQuotaBalls else match.innings1LegalBalls.coerceAtLeast(1L)
        val inn2EffectiveBalls = if (match.innings2Wickets >= maxWkts) fullQuotaBalls else match.innings2LegalBalls.coerceAtLeast(1L)

        val team1 = teamsById[match.innings1TeamId]
        val team2 = teamsById[match.innings2TeamId]

        val isTie = match.winnerTeamId.isBlank()
        if (team1 != null && team1.createdAt != null) {
            val won1 = if (match.winnerTeamId == team1.id) 1L else 0L
            val lost1 = if (!isTie && match.winnerTeamId != team1.id) 1L else 0L
            val tied1 = if (isTie) 1L else 0L
            val pts1 = won1 * 2L + tied1 * 1L
            batch.set(
                leagueRef.collection("teams").document(team1.id),
                team1.copy(
                    played = team1.played + 1L,
                    won = team1.won + won1,
                    lost = team1.lost + lost1,
                    tied = team1.tied + tied1,
                    points = team1.points + pts1,
                    runsScored = team1.runsScored + match.innings1Runs,
                    ballsFaced = team1.ballsFaced + inn1EffectiveBalls,
                    runsConceded = team1.runsConceded + match.innings2Runs,
                    ballsBowled = team1.ballsBowled + inn2EffectiveBalls,
                    updatedAt = null
                )
            )
        }
        if (team2 != null && team2.createdAt != null) {
            val won2 = if (match.winnerTeamId == team2.id) 1L else 0L
            val lost2 = if (!isTie && match.winnerTeamId != team2.id) 1L else 0L
            val tied2 = if (isTie) 1L else 0L
            val pts2 = won2 * 2L + tied2 * 1L
            batch.set(
                leagueRef.collection("teams").document(team2.id),
                team2.copy(
                    played = team2.played + 1L,
                    won = team2.won + won2,
                    lost = team2.lost + lost2,
                    tied = team2.tied + tied2,
                    points = team2.points + pts2,
                    runsScored = team2.runsScored + match.innings2Runs,
                    ballsFaced = team2.ballsFaced + inn2EffectiveBalls,
                    runsConceded = team2.runsConceded + match.innings1Runs,
                    ballsBowled = team2.ballsBowled + inn1EffectiveBalls,
                    updatedAt = null
                )
            )
        }

        // Compute match batting & bowling milestones + Player of the Match
        val batLines1 = CricketScoringEngine.extractBattingLines(innings1, playersById)
        val batLines2 = CricketScoringEngine.extractBattingLines(innings2, playersById)
        val bowlLines1 = CricketScoringEngine.extractBowlingLines(innings1, playersById, match.ballsPerOver.toInt())
        val bowlLines2 = CricketScoringEngine.extractBowlingLines(innings2, playersById, match.ballsPerOver.toInt())

        val allBat = (batLines1 + batLines2).associateBy { it.playerId }
        val allBowl = (bowlLines1 + bowlLines2).associateBy { it.playerId }
        val participants = (playersById.values.filter { it.teamId == match.teamAId || it.teamId == match.teamBId }.map { it.id } +
            allBat.keys + allBowl.keys).toSet()

        val deltasByPlayer = pendingDeltas.groupBy { it.playerId }
        var bestMvpId = ""
        var bestMvpName = ""
        var bestMvpScore = -1.0

        participants.forEach { pid ->
            val player = playersById[pid] ?: return@forEach
            if (player.createdAt == null) return@forEach
            val pDeltas = deltasByPlayer[pid].orEmpty()
            val batLine = allBat[pid]
            val bowlLine = allBowl[pid]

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
            val baseMvpD = pDeltas.sumOf { it.mvpPointsDelta }

            val updatedZones = player.shotZones.toMutableMap()
            pDeltas.forEach { d ->
                d.shotZoneToIncrement?.let { z ->
                    val k = z.toString()
                    updatedZones[k] = (updatedZones[k] ?: 0L) + 1L
                }
            }

            val matchBatRuns = batLine?.runs?.toLong() ?: 0L
            val milestoneBonus = when {
                matchBatRuns >= 100L -> 25.0
                matchBatRuns >= 50L -> 15.0
                matchBatRuns >= 25L -> 8.0
                else -> 0.0
            } + ((bowlLine?.maidens ?: 0) * 8.0)

            val matchImpact = (batLine?.runs ?: 0) * 1.0 +
                (batLine?.fours ?: 0) * 1.0 +
                (batLine?.sixes ?: 0) * 2.0 +
                (bowlLine?.wickets ?: 0) * 20.0 +
                (bowlLine?.maidens ?: 0) * 8.0 +
                milestoneBonus
            if (matchImpact > bestMvpScore) {
                bestMvpScore = matchImpact
                bestMvpId = pid
                bestMvpName = player.name
            }

            val isHigherScore = batLine != null && (
                batLine.runs > player.highestScore ||
                    (batLine.runs.toLong() == player.highestScore && !batLine.isOut && !player.highestScoreNotOut)
                )
            val newHighest = if (isHigherScore && batLine != null) batLine.runs.toLong() else player.highestScore
            val newHighestNotOut = if (isHigherScore && batLine != null) !batLine.isOut else player.highestScoreNotOut

            val isBetterBowling = bowlLine != null && bowlLine.wickets > 0 && (
                bowlLine.wickets > player.bestBowlingWickets ||
                    (bowlLine.wickets.toLong() == player.bestBowlingWickets && bowlLine.runsConceded < player.bestBowlingRuns)
                )

            val newRecentRuns = if (batLine != null) {
                (player.recentRuns + batLine.runs.toLong()).takeLast(10)
            } else {
                player.recentRuns
            }

            val updatedPlayer = player.copy(
                matchesPlayed = player.matchesPlayed + 1L,
                inningsBatted = player.inningsBatted + if (batLine != null) 1L else 0L,
                runs = (player.runs + runsD).coerceAtLeast(0L),
                ballsFaced = (player.ballsFaced + ballsFacedD).coerceAtLeast(0L),
                fours = (player.fours + foursD).coerceAtLeast(0L),
                sixes = (player.sixes + sixesD).coerceAtLeast(0L),
                notOuts = player.notOuts + if (batLine != null && !batLine.isOut) 1L else 0L,
                highestScore = newHighest,
                highestScoreNotOut = newHighestNotOut,
                fifties = player.fifties + if (matchBatRuns in 50L..99L) 1L else 0L,
                hundreds = player.hundreds + if (matchBatRuns >= 100L) 1L else 0L,
                inningsBowled = player.inningsBowled + if (bowlLine != null) 1L else 0L,
                ballsBowled = (player.ballsBowled + ballsBowledD).coerceAtLeast(0L),
                runsConceded = (player.runsConceded + runsConcededD).coerceAtLeast(0L),
                wickets = (player.wickets + wicketsD).coerceAtLeast(0L),
                maidens = player.maidens + (bowlLine?.maidens?.toLong() ?: 0L),
                bestBowlingWickets = if (isBetterBowling && bowlLine != null) bowlLine.wickets.toLong() else player.bestBowlingWickets,
                bestBowlingRuns = if (isBetterBowling && bowlLine != null) bowlLine.runsConceded.toLong() else player.bestBowlingRuns,
                catches = (player.catches + catchesD).coerceAtLeast(0L),
                runOuts = (player.runOuts + runOutsD).coerceAtLeast(0L),
                stumpings = (player.stumpings + stumpingsD).coerceAtLeast(0L),
                mvpPoints = max(0.0, player.mvpPoints + baseMvpD + milestoneBonus),
                recentRuns = newRecentRuns,
                shotZones = updatedZones,
                updatedAt = null
            )
            batch.set(leagueRef.collection("players").document(pid), updatedPlayer)
        }

        return match.copy(
            mvpPlayerId = bestMvpId,
            mvpPlayerName = bestMvpName
        )
    }

    private fun generateJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }
}
