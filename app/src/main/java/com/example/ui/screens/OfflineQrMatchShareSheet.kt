package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.domain.BatterMatchLine
import com.example.domain.BowlerMatchLine
import com.example.domain.CricketScoringEngine
import com.example.domain.OfflineMatchSnapshot
import com.example.domain.OfflineQrCodeCodec
import com.example.domain.QrBitMatrix
import com.example.ui.theme.LocalCricketColors

/**
 * Coach's Live Offline QR Code Broadcast Modal.
 * Generates an ISO/IEC 18004 QR code containing the real-time match snapshot so players can scan
 * the coach's screen to see live match progress with zero internet connectivity.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachOfflineQrGeneratorDialog(
    match: Match,
    matchTitle: String,
    activeInnings: InningsDoc?,
    playersById: Map<String, Player>,
    battingLines: List<BatterMatchLine>,
    bowlingLines: List<BowlerMatchLine>,
    onDismiss: () -> Unit,
    onSimulatePlayerScan: ((OfflineMatchSnapshot) -> Unit)? = null
) {
    val cricketColors = LocalCricketColors.current
    val clipboardManager = LocalClipboardManager.current
    var includeUniversalHeader by remember { mutableStateOf(true) }
    var copiedToast by remember { mutableStateOf(false) }
    var previewAsScannedPlayer by remember { mutableStateOf(false) }

    val snapshot = remember(
        match,
        matchTitle,
        activeInnings,
        playersById,
        battingLines,
        bowlingLines
    ) {
        OfflineQrCodeCodec.buildSnapshot(
            match = match,
            matchTitle = matchTitle,
            activeInnings = activeInnings,
            playersById = playersById,
            battingLines = battingLines,
            bowlingLines = bowlingLines
        )
    }

    val qrPayload = remember(snapshot, includeUniversalHeader) {
        OfflineQrCodeCodec.encodePayload(
            snapshot = snapshot,
            includeUniversalReadableHeader = includeUniversalHeader
        )
    }

    val qrMatrix = remember(qrPayload) {
        OfflineQrCodeCodec.encodeQrMatrix(qrPayload)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCode2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Offline QR Score Broadcast",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = cricketColors.maximumSix,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Zero-Internet Coach Screen Share",
                            style = MaterialTheme.typography.labelSmall,
                            color = cricketColors.maximumSix
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Players can scan your screen with CreasePulse (or any phone camera) to view live scores, batter stats, and current over progress without internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Mode Switcher: Universal Camera + App vs Outdoor Fast-Scan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = includeUniversalHeader,
                        onClick = { includeUniversalHeader = true },
                        label = { Text("Universal + App QR", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f).testTag("qr_mode_universal_chip")
                    )
                    FilterChip(
                        selected = !includeUniversalHeader,
                        onClick = { includeUniversalHeader = false },
                        label = { Text("Fast-Scan (Distance)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f).testTag("qr_mode_fast_scan_chip")
                    )
                }

                if (!previewAsScannedPlayer) {
                    // High-contrast white card for instant optical QR scanning in sunlight
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                            .padding(16.dp)
                            .testTag("offline_qr_canvas_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        QrMatrixCanvas(
                            matrix = qrMatrix,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Compact summary of what's encoded in this QR right now
                    LiveQrEncodedSummaryBadge(snapshot = snapshot, matrixSize = qrMatrix.size)
                } else {
                    // Preview exactly what a player sees after scanning this QR code
                    OfflineScannedScorecardView(
                        snapshot = snapshot,
                        onOpenFullMatch = onSimulatePlayerScan?.let { callback ->
                            { callback(snapshot) }
                        }
                    )
                }

                // Action buttons: Preview Player View & Copy Offline Payload
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { previewAsScannedPlayer = !previewAsScannedPlayer },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_qr_player_preview_button")
                    ) {
                        Icon(
                            imageVector = if (previewAsScannedPlayer) Icons.Filled.QrCode2 else Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (previewAsScannedPlayer) "Show QR Code" else "Player Scan View",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(qrPayload))
                            copiedToast = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_offline_qr_payload_button")
                    ) {
                        Icon(
                            imageVector = if (copiedToast) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedToast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copiedToast) "Code Copied!" else "Copy Sync Code",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_offline_qr_dialog_button")
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Renders an [QrBitMatrix] with a 2-module quiet zone in pure Jetpack Compose Canvas.
 */
@Composable
fun QrMatrixCanvas(
    matrix: QrBitMatrix,
    modifier: Modifier = Modifier,
    darkColor: Color = Color(0xFF0A0F0D),
    lightColor: Color = Color.White
) {
    Canvas(modifier = modifier) {
        drawRect(color = lightColor, size = size)
        val quietZone = 2
        val totalModules = matrix.size + quietZone * 2
        val modulePx = minOf(size.width, size.height) / totalModules.toFloat()
        val offsetX = (size.width - modulePx * totalModules) / 2f
        val offsetY = (size.height - modulePx * totalModules) / 2f

        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = darkColor,
                        topLeft = Offset(
                            x = offsetX + (x + quietZone) * modulePx,
                            y = offsetY + (y + quietZone) * modulePx
                        ),
                        size = Size(
                            width = modulePx + 0.4f,
                            height = modulePx + 0.4f
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveQrEncodedSummaryBadge(
    snapshot: OfflineMatchSnapshot,
    matrixSize: Int
) {
    val bpo = snapshot.ballsPerOver.toLong()
    val inn1Score = "${snapshot.teamAShort} ${snapshot.innings1Runs}/${snapshot.innings1Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings1Balls, bpo)})"
    val inn2Score = if (snapshot.currentInnings == 2 || snapshot.status == MatchStatus.COMPLETED.wireValue) {
        "${snapshot.teamBShort} ${snapshot.innings2Runs}/${snapshot.innings2Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings2Balls, bpo)})"
    } else {
        "${snapshot.teamBShort} Yet to bat"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, LocalCricketColors.current.cardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE PAYLOAD READY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${matrixSize}x$matrixSize QR Matrix",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "$inn1Score vs $inn2Score",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        snapshot.striker?.let { str ->
            val partnerText = snapshot.nonStriker?.let { " • ${it.name} ${it.runs}(${it.balls})" }.orEmpty()
            Text(
                text = "At Crease: ${str.name}* ${str.runs}(${str.balls})$partnerText",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dialog for players to scan or paste an offline QR payload from a coach's screen
 * and immediately view the live match progress (or import it into their local matches list) without internet.
 */
@Composable
fun PlayerScanCoachQrDialog(
    recentLocalSnapshots: List<OfflineMatchSnapshot>,
    onImportAndOpenMatch: (OfflineMatchSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var rawCodeInput by remember { mutableStateOf("") }
    var decodedSnapshot by remember { mutableStateOf<OfflineMatchSnapshot?>(recentLocalSnapshots.firstOrNull()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Scan Coach's QR Score",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "View live match progress offline without internet",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Point your phone's camera or QR scanner at the Coach's screen, then tap Paste Scanned QR below — or select a nearby broadcast to view the live scoreboard offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val clip = clipboardManager.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) {
                                rawCodeInput = clip
                                OfflineQrCodeCodec.decodePayload(clip)
                                    .onSuccess {
                                        decodedSnapshot = it
                                        errorMessage = null
                                    }
                                    .onFailure {
                                        errorMessage = it.message ?: "Invalid QR payload"
                                    }
                            } else {
                                errorMessage = "Clipboard is empty. Copy or scan a Coach QR code first."
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paste_scanned_qr_button")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste Scanned QR", fontWeight = FontWeight.Bold)
                    }
                }

                // Quick-select if there are local coach broadcasts on this device (great for single-phone demo/testing)
                if (recentLocalSnapshots.isNotEmpty()) {
                    Text(
                        text = "ACTIVE COACH BROADCASTS ON DEVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    recentLocalSnapshots.take(3).forEach { snap ->
                        FilterChip(
                            selected = decodedSnapshot?.matchId == snap.matchId,
                            onClick = {
                                decodedSnapshot = snap
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    "${snap.teamAShort} vs ${snap.teamBShort} (${snap.innings1Runs}/${snap.innings1Wickets})"
                                )
                            },
                            modifier = Modifier.testTag("select_coach_broadcast_${snap.matchId}")
                        )
                    }
                }

                OutlinedTextField(
                    value = rawCodeInput,
                    onValueChange = { text ->
                        rawCodeInput = text
                        if (text.contains("#CP1:")) {
                            OfflineQrCodeCodec.decodePayload(text)
                                .onSuccess {
                                    decodedSnapshot = it
                                    errorMessage = null
                                }
                                .onFailure {
                                    errorMessage = it.message
                                }
                        }
                    },
                    label = { Text("Or Paste #CP1 Offline Sync Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_qr_code_input")
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                decodedSnapshot?.let { snap ->
                    OfflineScannedScorecardView(
                        snapshot = snap,
                        onOpenFullMatch = { onImportAndOpenMatch(snap) }
                    )
                }
            }
        },
        confirmButton = {
            if (decodedSnapshot != null) {
                Button(
                    onClick = { onImportAndOpenMatch(decodedSnapshot!!) },
                    modifier = Modifier.testTag("save_scanned_qr_match_button")
                ) {
                    Text("Save & Open Full Scorecard", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

/**
 * Rich, stadium-grade offline scoreboard card rendered from a scanned [OfflineMatchSnapshot].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineScannedScorecardView(
    snapshot: OfflineMatchSnapshot,
    onOpenFullMatch: (() -> Unit)? = null
) {
    val cricketColors = LocalCricketColors.current
    val bpo = snapshot.ballsPerOver.toLong().coerceAtLeast(4L)
    val activeRuns = if (snapshot.currentInnings == 1) snapshot.innings1Runs else snapshot.innings2Runs
    val activeWickets = if (snapshot.currentInnings == 1) snapshot.innings1Wickets else snapshot.innings2Wickets
    val activeBalls = if (snapshot.currentInnings == 1) snapshot.innings1Balls else snapshot.innings2Balls
    val crr = CricketScoringEngine.currentRunRate(activeRuns, activeBalls, bpo)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("scanned_offline_scorecard_view"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "SCANNED LIVE • OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                text = "Coach: ${snapshot.coachScorerName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Team A & Team B Scores
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot.teamAName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${snapshot.innings1Runs}/${snapshot.innings1Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings1Balls, bpo)}/${snapshot.oversPerInnings})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot.teamBName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val inn2Display = if (snapshot.currentInnings == 2 || snapshot.status == MatchStatus.COMPLETED.wireValue) {
                "${snapshot.innings2Runs}/${snapshot.innings2Wickets} (${CricketScoringEngine.formatOvers(snapshot.innings2Balls, bpo)}/${snapshot.oversPerInnings})"
            } else if (snapshot.targetRuns > 0L) {
                "Target ${snapshot.targetRuns}"
            } else {
                "Yet to bat"
            }
            Text(
                text = inn2Display,
                style = MaterialTheme.typography.titleMedium,
                color = cricketColors.boundaryFour,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CRR: ${CricketScoringEngine.formatRate(crr)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Partnership: ${snapshot.partnershipRuns} (${snapshot.partnershipBalls})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (snapshot.isFreeHit) {
            Surface(
                color = cricketColors.maximumSix.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "FREE HIT DELIVERY UP NEXT!",
                    style = MaterialTheme.typography.labelMedium,
                    color = cricketColors.maximumSix,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        // Batters at the Crease
        if (snapshot.striker != null || snapshot.nonStriker != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "BATTERS AT CREASE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                snapshot.striker?.let { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.name} *", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${s.runs} (${s.balls})  •  4s: ${s.fours}  6s: ${s.sixes}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                snapshot.nonStriker?.let { ns ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(ns.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${ns.runs} (${ns.balls})  •  4s: ${ns.fours}  6s: ${ns.sixes}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Current Bowler
        snapshot.bowler?.let { bw ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bowler: ${bw.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                val ov = CricketScoringEngine.formatOvers(bw.legalBalls.toLong(), bpo)
                Text(
                    text = "$ov - ${bw.maidens} - ${bw.runsConceded} - ${bw.wickets}",
                    style = MaterialTheme.typography.labelMedium,
                    color = cricketColors.boundaryFour,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Recent Balls in This Over
        if (snapshot.recentBalls.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "RECENT DELIVERIES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snapshot.recentBalls.forEach { b ->
                        val chipColor = when {
                            b.isWicket -> cricketColors.wicket
                            b.runsOffBat == 6 -> cricketColors.maximumSix
                            b.runsOffBat == 4 -> cricketColors.boundaryFour
                            b.extraType != "none" -> cricketColors.extras
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val chipFg = if (b.isWicket || b.runsOffBat >= 4 || b.extraType != "none") {
                            cricketColors.onAccentChip
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(chipColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = b.chip,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = chipFg
                            )
                        }
                    }
                }
            }
        }

        if (snapshot.resultText.isNotBlank()) {
            Text(
                text = snapshot.resultText,
                style = MaterialTheme.typography.bodyMedium,
                color = cricketColors.maximumSix,
                fontWeight = FontWeight.Bold
            )
        }

        if (onOpenFullMatch != null) {
            Button(
                onClick = onOpenFullMatch,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Full Live Match View Offline", fontWeight = FontWeight.Bold)
            }
        }
    }
}
