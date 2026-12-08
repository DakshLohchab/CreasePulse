const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_teammate_2";
const EVE_UID = "eve_stranger_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp() {
  return new Date(Date.now() - 2000);
}

function validLeaguePayload(ownerId, overrides = {}) {
  return {
    ownerId,
    name: "Sunday Turf Premier",
    season: "2026",
    joinCode: "TRP482",
    formatPreset: "t20",
    oversPerInnings: 20,
    ballsPerOver: 6,
    playersPerSide: 11,
    lastManBatting: false,
    wideRuns: 1,
    noBallRuns: 1,
    rebowlExtras: true,
    memberUids: [ownerId],
    scorerUids: [ownerId],
    activeScorerUid: ownerId,
    activeScorerName: "Alice",
    teamIds: [],
    playerIds: [],
    matchIds: [],
    createdAt: pastTimestamp(),
    updatedAt: pastTimestamp(),
    ...overrides,
  };
}

function validMatchPayload(leagueId, ownerId, members, overrides = {}) {
  return {
    leagueId,
    ownerId,
    memberUids: members,
    teamAId: "team_a",
    teamBId: "team_b",
    teamAName: "Metro Strikers",
    teamBName: "Harbor Kings",
    teamAShort: "MST",
    teamBShort: "HBK",
    status: "live",
    oversPerInnings: 20,
    ballsPerOver: 6,
    playersPerSide: 11,
    lastManBatting: false,
    wideRuns: 1,
    noBallRuns: 1,
    rebowlExtras: true,
    tossWinnerTeamId: "team_a",
    tossDecision: "bat",
    currentInnings: 1,
    battingTeamId: "team_a",
    bowlingTeamId: "team_b",
    strikerId: "p1",
    nonStrikerId: "p2",
    bowlerId: "p3",
    isFreeHit: false,
    targetRuns: 0,
    innings1Runs: 0,
    innings1Wickets: 0,
    innings1LegalBalls: 0,
    innings1TeamId: "team_a",
    innings2Runs: 0,
    innings2Wickets: 0,
    innings2LegalBalls: 0,
    innings2TeamId: "team_b",
    partnershipRuns: 0,
    partnershipBalls: 0,
    winnerTeamId: "",
    resultText: "",
    mvpPlayerId: "",
    mvpPlayerName: "",
    activeScorerUid: ownerId,
    activeScorerName: "Alice",
    createdAt: pastTimestamp(),
    updatedAt: pastTimestamp(),
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or list leagues", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("leagues").get());
  await assertFails(unauthDb.collection("leagues").doc("lg_1").get());
});

test("User profile is strictly isolated per UID", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hijacked",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

test("Owner can create league, join code, scorer key, and query own leagues", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("leagues").doc("lg_1").set(validLeaguePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("leagueCodes").doc("TRP482").set({
      leagueId: "lg_1",
      ownerId: ALICE_UID,
      leagueName: "Sunday Turf Premier",
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("leagueScorerKeys").doc("lg_1_4829").set({
      leagueId: "lg_1",
      ownerId: ALICE_UID,
      createdAt: pastTimestamp(),
    })
  );

  // Scoped query works
  await assertSucceeds(
    aliceDb.collection("leagues").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unscoped query fails (rules are not filters)
  await assertFails(aliceDb.collection("leagues").get());
});

test("Stranger cannot read league without joining or list leagueCodes/leagueScorerKeys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("leagues").doc("lg_1").set(validLeaguePayload(ALICE_UID));
  await aliceDb.collection("leagueScorerKeys").doc("lg_1_4829").set({
    leagueId: "lg_1",
    ownerId: ALICE_UID,
    createdAt: pastTimestamp(),
  });

  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("leagues").doc("lg_1").get());
  await assertFails(eveDb.collection("leagueCodes").get());
  await assertFails(eveDb.collection("leagueScorerKeys").doc("lg_1_4829").get());
  await assertFails(eveDb.collection("leagueScorerKeys").get());
});

test("Shadow update with ghost field is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("leagues").doc("lg_1").set(validLeaguePayload(ALICE_UID));

  await assertFails(
    aliceDb.collection("leagues").doc("lg_1").update({
      name: "Updated League",
      isVerifiedAdmin: true,
      updatedAt: pastTimestamp(),
    })
  );
});

test("Teammate joins via code, fails scoring without PIN, and rescues scoring with valid 4-digit PIN", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("leagues").doc("lg_1").set(validLeaguePayload(ALICE_UID));
  await aliceDb.collection("leagueCodes").doc("TRP482").set({
    leagueId: "lg_1",
    ownerId: ALICE_UID,
    leagueName: "Sunday Turf Premier",
    createdAt: pastTimestamp(),
  });
  await aliceDb.collection("leagueScorerKeys").doc("lg_1_4829").set({
    leagueId: "lg_1",
    ownerId: ALICE_UID,
    createdAt: pastTimestamp(),
  });
  await aliceDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").set(
    validMatchPayload("lg_1", ALICE_UID, [ALICE_UID])
  );

  // Bob looks up code and joins as member
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("leagueCodes").doc("TRP482").get());
  await assertSucceeds(
    bobDb.collection("leagues").doc("lg_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTimestamp(),
    })
  );

  // Bob can sync himself to match memberUids & read match
  await assertSucceeds(
    bobDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").get()
  );

  // Bob CANNOT score match yet (not in scorerUids)
  await assertFails(
    bobDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").update({
      innings1Runs: 6,
      updatedAt: pastTimestamp(),
    })
  );

  // Bob CANNOT take over with wrong PIN
  await assertFails(
    bobDb.collection("leagues").doc("lg_1").update({
      scorerUids: [ALICE_UID, BOB_UID],
      activeScorerUid: BOB_UID,
      activeScorerName: "Bob",
      handoffPin: "0000",
      updatedAt: pastTimestamp(),
    })
  );

  // Bob CAN take over with correct 4-digit PIN (battery-loss rescue!)
  await assertSucceeds(
    bobDb.collection("leagues").doc("lg_1").update({
      scorerUids: [ALICE_UID, BOB_UID],
      activeScorerUid: BOB_UID,
      activeScorerName: "Bob",
      handoffPin: "4829",
      updatedAt: pastTimestamp(),
    })
  );

  // Now Bob CAN score the match!
  await assertSucceeds(
    bobDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").update({
      innings1Runs: 6,
      activeScorerUid: BOB_UID,
      activeScorerName: "Bob",
      updatedAt: pastTimestamp(),
    })
  );
});

test("Completed match cannot be modified by scorer (terminal state lock)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("leagues").doc("lg_1").set(validLeaguePayload(ALICE_UID));
  await aliceDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").set(
    validMatchPayload("lg_1", ALICE_UID, [ALICE_UID], { status: "completed", winnerTeamId: "team_a", resultText: "Metro Strikers won by 12 runs" })
  );

  await assertFails(
    aliceDb.collection("leagues").doc("lg_1").collection("matches").doc("m_1").update({
      innings1Runs: 999,
      updatedAt: pastTimestamp(),
    })
  );
});
