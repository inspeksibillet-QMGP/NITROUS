const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_k3_001";
const OWNER_EMAIL = "inspeksibillet@gmail.com";
const ADMIN_NIRWAN_1_UID = "admin_nirwan_001";
const ADMIN_NIRWAN_1_EMAIL = "nirwaniryansah@gmail.com";
const ADMIN_NIRWAN_2_UID = "admin_nirwan_002";
const ADMIN_NIRWAN_2_EMAIL = "nirwaniriyansyah015@gmail.com";
const ALICE_UID = "alice_k3_001";
const BOB_UID = "bob_k3_002";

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

function buildHazardPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    reporterName: "Budi Santoso",
    areaName: "Area Produksi A",
    hazardTitle: "Kabel Listrik Terkelupas Dekat Jalur Basah",
    hazardCategory: "LISTRIK",
    riskLevel: "CRITICAL",
    detectedHazards: ["Kabel terbuka", "Genangan air di lantai"],
    ppeCompliance: "Sepatu isolasi belum terpasang lengkap",
    recommendedAction: "Putus aliran panel terdekat dan pasang LOTO serta barikade.",
    status: "OPEN",
    sourceType: "CAMERA_AI",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildHealthPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    employeeName: "Budi Santoso",
    employeeCode: "EMP-104",
    workArea: "Area Produksi A",
    shift: "PAGI",
    fitStatus: "FIT",
    bodyTempCelsius: 36.6,
    fatigueLevel: 2,
    heartRateBpm: 76,
    symptoms: [],
    reviewed: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("admins").get());
  await assertFails(unauthDb.collection("hazard_reports").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("health_reports").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("hazard_reports").doc("haz_1").set(buildHazardPayload(ALICE_UID)));
});

test("EmployeeProfile: owner can create, read, and update; cross-user denied; ghost role rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Pratama",
      employeeCode: "K3-001",
      department: "HSE & Produksi",
      workArea: "Zona A",
      shift: "PAGI",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      workArea: "Zona B - Gudang Kimia",
      shift: "SIANG",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner & Admin RBAC: verified owner can manage admins & read all; spoofed email denied; self-promotion denied", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedOwnerDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);

  // Spoofed unverified email cannot create admin or list all reports
  await assertFails(
    spoofedOwnerDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "ADMIN",
      addedByUid: "spoof_uid",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoofedOwnerDb.collection("hazard_reports").get());

  // Regular user cannot self-promote in /admins
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "ADMIN",
      addedByUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified Owner promotes Alice to ADMIN
  await assertSucceeds(
    ownerDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice HSE Admin",
      email: "alice@example.com",
      role: "ADMIN",
      addedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read her own admin record, Bob cannot read Alice's admin record
  await assertSucceeds(aliceDb.collection("admins").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("admins").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("admins").get());
  await assertSucceeds(ownerDb.collection("admins").get());

  // Bob creates a hazard report; Owner can list all; Alice (Admin) can get & resolve Bob's report
  await assertSucceeds(bobDb.collection("hazard_reports").doc("bob_haz").set(buildHazardPayload(BOB_UID)));
  await assertSucceeds(ownerDb.collection("hazard_reports").get());
  await assertSucceeds(aliceDb.collection("hazard_reports").doc("bob_haz").get());
  await assertSucceeds(
    aliceDb.collection("hazard_reports").doc("bob_haz").update({
      status: "RESOLVED",
      resolutionNote: "Diselesaikan oleh Admin K3",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Designated APK Admins (nirwaniryansah & nirwaniriyansyah015): central read/update allowed when verified; admin mutations owner-only", async () => {
  const nirwan1Db = testEnv.authenticatedContext(ADMIN_NIRWAN_1_UID, {
    email: ADMIN_NIRWAN_1_EMAIL,
    email_verified: true,
  }).firestore();
  const nirwan2Db = testEnv.authenticatedContext(ADMIN_NIRWAN_2_UID, {
    email: ADMIN_NIRWAN_2_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_admin", {
    email: ADMIN_NIRWAN_1_EMAIL,
    email_verified: false,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(bobDb.collection("hazard_reports").doc("bob_haz_2").set(buildHazardPayload(BOB_UID)));
  await assertSucceeds(bobDb.collection("health_reports").doc("bob_hlth_2").set(buildHealthPayload(BOB_UID)));

  // Unverified spoof cannot list central reports
  await assertFails(spoofedAdminDb.collection("hazard_reports").get());

  // Verified designated admins can list all reports & update statuses/reviews
  await assertSucceeds(nirwan1Db.collection("hazard_reports").get());
  await assertSucceeds(nirwan2Db.collection("health_reports").get());
  await assertSucceeds(nirwan1Db.collection("admins").get());
  await assertSucceeds(
    nirwan1Db.collection("hazard_reports").doc("bob_haz_2").update({
      status: "RESOLVED",
      resolutionNote: "Ditindaklanjuti Administrator APK",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    nirwan2Db.collection("health_reports").doc("bob_hlth_2").update({
      reviewed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Designated admins cannot modify /admins collection (reserved for Root Owner)
  const now = new Date(Date.now() - 2000);
  await assertFails(
    nirwan1Db.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      role: "ADMIN",
      addedByUid: ADMIN_NIRWAN_1_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("HazardReport: Kotlin-aligned create, query, partial updates, and terminal lock for employee", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("hazard_reports").doc("haz_1").set(buildHazardPayload(ALICE_UID))
  );

  await assertFails(
    aliceDb.collection("hazard_reports").doc("haz_2").set(
      buildHazardPayload(ALICE_UID, { id: "haz_2" })
    )
  );

  await assertFails(
    aliceDb.collection("hazard_reports").doc("haz_3").set(
      buildHazardPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(
    aliceDb.collection("hazard_reports").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("hazard_reports").get());

  await assertFails(bobDb.collection("hazard_reports").doc("haz_1").get());
  await assertFails(
    bobDb.collection("hazard_reports").doc("haz_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("hazard_reports").doc("haz_1").update({
      status: "IN_PROGRESS",
      resolutionNote: "Teknisi listrik sedang menangani isolasi kabel.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("hazard_reports").doc("haz_1").update({
      status: "RESOLVED",
      resolutionNote: "Kabel telah diganti dan area sudah kering.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular employee cannot mutate once RESOLVED
  await assertFails(
    aliceDb.collection("hazard_reports").doc("haz_1").update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("HealthReport: Kotlin-aligned create, query, review transition, and bounds validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("health_reports").doc("hlth_1").set(buildHealthPayload(ALICE_UID))
  );

  await assertFails(
    aliceDb.collection("health_reports").doc("hlth_bad").set(
      buildHealthPayload(ALICE_UID, { bodyTempCelsius: 55.0 })
    )
  );

  await assertSucceeds(
    aliceDb.collection("health_reports").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("health_reports").get());
  await assertFails(bobDb.collection("health_reports").doc("hlth_1").get());

  await assertSucceeds(
    aliceDb.collection("health_reports").doc("hlth_1").update({
      reviewed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("health_reports").doc("hlth_1").update({
      reviewed: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
