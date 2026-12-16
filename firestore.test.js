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

function validProfilePayload(uid, createdDate) {
  return {
    userId: uid,
    displayName: "Alice Creator",
    email: "alice@example.com",
    photoUrl: "https://example.com/avatar.png",
    uiLanguage: "BURMESE",
    darkThemeEnabled: false,
    selectedAiEngine: "HMA_AI",
    defaultVoicePersona: "THIHA_FREE",
    voiceSpeedMap: {
      THIHA_FREE: 1.15,
      NILAR_FREE: 1.1,
    },
    completedHelpSteps: ["VIDEO", "SCRIPT"],
    createdAt: createdDate,
    updatedAt: createdDate,
  };
}

function validRecapPayload(uid, recapId, createdDate) {
  return {
    userId: uid,
    clientKey: recapId,
    title: "Hidden Dragon Recap",
    videoName: "clip_01.mp4",
    outputLanguage: "BURMESE",
    tone: "STORY_NARRATION",
    length: "STANDARD",
    estimatedDuration: "02:15",
    genreTags: ["Action", "Drama"],
    openingHook: "ဒီဇာတ်လမ်းရဲ့ အစကတော့...",
    beats: [
      {
        timecode: "00:00 - 00:30",
        visualCue: "Rainy street",
        narration: "မိုးရွာနေတဲ့ ညတစ်ညမှာ...",
        sourceTimecode: "00:00",
      },
    ],
    subtitles: [
      {
        startMs: 0,
        endMs: 2500,
        text: "မိုးရွာနေတဲ့ ညတစ်ညမှာ...",
      },
    ],
    closingCta: "နောက်အပိုင်း ဆက်ကြည့်ရအောင်",
    recapCreatedAtMs: 1734000000000,
    createdAt: createdDate,
    updatedAt: createdDate,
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

test("Unauthenticated user: cannot read or write user profile or recaps", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("recaps").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recaps")
      .doc("recap_1")
      .set(validRecapPayload(ALICE_UID, "recap_1", now))
  );
});

test("Authenticated owner: valid UserProfileDoc create, read, and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      uiLanguage: "ENGLISH",
      darkThemeEnabled: true,
      selectedAiEngine: "GEMINI_AI",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / privilege escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      uiLanguage: "FRENCH",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: UserProfileDoc omits optional null fields safely and rejects future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const minimalProfile = validProfilePayload(ALICE_UID, created);
  delete minimalProfile.photoUrl;
  delete minimalProfile.email;

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(minimalProfile)
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const futurePayload = validProfilePayload(BOB_UID, new Date(Date.now() + 120000));
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(futurePayload));
});

test("Cross-user isolation: Bob cannot read or write Alice's profile or recaps, and blanket users list is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recaps")
      .doc("recap_alice_1")
      .set(validRecapPayload(ALICE_UID, "recap_alice_1", created))
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("recaps").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("recaps").doc("recap_alice_1").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recaps")
      .doc("recap_alice_1")
      .delete()
  );
});

test("Authenticated owner: SavedRecapDoc create, list, partial update, delete, and guardrails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const recapsRef = aliceDb.collection("users").doc(ALICE_UID).collection("recaps");

  // Empty subcollection list must succeed (no existing() inspection in allow list)
  await assertSucceeds(recapsRef.get());

  // Create valid recap (no @DocumentId `id` field)
  await assertSucceeds(
    recapsRef.doc("recap_101").set(validRecapPayload(ALICE_UID, "recap_101", created))
  );

  // Filtered/ordered list matching Kotlin repository query
  await assertSucceeds(
    recapsRef.orderBy("recapCreatedAtMs", "desc").get()
  );

  // Partial update on subtitles & title succeeds while keeping createdAt unchanged
  await assertSucceeds(
    recapsRef.doc("recap_101").update({
      title: "Hidden Dragon Updated",
      subtitles: [
        { startMs: 0, endMs: 2200, text: "ပြင်ဆင်ပြီး စာတန်း" },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field from @DocumentId leakage
  const withId = validRecapPayload(ALICE_UID, "recap_102", created);
  withId.id = "recap_102";
  await assertFails(recapsRef.doc("recap_102").set(withId));

  // Reject mismatched clientKey vs document ID
  const badKey = validRecapPayload(ALICE_UID, "wrong_key", created);
  await assertFails(recapsRef.doc("recap_103").set(badKey));

  // Reject invalid document ID characters
  await assertFails(
    recapsRef.doc("bad.id!invalid").set(validRecapPayload(ALICE_UID, "bad.id!invalid", created))
  );

  // Owner can delete their own recap
  await assertSucceeds(recapsRef.doc("recap_101").delete());
});
