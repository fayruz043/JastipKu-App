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

const BUYER_AUTH = { uid: "student_buyer_1", email: "fayruz@student.president.ac.id" };
const JASTIPER_AUTH = { uid: "student_jastiper_2", email: "nabila@student.president.ac.id" };
const OUTSIDER_AUTH = { uid: "student_outsider_3", email: "rafi@student.president.ac.id" };
const GMAIL_AUTH = { uid: "gmail_user_4", email: "user@gmail.com" };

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

async function seedConversation(convId = "conv_student_buyer_1_student_jastiper_2", extra = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("conversations").doc(convId).set({
      id: convId,
      participantIds: [BUYER_AUTH.uid, JASTIPER_AUTH.uid],
      participantNames: {
        [BUYER_AUTH.uid]: "Fayruz",
        [JASTIPER_AUTH.uid]: "Nabila",
      },
      latestMessage: "Siap kak",
      lastSenderId: BUYER_AUTH.uid,
      timestamp: "10:00",
      timestampEpoch: 1730000000000,
      unreadCounts: {
        [BUYER_AUTH.uid]: 0,
        [JASTIPER_AUTH.uid]: 0,
      },
      ...extra,
    });
  });
}

function buildKotlinImageMessagePayload({
  conversationId,
  messageId,
  senderId,
  receiverId,
  senderName = "Fayruz Novarendi",
  text = "Ini produknya ya kak",
  imageUrl = `https://res.cloudinary.com/eus77ztk/image/upload/v1730000000/chat_${messageId}.jpg`,
  storagePath = `cloudinary://eus77ztk/jastipu/chat_${messageId}`,
  status = "SENT",
  createdAt = 1730000005000,
}) {
  return {
    id: messageId,
    messageId,
    conversationId,
    senderId,
    receiverId,
    senderName,
    text,
    timestamp: "10:05",
    timestampEpoch: createdAt,
    createdAt,
    messageType: "IMAGE",
    status,
    attachmentType: null,
    attachmentTitle: null,
    attachmentSubtitle: null,
    imageUrl,
    storagePath,
  };
}

test("BUG-008: Buyer and Jastiper participants can send Cloudinary IMAGE messages via atomic WriteBatch (with dot-notation unreadCounts & activeCallId)", async () => {
  const convId = "conv_student_buyer_1_student_jastiper_2";
  await seedConversation(convId, { activeCallId: "call_active_999" });

  const buyerDb = testEnv.authenticatedContext(BUYER_AUTH.uid, { email: BUYER_AUTH.email }).firestore();
  const jastiperDb = testEnv.authenticatedContext(JASTIPER_AUTH.uid, { email: JASTIPER_AUTH.email }).firestore();

  const buyerMsgId = "img_1730000005000_stude_abc123";
  const buyerConvRef = buyerDb.collection("conversations").doc(convId);
  const buyerMsgRef = buyerConvRef.collection("messages").doc(buyerMsgId);

  const buyerBatch = buyerDb.batch();
  buyerBatch.set(
    buyerMsgRef,
    buildKotlinImageMessagePayload({
      conversationId: convId,
      messageId: buyerMsgId,
      senderId: BUYER_AUTH.uid,
      receiverId: JASTIPER_AUTH.uid,
    })
  );
  buyerBatch.update(buyerConvRef, {
    latestMessage: "📷 Ini produknya ya kak",
    lastSenderId: BUYER_AUTH.uid,
    timestamp: "10:05",
    timestampEpoch: 1730000005000,
    [`unreadCounts.${JASTIPER_AUTH.uid}`]: 1,
  });
  await assertSucceeds(buyerBatch.commit());

  // Jastiper reads Buyer's Cloudinary message and replies with a receipt image
  const readByJastiper = await assertSucceeds(
    jastiperDb.collection("conversations").doc(convId).collection("messages").doc(buyerMsgId).get()
  );
  assert.equal(readByJastiper.data().storagePath, `cloudinary://eus77ztk/jastipu/chat_${buyerMsgId}`);
  assert.equal(readByJastiper.data().messageType, "IMAGE");

  const jastiperMsgId = "img_1730000010000_stude_xyz789";
  const jastiperConvRef = jastiperDb.collection("conversations").doc(convId);
  const jastiperMsgRef = jastiperConvRef.collection("messages").doc(jastiperMsgId);
  const jastiperBatch = jastiperDb.batch();
  jastiperBatch.set(
    jastiperMsgRef,
    buildKotlinImageMessagePayload({
      conversationId: convId,
      messageId: jastiperMsgId,
      senderId: JASTIPER_AUTH.uid,
      receiverId: BUYER_AUTH.uid,
      senderName: "Nabila Maharani",
      text: "",
      createdAt: 1730000010000,
    })
  );
  jastiperBatch.update(jastiperConvRef, {
    latestMessage: "📷 Foto produk / struk",
    lastSenderId: JASTIPER_AUTH.uid,
    timestamp: "10:10",
    timestampEpoch: 1730000010000,
    [`unreadCounts.${BUYER_AUTH.uid}`]: 1,
  });
  await assertSucceeds(jastiperBatch.commit());
});

test("BUG-008: Non-participant student, non-PresUniv Gmail user, and unauthenticated caller are denied writing or reading Cloudinary chat images", async () => {
  const convId = "conv_student_buyer_1_student_jastiper_2";
  await seedConversation(convId);

  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_AUTH.uid, { email: OUTSIDER_AUTH.email }).firestore();
  const gmailDb = testEnv.authenticatedContext(GMAIL_AUTH.uid, { email: GMAIL_AUTH.email }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const payloadForOutsider = buildKotlinImageMessagePayload({
    conversationId: convId,
    messageId: "img_outsider_1",
    senderId: OUTSIDER_AUTH.uid,
    receiverId: BUYER_AUTH.uid,
  });

  await assertFails(
    outsiderDb.collection("conversations").doc(convId).collection("messages").doc("img_outsider_1").set(payloadForOutsider)
  );
  await assertFails(
    outsiderDb.collection("conversations").doc(convId).update({
      latestMessage: "📷 Hacked",
      timestamp: "10:06",
    })
  );
  await assertFails(
    gmailDb.collection("conversations").doc(convId).collection("messages").doc("img_gmail_1").set(
      buildKotlinImageMessagePayload({
        conversationId: convId,
        messageId: "img_gmail_1",
        senderId: GMAIL_AUTH.uid,
        receiverId: BUYER_AUTH.uid,
      })
    )
  );
  await assertFails(
    unauthDb.collection("conversations").doc(convId).collection("messages").doc("img_unauth_1").set(payloadForOutsider)
  );
  await assertFails(
    outsiderDb.collection("conversations").doc(convId).collection("messages").get()
  );
});

test("BUG-008: Spoofed senderId, mismatched Cloudinary messageId in storagePath, and oversized caption/URL are denied", async () => {
  const convId = "conv_student_buyer_1_student_jastiper_2";
  await seedConversation(convId);

  const buyerDb = testEnv.authenticatedContext(BUYER_AUTH.uid, { email: BUYER_AUTH.email }).firestore();
  const msgCol = buyerDb.collection("conversations").doc(convId).collection("messages");

  // Tampered Cloudinary storagePath pointing to a different messageId
  await assertFails(
    msgCol.doc("img_msg_1").set(
      buildKotlinImageMessagePayload({
        conversationId: convId,
        messageId: "img_msg_1",
        senderId: BUYER_AUTH.uid,
        receiverId: JASTIPER_AUTH.uid,
        storagePath: "cloudinary://eus77ztk/jastipu/chat_other_id",
      })
    )
  );

  // Spoofed senderId pretending to be the other participant
  await assertFails(
    msgCol.doc("img_msg_2").set(
      buildKotlinImageMessagePayload({
        conversationId: convId,
        messageId: "img_msg_2",
        senderId: JASTIPER_AUTH.uid,
        receiverId: BUYER_AUTH.uid,
      })
    )
  );

  // Self-sending (receiverId == senderId) must fail
  await assertFails(
    msgCol.doc("img_msg_3").set(
      buildKotlinImageMessagePayload({
        conversationId: convId,
        messageId: "img_msg_3",
        senderId: BUYER_AUTH.uid,
        receiverId: BUYER_AUTH.uid,
      })
    )
  );

  // Oversized caption (> 2000 chars) must fail
  await assertFails(
    msgCol.doc("img_msg_4").set(
      buildKotlinImageMessagePayload({
        conversationId: convId,
        messageId: "img_msg_4",
        senderId: BUYER_AUTH.uid,
        receiverId: JASTIPER_AUTH.uid,
        text: "a".repeat(2001),
      })
    )
  );
});
