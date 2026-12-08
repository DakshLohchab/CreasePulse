package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.roundToLong

data class DlsCalculationResult(
    val revisedTargetRuns: Long,
    val parScore: Long,
    val team1ResourcePct: Double,
    val team2ResourcePct: Double
)

data class ProjectedScoreEstimate(
    val rateLabel: String,
    val rpo: Double,
    val projectedRuns: Long
)

data class LivePartnershipStats(
    val totalRuns: Long,
    val totalBalls: Long,
    val strikerRuns: Long,
    val strikerBalls: Long,
    val nonStrikerRuns: Long,
    val nonStrikerBalls: Long,
    val extrasInPartnership: Long
)

object CricketCalculators {

    /**
     * Standard-edition DLS-style resource percentage curve (oversRemaining -> percentage remaining for 0..9 wickets lost).
     * Scaled cleanly so it works for T20, ODIs, and short 5–12 over local/turf matches alike.
     */
    fun resourcePercentage(
        oversRemaining: Double,
        wicketsLost: Int,
        fullQuotaOvers: Double = 20.0
    ): Double {
        val w = wicketsLost.coerceIn(0, 9)
        val normalizedOvers = if (fullQuotaOvers > 0.0) {
            (oversRemaining.coerceAtLeast(0.0) / fullQuotaOvers.coerceAtLeast(1.0)) * 50.0
        } else {
            0.0
        }
        if (normalizedOvers <= 0.0) return 0.0
        // Exponential decay curve closely matching standard Duckworth-Lewis-Stern resource decay by wicket
        val wicketFactor = listOf(1.0, 0.96, 0.90, 0.82, 0.72, 0.60, 0.47, 0.34, 0.21, 0.09)[w]
        val baseCurve = 100.0 * (1.0 - kotlin.math.exp(-0.045 * normalizedOvers)) / (1.0 - kotlin.math.exp(-0.045 * 50.0))
        return (baseCurve * wicketFactor).coerceIn(0.0, 100.0)
    }

    /**
     * Computes revised DLS Par Score and Chasing Target when rain reduces overs.
     */
    fun calculateDlsTarget(
        team1Runs: Long,
        originalMaxOvers: Int,
        revisedTeam2Overs: Int,
        team2OversBowledSoFar: Double = 0.0,
        team2WicketsLostAtInterruption: Int = 0
    ): DlsCalculationResult {
        val orig = originalMaxOvers.coerceAtLeast(1).toDouble()
        val rev = revisedTeam2Overs.coerceIn(1, originalMaxOvers.coerceAtLeast(1)).toDouble()
        val r1 = 100.0 // Team 1 assumed full innings resource unless reduced mid-innings
        val oversLeft = (rev - team2OversBowledSoFar).coerceAtLeast(0.0)
        val resourceUsedBeforeInterruption = if (team2OversBowledSoFar > 0.0) {
            100.0 - resourcePercentage(orig - team2OversBowledSoFar, team2WicketsLostAtInterruption, orig)
        } else 0.0
        val resourceAvailableForRemainder = resourcePercentage(oversLeft, team2WicketsLostAtInterruption, orig)
        val r2 = (resourceUsedBeforeInterruption + resourceAvailableForRemainder).coerceIn(5.0, 120.0)

        val parScore = ((team1Runs.toDouble() * r2) / r1).toLong()
        val revisedTarget = parScore + 1L
        return DlsCalculationResult(
            revisedTargetRuns = revisedTarget,
            parScore = parScore,
            team1ResourcePct = r1,
            team2ResourcePct = r2
        )
    }

    fun calculateProjectedScores(
        currentRuns: Long,
        legalBalls: Long,
        oversPerInnings: Long,
        ballsPerOver: Long
    ): List<ProjectedScoreEstimate> {
        val bpo = ballsPerOver.coerceAtLeast(1L)
        val totalBalls = (oversPerInnings * bpo).coerceAtLeast(1L)
        val remainingBalls = (totalBalls - legalBalls).coerceAtLeast(0L)
        val remainingOvers = remainingBalls.toDouble() / bpo.toDouble()
        val crr = CricketScoringEngine.currentRunRate(currentRuns, legalBalls, bpo)
        val projectedCrr = currentRuns + (crr * remainingOvers).roundToLong()

        val estimates = mutableListOf(
            ProjectedScoreEstimate("CRR", crr, projectedCrr)
        )
        listOf(8.0, 10.0, 12.0).forEach { rpo ->
            estimates += ProjectedScoreEstimate(
                rateLabel = "${rpo.toInt()} RPO",
                rpo = rpo,
                projectedRuns = currentRuns + (rpo * remainingOvers).roundToLong()
            )
        }
        return estimates
    }

    fun extractLivePartnership(
        match: Match,
        innings: InningsDoc?
    ): LivePartnershipStats {
        if (innings == null) {
            return LivePartnershipStats(match.partnershipRuns, match.partnershipBalls, 0L, 0L, 0L, 0L, 0L)
        }
        val balls = innings.parsedBalls()
        // Walk backwards from most recent ball until previous permanent wicket or start of innings
        val currentStandBalls = mutableListOf<BallEvent>()
        for (idx in balls.indices.reversed()) {
            val b = balls[idx]
            val dismissal = DismissalType.fromWire(b.dismissalType)
            if (b.isWicket && dismissal != DismissalType.RETIRED_HURT) break
            currentStandBalls += b
        }

        var strikerRuns = 0L
        var strikerBalls = 0L
        var nonStrikerRuns = 0L
        var nonStrikerBalls = 0L
        var extras = 0L
        var totalRuns = 0L
        var legalBallsCount = 0L

        currentStandBalls.forEach { b ->
            totalRuns += b.totalBallRuns
            if (b.isLegalDelivery) legalBallsCount += 1L
            val extra = ExtraType.fromWire(b.extraType)
            extras += b.extraRuns
            if (b.strikerId == match.strikerId) {
                if (extra == ExtraType.NONE || extra == ExtraType.NO_BALL) strikerRuns += b.runsOffBat
                if (extra != ExtraType.WIDE && extra != ExtraType.PENALTY) strikerBalls += 1L
            } else if (b.strikerId == match.nonStrikerId) {
                if (extra == ExtraType.NONE || extra == ExtraType.NO_BALL) nonStrikerRuns += b.runsOffBat
                if (extra != ExtraType.WIDE && extra != ExtraType.PENALTY) nonStrikerBalls += 1L
            }
        }

        val effectiveTotalRuns = if (balls.isEmpty() || totalRuns < match.partnershipRuns) {
            maxOf(totalRuns, match.partnershipRuns)
        } else totalRuns
        val effectiveTotalBalls = if (balls.isEmpty() || legalBallsCount < match.partnershipBalls) {
            maxOf(legalBallsCount, match.partnershipBalls)
        } else legalBallsCount

        return LivePartnershipStats(
            totalRuns = effectiveTotalRuns,
            totalBalls = effectiveTotalBalls,
            strikerRuns = strikerRuns,
            strikerBalls = strikerBalls,
            nonStrikerRuns = nonStrikerRuns,
            nonStrikerBalls = nonStrikerBalls,
            extrasInPartnership = extras
        )
    }

    fun buildShareableTextSummary(
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        playersById: Map<String, Player>
    ): String {
        val bpo = match.ballsPerOver.coerceAtLeast(4L)
        val team1Name = if (match.innings1TeamId == match.teamAId) match.teamAName else match.teamBName
        val team2Name = if (match.innings2TeamId == match.teamAId) match.teamAName else match.teamBName
        val sb = StringBuilder()
        sb.appendLine("🏏 ${match.teamAName} vs ${match.teamBName}${if (match.isSuperOver) " (SUPER OVER)" else ""}")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("$team1Name: ${match.innings1Runs}/${match.innings1Wickets} (${CricketScoringEngine.formatOvers(match.innings1LegalBalls, bpo)} ov)")
        if (innings2 != null || match.currentInnings == 2L || match.status == MatchStatus.COMPLETED.wireValue) {
            sb.appendLine("$team2Name: ${match.innings2Runs}/${match.innings2Wickets} (${CricketScoringEngine.formatOvers(match.innings2LegalBalls, bpo)} ov)")
        } else if (match.targetRuns > 0L) {
            sb.appendLine("Target for $team2Name: ${match.targetRuns}")
        }
        if (match.resultText.isNotBlank()) {
            sb.appendLine("🏆 ${match.resultText}")
        }
        if (match.mvpPlayerName.isNotBlank()) {
            sb.appendLine("⭐ Player of the Match: ${match.mvpPlayerName}")
        }

        val activeInn = if (match.currentInnings == 2L && innings2 != null) innings2 else innings1
        val topBat = CricketScoringEngine.extractBattingLines(activeInn, playersById, match.strikerId, match.nonStrikerId)
            .sortedByDescending { it.runs }
            .take(3)
        if (topBat.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Top Batters:")
            topBat.forEach { b ->
                sb.appendLine("• ${b.playerName}: ${b.runs} (${b.balls}) [${b.fours}x4, ${b.sixes}x6]")
            }
        }
        val topBowl = CricketScoringEngine.extractBowlingLines(activeInn, playersById, bpo.toInt())
            .sortedWith(compareByDescending<BowlerMatchLine> { it.wickets }.thenBy { it.runsConceded })
            .take(3)
        if (topBowl.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Top Bowlers:")
            topBowl.forEach { bw ->
                sb.appendLine("• ${bw.playerName}: ${bw.wickets}/${bw.runsConceded} (${bw.oversFormatted(bpo.toInt())} ov)")
            }
        }
        sb.appendLine()
        sb.append("Scored on CreasePulse")
        return sb.toString()
    }

    fun renderAndShareScorecardImage(
        context: Context,
        match: Match,
        innings1: InningsDoc?,
        innings2: InningsDoc?,
        playersById: Map<String, Player>,
        isDarkStyle: Boolean
    ): Result<Intent> = runCatching {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = if (isDarkStyle) 0xFF0B1210.toInt() else 0xFFF4F8F5.toInt()
        val cardColor = if (isDarkStyle) 0xFF17241F.toInt() else 0xFFFFFFFF.toInt()
        val accentColor = if (isDarkStyle) 0xFF10E88A.toInt() else 0xFF047857.toInt()
        val goldColor = if (isDarkStyle) 0xFFF59E0B.toInt() else 0xFFB45309.toInt()
        val textPrimary = if (isDarkStyle) 0xFFF4F7F5.toInt() else 0xFF0D2118.toInt()
        val textMuted = if (isDarkStyle) 0xFF94A89E.toInt() else 0xFF425E51.toInt()

        canvas.drawColor(bgColor)

        val paintCard = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val paintBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 34f
        }
        val paintMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 28f
        }
        val paintGold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = goldColor
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val bpo = match.ballsPerOver.coerceAtLeast(4L)
        val team1Name = if (match.innings1TeamId == match.teamAId) match.teamAName else match.teamBName
        val team2Name = if (match.innings2TeamId == match.teamAId) match.teamAName else match.teamBName

        // Header card
        val headerRect = RectF(48f, 48f, width - 48f, 340f)
        canvas.drawRoundRect(headerRect, 32f, 32f, paintCard)
        canvas.drawRoundRect(headerRect, 32f, 32f, paintBorder)
        canvas.drawText("CREASEPULSE MATCH SUMMARY", 84f, 114f, paintTitle)
        canvas.drawText("${match.teamAShort} vs ${match.teamBShort}", 84f, 185f, paintHeader)
        canvas.drawText(
            "$team1Name: ${match.innings1Runs}/${match.innings1Wickets} (${CricketScoringEngine.formatOvers(match.innings1LegalBalls, bpo)} ov)",
            84f,
            245f,
            paintBody
        )
        val inn2Text = if (innings2 != null || match.currentInnings == 2L || match.status == MatchStatus.COMPLETED.wireValue) {
            "$team2Name: ${match.innings2Runs}/${match.innings2Wickets} (${CricketScoringEngine.formatOvers(match.innings2LegalBalls, bpo)} ov)"
        } else {
            "$team2Name: Yet to bat"
        }
        canvas.drawText(inn2Text, 84f, 298f, paintBody)

        // Result strip
        var yCursor = 400f
        if (match.resultText.isNotBlank()) {
            canvas.drawText(match.resultText, 64f, yCursor, paintGold)
            yCursor += 55f
        }
        if (match.mvpPlayerName.isNotBlank()) {
            canvas.drawText("Player of the Match: ${match.mvpPlayerName}", 64f, yCursor, paintMuted)
            yCursor += 60f
        }

        val activeInn = if (match.currentInnings == 2L && innings2 != null) innings2 else innings1
        val batLines = CricketScoringEngine.extractBattingLines(activeInn, playersById, match.strikerId, match.nonStrikerId).take(5)
        val bowlLines = CricketScoringEngine.extractBowlingLines(activeInn, playersById, bpo.toInt()).take(5)

        // Batting card
        val batCardTop = yCursor + 10f
        val batCardBottom = batCardTop + 120f + (batLines.size * 58f)
        canvas.drawRoundRect(RectF(48f, batCardTop, width - 48f, batCardBottom), 28f, 28f, paintCard)
        canvas.drawText("TOP BATTING PERFORMANCES", 84f, batCardTop + 62f, paintTitle)
        batLines.forEachIndexed { idx, line ->
            val ly = batCardTop + 122f + idx * 58f
            canvas.drawText(line.playerName.take(22), 84f, ly, paintBody)
            canvas.drawText("${line.runs} (${line.balls})  4s:${line.fours} 6s:${line.sixes}", 580f, ly, paintMuted)
        }

        // Bowling card
        val bowlCardTop = batCardBottom + 36f
        val bowlCardBottom = (bowlCardTop + 120f + (bowlLines.size * 58f)).coerceAtMost(height - 90f)
        canvas.drawRoundRect(RectF(48f, bowlCardTop, width - 48f, bowlCardBottom), 28f, 28f, paintCard)
        canvas.drawText("TOP BOWLING SPELLS", 84f, bowlCardTop + 62f, paintTitle)
        bowlLines.forEachIndexed { idx, line ->
            val ly = bowlCardTop + 122f + idx * 58f
            if (ly < bowlCardBottom - 16f) {
                canvas.drawText(line.playerName.take(22), 84f, ly, paintBody)
                canvas.drawText("${line.wickets}/${line.runsConceded} (${line.oversFormatted(bpo.toInt())} ov)", 580f, ly, paintMuted)
            }
        }

        canvas.drawText("Generated by CreasePulse", 48f, height - 36f, paintMuted)

        val dir = File(context.cacheDir, "scorecards").apply { mkdirs() }
        val file = File(dir, "scorecard_${match.id}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildShareableTextSummary(match, innings1, innings2, playersById))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
