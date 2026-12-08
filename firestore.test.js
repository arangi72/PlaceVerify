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
const ADMIN_UID = "admin_789";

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

function buildValidOpportunityPayload(creatorUid, status = "PENDING") {
  const now = new Date();
  return {
    companyName: "Acme Corp",
    companyNameLower: "acme corp",
    role: "Software Engineer",
    jobType: "FULL_TIME",
    eligibilityText: "B.Tech CS/IT, min 7.5 CGPA",
    minCgpa: 7.5,
    allowedBranches: ["CSE", "IT"],
    graduationYear: 2027,
    packageText: "14 LPA",
    packageLpa: 14.0,
    location: "Bengaluru",
    deadline: now,
    deadlineHasTime: false,
    applyLink: "https://careers.acme.example.com/apply",
    selectionProcess: "Online Assessment, Technical Interview, HR",
    summary: "Acme Corp is hiring Software Engineers from 2027 batch with 14 LPA package.",
    aiExtracted: true,
    aiConfidence: 0.92,
    status: status,
    createdBy: creatorUid,
    createdByName: "Alice Student",
    createdAt: now,
    searchKeywords: ["acme", "corp", "software", "engineer"],
    reportCount: 0,
  };
}

test("1. Unauthenticated user cannot read opportunities or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("opportunities").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("2. Stranger cannot read PENDING opportunity created by another user", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("opportunities").doc("opp_pending").set(
      buildValidOpportunityPayload(ALICE_UID, "PENDING")
    );
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("opportunities").doc("opp_pending").get());

  // Creator CAN read their own PENDING opportunity
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("opportunities").doc("opp_pending").get());
});

test("3. Any signed-in user can read VERIFIED opportunities when filtering by status == VERIFIED", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("opportunities").doc("opp_verified").set(
      buildValidOpportunityPayload(ALICE_UID, "VERIFIED")
    );
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("opportunities").doc("opp_verified").get());
  await assertSucceeds(
    bobDb.collection("opportunities").where("status", "==", "VERIFIED").get()
  );
});

test("4. User cannot self-verify an opportunity on create or update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Attempt to create directly as VERIFIED -> fails
  await assertFails(
    aliceDb.collection("opportunities").doc("opp_self_verify").set(
      buildValidOpportunityPayload(ALICE_UID, "VERIFIED")
    )
  );

  // Create valid PENDING opportunity -> succeeds
  await assertSucceeds(
    aliceDb.collection("opportunities").doc("opp_valid").set(
      buildValidOpportunityPayload(ALICE_UID, "PENDING")
    )
  );

  // Attempt to update status to VERIFIED as non-admin owner -> fails
  await assertFails(
    aliceDb.collection("opportunities").doc("opp_valid").update({
      status: "VERIFIED",
    })
  );
});

test("5. Admin with custom claim admin: true can read PENDING opportunities and verify them", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("opportunities").doc("opp_mod").set(
      buildValidOpportunityPayload(ALICE_UID, "PENDING")
    );
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  await assertSucceeds(adminDb.collection("opportunities").doc("opp_mod").get());
  await assertSucceeds(
    adminDb.collection("opportunities").doc("opp_mod").update({
      status: "VERIFIED",
      verifiedBy: ADMIN_UID,
      verifiedAt: new Date(),
    })
  );
});

test("6. User cannot read another user's profile, saved items, or devices", async () => {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      displayName: "Alice",
      email: "alice@example.com",
      notifyDeadlines: true,
      notifyNewOpportunities: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).collection("saved").doc("opp_1").set({
      opportunityId: "opp_1",
      companyName: "Acme",
      role: "SDE",
      savedAt: now,
      reminderEnabled: true,
    });
    await db.collection("users").doc(ALICE_UID).collection("devices").doc("token_abc").set({
      token: "token_abc",
      platform: "android",
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved").doc("opp_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("token_abc").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());
});

test("7. Shadow Update Test: user cannot inject admin/role field into user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      displayName: "Alice",
      email: "alice@example.com",
      notifyDeadlines: true,
      notifyNewOpportunities: true,
      admin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("8. Only admins can read reports; users can only create deduplicated reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();

  // Wrong report ID fails
  await assertFails(
    aliceDb.collection("reports").doc("wrong_id").set({
      opportunityId: "opp_1",
      reporterId: ALICE_UID,
      reason: "SPAM",
      createdAt: now,
    })
  );

  // Correct report ID {opportunityId}_{uid} succeeds
  await assertSucceeds(
    aliceDb.collection("reports").doc(`opp_1_${ALICE_UID}`).set({
      opportunityId: "opp_1",
      reporterId: ALICE_UID,
      reason: "SPAM",
      details: "Duplicate posting",
      createdAt: now,
    })
  );

  // Non-admin cannot read reports
  await assertFails(aliceDb.collection("reports").doc(`opp_1_${ALICE_UID}`).get());

  // Admin can read reports
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  await assertSucceeds(adminDb.collection("reports").doc(`opp_1_${ALICE_UID}`).get());
});

test("9. Apply link must start with https://", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const badPayload = buildValidOpportunityPayload(ALICE_UID, "PENDING");
  badPayload.applyLink = "http://insecure.example.com";

  await assertFails(
    aliceDb.collection("opportunities").doc("opp_http").set(badPayload)
  );
});
