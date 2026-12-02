const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const OWNER_AUTH = { uid: "owner_uid_1", email: "zahara@student.president.ac.id" };
const OTHER_AUTH = { uid: "other_uid_2", email: "fayruz@student.president.ac.id" };
const GMAIL_AUTH = { uid: "gmail_uid_3", email: "outsider@gmail.com" };

const DEVICE_ID = "and_12345678-1234-4123-8123-1234567890ab";
const VALID_TOKEN = "fcm_valid_registration_token_abcdef_0123456789";

let testEnv;

before(async () => {
  const rules = fs.readFileSync(path.resolve(__dirname, "../../firestore.rules"), "utf8");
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

function buildTokenPayload({
  token = VALID_TOKEN,
  deviceId = DEVICE_ID,
  platform = "android",
  updatedAt = new Date(Date.now() - 1000),
} = {}) {
  const payload = { token, deviceId, platform };
  if (updatedAt !== undefined) payload.updatedAt = updatedAt;
  return payload;
}

test("Phase 4.18B.1: Owner PresUniv student can create, read, update, and delete own /users/{uid}/fcm_tokens/{deviceId}", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_AUTH.uid, { email: OWNER_AUTH.email })
    .firestore();

  const tokenRef = ownerDb
    .collection("users")
    .doc(OWNER_AUTH.uid)
    .collection("fcm_tokens")
    .doc(DEVICE_ID);

  await assertSucceeds(tokenRef.set(buildTokenPayload()));

  const doc = await assertSucceeds(tokenRef.get());
  assert.equal(doc.exists, true);
  assert.equal(doc.data().deviceId, DEVICE_ID);
  assert.equal(doc.data().platform, "android");

  await assertSucceeds(
    tokenRef.set(
      buildTokenPayload({
        token: "rotated_fcm_token_xyz_0123456789_987654321",
        updatedAt: new Date(Date.now() - 500),
      })
    )
  );

  await assertSucceeds(tokenRef.delete());
});

test("Phase 4.18B.1: Other users, non-PresUniv emails, and unauthenticated callers cannot read/write/delete another user's fcm_tokens", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_AUTH.uid, { email: OWNER_AUTH.email })
    .firestore();
  const otherDb = testEnv
    .authenticatedContext(OTHER_AUTH.uid, { email: OTHER_AUTH.email })
    .firestore();
  const gmailDb = testEnv
    .authenticatedContext(GMAIL_AUTH.uid, { email: GMAIL_AUTH.email })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const ownerRef = ownerDb
    .collection("users")
    .doc(OWNER_AUTH.uid)
    .collection("fcm_tokens")
    .doc(DEVICE_ID);
  await assertSucceeds(ownerRef.set(buildTokenPayload()));

  const otherTargetRef = otherDb
    .collection("users")
    .doc(OWNER_AUTH.uid)
    .collection("fcm_tokens")
    .doc(DEVICE_ID);

  await assertFails(otherTargetRef.get());
  await assertFails(otherDb.collection("users").doc(OWNER_AUTH.uid).collection("fcm_tokens").get());
  await assertFails(otherTargetRef.set(buildTokenPayload()));
  await assertFails(otherTargetRef.delete());

  await assertFails(
    gmailDb
      .collection("users")
      .doc(GMAIL_AUTH.uid)
      .collection("fcm_tokens")
      .doc(DEVICE_ID)
      .set(buildTokenPayload())
  );

  await assertFails(
    unauthDb
      .collection("users")
      .doc(OWNER_AUTH.uid)
      .collection("fcm_tokens")
      .doc(DEVICE_ID)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(OWNER_AUTH.uid)
      .collection("fcm_tokens")
      .doc(DEVICE_ID)
      .set(buildTokenPayload())
  );
});

test("Phase 4.18B.1: Invalid token length, mismatched deviceId, invalid platform, or extra fields are rejected", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_AUTH.uid, { email: OWNER_AUTH.email })
    .firestore();

  const tokenRef = ownerDb
    .collection("users")
    .doc(OWNER_AUTH.uid)
    .collection("fcm_tokens")
    .doc(DEVICE_ID);

  await assertFails(tokenRef.set(buildTokenPayload({ token: "too_short" })));
  await assertFails(tokenRef.set(buildTokenPayload({ token: "x".repeat(513) })));
  await assertFails(tokenRef.set(buildTokenPayload({ deviceId: "other_device_id_999" })));
  await assertFails(tokenRef.set(buildTokenPayload({ platform: "ios" })));
  await assertFails(
    tokenRef.set({
      ...buildTokenPayload(),
      secretAdminFlag: true,
    })
  );
});
