const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const assert = require("assert");
const fs = require("fs");
const path = require("path");
const firebase = require("firebase/compat/app");

describe("JastiPres-U Firestore & Storage Security Rules Comprehensive Suite", () => {
  let testEnv;

  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: "demo-no-project",
      firestore: {
        rules: fs.readFileSync(path.resolve(__dirname, "../../firestore.rules"), "utf8"),
        host: "127.0.0.1",
        port: 8085,
      },
      storage: {
        rules: fs.readFileSync(path.resolve(__dirname, "../../storage.rules"), "utf8"),
        host: "127.0.0.1",
        port: 9199,
      },
    });
  });

  after(async () => {
    await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
    await testEnv.clearStorage();
  });

  const studentAuth = { uid: "student_1", email: "fayruz@student.president.ac.id" };
  const studentAuth2 = { uid: "student_2", email: "nabila@student.president.ac.id" };
  const studentAuth3 = { uid: "student_3", email: "rafi@student.president.ac.id" };
  const gmailAuth = { uid: "gmail_1", email: "fayruz@gmail.com" };
  const externalAuth = { uid: "external_1", email: "user@external.com" };

  // =========================================================================
  // EXISTING REGRESSION TESTS (Phase 4.3 – 4.11)
  // =========================================================================

  it("allows authenticated student to read user profiles", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    await assertSucceeds(db.collection("users").doc("student_1").get());
  });

  it("denies Gmail user from reading or writing user profiles", async () => {
    const db = testEnv.authenticatedContext(gmailAuth.uid, { email: gmailAuth.email }).firestore();
    await assertFails(db.collection("users").doc("student_1").get());
  });

  it("denies unauthenticated user from reading user profiles", async () => {
    const db = testEnv.unauthenticatedContext().firestore();
    await assertFails(db.collection("users").doc("student_1").get());
  });

  it("allows student to create their own user document with valid data", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const userDoc = db.collection("users").doc(studentAuth.uid);
    await assertSucceeds(
      userDoc.set({
        id: studentAuth.uid,
        fullName: "Fayruz Novarendi",
        studentEmail: "fayruz@student.president.ac.id",
        currentMode: "BUYER",
        defaultDropOff: "SBH",
      })
    );
  });

  it("denies student from creating another user document", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const userDoc = db.collection("users").doc("student_2");
    await assertFails(
      userDoc.set({
        id: "student_2",
        fullName: "Fake User",
        studentEmail: "fake@student.president.ac.id",
        currentMode: "BUYER",
        defaultDropOff: "SBH",
      })
    );
  });

  it("allows participants to read and write conversations and messages", async () => {
    const db1 = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const convRef = db1.collection("conversations").doc("conv_1_2");

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("conversations").doc("conv_1_2").set({
        id: "conv_1_2",
        participantIds: ["student_1", "student_2"],
        latestMessage: "Hello",
        timestamp: "10:00",
      });
    });

    await assertSucceeds(convRef.get());

    const msgRef = convRef.collection("messages").doc("msg_1");
    await assertSucceeds(
      msgRef.set({
        id: "msg_1",
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "Hi there!",
      })
    );
  });

  it("denies non-participants from reading conversations", async () => {
    const dbExternal = testEnv.authenticatedContext(externalAuth.uid, { email: externalAuth.email }).firestore();
    const convRef = dbExternal.collection("conversations").doc("conv_1_2");

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("conversations").doc("conv_1_2").set({
        id: "conv_1_2",
        participantIds: ["student_1", "student_2"],
        latestMessage: "Hello",
        timestamp: "10:00",
      });
    });

    await assertFails(convRef.get());
  });

  it("allows student jastiper to create and update their own trip", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const tripRef = db.collection("trips").doc("trip_1");

    await assertSucceeds(
      tripRef.set({
        id: "trip_1",
        jastiperId: studentAuth.uid,
        jastiperName: "Fayruz Novarendi",
        destinationId: "spot_aeon",
        destinationName: "AEON Mall Deltamas",
        status: "EN_ROUTE",
        maxOrders: 5,
        currentOrdersCount: 0,
      })
    );

    await assertSucceeds(
      tripRef.update({
        status: "AT_DESTINATION",
      })
    );
  });

  it("denies student from modifying another user's trip", async () => {
    const db = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const tripRef = db.collection("trips").doc("trip_1");

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("trips").doc("trip_1").set({
        id: "trip_1",
        jastiperId: studentAuth.uid,
        jastiperName: "Fayruz Novarendi",
        destinationId: "spot_aeon",
        destinationName: "AEON Mall Deltamas",
        status: "EN_ROUTE",
        maxOrders: 5,
        currentOrdersCount: 0,
      });
    });

    await assertFails(
      tripRef.update({
        status: "COMPLETED",
      })
    );
  });

  it("allows student to publish and update their jastiper location with valid coordinates and server timestamp", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const locRef = db.collection("jastiper_locations").doc(studentAuth.uid);

    await assertSucceeds(
      locRef.set({
        userId: studentAuth.uid,
        displayName: "Fayruz Novarendi",
        latitude: -6.3156,
        longitude: 107.1706,
        isSharingLocation: true,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );

    await assertSucceeds(
      locRef.update({
        latitude: -6.3160,
        longitude: 107.1710,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
  });

  it("denies jastiper location update with invalid coordinates (out of range)", async () => {
    const db = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const locRef = db.collection("jastiper_locations").doc(studentAuth.uid);

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("jastiper_locations").doc(studentAuth.uid).set({
        userId: studentAuth.uid,
        displayName: "Fayruz Novarendi",
        latitude: -6.3156,
        longitude: 107.1706,
        isSharingLocation: true,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      });
    });

    await assertFails(
      locRef.update({
        latitude: 95.0,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
  });

  it("allows buyer to create order and jastiper to update order status", async () => {
    const dbBuyer = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const orderRef = dbBuyer.collection("orders").doc("order_100");

    await assertSucceeds(
      orderRef.set({
        id: "order_100",
        buyerId: studentAuth.uid,
        buyerName: "Fayruz Novarendi",
        jastiperId: studentAuth2.uid,
        jastiperName: "Nabila Maharani",
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Starbucks Iced Caramel Macchiato",
        quantity: 1,
        status: "PENDING",
        dropOffLocation: "SBH",
      })
    );

    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const orderRefJastiper = dbJastiper.collection("orders").doc("order_100");

    await assertSucceeds(
      orderRefJastiper.update({
        status: "ACCEPTED",
        timestamp: "10:05",
      })
    );

    await assertSucceeds(
      orderRefJastiper.update({
        status: "SHOPPING",
        timestamp: "10:15",
      })
    );
  });

  it("denies unauthorized student from reading another buyer's order", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("orders").doc("order_200").set({
        id: "order_200",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Item",
        quantity: 1,
        status: "PENDING",
        dropOffLocation: "SBH",
      });
    });

    const dbExternal = testEnv.authenticatedContext(externalAuth.uid, { email: externalAuth.email }).firestore();
    await assertFails(dbExternal.collection("orders").doc("order_200").get());
  });

  it("denies invalid order status transition directly from PENDING to COMPLETED", async () => {
    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const orderRef = dbJastiper.collection("orders").doc("order_300");

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("orders").doc("order_300").set({
        id: "order_300",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Item",
        quantity: 1,
        status: "PENDING",
        dropOffLocation: "SBH",
      });
    });

    await assertFails(
      orderRef.update({
        status: "COMPLETED",
        handoverConfirmedByJastiper: true,
        completedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "10:30",
      })
    );
  });

  it("denies unauthorized non-participant from posting message to conversation", async () => {
    const dbExternal = testEnv.authenticatedContext(externalAuth.uid, { email: externalAuth.email }).firestore();

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("conversations").doc("conv_1_2").set({
        id: "conv_1_2",
        participantIds: ["student_1", "student_2"],
        latestMessage: "Hello",
        timestamp: "10:00",
      });
    });

    const msgRef = dbExternal.collection("conversations").doc("conv_1_2").collection("messages").doc("msg_hack");
    await assertFails(
      msgRef.set({
        id: "msg_hack",
        conversationId: "conv_1_2",
        senderId: externalAuth.uid,
        receiverId: studentAuth.uid,
        text: "Unauthorized injection",
      })
    );
  });

  it("denies user from spoofing another user's GPS location document", async () => {
    const db = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const locRef = db.collection("jastiper_locations").doc(studentAuth.uid);

    await assertFails(
      locRef.set({
        userId: studentAuth.uid,
        displayName: "Spoofed User",
        latitude: -6.3156,
        longitude: 107.1706,
        isSharingLocation: true,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
  });

  it("denies modifying immutable order identity fields (buyerId, jastiperId)", async () => {
    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const orderRef = dbJastiper.collection("orders").doc("order_400");

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("orders").doc("order_400").set({
        id: "order_400",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Item",
        quantity: 1,
        status: "PENDING",
        dropOffLocation: "SBH",
      });
    });

    await assertFails(
      orderRef.update({
        buyerId: "hacked_buyer",
      })
    );
  });

  // =========================================================================
  // PHASE 4.12 — ORDER HANDOVER, ARCHIVING & IMMUTABLE FEE TESTS
  // =========================================================================

  it("allows assigned jastiper handover READY -> COMPLETED and buyer receipt confirmation archiving", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("orders").doc("order_handover_1").set({
        id: "order_handover_1",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Ramen Cup",
        quantity: 1,
        status: "READY",
        dropOffLocation: "SBH",
        jastipFee: "Rp 7.500",
        jastipFeeAmount: 7500,
        isArchived: false,
        isConfirmedByBuyer: false,
        handoverConfirmedByJastiper: false,
        handoverConfirmedByBuyer: false,
        receivedConfirmedBy: null,
      });
    });

    const dbBuyer = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();

    // Buyer cannot trigger Jastiper handover
    await assertFails(
      dbBuyer.collection("orders").doc("order_handover_1").update({
        status: "COMPLETED",
        handoverConfirmedByJastiper: true,
        completedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "11:00",
      })
    );

    // Assigned Jastiper marks READY -> COMPLETED
    await assertSucceeds(
      dbJastiper.collection("orders").doc("order_handover_1").update({
        status: "COMPLETED",
        handoverConfirmedByJastiper: true,
        completedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "11:01",
      })
    );

    // Jastiper cannot forge Buyer receipt confirmation
    await assertFails(
      dbJastiper.collection("orders").doc("order_handover_1").update({
        isConfirmedByBuyer: true,
        handoverConfirmedByBuyer: true,
        receivedConfirmedBy: studentAuth.uid,
        isArchived: true,
        archivedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "11:02",
      })
    );

    // Buyer confirms receipt -> order becomes archived
    await assertSucceeds(
      dbBuyer.collection("orders").doc("order_handover_1").update({
        isConfirmedByBuyer: true,
        handoverConfirmedByBuyer: true,
        receivedConfirmedBy: studentAuth.uid,
        isArchived: true,
        archivedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "11:03",
      })
    );

    // Double confirmation or further updates after archiving are blocked
    await assertFails(
      dbBuyer.collection("orders").doc("order_handover_1").update({
        isConfirmedByBuyer: true,
        handoverConfirmedByBuyer: true,
        receivedConfirmedBy: studentAuth.uid,
        isArchived: true,
        archivedAt: firebase.firestore.FieldValue.serverTimestamp(),
        timestamp: "11:04",
      })
    );

    // Neither Buyer, Jastiper, nor outsider can hard-delete an order
    await assertFails(dbBuyer.collection("orders").doc("order_handover_1").delete());
    await assertFails(dbJastiper.collection("orders").doc("order_handover_1").delete());
  });

  it("denies mutating archived, cancelled, or rejected orders and protects immutable jastipFee snapshot", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      const adminDb = context.firestore();
      await adminDb.collection("orders").doc("order_cancelled").set({
        id: "order_cancelled",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Croissant",
        quantity: 1,
        status: "CANCELLED",
        dropOffLocation: "SBH",
        jastipFee: "Rp 5.000",
        jastipFeeAmount: 5000,
      });

      await adminDb.collection("orders").doc("order_accepted_fee").set({
        id: "order_accepted_fee",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_1",
        destinationName: "AEON Mall Deltamas",
        itemName: "Croissant",
        quantity: 1,
        status: "ACCEPTED",
        dropOffLocation: "SBH",
        jastipFee: "Rp 5.000",
        jastipFeeAmount: 5000,
      });
    });

    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();

    // Cancelled order cannot be updated
    await assertFails(
      dbJastiper.collection("orders").doc("order_cancelled").update({
        status: "ACCEPTED",
        timestamp: "12:00",
      })
    );

    // Mutating snapshotted jastipFee / jastipFeeAmount on existing order is denied
    await assertFails(
      dbJastiper.collection("orders").doc("order_accepted_fee").update({
        jastipFee: "Rp 20.000",
        jastipFeeAmount: 20000,
        status: "SHOPPING",
        timestamp: "12:05",
      })
    );
  });

  // =========================================================================
  // PHASE 4.12 — PROFILE SETTINGS, FEE VALIDATION & QRIS PRIVACY TESTS
  // =========================================================================

  it("allows owner to update profile photoUrl and valid jastip fee, rejects invalid fee or qrisImageUrl on user doc", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("users").doc(studentAuth.uid).set({
        id: studentAuth.uid,
        fullName: "Fayruz Novarendi",
        studentEmail: studentAuth.email,
        currentMode: "JASTIPER",
        defaultDropOff: "SBH",
        defaultJastipFee: "Rp 5.000",
        defaultJastipFeeAmount: 5000,
        hasQris: false,
      });
    });

    const dbOwner = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const dbOther = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();

    await assertSucceeds(
      dbOwner.collection("users").doc(studentAuth.uid).update({
        photoUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/avatar.jpg?alt=media",
        defaultJastipFee: "Rp 10.000",
        defaultJastipFeeAmount: 10000,
        hasQris: true,
      })
    );

    // Negative fee rejected
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).update({
        defaultJastipFeeAmount: -100,
      })
    );

    // Above 500,000 limit rejected
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).update({
        defaultJastipFeeAmount: 500001,
      })
    );

    // Sensitive qrisImageUrl must NOT be stored in /users/{uid}
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).update({
        qrisImageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/qris.jpg",
      })
    );

    // Another user cannot edit owner's profile settings
    await assertFails(
      dbOther.collection("users").doc(studentAuth.uid).update({
        photoUrl: "https://evil.example/avatar.jpg",
      })
    );
  });

  it("enforces order-gated access on /jastiper_qris/{jastiperId}", async () => {
    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();
    const dbBuyer = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const dbStranger = testEnv.authenticatedContext(studentAuth3.uid, { email: studentAuth3.email }).firestore();

    // Jastiper writes their QRIS doc
    await assertSucceeds(
      dbJastiper.collection("jastiper_qris").doc(studentAuth2.uid).set({
        jastiperId: studentAuth2.uid,
        qrisImageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/qris_token.jpg?alt=media",
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );

    // Owner can read own QRIS; listing collection is forbidden; stranger without order cannot read
    await assertSucceeds(dbJastiper.collection("jastiper_qris").doc(studentAuth2.uid).get());
    await assertFails(dbJastiper.collection("jastiper_qris").get());
    await assertFails(dbStranger.collection("jastiper_qris").doc(studentAuth2.uid).get());
    await assertFails(dbBuyer.collection("jastiper_qris").doc(studentAuth2.uid).get());

    // Seed verified order between Buyer (student_1) and Jastiper (student_2)
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("orders").doc("order_qris_1").set({
        id: "order_qris_1",
        buyerId: studentAuth.uid,
        jastiperId: studentAuth2.uid,
        tripId: "trip_qris",
        destinationName: "AEON Mall",
        itemName: "Matcha",
        quantity: 1,
        status: "SHOPPING",
        dropOffLocation: "SBH",
      });
    });

    // Stranger cannot forge an authorized_buyers grant referencing student_1's order
    await assertFails(
      dbStranger
        .collection("jastiper_qris")
        .doc(studentAuth2.uid)
        .collection("authorized_buyers")
        .doc(studentAuth3.uid)
        .set({
          buyerId: studentAuth3.uid,
          jastiperId: studentAuth2.uid,
          orderId: "order_qris_1",
          updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
        })
    );

    // Buyer with matching order creates authorized_buyers grant and fetches Jastiper's QRIS
    await assertSucceeds(
      dbBuyer
        .collection("jastiper_qris")
        .doc(studentAuth2.uid)
        .collection("authorized_buyers")
        .doc(studentAuth.uid)
        .set({
          buyerId: studentAuth.uid,
          jastiperId: studentAuth2.uid,
          orderId: "order_qris_1",
          updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
        })
    );

    await assertSucceeds(dbBuyer.collection("jastiper_qris").doc(studentAuth2.uid).get());
    await assertFails(dbStranger.collection("jastiper_qris").doc(studentAuth2.uid).get());
  });

  // =========================================================================
  // PHASE 4.12 — FIREBASE STORAGE SECURITY RULES TESTS
  // =========================================================================

  it("enforces owner-only writes, campus-scoped profile reads, and owner-locked QRIS reads in Storage", async () => {
    const validPngBytes = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13]);

    const ownerStorage = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).storage();
    const otherStorage = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).storage();
    const gmailStorage = testEnv.authenticatedContext(gmailAuth.uid, { email: gmailAuth.email }).storage();

    // Owner uploads valid profile avatar
    await assertSucceeds(
      ownerStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).put(validPngBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );

    // Verified student can read avatar; non-campus Gmail cannot; other student cannot overwrite or delete
    await assertSucceeds(otherStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).getDownloadURL());
    await assertFails(gmailStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).getDownloadURL());
    await assertFails(
      otherStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).put(validPngBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );
    await assertFails(otherStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).delete());

    // Invalid content-type rejected
    await assertFails(
      ownerStorage.ref(`users/${studentAuth.uid}/profile/bad.pdf`).put(validPngBytes, {
        contentType: "application/pdf",
      }).then((t) => t)
    );

    // Owner uploads QRIS; owner can read direct storage ref, other student cannot read raw QRIS storage path
    await assertSucceeds(
      ownerStorage.ref(`users/${studentAuth.uid}/qris/qris.jpg`).put(validPngBytes, {
        contentType: "image/png",
      }).then((t) => t)
    );
    await assertSucceeds(ownerStorage.ref(`users/${studentAuth.uid}/qris/qris.jpg`).getDownloadURL());
    await assertFails(otherStorage.ref(`users/${studentAuth.uid}/qris/qris.jpg`).getDownloadURL());

    // Owner deletes own QRIS and avatar cleanly
    await assertSucceeds(ownerStorage.ref(`users/${studentAuth.uid}/qris/qris.jpg`).delete());
    await assertSucceeds(ownerStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).delete());
  });

  // =========================================================================
  // PHASE 4.13D — PROFILE PHOTO & QRIS UPLOAD VERIFICATION & ISOLATION
  // =========================================================================

  it("persists uploaded profile avatar in Storage and syncs photoUrl to /users/{uid}", async () => {
    const validJpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46, 0, 1]);
    const validWebpBytes = Buffer.from([
      0x52, 0x49, 0x46, 0x46, 0x10, 0, 0, 0, 0x57, 0x45, 0x42, 0x50, 0x56, 0x50, 0x38, 0x20,
    ]);

    const ownerCtx = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email });
    const otherCtx = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email });
    const ownerDb = ownerCtx.firestore();
    const otherDb = otherCtx.firestore();
    const ownerStorage = ownerCtx.storage();
    const otherStorage = otherCtx.storage();

    await ownerDb.collection("users").doc(studentAuth.uid).set({
      id: studentAuth.uid,
      fullName: "Fayruz Novarendi",
      studentEmail: studentAuth.email,
      currentMode: "BUYER",
      defaultDropOff: "SBH",
      defaultJastipFee: "Rp 5.000",
      defaultJastipFeeAmount: 5000,
      hasQris: false,
    });

    const avatarRef = ownerStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`);
    await assertSucceeds(avatarRef.put(validJpegBytes, { contentType: "image/jpeg" }).then((t) => t));
    // Overwrite existing avatar with WEBP succeeds
    await assertSucceeds(avatarRef.put(validWebpBytes, { contentType: "image/webp" }).then((t) => t));

    const downloadUrl = await assertSucceeds(avatarRef.getDownloadURL());
    if (!downloadUrl || !downloadUrl.includes("avatar.jpg")) {
      throw new Error(`Expected valid downloadUrl containing avatar.jpg, got ${downloadUrl}`);
    }

    // URL saved to Firestore user document and readable by verified peers
    await assertSucceeds(
      ownerDb.collection("users").doc(studentAuth.uid).update({
        photoUrl: downloadUrl,
      })
    );
    const otherUserSnap = await assertSucceeds(otherDb.collection("users").doc(studentAuth.uid).get());
    if (otherUserSnap.data().photoUrl !== downloadUrl) {
      throw new Error("Expected peer student to read updated photoUrl from Firestore");
    }

    // Another user cannot write to owner's profile Storage path or overwrite owner's user doc photoUrl
    await assertFails(
      otherStorage.ref(`users/${studentAuth.uid}/profile/avatar.jpg`).put(validJpegBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );
    await assertFails(
      otherDb.collection("users").doc(studentAuth.uid).update({
        photoUrl: "https://evil.example/fake.jpg",
      })
    );
  });

  it("enforces file size <= 5MB and image MIME types, plus strict QRIS Storage & Firestore access control", async () => {
    const validJpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46, 0, 1]);
    const oversizedBytes = Buffer.alloc(5 * 1024 * 1024 + 1024, 0x11);

    const jastiperCtx = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email });
    const unauthorizedCtx = testEnv.authenticatedContext(studentAuth3.uid, { email: studentAuth3.email });
    const unauthCtx = testEnv.unauthenticatedContext();

    const jastiperStorage = jastiperCtx.storage();
    const jastiperDb = jastiperCtx.firestore();
    const unauthorizedStorage = unauthorizedCtx.storage();
    const unauthorizedDb = unauthorizedCtx.firestore();

    await jastiperDb.collection("users").doc(studentAuth2.uid).set({
      id: studentAuth2.uid,
      fullName: "Nabila Maharani",
      studentEmail: studentAuth2.email,
      currentMode: "JASTIPER",
      defaultDropOff: "NBH",
      hasQris: false,
    });

    // Reject oversized (>5MB) and non-image MIME types
    await assertFails(
      jastiperStorage.ref(`users/${studentAuth2.uid}/qris/qris.jpg`).put(oversizedBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );
    await assertFails(
      jastiperStorage.ref(`users/${studentAuth2.uid}/qris/qris.jpg`).put(validJpegBytes, {
        contentType: "image/gif",
      }).then((t) => t)
    );
    await assertFails(
      unauthCtx.storage().ref(`users/${studentAuth2.uid}/qris/qris.jpg`).put(validJpegBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );

    // Owner uploads QRIS to Storage, retrieves URL, and stores metadata in /jastiper_qris/{uid} + /users/{uid}.hasQris
    const qrisRef = jastiperStorage.ref(`users/${studentAuth2.uid}/qris/qris.jpg`);
    await assertSucceeds(qrisRef.put(validJpegBytes, { contentType: "image/jpeg" }).then((t) => t));
    const qrisDownloadUrl = await assertSucceeds(qrisRef.getDownloadURL());

    await assertSucceeds(
      jastiperDb.collection("jastiper_qris").doc(studentAuth2.uid).set({
        jastiperId: studentAuth2.uid,
        qrisImageUrl: qrisDownloadUrl,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
    await assertSucceeds(
      jastiperDb.collection("users").doc(studentAuth2.uid).update({
        hasQris: true,
      })
    );

    // Unauthorized account cannot access raw QRIS file in Storage or /jastiper_qris/{uid} in Firestore
    await assertFails(unauthorizedStorage.ref(`users/${studentAuth2.uid}/qris/qris.jpg`).getDownloadURL());
    await assertFails(unauthorizedStorage.ref(`users/${studentAuth2.uid}/qris/qris.jpg`).delete());
    await assertFails(unauthorizedDb.collection("jastiper_qris").doc(studentAuth2.uid).get());
  });

  // =========================================================================
  // PHASE 4.13 — PRIVATE USER ADDRESSES & ORDER ADDRESS SNAPSHOT RULES
  // =========================================================================

  it("enforces owner-only CRUD on /users/{userId}/addresses and validates coordinates/fields", async () => {
    const dbOwner = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const dbOther = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();

    const addrRef = dbOwner.collection("users").doc(studentAuth.uid).collection("addresses").doc("addr_kos_1");

    // Owner creates valid non-dorm address with GPS coordinates
    await assertSucceeds(
      addrRef.set({
        id: "addr_kos_1",
        userId: studentAuth.uid,
        label: "Kos Melati Cikarang",
        recipientName: "Fayruz Novarendi",
        phoneNumber: "081234567890",
        fullAddress: "Jl. Ki Hajar Dewantara No. 18, Kamar 4",
        landmark: "Sebelah Alfamart Jababeka",
        latitude: -6.3156,
        longitude: 107.1706,
        isPrimary: true,
        updatedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );

    // Owner can read, list, update own addresses
    await assertSucceeds(addrRef.get());
    await assertSucceeds(dbOwner.collection("users").doc(studentAuth.uid).collection("addresses").get());
    await assertSucceeds(
      addrRef.update({
        landmark: "Gerbang Putih Lantai 2",
      })
    );

    // Other verified student CANNOT read, list, create, update, or delete owner's addresses
    const otherTargetRef = dbOther.collection("users").doc(studentAuth.uid).collection("addresses").doc("addr_kos_1");
    await assertFails(otherTargetRef.get());
    await assertFails(dbOther.collection("users").doc(studentAuth.uid).collection("addresses").get());
    await assertFails(otherTargetRef.update({ label: "Hijacked" }));
    await assertFails(otherTargetRef.delete());
    await assertFails(
      dbOther.collection("users").doc(studentAuth.uid).collection("addresses").doc("addr_hack").set({
        id: "addr_hack",
        userId: studentAuth.uid,
        label: "Fake",
        recipientName: "Hacker",
        phoneNumber: "081234567890",
        fullAddress: "Fake Street 1",
        isPrimary: false,
      })
    );

    // Invalid coordinates (lat > 90) or short phone or blank label fail validation
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).collection("addresses").doc("addr_bad_lat").set({
        id: "addr_bad_lat",
        userId: studentAuth.uid,
        label: "Kos Error",
        recipientName: "Fayruz",
        phoneNumber: "081234567890",
        fullAddress: "Jl. Test",
        latitude: 95.0,
        longitude: 107.1706,
        isPrimary: false,
      })
    );
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).collection("addresses").doc("addr_bad_phone").set({
        id: "addr_bad_phone",
        userId: studentAuth.uid,
        label: "Kos Phone Pendek",
        recipientName: "Fayruz",
        phoneNumber: "123",
        fullAddress: "Jl. Test",
        isPrimary: false,
      })
    );

    // Owner deletes own address cleanly
    await assertSucceeds(addrRef.delete());
  });

  it("allows CUSTOM dropOffLocation with deliveryAddress snapshot on order create and locks snapshot immutable on update", async () => {
    const dbBuyer = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const dbJastiper = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email }).firestore();

    const orderRef = dbBuyer.collection("orders").doc("order_addr_snap_1");
    const snapshot = {
      addressId: "addr_kos_1",
      label: "Apartemen Paviliun",
      recipientName: "Fayruz Novarendi",
      phoneNumber: "081234567890",
      fullAddress: "Tower B Unit 1108, Cikarang Utara",
      landmark: "Lobi Selatan",
      latitude: -6.314,
      longitude: 107.169,
    };

    await assertSucceeds(
      orderRef.set({
        id: "order_addr_snap_1",
        buyerId: studentAuth.uid,
        buyerName: "Fayruz",
        jastiperId: studentAuth2.uid,
        jastiperName: "Nabila",
        tripId: "trip_snap_1",
        destinationName: "AEON Mall",
        itemName: "Ramen Cup",
        quantity: 2,
        status: "PENDING",
        dropOffLocation: "CUSTOM",
        deliveryPoint: "Apartemen Paviliun · Tower B Unit 1108, Cikarang Utara",
        deliveryAddress: snapshot,
        isArchived: false,
        isConfirmedByBuyer: false,
        handoverConfirmedByJastiper: false,
        handoverConfirmedByBuyer: false,
      })
    );

    // Assigned Jastiper can accept the order normally
    const orderDocRef = dbJastiper.collection("orders").doc("order_addr_snap_1");
    await assertSucceeds(orderDocRef.update({ status: "ACCEPTED" }));

    // Neither Jastiper nor Buyer can mutate the deliveryAddress snapshot, deliveryPoint, or dropOffLocation while active
    await assertFails(
      orderDocRef.update({
        deliveryAddress: {
          ...snapshot,
          fullAddress: "Tampered Address",
        },
      })
    );
    await assertFails(
      orderDocRef.update({
        dropOffLocation: "SBH",
      })
    );
    await assertFails(
      orderDocRef.update({
        deliveryPoint: "Tampered Point",
      })
    );

    // Remaining lifecycle progression with deliveryAddress snapshot must succeed cleanly
    await assertSucceeds(orderDocRef.update({ status: "SHOPPING" }));
    await assertSucceeds(orderDocRef.update({ status: "READY" }));
    await assertSucceeds(
      orderDocRef.update({
        status: "COMPLETED",
        handoverConfirmedByJastiper: true,
        completedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
    await assertSucceeds(
      dbBuyer.collection("orders").doc("order_addr_snap_1").update({
        isConfirmedByBuyer: true,
        handoverConfirmedByBuyer: true,
        receivedConfirmedBy: studentAuth.uid,
        isArchived: true,
        archivedAt: firebase.firestore.FieldValue.serverTimestamp(),
      })
    );
  });

  it("enforces canonical isPrimary schema (rejecting legacy isDefault), preserves sibling addresses, and rejects CUSTOM on /users/{uid}.defaultDropOff", async () => {
    const dbOwner = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email }).firestore();
    const addressesCol = dbOwner.collection("users").doc(studentAuth.uid).collection("addresses");

    // Reject legacy isDefault field on address create
    await assertFails(
      addressesCol.doc("addr_legacy_rejected").set({
        id: "addr_legacy_rejected",
        userId: studentAuth.uid,
        label: "Kos Legacy",
        recipientName: "Fayruz",
        phoneNumber: "081234567890",
        fullAddress: "Jl. Legacy No. 1",
        isDefault: true,
      })
    );

    // Reject missing isPrimary
    await assertFails(
      addressesCol.doc("addr_missing_primary").set({
        id: "addr_missing_primary",
        userId: studentAuth.uid,
        label: "Kos Missing Bool",
        recipientName: "Fayruz",
        phoneNumber: "081234567890",
        fullAddress: "Jl. Test No. 2",
      })
    );

    // Create first primary address, add second primary address, demote first -> both persist intact
    await assertSucceeds(
      addressesCol.doc("addr_first").set({
        id: "addr_first",
        userId: studentAuth.uid,
        label: "Kos Satu",
        recipientName: "Fayruz",
        phoneNumber: "081234567890",
        fullAddress: "Jl. Satu No. 1",
        isPrimary: true,
      })
    );
    await assertSucceeds(
      addressesCol.doc("addr_second").set({
        id: "addr_second",
        userId: studentAuth.uid,
        label: "Kos Dua",
        recipientName: "Fayruz",
        phoneNumber: "081234567891",
        fullAddress: "Jl. Dua No. 2",
        isPrimary: true,
      })
    );
    await assertSucceeds(
      addressesCol.doc("addr_first").update({
        isPrimary: false,
      })
    );

    const allAddressesSnap = await assertSucceeds(addressesCol.get());
    assert.strictEqual(allAddressesSnap.size, 2);

    // /users/{uid}.defaultDropOff must remain strictly dorm values and reject CUSTOM
    await assertFails(
      dbOwner.collection("users").doc(studentAuth.uid).set({
        id: studentAuth.uid,
        fullName: "Fayruz",
        studentEmail: studentAuth.email,
        currentMode: "BUYER",
        defaultDropOff: "CUSTOM",
      })
    );
  });

  // =========================================================================
  // PHASE 4.13F — CHAT PRODUCT/RECEIPT IMAGE UPLOAD & CONVERSATION SECURITY
  // =========================================================================

  it("allows conversation participants (Buyer <-> Jastiper) to upload/read chat images in Storage & Firestore while blocking outsiders", async () => {
    const validJpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46, 0, 1]);
    const validPngBytes = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13]);

    // Seed active conversation between Buyer (student_1) and Jastiper (student_2)
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("conversations").doc("conv_1_2").set({
        id: "conv_1_2",
        participantIds: [studentAuth.uid, studentAuth2.uid],
        latestMessage: "Siap kak",
        timestamp: "10:00",
      });
    });

    const buyerCtx = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email });
    const jastiperCtx = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email });
    const outsiderCtx = testEnv.authenticatedContext(studentAuth3.uid, { email: studentAuth3.email });
    const gmailCtx = testEnv.authenticatedContext(gmailAuth.uid, { email: gmailAuth.email });

    const buyerDb = buyerCtx.firestore();
    const jastiperDb = jastiperCtx.firestore();
    const outsiderDb = outsiderCtx.firestore();

    const buyerStorage = buyerCtx.storage();
    const jastiperStorage = jastiperCtx.storage();
    const outsiderStorage = outsiderCtx.storage();
    const gmailStorage = gmailCtx.storage();

    // 1. Buyer uploads product photo to Storage and sends canonical IMAGE message
    const buyerMsgId = "img_buyer_1001";
    const buyerStoragePath = `conversations/conv_1_2/images/${buyerMsgId}.jpg`;
    const buyerImageRef = buyerStorage.ref(buyerStoragePath);
    await assertSucceeds(
      buyerImageRef.put(validJpegBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth.uid },
      }).then((t) => t)
    );
    const buyerImageUrl = await assertSucceeds(buyerImageRef.getDownloadURL());
    assert(buyerImageUrl && buyerImageUrl.includes(buyerMsgId), "Expected valid buyer chat image download URL");

    await assertSucceeds(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc(buyerMsgId).set({
        id: buyerMsgId,
        messageId: buyerMsgId,
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        senderName: "Fayruz Novarendi",
        text: "Ini produknya ya kak",
        timestamp: "10:05",
        timestampEpoch: 1730000005000,
        createdAt: 1730000005000,
        messageType: "IMAGE",
        imageUrl: buyerImageUrl,
        storagePath: buyerStoragePath,
        status: "SENT",
      })
    );

    // 2. Jastiper reads Buyer's Firestore IMAGE message and Storage image file
    const jastiperReadMsg = await assertSucceeds(
      jastiperDb.collection("conversations").doc("conv_1_2").collection("messages").doc(buyerMsgId).get()
    );
    assert.strictEqual(jastiperReadMsg.data().messageType, "IMAGE");
    assert.strictEqual(jastiperReadMsg.data().imageUrl, buyerImageUrl);
    await assertSucceeds(jastiperStorage.ref(buyerStoragePath).getDownloadURL());

    // 3. Jastiper uploads receipt photo to Storage and sends canonical IMAGE message to Buyer
    const jastiperMsgId = "img_jastiper_1002";
    const jastiperStoragePath = `conversations/conv_1_2/images/${jastiperMsgId}.jpg`;
    const jastiperImageRef = jastiperStorage.ref(jastiperStoragePath);
    await assertSucceeds(
      jastiperImageRef.put(validPngBytes, {
        contentType: "image/png",
        customMetadata: { senderId: studentAuth2.uid },
      }).then((t) => t)
    );
    const jastiperImageUrl = await assertSucceeds(jastiperImageRef.getDownloadURL());

    await assertSucceeds(
      jastiperDb.collection("conversations").doc("conv_1_2").collection("messages").doc(jastiperMsgId).set({
        id: jastiperMsgId,
        messageId: jastiperMsgId,
        conversationId: "conv_1_2",
        senderId: studentAuth2.uid,
        receiverId: studentAuth.uid,
        senderName: "Nabila Maharani",
        text: "Ini struk pembelian",
        timestamp: "10:10",
        timestampEpoch: 1730000010000,
        createdAt: 1730000010000,
        messageType: "IMAGE",
        imageUrl: jastiperImageUrl,
        storagePath: jastiperStoragePath,
        status: "SENT",
      })
    );

    // Buyer reads Jastiper's Firestore IMAGE message and Storage image file
    const buyerReadMsg = await assertSucceeds(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc(jastiperMsgId).get()
    );
    assert.strictEqual(buyerReadMsg.data().imageUrl, jastiperImageUrl);
    await assertSucceeds(buyerStorage.ref(jastiperStoragePath).getDownloadURL());

    // 4. Outsider student & Gmail account cannot upload, read, overwrite, or delete chat images
    await assertFails(outsiderStorage.ref(buyerStoragePath).getDownloadURL());
    await assertFails(gmailStorage.ref(buyerStoragePath).getDownloadURL());
    await assertFails(
      outsiderStorage.ref("conversations/conv_1_2/images/hack.jpg").put(validJpegBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth3.uid },
      }).then((t) => t)
    );
    await assertFails(outsiderStorage.ref(buyerStoragePath).delete());
    await assertFails(
      outsiderDb.collection("conversations").doc("conv_1_2").collection("messages").doc(buyerMsgId).get()
    );
  });

  it("rejects spoofed senderId, oversized/invalid chat image uploads, and malformed Firestore IMAGE messages", async () => {
    const validJpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46, 0, 1]);
    const oversizedBytes = Buffer.alloc(5 * 1024 * 1024 + 512, 0x22);

    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("conversations").doc("conv_1_2").set({
        id: "conv_1_2",
        participantIds: [studentAuth.uid, studentAuth2.uid],
        latestMessage: "Halo",
        timestamp: "10:00",
      });
    });

    const buyerCtx = testEnv.authenticatedContext(studentAuth.uid, { email: studentAuth.email });
    const jastiperCtx = testEnv.authenticatedContext(studentAuth2.uid, { email: studentAuth2.email });
    const buyerDb = buyerCtx.firestore();
    const buyerStorage = buyerCtx.storage();
    const jastiperStorage = jastiperCtx.storage();

    // Reject oversized (>5MB) and invalid MIME types
    await assertFails(
      buyerStorage.ref("conversations/conv_1_2/images/img_big.jpg").put(oversizedBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth.uid },
      }).then((t) => t)
    );
    await assertFails(
      buyerStorage.ref("conversations/conv_1_2/images/img_pdf.jpg").put(validJpegBytes, {
        contentType: "application/pdf",
        customMetadata: { senderId: studentAuth.uid },
      }).then((t) => t)
    );
    await assertFails(
      buyerStorage.ref("conversations/conv_1_2/images/img_gif.jpg").put(validJpegBytes, {
        contentType: "image/gif",
        customMetadata: { senderId: studentAuth.uid },
      }).then((t) => t)
    );

    // Reject missing or spoofed senderId metadata in Storage
    await assertFails(
      buyerStorage.ref("conversations/conv_1_2/images/img_nometa.jpg").put(validJpegBytes, {
        contentType: "image/jpeg",
      }).then((t) => t)
    );
    await assertFails(
      buyerStorage.ref("conversations/conv_1_2/images/img_spoof.jpg").put(validJpegBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth2.uid },
      }).then((t) => t)
    );

    // Participant cannot overwrite/delete the other participant's uploaded Storage object
    await assertSucceeds(
      buyerStorage.ref("conversations/conv_1_2/images/img_owned.jpg").put(validJpegBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth.uid },
      }).then((t) => t)
    );
    await assertFails(
      jastiperStorage.ref("conversations/conv_1_2/images/img_owned.jpg").put(validJpegBytes, {
        contentType: "image/jpeg",
        customMetadata: { senderId: studentAuth2.uid },
      }).then((t) => t)
    );
    await assertFails(
      jastiperStorage.ref("conversations/conv_1_2/images/img_owned.jpg").delete()
    );

    // Firestore IMAGE validation: reject tampered storagePath, missing imageUrl, or non-SENT status
    await assertFails(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc("img_bad_path").set({
        id: "img_bad_path",
        messageId: "img_bad_path",
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "",
        createdAt: 1730000010000,
        messageType: "IMAGE",
        imageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/img_bad_path.jpg?alt=media",
        storagePath: "conversations/other_conv/images/img_bad_path.jpg",
        status: "SENT",
      })
    );
    await assertFails(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc("img_no_url").set({
        id: "img_no_url",
        messageId: "img_no_url",
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "",
        createdAt: 1730000010000,
        messageType: "IMAGE",
        imageUrl: "",
        storagePath: "conversations/conv_1_2/images/img_no_url.jpg",
        status: "SENT",
      })
    );
    await assertFails(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc("img_bad_status").set({
        id: "img_bad_status",
        messageId: "img_bad_status",
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "",
        createdAt: 1730000010000,
        messageType: "IMAGE",
        imageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/img_bad_status.jpg?alt=media",
        storagePath: "conversations/conv_1_2/images/img_bad_status.jpg",
        status: "UPLOADING",
      })
    );

    // Cloudinary IMAGE validation: valid participant atomic WriteBatch succeeds, mismatched Cloudinary messageId fails
    const cloudMsgId = "img_cloud_valid_1";
    const validBatch = buyerDb.batch();
    validBatch.set(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc(cloudMsgId),
      {
        id: cloudMsgId,
        messageId: cloudMsgId,
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "Foto Cloudinary valid",
        createdAt: 1730000020000,
        messageType: "IMAGE",
        imageUrl: "https://res.cloudinary.com/eus77ztk/image/upload/v1/chat.jpg",
        storagePath: `cloudinary://eus77ztk/jastipu/chat_${cloudMsgId}`,
        status: "SENT",
      }
    );
    validBatch.update(buyerDb.collection("conversations").doc("conv_1_2"), {
      latestMessage: "📷 Foto Cloudinary valid",
      lastSenderId: studentAuth.uid,
      timestamp: "10:15",
      [`unreadCounts.${studentAuth2.uid}`]: 1,
    });
    await assertSucceeds(validBatch.commit());

    await assertFails(
      buyerDb.collection("conversations").doc("conv_1_2").collection("messages").doc("img_cloud_tampered").set({
        id: "img_cloud_tampered",
        messageId: "img_cloud_tampered",
        conversationId: "conv_1_2",
        senderId: studentAuth.uid,
        receiverId: studentAuth2.uid,
        text: "",
        createdAt: 1730000025000,
        messageType: "IMAGE",
        imageUrl: "https://res.cloudinary.com/eus77ztk/image/upload/v1/chat.jpg",
        storagePath: "cloudinary://eus77ztk/jastipu/chat_wrong_id",
        status: "SENT",
      })
    );
  });
});
