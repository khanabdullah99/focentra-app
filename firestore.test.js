const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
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

  const pubRoomData = makeRoomPayload();
  await assertSucceeds(aliceDb.collection("arena_rooms").doc("room_pub").set(pubRoomData));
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
        [ALICE_UID]: pubRoomData.participants[ALICE_UID],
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

  const privRoomData = makeRoomPayload({ privateRoom: true });
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("arena_rooms").doc("room_priv"), privRoomData);
  createBatch.set(aliceDb.collection("arena_invite_codes").doc("XYZ789"), {
    roomId: "room_priv",
    roomName: "JEE Physics Deep Work",
    category: "JEE Preparation",
    subject: "Physics",
    examTag: "JEE",
    durationMinutes: 50,
    hostUid: ALICE_UID,
    active: true,
    createdAt: nowPast(5000),
  });
  createBatch.set(aliceDb.collection("arena_room_access").doc(`room_priv__${ALICE_UID}`), {
    roomId: "room_priv",
    userId: ALICE_UID,
    inviteCode: "XYZ789",
    createdAt: nowPast(5000),
  });
  await assertSucceeds(createBatch.commit());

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
      [ALICE_UID]: privRoomData.participants[ALICE_UID],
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

test("Arena profiles enforce visibility, zero-PII schema, and read-only moderators", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast(5000);

  const profilePayload = {
    userId: ALICE_UID,
    username: "aarav_01",
    displayName: "Aarav",
    avatarId: "leaf_emerald",
    bio: "Studying physics.",
    friendCode: "ABC123",
    interests: ["Physics"],
    subjects: ["Physics"],
    pinnedBadges: [],
    visibility: "PRIVATE",
    shareStreak: true,
    shareActivity: true,
    shareInRankings: true,
    currentStreak: 3,
    highestStreak: 5,
    totalFocusMinutes: 180,
    completedSessions: 4,
    weeklyFocusMinutes: 120,
    goalsCompleted: 2,
    unlockedAchievementCount: 3,
    activeDaysCsv: "",
    friendCount: 0,
    accountStatus: "ACTIVE",
    joinedAtMillis: Date.now() - 10000,
    usernameChangedAtMillis: 0,
    rulesAcceptedAtMillis: Date.now() - 9000,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(aliceDb.collection("arena_profiles").doc(ALICE_UID).set(profilePayload));
  // Reject PII extra field
  await assertFails(aliceDb.collection("arena_profiles").doc(BOB_UID).set({ ...profilePayload, userId: BOB_UID, email: "a@b.com" }));
  // Private profile cannot be read by Bob
  await assertFails(bobDb.collection("arena_profiles").doc(ALICE_UID).get());
  // Clients cannot self-assign moderator role
  await assertFails(aliceDb.collection("arena_moderators").doc(ALICE_UID).set({ active: true }));
  // Usernames cannot be listed broadly
  await assertFails(bobDb.collection("arena_usernames").get());
});

test("Friend-only messaging requires accepted friendship and member-scoped queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = nowPast(3000);
  const pairId = [ALICE_UID, BOB_UID].sort().join("_");

  // Bob cannot open a conversation before friendship exists
  await assertFails(
    bobDb.collection("arena_conversations").doc(pairId).set({
      participantIds: [ALICE_UID, BOB_UID].sort(),
      participantNames: { [ALICE_UID]: "Aarav", [BOB_UID]: "Diya" },
      participantAvatars: { [ALICE_UID]: "leaf_emerald", [BOB_UID]: "owl_forest" },
      lastMessage: "",
      lastSenderUid: "",
      lastMessageAtMillis: 0,
      readByMillis: {},
      blockedBy: [],
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Pair members can check non-existent friendship/request/conversation docs before creation;
  // third parties (Carol) are always denied.
  await assertSucceeds(aliceDb.collection("arena_friendships").doc(pairId).get());
  await assertSucceeds(aliceDb.collection("arena_friend_requests").doc(pairId).get());
  await assertSucceeds(aliceDb.collection("arena_conversations").doc(pairId).get());
  await assertFails(carolDb.collection("arena_friendships").doc(pairId).get());
  await assertFails(carolDb.collection("arena_friend_requests").doc(pairId).get());
  await assertFails(carolDb.collection("arena_conversations").doc(pairId).get());

  // Alice sends request
  await assertSucceeds(
    aliceDb.collection("arena_friend_requests").doc(pairId).set({
      senderUid: ALICE_UID,
      senderName: "Aarav",
      senderUsername: "aarav_01",
      senderAvatarId: "leaf_emerald",
      senderCode: "ABC123",
      receiverUid: BOB_UID,
      receiverName: "Diya",
      receiverUsername: "diya_02",
      receiverAvatarId: "owl_forest",
      receiverCode: "DEF456",
      participantUids: [ALICE_UID, BOB_UID].sort(),
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob accepts request + creates friendship atomically
  const batch = bobDb.batch();
  batch.update(bobDb.collection("arena_friend_requests").doc(pairId), {
    status: "ACCEPTED",
    updatedAt: nowPast(500),
  });
  batch.set(bobDb.collection("arena_friendships").doc(pairId), {
    userIds: [ALICE_UID, BOB_UID].sort(),
    names: { [ALICE_UID]: "Aarav", [BOB_UID]: "Diya" },
    usernames: { [ALICE_UID]: "aarav_01", [BOB_UID]: "diya_02" },
    avatars: { [ALICE_UID]: "leaf_emerald", [BOB_UID]: "owl_forest" },
    codes: { [ALICE_UID]: "ABC123", [BOB_UID]: "DEF456" },
    status: "ACTIVE",
    createdAt: nowPast(500),
  });
  await assertSucceeds(batch.commit());

  // Now conversation creation & messaging succeed, while Carol is blocked
  await assertSucceeds(
    bobDb.collection("arena_conversations").doc(pairId).set({
      participantIds: [ALICE_UID, BOB_UID].sort(),
      participantNames: { [ALICE_UID]: "Aarav", [BOB_UID]: "Diya" },
      participantAvatars: { [ALICE_UID]: "leaf_emerald", [BOB_UID]: "owl_forest" },
      lastMessage: "",
      lastSenderUid: "",
      lastMessageAtMillis: 0,
      readByMillis: {},
      blockedBy: [],
      status: "ACTIVE",
      createdAt: nowPast(400),
      updatedAt: nowPast(400),
    })
  );
  await assertFails(carolDb.collection("arena_conversations").doc(pairId).get());
  await assertSucceeds(
    aliceDb.collection("arena_conversations").doc(pairId).collection("messages").doc("msg_1").set({
      conversationId: pairId,
      senderUid: ALICE_UID,
      senderName: "Aarav",
      text: "Ready to study?",
      messageType: "STARTER",
      memberUids: [ALICE_UID, BOB_UID].sort(),
      reactions: {},
      moderationStatus: "CLEAN",
      createdAt: nowPast(300),
    })
  );
  await assertFails(carolDb.collection("arena_conversations").doc(pairId).collection("messages").get());
  const carolScoped = await assertSucceeds(
    carolDb.collection("arena_conversations").doc(pairId).collection("messages").where("memberUids", "array-contains", CAROL_UID).get()
  );
  assert.equal(carolScoped.empty, true);
});

test("Notifications remain recipient-scoped and activity feed allows positive reactions only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = nowPast(1000);

  await assertSucceeds(
    aliceDb.collection("arena_notifications").doc("n_1").set({
      recipientUid: BOB_UID,
      senderUid: ALICE_UID,
      senderName: "Aarav",
      eventType: "FRIEND_REQUEST",
      title: "New friend request",
      body: "Aarav wants to connect.",
      relatedEntityId: "pair_1",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(carolDb.collection("arena_notifications").doc("n_1").get());
  await assertSucceeds(bobDb.collection("arena_notifications").doc("n_1").update({ read: true }));

  await assertSucceeds(
    aliceDb.collection("arena_activity").doc("act_1").set({
      actorUid: ALICE_UID,
      actorName: "Aarav",
      actorAvatarId: "leaf_emerald",
      activityType: "STREAK",
      summary: "Reached a 7-day streak!",
      visibility: "PUBLIC",
      audienceUids: [ALICE_UID],
      reactionCounts: {},
      reactedBy: {},
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("arena_activity").doc("act_1").update({
      reactionCounts: { FIRE: 1 },
      reactedBy: { [BOB_UID]: "FIRE" },
    })
  );
  await assertFails(
    bobDb.collection("arena_activity").doc("act_1").update({
      summary: "Hijacked summary",
    })
  );
});

