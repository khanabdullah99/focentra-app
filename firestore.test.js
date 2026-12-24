const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CAROL_UID = "carol_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

function makeRoomPayload(overrides = {}) {
  const created = nowPast(10000);
  return {
    name: "JEE Physics Deep Work",
    category: "JEE Preparation",
    subject: "Physics",
    examTag: "JEE",
    hostUid: ALICE_UID,
    hostNickname: "Aarav",
    durationMinutes: 50,
    privateRoom: false,
    featured: false,
    status: "OPEN",
    memberUids: [ALICE_UID],
    bannedUids: [],
    participants: {
      [ALICE_UID]: {
        nickname: "Aarav",
        status: "STUDYING",
        subject: "Physics",
        avatarColorIndex: 0,
        joinedAtMillis: Date.now() - 5000,
        lastSeenMillis: Date.now() - 1000,
      },
    },
    participantCount: 1,
    timerDurationSeconds: 3000,
    timerEndsAtMillis: 0,
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

function makeLeaderboardPayload(uid, overrides = {}) {
  const ts = nowPast(5000);
  return {
    userId: uid,
    nickname: "Aarav",
    avatarColorIndex: 1,
    friendCode: "ABC123",
    dailyMinutes: 90,
    weeklyMinutes: 420,
    monthlyMinutes: 1200,
    dailyKey: "2026-12-22",
    weekKey: "2026-W52",
    monthKey: "2026-12",
    streakDays: 5,
    goalsCompleted: 3,
    totalFocusHours: 20,
    score: 1200 + 5 * 30 + 3 * 50,
    topSubject: "Physics",
    subjectMinutes: { Physics: 600, Mathematics: 600 },
    badges: ["first_session", "ten_hours"],
    status: "STUDYING",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write Study Arena collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("arena_rooms").where("privateRoom", "==", false).get());
  await assertFails(db.collection("arena_leaderboard").get());
  await assertFails(db.collection("arena_rooms").doc("room_1").set(makeRoomPayload()));
});

test("Public room creation, aligned query, join, preset reaction, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("arena_rooms").doc("room_pub").set(makeRoomPayload()));
  // Reject ghost field / id field / featured spoofing
  await assertFails(
    aliceDb.collection("arena_rooms").doc("room_spoof").set(makeRoomPayload({ featured: true }))
  );
  await assertFails(
    aliceDb.collection("arena_rooms").doc("room_id").set({ id: "room_id", ...makeRoomPayload() })
  );

  // Aligned list query succeeds; unfiltered list fails
  await assertSucceeds(bobDb.collection("arena_rooms").where("privateRoom", "==", false).get());
  await assertFails(bobDb.collection("arena_rooms").get());

  // Bob joins public room updating only his own participant key
  await assertSucceeds(
    bobDb.collection("arena_rooms").doc("room_pub").update({
      memberUids: [ALICE_UID, BOB_UID],
      participants: {
        [ALICE_UID]: makeRoomPayload().participants[ALICE_UID],
        [BOB_UID]: {
          nickname: "Diya",
          status: "STUDYING",
          subject: "Physics",
          avatarColorIndex: 2,
          joinedAtMillis: Date.now() - 2000,
          lastSeenMillis: Date.now() - 1000,
        },
      },
      participantCount: 2,
      updatedAt: nowPast(500),
    })
  );

  // Preset reaction allowed; invalid free-text reaction blocked
  await assertSucceeds(
    bobDb.collection("arena_rooms").doc("room_pub").collection("reactions").doc("rx_1").set({
      roomId: "room_pub",
      senderUid: BOB_UID,
      senderNickname: "Diya",
      reactionKey: "FOCUS_FIRE",
      privateRoom: false,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: nowPast(500),
    })
  );
  await assertFails(
    bobDb.collection("arena_rooms").doc("room_pub").collection("reactions").doc("rx_bad").set({
      roomId: "room_pub",
      senderUid: BOB_UID,
      senderNickname: "Diya",
      reactionKey: "DM_ME_NOW",
      privateRoom: false,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: nowPast(500),
    })
  );
});

test("Private rooms block non-members and invite codes cannot be listed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("arena_rooms").doc("room_priv").set(makeRoomPayload({ privateRoom: true }))
  );
  await assertSucceeds(
    aliceDb.collection("arena_invite_codes").doc("XYZ789").set({
      roomId: "room_priv",
      roomName: "JEE Physics Deep Work",
      category: "JEE Preparation",
      subject: "Physics",
      examTag: "JEE",
      durationMinutes: 50,
      hostUid: ALICE_UID,
      active: true,
      createdAt: nowPast(5000),
    })
  );

  // Carol cannot list invite codes or read private room directly
  await assertFails(carolDb.collection("arena_invite_codes").get());
  await assertFails(carolDb.collection("arena_rooms").doc("room_priv").get());

  // Bob looks up exact code and joins atomically with batch proof
  await assertSucceeds(bobDb.collection("arena_invite_codes").doc("XYZ789").get());
  const batch = bobDb.batch();
  batch.set(bobDb.collection("arena_room_access").doc(`room_priv__${BOB_UID}`), {
    roomId: "room_priv",
    userId: BOB_UID,
    inviteCode: "XYZ789",
    createdAt: nowPast(500),
  });
  batch.update(bobDb.collection("arena_rooms").doc("room_priv"), {
    memberUids: [ALICE_UID, BOB_UID],
    participants: {
      [ALICE_UID]: makeRoomPayload().participants[ALICE_UID],
      [BOB_UID]: {
        nickname: "Diya",
        status: "STUDYING",
        subject: "Physics",
        avatarColorIndex: 2,
        joinedAtMillis: Date.now() - 2000,
        lastSeenMillis: Date.now() - 1000,
      },
    },
    participantCount: 2,
    updatedAt: nowPast(500),
  });
  await assertSucceeds(batch.commit());
});

test("Verified session deduplication and leaderboard score ceiling prevent manipulation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const sessDoc = aliceDb.collection("users").doc(ALICE_UID).collection("verified_sessions").doc("sess_hash_1234");
  await assertSucceeds(
    sessDoc.set({
      userId: ALICE_UID,
      sessionHash: "sess_hash_1234",
      subject: "Physics",
      dayKey: "2026-12-22",
      durationMinutes: 50,
      completed: true,
      createdAt: nowPast(1000),
    })
  );
  // Duplicate update/overwrite forbidden
  await assertFails(sessDoc.update({ durationMinutes: 200 }));
  await assertFails(sessDoc.delete());

  // Valid leaderboard entry succeeds; inflated score & cross-user write fail
  await assertSucceeds(aliceDb.collection("arena_leaderboard").doc(ALICE_UID).set(makeLeaderboardPayload(ALICE_UID)));
  await assertFails(
    aliceDb.collection("arena_leaderboard").doc(ALICE_UID).update({ score: 999999, updatedAt: nowPast(500) })
  );
  await assertFails(
    aliceDb.collection("arena_leaderboard").doc(ALICE_UID).set(makeLeaderboardPayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );
  await assertFails(bobDb.collection("arena_leaderboard").doc(ALICE_UID).update({ nickname: "Hacked" }));
});

test("Safety reports stay private to reporter and prevent self-reporting", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("arena_reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reportedUid: BOB_UID,
      roomId: "room_pub",
      reason: "SPAM_REACTIONS",
      note: "Repeated reaction spam",
      status: "SUBMITTED",
      createdAt: nowPast(1000),
    })
  );
  await assertFails(
    aliceDb.collection("arena_reports").doc("rep_self").set({
      reporterUid: ALICE_UID,
      reportedUid: ALICE_UID,
      reason: "OTHER",
      status: "SUBMITTED",
      createdAt: nowPast(1000),
    })
  );
  await assertFails(bobDb.collection("arena_reports").doc("rep_1").get());
  await assertSucceeds(aliceDb.collection("arena_reports").where("reporterUid", "==", ALICE_UID).get());
});
