const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function validUserPayload(userId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    userId,
    displayName: "आरव",
    avatarId: "parrot",
    totalXp: 120,
    streakDays: 3,
    lastPracticeDay: "2026-12-28",
    soundEnabled: true,
    speechRate: 0.9,
    dailyGoalXp: 30,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validLessonPayload(lessonId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    lessonId,
    bestScorePercent: 80,
    stars: 2,
    passed: true,
    attempts: 1,
    completedOnce: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validMistakePayload(questionId, lessonId = "greetings", overrides = {}) {
  const ts = pastDate(5000);
  return {
    questionId,
    lessonId,
    missCount: 1,
    lastUserAnswer: "good night",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write any TalkVibe data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("lessonProgress").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("mistakes").get()
  );
});

test("Owner can create, read, partially update, and delete profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validUserPayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(
    ref.update({
      totalXp: 150,
      streakDays: 4,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid avatarId
  await assertFails(
    ref.update({
      avatarId: "hacked_avatar",
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    ref.update({
      totalXp: 160,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject collection listing on /users
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("lessonProgress")
      .doc("greetings")
      .set(validLessonPayload("greetings"));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("mistakes")
      .doc("q_greet_1")
      .set(validMistakePayload("q_greet_1"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ totalXp: 9999, updatedAt: pastDate(500) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("lessonProgress").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("mistakes").get()
  );
});

test("Owner can CRUD lessonProgress and mistakes subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const lpCol = aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress");
  const mCol = aliceDb.collection("users").doc(ALICE_UID).collection("mistakes");

  // Empty list query succeeds without undefined property error
  await assertSucceeds(lpCol.get());
  await assertSucceeds(mCol.get());

  await assertSucceeds(lpCol.doc("greetings").set(validLessonPayload("greetings")));
  await assertSucceeds(
    lpCol.doc("greetings").update({
      bestScorePercent: 90,
      stars: 3,
      attempts: 2,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    lpCol.doc("greetings").update({
      bestScorePercent: 150,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(mCol.doc("q_greet_1").set(validMistakePayload("q_greet_1")));
  await assertSucceeds(
    mCol.doc("q_greet_1").update({
      missCount: 2,
      lastUserAnswer: "hello",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(mCol.doc("q_greet_1").delete());
});
