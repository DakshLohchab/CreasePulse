package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class FormatPreset(
    val wireValue: String,
    val label: String,
    val defaultOvers: Int,
    val defaultPlayers: Int,
    val defaultLastMan: Boolean
) {
    T20("t20", "T20 League", 20, 11, false),
    TEN10("ten10", "10-Over Turf", 10, 8, true),
    BOX6("box6", "6-Over Box", 6, 6, true),
    ODI("odi", "50-Over Club", 50, 11, false),
    CUSTOM("custom", "Custom Rules", 12, 9, false);

    companion object {
        fun fromWire(value: String): FormatPreset =
            entries.firstOrNull { it.wireValue == value } ?: T20
    }
}

enum class PlayerRole(val wireValue: String, val label: String, val shortLabel: String) {
    BATTER("batter", "Batter", "BAT"),
    BOWLER("bowler", "Bowler", "BWL"),
    ALL_ROUNDER("all_rounder", "All-Rounder", "AR"),
    WICKETKEEPER("wicketkeeper", "Wicketkeeper", "WK");

    companion object {
        fun fromWire(value: String): PlayerRole =
            entries.firstOrNull { it.wireValue == value } ?: ALL_ROUNDER
    }
}

enum class MatchStatus(val wireValue: String) {
    UPCOMING("upcoming"),
    LIVE("live"),
    INNINGS_BREAK("innings_break"),
    COMPLETED("completed");

    companion object {
        fun fromWire(value: String): MatchStatus =
            entries.firstOrNull { it.wireValue == value } ?: UPCOMING
    }
}

enum class ExtraType(val wireValue: String, val shortLabel: String) {
    NONE("none", ""),
    WIDE("wide", "WD"),
    NO_BALL("no_ball", "NB"),
    BYE("bye", "B"),
    LEG_BYE("leg_bye", "LB"),
    PENALTY("penalty", "PEN");

    companion object {
        fun fromWire(value: String): ExtraType =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

enum class DismissalType(val wireValue: String, val label: String, val shortText: String) {
    NONE("none", "Not Out", ""),
    BOWLED("bowled", "Bowled", "b"),
    CAUGHT("caught", "Caught", "c"),
    LBW("lbw", "LBW", "lbw"),
    RUN_OUT("run_out", "Run Out", "run out"),
    STUMPED("stumped", "Stumped", "st"),
    HIT_WICKET("hit_wicket", "Hit Wicket", "hit wkt"),
    RETIRED_HURT("retired_hurt", "Retired Hurt", "ret hurt"),
    RETIRED_OUT("retired_out", "Retired Out", "ret out");

    companion object {
        fun fromWire(value: String): DismissalType =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class League(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val season: String = "2026",
    val joinCode: String = "",
    val formatPreset: String = FormatPreset.T20.wireValue,
    val oversPerInnings: Long = 20L,
    val ballsPerOver: Long = 6L,
    val playersPerSide: Long = 11L,
    val lastManBatting: Boolean = false,
    val wideRuns: Long = 1L,
    val noBallRuns: Long = 1L,
    val rebowlExtras: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val activeScorerUid: String = "",
    val activeScorerName: String = "",
    val handoffPin: String? = null,
    val teamIds: List<String> = emptyList(),
    val playerIds: List<String> = emptyList(),
    val matchIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val leagueId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val shortCode: String = "",
    val colorHex: String = "#10E88A",
    val played: Long = 0L,
    val won: Long = 0L,
    val lost: Long = 0L,
    val tied: Long = 0L,
    val points: Long = 0L,
    val runsScored: Long = 0L,
    val ballsFaced: Long = 0L,
    val runsConceded: Long = 0L,
    val ballsBowled: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun netRunRate(ballsPerOver: Int = 6): Double {
        val oversFor = if (ballsFaced > 0) ballsFaced.toDouble() / ballsPerOver else 0.0
        val oversAgainst = if (ballsBowled > 0) ballsBowled.toDouble() / ballsPerOver else 0.0
        val forRate = if (oversFor > 0.0) runsScored / oversFor else 0.0
        val againstRate = if (oversAgainst > 0.0) runsConceded / oversAgainst else 0.0
        return forRate - againstRate
    }
}

@IgnoreExtraProperties
data class Player(
    @DocumentId val id: String = "",
    val leagueId: String = "",
    val teamId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val role: String = PlayerRole.ALL_ROUNDER.wireValue,
    val matchesPlayed: Long = 0L,
    val inningsBatted: Long = 0L,
    val runs: Long = 0L,
    val ballsFaced: Long = 0L,
    val fours: Long = 0L,
    val sixes: Long = 0L,
    val notOuts: Long = 0L,
    val highestScore: Long = 0L,
    val highestScoreNotOut: Boolean = false,
    val fifties: Long = 0L,
    val hundreds: Long = 0L,
    val inningsBowled: Long = 0L,
    val ballsBowled: Long = 0L,
    val runsConceded: Long = 0L,
    val wickets: Long = 0L,
    val maidens: Long = 0L,
    val bestBowlingWickets: Long = 0L,
    val bestBowlingRuns: Long = 0L,
    val catches: Long = 0L,
    val runOuts: Long = 0L,
    val stumpings: Long = 0L,
    val mvpPoints: Double = 0.0,
    val recentRuns: List<Long> = emptyList(),
    val shotZones: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val strikeRate: Double
        get() = if (ballsFaced > 0L) (runs * 100.0) / ballsFaced else 0.0

    @get:Exclude
    val battingAverage: Double
        get() {
            val dismissals = (inningsBatted - notOuts).coerceAtLeast(0L)
            return if (dismissals > 0L) runs.toDouble() / dismissals else runs.toDouble()
        }

    @get:Exclude
    val bowlingEconomy: Double
        get() = if (ballsBowled > 0L) (runsConceded * 6.0) / ballsBowled else 0.0

    @get:Exclude
    val bowlingAverage: Double
        get() = if (wickets > 0L) runsConceded.toDouble() / wickets else 0.0

    @get:Exclude
    val bestBowlingFormatted: String
        get() = if (bestBowlingWickets > 0L) "$bestBowlingWickets/$bestBowlingRuns" else "-"

    fun oversBowledFormatted(ballsPerOver: Int = 6): String =
        "${ballsBowled / ballsPerOver}.${ballsBowled % ballsPerOver}"

    @get:Exclude
    val mvpRounded: String
        get() = ((mvpPoints * 10.0).roundToInt() / 10.0).toString()
}

@IgnoreExtraProperties
data class Match(
    @DocumentId val id: String = "",
    val leagueId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val teamAId: String = "",
    val teamBId: String = "",
    val teamAName: String = "",
    val teamBName: String = "",
    val teamAShort: String = "",
    val teamBShort: String = "",
    val status: String = MatchStatus.UPCOMING.wireValue,
    val oversPerInnings: Long = 20L,
    val ballsPerOver: Long = 6L,
    val playersPerSide: Long = 11L,
    val lastManBatting: Boolean = false,
    val wideRuns: Long = 1L,
    val noBallRuns: Long = 1L,
    val rebowlExtras: Boolean = true,
    val tossWinnerTeamId: String = "",
    val tossDecision: String = "",
    val currentInnings: Long = 1L,
    val battingTeamId: String = "",
    val bowlingTeamId: String = "",
    val strikerId: String = "",
    val nonStrikerId: String = "",
    val bowlerId: String = "",
    @get:PropertyName("isFreeHit")
    @field:PropertyName("isFreeHit")
    val isFreeHit: Boolean = false,
    val targetRuns: Long = 0L,
    val innings1Runs: Long = 0L,
    val innings1Wickets: Long = 0L,
    val innings1LegalBalls: Long = 0L,
    val innings1TeamId: String = "",
    val innings2Runs: Long = 0L,
    val innings2Wickets: Long = 0L,
    val innings2LegalBalls: Long = 0L,
    val innings2TeamId: String = "",
    val partnershipRuns: Long = 0L,
    val partnershipBalls: Long = 0L,
    val winnerTeamId: String = "",
    val resultText: String = "",
    val mvpPlayerId: String = "",
    val mvpPlayerName: String = "",
    @get:PropertyName("isSuperOver")
    @field:PropertyName("isSuperOver")
    val isSuperOver: Boolean = false,
    val superOverSourceResult: String = "",
    val dlsApplied: Boolean = false,
    val dlsOriginalOvers: Long = 0L,
    val dlsRevisedOvers: Long = 0L,
    val activeScorerUid: String = "",
    val activeScorerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val activeRuns: Long get() = if (currentInnings == 1L) innings1Runs else innings2Runs
    @get:Exclude
    val activeWickets: Long get() = if (currentInnings == 1L) innings1Wickets else innings2Wickets
    @get:Exclude
    val activeLegalBalls: Long get() = if (currentInnings == 1L) innings1LegalBalls else innings2LegalBalls
}

@IgnoreExtraProperties
data class BallEvent(
    val sequence: Long = 0L,
    val overNumber: Long = 0L,
    val ballInOver: Long = 0L,
    val strikerId: String = "",
    val nonStrikerId: String = "",
    val bowlerId: String = "",
    val runsOffBat: Long = 0L,
    val extraType: String = ExtraType.NONE.wireValue,
    val extraRuns: Long = 0L,
    val isLegalDelivery: Boolean = true,
    val isWicket: Boolean = false,
    val dismissalType: String = DismissalType.NONE.wireValue,
    val dismissedPlayerId: String = "",
    val fielderId: String = "",
    val shotZone: Long = -1L,
    val wasFreeHit: Boolean = false,
    val prevStrikerId: String = "",
    val prevNonStrikerId: String = "",
    val prevBowlerId: String = "",
    val prevPartnershipRuns: Long = 0L,
    val prevPartnershipBalls: Long = 0L,
    val commentary: String = ""
) {
    @get:Exclude
    val totalBallRuns: Long get() = runsOffBat + extraRuns

    fun toMap(): Map<String, Any> = mapOf(
        "sequence" to sequence,
        "overNumber" to overNumber,
        "ballInOver" to ballInOver,
        "strikerId" to strikerId,
        "nonStrikerId" to nonStrikerId,
        "bowlerId" to bowlerId,
        "runsOffBat" to runsOffBat,
        "extraType" to extraType,
        "extraRuns" to extraRuns,
        "isLegalDelivery" to isLegalDelivery,
        "isWicket" to isWicket,
        "dismissalType" to dismissalType,
        "dismissedPlayerId" to dismissedPlayerId,
        "fielderId" to fielderId,
        "shotZone" to shotZone,
        "wasFreeHit" to wasFreeHit,
        "prevStrikerId" to prevStrikerId,
        "prevNonStrikerId" to prevNonStrikerId,
        "prevBowlerId" to prevBowlerId,
        "prevPartnershipRuns" to prevPartnershipRuns,
        "prevPartnershipBalls" to prevPartnershipBalls,
        "commentary" to commentary
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): BallEvent = BallEvent(
            sequence = (map["sequence"] as? Number)?.toLong() ?: 0L,
            overNumber = (map["overNumber"] as? Number)?.toLong() ?: 0L,
            ballInOver = (map["ballInOver"] as? Number)?.toLong() ?: 0L,
            strikerId = map["strikerId"] as? String ?: "",
            nonStrikerId = map["nonStrikerId"] as? String ?: "",
            bowlerId = map["bowlerId"] as? String ?: "",
            runsOffBat = (map["runsOffBat"] as? Number)?.toLong() ?: 0L,
            extraType = map["extraType"] as? String ?: ExtraType.NONE.wireValue,
            extraRuns = (map["extraRuns"] as? Number)?.toLong() ?: 0L,
            isLegalDelivery = map["isLegalDelivery"] as? Boolean ?: true,
            isWicket = map["isWicket"] as? Boolean ?: false,
            dismissalType = map["dismissalType"] as? String ?: DismissalType.NONE.wireValue,
            dismissedPlayerId = map["dismissedPlayerId"] as? String ?: "",
            fielderId = map["fielderId"] as? String ?: "",
            shotZone = (map["shotZone"] as? Number)?.toLong() ?: -1L,
            wasFreeHit = map["wasFreeHit"] as? Boolean ?: false,
            prevStrikerId = map["prevStrikerId"] as? String ?: "",
            prevNonStrikerId = map["prevNonStrikerId"] as? String ?: "",
            prevBowlerId = map["prevBowlerId"] as? String ?: "",
            prevPartnershipRuns = (map["prevPartnershipRuns"] as? Number)?.toLong() ?: 0L,
            prevPartnershipBalls = (map["prevPartnershipBalls"] as? Number)?.toLong() ?: 0L,
            commentary = map["commentary"] as? String ?: ""
        )
    }
}

@IgnoreExtraProperties
data class InningsDoc(
    @DocumentId val id: String = "",
    val leagueId: String = "",
    val matchId: String = "",
    val ownerId: String = "",
    val inningsNumber: Long = 1L,
    val battingTeamId: String = "",
    val bowlingTeamId: String = "",
    val totalRuns: Long = 0L,
    val wickets: Long = 0L,
    val legalBalls: Long = 0L,
    val wides: Long = 0L,
    val noBalls: Long = 0L,
    val byes: Long = 0L,
    val legByes: Long = 0L,
    val penalties: Long = 0L,
    @get:PropertyName("isCompleted")
    @field:PropertyName("isCompleted")
    val isCompleted: Boolean = false,
    val balls: List<Map<String, Any?>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedBalls(): List<BallEvent> = balls.map { BallEvent.fromMap(it) }
}
