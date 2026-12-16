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

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Alpine Bounce",
    fps: 24,
    totalFrames: 48,
    aspectRatio: "16:9",
    backgroundColorHex: 0xFF0F172A,
    stageFilterType: "FROST",
    stageFilterIntensity: 0.35,
    dropShadowEnabled: true,
    onionSkinEnabled: true,
    layers: [
      {
        id: "layer_1",
        name: "Snowball",
        visible: true,
        locked: false,
        filterType: "NONE",
        filterIntensity: 0.0,
        keyframes: [
          {
            frameIndex: 0,
            tweenEnabled: true,
            easing: "EASE_IN_OUT",
            shapes: [],
          },
        ],
      },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated user: cannot list, get, or write projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid create, list, get, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // List empty collection must succeed (no existing() reference in allow list)
  await assertSucceeds(projectsRef.get());

  // Create valid project (NO @DocumentId `id` field)
  await assertSucceeds(projectsRef.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // Get & list populated collection
  await assertSucceeds(projectsRef.doc("proj_1").get());
  await assertSucceeds(projectsRef.get());

  // Partial update preserving createdAt & userId
  await assertSucceeds(
    projectsRef.doc("proj_1").update({
      title: "Alpine Peak Glow",
      stageFilterType: "GLOW",
      stageFilterIntensity: 0.75,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own project
  await assertSucceeds(projectsRef.doc("proj_1").delete());
});

test("Authenticated owner: rejects @DocumentId id field, ghost fields, future timestamps, and immutable createdAt edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Reject extra `id` field
  await assertFails(
    projectsRef.doc("proj_bad_id").set(validProjectPayload(ALICE_UID, { id: "proj_bad_id" }))
  );

  // Reject ghost field
  await assertFails(
    projectsRef.doc("proj_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject future timestamp
  await assertFails(
    projectsRef.doc("proj_future").set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid filter enum
  await assertFails(
    projectsRef.doc("proj_filter").set(validProjectPayload(ALICE_UID, { stageFilterType: "INVALID" }))
  );

  // Create valid then try mutating createdAt
  await assertSucceeds(projectsRef.doc("proj_1").set(validProjectPayload(ALICE_UID)));
  await assertFails(
    projectsRef.doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's projects", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("alice_proj")
      .set(validProjectPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceProjects = bobDb.collection("users").doc(ALICE_UID).collection("projects");

  await assertFails(aliceProjects.get());
  await assertFails(aliceProjects.doc("alice_proj").get());
  await assertFails(aliceProjects.doc("bob_inject").set(validProjectPayload(BOB_UID)));
  await assertFails(aliceProjects.doc("alice_proj").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceProjects.doc("alice_proj").delete());
});
