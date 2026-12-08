package com.example

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GullyMatchRules
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.local.SavedSquadPlayer
import com.example.data.local.SavedTeamSquad
import com.example.data.local.room.CreasePulseRoomDatabase
import com.example.data.local.room.RoomMatchCacheRepository
import com.example.data.local.room.RoomSyncBadgeState
import com.example.data.model.BallEvent
import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Match
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerRole
import com.example.domain.CelebrationTier
import com.example.domain.CricketCalculators
import com.example.domain.CricketCelebrations
import com.example.domain.CricketRuleBookRepository
import com.example.domain.CricketScoringEngine
import com.example.domain.DeliveryInput
import com.example.domain.HatTrickStatus
import com.example.domain.MatchIntelligenceEngine
import com.example.domain.MomentumTrend
import com.example.domain.OfflineQrCodeCodec
import com.example.domain.RuleCode
import com.example.ui.components.BroadcastHeroScoreboard
import com.example.ui.components.ClassicBallScoringPad
import com.example.ui.components.CompactClassicScoreHeader
import com.example.ui.components.CreasePlayersCard
import com.example.ui.components.DeliveryCelebrationBanner
import com.example.ui.components.GuidedScoringCoachOverlay
import com.example.ui.components.GuidedScoringStep
import com.example.ui.components.IsOnStrikeKey
import com.example.ui.components.LivePartnershipDashboard
import com.example.ui.components.MatchToolsSheetDialog
import com.example.ui.components.ProminentUndoBallButton
import com.example.ui.components.QuickTapScoringStrip
import com.example.ui.components.SavedSquadsSection
import com.example.ui.components.WinProbabilityMomentumMeter
import com.example.ui.screens.GullyQuickMatchWizardDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CreasePulseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CreasePulse", appName)
    }

    @Test
    fun `offline otp verification and profile onboarding persists name age contact email`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)

        val otpResult = repo.generateLocalOtp("9876543210")
        assertTrue(otpResult.isSuccess)
        val code = otpResult.getOrThrow()
        assertEquals(6, code.length)

        val verifyResult = repo.verifyLocalOtp("9876543210", code)
        assertTrue(verifyResult.isSuccess)

        val profileResult = repo.saveAndActivateOtpProfile(
            contactPhone = "9876543210",
            fullName = "Rohan Sharma",
            age = 24,
            email = "rohan@sundaycricket.in",
            preferredRole = PlayerRole.ALL_ROUNDER,
            isBeginnerMode = true
        )
        assertTrue(profileResult.isSuccess)
        val active = repo.activeOtpSession.value
        assertNotNull(active)
        assertEquals("Rohan Sharma", active?.fullName)
        assertEquals(24, active?.age)
        assertEquals("9876543210", active?.contactPhone)
        assertEquals("rohan@sundaycricket.in", active?.email)
        assertTrue(repo.beginnerModeEnabled.value)
    }

    @Test
    fun `gully sunday quick match supports custom balls per over and renaming autogenerated players`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)

        val bundle = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Sunday Morning T20",
                teamAName = "Colony XI",
                teamAShort = "COL",
                teamBName = "Park Strikers",
                teamBShort = "PRK",
                oversPerInnings = 20,
                ballsPerOver = 6,
                playersPerSide = 6,
                allowConsecutiveBowler = true,
                singleBatterSoloMode = false,
                declaredOneRunWallEnabled = true
            ),
            scorerUid = "otp_9876543210",
            scorerName = "Rohan Sharma"
        )

        val firstPlayer = bundle.players.first()
        assertTrue(firstPlayer.name.startsWith("COL Player"))

        // Verify user can rename auto-generated team members at any time
        val renameResult = repo.renameGullyPlayer(bundle.match.id, firstPlayer.id, "Virat Gully")
        assertTrue(renameResult.isSuccess)

        val updatedBundle = repo.getBundle(bundle.match.id)
        assertNotNull(updatedBundle)
        assertEquals(
            "Virat Gully",
            updatedBundle!!.players.first { it.id == firstPlayer.id }.name
        )

        // Score a boundary 4 and verify live stats update
        val scoreResult = repo.scoreGullyBall(
            matchId = bundle.match.id,
            input = DeliveryInput(runsOffBat = 4, shotZone = 3),
            scorerName = "Rohan Sharma"
        )
        assertTrue(scoreResult.isSuccess)
        val afterBall = repo.getBundle(bundle.match.id)!!
        assertEquals(4L, afterBall.match.innings1Runs)
        assertEquals(1L, afterBall.match.innings1LegalBalls)
    }

    @Test
    fun `offline qr code generator encodes live match snapshot and decodes for offline player scan`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)

        val bundle = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Coach QR Test Match",
                teamAName = "Thunder XI",
                teamAShort = "THU",
                teamBName = "Lightning XI",
                teamBShort = "LIG",
                oversPerInnings = 6,
                ballsPerOver = 6,
                playersPerSide = 6
            ),
            scorerUid = "coach_1",
            scorerName = "Coach Rahul"
        )

        repo.scoreGullyBall(bundle.match.id, DeliveryInput(runsOffBat = 6), "Coach Rahul")
        repo.scoreGullyBall(bundle.match.id, DeliveryInput(runsOffBat = 4), "Coach Rahul")

        val liveBundle = repo.getBundle(bundle.match.id)!!
        val playersById = liveBundle.players.associateBy { it.id }
        val snapshot = OfflineQrCodeCodec.buildSnapshot(
            match = liveBundle.match,
            matchTitle = liveBundle.league.name,
            activeInnings = liveBundle.innings1,
            playersById = playersById,
            battingLines = CricketScoringEngine.extractBattingLines(
                liveBundle.innings1,
                playersById,
                liveBundle.match.strikerId,
                liveBundle.match.nonStrikerId
            ),
            bowlingLines = CricketScoringEngine.extractBowlingLines(
                liveBundle.innings1,
                playersById,
                6
            )
        )

        val payload = OfflineQrCodeCodec.encodePayload(snapshot, includeUniversalReadableHeader = true)
        assertTrue(payload.contains("CREASEPULSE LIVE"))
        assertTrue(payload.contains("#CP1:"))

        val matrix = OfflineQrCodeCodec.encodeQrMatrix(payload)
        assertTrue(matrix.size >= 21)

        val decoded = OfflineQrCodeCodec.decodePayload(payload).getOrThrow()
        assertEquals(10L, decoded.innings1Runs)
        assertEquals(2L, decoded.innings1Balls)
        assertEquals("THU", decoded.teamAShort)
        assertEquals("Coach Rahul", decoded.coachScorerName)

        val imported = repo.importOfflineQrSnapshot(decoded, "player_scanner_1")
        assertEquals(10L, imported.match.innings1Runs)
        assertEquals(2L, imported.match.innings1LegalBalls)
    }

    @Test
    fun `room database caches match state and queues offline deliveries and undo for cloud sync`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CreasePulseRoomDatabase.createInMemory(context)
        val roomRepo = RoomMatchCacheRepository(db.matchCacheDao(), null)
        val localRepo = LocalSessionAndGullyRepository.getInstance(context)

        val initialBundle = localRepo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Room Cache League Match",
                teamAName = "Metro Kings",
                teamAShort = "MET",
                teamBName = "Harbor Stars",
                teamBShort = "HAR",
                oversPerInnings = 10,
                ballsPerOver = 6,
                playersPerSide = 6
            ),
            scorerUid = "scorer_room_1",
            scorerName = "Scorer Vikram"
        )

        roomRepo.cacheMatchBundle(initialBundle, isLocalGully = false, isPendingCloudSync = false)

        // Score a 6 while offline -> saved to Room and queued in pending_sync_actions
        val offlineRes = roomRepo.scoreOfflineAndQueueForCloudSync(
            league = initialBundle.league,
            match = initialBundle.match,
            innings1 = initialBundle.innings1,
            innings2 = initialBundle.innings2,
            teams = initialBundle.teams,
            players = initialBundle.players,
            input = DeliveryInput(runsOffBat = 6, shotZone = 1),
            scorerName = "Scorer Vikram"
        )
        assertTrue(offlineRes.isSuccess)

        val cachedBundle = roomRepo.getCachedBundleOnce(initialBundle.match.id)!!
        assertEquals(6L, cachedBundle.match.innings1Runs)
        assertEquals(1L, cachedBundle.match.innings1LegalBalls)

        // Verify striker's real-time player stats are updated in Room's cached_player_stats table
        val cachedPlayerStats = roomRepo.observeCachedPlayerStatsForLeague(initialBundle.league.id).first()
        val strikerStat = cachedPlayerStats.first { it.playerId == initialBundle.match.strikerId }
        assertEquals(6L, strikerStat.runs)
        assertEquals(1L, strikerStat.sixes)
        assertTrue(strikerStat.isPendingSync)

        // Undo offline and verify queued action count increments & score reverts cleanly
        val undoRes = roomRepo.undoOfflineAndQueueForCloudSync(
            league = cachedBundle.league,
            match = cachedBundle.match,
            innings1 = cachedBundle.innings1,
            innings2 = cachedBundle.innings2,
            teams = cachedBundle.teams,
            players = cachedBundle.players,
            scorerName = "Scorer Vikram"
        )
        assertTrue(undoRes.isSuccess)
        val afterUndo = roomRepo.getCachedBundleOnce(initialBundle.match.id)!!
        assertEquals(0L, afterUndo.match.innings1Runs)
        assertEquals(0L, afterUndo.match.innings1LegalBalls)

        // Verify pending sync queue count in Room includes both delivery and undo
        val pendingCount = roomRepo.observePendingSyncCountForMatch(initialBundle.match.id).first()
        assertEquals(2, pendingCount)

        db.close()
    }

    @Test
    fun `lastManBatting only counts batting team squad size not both teams combined`() {
        val teamAPlayers = (1..4).map { Player(id = "a$it", teamId = "teamA", name = "A$it") }
        val teamBPlayers = (1..4).map { Player(id = "b$it", teamId = "teamB", name = "B$it") }
        val playersById = (teamAPlayers + teamBPlayers).associateBy { it.id }

        val match = Match(
            id = "m_lastman",
            teamAId = "teamA",
            teamBId = "teamB",
            battingTeamId = "teamA",
            bowlingTeamId = "teamB",
            innings1TeamId = "teamA",
            innings2TeamId = "teamB",
            oversPerInnings = 5L,
            ballsPerOver = 6L,
            playersPerSide = 4L,
            lastManBatting = true,
            currentInnings = 1L,
            strikerId = "a3",
            nonStrikerId = "a4",
            bowlerId = "b1",
            status = MatchStatus.LIVE.wireValue
        )
        val inningsAt2Wkts = InningsDoc(
            id = "1",
            matchId = "m_lastman",
            inningsNumber = 1L,
            battingTeamId = "teamA",
            bowlingTeamId = "teamB",
            wickets = 2L,
            legalBalls = 2L
        )

        // 3rd wicket in a 4-player side with Last-Man-Batting ON leaves a4 batting solo
        val thirdWicket = CricketScoringEngine.applyDelivery(
            match = match,
            innings = inningsAt2Wkts,
            playersById = playersById,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.BOWLED, dismissedPlayerId = "a3")
        )
        assertFalse(thirdWicket.inningsEnded)
        assertFalse(thirdWicket.needsNextBatter)
        assertEquals("a4", thirdWicket.updatedMatch.strikerId)
        assertEquals("", thirdWicket.updatedMatch.nonStrikerId)

        // 4th wicket ends innings (all 4 wickets down)
        val fourthWicket = CricketScoringEngine.applyDelivery(
            match = thirdWicket.updatedMatch,
            innings = thirdWicket.updatedInnings,
            playersById = playersById,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.BOWLED, dismissedPlayerId = "a4")
        )
        assertTrue(fourthWicket.inningsEnded)
        assertEquals(4L, fourthWicket.updatedInnings.wickets)
    }

    @Test
    fun `retired hurt does not cost a wicket and preserves re-entry while retired out adds a wicket`() {
        val players = listOf(
            Player(id = "a1", teamId = "teamA", name = "Batter 1"),
            Player(id = "a2", teamId = "teamA", name = "Batter 2"),
            Player(id = "a3", teamId = "teamA", name = "Batter 3"),
            Player(id = "b1", teamId = "teamB", name = "Bowler 1")
        ).associateBy { it.id }

        val match = Match(
            id = "m_retire",
            teamAId = "teamA",
            teamBId = "teamB",
            battingTeamId = "teamA",
            bowlingTeamId = "teamB",
            innings1TeamId = "teamA",
            innings2TeamId = "teamB",
            oversPerInnings = 10L,
            ballsPerOver = 6L,
            playersPerSide = 6L,
            currentInnings = 1L,
            strikerId = "a1",
            nonStrikerId = "a2",
            bowlerId = "b1",
            status = MatchStatus.LIVE.wireValue
        )
        val inn = InningsDoc(id = "1", matchId = "m_retire", inningsNumber = 1L)

        // Retired Hurt: 0 wickets, 0 legal balls, needsNextBatter = true
        val retHurt = CricketScoringEngine.applyDelivery(
            match = match,
            innings = inn,
            playersById = players,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.RETIRED_HURT, dismissedPlayerId = "a1")
        )
        assertEquals(0L, retHurt.updatedInnings.wickets)
        assertTrue(retHurt.needsNextBatter)

        val batLinesAfterHurt = CricketScoringEngine.extractBattingLines(
            retHurt.updatedInnings,
            players,
            activeStrikerId = "a3",
            activeNonStrikerId = "a2"
        )
        val a1Line = batLinesAfterHurt.first { it.playerId == "a1" }
        assertFalse(a1Line.isOut) // Not Out -> eligible to resume batting later!
        assertEquals("retired hurt", a1Line.dismissalText)

        // Retired Out: +1 wicket, bowler wicketsDelta = 0
        val retOut = CricketScoringEngine.applyDelivery(
            match = retHurt.updatedMatch.copy(strikerId = "a3"),
            innings = retHurt.updatedInnings,
            playersById = players,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.RETIRED_OUT, dismissedPlayerId = "a3")
        )
        assertEquals(1L, retOut.updatedInnings.wickets)
        val bowlerDelta = retOut.playerDeltas.firstOrNull { it.playerId == "b1" }
        assertEquals(0L, bowlerDelta?.wicketsDelta ?: 0L)
    }

    @Test
    fun `final ball wicket rotates strike for over change and penalty adds 5 runs cleanly`() {
        val players = listOf(
            Player(id = "a1", teamId = "teamA", name = "A1"),
            Player(id = "a2", teamId = "teamA", name = "A2"),
            Player(id = "b1", teamId = "teamB", name = "B1")
        ).associateBy { it.id }

        val match = Match(
            id = "m_swap",
            teamAId = "teamA",
            teamBId = "teamB",
            battingTeamId = "teamA",
            bowlingTeamId = "teamB",
            innings1TeamId = "teamA",
            innings2TeamId = "teamB",
            oversPerInnings = 5L,
            ballsPerOver = 6L,
            playersPerSide = 6L,
            currentInnings = 1L,
            strikerId = "a1",
            nonStrikerId = "a2",
            bowlerId = "b1",
            status = MatchStatus.LIVE.wireValue
        )
        // 5th ball already bowled -> next legal delivery completes over 1
        val innAt5Balls = InningsDoc(id = "1", matchId = "m_swap", inningsNumber = 1L, legalBalls = 5L)

        // Striker a1 out caught on final ball of over -> ends swap puts surviving a2 at nonStriker (so incoming batter faces!)
        val wktLastBall = CricketScoringEngine.applyDelivery(
            match = match,
            innings = innAt5Balls,
            playersById = players,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.CAUGHT, dismissedPlayerId = "a1")
        )
        assertTrue(wktLastBall.needsNextBowler)
        assertEquals("a2", wktLastBall.updatedMatch.strikerId)
        assertEquals("", wktLastBall.updatedMatch.nonStrikerId)

        // Penalty runs (+5) awards 5 runs to team without incrementing legal balls or bowler runsConceded
        val penOutcome = CricketScoringEngine.applyDelivery(
            match = match,
            innings = innAt5Balls,
            playersById = players,
            input = DeliveryInput(extraType = ExtraType.PENALTY)
        )
        assertEquals(5L, penOutcome.updatedInnings.totalRuns)
        assertEquals(5L, penOutcome.updatedInnings.penalties)
        assertEquals(5L, penOutcome.updatedInnings.legalBalls)
        assertTrue(penOutcome.playerDeltas.isEmpty())

        val undone = CricketScoringEngine.undoLastDelivery(penOutcome.updatedMatch, penOutcome.updatedInnings)!!
        assertEquals(0L, undone.updatedInnings.totalRuns)
        assertEquals(0L, undone.updatedInnings.penalties)
    }

    @Test
    fun `dls calculator projected score rule book search and theme super over work reliably`() {
        // DLS calculation when rain cuts 20-over chase down to 10 overs
        val dls = CricketCalculators.calculateDlsTarget(
            team1Runs = 180L,
            originalMaxOvers = 20,
            revisedTeam2Overs = 10,
            team2OversBowledSoFar = 0.0,
            team2WicketsLostAtInterruption = 0
        )
        assertTrue(dls.revisedTargetRuns in 90L..160L)
        assertEquals(dls.parScore + 1L, dls.revisedTargetRuns)

        // Projected scores at 60/0 in 6.0 overs of a 20-over match
        val projections = CricketCalculators.calculateProjectedScores(
            currentRuns = 60L,
            legalBalls = 36L,
            oversPerInnings = 20L,
            ballsPerOver = 6L
        )
        assertEquals(200L, projections.first { it.rateLabel == "CRR" }.projectedRuns)

        // Rule book search distinguishes Gully vs MCC rules cleanly
        val oneTipHits = CricketRuleBookRepository.searchRules("one tip one hand", RuleCode.ALL)
        assertTrue(oneTipHits.isNotEmpty())
        assertEquals("gully_one_tip", oneTipHits.first().id)
        val (refs, promptContext) = CricketRuleBookRepository.buildGroundedPromptContext("is retired hurt out or not")
        assertTrue(refs.any { it.id == "mcc_25_retire" })
        assertTrue(promptContext.contains("Law 25.4"))

        // Theme persistence & Gully Super Over tie-breaker
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)
        repo.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, repo.themeMode.value)
        repo.setThemeMode(AppThemeMode.SYSTEM)

        val bundle = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Super Over Tie Test",
                teamAName = "Alpha",
                teamAShort = "ALP",
                teamBName = "Bravo",
                teamBShort = "BRA",
                oversPerInnings = 1,
                ballsPerOver = 6,
                playersPerSide = 4
            ),
            scorerUid = "test_uid",
            scorerName = "Test Scorer"
        )
        val striker = bundle.players.first { it.teamId == bundle.match.innings2TeamId }.id
        val nonStriker = bundle.players.filter { it.teamId == bundle.match.innings2TeamId }[1].id
        val bowler = bundle.players.first { it.teamId == bundle.match.innings1TeamId }.id
        repo.startGullySuperOver(bundle.match.id, striker, nonStriker, bowler)
        val soBundle = repo.getBundle(bundle.match.id)!!
        assertTrue(soBundle.match.isSuperOver)
        assertEquals(1L, soBundle.match.oversPerInnings)
        assertEquals(0L, soBundle.match.innings1Runs)
    }

    @Test
    fun `live partnership dashboard displays standing runs balls faced and crr projected total`() {
        val standBalls = (1..18).map { idx ->
            BallEvent(
                sequence = idx.toLong(),
                overNumber = (idx - 1L) / 6L,
                ballInOver = ((idx - 1L) % 6L) + 1L,
                strikerId = if (idx % 2 == 1) "s1" else "ns1",
                nonStrikerId = if (idx % 2 == 1) "ns1" else "s1",
                bowlerId = "b1",
                runsOffBat = 2L,
                isLegalDelivery = true
            ).toMap()
        }
        val innings = InningsDoc(
            id = "1",
            matchId = "dash_test_1",
            inningsNumber = 1L,
            totalRuns = 36L,
            wickets = 1L,
            legalBalls = 18L,
            balls = standBalls
        )
        val match = Match(
            id = "dash_test_1",
            oversPerInnings = 20L,
            ballsPerOver = 6L,
            currentInnings = 1L,
            strikerId = "s1",
            nonStrikerId = "ns1",
            bowlerId = "b1",
            innings1Runs = 36L,
            innings1Wickets = 1L,
            innings1LegalBalls = 18L,
            partnershipRuns = 36L,
            partnershipBalls = 18L,
            status = MatchStatus.LIVE.wireValue
        )

        composeTestRule.setContent {
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                LivePartnershipDashboard(
                    match = match,
                    activeInnings = innings,
                    strikerName = "Virat",
                    nonStrikerName = "Rohit",
                    isBeginnerMode = false,
                    singleBatterSoloMode = false
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("live_partnership_dashboard").assertExists()
        composeTestRule.onNodeWithTag("partnership_runs_text").assertTextEquals("36")
        composeTestRule.onNodeWithTag("partnership_balls_text").assertTextEquals("18 balls")
        composeTestRule.onNodeWithTag("projected_total_crr_text").assertTextEquals("240")
        composeTestRule.onNodeWithText("Virat 18 (9)").assertExists()
        composeTestRule.onNodeWithText("Rohit 18 (9)").assertExists()
    }

    @Test
    fun `delivery celebrations detect 50 100 150 runs 3W 5W hauls and distinct ball event emojis`() {
        val players = listOf(
            Player(id = "bat1", teamId = "tA", name = "Shubman"),
            Player(id = "bat2", teamId = "tA", name = "Ishan"),
            Player(id = "bowl1", teamId = "tB", name = "Bumrah")
        ).associateBy { it.id }

        val baseMatch = Match(
            id = "m_cel",
            teamAId = "tA",
            teamBId = "tB",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tA",
            innings2TeamId = "tB",
            oversPerInnings = 20L,
            ballsPerOver = 6L,
            playersPerSide = 11L,
            currentInnings = 1L,
            strikerId = "bat1",
            nonStrikerId = "bat2",
            bowlerId = "bowl1",
            status = MatchStatus.LIVE.wireValue
        )

        fun buildBatterPreInnings(runs: Int): InningsDoc {
            val balls = mutableListOf<Map<String, Any>>()
            var remaining = runs
            var seq = 1L
            while (remaining > 0) {
                val r = minOf(6, remaining)
                balls += BallEvent(
                    sequence = seq++,
                    overNumber = 0L,
                    ballInOver = 1L,
                    strikerId = "bat1",
                    nonStrikerId = "bat2",
                    bowlerId = "bowl1",
                    runsOffBat = r.toLong(),
                    isLegalDelivery = true
                ).toMap()
                remaining -= r
            }
            return InningsDoc(id = "1", matchId = "m_cel", totalRuns = runs.toLong(), legalBalls = balls.size.toLong(), balls = balls)
        }

        // 1. Batter crosses 50 (48 -> 52 via FOUR)
        val pre48 = buildBatterPreInnings(48)
        val outcome50 = CricketScoringEngine.applyDelivery(baseMatch, pre48, players, DeliveryInput(runsOffBat = 4))
        val cel50 = CricketCelebrations.evaluateDeliveryCelebration(pre48, outcome50, players)!!
        assertEquals(CelebrationTier.BATTER_50, cel50.tier)
        assertTrue(cel50.emojiBanner.contains("🏏"))
        assertTrue(cel50.headline.contains("50") || cel50.headline.contains("FIFTY"))

        // 2. Batter crosses 100 (96 -> 102 via SIX)
        val pre96 = buildBatterPreInnings(96)
        val outcome100 = CricketScoringEngine.applyDelivery(baseMatch, pre96, players, DeliveryInput(runsOffBat = 6))
        val cel100 = CricketCelebrations.evaluateDeliveryCelebration(pre96, outcome100, players)!!
        assertEquals(CelebrationTier.BATTER_100, cel100.tier)
        assertTrue(cel100.emojiBanner.contains("💯"))
        assertTrue(cel100.subtitle.contains("SIX"))

        // 3. Batter crosses 150 (148 -> 152 via FOUR)
        val pre148 = buildBatterPreInnings(148)
        val outcome150 = CricketScoringEngine.applyDelivery(baseMatch, pre148, players, DeliveryInput(runsOffBat = 4))
        val cel150 = CricketCelebrations.evaluateDeliveryCelebration(pre148, outcome150, players)!!
        assertEquals(CelebrationTier.BATTER_150, cel150.tier)
        assertTrue(cel150.emojiBanner.contains("👑"))

        // 4. Bowler crosses 3 wickets and 5 wickets (Run Out must NOT credit bowler)
        fun buildBowlerWicketsPreInnings(wickets: Int): InningsDoc {
            val balls = mutableListOf<Map<String, Any>>()
            var seq = 1L
            for (i in 1..wickets) {
                balls += BallEvent(
                    sequence = seq++,
                    overNumber = (seq - 1) / 6L,
                    ballInOver = ((seq - 1) % 6L) + 1L,
                    strikerId = "bat1",
                    nonStrikerId = "bat2",
                    bowlerId = "bowl1",
                    isLegalDelivery = true,
                    isWicket = true,
                    dismissalType = DismissalType.BOWLED.wireValue,
                    dismissedPlayerId = "bat1"
                ).toMap()
                balls += BallEvent(
                    sequence = seq++,
                    overNumber = (seq - 1) / 6L,
                    ballInOver = ((seq - 1) % 6L) + 1L,
                    strikerId = "bat1",
                    nonStrikerId = "bat2",
                    bowlerId = "bowl1",
                    runsOffBat = 0L,
                    isLegalDelivery = true
                ).toMap()
            }
            return InningsDoc(id = "1", matchId = "m_cel", wickets = wickets.toLong(), legalBalls = balls.size.toLong(), balls = balls)
        }

        val pre2Wkts = buildBowlerWicketsPreInnings(2)
        val runOutOutcome = CricketScoringEngine.applyDelivery(
            baseMatch, pre2Wkts, players,
            DeliveryInput(isWicket = true, dismissalType = DismissalType.RUN_OUT, dismissedPlayerId = "bat1")
        )
        val celRunOut = CricketCelebrations.evaluateDeliveryCelebration(pre2Wkts, runOutOutcome, players)!!
        assertEquals(CelebrationTier.WICKET, celRunOut.tier) // NOT BOWLER_3W!

        val thirdWktOutcome = CricketScoringEngine.applyDelivery(
            baseMatch, pre2Wkts, players,
            DeliveryInput(isWicket = true, dismissalType = DismissalType.BOWLED, dismissedPlayerId = "bat1")
        )
        val cel3W = CricketCelebrations.evaluateDeliveryCelebration(pre2Wkts, thirdWktOutcome, players)!!
        assertEquals(CelebrationTier.BOWLER_3W, cel3W.tier)
        assertTrue(cel3W.emojiBanner.contains("🌟"))

        val pre4Wkts = buildBowlerWicketsPreInnings(4)
        val fifthWktOutcome = CricketScoringEngine.applyDelivery(
            baseMatch, pre4Wkts, players,
            DeliveryInput(isWicket = true, dismissalType = DismissalType.LBW, dismissedPlayerId = "bat1")
        )
        val cel5W = CricketCelebrations.evaluateDeliveryCelebration(pre4Wkts, fifthWktOutcome, players)!!
        assertEquals(CelebrationTier.BOWLER_5W, cel5W.tier)
        assertTrue(cel5W.emojiBanner.contains("🏆"))

        // 5. Distinct enjoyable emojis for Six, Four, Wicket, Wide, No-Ball
        val freshInn = InningsDoc(id = "1", matchId = "m_cel")
        val celSix = CricketCelebrations.evaluateDeliveryCelebration(
            freshInn, CricketScoringEngine.applyDelivery(baseMatch, freshInn, players, DeliveryInput(runsOffBat = 6)), players
        )!!
        val celFour = CricketCelebrations.evaluateDeliveryCelebration(
            freshInn, CricketScoringEngine.applyDelivery(baseMatch, freshInn, players, DeliveryInput(runsOffBat = 4)), players
        )!!
        val celWicket = CricketCelebrations.evaluateDeliveryCelebration(
            freshInn, CricketScoringEngine.applyDelivery(baseMatch, freshInn, players, DeliveryInput(isWicket = true, dismissalType = DismissalType.CAUGHT)), players
        )!!
        val celWide = CricketCelebrations.evaluateDeliveryCelebration(
            freshInn, CricketScoringEngine.applyDelivery(baseMatch, freshInn, players, DeliveryInput(extraType = ExtraType.WIDE)), players
        )!!
        val celNoBall = CricketCelebrations.evaluateDeliveryCelebration(
            freshInn, CricketScoringEngine.applyDelivery(baseMatch, freshInn, players, DeliveryInput(extraType = ExtraType.NO_BALL)), players
        )!!

        val distinctEmojiSets = setOf(
            celSix.emojiBanner,
            celFour.emojiBanner,
            celWicket.emojiBanner,
            celWide.emojiBanner,
            celNoBall.emojiBanner
        )
        assertEquals(5, distinctEmojiSets.size)
        assertTrue(celSix.emojiBanner.contains("🚀"))
        assertTrue(celFour.emojiBanner.contains("⚡"))
        assertTrue(celWicket.emojiBanner.contains("☝️"))
        assertTrue(celWide.emojiBanner.contains("🙅"))
        assertTrue(celNoBall.emojiBanner.contains("🚨"))

        // 6. Verify DeliveryCelebrationBanner UI renders emoji banner and milestone headline
        composeTestRule.setContent {
            CreasePulseTheme(themeMode = AppThemeMode.LIGHT) {
                DeliveryCelebrationBanner(
                    celebration = cel100,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delivery_celebration_banner").assertExists()
        composeTestRule.onNodeWithTag("celebration_emoji_text").assertTextEquals(cel100.emojiBanner)
        composeTestRule.onNodeWithTag("celebration_badge_text").assertTextEquals("CENTURY 100")
        composeTestRule.onNodeWithTag("celebration_headline_text").assertExists()
    }

    @Test
    fun `match intelligence computes win prob momentum dot pressure bowler spell hat trick and broadcast hero ui`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)
        repo.setSoundCuesEnabled(false)
        repo.setHapticsEnabled(false)
        repo.setMinimalMotionEnabled(true)
        assertFalse(repo.soundCuesEnabled.value)
        assertFalse(repo.hapticsEnabled.value)
        assertTrue(repo.minimalMotionEnabled.value)
        repo.setSoundCuesEnabled(true)
        repo.setHapticsEnabled(true)
        repo.setMinimalMotionEnabled(false)

        val players = listOf(
            Player(id = "bat1", teamId = "tA", name = "Suryakumar"),
            Player(id = "bat2", teamId = "tA", name = "Hardik"),
            Player(id = "bat3", teamId = "tA", name = "Tilak"),
            Player(id = "bat4", teamId = "tA", name = "Rinku"),
            Player(id = "bowl1", teamId = "tB", name = "Starc"),
            Player(id = "bowl2", teamId = "tB", name = "Hazlewood")
        ).associateBy { it.id }

        // 1. Chase Win Probability: Easy chase vs Hard chase
        val chaseMatchEasy = Match(
            id = "m_intel_1",
            teamAId = "tB",
            teamAShort = "AUS",
            teamBId = "tA",
            teamBShort = "IND",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tB",
            innings2TeamId = "tA",
            oversPerInnings = 10L,
            ballsPerOver = 6L,
            playersPerSide = 11L,
            currentInnings = 2L,
            innings1Runs = 100L,
            targetRuns = 101L,
            innings2Runs = 95L,
            innings2Wickets = 1L,
            innings2LegalBalls = 36L,
            bowlerId = "bowl1",
            status = MatchStatus.LIVE.wireValue
        )
        val easyInn = InningsDoc(id = "2", matchId = "m_intel_1", totalRuns = 95L, wickets = 1L, legalBalls = 36L)
        val easySnap = MatchIntelligenceEngine.analyze(chaseMatchEasy, easyInn, players)
        assertTrue("Expected batting win % >= 75, got ${easySnap.battingWinPct}", easySnap.battingWinPct >= 75)
        assertEquals(100, easySnap.battingWinPct + easySnap.bowlingWinPct)

        val hardMatch = chaseMatchEasy.copy(innings2Runs = 60L, innings2Wickets = 8L, innings2LegalBalls = 54L)
        val hardInn = InningsDoc(id = "2", matchId = "m_intel_1", totalRuns = 60L, wickets = 8L, legalBalls = 54L)
        val hardSnap = MatchIntelligenceEngine.analyze(hardMatch, hardInn, players)
        assertTrue("Expected batting win % <= 20, got ${hardSnap.battingWinPct}", hardSnap.battingWinPct <= 20)

        // 2. Dot-ball streak pressure + Bowler Hat-Trick detection across deliveries
        val ballsBefore3rd = listOf(
            // Over 0 by Starc: 3 consecutive dots, then 2 wickets
            BallEvent(sequence = 1L, overNumber = 0L, ballInOver = 1L, bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 2L, overNumber = 0L, ballInOver = 2L, bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 3L, overNumber = 0L, ballInOver = 3L, bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 4L, overNumber = 0L, ballInOver = 4L, bowlerId = "bowl1", isLegalDelivery = true, isWicket = true, dismissalType = DismissalType.BOWLED.wireValue, dismissedPlayerId = "bat1").toMap(),
            BallEvent(sequence = 5L, overNumber = 0L, ballInOver = 5L, bowlerId = "bowl1", isLegalDelivery = true, isWicket = true, dismissalType = DismissalType.CAUGHT.wireValue, dismissedPlayerId = "bat2").toMap()
        )
        val preHatTrickInn = InningsDoc(
            id = "2",
            matchId = "m_intel_1",
            totalRuns = 60L,
            wickets = 2L,
            legalBalls = 5L,
            balls = ballsBefore3rd
        )
        val preHatSnap = MatchIntelligenceEngine.analyze(
            chaseMatchEasy.copy(innings2Runs = 60L, innings2Wickets = 2L, innings2LegalBalls = 5L),
            preHatTrickInn,
            players
        )
        assertEquals(MomentumTrend.BOWLING_SQUEEZE, preHatSnap.momentumTrend)
        assertEquals(HatTrickStatus.ON_HAT_TRICK, preHatSnap.bowlerSpell?.hatTrickStatus)
        assertEquals(3, preHatSnap.bowlerSpell?.spellDots)

        // 3rd consecutive bowler wicket completes the Hat-Trick and fires CelebrationTier.BOWLER_HAT_TRICK
        val thirdWktOutcome = CricketScoringEngine.applyDelivery(
            match = chaseMatchEasy.copy(strikerId = "bat3", nonStrikerId = "bat4", bowlerId = "bowl1"),
            innings = preHatTrickInn,
            playersById = players,
            input = DeliveryInput(isWicket = true, dismissalType = DismissalType.LBW, dismissedPlayerId = "bat3")
        )
        val hatCelebration = CricketCelebrations.evaluateDeliveryCelebration(preHatTrickInn, thirdWktOutcome, players)!!
        assertEquals(CelebrationTier.BOWLER_HAT_TRICK, hatCelebration.tier)
        assertTrue(hatCelebration.emojiBanner.contains("🎩"))

        val postHatSnap = MatchIntelligenceEngine.analyze(thirdWktOutcome.updatedMatch, thirdWktOutcome.updatedInnings, players)
        assertEquals(HatTrickStatus.HAT_TRICK_COMPLETED, postHatSnap.bowlerSpell?.hatTrickStatus)

        // 3. Render BroadcastHeroScoreboard + QuickTapScoringStrip in Compose UI
        var quickTappedSix = false
        composeTestRule.setContent {
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    BroadcastHeroScoreboard(
                        match = chaseMatchEasy,
                        battingTeamName = "Team India",
                        intelligence = preHatSnap,
                        thisOverBalls = preHatTrickInn.parsedBalls(),
                        isBeginnerMode = false,
                        minimalMotionEnabled = false,
                        onOpenOfflineQr = {},
                        ballPillContent = {}
                    )
                    QuickTapScoringStrip(
                        isCommitting = false,
                        soundCuesEnabled = true,
                        hapticsEnabled = true,
                        minimalMotionEnabled = false,
                        onToggleSound = {},
                        onToggleHaptics = {},
                        onToggleMinimalMotion = {},
                        onScoreRun = { r -> if (r == 6) quickTappedSix = true },
                        onOpenWide = {},
                        onOpenWicket = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("broadcast_hero_card").assertExists()
        composeTestRule.onNodeWithTag("win_probability_bar").assertExists()
        composeTestRule.onNodeWithTag("hat_trick_alert_banner").assertExists()
        composeTestRule.onNodeWithTag("momentum_streak_pill").assertExists()
        composeTestRule.onNodeWithTag("bowler_spell_pill").assertExists()
        composeTestRule.onNodeWithTag("quick_tap_6").performScrollTo().assertExists().performClick()
        composeTestRule.onNodeWithTag("sensory_minimal_motion_chip").assertExists()
        composeTestRule.waitForIdle()
        assertTrue(quickTappedSix)
    }

    @Test
    fun `match archives persists archive state filters past games and easy mode declutters scoreboard`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)

        val bundle1 = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Archive Derby 1",
                teamAName = "Royal Lions",
                teamAShort = "ROY",
                teamBName = "Super Falcons",
                teamBShort = "FAL",
                oversPerInnings = 2,
                ballsPerOver = 6,
                playersPerSide = 4
            ),
            scorerUid = "arch_u1",
            scorerName = "Scorer Aman"
        )

        // Manually archive bundle1 and verify persistence
        assertFalse(repo.isMatchArchived(bundle1.match.id))
        val archivedNow = repo.toggleArchiveMatch(bundle1.match.id)
        assertTrue(archivedNow)
        assertTrue(repo.isMatchArchived(bundle1.match.id))
        assertTrue(bundle1.match.id in repo.archivedMatchIds.value)

        // Create a completed match (bundle2) that automatically appears in Match Archives
        val bundle2 = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Sunday Final",
                teamAName = "Marina Warriors",
                teamAShort = "MAR",
                teamBName = "Beach Blazers",
                teamBShort = "BCH",
                oversPerInnings = 1,
                ballsPerOver = 6,
                playersPerSide = 4
            ),
            scorerUid = "arch_u1",
            scorerName = "Scorer Aman"
        )
        repo.scoreGullyBall(bundle2.match.id, DeliveryInput(runsOffBat = 6), "Scorer Aman")
        repo.endGullyInningsEarly(bundle2.match.id)
        val b2AfterInn1 = repo.getBundle(bundle2.match.id)!!
        val inn2Batters = b2AfterInn1.players.filter { it.teamId == b2AfterInn1.match.innings2TeamId }
        val inn2Bowler = b2AfterInn1.players.first { it.teamId == b2AfterInn1.match.innings1TeamId }
        repo.startGullySecondInnings(bundle2.match.id, inn2Batters[0].id, inn2Batters[1].id, inn2Bowler.id)
        repo.scoreGullyBall(bundle2.match.id, DeliveryInput(runsOffBat = 4), "Scorer Aman")
        repo.endGullyInningsEarly(bundle2.match.id)

        val completedBundle2 = repo.getBundle(bundle2.match.id)!!
        assertEquals(MatchStatus.COMPLETED.wireValue, completedBundle2.match.status)

        var openedMatchId: String? = null
        var toggledArchiveId: String? = null

        composeTestRule.setContent {
            CreasePulseTheme(themeMode = AppThemeMode.LIGHT) {
                com.example.ui.components.MatchArchivesSection(
                    gullyMatches = listOf(repo.getBundle(bundle1.match.id)!!, completedBundle2),
                    leagueMatches = emptyList(),
                    activeLeagueName = null,
                    archivedMatchIds = repo.archivedMatchIds.value,
                    onOpenMatch = { _, mid -> openedMatchId = mid },
                    onToggleArchiveMatch = { mid -> toggledArchiveId = mid },
                    onShareGullyQr = {},
                    onDeleteGullyMatch = {},
                    onStartNewMatch = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("match_archives_section").assertExists()
        composeTestRule.onNodeWithTag("match_archives_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("archive_match_card_${bundle1.match.id}"))
        composeTestRule.onNodeWithTag("archive_match_card_${bundle1.match.id}").assertExists()

        // Tap "Restore" on the manually archived match
        composeTestRule.onNodeWithTag("toggle_archive_match_${bundle1.match.id}")
            .performClick()
        assertEquals(bundle1.match.id, toggledArchiveId)

        // Scroll to the completed match card and tap "View Scorecard"
        composeTestRule.onNodeWithTag("match_archives_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("archive_match_card_${completedBundle2.match.id}"))
        composeTestRule.onNodeWithTag("archive_match_card_${completedBundle2.match.id}").assertExists()
        composeTestRule.onNodeWithTag("archive_open_match_${completedBundle2.match.id}")
            .performClick()
        assertEquals(completedBundle2.match.id, openedMatchId)

        // Unarchive in repository and verify state updates
        repo.unarchiveMatch(bundle1.match.id)
        assertFalse(repo.isMatchArchived(bundle1.match.id))
    }

    @Test
    fun `crease players card highlights striker in green and swaps strike when clicking either batter`() {
        val virat = Player(id = "p1", teamId = "tA", name = "Virat")
        val rohit = Player(id = "p2", teamId = "tA", name = "Rohit")
        val bumrah = Player(id = "b1", teamId = "tB", name = "Bumrah")
        val playersById = listOf(virat, rohit, bumrah).associateBy { it.id }

        val initialMatch = Match(
            id = "m_strike_swap",
            teamAId = "tA",
            teamBId = "tB",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tA",
            innings2TeamId = "tB",
            oversPerInnings = 10L,
            ballsPerOver = 6L,
            strikerId = "p1",
            nonStrikerId = "p2",
            bowlerId = "b1",
            status = MatchStatus.LIVE.wireValue
        )

        var swapCount = 0

        composeTestRule.setContent {
            var liveMatch by remember { mutableStateOf(initialMatch) }
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                CreasePlayersCard(
                    match = liveMatch,
                    strikerPlayer = playersById[liveMatch.strikerId],
                    nonStrikerPlayer = playersById[liveMatch.nonStrikerId],
                    bowlerPlayer = playersById[liveMatch.bowlerId],
                    strikerLine = null,
                    nonStrikerLine = null,
                    bowlerLine = null,
                    isAuthorizedScorer = true,
                    isBeginnerMode = true,
                    singleBatterSoloMode = false,
                    onSwapStrike = {
                        swapCount++
                        liveMatch = liveMatch.copy(
                            strikerId = liveMatch.nonStrikerId,
                            nonStrikerId = liveMatch.strikerId
                        )
                    },
                    onPickBatter = {},
                    onPickBowler = {},
                    onOpenManageNames = {},
                    onRenameSinglePlayer = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Initially Virat is on strike (green highlight semantics IsOnStrikeKey == true)
        composeTestRule.onNodeWithTag("crease_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, true))
            .assertTextContains("Virat *", substring = true)
        composeTestRule.onNodeWithTag("striker_on_strike_badge", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("crease_non_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, false))
            .assertTextContains("Rohit", substring = true)

        // Tap the non-striker batter row -> swaps strike so Rohit becomes the green on-strike batter
        composeTestRule.onNodeWithTag("crease_non_striker_row").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, swapCount)
        composeTestRule.onNodeWithTag("crease_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, true))
            .assertTextContains("Rohit *", substring = true)
        composeTestRule.onNodeWithTag("crease_non_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, false))
            .assertTextContains("Virat", substring = true)

        // Tap the green on-strike batter row -> swaps strike back to Virat
        composeTestRule.onNodeWithTag("crease_striker_row").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, swapCount)
        composeTestRule.onNodeWithTag("crease_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, true))
            .assertTextContains("Virat *", substring = true)
    }

    @Test
    fun `guided scoring mode walks new user through all 4 steps and persists completion`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)
        repo.setGuidedScoringCompleted(false)
        assertFalse(repo.guidedScoringCompleted.value)

        var swappedInTour = false
        var guidedRunsScored = -1
        var undidInTour = false
        var tourFinished = false

        composeTestRule.setContent {
            var step by remember { mutableStateOf(GuidedScoringStep.SCOREBOARD) }
            var firstBallRecorded by remember { mutableStateOf(false) }
            val fakeBounds = remember {
                mapOf(
                    GuidedScoringStep.SCOREBOARD to Rect(20f, 40f, 600f, 220f),
                    GuidedScoringStep.STRIKER_CREASE to Rect(20f, 240f, 600f, 420f),
                    GuidedScoringStep.FIRST_BALL_KEYPAD to Rect(20f, 440f, 600f, 700f),
                    GuidedScoringStep.UNDO_AND_READY to Rect(420f, 450f, 580f, 510f)
                )
            }
            CreasePulseTheme(themeMode = AppThemeMode.LIGHT) {
                GuidedScoringCoachOverlay(
                    visible = !tourFinished,
                    currentStep = step,
                    targetBoundsInRoot = fakeBounds,
                    strikerName = "Virat",
                    nonStrikerName = "Rohit",
                    canSwapStrike = true,
                    firstBallRecordedInTour = firstBallRecorded,
                    minimalMotionEnabled = true,
                    onSwapStrikeDemo = { swappedInTour = true },
                    onScoreGuidedBall = { runs ->
                        guidedRunsScored = runs
                        firstBallRecorded = true
                        step = GuidedScoringStep.UNDO_AND_READY
                    },
                    onUndoGuidedBall = {
                        undidInTour = true
                        firstBallRecorded = false
                    },
                    onNextStep = { step.next()?.let { step = it } },
                    onPrevStep = { step.previous()?.let { step = it } },
                    onSkip = { tourFinished = true },
                    onFinish = {
                        tourFinished = true
                        repo.setGuidedScoringCompleted(true)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Step 1: Scoreboard
        composeTestRule.onNodeWithTag("guided_coach_overlay").assertExists()
        composeTestRule.onNodeWithTag("guided_step_badge").assertTextContains("STEP 1 OF 4", substring = true)
        composeTestRule.onNodeWithTag("guided_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: Green On-Strike Batter + Try Swap
        composeTestRule.onNodeWithTag("guided_step_badge").assertTextContains("STEP 2 OF 4", substring = true)
        composeTestRule.onNodeWithTag("guided_try_swap_strike_button").performClick()
        assertTrue(swappedInTour)
        composeTestRule.onNodeWithTag("guided_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 3: Try First Ball Entry (4 runs) -> auto-advances to Step 4
        composeTestRule.onNodeWithTag("guided_step_badge").assertTextContains("STEP 3 OF 4", substring = true)
        composeTestRule.onNodeWithTag("guided_try_ball_4").performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, guidedRunsScored)

        // Step 4: Undo Test Ball & Finish Guided Scoring Mode
        composeTestRule.onNodeWithTag("guided_step_badge").assertTextContains("STEP 4 OF 4", substring = true)
        composeTestRule.onNodeWithTag("guided_try_undo_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(undidInTour)

        composeTestRule.onNodeWithTag("guided_finish_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(tourFinished)
        assertTrue(repo.guidedScoringCompleted.value)
    }

    @Test
    fun `prominent undo button previews last ball and reverts mis-tap cleanly`() {
        val players = listOf(
            Player(id = "p1", teamId = "tA", name = "Virat"),
            Player(id = "p2", teamId = "tA", name = "Rohit"),
            Player(id = "b1", teamId = "tB", name = "Bumrah")
        ).associateBy { it.id }

        val initialMatch = Match(
            id = "m_undo_ui",
            teamAId = "tA",
            teamBId = "tB",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tA",
            innings2TeamId = "tB",
            oversPerInnings = 5L,
            ballsPerOver = 6L,
            strikerId = "p1",
            nonStrikerId = "p2",
            bowlerId = "b1",
            status = MatchStatus.LIVE.wireValue
        )
        val initialInnings = InningsDoc(id = "1", matchId = "m_undo_ui", inningsNumber = 1L)

        // Simulate a mis-tapped 6 on Ball 0.1
        val afterSix = CricketScoringEngine.applyDelivery(
            match = initialMatch,
            innings = initialInnings,
            playersById = players,
            input = DeliveryInput(runsOffBat = 6)
        )
        assertEquals(6L, afterSix.updatedInnings.totalRuns)

        var currentMatch = afterSix.updatedMatch
        var currentInnings = afterSix.updatedInnings

        composeTestRule.setContent {
            var lastBall by remember { mutableStateOf(currentInnings.parsedBalls().lastOrNull()) }
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                ProminentUndoBallButton(
                    lastBall = lastBall,
                    isCommitting = false,
                    onUndo = {
                        val undone = CricketScoringEngine.undoLastDelivery(currentMatch, currentInnings)!!
                        currentMatch = undone.updatedMatch
                        currentInnings = undone.updatedInnings
                        lastBall = currentInnings.parsedBalls().lastOrNull()
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Button is enabled and previews the mis-tapped 6
        composeTestRule.onNodeWithTag("prominent_undo_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("prominent_undo_last_ball_summary", useUnmergedTree = true)
            .assertTextContains("Ball 0.1 • 6 🚀 SIX", substring = true)

        // Tap prominent Undo -> reverts score back to 0/0 (0.0) and disables button when empty
        composeTestRule.onNodeWithTag("prominent_undo_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(0L, currentInnings.totalRuns)
        assertEquals(0L, currentInnings.legalBalls)
        assertEquals("p1", currentMatch.strikerId)
        composeTestRule.onNodeWithTag("prominent_undo_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("prominent_undo_last_ball_summary", useUnmergedTree = true)
            .assertTextContains("No balls bowled yet", substring = true)
    }

    @Test
    fun `saved team squads supports crud bulk paste and creates gully match with exact player roles`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalSessionAndGullyRepository.getInstance(context)

        // Bulk parser handles commas, newlines, numbered bullets, and deduplicates
        val parsed = LocalSessionAndGullyRepository.parseBulkPlayerNames(
            "1. Rohit Sharma, Virat Kohli\n2) Jasprit Bumrah\nvirat kohli\n- Hardik Pandya"
        )
        assertEquals(listOf("Rohit Sharma", "Virat Kohli", "Jasprit Bumrah", "Hardik Pandya"), parsed.map { it.name })

        // Create squad
        val created = repo.saveOrUpdateSquad(
            name = "Mumbai Mavericks",
            shortCode = "MUM",
            colorHex = "#10E88A",
            players = listOf(
                SavedSquadPlayer(id = "sp_1", name = "Rohit Sharma", role = PlayerRole.BATTER),
                SavedSquadPlayer(id = "sp_2", name = "Jasprit Bumrah", role = PlayerRole.BOWLER)
            )
        ).getOrThrow()
        assertEquals("Mumbai Mavericks", created.name)
        assertEquals("MUM", created.shortCode)
        assertEquals(2, created.players.size)
        assertTrue(repo.savedSquads.value.any { it.id == created.id })

        // Quick-add a player and verify update
        val added = repo.addPlayerToSavedSquad(created.id, "MS Dhoni", PlayerRole.WICKETKEEPER).getOrThrow()
        assertEquals(3, added.players.size)
        assertTrue(added.players.any { it.name == "MS Dhoni" && it.role == PlayerRole.WICKETKEEPER })

        // Remove a player
        val removedTargetId = added.players.first { it.name == "Jasprit Bumrah" }.id
        val afterRemove = repo.removePlayerFromSavedSquad(created.id, removedTargetId).getOrThrow()
        assertEquals(2, afterRemove.players.size)
        assertFalse(afterRemove.players.any { it.name == "Jasprit Bumrah" })

        // Starting a match with saved player names & roles preserves roles on created Players
        val bundle = repo.createQuickGullyMatch(
            rules = GullyMatchRules(
                matchTitle = "Squad Clash",
                teamAName = created.name,
                teamAShort = created.shortCode,
                teamBName = "Chennai Kings",
                teamBShort = "CSK",
                oversPerInnings = 5,
                ballsPerOver = 6,
                playersPerSide = 2,
                teamAPlayerNames = afterRemove.players.map { it.name },
                teamAPlayerRoles = afterRemove.players.map { it.role },
                teamBPlayerNames = listOf("Ruturaj", "Jadeja"),
                teamBPlayerRoles = listOf(PlayerRole.BATTER, PlayerRole.ALL_ROUNDER)
            ),
            scorerUid = "sq_uid",
            scorerName = "Coach"
        )
        val teamAPlayers = bundle.players.filter { it.teamId == bundle.match.teamAId }
        assertEquals(listOf("Rohit Sharma", "MS Dhoni"), teamAPlayers.map { it.name })
        assertEquals(PlayerRole.WICKETKEEPER.wireValue, teamAPlayers[1].role)

        // Delete squad cleans up store
        repo.deleteSavedSquad(created.id)
        assertFalse(repo.savedSquads.value.any { it.id == created.id })
    }

    @Test
    fun `saved squads ui creates squad and displays saved squad card`() {
        val squadsState = mutableStateOf<List<SavedTeamSquad>>(emptyList())

        composeTestRule.setContent {
            val squads by remember { squadsState }
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                SavedSquadsSection(
                    savedSquads = squads,
                    canImportToCloudLeague = false,
                    activeLeagueName = null,
                    onSaveOrUpdateSquad = { id, name, shortCode, colorHex, players ->
                        val sq = SavedTeamSquad(
                            id = id ?: "sq_new_${squads.size + 1}",
                            name = name,
                            shortCode = shortCode,
                            colorHex = colorHex,
                            players = players
                        )
                        squadsState.value = listOf(sq) + squads.filterNot { it.id == sq.id }
                    },
                    onQuickAddPlayer = { _, _, _ -> },
                    onDeleteSquad = { sqId -> squadsState.value = squads.filterNot { it.id == sqId } },
                    onImportToCloudLeague = {},
                    onStartMatchWithSquads = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_saved_squad_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("squad_name_input").performTextInput("Royal Blazers")
        composeTestRule.onNodeWithTag("squad_add_player_input").performScrollTo().performTextInput("Virat")
        composeTestRule.onNodeWithTag("squad_add_player_confirm").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("squad_add_player_input").performScrollTo().performTextInput("Faf")
        composeTestRule.onNodeWithTag("squad_add_player_confirm").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("save_squad_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, squadsState.value.size)
        val savedA = squadsState.value.first()
        assertEquals("Royal Blazers", savedA.name)
        assertEquals(listOf("Virat", "Faf"), savedA.players.map { it.name })
        composeTestRule.onNodeWithTag("saved_squad_card_${savedA.id}").assertExists()
    }

    @Test
    fun `match wizard selects predefined saved squads and filters playing squad without manual entry`() {
        val squadA = SavedTeamSquad(
            id = "sq_alpha",
            name = "Alpha Lions",
            shortCode = "ALP",
            players = listOf(
                SavedSquadPlayer(id = "a1", name = "Aarav", role = PlayerRole.BATTER),
                SavedSquadPlayer(id = "a2", name = "Kabir", role = PlayerRole.WICKETKEEPER),
                SavedSquadPlayer(id = "a3", name = "Dev (Bench)", role = PlayerRole.BOWLER)
            )
        )
        val squadB = SavedTeamSquad(
            id = "sq_bravo",
            name = "Bravo Hawks",
            shortCode = "BRV",
            players = listOf(
                SavedSquadPlayer(id = "b1", name = "Rohan", role = PlayerRole.ALL_ROUNDER),
                SavedSquadPlayer(id = "b2", name = "Nikhil", role = PlayerRole.BOWLER)
            )
        )
        var capturedRules: GullyMatchRules? = null

        composeTestRule.setContent {
            CreasePulseTheme(themeMode = AppThemeMode.LIGHT) {
                GullyQuickMatchWizardDialog(
                    savedSquads = listOf(squadA, squadB),
                    onDismiss = {},
                    onStartGullyMatch = { rules -> capturedRules = rules }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("match_setup_saved_squads_box").assertExists()
        composeTestRule.onNodeWithTag("pick_squad_a_sq_alpha").performClick()
        composeTestRule.waitForIdle()
        // Deselect bench player a3 so only Aarav and Kabir play today
        composeTestRule.onNodeWithTag("select_player_a_a3").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pick_squad_b_sq_bravo").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("start_gully_match_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(capturedRules)
        assertEquals("Alpha Lions", capturedRules!!.teamAName)
        assertEquals("ALP", capturedRules!!.teamAShort)
        assertEquals(listOf("Aarav", "Kabir"), capturedRules!!.teamAPlayerNames)
        assertEquals(listOf(PlayerRole.BATTER, PlayerRole.WICKETKEEPER), capturedRules!!.teamAPlayerRoles)
        assertEquals("Bravo Hawks", capturedRules!!.teamBName)
        assertEquals("BRV", capturedRules!!.teamBShort)
        assertEquals(listOf("Rohan", "Nikhil"), capturedRules!!.teamBPlayerNames)
        assertEquals(listOf(PlayerRole.ALL_ROUNDER, PlayerRole.BOWLER), capturedRules!!.teamBPlayerRoles)
    }

    @Test
    fun `win probability and momentum pressure meter updates in real time as firestore match score changes`() {
        val players = listOf(
            Player(id = "bat1", teamId = "tA", name = "Kohli"),
            Player(id = "bat2", teamId = "tA", name = "Gill"),
            Player(id = "bowl1", teamId = "tB", name = "Cummins")
        ).associateBy { it.id }

        // Initial Firestore snapshot: tight 2nd-innings chase under heavy dot-ball & wicket pressure
        val squeezeBalls = listOf(
            BallEvent(sequence = 1L, overNumber = 0L, ballInOver = 1L, strikerId = "bat1", bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 2L, overNumber = 0L, ballInOver = 2L, strikerId = "bat1", bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 3L, overNumber = 0L, ballInOver = 3L, strikerId = "bat1", bowlerId = "bowl1", runsOffBat = 0L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 4L, overNumber = 0L, ballInOver = 4L, strikerId = "bat1", bowlerId = "bowl1", isLegalDelivery = true, isWicket = true, dismissalType = DismissalType.BOWLED.wireValue, dismissedPlayerId = "bat1").toMap()
        )
        val initialMatch = Match(
            id = "m_fs_live_1",
            teamAId = "tB",
            teamAShort = "AUS",
            teamBId = "tA",
            teamBShort = "IND",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tB",
            innings2TeamId = "tA",
            oversPerInnings = 5L,
            ballsPerOver = 6L,
            playersPerSide = 6L,
            currentInnings = 2L,
            innings1Runs = 55L,
            targetRuns = 56L,
            innings2Runs = 20L,
            innings2Wickets = 3L,
            innings2LegalBalls = 16L,
            bowlerId = "bowl1",
            status = MatchStatus.LIVE.wireValue
        )
        val initialInnings = InningsDoc(
            id = "2",
            matchId = "m_fs_live_1",
            inningsNumber = 2L,
            totalRuns = 20L,
            wickets = 3L,
            legalBalls = 16L,
            balls = squeezeBalls
        )

        val liveSnapshotState = mutableStateOf(
            MatchIntelligenceEngine.analyze(initialMatch, initialInnings, players)
        )
        val initialIntel = liveSnapshotState.value
        assertTrue("Expected elevated pressure >= 58%, got ${initialIntel.pressureScorePct}", initialIntel.pressureScorePct >= 58)
        assertTrue("Expected win prob history checkpoints >= 2", initialIntel.winProbHistory.size >= 2)

        composeTestRule.setContent {
            val snap by remember { liveSnapshotState }
            CreasePulseTheme(themeMode = AppThemeMode.DARK) {
                WinProbabilityMomentumMeter(
                    intelligence = snap,
                    syncBadgeState = RoomSyncBadgeState.CLOUD_AND_ROOM_SYNCED,
                    minimalMotionEnabled = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("win_prob_momentum_meter_card").assertExists()
        composeTestRule.onNodeWithTag("firestore_live_sync_badge")
            .assertTextContains("FIRESTORE LIVE", substring = true)
        composeTestRule.onNodeWithTag("meter_win_prob_batting_pct").assertTextEquals("${initialIntel.battingWinPct}%")
        composeTestRule.onNodeWithTag("meter_win_prob_bowling_pct").assertTextEquals("${initialIntel.bowlingWinPct}%")
        composeTestRule.onNodeWithTag("meter_win_prob_bar").assertExists()
        composeTestRule.onNodeWithTag("momentum_pressure_gauge_canvas").assertExists()
        composeTestRule.onNodeWithTag("momentum_win_sparkline_canvas").assertExists()
        composeTestRule.onNodeWithTag("momentum_pressure_pct_text").assertTextEquals("${initialIntel.pressureScorePct}%")

        // Simulate real-time Firestore update: batter smashes 3 consecutive SIXES!
        val blitzBalls = squeezeBalls + listOf(
            BallEvent(sequence = 5L, overNumber = 0L, ballInOver = 5L, strikerId = "bat2", bowlerId = "bowl1", runsOffBat = 6L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 6L, overNumber = 0L, ballInOver = 6L, strikerId = "bat2", bowlerId = "bowl1", runsOffBat = 6L, isLegalDelivery = true).toMap(),
            BallEvent(sequence = 7L, overNumber = 1L, ballInOver = 1L, strikerId = "bat2", bowlerId = "bowl1", runsOffBat = 6L, isLegalDelivery = true).toMap()
        )
        val updatedMatch = initialMatch.copy(innings2Runs = 38L, innings2LegalBalls = 19L)
        val updatedInnings = initialInnings.copy(totalRuns = 38L, legalBalls = 19L, balls = blitzBalls)
        val updatedIntel = MatchIntelligenceEngine.analyze(updatedMatch, updatedInnings, players)

        assertTrue(
            "Expected batting win % to rise after 3 sixes (${initialIntel.battingWinPct} -> ${updatedIntel.battingWinPct})",
            updatedIntel.battingWinPct > initialIntel.battingWinPct
        )
        assertTrue(
            "Expected pressure to drop sharply after 3 sixes (${initialIntel.pressureScorePct} -> ${updatedIntel.pressureScorePct})",
            updatedIntel.pressureScorePct < initialIntel.pressureScorePct
        )
        assertEquals(MomentumTrend.BATTING_SURGE, updatedIntel.momentumTrend)
        assertTrue("Expected positive swing delta on 6", updatedIntel.winProbDeltaPct > 0)

        liveSnapshotState.value = updatedIntel
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("meter_win_prob_batting_pct").assertTextEquals("${updatedIntel.battingWinPct}%")
        composeTestRule.onNodeWithTag("meter_win_prob_bowling_pct").assertTextEquals("${updatedIntel.bowlingWinPct}%")
        composeTestRule.onNodeWithTag("meter_win_prob_delta_badge")
            .assertTextContains("+${updatedIntel.winProbDeltaPct}%", substring = true)
        composeTestRule.onNodeWithTag("momentum_pressure_pct_text").assertTextEquals("${updatedIntel.pressureScorePct}%")
        composeTestRule.onNodeWithTag("momentum_last6_summary_text")
            .assertTextContains("3 bnd", substring = true)
    }

    @Test
    fun `classic scoring console renders familiar tabular batters bowler this over and single panel keypad`() {
        val virat = Player(id = "p1", teamId = "tA", name = "Virat")
        val rohit = Player(id = "p2", teamId = "tA", name = "Rohit")
        val bumrah = Player(id = "b1", teamId = "tB", name = "Bumrah")
        val playersById = listOf(virat, rohit, bumrah).associateBy { it.id }

        val match = Match(
            id = "m_classic_ui",
            teamAId = "tA",
            teamAName = "India XI",
            teamAShort = "IND",
            teamBId = "tB",
            teamBName = "Australia XI",
            teamBShort = "AUS",
            battingTeamId = "tA",
            bowlingTeamId = "tB",
            innings1TeamId = "tA",
            innings2TeamId = "tB",
            oversPerInnings = 20L,
            ballsPerOver = 6L,
            strikerId = "p1",
            nonStrikerId = "p2",
            bowlerId = "b1",
            innings1Runs = 10L,
            innings1Wickets = 0L,
            innings1LegalBalls = 2L,
            isFreeHit = true,
            status = MatchStatus.LIVE.wireValue
        )
        val ball1 = BallEvent(
            sequence = 1L,
            overNumber = 0L,
            ballInOver = 1L,
            strikerId = "p1",
            nonStrikerId = "p2",
            bowlerId = "b1",
            runsOffBat = 4L,
            isLegalDelivery = true
        )
        val ball2 = BallEvent(
            sequence = 2L,
            overNumber = 0L,
            ballInOver = 2L,
            strikerId = "p1",
            nonStrikerId = "p2",
            bowlerId = "b1",
            runsOffBat = 6L,
            isLegalDelivery = true
        )
        val innings = InningsDoc(
            id = "1",
            matchId = "m_classic_ui",
            inningsNumber = 1L,
            totalRuns = 10L,
            legalBalls = 2L,
            balls = listOf(ball1.toMap(), ball2.toMap())
        )
        val batLines = CricketScoringEngine.extractBattingLines(innings, playersById, "p1", "p2")
        val bowlLines = CricketScoringEngine.extractBowlingLines(innings, playersById, 6)
        val intel = MatchIntelligenceEngine.analyze(match, innings, playersById)

        var lastScoredRun = -1
        var lastExtra: ExtraType? = null
        var wicketOpened = false
        var undoTapped = false
        var penaltyTapped = false

        composeTestRule.setContent {
            var showTools by remember { mutableStateOf(false) }
            CreasePulseTheme(themeMode = AppThemeMode.LIGHT) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    CompactClassicScoreHeader(
                        match = match,
                        battingTeamName = "India XI",
                        intelligence = intel,
                        onTapWinProbPill = {}
                    )
                    CreasePlayersCard(
                        match = match,
                        strikerPlayer = virat,
                        nonStrikerPlayer = rohit,
                        bowlerPlayer = bumrah,
                        strikerLine = batLines.firstOrNull { it.playerId == "p1" },
                        nonStrikerLine = batLines.firstOrNull { it.playerId == "p2" },
                        bowlerLine = bowlLines.firstOrNull { it.playerId == "b1" },
                        isAuthorizedScorer = true,
                        isBeginnerMode = true,
                        singleBatterSoloMode = false,
                        onSwapStrike = {},
                        onPickBatter = {},
                        onPickBowler = {},
                        onOpenManageNames = {},
                        onRenameSinglePlayer = {},
                        thisOverBalls = listOf(ball1, ball2),
                        showThisOverStrip = true,
                        ballPillContent = { b -> androidx.compose.material3.Text("${b.runsOffBat}") }
                    )
                    ClassicBallScoringPad(
                        isCommitting = false,
                        isBeginnerMode = true,
                        singleBatterSoloMode = false,
                        lastRecordedBall = ball2,
                        onScoreRun = { lastScoredRun = it },
                        onOpenExtra = { lastExtra = it },
                        onOpenWicket = { wicketOpened = true },
                        onSwapStrike = {},
                        onPickBowler = {},
                        onEndInnings = {},
                        onOpenMoreTools = { showTools = true },
                        onUndo = { undoTapped = true }
                    )
                }
                if (showTools) {
                    MatchToolsSheetDialog(
                        isAuthorizedScorer = true,
                        isLive = true,
                        isCommitting = false,
                        isBeginnerMode = true,
                        themeMode = AppThemeMode.LIGHT,
                        soundCuesEnabled = true,
                        hapticsEnabled = true,
                        minimalMotionEnabled = false,
                        captureShotWheel = false,
                        declaredOneRunWallEnabled = false,
                        dlsApplied = false,
                        onDismiss = { showTools = false },
                        onScorePenaltyFive = { penaltyTapped = true },
                        onScoreDeclaredWallRun = {},
                        onToggleShotWheel = {},
                        onToggleBeginnerMode = {},
                        onCycleThemeMode = {},
                        onToggleSound = {},
                        onToggleHaptics = {},
                        onToggleMinimalMotion = {},
                        onStartGuidedTour = {},
                        onOpenBeginnerGuide = {},
                        onOpenRuleBook = {},
                        onOpenDlsCalculator = {},
                        onOpenShareScorecard = {},
                        onOpenOfflineQr = {},
                        onOpenManageNames = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Verify Compact Classic Score Header
        composeTestRule.onNodeWithTag("classic_score_header").assertExists()
        composeTestRule.onNodeWithTag("classic_score_runs_wickets").assertTextEquals("10/0")
        composeTestRule.onNodeWithTag("classic_free_hit_pill").assertExists()
        composeTestRule.onNodeWithTag("classic_win_prob_pill").assertExists()

        // 2. Verify familiar tabular Batter & Bowler headers and This Over strip
        composeTestRule.onNodeWithTag("crease_batter_table_header").assertExists()
        composeTestRule.onNodeWithTag("crease_bowler_table_header").assertExists()
        composeTestRule.onNodeWithTag("crease_this_over_strip").assertExists()
        composeTestRule.onNodeWithTag("crease_striker_row")
            .assert(SemanticsMatcher.expectValue(IsOnStrikeKey, true))
            .assertTextContains("Virat *", substring = true)

        // 3. Verify 1-tap classic scoring keypad (Runs, Leg Bye, Wicket, Undo, More Tools)
        composeTestRule.onNodeWithTag("ball_4").performScrollTo().performClick()
        assertEquals(4, lastScoredRun)

        composeTestRule.onNodeWithTag("ball_leg_bye").performScrollTo().performClick()
        assertEquals(ExtraType.LEG_BYE, lastExtra)

        composeTestRule.onNodeWithTag("ball_wicket").performScrollTo().performClick()
        assertTrue(wicketOpened)

        composeTestRule.onNodeWithTag("prominent_undo_button").performScrollTo().performClick()
        assertTrue(undoTapped)

        // 4. Open More Tools dialog and trigger +5 Penalty Runs
        composeTestRule.onNodeWithTag("scoring_more_actions_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("match_tools_dialog").assertExists()
        composeTestRule.onNodeWithTag("ball_penalty_5").performClick()
        assertTrue(penaltyTapped)
    }
}




