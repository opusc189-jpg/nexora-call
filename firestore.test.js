const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_123";
const BOB = "bob_uid_456";
const EVE = "eve_uid_789";
const CHAT_ID = `${ALICE}_${BOB}`;

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("public_profiles").doc(ALICE).get());
  await assertFails(unauth.collection("chats").where("participants", "array-contains", ALICE).get());
  await assertFails(unauth.collection("calls").where("participants", "array-contains", ALICE).get());
});

test("Private user PII (email) is strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      email: "alice@example.com",
      displayName: "Alice",
      username: "alice_dev",
      about: "Available on Nexora",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      username: "alice_dev",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Public profiles allow bounded discovery without PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      username: "alice_dev",
      online: true,
      lastSeenVisibility: "everyone",
      onlineVisibility: true,
      photoVisibility: "everyone",
      aboutVisibility: "everyone",
      readReceiptsEnabled: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("public_profiles").limit(20).get());
  await assertFails(bobDb.collection("public_profiles").get());
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chats and messages enforce participant isolation and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).set({
      participants: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice_dev", [BOB]: "bob_dev" },
      participantPhotos: { [ALICE]: "", [BOB]: "" },
      lastMessageText: "Hey Bob!",
      lastMessageType: "text",
      lastMessageSenderId: ALICE,
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 1 },
      typing: { [ALICE]: false, [BOB]: false },
      pinnedBy: [],
      archivedBy: [],
      mutedBy: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").set({
      chatId: CHAT_ID,
      participants: [ALICE, BOB],
      senderId: ALICE,
      recipientId: BOB,
      type: "text",
      text: "Hey Bob!",
      status: "sent",
      forwarded: false,
      deletedForAll: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered participant queries succeed for Alice & Bob
  await assertSucceeds(aliceDb.collection("chats").where("participants", "array-contains", ALICE).get());
  await assertSucceeds(bobDb.collection("chats").doc(CHAT_ID).collection("messages").where("participants", "array-contains", BOB).get());

  // Unfiltered query & outsider access fail
  await assertFails(aliceDb.collection("chats").get());
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).get());
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").get());

  // Recipient can mark message read, sender can delete text
  await assertSucceeds(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      status: "read",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      text: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("WebRTC calls and ICE candidates enforce participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE,
      callerName: "Alice",
      callerUsername: "alice_dev",
      calleeId: BOB,
      calleeName: "Bob",
      calleeUsername: "bob_dev",
      participants: [ALICE, BOB],
      callType: "video",
      status: "ringing",
      offerSdp: "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n",
      offerType: "offer",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      senderId: ALICE,
      participants: [ALICE, BOB],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 50000 typ host",
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      answerSdp: "v=0\r\no=- 2 2 IN IP4 127.0.0.1\r\n",
      answerType: "answer",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(eveDb.collection("calls").doc("call_1").get());
  await assertFails(eveDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").get());
});

test("Future timestamp tampering is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const future = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      username: "alice_dev",
      createdAt: future,
      updatedAt: future,
    })
  );
});
