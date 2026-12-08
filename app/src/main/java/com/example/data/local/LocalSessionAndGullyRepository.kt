package com.example.data.local

import android.content.Context
import com.example.data.model.FormatPreset
import com.example.data.model.InningsDoc
import com.example.data.model.League
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.data.model.Team
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryInput
import com.example.domain.DeliveryOutcome
import com.example.domain.PlayerDelta
import com.example.data.local.room.RoomMatchCacheRepository
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

enum class AuthMethodType(val wire: String) {
    GOOGLE("google"),
    OTP_LOCAL("otp_local");

    companion object {
        fun fromWire(value: String): AuthMethodType =
            entries.firstOrNull { it.wire == value } ?: OTP_LOCAL
    }
}

data class LocalUserProfile(
    val uid: String = "",
    val authMethod: AuthMethodType = AuthMethodType.OTP_LOCAL,
    val fullName: String = "",
    val age: Int = 22,
    val contactPhone: String = "",
    val email: String = "",
    val preferredRole: PlayerRole = PlayerRole.ALL_ROUNDER,
    val isBeginnerMode: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class SavedSquadPlayer(
    val id: String = "sp_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val role: PlayerRole = PlayerRole.ALL_ROUNDER
)

data class SavedTeamSquad(
    val id: String = "sq_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val shortCode: String,
    val colorHex: String = "#10E88A",
    val players: List<SavedSquadPlayer> = emptyList(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class GullyMatchRules(
    val matchTitle: String = "Sunday Pickup Match",
    val teamAName: String = "Sunday Strikers",
    val teamAShort: String = "SUN",
    val teamBName: String = "Gully Titans",
    val teamBShort: String = "GUL",
    val oversPerInnings: Int = 6,
    val ballsPerOver: Int = 6,
    val playersPerSide: Int = 6,
    val singleBatterSoloMode: Boolean = false,
    val lastManBatting: Boolean = true,
    val allowConsecutiveBowler: Boolean = true,
    val declaredOneRunWallEnabled: Boolean = true,
    val wideRuns: Int = 1,
    val noBallRuns: Int = 1,
    val rebowlExtras: Boolean = true,
    val tossWinnerSide: String = "A", // "A" or "B"
    val tossDecision: String = "bat", // "bat" or "bowl"
    val teamAPlayerNames: List<String> = emptyList(),
    val teamBPlayerNames: List<String> = emptyList(),
    val teamAPlayerRoles: List<PlayerRole> = emptyList(),
    val teamBPlayerRoles: List<PlayerRole> = emptyList()
)

data class GullyMatchBundle(
    val league: League,
    val match: Match,
    val innings1: InningsDoc,
    val innings2: InningsDoc? = null,
    val teams: List<Team>,
    val players: List<Player>,
    val allowConsecutiveBowler: Boolean = true,
    val singleBatterSoloMode: Boolean = false,
    val declaredOneRunWallEnabled: Boolean = true
)

class LocalSessionAndGullyRepository private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val roomCacheRepository: RoomMatchCacheRepository = RoomMatchCacheRepository.getInstance(context)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activeOtpSession = MutableStateFlow<LocalUserProfile?>(loadActiveOtpSession())
    val activeOtpSession: StateFlow<LocalUserProfile?> = _activeOtpSession.asStateFlow()

    private val _beginnerModeEnabled = MutableStateFlow(loadBeginnerModePref())
    val beginnerModeEnabled: StateFlow<Boolean> = _beginnerModeEnabled.asStateFlow()

    private val _guidedScoringCompleted = MutableStateFlow(prefs.getBoolean(KEY_GUIDED_SCORING_COMPLETED, false))
    val guidedScoringCompleted: StateFlow<Boolean> = _guidedScoringCompleted.asStateFlow()

    private val _themeMode = MutableStateFlow(loadThemeModePref())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _soundCuesEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOUND_CUES, true))
    val soundCuesEnabled: StateFlow<Boolean> = _soundCuesEnabled.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _minimalMotionEnabled = MutableStateFlow(prefs.getBoolean(KEY_MINIMAL_MOTION, false))
    val minimalMotionEnabled: StateFlow<Boolean> = _minimalMotionEnabled.asStateFlow()

    private val _gullyMatches = MutableStateFlow<List<GullyMatchBundle>>(loadAllGullyMatches())
    val gullyMatches: StateFlow<List<GullyMatchBundle>> = _gullyMatches.asStateFlow()

    private val _archivedMatchIds = MutableStateFlow<Set<String>>(loadArchivedMatchIds())
    val archivedMatchIds: StateFlow<Set<String>> = _archivedMatchIds.asStateFlow()

    private val _savedSquads = MutableStateFlow<List<SavedTeamSquad>>(loadSavedSquads())
    val savedSquads: StateFlow<List<SavedTeamSquad>> = _savedSquads.asStateFlow()

    private val pendingOtpByPhone = mutableMapOf<String, String>()

    init {
        ioScope.launch {
            val roomBundles = roomCacheRepository.getAllCachedBundlesOnce(onlyGully = true)
            if (roomBundles.isNotEmpty() && _gullyMatches.value.isEmpty()) {
                _gullyMatches.value = roomBundles
            } else {
                _gullyMatches.value.forEach { b ->
                    roomCacheRepository.cacheMatchBundle(b, isLocalGully = true, isPendingCloudSync = false)
                }
            }
        }
    }

    fun generateLocalOtp(rawPhone: String): Result<String> {
        val cleanPhone = rawPhone.filter { it.isDigit() || it == '+' }.trim()
        if (cleanPhone.count { it.isDigit() } < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid mobile / contact number (at least 6 digits)"))
        }
        val otp = (100000 + Random.nextInt(900000)).toString()
        pendingOtpByPhone[cleanPhone] = otp
        return Result.success(otp)
    }

    fun verifyLocalOtp(rawPhone: String, enteredOtp: String): Result<LocalUserProfile?> {
        val cleanPhone = rawPhone.filter { it.isDigit() || it == '+' }.trim()
        val cleanOtp = enteredOtp.trim()
        val expected = pendingOtpByPhone[cleanPhone]
        if (cleanOtp.length != 6 || !cleanOtp.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter the 6-digit OTP code"))
        }
        if (expected != null && expected != cleanOtp) {
            return Result.failure(IllegalArgumentException("Incorrect 6-digit OTP. Check the verification banner above."))
        }
        pendingOtpByPhone.remove(cleanPhone)
        val existingProfile = loadProfileByPhone(cleanPhone)
        if (existingProfile != null) {
            saveActiveOtpSession(existingProfile)
            _activeOtpSession.value = existingProfile
        }
        return Result.success(existingProfile)
    }

    fun saveAndActivateOtpProfile(
        contactPhone: String,
        fullName: String,
        age: Int,
        email: String,
        preferredRole: PlayerRole,
        isBeginnerMode: Boolean
    ): Result<LocalUserProfile> {
        val cleanPhone = contactPhone.filter { it.isDigit() || it == '+' }.trim()
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your name"))
        }
        if (age !in 5..99) {
            return Result.failure(IllegalArgumentException("Please enter a valid age (5–99)"))
        }
        if (cleanPhone.count { it.isDigit() } < 6) {
            return Result.failure(IllegalArgumentException("Please enter a valid contact number"))
        }
        if (cleanEmail.isNotBlank() && (!cleanEmail.contains("@") || !cleanEmail.contains("."))) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address"))
        }

        val existing = loadProfileByPhone(cleanPhone)
        val uid = existing?.uid ?: "otp_${cleanPhone.filter { it.isDigit() }.takeLast(10)}"
        val profile = LocalUserProfile(
            uid = uid,
            authMethod = AuthMethodType.OTP_LOCAL,
            fullName = cleanName,
            age = age,
            contactPhone = cleanPhone,
            email = cleanEmail,
            preferredRole = preferredRole,
            isBeginnerMode = isBeginnerMode,
            createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis()
        )
        saveProfileByPhone(profile)
        saveActiveOtpSession(profile)
        setBeginnerMode(isBeginnerMode)
        _activeOtpSession.value = profile
        return Result.success(profile)
    }

    fun updateActiveProfileDetails(
        fullName: String,
        age: Int,
        contactPhone: String,
        email: String,
        preferredRole: PlayerRole
    ): Result<LocalUserProfile> {
        val current = _activeOtpSession.value ?: LocalUserProfile(
            uid = "local_user_${UUID.randomUUID().toString().take(8)}",
            authMethod = AuthMethodType.GOOGLE
        )
        val updated = current.copy(
            fullName = fullName.trim().ifBlank { current.fullName.ifBlank { "Cricketer" } },
            age = age.coerceIn(5, 99),
            contactPhone = contactPhone.trim(),
            email = email.trim(),
            preferredRole = preferredRole
        )
        if (updated.contactPhone.isNotBlank()) {
            saveProfileByPhone(updated)
        }
        saveActiveOtpSession(updated)
        _activeOtpSession.value = updated
        return Result.success(updated)
    }

    fun setBeginnerMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BEGINNER_MODE, enabled).apply()
        _beginnerModeEnabled.value = enabled
        _activeOtpSession.value?.let { session ->
            val updated = session.copy(isBeginnerMode = enabled)
            saveActiveOtpSession(updated)
            _activeOtpSession.value = updated
        }
    }

    fun setGuidedScoringCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_GUIDED_SCORING_COMPLETED, completed).apply()
        _guidedScoringCompleted.value = completed
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.wireValue).apply()
        _themeMode.value = mode
    }

    fun setSoundCuesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_CUES, enabled).apply()
        _soundCuesEnabled.value = enabled
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _hapticsEnabled.value = enabled
    }

    fun setMinimalMotionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MINIMAL_MOTION, enabled).apply()
        _minimalMotionEnabled.value = enabled
    }

    fun signOutOtpSession() {
        prefs.edit().remove(KEY_ACTIVE_OTP_PROFILE).apply()
        _activeOtpSession.value = null
    }

    // --- Gully & Sunday Pickup Match Creation and Scoring ---

    fun createQuickGullyMatch(
        rules: GullyMatchRules,
        scorerUid: String,
        scorerName: String
    ): GullyMatchBundle {
        val matchId = "gully_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}"
        val leagueId = GULLY_LOCAL_LEAGUE_ID
        val now = Timestamp.now()

        val teamAId = "${matchId}_teamA"
        val teamBId = "${matchId}_teamB"
        val cleanTeamA = rules.teamAName.trim().ifBlank { "Sunday Strikers" }
        val cleanTeamB = rules.teamBName.trim().ifBlank { "Gully Titans" }
        val shortA = rules.teamAShort.trim().uppercase().ifBlank { cleanTeamA.take(3).uppercase() }.take(4)
        val shortB = rules.teamBShort.trim().uppercase().ifBlank { cleanTeamB.take(3).uppercase() }.take(4)

        val teamA = Team(
            id = teamAId,
            leagueId = leagueId,
            ownerId = scorerUid,
            memberUids = listOf(scorerUid),
            name = cleanTeamA,
            shortCode = shortA,
            colorHex = "#10E88A",
            createdAt = now,
            updatedAt = now
        )
        val teamB = Team(
            id = teamBId,
            leagueId = leagueId,
            ownerId = scorerUid,
            memberUids = listOf(scorerUid),
            name = cleanTeamB,
            shortCode = shortB,
            colorHex = "#38BDF8",
            createdAt = now,
            updatedAt = now
        )

        val countPerSide = rules.playersPerSide.coerceIn(2, 15)
        val defaultANames = if (rules.teamAPlayerNames.size >= countPerSide) {
            rules.teamAPlayerNames.take(countPerSide)
        } else {
            (1..countPerSide).map { idx ->
                rules.teamAPlayerNames.getOrNull(idx - 1)?.takeIf { it.isNotBlank() }
                    ?: "$shortA Player $idx"
            }
        }
        val defaultBNames = if (rules.teamBPlayerNames.size >= countPerSide) {
            rules.teamBPlayerNames.take(countPerSide)
        } else {
            (1..countPerSide).map { idx ->
                rules.teamBPlayerNames.getOrNull(idx - 1)?.takeIf { it.isNotBlank() }
                    ?: "$shortB Player $idx"
            }
        }

        val playersA = defaultANames.mapIndexed { idx, pName ->
            val roleWire = rules.teamAPlayerRoles.getOrNull(idx)?.wireValue
                ?: if (idx == 0) PlayerRole.BATTER.wireValue else PlayerRole.ALL_ROUNDER.wireValue
            Player(
                id = "${teamAId}_p${idx + 1}",
                leagueId = leagueId,
                teamId = teamAId,
                ownerId = scorerUid,
                memberUids = listOf(scorerUid),
                name = pName,
                role = roleWire,
                createdAt = now,
                updatedAt = now
            )
        }
        val playersB = defaultBNames.mapIndexed { idx, pName ->
            val roleWire = rules.teamBPlayerRoles.getOrNull(idx)?.wireValue
                ?: if (idx == 0) PlayerRole.BOWLER.wireValue else PlayerRole.ALL_ROUNDER.wireValue
            Player(
                id = "${teamBId}_p${idx + 1}",
                leagueId = leagueId,
                teamId = teamBId,
                ownerId = scorerUid,
                memberUids = listOf(scorerUid),
                name = pName,
                role = roleWire,
                createdAt = now,
                updatedAt = now
            )
        }

        val tossWinnerId = if (rules.tossWinnerSide == "B") teamBId else teamAId
        val battingFirstTeam = if ((tossWinnerId == teamAId && rules.tossDecision == "bat") ||
            (tossWinnerId == teamBId && rules.tossDecision == "bowl")
        ) teamA else teamB
        val bowlingFirstTeam = if (battingFirstTeam.id == teamAId) teamB else teamA

        val firstBattingSquad = if (battingFirstTeam.id == teamAId) playersA else playersB
        val firstBowlingSquad = if (bowlingFirstTeam.id == teamAId) playersA else playersB

        val strikerId = firstBattingSquad.first().id
        val nonStrikerId = if (rules.singleBatterSoloMode) "" else firstBattingSquad.getOrNull(1)?.id.orEmpty()
        val bowlerId = firstBowlingSquad.first().id

        val league = League(
            id = leagueId,
            ownerId = scorerUid,
            name = rules.matchTitle.ifBlank { "Gully & Sunday Cricket" },
            season = "Sunday Pickup",
            joinCode = "GULLY",
            formatPreset = FormatPreset.CUSTOM.wireValue,
            oversPerInnings = rules.oversPerInnings.toLong().coerceIn(1L, 50L),
            ballsPerOver = rules.ballsPerOver.toLong().coerceIn(4L, 8L),
            playersPerSide = countPerSide.toLong(),
            lastManBatting = rules.lastManBatting || rules.singleBatterSoloMode,
            wideRuns = rules.wideRuns.toLong().coerceIn(0L, 5L),
            noBallRuns = rules.noBallRuns.toLong().coerceIn(0L, 5L),
            rebowlExtras = rules.rebowlExtras,
            memberUids = listOf(scorerUid),
            scorerUids = listOf(scorerUid),
            activeScorerUid = scorerUid,
            activeScorerName = scorerName.ifBlank { "Scorer" },
            teamIds = listOf(teamAId, teamBId),
            playerIds = (playersA + playersB).map { it.id },
            matchIds = listOf(matchId),
            createdAt = now,
            updatedAt = now
        )

        val match = Match(
            id = matchId,
            leagueId = leagueId,
            ownerId = scorerUid,
            memberUids = listOf(scorerUid),
            teamAId = teamAId,
            teamBId = teamBId,
            teamAName = cleanTeamA,
            teamBName = cleanTeamB,
            teamAShort = shortA,
            teamBShort = shortB,
            status = MatchStatus.LIVE.wireValue,
            oversPerInnings = league.oversPerInnings,
            ballsPerOver = league.ballsPerOver,
            playersPerSide = league.playersPerSide,
            lastManBatting = league.lastManBatting,
            wideRuns = league.wideRuns,
            noBallRuns = league.noBallRuns,
            rebowlExtras = league.rebowlExtras,
            tossWinnerTeamId = tossWinnerId,
            tossDecision = rules.tossDecision,
            currentInnings = 1L,
            battingTeamId = battingFirstTeam.id,
            bowlingTeamId = bowlingFirstTeam.id,
            strikerId = strikerId,
            nonStrikerId = nonStrikerId,
            bowlerId = bowlerId,
            isFreeHit = false,
            targetRuns = 0L,
            innings1Runs = 0L,
            innings1Wickets = 0L,
            innings1LegalBalls = 0L,
            innings1TeamId = battingFirstTeam.id,
            innings2Runs = 0L,
            innings2Wickets = 0L,
            innings2LegalBalls = 0L,
            innings2TeamId = bowlingFirstTeam.id,
            activeScorerUid = scorerUid,
            activeScorerName = scorerName.ifBlank { "Scorer" },
            createdAt = now,
            updatedAt = now
        )

        val innings1 = InningsDoc(
            id = "1",
            leagueId = leagueId,
            matchId = matchId,
            ownerId = scorerUid,
            inningsNumber = 1L,
            battingTeamId = battingFirstTeam.id,
            bowlingTeamId = bowlingFirstTeam.id,
            createdAt = now,
            updatedAt = now
        )

        val bundle = GullyMatchBundle(
            league = league,
            match = match,
            innings1 = innings1,
            innings2 = null,
            teams = listOf(teamA, teamB),
            players = playersA + playersB,
            allowConsecutiveBowler = rules.allowConsecutiveBowler,
            singleBatterSoloMode = rules.singleBatterSoloMode,
            declaredOneRunWallEnabled = rules.declaredOneRunWallEnabled
        )
        upsertBundle(bundle)
        return bundle
    }

    fun getBundle(matchId: String): GullyMatchBundle? =
        _gullyMatches.value.firstOrNull { it.match.id == matchId }

    fun scoreGullyBall(matchId: String, input: DeliveryInput, scorerName: String): Result<DeliveryOutcome> {
        val bundle = getBundle(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val currentMatch = bundle.match
        val activeInnings = if (currentMatch.currentInnings == 1L) bundle.innings1 else bundle.innings2
            ?: return Result.failure(IllegalStateException("Innings not ready"))
        val playersById = bundle.players.associateBy { it.id }

        val outcome = CricketScoringEngine.applyDelivery(
            match = currentMatch,
            innings = activeInnings,
            playersById = playersById,
            input = input
        )

        val updatedPlayers = applyDeltasToPlayers(
            players = bundle.players,
            deltas = outcome.playerDeltas,
            matchCompleted = outcome.matchCompleted,
            innings1 = if (activeInnings.inningsNumber == 1L) outcome.updatedInnings else bundle.innings1,
            innings2 = if (activeInnings.inningsNumber == 2L) outcome.updatedInnings else bundle.innings2,
            ballsPerOver = currentMatch.ballsPerOver.toInt()
        )

        var updatedMatch = outcome.updatedMatch.copy(
            activeScorerName = scorerName.ifBlank { currentMatch.activeScorerName },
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

        val updatedBundle = bundle.copy(
            match = updatedMatch,
            innings1 = if (activeInnings.inningsNumber == 1L) outcome.updatedInnings else bundle.innings1,
            innings2 = if (activeInnings.inningsNumber == 2L) outcome.updatedInnings else bundle.innings2,
            players = updatedPlayers
        )
        upsertBundle(updatedBundle)
        return Result.success(outcome.copy(updatedMatch = updatedMatch))
    }

    fun undoGullyBall(matchId: String): Result<Unit> {
        val bundle = getBundle(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val currentMatch = bundle.match
        val activeInnings = if (currentMatch.currentInnings == 1L) bundle.innings1 else bundle.innings2
            ?: return Result.failure(IllegalStateException("Nothing to undo"))
        val undo = CricketScoringEngine.undoLastDelivery(currentMatch, activeInnings)
            ?: return Result.failure(IllegalStateException("No deliveries to undo in this innings"))

        val updatedPlayers = applyDeltasToPlayers(
            players = bundle.players,
            deltas = undo.playerDeltas,
            matchCompleted = false,
            innings1 = bundle.innings1,
            innings2 = bundle.innings2,
            ballsPerOver = currentMatch.ballsPerOver.toInt()
        )

        val updatedBundle = bundle.copy(
            match = undo.updatedMatch.copy(updatedAt = Timestamp.now()),
            innings1 = if (activeInnings.inningsNumber == 1L) undo.updatedInnings else bundle.innings1,
            innings2 = if (activeInnings.inningsNumber == 2L) undo.updatedInnings else bundle.innings2,
            players = updatedPlayers
        )
        upsertBundle(updatedBundle)
        return Result.success(Unit)
    }

    fun renameGullyPlayer(matchId: String, playerId: String, newName: String): Result<Unit> {
        val cleanName = newName.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Player name cannot be empty"))
        }
        val bundle = getBundle(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val updatedPlayers = bundle.players.map { p ->
            if (p.id == playerId) p.copy(name = cleanName, updatedAt = Timestamp.now()) else p
        }
        upsertBundle(bundle.copy(players = updatedPlayers))
        return Result.success(Unit)
    }

    fun renameGullyTeam(matchId: String, teamId: String, newName: String, newShortCode: String): Result<Unit> {
        val cleanName = newName.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Team name cannot be empty"))
        }
        val cleanShort = newShortCode.trim().uppercase().ifBlank { cleanName.take(3).uppercase() }.take(4)
        val bundle = getBundle(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val updatedTeams = bundle.teams.map { t ->
            if (t.id == teamId) t.copy(name = cleanName, shortCode = cleanShort, updatedAt = Timestamp.now()) else t
        }
        val updatedMatch = if (bundle.match.teamAId == teamId) {
            bundle.match.copy(teamAName = cleanName, teamAShort = cleanShort)
        } else if (bundle.match.teamBId == teamId) {
            bundle.match.copy(teamBName = cleanName, teamBShort = cleanShort)
        } else {
            bundle.match
        }
        upsertBundle(bundle.copy(teams = updatedTeams, match = updatedMatch))
        return Result.success(Unit)
    }

    fun addGullyPlayerMidMatch(matchId: String, teamId: String, name: String, role: PlayerRole): Result<Player> {
        val cleanName = name.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter player's name"))
        }
        val bundle = getBundle(matchId) ?: return Result.failure(IllegalStateException("Match not found"))
        val newPlayer = Player(
            id = "${teamId}_p${bundle.players.size + 1}_${Random.nextInt(10, 99)}",
            leagueId = bundle.league.id,
            teamId = teamId,
            ownerId = bundle.league.ownerId,
            memberUids = bundle.league.memberUids,
            name = cleanName,
            role = role.wireValue,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val nextPlayers = bundle.players + newPlayer
        val teamCount = nextPlayers.count { it.teamId == teamId }.toLong()
        val nextPlayersPerSide = max(bundle.match.playersPerSide, teamCount)
        upsertBundle(
            bundle.copy(
                players = nextPlayers,
                league = bundle.league.copy(
                    playersPerSide = nextPlayersPerSide,
                    playerIds = nextPlayers.map { it.id }
                ),
                match = bundle.match.copy(playersPerSide = nextPlayersPerSide)
            )
        )
        return Result.success(newPlayer)
    }

    fun updateGullyCreasePlayers(
        matchId: String,
        strikerId: String? = null,
        nonStrikerId: String? = null,
        bowlerId: String? = null,
        swapEnds: Boolean = false
    ) {
        val bundle = getBundle(matchId) ?: return
        val m = bundle.match
        val nextStriker = if (swapEnds && m.nonStrikerId.isNotBlank()) m.nonStrikerId else (strikerId ?: m.strikerId)
        val nextNonStriker = if (swapEnds && m.nonStrikerId.isNotBlank()) m.strikerId else (nonStrikerId ?: m.nonStrikerId)
        val nextBowler = bowlerId ?: m.bowlerId
        upsertBundle(
            bundle.copy(
                match = m.copy(
                    strikerId = nextStriker,
                    nonStrikerId = nextNonStriker,
                    bowlerId = nextBowler,
                    updatedAt = Timestamp.now()
                )
            )
        )
    }

    fun startGullySecondInnings(
        matchId: String,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String
    ) {
        val bundle = getBundle(matchId) ?: return
        val m = bundle.match
        val now = Timestamp.now()
        val innings2 = InningsDoc(
            id = "2",
            leagueId = m.leagueId,
            matchId = m.id,
            ownerId = m.ownerId,
            inningsNumber = 2L,
            battingTeamId = m.innings2TeamId,
            bowlingTeamId = m.innings1TeamId,
            createdAt = now,
            updatedAt = now
        )
        val updatedMatch = m.copy(
            status = MatchStatus.LIVE.wireValue,
            currentInnings = 2L,
            battingTeamId = m.innings2TeamId,
            bowlingTeamId = m.innings1TeamId,
            strikerId = strikerId,
            nonStrikerId = if (bundle.singleBatterSoloMode) "" else nonStrikerId,
            bowlerId = bowlerId,
            isFreeHit = false,
            targetRuns = m.innings1Runs + 1L,
            partnershipRuns = 0L,
            partnershipBalls = 0L,
            updatedAt = now
        )
        upsertBundle(bundle.copy(match = updatedMatch, innings2 = innings2))
    }

    fun endGullyInningsEarly(matchId: String) {
        val bundle = getBundle(matchId) ?: return
        val m = bundle.match
        val now = Timestamp.now()
        if (m.currentInnings == 1L) {
            upsertBundle(
                bundle.copy(
                    innings1 = bundle.innings1.copy(isCompleted = true, updatedAt = now),
                    match = m.copy(status = MatchStatus.INNINGS_BREAK.wireValue, isFreeHit = false, updatedAt = now)
                )
            )
        } else {
            val maxWkts = if (m.isSuperOver) 2L else CricketScoringEngine.maxWickets(m.playersPerSide, m.lastManBatting)
            val (winnerId, resultText) = CricketScoringEngine.computeMatchResult(
                match = m,
                innings1Runs = m.innings1Runs,
                innings2Runs = m.innings2Runs,
                innings2Wickets = m.innings2Wickets,
                maxWickets = maxWkts
            )
            val topMvp = bundle.players.maxByOrNull { it.mvpPoints }
            upsertBundle(
                bundle.copy(
                    innings2 = bundle.innings2?.copy(isCompleted = true, updatedAt = now),
                    match = m.copy(
                        status = MatchStatus.COMPLETED.wireValue,
                        isFreeHit = false,
                        winnerTeamId = winnerId,
                        resultText = resultText,
                        mvpPlayerId = topMvp?.id.orEmpty(),
                        mvpPlayerName = topMvp?.name.orEmpty(),
                        updatedAt = now
                    )
                )
            )
        }
    }

    fun applyGullyDlsTarget(matchId: String, revisedTarget: Long, revisedOvers: Long) {
        val bundle = getBundle(matchId) ?: return
        val m = bundle.match
        val orig = if (m.dlsOriginalOvers > 0L) m.dlsOriginalOvers else m.oversPerInnings
        val safeRevOvers = revisedOvers.coerceIn(1L, orig)
        val updatedMatch = m.copy(
            targetRuns = revisedTarget.coerceAtLeast(1L),
            oversPerInnings = safeRevOvers,
            dlsApplied = true,
            dlsOriginalOvers = orig,
            dlsRevisedOvers = safeRevOvers,
            updatedAt = Timestamp.now()
        )
        upsertBundle(bundle.copy(match = updatedMatch))
    }

    fun startGullySuperOver(
        matchId: String,
        strikerId: String,
        nonStrikerId: String,
        bowlerId: String
    ) {
        val bundle = getBundle(matchId) ?: return
        val m = bundle.match
        val now = Timestamp.now()
        val battingFirstSo = m.innings2TeamId.ifBlank { m.teamBId }
        val bowlingFirstSo = m.innings1TeamId.ifBlank { m.teamAId }
        val innings1 = InningsDoc(
            id = "1",
            leagueId = m.leagueId,
            matchId = m.id,
            ownerId = m.ownerId,
            inningsNumber = 1L,
            battingTeamId = battingFirstSo,
            bowlingTeamId = bowlingFirstSo,
            createdAt = now,
            updatedAt = now
        )
        val updatedMatch = m.copy(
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
            nonStrikerId = if (bundle.singleBatterSoloMode) "" else nonStrikerId,
            bowlerId = bowlerId,
            isFreeHit = false,
            targetRuns = 0L,
            partnershipRuns = 0L,
            partnershipBalls = 0L,
            winnerTeamId = "",
            resultText = "",
            isSuperOver = true,
            superOverSourceResult = m.resultText.ifBlank { "Match Tied" },
            dlsApplied = false,
            updatedAt = now
        )
        upsertBundle(bundle.copy(match = updatedMatch, innings1 = innings1, innings2 = null))
    }

    fun deleteGullyMatch(matchId: String) {
        val next = _gullyMatches.value.filterNot { it.match.id == matchId }
        _gullyMatches.value = next
        persistAllGullyMatches(next)
        unarchiveMatch(matchId)
        ioScope.launch {
            roomCacheRepository.deleteCachedMatch(matchId)
        }
    }

    fun archiveMatch(matchId: String) {
        if (matchId.isBlank()) return
        val next = _archivedMatchIds.value + matchId
        _archivedMatchIds.value = next
        saveArchivedMatchIds(next)
    }

    fun unarchiveMatch(matchId: String) {
        if (matchId.isBlank()) return
        val next = _archivedMatchIds.value - matchId
        _archivedMatchIds.value = next
        saveArchivedMatchIds(next)
    }

    fun toggleArchiveMatch(matchId: String): Boolean {
        if (matchId.isBlank()) return false
        return if (matchId in _archivedMatchIds.value) {
            unarchiveMatch(matchId)
            false
        } else {
            archiveMatch(matchId)
            true
        }
    }

    fun isMatchArchived(matchId: String): Boolean = matchId in _archivedMatchIds.value

    fun importOfflineQrSnapshot(
        snapshot: com.example.domain.OfflineMatchSnapshot,
        viewerUid: String
    ): GullyMatchBundle {
        val existing = getBundle(snapshot.matchId)
        val now = Timestamp.now()
        val leagueId = GULLY_LOCAL_LEAGUE_ID
        val teamAId = existing?.match?.teamAId ?: "${snapshot.matchId}_teamA"
        val teamBId = existing?.match?.teamBId ?: "${snapshot.matchId}_teamB"

        val teamA = existing?.teams?.firstOrNull { it.id == teamAId } ?: Team(
            id = teamAId,
            leagueId = leagueId,
            ownerId = viewerUid,
            memberUids = listOf(viewerUid),
            name = snapshot.teamAName,
            shortCode = snapshot.teamAShort,
            colorHex = "#10E88A",
            createdAt = now,
            updatedAt = now
        )
        val teamB = existing?.teams?.firstOrNull { it.id == teamBId } ?: Team(
            id = teamBId,
            leagueId = leagueId,
            ownerId = viewerUid,
            memberUids = listOf(viewerUid),
            name = snapshot.teamBName,
            shortCode = snapshot.teamBShort,
            colorHex = "#38BDF8",
            createdAt = now,
            updatedAt = now
        )

        val battingTeamId = if (snapshot.currentInnings == 1) teamAId else teamBId
        val bowlingTeamId = if (snapshot.currentInnings == 1) teamBId else teamAId

        val strikerId = snapshot.striker?.id?.takeIf { it.isNotBlank() } ?: "${battingTeamId}_str"
        val nonStrikerId = snapshot.nonStriker?.id?.takeIf { it.isNotBlank() } ?: "${battingTeamId}_nst"
        val bowlerId = snapshot.bowler?.id?.takeIf { it.isNotBlank() } ?: "${bowlingTeamId}_bwl"

        val syncedPlayers = mutableListOf<Player>()
        snapshot.striker?.let { s ->
            syncedPlayers.add(
                Player(
                    id = strikerId,
                    leagueId = leagueId,
                    teamId = battingTeamId,
                    ownerId = viewerUid,
                    memberUids = listOf(viewerUid),
                    name = s.name,
                    runs = s.runs.toLong(),
                    ballsFaced = s.balls.toLong(),
                    fours = s.fours.toLong(),
                    sixes = s.sixes.toLong(),
                    highestScore = s.runs.toLong(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        snapshot.nonStriker?.let { ns ->
            syncedPlayers.add(
                Player(
                    id = nonStrikerId,
                    leagueId = leagueId,
                    teamId = battingTeamId,
                    ownerId = viewerUid,
                    memberUids = listOf(viewerUid),
                    name = ns.name,
                    runs = ns.runs.toLong(),
                    ballsFaced = ns.balls.toLong(),
                    fours = ns.fours.toLong(),
                    sixes = ns.sixes.toLong(),
                    highestScore = ns.runs.toLong(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        snapshot.bowler?.let { bw ->
            syncedPlayers.add(
                Player(
                    id = bowlerId,
                    leagueId = leagueId,
                    teamId = bowlingTeamId,
                    ownerId = viewerUid,
                    memberUids = listOf(viewerUid),
                    name = bw.name,
                    ballsBowled = bw.legalBalls.toLong(),
                    runsConceded = bw.runsConceded.toLong(),
                    wickets = bw.wickets.toLong(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val mergedPlayers = if (existing != null) {
            val byId = existing.players.associateBy { it.id }.toMutableMap()
            syncedPlayers.forEach { sp -> byId[sp.id] = sp }
            byId.values.toList()
        } else {
            syncedPlayers
        }

        val reconstructedBalls = snapshot.recentBalls.mapIndexed { idx, chip ->
            mapOf<String, Any>(
                "seq" to (idx + 1).toLong(),
                "overNumber" to 0L,
                "ballInOver" to (idx + 1).toLong(),
                "strikerId" to strikerId,
                "strikerName" to (snapshot.striker?.name ?: "Batter"),
                "nonStrikerId" to nonStrikerId,
                "nonStrikerName" to (snapshot.nonStriker?.name ?: "Partner"),
                "bowlerId" to bowlerId,
                "bowlerName" to (snapshot.bowler?.name ?: "Bowler"),
                "runsOffBat" to chip.runsOffBat.toLong(),
                "extraRuns" to chip.extraRuns.toLong(),
                "totalRuns" to (chip.runsOffBat + chip.extraRuns).toLong(),
                "extraType" to chip.extraType,
                "isLegalDelivery" to (chip.extraType == "none" || chip.extraType == "bye" || chip.extraType == "leg_bye"),
                "isWicket" to chip.isWicket,
                "wicketType" to if (chip.isWicket) "bowled" else "none",
                "dismissedPlayerId" to if (chip.isWicket) strikerId else "",
                "dismissedPlayerName" to if (chip.isWicket) (snapshot.striker?.name ?: "") else "",
                "fielderId" to "",
                "fielderName" to "",
                "shotZone" to -1L,
                "isFreeHitDelivery" to false,
                "commentary" to chip.commentary,
                "timestampMs" to System.currentTimeMillis()
            )
        }

        val inn1 = InningsDoc(
            id = "1",
            leagueId = leagueId,
            matchId = snapshot.matchId,
            ownerId = viewerUid,
            inningsNumber = 1L,
            battingTeamId = teamAId,
            bowlingTeamId = teamBId,
            totalRuns = snapshot.innings1Runs,
            wickets = snapshot.innings1Wickets,
            legalBalls = snapshot.innings1Balls,
            isCompleted = snapshot.currentInnings == 2 || snapshot.status == MatchStatus.COMPLETED.wireValue,
            balls = if (snapshot.currentInnings == 1) reconstructedBalls else existing?.innings1?.balls.orEmpty(),
            createdAt = now,
            updatedAt = now
        )

        val inn2 = if (snapshot.currentInnings == 2 || snapshot.innings2Balls > 0 || snapshot.innings2Runs > 0) {
            InningsDoc(
                id = "2",
                leagueId = leagueId,
                matchId = snapshot.matchId,
                ownerId = viewerUid,
                inningsNumber = 2L,
                battingTeamId = teamBId,
                bowlingTeamId = teamAId,
                totalRuns = snapshot.innings2Runs,
                wickets = snapshot.innings2Wickets,
                legalBalls = snapshot.innings2Balls,
                isCompleted = snapshot.status == MatchStatus.COMPLETED.wireValue,
                balls = if (snapshot.currentInnings == 2) reconstructedBalls else existing?.innings2?.balls.orEmpty(),
                createdAt = now,
                updatedAt = now
            )
        } else null

        val league = League(
            id = leagueId,
            name = snapshot.matchTitle,
            season = "Offline QR Sync",
            formatPreset = FormatPreset.CUSTOM.wireValue,
            oversPerInnings = snapshot.oversPerInnings.toLong(),
            ballsPerOver = snapshot.ballsPerOver.toLong(),
            playersPerSide = 6L,
            ownerId = viewerUid,
            memberUids = listOf(viewerUid),
            scorerUids = listOf(viewerUid),
            activeScorerUid = viewerUid,
            activeScorerName = snapshot.coachScorerName,
            createdAt = now,
            updatedAt = now
        )

        val match = Match(
            id = snapshot.matchId,
            leagueId = leagueId,
            ownerId = viewerUid,
            memberUids = listOf(viewerUid),
            teamAId = teamAId,
            teamAName = snapshot.teamAName,
            teamAShort = snapshot.teamAShort,
            teamBId = teamBId,
            teamBName = snapshot.teamBName,
            teamBShort = snapshot.teamBShort,
            status = snapshot.status,
            oversPerInnings = snapshot.oversPerInnings.toLong(),
            ballsPerOver = snapshot.ballsPerOver.toLong(),
            currentInnings = snapshot.currentInnings.toLong(),
            battingTeamId = battingTeamId,
            bowlingTeamId = bowlingTeamId,
            strikerId = if (snapshot.striker != null) strikerId else "",
            nonStrikerId = if (snapshot.nonStriker != null) nonStrikerId else "",
            bowlerId = if (snapshot.bowler != null) bowlerId else "",
            isFreeHit = snapshot.isFreeHit,
            targetRuns = snapshot.targetRuns,
            innings1Runs = snapshot.innings1Runs,
            innings1Wickets = snapshot.innings1Wickets,
            innings1LegalBalls = snapshot.innings1Balls,
            innings1TeamId = teamAId,
            innings2Runs = snapshot.innings2Runs,
            innings2Wickets = snapshot.innings2Wickets,
            innings2LegalBalls = snapshot.innings2Balls,
            innings2TeamId = teamBId,
            partnershipRuns = snapshot.partnershipRuns,
            partnershipBalls = snapshot.partnershipBalls,
            resultText = snapshot.resultText,
            activeScorerUid = viewerUid,
            activeScorerName = snapshot.coachScorerName,
            createdAt = now,
            updatedAt = now
        )

        val bundle = GullyMatchBundle(
            league = league,
            match = match,
            innings1 = inn1,
            innings2 = inn2,
            teams = listOf(teamA, teamB),
            players = mergedPlayers
        )
        upsertBundle(bundle)
        return bundle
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

            val zones = p.shotZones.toMutableMap()
            pDeltas.forEach { d ->
                d.shotZoneToIncrement?.let { z ->
                    val k = z.toString()
                    zones[k] = (zones[k] ?: 0L) + 1L
                }
                d.shotZoneToDecrement?.let { z ->
                    val k = z.toString()
                    val nv = ((zones[k] ?: 0L) - 1L).coerceAtLeast(0L)
                    if (nv == 0L) zones.remove(k) else zones[k] = nv
                }
            }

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
                mvpPoints = max(0.0, p.mvpPoints + mvpD),
                recentRuns = if (matchCompleted && batLine != null) (p.recentRuns + batLine.runs.toLong()).takeLast(10) else p.recentRuns,
                shotZones = zones
            )
        }
    }

    private fun upsertBundle(bundle: GullyMatchBundle) {
        _gullyMatches.update { current ->
            val filtered = current.filterNot { it.match.id == bundle.match.id }
            listOf(bundle) + filtered
        }
        persistAllGullyMatches(_gullyMatches.value)
        ioScope.launch {
            roomCacheRepository.cacheMatchBundle(
                bundle = bundle,
                isLocalGully = true,
                isPendingCloudSync = false
            )
        }
    }

    // --- JSON Serialization for SharedPreferences ---

    private fun loadBeginnerModePref(): Boolean =
        prefs.getBoolean(KEY_BEGINNER_MODE, true)

    private fun loadThemeModePref(): AppThemeMode =
        AppThemeMode.fromWire(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.wireValue).orEmpty())

    private fun loadArchivedMatchIds(): Set<String> {
        val raw = prefs.getString(KEY_ARCHIVED_MATCH_IDS, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).takeIf { it.isNotBlank() }
            }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun saveArchivedMatchIds(ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(KEY_ARCHIVED_MATCH_IDS, arr.toString()).apply()
    }

    private fun loadActiveOtpSession(): LocalUserProfile? {
        val raw = prefs.getString(KEY_ACTIVE_OTP_PROFILE, null) ?: return null
        return runCatching { parseProfileJson(JSONObject(raw)) }.getOrNull()
    }

    private fun saveActiveOtpSession(profile: LocalUserProfile) {
        prefs.edit().putString(KEY_ACTIVE_OTP_PROFILE, toProfileJson(profile).toString()).apply()
    }

    private fun loadProfileByPhone(phone: String): LocalUserProfile? {
        val raw = prefs.getString("$KEY_PROFILE_PREFIX$phone", null) ?: return null
        return runCatching { parseProfileJson(JSONObject(raw)) }.getOrNull()
    }

    private fun saveProfileByPhone(profile: LocalUserProfile) {
        prefs.edit().putString("$KEY_PROFILE_PREFIX${profile.contactPhone}", toProfileJson(profile).toString()).apply()
    }

    private fun toProfileJson(p: LocalUserProfile): JSONObject = JSONObject().apply {
        put("uid", p.uid)
        put("authMethod", p.authMethod.wire)
        put("fullName", p.fullName)
        put("age", p.age)
        put("contactPhone", p.contactPhone)
        put("email", p.email)
        put("preferredRole", p.preferredRole.wireValue)
        put("isBeginnerMode", p.isBeginnerMode)
        put("createdAtEpochMs", p.createdAtEpochMs)
    }

    private fun parseProfileJson(obj: JSONObject): LocalUserProfile = LocalUserProfile(
        uid = obj.optString("uid", ""),
        authMethod = AuthMethodType.fromWire(obj.optString("authMethod", "otp_local")),
        fullName = obj.optString("fullName", ""),
        age = obj.optInt("age", 22),
        contactPhone = obj.optString("contactPhone", ""),
        email = obj.optString("email", ""),
        preferredRole = PlayerRole.fromWire(obj.optString("preferredRole", "all_rounder")),
        isBeginnerMode = obj.optBoolean("isBeginnerMode", true),
        createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
    )

    private fun persistAllGullyMatches(bundles: List<GullyMatchBundle>) {
        val arr = JSONArray()
        bundles.take(30).forEach { b ->
            arr.put(serializeBundle(b))
        }
        prefs.edit().putString(KEY_GULLY_MATCHES, arr.toString()).apply()
    }

    private fun loadAllGullyMatches(): List<GullyMatchBundle> {
        val raw = prefs.getString(KEY_GULLY_MATCHES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                runCatching { deserializeBundle(arr.getJSONObject(idx)) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeBundle(b: GullyMatchBundle): JSONObject = JSONObject().apply {
        put("allowConsecutiveBowler", b.allowConsecutiveBowler)
        put("singleBatterSoloMode", b.singleBatterSoloMode)
        put("declaredOneRunWallEnabled", b.declaredOneRunWallEnabled)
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
                    put("name", t.name)
                    put("shortCode", t.shortCode)
                    put("colorHex", t.colorHex)
                }
            )
        }
        put("teams", teamsArr)
        val playersArr = JSONArray()
        b.players.forEach { p ->
            playersArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("teamId", p.teamId)
                    put("name", p.name)
                    put("role", p.role)
                    put("runs", p.runs)
                    put("ballsFaced", p.ballsFaced)
                    put("fours", p.fours)
                    put("sixes", p.sixes)
                    put("highestScore", p.highestScore)
                    put("ballsBowled", p.ballsBowled)
                    put("runsConceded", p.runsConceded)
                    put("wickets", p.wickets)
                    put("catches", p.catches)
                    put("runOuts", p.runOuts)
                    put("stumpings", p.stumpings)
                    put("mvpPoints", p.mvpPoints)
                }
            )
        }
        put("players", playersArr)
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
        val ballsArr = JSONArray()
        inn.balls.forEach { map ->
            val bObj = JSONObject()
            map.forEach { (k, v) -> bObj.put(k, v) }
            ballsArr.put(bObj)
        }
        put("balls", ballsArr)
    }

    private fun deserializeBundle(obj: JSONObject): GullyMatchBundle {
        val now = Timestamp.now()
        val mObj = obj.getJSONObject("match")
        val match = Match(
            id = mObj.optString("id"),
            leagueId = mObj.optString("leagueId", GULLY_LOCAL_LEAGUE_ID),
            ownerId = mObj.optString("ownerId"),
            memberUids = listOf(mObj.optString("ownerId")),
            teamAId = mObj.optString("teamAId"),
            teamBId = mObj.optString("teamBId"),
            teamAName = mObj.optString("teamAName"),
            teamBName = mObj.optString("teamBName"),
            teamAShort = mObj.optString("teamAShort"),
            teamBShort = mObj.optString("teamBShort"),
            status = mObj.optString("status", MatchStatus.LIVE.wireValue),
            oversPerInnings = mObj.optLong("oversPerInnings", 6L),
            ballsPerOver = mObj.optLong("ballsPerOver", 6L),
            playersPerSide = mObj.optLong("playersPerSide", 6L),
            lastManBatting = mObj.optBoolean("lastManBatting", true),
            wideRuns = mObj.optLong("wideRuns", 1L),
            noBallRuns = mObj.optLong("noBallRuns", 1L),
            rebowlExtras = mObj.optBoolean("rebowlExtras", true),
            tossWinnerTeamId = mObj.optString("tossWinnerTeamId"),
            tossDecision = mObj.optString("tossDecision", "bat"),
            currentInnings = mObj.optLong("currentInnings", 1L),
            battingTeamId = mObj.optString("battingTeamId"),
            bowlingTeamId = mObj.optString("bowlingTeamId"),
            strikerId = mObj.optString("strikerId"),
            nonStrikerId = mObj.optString("nonStrikerId"),
            bowlerId = mObj.optString("bowlerId"),
            isFreeHit = mObj.optBoolean("isFreeHit", false),
            targetRuns = mObj.optLong("targetRuns", 0L),
            innings1Runs = mObj.optLong("innings1Runs", 0L),
            innings1Wickets = mObj.optLong("innings1Wickets", 0L),
            innings1LegalBalls = mObj.optLong("innings1LegalBalls", 0L),
            innings1TeamId = mObj.optString("innings1TeamId"),
            innings2Runs = mObj.optLong("innings2Runs", 0L),
            innings2Wickets = mObj.optLong("innings2Wickets", 0L),
            innings2LegalBalls = mObj.optLong("innings2LegalBalls", 0L),
            innings2TeamId = mObj.optString("innings2TeamId"),
            partnershipRuns = mObj.optLong("partnershipRuns", 0L),
            partnershipBalls = mObj.optLong("partnershipBalls", 0L),
            winnerTeamId = mObj.optString("winnerTeamId"),
            resultText = mObj.optString("resultText"),
            mvpPlayerId = mObj.optString("mvpPlayerId"),
            mvpPlayerName = mObj.optString("mvpPlayerName"),
            isSuperOver = mObj.optBoolean("isSuperOver", false),
            superOverSourceResult = mObj.optString("superOverSourceResult"),
            dlsApplied = mObj.optBoolean("dlsApplied", false),
            dlsOriginalOvers = mObj.optLong("dlsOriginalOvers", 0L),
            dlsRevisedOvers = mObj.optLong("dlsRevisedOvers", 0L),
            activeScorerUid = mObj.optString("activeScorerUid"),
            activeScorerName = mObj.optString("activeScorerName", "Scorer"),
            createdAt = now,
            updatedAt = now
        )
        val innings1 = deserializeInnings(obj.getJSONObject("innings1"), now)
        val innings2 = if (obj.has("innings2")) deserializeInnings(obj.getJSONObject("innings2"), now) else null

        val teamsArr = obj.optJSONArray("teams") ?: JSONArray()
        val teams = (0 until teamsArr.length()).map { i ->
            val t = teamsArr.getJSONObject(i)
            Team(
                id = t.optString("id"),
                leagueId = match.leagueId,
                ownerId = match.ownerId,
                memberUids = match.memberUids,
                name = t.optString("name"),
                shortCode = t.optString("shortCode"),
                colorHex = t.optString("colorHex", "#10E88A"),
                createdAt = now,
                updatedAt = now
            )
        }

        val playersArr = obj.optJSONArray("players") ?: JSONArray()
        val players = (0 until playersArr.length()).map { i ->
            val p = playersArr.getJSONObject(i)
            Player(
                id = p.optString("id"),
                leagueId = match.leagueId,
                teamId = p.optString("teamId"),
                ownerId = match.ownerId,
                memberUids = match.memberUids,
                name = p.optString("name"),
                role = p.optString("role", PlayerRole.ALL_ROUNDER.wireValue),
                runs = p.optLong("runs", 0L),
                ballsFaced = p.optLong("ballsFaced", 0L),
                fours = p.optLong("fours", 0L),
                sixes = p.optLong("sixes", 0L),
                highestScore = p.optLong("highestScore", 0L),
                ballsBowled = p.optLong("ballsBowled", 0L),
                runsConceded = p.optLong("runsConceded", 0L),
                wickets = p.optLong("wickets", 0L),
                catches = p.optLong("catches", 0L),
                runOuts = p.optLong("runOuts", 0L),
                stumpings = p.optLong("stumpings", 0L),
                mvpPoints = p.optDouble("mvpPoints", 0.0),
                createdAt = now,
                updatedAt = now
            )
        }

        val league = League(
            id = match.leagueId,
            ownerId = match.ownerId,
            name = obj.optString("leagueName", "Gully & Sunday Cricket"),
            season = "Sunday Pickup",
            joinCode = "GULLY",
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
            matchIds = listOf(match.id),
            createdAt = now,
            updatedAt = now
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

    private fun deserializeInnings(obj: JSONObject, now: Timestamp): InningsDoc {
        val ballsArr = obj.optJSONArray("balls") ?: JSONArray()
        val balls = (0 until ballsArr.length()).map { i ->
            val b = ballsArr.getJSONObject(i)
            val m = mutableMapOf<String, Any?>()
            val keys = b.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                m[k] = b.opt(k)
            }
            m
        }
        return InningsDoc(
            id = obj.optString("id", "1"),
            leagueId = obj.optString("leagueId", GULLY_LOCAL_LEAGUE_ID),
            matchId = obj.optString("matchId"),
            ownerId = obj.optString("ownerId"),
            inningsNumber = obj.optLong("inningsNumber", 1L),
            battingTeamId = obj.optString("battingTeamId"),
            bowlingTeamId = obj.optString("bowlingTeamId"),
            totalRuns = obj.optLong("totalRuns", 0L),
            wickets = obj.optLong("wickets", 0L),
            legalBalls = obj.optLong("legalBalls", 0L),
            wides = obj.optLong("wides", 0L),
            noBalls = obj.optLong("noBalls", 0L),
            byes = obj.optLong("byes", 0L),
            legByes = obj.optLong("legByes", 0L),
            penalties = obj.optLong("penalties", 0L),
            isCompleted = obj.optBoolean("isCompleted", false),
            balls = balls,
            createdAt = now,
            updatedAt = now
        )
    }

    // --- Saved Team Squads CRUD & Persistence ---

    fun saveOrUpdateSquad(
        id: String? = null,
        name: String,
        shortCode: String = "",
        colorHex: String = "#10E88A",
        players: List<SavedSquadPlayer>
    ): Result<SavedTeamSquad> {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Enter a team name (at least 2 characters)"))
        }
        val cleanShort = shortCode.trim()
            .filter(Char::isLetterOrDigit)
            .uppercase()
            .ifBlank { cleanName.filter(Char::isLetterOrDigit).take(3).uppercase().ifBlank { "TM" } }
            .take(4)

        val cleanedPlayers = players
            .mapNotNull { p ->
                val trimmed = p.name.trim()
                if (trimmed.isBlank()) null else p.copy(name = trimmed)
            }
            .distinctBy { it.name.lowercase() }

        val targetId = id?.takeIf { it.isNotBlank() } ?: "sq_${UUID.randomUUID().toString().take(8)}"
        val squad = SavedTeamSquad(
            id = targetId,
            name = cleanName,
            shortCode = cleanShort,
            colorHex = colorHex.ifBlank { "#10E88A" },
            players = cleanedPlayers,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        _savedSquads.update { list ->
            val withoutOld = list.filterNot { it.id == targetId }
            val updated = listOf(squad) + withoutOld
            persistSavedSquads(updated)
            updated
        }
        return Result.success(squad)
    }

    fun addPlayerToSavedSquad(
        squadId: String,
        playerName: String,
        role: PlayerRole = PlayerRole.ALL_ROUNDER
    ): Result<SavedTeamSquad> {
        val cleanName = playerName.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a player name"))
        }
        val existing = _savedSquads.value.firstOrNull { it.id == squadId }
            ?: return Result.failure(IllegalArgumentException("Squad not found"))
        if (existing.players.any { it.name.equals(cleanName, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("$cleanName is already in ${existing.name}"))
        }
        val newPlayer = SavedSquadPlayer(name = cleanName, role = role)
        return saveOrUpdateSquad(
            id = existing.id,
            name = existing.name,
            shortCode = existing.shortCode,
            colorHex = existing.colorHex,
            players = existing.players + newPlayer
        )
    }

    fun removePlayerFromSavedSquad(squadId: String, playerId: String): Result<SavedTeamSquad> {
        val existing = _savedSquads.value.firstOrNull { it.id == squadId }
            ?: return Result.failure(IllegalArgumentException("Squad not found"))
        return saveOrUpdateSquad(
            id = existing.id,
            name = existing.name,
            shortCode = existing.shortCode,
            colorHex = existing.colorHex,
            players = existing.players.filterNot { it.id == playerId }
        )
    }

    fun deleteSavedSquad(squadId: String) {
        _savedSquads.update { list ->
            val updated = list.filterNot { it.id == squadId }
            persistSavedSquads(updated)
            updated
        }
    }

    private fun persistSavedSquads(squads: List<SavedTeamSquad>) {
        val arr = JSONArray()
        squads.forEach { sq ->
            val pArr = JSONArray()
            sq.players.forEach { p ->
                pArr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("role", p.role.wireValue)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", sq.id)
                    .put("name", sq.name)
                    .put("shortCode", sq.shortCode)
                    .put("colorHex", sq.colorHex)
                    .put("updatedAtEpochMs", sq.updatedAtEpochMs)
                    .put("players", pArr)
            )
        }
        prefs.edit().putString(KEY_SAVED_TEAM_SQUADS, arr.toString()).apply()
    }

    private fun loadSavedSquads(): List<SavedTeamSquad> {
        val raw = prefs.getString(KEY_SAVED_TEAM_SQUADS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isBlank() || name.isBlank()) return@mapNotNull null
                val pArr = obj.optJSONArray("players") ?: JSONArray()
                val players = (0 until pArr.length()).mapNotNull { j ->
                    val pObj = pArr.optJSONObject(j) ?: return@mapNotNull null
                    val pName = pObj.optString("name").trim()
                    if (pName.isBlank()) return@mapNotNull null
                    SavedSquadPlayer(
                        id = pObj.optString("id").ifBlank { "sp_${j}_${pName.hashCode()}" },
                        name = pName,
                        role = PlayerRole.fromWire(pObj.optString("role", PlayerRole.ALL_ROUNDER.wireValue))
                    )
                }
                SavedTeamSquad(
                    id = id,
                    name = name,
                    shortCode = obj.optString("shortCode", name.take(3).uppercase()),
                    colorHex = obj.optString("colorHex", "#10E88A"),
                    players = players,
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val GULLY_LOCAL_LEAGUE_ID = "local_gully_sunday"
        private const val PREFS_NAME = "creasepulse_local_store"
        private const val KEY_ACTIVE_OTP_PROFILE = "active_otp_profile"
        private const val KEY_PROFILE_PREFIX = "otp_profile_"
        private const val KEY_BEGINNER_MODE = "beginner_mode_enabled"
        private const val KEY_GUIDED_SCORING_COMPLETED = "guided_scoring_completed_v1"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_SOUND_CUES = "sound_cues_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_MINIMAL_MOTION = "minimal_motion_enabled"
        private const val KEY_GULLY_MATCHES = "gully_matches_v1"
        private const val KEY_ARCHIVED_MATCH_IDS = "archived_match_ids_v1"
        private const val KEY_SAVED_TEAM_SQUADS = "saved_team_squads_v1"

        fun parseBulkPlayerNames(rawText: String, defaultRole: PlayerRole = PlayerRole.ALL_ROUNDER): List<SavedSquadPlayer> {
            return rawText
                .split('\n', ',', ';')
                .map { it.trim().replaceFirst(Regex("^(?:\\d+[.)\\-\\s]+|[-•*]\\s+)"), "").trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .map { SavedSquadPlayer(name = it, role = defaultRole) }
        }

        @Volatile
        private var instance: LocalSessionAndGullyRepository? = null

        fun getInstance(context: Context): LocalSessionAndGullyRepository {
            return instance ?: synchronized(this) {
                instance ?: LocalSessionAndGullyRepository(context).also { instance = it }
            }
        }
    }
}
