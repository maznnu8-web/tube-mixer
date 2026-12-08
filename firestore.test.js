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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProgress(uid, now) {
  return {
    userId: uid,
    coins: 0,
    stars: 0,
    unlockedLevel: 1,
    levelsCompletedCount: 0,
    noUndoWins: 0,
    dailyChallengesCompleted: 0,
    lastDailyDate: "",
    soundEnabled: true,
    musicEnabled: true,
    vibrateEnabled: true,
    theme: "Classic Lab",
    tubeSkin: "glass",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: cannot read or write user progress or level records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProgress(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("levelRecords").get());
});

test("Authenticated owner: valid create, settings update, and progress update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProgress(ALICE_UID, created))
  );

  // Settings update action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      theme: "Neon Cyber",
      tubeSkin: "neon",
      soundEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Gameplay progress update action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 100,
      stars: 3,
      unlockedLevel: 2,
      levelsCompletedCount: 1,
      noUndoWins: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & invalid theme
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      theme: "Invalid Theme",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Authenticated owner: levelRecords create, update, and list query succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("levelRecords").doc("1").set({
      levelNumber: 1,
      stars: 2,
      bestMoves: 12,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("levelRecords").doc("1").update({
      stars: 3,
      bestMoves: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("levelRecords").get()
  );

  // Reject immutable levelNumber mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("levelRecords").doc("1").update({
      levelNumber: 2,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Authenticated user: cannot read or write another user's progress or level records", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserProgress(ALICE_UID, created));
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("levelRecords").doc("1").set({
      levelNumber: 1,
      stars: 3,
      bestMoves: 6,
      createdAt: created,
      updatedAt: created,
    });
  });

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 9999, updatedAt: new Date() }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("levelRecords").get());
  await assertFails(bobDb.collection("users").get());
});
