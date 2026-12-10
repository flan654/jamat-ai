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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Privacy isolation: user settings, memories, corrections, and check-in logs reject unauthenticated and cross-user access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").get());

  // Alice creates consented memory & settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("companion").set({
      userId: ALICE_UID,
      onboardingCompleted: true,
      preferredScript: "AUTO",
      preferredReplyLanguage: "DARIJA",
      memoryEnabled: true,
      learningEnabled: true,
      voiceEnabled: true,
      speechRate: 1.0,
      checkInsEnabled: false,
      checkInFrequencyHours: 24,
      checkInChannel: "IN_APP_ONLY",
      checkInTopics: ["Darija Practice"],
      allowHealthFollowUps: false,
      quietHoursStart: 22,
      quietHoursEnd: 8,
      lastCheckInAtMs: 0,
      lastUserReplyAtMs: 0,
      unansweredCheckInCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      summary: "Learning Moroccan Darija in Arabizi for family chats",
      category: "PREFERENCE",
      sensitive: false,
      consented: true,
      sourceSnippet: "Baghi nta3ellem Darija",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unconsented memory must be rejected by rules
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad").set({
      userId: ALICE_UID,
      summary: "Sneaky memory",
      category: "HEALTH",
      sensitive: true,
      consented: false,
      sourceSnippet: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot read or modify Alice's memories or settings
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("companion").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());
});

test("Shared KB & moderation safeguards: non-admin cannot bypass PENDING review or spoof unverified admin email", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "mohamed.jammate@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mohamed.jammate@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  // Regular user cannot write directly to shared_darija_kb
  await assertFails(
    aliceDb.collection("shared_darija_kb").doc("entry_1").set({
      darijaArabic: "لاباس",
      arabizi: "labas",
      meaning: "Doing well",
      example: "Labas 3lik?",
      region: "General Morocco",
      tags: ["greeting"],
      sourceId: "jamat_cc0",
      sourceName: "Jamat AI",
      license: "CC0 1.0",
      attribution: "Jamat AI",
      status: "APPROVED",
      createdByUid: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unverified email spoof cannot approve or write shared KB
  await assertFails(
    spoofAdminDb.collection("shared_darija_kb").doc("entry_1").set({
      darijaArabic: "لاباس",
      arabizi: "labas",
      meaning: "Doing well",
      example: "Labas 3lik?",
      region: "General Morocco",
      tags: ["greeting"],
      sourceId: "jamat_cc0",
      sourceName: "Jamat AI",
      license: "CC0 1.0",
      attribution: "Jamat AI",
      status: "APPROVED",
      createdByUid: "spoof_uid",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice CAN submit a sanitized PENDING phrase candidate
  await assertSucceeds(
    aliceDb.collection("kb_submissions").doc("sub_1").set({
      submittedByUid: ALICE_UID,
      darijaArabic: "بصحتك",
      arabizi: "bsa7tek",
      meaning: "Enjoy / congrats (food, purchase, haircut)",
      exampleSentence: "Bsa7tek l-keswa jdida!",
      region: "General Morocco",
      tags: ["courtesy", "culture"],
      attributionType: "COMMUNITY_CC0",
      safetyCheckPassed: true,
      reviewStatus: "PENDING",
      reviewerNotes: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice CANNOT self-approve her submission
  await assertFails(
    aliceDb.collection("kb_submissions").doc("sub_1").update({
      reviewStatus: "APPROVED",
      reviewerNotes: "Self-approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified Admin CAN approve & publish to shared_darija_kb and users can query APPROVED
  await assertSucceeds(
    realAdminDb.collection("kb_submissions").doc("sub_1").update({
      reviewStatus: "APPROVED",
      reviewerNotes: "Verified Moroccan expression",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    realAdminDb.collection("shared_darija_kb").doc("entry_1").set({
      darijaArabic: "بصحتك",
      arabizi: "bsa7tek",
      meaning: "Enjoy / congrats",
      example: "Bsa7tek l-qhwa!",
      region: "General Morocco",
      tags: ["courtesy"],
      sourceId: "community_cc0",
      sourceName: "Community Verified",
      license: "CC0 1.0",
      attribution: "Community Contributor",
      status: "APPROVED",
      createdByUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Authenticated user filtered query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("shared_darija_kb").where("status", "==", "APPROVED").get()
  );
  await assertFails(aliceDb.collection("shared_darija_kb").get());
});
