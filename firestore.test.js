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

function validPresetPayload(userId, now = new Date(Date.now() - 2000)) {
  return {
    userId,
    name: "Passport Blue Studio",
    brightness: 0.08,
    contrast: 1.1,
    saturation: 1.05,
    warmth: 0.04,
    sharpness: 0.3,
    cropPresetName: "PASSPORT_35X45",
    backgroundToneName: "PASSPORT_BLUE",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: cannot read or write profiles or presets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("presets").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_1")
      .set(validPresetPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid UserProfile create & partial update succeed; list & tampering fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Studio Owner",
      preferredLanguage: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Listing /users collection is denied
  await assertFails(aliceDb.collection("users").get());

  // Mutating createdAt or userId is denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid StudioPreset create, list, update & delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_1")
      .set(validPresetPayload(ALICE_UID, created))
  );

  // Subcollection list query scoped to /users/{uid}/presets
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("presets").get()
  );

  // Partial update preserving createdAt & userId
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_1")
      .update({
        name: "Passport White Updated",
        brightness: 0.15,
        backgroundToneName: "STUDIO_WHITE",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_1")
      .delete()
  );
});

test("Security bounds: reject @DocumentId 'id' field, future timestamps, invalid enum/range, and ghost keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = validPresetPayload(ALICE_UID);

  // Extra 'id' field forbidden (protects @DocumentId deserialization)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_bad_id")
      .set({ ...base, id: "preset_bad_id" })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_future")
      .set({ ...base, createdAt: new Date(Date.now() + 60000) })
  );

  // Invalid crop enum rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_enum")
      .set({ ...base, cropPresetName: "INVALID_CROP" })
  );

  // Out-of-bounds brightness rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_range")
      .set({ ...base, brightness: 5.0 })
  );

  // Ghost key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("presets")
      .doc("preset_ghost")
      .set({ ...base, isAdmin: true })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's presets", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("presets")
      .doc("bob_preset")
      .set(validPresetPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("presets")
      .doc("bob_preset")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("presets").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("presets")
      .doc("bob_preset")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("presets")
      .doc("bob_preset")
      .delete()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("presets")
      .doc("forged")
      .set(validPresetPayload(ALICE_UID))
  );
});
