package com.example.domain

import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

enum class HatTrickStatus {
    NONE,
    ON_HAT_TRICK,
    HAT_TRICK_COMPLETED
}

enum class MomentumTrend {
    BATTING_SURGE,
    BOWLING_SQUEEZE,
    BALANCED
}

data class BowlerSpellSummary(
    val bowlerId: String,
    val bowlerName: String,
    val spellOversText: String,
    val spellLegalBalls: Int,
    val spellRuns: Int,
    val spellWickets: Int,
    val spellDots: Int,
    val spellEconomy: Double,
    val matchWickets: Int,
    val matchRunsConceded: Int,
    val hatTrickStatus: HatTrickStatus
)

data class MatchIntelligenceSnapshot(
    val battingWinPct: Int,
    val bowlingWinPct: Int,
    val battingTeamShort: String,
    val bowlingTeamShort: String,
    val winSummaryText: String,
    val consecutiveDots: Int,
    val last6Runs: Int,
    val last6Wickets: Int,
    val momentumTrend: MomentumTrend,
    val momentumBadgeText: String,
    val pressureMeterFraction: Float,
    val bowlerSpell: BowlerSpellSummary?,
    val pressureScorePct: Int = (pressureMeterFraction * 100f).roundToInt().coerceIn(0, 100),
    val pressureLevelLabel: String = "BALANCED",
    val battingMomentumPct: Int = 50,
    val winProbDeltaPct: Int = 0,
    val winProbHistory: List<Int> = emptyList(),
    val last6Boundaries: Int = 0,
    val last6Dots: Int = 0,
    val currentRunRate: Double = 0.0,
    val requiredRunRate: Double? = null
)

object MatchIntelligenceEngine {

    fun analyze(
        match: Match,
        activeInnings: InningsDoc?,
        playersById: Map<String, Player>
    ): MatchIntelligenceSnapshot {
        val bpo = match.ballsPerOver.toInt().coerceAtLeast(4)
        val battingShort = if (match.battingTeamId == match.teamAId) match.teamAShort else match.teamBShort
        val bowlingShort = if (match.bowlingTeamId == match.teamAId) match.teamAShort else match.teamBShort
        val balls = activeInnings?.parsedBalls().orEmpty()

        val (batPct, bowlPct, winText) = computeWinProbability(match, activeInnings, battingShort, bowlingShort)

        val currentRuns = activeInnings?.totalRuns ?: match.activeRuns
        val legalBalls = activeInnings?.legalBalls ?: match.activeLegalBalls
        val crr = CricketScoringEngine.currentRunRate(currentRuns, legalBalls, bpo.toLong())
        val rrr = if (match.currentInnings == 2L && match.targetRuns > 0L) {
            CricketScoringEngine.requiredRunRate(
                match.targetRuns,
                currentRuns,
                legalBalls,
                match.oversPerInnings,
                bpo.toLong()
            )
        } else null

        // Consecutive legal dot balls at tail of active innings
        var consecutiveDots = 0
        for (i in balls.indices.reversed()) {
            val b = balls[i]
            val extra = ExtraType.fromWire(b.extraType)
            if (extra == ExtraType.PENALTY) continue
            if (b.isLegalDelivery && b.totalBallRuns == 0L && !b.isWicket) {
                consecutiveDots += 1
            } else {
                break
            }
        }

        val last6 = balls.filter { ExtraType.fromWire(it.extraType) != ExtraType.PENALTY }.takeLast(6)
        val last6Runs = last6.sumOf { it.totalBallRuns.toInt() }
        val last6Wkts = last6.count {
            it.isWicket && DismissalType.fromWire(it.dismissalType) != DismissalType.RETIRED_HURT
        }
        val boundariesInLast6 = last6.count { it.runsOffBat >= 4L }
        val dotsInLast6 = last6.count { it.isLegalDelivery && it.totalBallRuns == 0L && !it.isWicket }

        // Chase rate squeeze contributes additional batting pressure when RRR climbs above CRR
        val chaseRatePressureBoost = if (rrr != null && legalBalls > 0L) {
            when {
                rrr - crr >= 4.0 -> 0.24f
                rrr - crr >= 2.0 -> 0.14f
                crr - rrr >= 2.5 -> -0.14f
                else -> 0f
            }
        } else 0f

        // Pressure fraction [0f..1f]: higher when bowler builds dots/wickets or RRR squeezes; lower on boundary blitz
        val pressureScore = (
            0.26f +
                (consecutiveDots * 0.16f) +
                (last6Wkts * 0.28f) +
                (if (last6.size >= 4 && last6Runs <= 3) 0.20f else 0f) +
                chaseRatePressureBoost -
                (boundariesInLast6 * 0.16f) -
                (if (last6Runs >= 12) 0.14f else 0f)
            ).coerceIn(0.06f, 0.98f)
        val pressurePct = (pressureScore * 100f).roundToInt().coerceIn(0, 100)

        val pressureLevelLabel = when {
            pressurePct >= 78 -> "EXTREME PRESSURE"
            pressurePct >= 58 -> "HIGH PRESSURE"
            pressurePct >= 40 -> "TIGHT BATTLE"
            pressurePct >= 22 -> "BATTING FLOW"
            else -> "BATTING BLITZ"
        }

        // Batting momentum gauge [0..100]: inverse of bowling squeeze pressure blended with recent runs
        val battingMomentumPct = ((1f - pressureScore) * 100f).roundToInt().coerceIn(5, 95)

        val (trend, badge) = when {
            last6Wkts >= 2 -> MomentumTrend.BOWLING_SQUEEZE to "☝️ $last6Wkts Wkts in last 6 balls!"
            consecutiveDots >= 3 -> MomentumTrend.BOWLING_SQUEEZE to "🧱 $consecutiveDots Dots in a row • Pressure!"
            last6Runs >= 12 || boundariesInLast6 >= 2 -> MomentumTrend.BATTING_SURGE to "🔥 Surge: $last6Runs runs off last ${last6.size}"
            last6Wkts == 1 && last6Runs <= 6 -> MomentumTrend.BOWLING_SQUEEZE to "🎯 Wicket + Tight Over ($last6Runs/1)"
            balls.isEmpty() -> MomentumTrend.BALANCED to "⚡ Ready for Kickoff"
            else -> MomentumTrend.BALANCED to "⚖️ Last ${last6.size}: $last6Runs/$last6Wkts"
        }

        // Compute ball-by-ball win probability timeline & latest-ball swing delta
        val winTimeline = computeWinProbabilityHistory(match, balls, batPct)
        val winProbDelta = if (winTimeline.size >= 2) {
            winTimeline.last() - winTimeline[winTimeline.lastIndex - 1]
        } else {
            0
        }

        val effectiveBowlerId = match.bowlerId.ifBlank {
            balls.lastOrNull { it.bowlerId.isNotBlank() }?.bowlerId.orEmpty()
        }
        val spell = computeBowlerSpell(
            activeBowlerId = effectiveBowlerId,
            bowlerName = playersById[effectiveBowlerId]?.name ?: "Bowler",
            balls = balls,
            playersById = playersById,
            activeInnings = activeInnings,
            ballsPerOver = bpo
        )

        return MatchIntelligenceSnapshot(
            battingWinPct = batPct,
            bowlingWinPct = bowlPct,
            battingTeamShort = battingShort.ifBlank { "BAT" },
            bowlingTeamShort = bowlingShort.ifBlank { "BOWL" },
            winSummaryText = winText,
            consecutiveDots = consecutiveDots,
            last6Runs = last6Runs,
            last6Wickets = last6Wkts,
            momentumTrend = trend,
            momentumBadgeText = badge,
            pressureMeterFraction = pressureScore,
            bowlerSpell = spell,
            pressureScorePct = pressurePct,
            pressureLevelLabel = pressureLevelLabel,
            battingMomentumPct = battingMomentumPct,
            winProbDeltaPct = winProbDelta,
            winProbHistory = winTimeline,
            last6Boundaries = boundariesInLast6,
            last6Dots = dotsInLast6,
            currentRunRate = crr,
            requiredRunRate = rrr
        )
    }

    private fun computeWinProbabilityHistory(
        match: Match,
        balls: List<BallEvent>,
        latestBatPct: Int
    ): List<Int> {
        if (balls.isEmpty()) return listOf(latestBatPct)
        val checkpoints = mutableListOf(50)
        var runningRuns = 0L
        var runningWkts = 0L
        var runningLegal = 0L

        val liveMatchTemplate = if (match.status == MatchStatus.COMPLETED.wireValue) {
            match.copy(status = MatchStatus.LIVE.wireValue)
        } else {
            match
        }

        balls.forEach { b ->
            runningRuns += b.totalBallRuns
            if (b.isLegalDelivery) runningLegal += 1L
            if (b.isWicket && DismissalType.fromWire(b.dismissalType) != DismissalType.RETIRED_HURT) {
                runningWkts += 1L
            }
            val syntheticInnings = InningsDoc(
                id = match.currentInnings.toString(),
                matchId = match.id,
                inningsNumber = match.currentInnings,
                totalRuns = runningRuns,
                wickets = runningWkts,
                legalBalls = runningLegal
            )
            val (pct, _, _) = computeWinProbability(
                match = liveMatchTemplate,
                activeInnings = syntheticInnings,
                battingShort = match.teamAShort,
                bowlingShort = match.teamBShort
            )
            checkpoints.add(pct)
        }

        // Ensure final point matches actual match result (e.g., 100/0 on Completed)
        if (checkpoints.isNotEmpty()) {
            checkpoints[checkpoints.lastIndex] = latestBatPct
        }
        return if (checkpoints.size <= 18) checkpoints else checkpoints.takeLast(18)
    }

    private fun computeWinProbability(
        match: Match,
        activeInnings: InningsDoc?,
        battingShort: String,
        bowlingShort: String
    ): Triple<Int, Int, String> {
        if (match.status == MatchStatus.COMPLETED.wireValue) {
            return when {
                match.winnerTeamId == match.battingTeamId -> Triple(100, 0, "$battingShort Won!")
                match.winnerTeamId == match.bowlingTeamId -> Triple(0, 100, "$bowlingShort Won!")
                else -> Triple(50, 50, "Match Tied")
            }
        }

        val bpo = match.ballsPerOver.coerceAtLeast(4L)
        val totalBalls = (match.oversPerInnings * bpo).coerceAtLeast(1L)
        val maxWkts = if (match.isSuperOver) 2L else CricketScoringEngine.maxWickets(match.playersPerSide, match.lastManBatting)

        val currentRuns = activeInnings?.totalRuns ?: match.activeRuns
        val currentWkts = activeInnings?.wickets ?: match.activeWickets
        val legalBalls = activeInnings?.legalBalls ?: match.activeLegalBalls

        if (legalBalls == 0L && currentRuns == 0L && currentWkts == 0L) {
            return if (match.currentInnings == 2L && match.targetRuns > 0L) {
                Triple(50, 50, "$battingShort need ${match.targetRuns} • Even contest")
            } else {
                Triple(50, 50, "Even contest at kickoff")
            }
        }

        if (match.currentInnings == 2L && match.targetRuns > 0L) {
            if (currentRuns >= match.targetRuns) return Triple(100, 0, "$battingShort Clinched Chase")
            if (currentWkts >= maxWkts || legalBalls >= totalBalls) return Triple(0, 100, "$bowlingShort Defended Target")

            val runsNeeded = (match.targetRuns - currentRuns).coerceAtLeast(1L)
            val ballsRemaining = (totalBalls - legalBalls).coerceAtLeast(1L)
            val oversRemaining = ballsRemaining.toDouble() / bpo.toDouble()

            val resourceRemaining = CricketCalculators.resourcePercentage(
                oversRemaining = oversRemaining,
                wicketsLost = currentWkts.toInt(),
                fullQuotaOvers = match.oversPerInnings.toDouble()
            )
            val firstInningsTotal = max(1L, match.innings1Runs).toDouble()
            val expectedCapacity = firstInningsTotal * (resourceRemaining / 100.0)
            val surplus = expectedCapacity - runsNeeded.toDouble()

            val reqRate = CricketScoringEngine.requiredRunRate(
                match.targetRuns, currentRuns, legalBalls, match.oversPerInnings, bpo
            )
            val parRate = (firstInningsTotal / match.oversPerInnings.coerceAtLeast(1L).toDouble()).coerceAtLeast(4.0)
            val rateDiff = parRate - reqRate

            val z = (surplus / max(10.0, firstInningsTotal * 0.18)) + (rateDiff * 0.22)
            val prob = (1.0 / (1.0 + exp(-z))).coerceIn(0.03, 0.97)
            val batPct = (prob * 100.0).roundToInt().coerceIn(3, 97)
            val bowlPct = 100 - batPct
            val label = when {
                batPct >= 62 -> "$battingShort ahead ($batPct%)"
                bowlPct >= 62 -> "$bowlingShort on top ($bowlPct%)"
                else -> "Razor-tight chase!"
            }
            return Triple(batPct, bowlPct, label)
        } else {
            // 1st Innings: Compare pace + wickets lost vs format par RPO
            val oversBowled = legalBalls.toDouble() / bpo.toDouble()
            val parRpo = when {
                match.oversPerInnings <= 6L -> 9.2
                match.oversPerInnings <= 12L -> 8.2
                else -> 7.6
            }
            val currentRpo = if (oversBowled > 0.0) currentRuns.toDouble() / oversBowled else parRpo
            val completionFraction = (legalBalls.toDouble() / totalBalls.toDouble()).coerceIn(0.0, 1.0)
            val expectedWktsByNow = maxWkts.toDouble() * 0.55 * completionFraction
            val wicketBalance = expectedWktsByNow - currentWkts.toDouble()
            val runDiffPerOver = (currentRpo - parRpo) * (0.35 + 0.65 * completionFraction)

            val z = (runDiffPerOver * 0.35) + (wicketBalance * 0.48)
            val prob = (1.0 / (1.0 + exp(-z))).coerceIn(0.12, 0.88)
            val batPct = (prob * 100.0).roundToInt().coerceIn(12, 88)
            val bowlPct = 100 - batPct
            val label = when {
                batPct >= 60 -> "$battingShort commanding pace"
                bowlPct >= 60 -> "$bowlingShort choking runs"
                else -> "Balanced 1st innings battle"
            }
            return Triple(batPct, bowlPct, label)
        }
    }

    fun evaluateHatTrickStatus(bowlerId: String, balls: List<BallEvent>): HatTrickStatus {
        if (bowlerId.isBlank() || balls.isEmpty()) return HatTrickStatus.NONE
        val bowlerBalls = balls.filter {
            it.bowlerId == bowlerId && ExtraType.fromWire(it.extraType) != ExtraType.PENALTY
        }
        if (bowlerBalls.isEmpty()) return HatTrickStatus.NONE

        var trailingBowlerWickets = 0
        for (i in bowlerBalls.indices.reversed()) {
            val b = bowlerBalls[i]
            val dismissal = DismissalType.fromWire(b.dismissalType)
            if (b.isWicket && CricketScoringEngine.isBowlerCreditedWicket(dismissal)) {
                trailingBowlerWickets += 1
            } else {
                break
            }
        }

        val lastInningsBall = balls.lastOrNull()
        val lastBallWasThisBowlerWkt = lastInningsBall?.bowlerId == bowlerId &&
            lastInningsBall.isWicket &&
            CricketScoringEngine.isBowlerCreditedWicket(DismissalType.fromWire(lastInningsBall.dismissalType))

        return when {
            trailingBowlerWickets >= 3 && trailingBowlerWickets % 3 == 0 && lastBallWasThisBowlerWkt ->
                HatTrickStatus.HAT_TRICK_COMPLETED
            trailingBowlerWickets >= 2 && (trailingBowlerWickets % 3 == 2) ->
                HatTrickStatus.ON_HAT_TRICK
            else -> HatTrickStatus.NONE
        }
    }

    private fun computeBowlerSpell(
        activeBowlerId: String,
        bowlerName: String,
        balls: List<BallEvent>,
        playersById: Map<String, Player>,
        activeInnings: InningsDoc?,
        ballsPerOver: Int
    ): BowlerSpellSummary? {
        if (activeBowlerId.isBlank()) return null

        val matchLine = CricketScoringEngine
            .extractBowlingLines(activeInnings, playersById, ballsPerOver)
            .firstOrNull { it.playerId == activeBowlerId }

        val validBowlerBalls = balls.filter {
            it.bowlerId == activeBowlerId && ExtraType.fromWire(it.extraType) != ExtraType.PENALTY
        }
        val hatTrick = evaluateHatTrickStatus(activeBowlerId, balls)

        if (validBowlerBalls.isEmpty()) {
            return BowlerSpellSummary(
                bowlerId = activeBowlerId,
                bowlerName = bowlerName,
                spellOversText = "0.0",
                spellLegalBalls = 0,
                spellRuns = 0,
                spellWickets = 0,
                spellDots = 0,
                spellEconomy = 0.0,
                matchWickets = matchLine?.wickets ?: 0,
                matchRunsConceded = matchLine?.runsConceded ?: 0,
                hatTrickStatus = hatTrick
            )
        }

        // Determine current spell overs: walk backwards while bowler's overs are separated by <= 2 overs
        val oversAsc = validBowlerBalls.map { it.overNumber }.distinct().sorted()
        val spellOversSet = mutableSetOf<Long>()
        var expectedNextOver: Long? = null
        for (idx in oversAsc.indices.reversed()) {
            val ov = oversAsc[idx]
            if (expectedNextOver == null || (expectedNextOver - ov) <= 2L) {
                spellOversSet += ov
                expectedNextOver = ov
            } else {
                break
            }
        }

        val spellBallsList = validBowlerBalls.filter { it.overNumber in spellOversSet }
        var spellLegal = 0
        var spellRuns = 0
        var spellWkts = 0
        var spellDots = 0

        spellBallsList.forEach { b ->
            val extra = ExtraType.fromWire(b.extraType)
            val dismissal = DismissalType.fromWire(b.dismissalType)
            if (b.isLegalDelivery) spellLegal += 1
            if (b.isLegalDelivery && b.totalBallRuns == 0L && !b.isWicket) spellDots += 1
            spellRuns += when (extra) {
                ExtraType.NONE -> b.runsOffBat.toInt()
                ExtraType.WIDE, ExtraType.NO_BALL -> (b.runsOffBat + b.extraRuns).toInt()
                else -> 0
            }
            if (b.isWicket && CricketScoringEngine.isBowlerCreditedWicket(dismissal)) {
                spellWkts += 1
            }
        }

        val spellOversText = "${spellLegal / ballsPerOver}.${spellLegal % ballsPerOver}"
        val spellEcon = if (spellLegal > 0) (spellRuns * ballsPerOver.toDouble()) / spellLegal else 0.0

        return BowlerSpellSummary(
            bowlerId = activeBowlerId,
            bowlerName = bowlerName,
            spellOversText = spellOversText,
            spellLegalBalls = spellLegal,
            spellRuns = spellRuns,
            spellWickets = spellWkts,
            spellDots = spellDots,
            spellEconomy = spellEcon,
            matchWickets = matchLine?.wickets ?: 0,
            matchRunsConceded = matchLine?.runsConceded ?: 0,
            hatTrickStatus = hatTrick
        )
    }
}
