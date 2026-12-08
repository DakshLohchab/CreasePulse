package com.example.domain

import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import java.util.Locale
import kotlin.math.max

data class DeliveryInput(
    val runsOffBat: Int = 0,
    val extraType: ExtraType = ExtraType.NONE,
    val additionalExtraRuns: Int = 0,
    val isWicket: Boolean = false,
    val dismissalType: DismissalType = DismissalType.NONE,
    val dismissedPlayerId: String = "",
    val fielderId: String = "",
    val shotZone: Int = -1
)

data class BatterMatchLine(
    val playerId: String,
    val playerName: String,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val isOut: Boolean,
    val dismissalText: String,
    val battingOrder: Int
) {
    val strikeRate: Double get() = if (balls > 0) (runs * 100.0) / balls else 0.0
}

data class BowlerMatchLine(
    val playerId: String,
    val playerName: String,
    val legalBalls: Int,
    val maidens: Int,
    val runsConceded: Int,
    val wickets: Int,
    val wides: Int,
    val noBalls: Int
) {
    fun oversFormatted(ballsPerOver: Int = 6): String =
        "${legalBalls / ballsPerOver}.${legalBalls % ballsPerOver}"

    fun economy(ballsPerOver: Int = 6): Double =
        if (legalBalls > 0) (runsConceded * ballsPerOver.toDouble()) / legalBalls else 0.0
}

data class FallOfWicket(
    val wicketNumber: Int,
    val scoreAtFall: Int,
    val overText: String,
    val batterName: String
)

data class OverSummaryBar(
    val overNumber: Int,
    val runsInOver: Int,
    val wicketsInOver: Int,
    val cumulativeRuns: Int
)

data class PlayerDelta(
    val playerId: String,
    val runsDelta: Long = 0L,
    val ballsFacedDelta: Long = 0L,
    val foursDelta: Long = 0L,
    val sixesDelta: Long = 0L,
    val ballsBowledDelta: Long = 0L,
    val runsConcededDelta: Long = 0L,
    val wicketsDelta: Long = 0L,
    val catchesDelta: Long = 0L,
    val runOutsDelta: Long = 0L,
    val stumpingsDelta: Long = 0L,
    val mvpPointsDelta: Double = 0.0,
    val shotZoneToIncrement: Int? = null,
    val shotZoneToDecrement: Int? = null
)

data class DeliveryOutcome(
    val updatedMatch: Match,
    val updatedInnings: InningsDoc,
    val playerDeltas: List<PlayerDelta>,
    val needsNextBatter: Boolean,
    val needsNextBowler: Boolean,
    val inningsEnded: Boolean,
    val matchCompleted: Boolean,
    val ballEvent: BallEvent
)

data class UndoOutcome(
    val updatedMatch: Match,
    val updatedInnings: InningsDoc,
    val playerDeltas: List<PlayerDelta>,
    val removedBall: BallEvent
)

object CricketScoringEngine {

    val shotZoneLabels = listOf(
        "Third Man",
        "Point",
        "Cover",
        "Long Off",
        "Long On",
        "Mid-Wicket",
        "Square Leg",
        "Fine Leg"
    )

    fun formatOvers(legalBalls: Long, ballsPerOver: Long = 6L): String {
        val bpo = ballsPerOver.coerceAtLeast(1L)
        return "${legalBalls / bpo}.${legalBalls % bpo}"
    }

    fun formatRate(value: Double): String = String.format(Locale.US, "%.2f", value)

    fun formatNrr(value: Double): String {
        val sign = if (value >= 0.0) "+" else ""
        return "$sign${String.format(Locale.US, "%.3f", value)}"
    }

    fun currentRunRate(runs: Long, legalBalls: Long, ballsPerOver: Long = 6L): Double {
        if (legalBalls <= 0L) return 0.0
        return (runs.toDouble() * ballsPerOver) / legalBalls.toDouble()
    }

    fun requiredRunRate(
        targetRuns: Long,
        currentRuns: Long,
        legalBalls: Long,
        oversPerInnings: Long,
        ballsPerOver: Long = 6L
    ): Double {
        val totalBalls = oversPerInnings * ballsPerOver
        val ballsRemaining = (totalBalls - legalBalls).coerceAtLeast(0L)
        val runsNeeded = (targetRuns - currentRuns).coerceAtLeast(0L)
        if (runsNeeded == 0L) return 0.0
        if (ballsRemaining == 0L) return 99.99
        return (runsNeeded.toDouble() * ballsPerOver) / ballsRemaining.toDouble()
    }

    fun maxWickets(playersPerSide: Long, lastManBatting: Boolean): Long =
        if (lastManBatting) playersPerSide else (playersPerSide - 1L).coerceAtLeast(1L)

    fun applyDelivery(
        match: Match,
        innings: InningsDoc,
        playersById: Map<String, Player>,
        input: DeliveryInput
    ): DeliveryOutcome {
        val bpo = match.ballsPerOver.coerceAtLeast(4L)
        val maxOversBalls = match.oversPerInnings * bpo
        val maxWkts = if (match.isSuperOver) 2L else maxWickets(match.playersPerSide, match.lastManBatting)

        // Enforce Free Hit rule: only Run Out, Retired Hurt, or Retired Out apply on a Free Hit
        val effectiveIsWicket = when {
            !input.isWicket -> false
            match.isFreeHit &&
                input.dismissalType != DismissalType.RUN_OUT &&
                input.dismissalType != DismissalType.RETIRED_HURT &&
                input.dismissalType != DismissalType.RETIRED_OUT -> false
            else -> true
        }
        val effectiveDismissal = if (effectiveIsWicket) input.dismissalType else DismissalType.NONE

        val isLegalDelivery = when (input.extraType) {
            ExtraType.WIDE, ExtraType.NO_BALL -> !match.rebowlExtras
            ExtraType.PENALTY -> false
            ExtraType.NONE, ExtraType.BYE, ExtraType.LEG_BYE -> true
        }

        val baseExtraRuns = when (input.extraType) {
            ExtraType.WIDE -> match.wideRuns
            ExtraType.NO_BALL -> match.noBallRuns
            ExtraType.PENALTY -> 5L
            ExtraType.NONE, ExtraType.BYE, ExtraType.LEG_BYE -> 0L
        }

        val totalExtraRuns = baseExtraRuns + input.additionalExtraRuns.toLong().coerceAtLeast(0L)
        val runsOffBat = when (input.extraType) {
            ExtraType.NONE, ExtraType.NO_BALL -> input.runsOffBat.toLong().coerceAtLeast(0L)
            ExtraType.WIDE, ExtraType.BYE, ExtraType.LEG_BYE, ExtraType.PENALTY -> {
                if (effectiveIsWicket && effectiveDismissal == DismissalType.RUN_OUT) {
                    input.runsOffBat.toLong().coerceAtLeast(0L)
                } else {
                    0L
                }
            }
        }
        val totalDeliveryRuns = runsOffBat + totalExtraRuns

        val newLegalBalls = innings.legalBalls + if (isLegalDelivery) 1L else 0L
        val overNumber = innings.legalBalls / bpo
        val ballInOver = if (isLegalDelivery) (innings.legalBalls % bpo) + 1L else (innings.legalBalls % bpo)

        // Retired Hurt does NOT count as a wicket; Retired Out & all other dismissals DO count
        val countWicket = effectiveIsWicket && effectiveDismissal != DismissalType.RETIRED_HURT
        val newWickets = innings.wickets + if (countWicket) 1L else 0L
        val newTotalRuns = innings.totalRuns + totalDeliveryRuns

        val strikerName = playersById[match.strikerId]?.name ?: "Batter"
        val bowlerName = playersById[match.bowlerId]?.name ?: "Bowler"
        val fielderName = playersById[input.fielderId]?.name ?: ""

        val commentary = buildCommentary(
            overNumber = overNumber,
            ballInOver = ballInOver,
            bowlerName = bowlerName,
            strikerName = strikerName,
            runsOffBat = runsOffBat,
            extraType = input.extraType,
            totalExtraRuns = totalExtraRuns,
            isWicket = effectiveIsWicket,
            dismissalType = effectiveDismissal,
            fielderName = fielderName,
            shotZone = input.shotZone
        )

        val existingBalls = innings.parsedBalls()
        val nextSeq = (existingBalls.lastOrNull()?.sequence ?: 0L) + 1L

        val resolvedDismissedId = if (effectiveIsWicket) {
            input.dismissedPlayerId.ifBlank { match.strikerId }
        } else ""

        val ballEvent = BallEvent(
            sequence = nextSeq,
            overNumber = overNumber,
            ballInOver = ballInOver,
            strikerId = match.strikerId,
            nonStrikerId = match.nonStrikerId,
            bowlerId = match.bowlerId,
            runsOffBat = runsOffBat,
            extraType = input.extraType.wireValue,
            extraRuns = totalExtraRuns,
            isLegalDelivery = isLegalDelivery,
            isWicket = effectiveIsWicket,
            dismissalType = effectiveDismissal.wireValue,
            dismissedPlayerId = resolvedDismissedId,
            fielderId = if (effectiveIsWicket) input.fielderId else "",
            shotZone = input.shotZone.toLong(),
            wasFreeHit = match.isFreeHit,
            prevStrikerId = match.strikerId,
            prevNonStrikerId = match.nonStrikerId,
            prevBowlerId = match.bowlerId,
            prevPartnershipRuns = match.partnershipRuns,
            prevPartnershipBalls = match.partnershipBalls,
            commentary = commentary
        )

        // Strike rotation logic (runs completed before dismissal or normal running)
        val runningRunsForRotation = when (input.extraType) {
            ExtraType.NONE, ExtraType.NO_BALL -> runsOffBat
            ExtraType.WIDE, ExtraType.BYE, ExtraType.LEG_BYE -> {
                input.additionalExtraRuns.toLong().coerceAtLeast(0L) + runsOffBat
            }
            ExtraType.PENALTY -> 0L
        }
        var nextStrikerId = match.strikerId
        var nextNonStrikerId = match.nonStrikerId

        if (runningRunsForRotation % 2L == 1L && nextNonStrikerId.isNotBlank()) {
            val tmp = nextStrikerId
            nextStrikerId = nextNonStrikerId
            nextNonStrikerId = tmp
        }

        // Remove dismissed/retired batter from crease until scorer picks next batter
        var needsNextBatter = false
        if (effectiveIsWicket) {
            if (resolvedDismissedId == nextStrikerId) {
                nextStrikerId = ""
            } else if (resolvedDismissedId == nextNonStrikerId) {
                nextNonStrikerId = ""
            }
        }

        // Rotate ends cleanly at the end of an over — even if a wicket fell on the final ball!
        val isOverComplete = isLegalDelivery && newLegalBalls > 0L && (newLegalBalls % bpo == 0L)
        if (isOverComplete && (nextNonStrikerId.isNotBlank() || nextStrikerId.isNotBlank())) {
            val tmp = nextStrikerId
            nextStrikerId = nextNonStrikerId
            nextNonStrikerId = tmp
        }

        // Check innings / match completion
        val chaseWon = match.currentInnings == 2L && match.targetRuns > 0L && newTotalRuns >= match.targetRuns
        val allOut = newWickets >= maxWkts
        val oversFinished = newLegalBalls >= maxOversBalls
        val inningsEnded = chaseWon || allOut || oversFinished

        if (effectiveIsWicket && !inningsEnded && !allOut) {
            // Fixed bug: count ONLY batting team's squad size, not all players across both teams!
            val battingSquadSize = playersById.values
                .count { it.teamId == match.battingTeamId }
                .toLong()
                .coerceAtLeast(match.playersPerSide)

            if (match.lastManBatting && !match.isSuperOver && newWickets == battingSquadSize - 1L) {
                if (nextStrikerId.isBlank() && nextNonStrikerId.isNotBlank()) {
                    nextStrikerId = nextNonStrikerId
                    nextNonStrikerId = ""
                }
                needsNextBatter = false
            } else {
                needsNextBatter = true
            }
        }

        val needsNextBowler = isOverComplete && !inningsEnded

        val newFreeHit = when {
            inningsEnded -> false
            input.extraType == ExtraType.NO_BALL -> true
            isLegalDelivery -> false
            else -> match.isFreeHit
        }

        // Partnership resets only on permanent dismissals (keep alive across Penalty or Retired Hurt? Usually breaks on wicket)
        val partnershipBreaks = countWicket
        val newPartnershipRuns = if (partnershipBreaks) 0L else match.partnershipRuns + totalDeliveryRuns
        val newPartnershipBalls = if (partnershipBreaks) 0L else match.partnershipBalls + if (isLegalDelivery) 1L else 0L

        val nextStatus = when {
            inningsEnded && match.currentInnings == 1L -> MatchStatus.INNINGS_BREAK.wireValue
            inningsEnded && match.currentInnings == 2L -> MatchStatus.COMPLETED.wireValue
            else -> MatchStatus.LIVE.wireValue
        }

        val (winnerId, resultText) = if (inningsEnded && match.currentInnings == 2L) {
            computeMatchResult(
                match = match,
                innings1Runs = match.innings1Runs,
                innings2Runs = newTotalRuns,
                innings2Wickets = newWickets,
                maxWickets = maxWkts
            )
        } else {
            match.winnerTeamId to match.resultText
        }

        val updatedMatch = if (match.currentInnings == 1L) {
            match.copy(
                status = nextStatus,
                strikerId = nextStrikerId,
                nonStrikerId = nextNonStrikerId,
                bowlerId = if (needsNextBowler) "" else match.bowlerId,
                isFreeHit = newFreeHit,
                innings1Runs = newTotalRuns,
                innings1Wickets = newWickets,
                innings1LegalBalls = newLegalBalls,
                partnershipRuns = newPartnershipRuns,
                partnershipBalls = newPartnershipBalls
            )
        } else {
            match.copy(
                status = nextStatus,
                strikerId = nextStrikerId,
                nonStrikerId = nextNonStrikerId,
                bowlerId = if (needsNextBowler) "" else match.bowlerId,
                isFreeHit = newFreeHit,
                innings2Runs = newTotalRuns,
                innings2Wickets = newWickets,
                innings2LegalBalls = newLegalBalls,
                partnershipRuns = newPartnershipRuns,
                partnershipBalls = newPartnershipBalls,
                winnerTeamId = winnerId,
                resultText = resultText
            )
        }

        val updatedInnings = innings.copy(
            totalRuns = newTotalRuns,
            wickets = newWickets,
            legalBalls = newLegalBalls,
            wides = innings.wides + if (input.extraType == ExtraType.WIDE) totalExtraRuns else 0L,
            noBalls = innings.noBalls + if (input.extraType == ExtraType.NO_BALL) totalExtraRuns else 0L,
            byes = innings.byes + if (input.extraType == ExtraType.BYE) totalExtraRuns else 0L,
            legByes = innings.legByes + if (input.extraType == ExtraType.LEG_BYE) totalExtraRuns else 0L,
            penalties = innings.penalties + if (input.extraType == ExtraType.PENALTY) totalExtraRuns else 0L,
            isCompleted = inningsEnded,
            balls = innings.balls + ballEvent.toMap()
        )

        val deltas = buildPlayerDeltas(
            ballEvent = ballEvent,
            sign = 1L,
            isBowlerWicket = isBowlerCreditedWicket(effectiveDismissal) && effectiveIsWicket
        )

        return DeliveryOutcome(
            updatedMatch = updatedMatch,
            updatedInnings = updatedInnings,
            playerDeltas = deltas,
            needsNextBatter = needsNextBatter,
            needsNextBowler = needsNextBowler,
            inningsEnded = inningsEnded,
            matchCompleted = nextStatus == MatchStatus.COMPLETED.wireValue,
            ballEvent = ballEvent
        )
    }

    fun undoLastDelivery(
        match: Match,
        innings: InningsDoc
    ): UndoOutcome? {
        val parsed = innings.parsedBalls()
        if (parsed.isEmpty()) return null
        val lastBall = parsed.last()
        val remainingBalls = parsed.dropLast(1)

        val extraType = ExtraType.fromWire(lastBall.extraType)
        val dismissalType = DismissalType.fromWire(lastBall.dismissalType)
        val countWicket = lastBall.isWicket && dismissalType != DismissalType.RETIRED_HURT

        val newTotalRuns = (innings.totalRuns - lastBall.totalBallRuns).coerceAtLeast(0L)
        val newWickets = (innings.wickets - if (countWicket) 1L else 0L).coerceAtLeast(0L)
        val newLegalBalls = (innings.legalBalls - if (lastBall.isLegalDelivery) 1L else 0L).coerceAtLeast(0L)

        val updatedInnings = innings.copy(
            totalRuns = newTotalRuns,
            wickets = newWickets,
            legalBalls = newLegalBalls,
            wides = (innings.wides - if (extraType == ExtraType.WIDE) lastBall.extraRuns else 0L).coerceAtLeast(0L),
            noBalls = (innings.noBalls - if (extraType == ExtraType.NO_BALL) lastBall.extraRuns else 0L).coerceAtLeast(0L),
            byes = (innings.byes - if (extraType == ExtraType.BYE) lastBall.extraRuns else 0L).coerceAtLeast(0L),
            legByes = (innings.legByes - if (extraType == ExtraType.LEG_BYE) lastBall.extraRuns else 0L).coerceAtLeast(0L),
            penalties = (innings.penalties - if (extraType == ExtraType.PENALTY) lastBall.extraRuns else 0L).coerceAtLeast(0L),
            isCompleted = false,
            balls = remainingBalls.map { it.toMap() }
        )

        val updatedMatch = if (match.currentInnings == 1L) {
            match.copy(
                status = MatchStatus.LIVE.wireValue,
                strikerId = lastBall.prevStrikerId,
                nonStrikerId = lastBall.prevNonStrikerId,
                bowlerId = lastBall.prevBowlerId,
                isFreeHit = lastBall.wasFreeHit,
                innings1Runs = newTotalRuns,
                innings1Wickets = newWickets,
                innings1LegalBalls = newLegalBalls,
                partnershipRuns = lastBall.prevPartnershipRuns,
                partnershipBalls = lastBall.prevPartnershipBalls
            )
        } else {
            match.copy(
                status = MatchStatus.LIVE.wireValue,
                strikerId = lastBall.prevStrikerId,
                nonStrikerId = lastBall.prevNonStrikerId,
                bowlerId = lastBall.prevBowlerId,
                isFreeHit = lastBall.wasFreeHit,
                innings2Runs = newTotalRuns,
                innings2Wickets = newWickets,
                innings2LegalBalls = newLegalBalls,
                partnershipRuns = lastBall.prevPartnershipRuns,
                partnershipBalls = lastBall.prevPartnershipBalls,
                winnerTeamId = "",
                resultText = ""
            )
        }

        val deltas = buildPlayerDeltas(
            ballEvent = lastBall,
            sign = -1L,
            isBowlerWicket = isBowlerCreditedWicket(dismissalType) && lastBall.isWicket
        )

        return UndoOutcome(
            updatedMatch = updatedMatch,
            updatedInnings = updatedInnings,
            playerDeltas = deltas,
            removedBall = lastBall
        )
    }

    fun isBowlerCreditedWicket(dismissalType: DismissalType): Boolean =
        dismissalType in setOf(
            DismissalType.BOWLED,
            DismissalType.CAUGHT,
            DismissalType.LBW,
            DismissalType.STUMPED,
            DismissalType.HIT_WICKET
        )

    private fun buildPlayerDeltas(
        ballEvent: BallEvent,
        sign: Long,
        isBowlerWicket: Boolean
    ): List<PlayerDelta> {
        val deltas = mutableListOf<PlayerDelta>()
        val extraType = ExtraType.fromWire(ballEvent.extraType)
        val dismissal = DismissalType.fromWire(ballEvent.dismissalType)

        // Striker batting delta
        val batterBallFaced = if (extraType != ExtraType.WIDE && extraType != ExtraType.PENALTY) 1L else 0L
        val isFour = if (ballEvent.runsOffBat == 4L) 1L else 0L
        val isSix = if (ballEvent.runsOffBat == 6L) 1L else 0L
        val batterMvp = (ballEvent.runsOffBat * 1.0) + (isFour * 1.0) + (isSix * 2.0)

        if (ballEvent.strikerId.isNotBlank() && extraType != ExtraType.PENALTY) {
            deltas += PlayerDelta(
                playerId = ballEvent.strikerId,
                runsDelta = sign * ballEvent.runsOffBat,
                ballsFacedDelta = sign * batterBallFaced,
                foursDelta = sign * isFour,
                sixesDelta = sign * isSix,
                mvpPointsDelta = sign * batterMvp,
                shotZoneToIncrement = if (sign > 0 && ballEvent.shotZone in 0..7) ballEvent.shotZone.toInt() else null,
                shotZoneToDecrement = if (sign < 0 && ballEvent.shotZone in 0..7) ballEvent.shotZone.toInt() else null
            )
        }

        // Bowler delta (byes/leg-byes/penalties do NOT charge bowler runsConceded)
        val bowlerRunsCharged = when (extraType) {
            ExtraType.NONE -> ballEvent.runsOffBat
            ExtraType.WIDE, ExtraType.NO_BALL -> ballEvent.runsOffBat + ballEvent.extraRuns
            ExtraType.BYE, ExtraType.LEG_BYE, ExtraType.PENALTY -> 0L
        }
        val bowlerLegalBall = if (ballEvent.isLegalDelivery) 1L else 0L
        val bowlerWicket = if (isBowlerWicket) 1L else 0L
        val dotBonus = if (ballEvent.isLegalDelivery && ballEvent.totalBallRuns == 0L) 0.5 else 0.0
        val bowlerMvp = (bowlerWicket * 20.0) + dotBonus

        if (ballEvent.bowlerId.isNotBlank() && extraType != ExtraType.PENALTY) {
            deltas += PlayerDelta(
                playerId = ballEvent.bowlerId,
                ballsBowledDelta = sign * bowlerLegalBall,
                runsConcededDelta = sign * bowlerRunsCharged,
                wicketsDelta = sign * bowlerWicket,
                mvpPointsDelta = sign * bowlerMvp
            )
        }

        // Fielder delta (Catch / Stumping / Run Out)
        if (ballEvent.isWicket && ballEvent.fielderId.isNotBlank()) {
            when (dismissal) {
                DismissalType.CAUGHT -> deltas += PlayerDelta(
                    playerId = ballEvent.fielderId,
                    catchesDelta = sign,
                    mvpPointsDelta = sign * 8.0
                )
                DismissalType.STUMPED -> deltas += PlayerDelta(
                    playerId = ballEvent.fielderId,
                    stumpingsDelta = sign,
                    mvpPointsDelta = sign * 10.0
                )
                DismissalType.RUN_OUT -> deltas += PlayerDelta(
                    playerId = ballEvent.fielderId,
                    runOutsDelta = sign,
                    mvpPointsDelta = sign * 10.0
                )
                else -> {}
            }
        }

        return deltas
    }

    fun computeMatchResult(
        match: Match,
        innings1Runs: Long,
        innings2Runs: Long,
        innings2Wickets: Long,
        maxWickets: Long
    ): Pair<String, String> {
        val team1Name = if (match.innings1TeamId == match.teamAId) match.teamAName else match.teamBName
        val team2Name = if (match.innings2TeamId == match.teamAId) match.teamAName else match.teamBName
        val prefix = if (match.isSuperOver) "Super Over: " else ""
        return when {
            innings2Runs > innings1Runs -> {
                val wicketsLeft = (maxWickets - innings2Wickets).coerceAtLeast(1L)
                match.innings2TeamId to "${prefix}$team2Name won by $wicketsLeft wicket${if (wicketsLeft == 1L) "" else "s"}"
            }
            innings1Runs > innings2Runs -> {
                val margin = innings1Runs - innings2Runs
                match.innings1TeamId to "${prefix}$team1Name won by $margin run${if (margin == 1L) "" else "s"}"
            }
            else -> "" to "${prefix}Match Tied ($innings1Runs-$innings2Runs)"
        }
    }

    fun extractBattingLines(
        innings: InningsDoc?,
        playersById: Map<String, Player>,
        activeStrikerId: String = "",
        activeNonStrikerId: String = ""
    ): List<BatterMatchLine> {
        if (innings == null) return emptyList()
        val order = mutableListOf<String>()
        val runs = mutableMapOf<String, Int>()
        val balls = mutableMapOf<String, Int>()
        val fours = mutableMapOf<String, Int>()
        val sixes = mutableMapOf<String, Int>()
        val outMap = mutableMapOf<String, String>()

        fun touch(id: String) {
            if (id.isNotBlank() && id !in order) order += id
        }

        innings.parsedBalls().forEach { ball ->
            touch(ball.strikerId)
            touch(ball.nonStrikerId)
            val extra = ExtraType.fromWire(ball.extraType)
            if (extra != ExtraType.WIDE && extra != ExtraType.PENALTY && ball.strikerId.isNotBlank()) {
                balls[ball.strikerId] = (balls[ball.strikerId] ?: 0) + 1
            }
            if ((extra == ExtraType.NONE || extra == ExtraType.NO_BALL) && ball.strikerId.isNotBlank()) {
                runs[ball.strikerId] = (runs[ball.strikerId] ?: 0) + ball.runsOffBat.toInt()
                if (ball.runsOffBat == 4L) fours[ball.strikerId] = (fours[ball.strikerId] ?: 0) + 1
                if (ball.runsOffBat == 6L) sixes[ball.strikerId] = (sixes[ball.strikerId] ?: 0) + 1
            }
            // If a previously retired-hurt batter resumes batting, clear their retired hurt tag
            if (ball.strikerId.isNotBlank() && outMap[ball.strikerId] == "retired hurt") {
                outMap.remove(ball.strikerId)
            }
            if (ball.nonStrikerId.isNotBlank() && outMap[ball.nonStrikerId] == "retired hurt") {
                outMap.remove(ball.nonStrikerId)
            }

            if (ball.isWicket && ball.dismissedPlayerId.isNotBlank()) {
                touch(ball.dismissedPlayerId)
                val dismissal = DismissalType.fromWire(ball.dismissalType)
                val bName = playersById[ball.bowlerId]?.name ?: ""
                val fName = playersById[ball.fielderId]?.name ?: ""
                val desc = when (dismissal) {
                    DismissalType.BOWLED -> "b $bName"
                    DismissalType.CAUGHT -> if (fName.isNotBlank()) "c $fName b $bName" else "c & b $bName"
                    DismissalType.LBW -> "lbw b $bName"
                    DismissalType.STUMPED -> if (fName.isNotBlank()) "st $fName b $bName" else "st b $bName"
                    DismissalType.RUN_OUT -> if (fName.isNotBlank()) "run out ($fName)" else "run out"
                    DismissalType.HIT_WICKET -> "hit wkt b $bName"
                    DismissalType.RETIRED_HURT -> "retired hurt"
                    DismissalType.RETIRED_OUT -> "retired out"
                    DismissalType.NONE -> ""
                }
                outMap[ball.dismissedPlayerId] = desc
            }
        }
        touch(activeStrikerId)
        touch(activeNonStrikerId)

        return order.mapIndexed { idx, pid ->
            val dismissalDesc = if (pid == activeStrikerId || pid == activeNonStrikerId) {
                outMap[pid]?.takeUnless { it == "retired hurt" }
            } else {
                outMap[pid]
            }
            BatterMatchLine(
                playerId = pid,
                playerName = playersById[pid]?.name ?: "Batter",
                runs = runs[pid] ?: 0,
                balls = balls[pid] ?: 0,
                fours = fours[pid] ?: 0,
                sixes = sixes[pid] ?: 0,
                isOut = dismissalDesc != null && dismissalDesc != "retired hurt",
                dismissalText = dismissalDesc ?: "not out",
                battingOrder = idx + 1
            )
        }
    }

    fun extractBowlingLines(
        innings: InningsDoc?,
        playersById: Map<String, Player>,
        ballsPerOver: Int = 6
    ): List<BowlerMatchLine> {
        if (innings == null) return emptyList()
        val order = mutableListOf<String>()
        val legalBalls = mutableMapOf<String, Int>()
        val runsConceded = mutableMapOf<String, Int>()
        val wickets = mutableMapOf<String, Int>()
        val wides = mutableMapOf<String, Int>()
        val noBalls = mutableMapOf<String, Int>()
        val overRunsByBowler = mutableMapOf<Pair<String, Long>, Int>()
        val overBallsByBowler = mutableMapOf<Pair<String, Long>, Int>()

        innings.parsedBalls().forEach { ball ->
            val bid = ball.bowlerId
            val extra = ExtraType.fromWire(ball.extraType)
            if (bid.isBlank() || extra == ExtraType.PENALTY) return@forEach
            if (bid !in order) order += bid
            val dismissal = DismissalType.fromWire(ball.dismissalType)

            if (ball.isLegalDelivery) {
                legalBalls[bid] = (legalBalls[bid] ?: 0) + 1
                overBallsByBowler[bid to ball.overNumber] = (overBallsByBowler[bid to ball.overNumber] ?: 0) + 1
            }
            val charged = when (extra) {
                ExtraType.NONE -> ball.runsOffBat.toInt()
                ExtraType.WIDE, ExtraType.NO_BALL -> (ball.runsOffBat + ball.extraRuns).toInt()
                else -> 0
            }
            runsConceded[bid] = (runsConceded[bid] ?: 0) + charged
            overRunsByBowler[bid to ball.overNumber] = (overRunsByBowler[bid to ball.overNumber] ?: 0) + charged

            if (extra == ExtraType.WIDE) wides[bid] = (wides[bid] ?: 0) + 1
            if (extra == ExtraType.NO_BALL) noBalls[bid] = (noBalls[bid] ?: 0) + 1
            if (ball.isWicket && isBowlerCreditedWicket(dismissal)) {
                wickets[bid] = (wickets[bid] ?: 0) + 1
            }
        }

        return order.map { bid ->
            val maidens = overBallsByBowler.count { (key, count) ->
                key.first == bid && count >= ballsPerOver && (overRunsByBowler[key] ?: 0) == 0
            }
            BowlerMatchLine(
                playerId = bid,
                playerName = playersById[bid]?.name ?: "Bowler",
                legalBalls = legalBalls[bid] ?: 0,
                maidens = maidens,
                runsConceded = runsConceded[bid] ?: 0,
                wickets = wickets[bid] ?: 0,
                wides = wides[bid] ?: 0,
                noBalls = noBalls[bid] ?: 0
            )
        }
    }

    fun extractOverBars(innings: InningsDoc?): List<OverSummaryBar> {
        if (innings == null) return emptyList()
        val balls = innings.parsedBalls()
        if (balls.isEmpty()) return emptyList()
        val maxOver = balls.maxOf { it.overNumber.toInt() }
        var cumulative = 0
        return (0..maxOver).map { overIdx ->
            val overBalls = balls.filter { it.overNumber.toInt() == overIdx }
            val runs = overBalls.sumOf { it.totalBallRuns.toInt() }
            val wkts = overBalls.count { it.isWicket && it.dismissalType != DismissalType.RETIRED_HURT.wireValue }
            cumulative += runs
            OverSummaryBar(
                overNumber = overIdx + 1,
                runsInOver = runs,
                wicketsInOver = wkts,
                cumulativeRuns = cumulative
            )
        }
    }

    fun extractFallOfWickets(
        innings: InningsDoc?,
        playersById: Map<String, Player>,
        ballsPerOver: Long = 6L
    ): List<FallOfWicket> {
        if (innings == null) return emptyList()
        var score = 0
        var legal = 0L
        var wktCount = 0
        val fow = mutableListOf<FallOfWicket>()
        innings.parsedBalls().forEach { ball ->
            score += ball.totalBallRuns.toInt()
            if (ball.isLegalDelivery) legal += 1L
            if (ball.isWicket && ball.dismissalType != DismissalType.RETIRED_HURT.wireValue) {
                wktCount += 1
                fow += FallOfWicket(
                    wicketNumber = wktCount,
                    scoreAtFall = score,
                    overText = formatOvers(legal, ballsPerOver),
                    batterName = playersById[ball.dismissedPlayerId]?.name ?: "Batter"
                )
            }
        }
        return fow
    }

    fun currentOverBalls(innings: InningsDoc?, ballsPerOver: Long = 6L): List<BallEvent> {
        if (innings == null) return emptyList()
        val balls = innings.parsedBalls()
        if (balls.isEmpty()) return emptyList()
        val activeOver = innings.legalBalls / max(1L, ballsPerOver)
        val lastBall = balls.last()
        val targetOver = if (innings.legalBalls % ballsPerOver == 0L && lastBall.overNumber == activeOver - 1L && lastBall.isLegalDelivery) {
            lastBall.overNumber
        } else {
            activeOver
        }
        return balls.filter { it.overNumber == targetOver }
    }

    private fun buildCommentary(
        overNumber: Long,
        ballInOver: Long,
        bowlerName: String,
        strikerName: String,
        runsOffBat: Long,
        extraType: ExtraType,
        totalExtraRuns: Long,
        isWicket: Boolean,
        dismissalType: DismissalType,
        fielderName: String,
        shotZone: Int
    ): String {
        val overLabel = "$overNumber.$ballInOver"
        val zoneText = if (shotZone in shotZoneLabels.indices) " toward ${shotZoneLabels[shotZone]}" else ""
        if (isWicket) {
            val how = when (dismissalType) {
                DismissalType.CAUGHT -> if (fielderName.isNotBlank()) "☝️ OUT! Caught by $fielderName" else "☝️ OUT! Caught & bowled"
                DismissalType.BOWLED -> "☝️💥 OUT! Clean bowled"
                DismissalType.LBW -> "☝️🎯 OUT! Trapped LBW"
                DismissalType.STUMPED -> if (fielderName.isNotBlank()) "☝️⚡ OUT! Stumped by $fielderName" else "☝️⚡ OUT! Stumped"
                DismissalType.RUN_OUT -> if (fielderName.isNotBlank()) "☝️🏃 OUT! Run out ($fielderName)" else "☝️🏃 OUT! Run out"
                DismissalType.HIT_WICKET -> "☝️💥 OUT! Hit wicket"
                DismissalType.RETIRED_HURT -> "🩹 $strikerName retires hurt (may return)"
                DismissalType.RETIRED_OUT -> "☝️ OUT! $strikerName retired out"
                DismissalType.NONE -> ""
            }
            return "$overLabel $bowlerName to $strikerName: $how!"
        }
        val eventText = when (extraType) {
            ExtraType.WIDE -> "🙅‍♂️ Wide ($totalExtraRuns run${if (totalExtraRuns == 1L) "" else "s"})"
            ExtraType.NO_BALL -> "🚨💣 NO BALL! ${runsOffBat} off bat + $totalExtraRuns extra$zoneText"
            ExtraType.BYE -> "$totalExtraRuns bye${if (totalExtraRuns == 1L) "" else "s"}"
            ExtraType.LEG_BYE -> "$totalExtraRuns leg bye${if (totalExtraRuns == 1L) "" else "s"}"
            ExtraType.PENALTY -> "🚩 PENALTY! +$totalExtraRuns runs awarded to batting side"
            ExtraType.NONE -> when (runsOffBat) {
                0L -> "Dot ball, tight line"
                4L -> "⚡🔥 FOUR!$zoneText"
                6L -> "🚀💥 MAXIMUM SIX!$zoneText"
                else -> "$runsOffBat run${if (runsOffBat == 1L) "" else "s"}$zoneText"
            }
        }
        return "$overLabel $bowlerName to $strikerName: $eventText"
    }
}
