package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.FormatPreset
import com.example.data.model.PlayerRole
import com.example.domain.DeliveryInput
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class CricketRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun createLeagueAndObserve_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val repo = CricketRepository(firestore, auth)

        val leagueId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createLeague(
                name = "Metro Turf League",
                season = "2026",
                preset = FormatPreset.T20,
                oversPerInnings = 20,
                playersPerSide = 11,
                lastManBatting = false,
                wideRuns = 1,
                noBallRuns = 1,
                rebowlExtras = true,
                scorerPin = "4829",
                creatorName = "Alice"
            ).getOrThrow()
        }

        val leagues = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeLeagues(aliceUid).first { list -> list.any { it.id == leagueId } }
        }
        val league = leagues.first { it.id == leagueId }
        assertEquals("Metro Turf League", league.name)

        val pin = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeOwnerScorerPin(aliceUid, leagueId).first { it != null }
        }
        assertEquals("4829", pin)
    }

    @Test
    fun joinLeagueAndTakeOverScoringWithPin_batteryLossRescue_succeedsAndCommitsBall() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val repo = CricketRepository(firestore, auth)

        val leagueId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createLeague(
                name = "Night Box Cup",
                season = "2026",
                preset = FormatPreset.BOX6,
                oversPerInnings = 6,
                playersPerSide = 6,
                lastManBatting = true,
                wideRuns = 1,
                noBallRuns = 1,
                rebowlExtras = true,
                scorerPin = "7391",
                creatorName = "Alice"
            ).getOrThrow()
        }
        val league = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeLeague(leagueId).first { it != null && it.joinCode.isNotBlank() }
        }!!

        val teamAId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.addTeam(league, "Thunderbolts", "THN", "#10E88A").getOrThrow()
        }
        val teamBId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.addTeam(league, "Strikers", "STR", "#38BDF8").getOrThrow()
        }

        val refreshedLeague = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeLeague(leagueId).first { it != null && it.teamIds.size == 2 }
        }!!
        val p1 = withTimeout(DEFAULT_TIMEOUT_MS) { repo.addPlayer(refreshedLeague, teamAId, "Virat", PlayerRole.BATTER).getOrThrow() }
        val p2 = withTimeout(DEFAULT_TIMEOUT_MS) { repo.addPlayer(refreshedLeague, teamAId, "Rohit", PlayerRole.BATTER).getOrThrow() }
        val p3 = withTimeout(DEFAULT_TIMEOUT_MS) { repo.addPlayer(refreshedLeague, teamBId, "Bumrah", PlayerRole.BOWLER).getOrThrow() }

        val teams = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeTeams(leagueId, aliceUid).first { it.size == 2 }
        }
        val teamA = teams.first { it.id == teamAId }
        val teamB = teams.first { it.id == teamBId }

        val latestLeague = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeLeague(leagueId).first { it != null && it.playerIds.size == 3 }
        }!!
        val matchId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createAndStartMatch(
                league = latestLeague,
                teamA = teamA,
                teamB = teamB,
                tossWinnerTeamId = teamAId,
                tossDecision = "bat",
                strikerId = p1,
                nonStrikerId = p2,
                bowlerId = p3,
                scorerName = "Alice"
            ).getOrThrow()
        }

        // Bob joins via code (simulating Alice's phone dying mid-match)
        val bobUid = signInTestUser("bob_${UUID.randomUUID()}@test.com")
        val joinedLeagueId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.joinLeagueByCode(league.joinCode).getOrThrow()
        }
        assertEquals(leagueId, joinedLeagueId)

        // Wrong PIN must be rejected
        val wrongPinResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.takeOverScoringWithPin(leagueId, "0000", "Bob", matchId)
        }
        assertTrue(wrongPinResult.isFailure)

        // Correct PIN transfers scoring control to Bob
        val rescueResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.takeOverScoringWithPin(leagueId, "7391", "Bob", matchId)
        }
        assertTrue(rescueResult.isSuccess)

        // Bob reads live match, innings, and players and scores a 6!
        val bobLeague = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeLeague(leagueId).first { it != null && bobUid in it.scorerUids }
        }!!
        val bobMatch = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeMatch(leagueId, matchId).first { it != null && it.activeScorerUid == bobUid }
        }!!
        val bobInnings = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeInnings(leagueId, matchId, 1).first { it != null && it.createdAt != null }
        }!!
        val bobPlayers = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePlayers(leagueId, bobUid).first { it.size == 3 }
        }.associateBy { it.id }
        val bobTeams = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeTeams(leagueId, bobUid).first { it.size == 2 }
        }.associateBy { it.id }

        val commitResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.commitDelivery(
                league = bobLeague,
                match = bobMatch,
                innings = bobInnings,
                innings1 = bobInnings,
                playersById = bobPlayers,
                teamsById = bobTeams,
                input = DeliveryInput(runsOffBat = 6, shotZone = 4),
                scorerName = "Bob"
            )
        }
        assertTrue(commitResult.isSuccess)
        val updatedPlayers = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePlayers(leagueId, bobUid).first { list -> list.first { it.id == p1 }.runs == 6L }
        }
        assertEquals(1L, updatedPlayers.first { it.id == p1 }.sixes)
    }

    @Test
    fun observeLeagues_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = CricketRepository(firestore, auth)

        var caught: Exception? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeLeagues("unauth_uid").first()
            }
        } catch (e: Exception) {
            caught = e
        }
        assertNotNull(caught)
        val fsException = caught?.unwrapFirestoreException()
        assertNotNull("Expected nested FirebaseFirestoreException, got $caught", fsException)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsException!!.code)
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 5000L
    }
}
