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

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Candidate",
    email: "alice@example.com",
    experienceLevel: "fresher",
    targetRoleId: "python_dev",
    preferredLanguage: "en-US",
    consentSaveTranscripts: true,
    enableCameraPresence: true,
    accountStatus: "active",
    totalInterviews: 0,
    averageScore: 0,
    technicalAverage: 0,
    communicationAverage: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validInterviewPayload(uid, ts) {
  return {
    userId: uid,
    roleId: "python_dev",
    roleTitle: "Python Developer",
    difficulty: "intermediate",
    category: "technical",
    companyFocus: "",
    language: "en-US",
    status: "in_progress",
    questionCount: 10,
    currentIndex: 0,
    overallScore: 0,
    technicalScore: 0,
    communicationScore: 0,
    relevanceScore: 0,
    completenessScore: 0,
    clarityScore: 0,
    avgWpm: 0,
    totalFillerWords: 0,
    longPauseCount: 0,
    avgEyeContactRatio: 0,
    faceVisibilityRatio: 0,
    strengths: [],
    weaknesses: [],
    recommendations: [],
    transcriptSaved: true,
    startedAt: ts,
    updatedAt: ts,
  };
}

function validAnswerPayload(ts) {
  return {
    questionId: "q_py_1",
    questionNumber: 1,
    questionPrompt: "Explain Python's GIL and how it affects multi-threaded CPU-bound tasks.",
    questionType: "technical",
    userAnswer: "The Global Interpreter Lock ensures only one thread executes Python bytecode at a time.",
    expectedAnswer: "GIL limits CPU-bound threading in CPython; use multiprocessing or asyncio for concurrency.",
    improvedAnswer: "Mention CPython reference counting and when to prefer multiprocessing.",
    skipped: false,
    score: 82,
    relevanceScore: 85,
    technicalScore: 80,
    keywordCoverageScore: 78,
    completenessScore: 80,
    communicationScore: 84,
    clarityScore: 85,
    structureScore: 82,
    speechConfidenceScore: 80,
    strengths: ["Accurate definition of GIL"],
    weaknesses: ["Did not mention multiprocessing"],
    missingConcepts: ["multiprocessing", "CPython"],
    durationSeconds: 45,
    wpm: 128,
    fillerCount: 1,
    pauseCount: 0,
    eyeContactRatio: 0.78,
    evaluationSource: "ai_gemini",
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("roles").get());
  await assertFails(unauthDb.collection("questions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts)));
});

test("User profile lifecycle: create, partial update, cross-user denial, and privilege escalation block", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts)));

  // Valid partial update by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Senior",
      experienceLevel: "experienced",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject owner trying to alter accountStatus or createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, new Date(Date.now() + 60000)))
  );

  // Cross-user get, list, and update denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: ts }));
});

test("Admin RBAC: bootstrapped verified email vs spoofed unverified email and non-admin denial", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", { email: "kishore241206@gmail.com", email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "kishore241206@gmail.com", email_verified: true }).firestore();

  const rolePayload = {
    title: "Rust Developer",
    category: "technical",
    description: "Systems programming and memory safety interviews.",
    iconKey: "code",
    active: true,
    questionCount: 0,
    createdBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Non-admin and spoofed unverified email cannot create roles
  await assertFails(aliceDb.collection("roles").doc("rust_dev").set({ ...rolePayload, createdBy: ALICE_UID }));
  await assertFails(spoofedAdminDb.collection("roles").doc("rust_dev").set({ ...rolePayload, createdBy: "spoof_1" }));

  // Verified bootstrapped admin succeeds
  await assertSucceeds(realAdminDb.collection("roles").doc("rust_dev").set(rolePayload));
  await assertSucceeds(aliceDb.collection("roles").get());

  // Admin creates a question
  await assertSucceeds(
    realAdminDb.collection("questions").doc("q_rust_1").set({
      roleId: "rust_dev",
      difficulty: "intermediate",
      questionType: "technical",
      promptText: "Explain ownership and borrowing rules in Rust.",
      expectedAnswer: "Each value has a single owner; references obey aliasing XOR mutability.",
      keyConcepts: ["ownership", "borrowing", "lifetimes"],
      language: "en-US",
      contentHash: "hash_rust_01",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("questions").doc("q_rust_2").set({
      roleId: "rust_dev",
      difficulty: "beginner",
      questionType: "technical",
      promptText: "What is cargo?",
      expectedAnswer: "Rust package manager and build tool.",
      keyConcepts: ["cargo"],
      language: "en-US",
      contentHash: "hash_rust_02",
      active: true,
      createdBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Interview session & answers: parent gate, terminal state locking, and empty subcollection list", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Empty subcollection list must succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("interviews").get());

  // Orphaned answer without parent interview must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("interviews").doc("sess_missing").collection("answers").doc("ans_1").set(validAnswerPayload(ts))
  );

  // Create in_progress interview
  const interviewRef = aliceDb.collection("users").doc(ALICE_UID).collection("interviews").doc("sess_1");
  await assertSucceeds(interviewRef.set(validInterviewPayload(ALICE_UID, ts)));

  // Create answer while in_progress
  const answerRef = interviewRef.collection("answers").doc("ans_1");
  await assertSucceeds(answerRef.set(validAnswerPayload(ts)));

  // Complete interview
  await assertSucceeds(
    interviewRef.update({
      status: "completed",
      currentIndex: 10,
      overallScore: 84,
      completedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot update interview or answer after completion
  await assertFails(
    interviewRef.update({
      overallScore: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    answerRef.update({
      score: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user interview read/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("interviews").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("interviews").doc("sess_1").delete());

  // Owner can delete from history
  await assertSucceeds(interviewRef.delete());
});

test("Suspended accounts, invalid bounds, and unauthorized admin mutations are strictly denied", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "kishore241206@gmail.com", email_verified: true }).firestore();

  // Create active profile for Alice
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts)));

  // Reject out-of-range score in interview and answer
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("interviews").doc("sess_bad").set({
      ...validInterviewPayload(ALICE_UID, ts),
      overallScore: 150,
    })
  );

  // Admin suspends Alice
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Suspended user cannot create new interview sessions
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("interviews").doc("sess_blocked").set(validInterviewPayload(ALICE_UID, ts))
  );

  // Non-admin cannot read admins collection or list users
  await assertFails(bobDb.collection("admins").get());
  await assertFails(bobDb.collection("users").get());
});

