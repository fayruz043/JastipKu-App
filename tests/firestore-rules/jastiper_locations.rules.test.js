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

const JASTIPER_AUTH = { uid: "jastiper_uid_1", email: "zahara@student.president.ac.id" };
const BUYER_AUTH = { uid: "buyer_uid_2", email: "fayruz@student.president.ac.id" };
const OTHER_STUDENT_AUTH = { uid: "other_uid_3", email: "rafi@student.president.ac.id" };
const GMAIL_AUTH = { uid: "gmail_user_4", email: "outsider@gmail.com" };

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

function buildLocationPayload({
  userId = JASTIPER_AUTH.uid,
  displayName = "Zahara Amalia",
  latitude = -6.2849,
  longitude = 107.1707,
  isSharingLocation = true,
  tripId = "trip_1730000000_aeon",
  accuracyMeters = 14.5,
  updatedAt = new Date(Date.now() - 1000),
} = {}) {
  const payload = {
    userId,
    displayName,
    latitude,
    longitude,
    isSharingLocation,
    updatedAt,
  };
  if (tripId !== undefined) payload.tripId = tripId;
  if (accuracyMeters !== undefined) payload.accuracyMeters = accuracyMeters;
  return payload;
}

test("Phase 4.17A: Authorized PresUniv Jastiper can create/update jastiper_locations/{uid} and Buyer can observe active query", async () => {
  const jastiperDb = testEnv
    .authenticatedContext(JASTIPER_AUTH.uid, { email: JASTIPER_AUTH.email })
    .firestore();
  const buyerDb = testEnv
    .authenticatedContext(BUYER_AUTH.uid, { email: BUYER_AUTH.email })
    .firestore();

  const docRef = jastiperDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid);

  // Create matching FirestoreJastipRepository.publishJastiperLocation payload
  await assertSucceeds(docRef.set(buildLocationPayload(), { merge: true }));

  // Update coordinates + accuracyMeters + updatedAt
  await assertSucceeds(
    docRef.set(
      buildLocationPayload({
        latitude: -6.3012,
        longitude: 107.1684,
        accuracyMeters: 9.0,
        updatedAt: new Date(Date.now() - 500),
      }),
      { merge: true }
    )
  );

  // Buyer query matches FirestoreJastipRepository listener:
  // db.collection("jastiper_locations").whereEqualTo("isSharingLocation", true)
  const snap = await assertSucceeds(
    buyerDb
      .collection("jastiper_locations")
      .where("isSharingLocation", "==", true)
      .get()
  );
  assert.equal(snap.size, 1);
  const data = snap.docs[0].data();
  assert.equal(data.userId, JASTIPER_AUTH.uid);
  assert.equal(data.isSharingLocation, true);
  assert.equal(data.tripId, "trip_1730000000_aeon");
  assert.equal(data.accuracyMeters, 9.0);
});

test("Phase 4.17A: Owner stopping GPS sets isSharingLocation=false; Buyer cannot read stopped doc, owner still can", async () => {
  const jastiperDb = testEnv
    .authenticatedContext(JASTIPER_AUTH.uid, { email: JASTIPER_AUTH.email })
    .firestore();
  const buyerDb = testEnv
    .authenticatedContext(BUYER_AUTH.uid, { email: BUYER_AUTH.email })
    .firestore();

  const jastiperDoc = jastiperDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid);
  await assertSucceeds(jastiperDoc.set(buildLocationPayload()));

  // Stop sharing matches stopJastiperLocationSharing()
  await assertSucceeds(
    jastiperDoc.update({
      isSharingLocation: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can still read own stopped document
  await assertSucceeds(jastiperDoc.get());

  // Buyer cannot direct-get a stopped location doc
  await assertFails(
    buyerDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid).get()
  );

  // Unfiltered collection list without where("isSharingLocation", "==", true) must fail
  await assertFails(buyerDb.collection("jastiper_locations").get());
});

test("Phase 4.17A: Cross-UID spoofing, non-PresUniv email, and unauthenticated callers are denied", async () => {
  const jastiperDb = testEnv
    .authenticatedContext(JASTIPER_AUTH.uid, { email: JASTIPER_AUTH.email })
    .firestore();
  const otherStudentDb = testEnv
    .authenticatedContext(OTHER_STUDENT_AUTH.uid, { email: OTHER_STUDENT_AUTH.email })
    .firestore();
  const gmailDb = testEnv
    .authenticatedContext(GMAIL_AUTH.uid, { email: GMAIL_AUTH.email })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Writing to another user's doc path fails
  await assertFails(
    otherStudentDb
      .collection("jastiper_locations")
      .doc(JASTIPER_AUTH.uid)
      .set(buildLocationPayload({ userId: JASTIPER_AUTH.uid }))
  );

  // Writing own doc path with spoofed userId field fails
  await assertFails(
    otherStudentDb
      .collection("jastiper_locations")
      .doc(OTHER_STUDENT_AUTH.uid)
      .set(buildLocationPayload({ userId: JASTIPER_AUTH.uid }))
  );

  // Seed legitimate doc, then try cross-user update/delete
  await assertSucceeds(
    jastiperDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid).set(buildLocationPayload())
  );
  await assertFails(
    otherStudentDb
      .collection("jastiper_locations")
      .doc(JASTIPER_AUTH.uid)
      .update({ isSharingLocation: false, updatedAt: new Date(Date.now() - 200) })
  );
  await assertFails(
    otherStudentDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid).delete()
  );

  // Non-@student.president.ac.id user cannot write or query
  await assertFails(
    gmailDb
      .collection("jastiper_locations")
      .doc(GMAIL_AUTH.uid)
      .set(buildLocationPayload({ userId: GMAIL_AUTH.uid }))
  );
  await assertFails(
    gmailDb.collection("jastiper_locations").where("isSharingLocation", "==", true).get()
  );

  // Unauthenticated caller cannot write or query
  await assertFails(
    unauthDb
      .collection("jastiper_locations")
      .doc("anon_1")
      .set(buildLocationPayload({ userId: "anon_1" }))
  );
  await assertFails(
    unauthDb.collection("jastiper_locations").where("isSharingLocation", "==", true).get()
  );
});

test("Phase 4.17A: Invalid coordinates, accuracyMeters, displayName, tripId, and unexpected fields are rejected", async () => {
  const jastiperDb = testEnv
    .authenticatedContext(JASTIPER_AUTH.uid, { email: JASTIPER_AUTH.email })
    .firestore();
  const docRef = jastiperDb.collection("jastiper_locations").doc(JASTIPER_AUTH.uid);

  await assertFails(docRef.set(buildLocationPayload({ latitude: 95.0 })));
  await assertFails(docRef.set(buildLocationPayload({ longitude: -181.0 })));
  await assertFails(docRef.set(buildLocationPayload({ accuracyMeters: -1 })));
  await assertFails(docRef.set(buildLocationPayload({ accuracyMeters: 10001 })));
  await assertFails(docRef.set(buildLocationPayload({ displayName: "" })));
  await assertFails(docRef.set(buildLocationPayload({ displayName: "x".repeat(61) })));
  await assertFails(docRef.set(buildLocationPayload({ tripId: "t".repeat(101) })));
  await assertFails(
    docRef.set({
      ...buildLocationPayload(),
      extraSpoofField: "forbidden",
    })
  );
});
