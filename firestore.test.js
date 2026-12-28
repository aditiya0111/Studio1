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

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Creator Alice",
    email: "alice@example.com",
    dailyLimit: 5,
    usedToday: 0,
    totalAnalyses: 0,
    lastQuotaDate: "2026-12-28",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validAnalysisPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    productName: "Serum Vitamin C Glow",
    category: "Skincare",
    visualScore: 86,
    lightingScore: 84,
    compositionScore: 88,
    trustScore: 85,
    ctrPotential: "4.4% - 5.8%",
    visualSummary: "Pencahayaan produk tajam dengan fokus botol utama yang jelas.",
    visualHighlights: ["Sorotan cahaya rim tegas", "Tambahkan prop tekstur tetesan"],
    targetAudience: "Wanita 18-34 tahun pencari skincare pencerah wajah",
    hooks: [
      "Stop scroll! Ini rahasia kulit cerah tanpa ribet.",
      "Baru tahu ternyata serum ini bikin foto kelihatan mahal.",
    ],
    problemStatement: "Kulit kusam bikin kurang percaya diri saat tampil di kamera.",
    solutionStatement: "Formula pencerah ringan dengan tampilan botol premium yang meyakinkan.",
    ctrHeadline: "Kulit Kusam? Cek Hasil Serum Ini!",
    ctaButtonText: "Cek Keranjang Kuning",
    voiceoverScript: "Stop scroll! Kalau kulitmu sering kusam, coba lihat serum ini sekarang.",
    demoCaptions: [
      "Stop scroll sekarang!",
      "Kulit kusam bikin nggak pede?",
      "Ini solusi praktis buat harian.",
      "Skor visual 86/100!",
      "Cek keranjang kuning sekarang.",
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write profiles or analyses", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("analyses").get()
  );
});

test("User can create own quota profile and consume quota sequentially", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.set(validUserPayload(ALICE_UID)));

  // Reject listing all users
  await assertFails(aliceDb.collection("users").get());

  // Increment quota for same day
  await assertSucceeds(
    userRef.update({
      usedToday: 1,
      totalAnalyses: 1,
      lastQuotaDate: "2026-12-28",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject raising dailyLimit
  await assertFails(
    userRef.update({
      dailyLimit: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject resetting usedToday mid-day
  await assertFails(
    userRef.update({
      usedToday: 0,
      totalAnalyses: 2,
      lastQuotaDate: "2026-12-28",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Allow resetting usedToday on strictly newer date
  await assertSucceeds(
    userRef.update({
      usedToday: 1,
      totalAnalyses: 2,
      lastQuotaDate: "2026-12-29",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject client deleting quota doc
  await assertFails(userRef.delete());
});

test("Cross-user isolation blocks reading or modifying another user's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("analyses")
      .doc("an_1")
      .set(validAnalysisPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("analyses").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("analyses")
      .doc("an_1")
      .delete()
  );
});

test("Owner can create, list, update mp3Filename, and delete own analyses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const analysesRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("analyses");

  // Empty list query succeeds
  await assertSucceeds(analysesRef.get());

  // Valid create succeeds (no @DocumentId `id` field)
  const docRef = analysesRef.doc("analysis_01");
  await assertSucceeds(docRef.set(validAnalysisPayload(ALICE_UID)));

  // Reject unexpected `id` field in payload
  await assertFails(
    analysesRef
      .doc("analysis_bad_id")
      .set(validAnalysisPayload(ALICE_UID, { id: "analysis_bad_id" }))
  );

  // Reject future timestamp
  await assertFails(
    analysesRef
      .doc("analysis_future")
      .set(
        validAnalysisPayload(ALICE_UID, {
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Partial update of mp3Filename succeeds
  await assertSucceeds(
    docRef.update({
      mp3Filename: "hooklens_serum.mp3",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertSucceeds(docRef.delete());
});

test("App version config is readable by signed-in users only and immutable from clients", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("app_config").doc("version").set({
      latestVersionCode: 2,
      minSupportedVersionCode: 1,
      latestVersionName: "1.1.0",
      releaseNotes: "Peningkatan analisa CTR dan stabilitas MP3.",
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("app_config").doc("version").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("app_config").doc("version").get());
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(
    aliceDb.collection("app_config").doc("version").update({ latestVersionCode: 99 })
  );
  await assertFails(aliceDb.collection("app_config").doc("version").delete());
});
