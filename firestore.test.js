const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_pilot_1";
const BOB_UID = "bob_pilot_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write players, runs, or leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("players").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("players").doc(ALICE_UID).collection("runs").get());
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(
    unauthDb.collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      bestScore: 0,
      bestWave: 1,
      totalRuns: 0,
      stardustBalance: 0,
      selectedSkinId: "spark",
      unlockedSkins: ["spark"],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated player can create and update own profile, unlock skins, and cannot spoof or bypass rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Пилот Альфа",
      bestScore: 0,
      bestWave: 1,
      totalRuns: 0,
      stardustBalance: 100,
      selectedSkinId: "spark",
      unlockedSkins: ["spark"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Record run stats partial update
  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).update({
      bestScore: 4200,
      bestWave: 4,
      totalRuns: 1,
      stardustBalance: 250,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unlock & equip skin partial update
  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).update({
      stardustBalance: 100,
      unlockedSkins: ["spark", "phoenix"],
      selectedSkinId: "phoenix",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot equip an unlocked skin not in unlockedSkins
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      selectedSkinId: "singularity",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Cannot mutate createdAt or add ghost field
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      selectedSkinId: "spark",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cannot write future timestamp
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation on players profile and runs subcollection", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const now = new Date(Date.now() - 10000);
    await context.firestore().collection("players").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Боб",
      bestScore: 500,
      bestWave: 2,
      totalRuns: 1,
      stardustBalance: 50,
      selectedSkinId: "spark",
      unlockedSkins: ["spark"],
      createdAt: now,
      updatedAt: now,
    });
    await context.firestore().collection("players").doc(BOB_UID).collection("runs").doc("run_1").set({
      userId: BOB_UID,
      score: 500,
      wave: 2,
      maxCombo: 3,
      stardustEarned: 50,
      skinId: "spark",
      createdAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("players").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("players").doc(BOB_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("players").doc(BOB_UID).collection("runs").get());
  await assertFails(aliceDb.collection("players").doc(BOB_UID).collection("runs").doc("run_1").get());
});

test("Runs subcollection allows owner create and list, forbids updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("players").doc(ALICE_UID).collection("runs").doc("run_abc").set({
      userId: ALICE_UID,
      score: 1800,
      wave: 3,
      maxCombo: 5,
      stardustEarned: 90,
      skinId: "spark",
      createdAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("players").doc(ALICE_UID).collection("runs").get());
  await assertFails(
    aliceDb.collection("players").doc(ALICE_UID).collection("runs").doc("run_abc").update({
      score: 999999,
    })
  );
});

test("Leaderboard enforces ownership on writes and publicVisible filter on list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      pilotName: "Алиса",
      bestScore: 3200,
      bestWave: 4,
      skinId: "spark",
      publicVisible: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(bobDb.collection("leaderboard").where("publicVisible", "==", true).get());

  // Unfiltered leaderboard query fails
  await assertFails(bobDb.collection("leaderboard").get());

  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      bestScore: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can update her own leaderboard entry
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      pilotName: "Алиса Про",
      bestScore: 5400,
      bestWave: 6,
      skinId: "cryo",
      publicVisible: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
