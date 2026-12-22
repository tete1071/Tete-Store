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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write user settings or subcollections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      driverName: "Hacker",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(db.collection("users").doc(ALICE_UID).collection("fuel_logs").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("custom_channels").get());
});

test("Owner can create and update user settings; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hakan",
      fuelType: "GASOLINE",
      consumptionPer100Km: 7.2,
      pricePerUnit: 46.5,
      voiceAlertsEnabled: true,
      wittyVoiceEnabled: true,
      mapTileStyle: "DARK",
      mapFollowHeading: true,
      odometerKm: 125000,
      themePreset: "NEON_CYBER",
      equalizerPreset: "NORMAL",
      autoResumeRadio: true,
      breakReminderMinutes: 120,
      autoWallpaperStyle: "CARBON_CYAN",
      carBrandBadge: "MAZDA",
      carModelLabel: "2011 Mazda 3",
      licensePlate: "06 DZH 788",
      cinemaNightMode: false,
      ambientEdgeGlowEnabled: true,
      githubUpdateRepo: "tete1071/Tete-Store",
      driverName: "Hakan",
      speedLimitAlertEnabled: true,
      speedLimitKmh: 90,
      favoriteTvIds: ["trt_1"],
      favoriteRadioIds: ["trt_fm"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      driverName: "Kaptan Hakan",
      wittyVoiceEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      driverName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      driverName: "Stolen",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Subcollections fuel_logs, reminders, custom_channels enforce owner and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fuel_logs").doc("fuel_1").set({
      timestampMillis: Date.now() - 5000,
      fuelType: "GASOLINE",
      litersOrKwh: 42.5,
      totalCost: 1975.0,
      odometerKm: 125400,
      stationName: "Opet",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      title: "Yağ Bakımı",
      category: "Bakım",
      dueDateMillis: Date.now() + 86400000,
      dueOdometerKm: 130000,
      notes: "",
      completed: false,
      createdAtMillis: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_channels").doc("tv_custom_1").set({
      kind: "TV",
      name: "Özel Kanal",
      category: "Genel",
      streamUrl: "https://example.com/live.m3u8",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries succeed for owner, fail for another user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fuel_logs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("custom_channels").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fuel_logs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("custom_channels").get());

  // Invalid fuel log (negative liters) fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fuel_logs").doc("fuel_bad").set({
      timestampMillis: Date.now(),
      fuelType: "GASOLINE",
      litersOrKwh: -5,
      totalCost: 100,
      stationName: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});
