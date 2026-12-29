const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_donor_123";
const BOB_UID = "bob_requester_456";
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "cabdiqaadirm826@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("donor_directory").where("consentActive", "==", true).get());
  await assertFails(db.collection("blood_requests").where("activeMatch", "==", true).get());
  await assertFails(db.collection("hospitals").where("verificationStatus", "==", "verified").where("active", "==", true).get());
});

test("Users can only read/update their own profile and cannot list users", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Amina Hassan",
      accountType: "donor",
      preferredLanguage: "so",
      countryCode: "SO",
      regionId: "benadir",
      cityId: "mogadishu",
      accountStatus: "active",
      showDisplayName: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read & blanket list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // User cannot suspend self
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User can request account deletion
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "deletion_requested",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Donor profile PII isolated; directory query aligned on consentActive", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("donor_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amina H.",
      phone: "+252615000111",
      bloodGroup: "O-",
      countryCode: "SO",
      regionId: "benadir",
      cityId: "mogadishu",
      availabilityStatus: "available",
      consentActive: true,
      shareContactAfterAccept: true,
      verified: false,
      totalDonations: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner cannot self-verify
  await assertFails(
    aliceDb.collection("donor_profiles").doc(ALICE_UID).update({
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's private donor_profile
  await assertFails(bobDb.collection("donor_profiles").doc(ALICE_UID).get());

  // Public privacy-safe directory entry
  await assertSucceeds(
    aliceDb.collection("donor_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amina H.",
      bloodGroup: "O-",
      countryCode: "SO",
      regionId: "benadir",
      cityId: "mogadishu",
      availabilityStatus: "available",
      verified: false,
      consentActive: true,
      updatedAt: ts,
    })
  );

  // Aligned query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("donor_directory").where("consentActive", "==", true).get());
  await assertFails(bobDb.collection("donor_directory").get());
});

test("Blood requests workflow, private contact isolation, and admin approval", async () => {
  const ts = new Date(Date.now() - 5000);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Requester submits request (submitted + activeMatch=false)
  await assertSucceeds(
    bobDb.collection("blood_requests").doc("req_1").set({
      requesterUserId: BOB_UID,
      patientDisplayName: "Patient X",
      bloodGroup: "O-",
      unitsRequired: 2,
      facilityName: "Banadir Hospital",
      countryCode: "SO",
      regionId: "benadir",
      cityId: "mogadishu",
      contactHint: "+252 *** *99",
      urgencyLevel: "critical",
      requiredDate: "2026-12-30",
      status: "submitted",
      activeMatch: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Isolated private contact
  await assertSucceeds(
    bobDb.collection("blood_requests").doc("req_1").collection("private").doc("contact").set({
      requesterUserId: BOB_UID,
      contactPhone: "+252615000999",
      updatedAt: ts,
    })
  );

  // Alice cannot read private contact or unapproved request
  await assertFails(aliceDb.collection("blood_requests").doc("req_1").get());
  await assertFails(aliceDb.collection("blood_requests").doc("req_1").collection("private").doc("contact").get());

  // Admin can approve and activate matching
  await assertSucceeds(
    adminDb.collection("blood_requests").doc("req_1").update({
      status: "approved",
      activeMatch: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unverified spoofed admin email is denied
  const spoofDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("audit_logs").get());

  // Alice can now read activeMatch request and respond
  await assertSucceeds(aliceDb.collection("blood_requests").where("activeMatch", "==", true).get());
  await assertSucceeds(
    aliceDb.collection("donor_responses").doc("req_1_alice").set({
      requestId: "req_1",
      requesterUserId: BOB_UID,
      donorUserId: ALICE_UID,
      donorDisplayName: "Amina H.",
      bloodGroup: "O-",
      responseStatus: "accepted",
      consentShareContact: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Private contact stays strictly hidden from Alice
  await assertFails(aliceDb.collection("blood_requests").doc("req_1").collection("private").doc("contact").get());
  // Admin CAN read private contact
  await assertSucceeds(adminDb.collection("blood_requests").doc("req_1").collection("private").doc("contact").get());
});

test("Audit logs are strictly append-only and admin-only", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(
    aliceDb.collection("audit_logs").doc("log_1").set({
      actorUserId: ALICE_UID,
      action: "spoof",
      entityType: "user",
      entityId: ALICE_UID,
      summary: "Attempt",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("audit_logs").doc("log_1").set({
      actorUserId: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "approve",
      entityType: "blood_request",
      entityId: "req_1",
      summary: "Approved request",
      createdAt: ts,
    })
  );

  // Even admin cannot update or delete immutable audit logs
  await assertFails(adminDb.collection("audit_logs").doc("log_1").update({ summary: "Edited" }));
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());
});
