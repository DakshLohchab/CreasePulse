package com.example.domain

import com.example.data.model.BallEvent
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.abs

data class OfflineBatterStat(
    val id: String,
    val name: String,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val isStriker: Boolean
)

data class OfflineBowlerStat(
    val id: String,
    val name: String,
    val legalBalls: Int,
    val maidens: Int,
    val runsConceded: Int,
    val wickets: Int
)

data class OfflineBallChip(
    val chip: String,
    val runsOffBat: Int,
    val extraRuns: Int,
    val extraType: String,
    val isWicket: Boolean,
    val commentary: String
)

data class OfflineMatchSnapshot(
    val matchId: String,
    val matchTitle: String,
    val coachScorerName: String,
    val teamAName: String,
    val teamAShort: String,
    val teamBName: String,
    val teamBShort: String,
    val oversPerInnings: Int,
    val ballsPerOver: Int,
    val currentInnings: Int,
    val status: String,
    val innings1Runs: Long,
    val innings1Wickets: Long,
    val innings1Balls: Long,
    val innings2Runs: Long,
    val innings2Wickets: Long,
    val innings2Balls: Long,
    val targetRuns: Long,
    val isFreeHit: Boolean,
    val partnershipRuns: Long,
    val partnershipBalls: Long,
    val striker: OfflineBatterStat?,
    val nonStriker: OfflineBatterStat?,
    val bowler: OfflineBowlerStat?,
    val recentBalls: List<OfflineBallChip>,
    val resultText: String,
    val generatedAtEpochSec: Long
)

class QrBitMatrix(val size: Int) {
    private val modules = Array(size) { BooleanArray(size) }
    private val isFunction = Array(size) { BooleanArray(size) }

    fun get(x: Int, y: Int): Boolean = modules[y][x]

    fun setFunctionModule(x: Int, y: Int, isDark: Boolean) {
        if (x in 0 until size && y in 0 until size) {
            modules[y][x] = isDark
            isFunction[y][x] = true
        }
    }

    fun isFunctionModule(x: Int, y: Int): Boolean = isFunction[y][x]

    fun setDataModule(x: Int, y: Int, isDark: Boolean) {
        modules[y][x] = isDark
    }

    fun copy(): QrBitMatrix {
        val c = QrBitMatrix(size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                c.modules[y][x] = modules[y][x]
                c.isFunction[y][x] = isFunction[y][x]
            }
        }
        return c
    }
}

/**
 * Pure-Kotlin standards-compliant ISO/IEC 18004 QR Code Generator (Byte mode, Versions 1..20, ECC Level L).
 */
object OfflineQrCodeCodec {

    private const val SYNC_PREFIX = "#CP1:"

    // Total data codewords at Error Correction Level L for Versions 1..20
    private val DATA_CODEWORDS_L = intArrayOf(
        0,
        19, 34, 55, 80, 108, 136, 156, 194, 232, 274,
        324, 370, 428, 461, 523, 589, 647, 721, 795, 861
    )

    // EC codewords per block at Level L for Versions 1..20
    private val EC_CODEWORDS_PER_BLOCK_L = intArrayOf(
        0,
        7, 10, 15, 20, 26, 18, 20, 24, 30, 18,
        20, 24, 26, 30, 22, 24, 28, 30, 28, 28
    )

    // Number of Error Correction blocks at Level L for Versions 1..20
    private val NUM_EC_BLOCKS_L = intArrayOf(
        0,
        1, 1, 1, 1, 1, 2, 2, 2, 2, 4,
        4, 4, 4, 4, 6, 6, 6, 6, 7, 8
    )

    fun buildSnapshot(
        match: Match,
        matchTitle: String,
        activeInnings: InningsDoc?,
        playersById: Map<String, Player>,
        battingLines: List<BatterMatchLine>,
        bowlingLines: List<BowlerMatchLine>
    ): OfflineMatchSnapshot {
        val bpo = match.ballsPerOver.toInt().coerceAtLeast(4)
        val strikerLine = battingLines.firstOrNull { it.playerId == match.strikerId }
        val nonStrikerLine = battingLines.firstOrNull { it.playerId == match.nonStrikerId }
        val bowlerLine = bowlingLines.firstOrNull { it.playerId == match.bowlerId }

        val strikerPlayer = playersById[match.strikerId]
        val nonStrikerPlayer = playersById[match.nonStrikerId]
        val bowlerPlayer = playersById[match.bowlerId]

        val strikerStat = if (strikerPlayer != null || strikerLine != null) {
            OfflineBatterStat(
                id = match.strikerId,
                name = strikerLine?.playerName ?: strikerPlayer?.name ?: "Striker",
                runs = strikerLine?.runs ?: 0,
                balls = strikerLine?.balls ?: 0,
                fours = strikerLine?.fours ?: 0,
                sixes = strikerLine?.sixes ?: 0,
                isStriker = true
            )
        } else null

        val nonStrikerStat = if (match.nonStrikerId.isNotBlank() && (nonStrikerPlayer != null || nonStrikerLine != null)) {
            OfflineBatterStat(
                id = match.nonStrikerId,
                name = nonStrikerLine?.playerName ?: nonStrikerPlayer?.name ?: "Non-Striker",
                runs = nonStrikerLine?.runs ?: 0,
                balls = nonStrikerLine?.balls ?: 0,
                fours = nonStrikerLine?.fours ?: 0,
                sixes = nonStrikerLine?.sixes ?: 0,
                isStriker = false
            )
        } else null

        val bowlerStat = if (bowlerPlayer != null || bowlerLine != null) {
            OfflineBowlerStat(
                id = match.bowlerId,
                name = bowlerLine?.playerName ?: bowlerPlayer?.name ?: "Bowler",
                legalBalls = bowlerLine?.legalBalls ?: 0,
                maidens = bowlerLine?.maidens ?: 0,
                runsConceded = bowlerLine?.runsConceded ?: 0,
                wickets = bowlerLine?.wickets ?: 0
            )
        } else null

        val parsedBalls: List<BallEvent> = activeInnings?.parsedBalls().orEmpty()
        val recentChips = parsedBalls.takeLast(8).map { b ->
            val chipLabel = when {
                b.isWicket -> "W"
                b.extraType == "wide" -> if (b.runsOffBat > 0) "${b.runsOffBat + b.extraRuns}wd" else "WD"
                b.extraType == "no_ball" -> if (b.runsOffBat > 0) "${b.runsOffBat}nb" else "NB"
                b.extraType == "bye" -> "${b.extraRuns}b"
                b.extraType == "leg_bye" -> "${b.extraRuns}lb"
                else -> b.runsOffBat.toString()
            }
            OfflineBallChip(
                chip = chipLabel,
                runsOffBat = b.runsOffBat.toInt(),
                extraRuns = b.extraRuns.toInt(),
                extraType = b.extraType,
                isWicket = b.isWicket,
                commentary = b.commentary.take(60)
            )
        }

        return OfflineMatchSnapshot(
            matchId = match.id,
            matchTitle = matchTitle.ifBlank { "${match.teamAShort} vs ${match.teamBShort}" },
            coachScorerName = match.activeScorerName.ifBlank { "Coach" },
            teamAName = match.teamAName,
            teamAShort = match.teamAShort,
            teamBName = match.teamBName,
            teamBShort = match.teamBShort,
            oversPerInnings = match.oversPerInnings.toInt().coerceAtLeast(1),
            ballsPerOver = bpo,
            currentInnings = match.currentInnings.toInt(),
            status = match.status,
            innings1Runs = match.innings1Runs,
            innings1Wickets = match.innings1Wickets,
            innings1Balls = match.innings1LegalBalls,
            innings2Runs = match.innings2Runs,
            innings2Wickets = match.innings2Wickets,
            innings2Balls = match.innings2LegalBalls,
            targetRuns = match.targetRuns,
            isFreeHit = match.isFreeHit,
            partnershipRuns = match.partnershipRuns,
            partnershipBalls = match.partnershipBalls,
            striker = strikerStat,
            nonStriker = nonStrikerStat,
            bowler = bowlerStat,
            recentBalls = recentChips,
            resultText = match.resultText,
            generatedAtEpochSec = System.currentTimeMillis() / 1000L
        )
    }

    /**
     * Generates a QR payload string.
     * - When [includeUniversalReadableHeader] is true, any standard phone camera scanning the QR
     *   shows a formatted live cricket scoreboard AND CreasePulse parses the embedded `#CP1:` token.
     * - When false (Compact Fast-Scan mode), only the compressed `#CP1:` token is encoded so the QR
     *   uses fewer modules and can be scanned from further away on the boundary line.
     */
    fun encodePayload(
        snapshot: OfflineMatchSnapshot,
        includeUniversalReadableHeader: Boolean = true
    ): String {
        val compactToken = SYNC_PREFIX + compressSnapshotToToken(snapshot)
        if (!includeUniversalReadableHeader) {
            return compactToken
        }
        val bpo = snapshot.ballsPerOver.toLong()
        val inn1 = "${snapshot.teamAShort} ${snapshot.innings1Runs}/${snapshot.innings1Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings1Balls, bpo)})"
        val inn2 = if (snapshot.currentInnings == 2 || snapshot.status == MatchStatus.COMPLETED.wireValue) {
            "${snapshot.teamBShort} ${snapshot.innings2Runs}/${snapshot.innings2Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings2Balls, bpo)})"
        } else if (snapshot.targetRuns > 0) {
            "${snapshot.teamBShort} Target ${snapshot.targetRuns}"
        } else {
            "${snapshot.teamBShort} Yet to bat"
        }

        val batLine = buildString {
            snapshot.striker?.let { append("${it.name}* ${it.runs}(${it.balls})") }
            snapshot.nonStriker?.let {
                if (isNotEmpty()) append(" | ")
                append("${it.name} ${it.runs}(${it.balls})")
            }
        }
        val bowlLine = snapshot.bowler?.let {
            val ov = CricketScoringEngine.formatOvers(it.legalBalls.toLong(), bpo)
            "${it.name} $ov-${it.maidens}-${it.runsConceded}-${it.wickets}"
        }.orEmpty()

        return buildString {
            appendLine("CREASEPULSE LIVE")
            appendLine("$inn1 vs $inn2")
            if (batLine.isNotBlank()) appendLine("Bat: $batLine")
            if (bowlLine.isNotBlank()) appendLine("Bowl: $bowlLine")
            if (snapshot.resultText.isNotBlank()) appendLine(snapshot.resultText)
            append(compactToken)
        }
    }

    fun decodePayload(rawScannedText: String): Result<OfflineMatchSnapshot> {
        val trimmed = rawScannedText.trim()
        val tokenIndex = trimmed.indexOf(SYNC_PREFIX)
        if (tokenIndex >= 0) {
            val token = trimmed.substring(tokenIndex + SYNC_PREFIX.length)
                .lineSequence()
                .firstOrNull()
                ?.trim()
                .orEmpty()
            return runCatching { decompressTokenToSnapshot(token) }
        }
        return Result.failure(
            IllegalArgumentException("QR code does not contain a valid CreasePulse offline score payload (#CP1:).")
        )
    }

    private fun compressSnapshotToToken(s: OfflineMatchSnapshot): String {
        val obj = JSONObject().apply {
            put("id", s.matchId)
            put("mt", s.matchTitle)
            put("cs", s.coachScorerName)
            put("ta", s.teamAName)
            put("tas", s.teamAShort)
            put("tb", s.teamBName)
            put("tbs", s.teamBShort)
            put("ov", s.oversPerInnings)
            put("bpo", s.ballsPerOver)
            put("ci", s.currentInnings)
            put("st", s.status)
            put("r1", s.innings1Runs)
            put("w1", s.innings1Wickets)
            put("b1", s.innings1Balls)
            put("r2", s.innings2Runs)
            put("w2", s.innings2Wickets)
            put("b2", s.innings2Balls)
            put("tg", s.targetRuns)
            put("fh", if (s.isFreeHit) 1 else 0)
            put("pr", s.partnershipRuns)
            put("pb", s.partnershipBalls)
            put("res", s.resultText)
            put("ts", s.generatedAtEpochSec)
            s.striker?.let {
                put("str", JSONArray().put(it.id).put(it.name).put(it.runs).put(it.balls).put(it.fours).put(it.sixes))
            }
            s.nonStriker?.let {
                put("nst", JSONArray().put(it.id).put(it.name).put(it.runs).put(it.balls).put(it.fours).put(it.sixes))
            }
            s.bowler?.let {
                put("bwl", JSONArray().put(it.id).put(it.name).put(it.legalBalls).put(it.maidens).put(it.runsConceded).put(it.wickets))
            }
            val ballsArr = JSONArray()
            s.recentBalls.forEach { b ->
                ballsArr.put(
                    JSONArray()
                        .put(b.chip)
                        .put(b.runsOffBat)
                        .put(b.extraRuns)
                        .put(b.extraType)
                        .put(if (b.isWicket) 1 else 0)
                        .put(b.commentary)
                )
            }
            put("rb", ballsArr)
        }
        val rawBytes = obj.toString().toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(rawBytes)
        deflater.finish()
        val out = ByteArrayOutputStream(rawBytes.size)
        val buf = ByteArray(256)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            if (count > 0) out.write(buf, 0, count) else break
        }
        deflater.end()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    private fun decompressTokenToSnapshot(token: String): OfflineMatchSnapshot {
        val compressed = Base64.getUrlDecoder().decode(token)
        val inflater = Inflater(true)
        inflater.setInput(compressed)
        val out = ByteArrayOutputStream(compressed.size * 3)
        val buf = ByteArray(256)
        while (!inflater.finished()) {
            val count = inflater.inflate(buf)
            if (count > 0) out.write(buf, 0, count) else break
        }
        inflater.end()
        val jsonStr = out.toString(StandardCharsets.UTF_8.name())
        val obj = JSONObject(jsonStr)

        val striker = obj.optJSONArray("str")?.let {
            OfflineBatterStat(
                id = it.optString(0),
                name = it.optString(1),
                runs = it.optInt(2),
                balls = it.optInt(3),
                fours = it.optInt(4),
                sixes = it.optInt(5),
                isStriker = true
            )
        }
        val nonStriker = obj.optJSONArray("nst")?.let {
            OfflineBatterStat(
                id = it.optString(0),
                name = it.optString(1),
                runs = it.optInt(2),
                balls = it.optInt(3),
                fours = it.optInt(4),
                sixes = it.optInt(5),
                isStriker = false
            )
        }
        val bowler = obj.optJSONArray("bwl")?.let {
            OfflineBowlerStat(
                id = it.optString(0),
                name = it.optString(1),
                legalBalls = it.optInt(2),
                maidens = it.optInt(3),
                runsConceded = it.optInt(4),
                wickets = it.optInt(5)
            )
        }
        val rbArr = obj.optJSONArray("rb")
        val recentBalls = if (rbArr != null) {
            (0 until rbArr.length()).mapNotNull { i ->
                val a = rbArr.optJSONArray(i) ?: return@mapNotNull null
                OfflineBallChip(
                    chip = a.optString(0),
                    runsOffBat = a.optInt(1),
                    extraRuns = a.optInt(2),
                    extraType = a.optString(3),
                    isWicket = a.optInt(4) == 1,
                    commentary = a.optString(5)
                )
            }
        } else emptyList()

        return OfflineMatchSnapshot(
            matchId = obj.optString("id", "scanned_match"),
            matchTitle = obj.optString("mt", "Offline Match"),
            coachScorerName = obj.optString("cs", "Coach"),
            teamAName = obj.optString("ta", "Team A"),
            teamAShort = obj.optString("tas", "TMA"),
            teamBName = obj.optString("tb", "Team B"),
            teamBShort = obj.optString("tbs", "TMB"),
            oversPerInnings = obj.optInt("ov", 6),
            ballsPerOver = obj.optInt("bpo", 6),
            currentInnings = obj.optInt("ci", 1),
            status = obj.optString("st", MatchStatus.LIVE.wireValue),
            innings1Runs = obj.optLong("r1", 0L),
            innings1Wickets = obj.optLong("w1", 0L),
            innings1Balls = obj.optLong("b1", 0L),
            innings2Runs = obj.optLong("r2", 0L),
            innings2Wickets = obj.optLong("w2", 0L),
            innings2Balls = obj.optLong("b2", 0L),
            targetRuns = obj.optLong("tg", 0L),
            isFreeHit = obj.optInt("fh", 0) == 1,
            partnershipRuns = obj.optLong("pr", 0L),
            partnershipBalls = obj.optLong("pb", 0L),
            striker = striker,
            nonStriker = nonStriker,
            bowler = bowler,
            recentBalls = recentBalls,
            resultText = obj.optString("res", ""),
            generatedAtEpochSec = obj.optLong("ts", System.currentTimeMillis() / 1000L)
        )
    }

    /**
     * Encodes an arbitrary UTF-8 string into a standards-compliant ISO/IEC 18004 QR Code bit matrix.
     */
    fun encodeQrMatrix(text: String): QrBitMatrix {
        val dataBytes = text.toByteArray(StandardCharsets.UTF_8)
        // Pick smallest version (1..20) that fits dataBytes in Byte mode at ECC Level L
        var version = 1
        while (version <= 20) {
            val capacityCodewords = DATA_CODEWORDS_L[version]
            val headerBits = if (version <= 9) 4 + 8 else 4 + 16
            val availableBytes = (capacityCodewords * 8 - headerBits) / 8
            if (dataBytes.size <= availableBytes) break
            version++
        }
        if (version > 20) {
            // Truncate safely if payload ever exceeds Version 20 capacity
            return encodeQrMatrix(text.take(800))
        }

        val totalDataCodewords = DATA_CODEWORDS_L[version]
        val bitBuffer = ArrayList<Int>(totalDataCodewords * 8)

        fun appendBits(value: Int, numBits: Int) {
            for (i in numBits - 1 downTo 0) {
                bitBuffer.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator (0100)
        appendBits(0b0100, 4)
        // Character count indicator (8 bits for v1..9, 16 bits for v10..20)
        appendBits(dataBytes.size, if (version <= 9) 8 else 16)
        // Payload bytes
        for (b in dataBytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        // Terminator (up to 4 zero bits)
        val capacityBits = totalDataCodewords * 8
        val termBits = (capacityBits - bitBuffer.size).coerceIn(0, 4)
        appendBits(0, termBits)
        // Pad to byte boundary
        while (bitBuffer.size % 8 != 0) {
            bitBuffer.add(0)
        }
        // Pad bytes 0xEC, 0x11
        var padToggle = true
        while (bitBuffer.size < capacityBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = IntArray(totalDataCodewords)
        for (i in 0 until totalDataCodewords) {
            var byteVal = 0
            for (b in 0 until 8) {
                byteVal = (byteVal shl 1) or bitBuffer[i * 8 + b]
            }
            dataCodewords[i] = byteVal
        }

        val finalCodewords = interleaveWithErrorCorrection(version, dataCodewords)
        val size = version * 4 + 17
        val baseMatrix = QrBitMatrix(size)

        drawFunctionPatterns(baseMatrix, version)
        drawCodewords(baseMatrix, finalCodewords)

        // Choose mask (0..7) with lowest penalty score
        var bestMask = 0
        var lowestPenalty = Int.MAX_VALUE
        var bestMatrix = baseMatrix
        for (mask in 0..7) {
            val candidate = baseMatrix.copy()
            applyMask(candidate, mask)
            drawFormatBits(candidate, mask)
            val penalty = computePenalty(candidate)
            if (penalty < lowestPenalty) {
                lowestPenalty = penalty
                bestMask = mask
                bestMatrix = candidate
            }
        }
        return bestMatrix
    }

    private fun interleaveWithErrorCorrection(version: Int, data: IntArray): IntArray {
        val numBlocks = NUM_EC_BLOCKS_L[version]
        val ecLen = EC_CODEWORDS_PER_BLOCK_L[version]
        val totalData = data.size
        val shortBlockDataLen = totalData / numBlocks
        val numLongBlocks = totalData % numBlocks
        val numShortBlocks = numBlocks - numLongBlocks

        val dataBlocks = ArrayList<IntArray>(numBlocks)
        val ecBlocks = ArrayList<IntArray>(numBlocks)
        val generator = reedSolomonGenerator(ecLen)

        var offset = 0
        for (b in 0 until numBlocks) {
            val blockLen = shortBlockDataLen + if (b >= numShortBlocks) 1 else 0
            val block = data.copyOfRange(offset, offset + blockLen)
            offset += blockLen
            dataBlocks.add(block)
            ecBlocks.add(reedSolomonRemainder(block, generator))
        }

        val result = IntArray(totalData + numBlocks * ecLen)
        var outIdx = 0
        val maxDataBlockLen = shortBlockDataLen + if (numLongBlocks > 0) 1 else 0
        for (col in 0 until maxDataBlockLen) {
            for (b in 0 until numBlocks) {
                if (col < dataBlocks[b].size) {
                    result[outIdx++] = dataBlocks[b][col]
                }
            }
        }
        for (col in 0 until ecLen) {
            for (b in 0 until numBlocks) {
                result[outIdx++] = ecBlocks[b][col]
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun reedSolomonGenerator(degree: Int): IntArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j], root)
                if (j + 1 < degree) {
                    result[j] = result[j] xor result[j + 1]
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun reedSolomonRemainder(data: IntArray, divisor: IntArray): IntArray {
        val result = IntArray(divisor.size)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in divisor.indices) {
                result[i] = result[i] xor gfMultiply(divisor[i], factor)
            }
        }
        return result
    }

    private fun drawFunctionPatterns(matrix: QrBitMatrix, version: Int) {
        val size = matrix.size
        // Timing patterns
        for (i in 0 until size) {
            matrix.setFunctionModule(6, i, i % 2 == 0)
            matrix.setFunctionModule(i, 6, i % 2 == 0)
        }
        // Finder patterns + separators
        drawFinderPattern(matrix, 3, 3)
        drawFinderPattern(matrix, size - 4, 3)
        drawFinderPattern(matrix, 3, size - 4)

        // Alignment patterns
        val alignCoords = getAlignmentPatternPositions(version)
        val numAlign = alignCoords.size
        for (i in 0 until numAlign) {
            for (j in 0 until numAlign) {
                if ((i == 0 && j == 0) || (i == 0 && j == numAlign - 1) || (i == numAlign - 1 && j == 0)) {
                    continue
                }
                drawAlignmentPattern(matrix, alignCoords[i], alignCoords[j])
            }
        }

        // Reserve format information areas
        for (i in 0..8) {
            if (i != 6) {
                matrix.setFunctionModule(8, i, false)
                matrix.setFunctionModule(i, 8, false)
            }
        }
        for (i in 0..7) {
            matrix.setFunctionModule(size - 1 - i, 8, false)
            matrix.setFunctionModule(8, size - 1 - i, false)
        }
        // Dark module
        matrix.setFunctionModule(8, size - 8, true)

        // Version information (if version >= 7)
        if (version >= 7) {
            var rem = version
            for (i in 0 until 12) {
                rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            }
            val bits = (version shl 12) or rem
            for (i in 0 until 18) {
                val bit = ((bits ushr i) and 1) != 0
                val a = size - 11 + i % 3
                val b = i / 3
                matrix.setFunctionModule(a, b, bit)
                matrix.setFunctionModule(b, a, bit)
            }
        }
    }

    private fun drawFinderPattern(matrix: QrBitMatrix, centerX: Int, centerY: Int) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val dist = maxOf(abs(dx), abs(dy))
                val xx = centerX + dx
                val yy = centerY + dy
                if (xx in 0 until matrix.size && yy in 0 until matrix.size) {
                    matrix.setFunctionModule(xx, yy, dist != 2 && dist != 4)
                }
            }
        }
    }

    private fun drawAlignmentPattern(matrix: QrBitMatrix, centerX: Int, centerY: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(abs(dx), abs(dy))
                matrix.setFunctionModule(centerX + dx, centerY + dy, dist != 1)
            }
        }
    }

    private fun getAlignmentPatternPositions(version: Int): IntArray {
        if (version == 1) return intArrayOf()
        val numAlign = version / 7 + 2
        val step = if (version == 32) 26 else ((version * 4 + numAlign * 2 + 1) / (numAlign * 2 - 2)) * 2
        val result = IntArray(numAlign)
        result[0] = 6
        var pos = version * 4 + 10
        for (i in numAlign - 1 downTo 1) {
            result[i] = pos
            pos -= step
        }
        return result
    }

    private fun drawCodewords(matrix: QrBitMatrix, codewords: IntArray) {
        val size = matrix.size
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    if (!matrix.isFunctionModule(x, y)) {
                        val isDark = if (bitIndex < totalBits) {
                            ((codewords[bitIndex ushr 3] ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else false
                        matrix.setDataModule(x, y, isDark)
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(matrix: QrBitMatrix, mask: Int) {
        val size = matrix.size
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!matrix.isFunctionModule(x, y)) {
                    val invert = when (mask) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (y / 2 + x / 3) % 2 == 0
                        5 -> (x * y) % 2 + (x * y) % 3 == 0
                        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                        else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                    }
                    if (invert) {
                        matrix.setDataModule(x, y, !matrix.get(x, y))
                    }
                }
            }
        }
    }

    private fun drawFormatBits(matrix: QrBitMatrix, mask: Int) {
        // Error Correction Level L format bits = 01
        val data = (0b01 shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        val size = matrix.size
        for (i in 0..5) matrix.setFunctionModule(8, i, ((bits ushr i) and 1) != 0)
        matrix.setFunctionModule(8, 7, ((bits ushr 6) and 1) != 0)
        matrix.setFunctionModule(8, 8, ((bits ushr 7) and 1) != 0)
        matrix.setFunctionModule(7, 8, ((bits ushr 8) and 1) != 0)
        for (i in 9..14) matrix.setFunctionModule(14 - i, 8, ((bits ushr i) and 1) != 0)

        for (i in 0..7) matrix.setFunctionModule(size - 1 - i, 8, ((bits ushr i) and 1) != 0)
        for (i in 8..14) matrix.setFunctionModule(8, size - 15 + i, ((bits ushr i) and 1) != 0)
        matrix.setFunctionModule(8, size - 8, true)
    }

    private fun computePenalty(matrix: QrBitMatrix): Int {
        val size = matrix.size
        var penalty = 0
        // Horizontal runs
        for (y in 0 until size) {
            var runColor = matrix.get(0, y)
            var runLen = 1
            for (x in 1 until size) {
                val c = matrix.get(x, y)
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }
        // Vertical runs
        for (x in 0 until size) {
            var runColor = matrix.get(x, 0)
            var runLen = 1
            for (y in 1 until size) {
                val c = matrix.get(x, y)
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }
        // 2x2 blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = matrix.get(x, y)
                if (c == matrix.get(x + 1, y) && c == matrix.get(x, y + 1) && c == matrix.get(x + 1, y + 1)) {
                    penalty += 3
                }
            }
        }
        return penalty
    }
}
