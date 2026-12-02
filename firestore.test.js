const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const MALLORY_UID = "mallory_uid_003";
const ROOM_ID = "room_alpha_123";
const INVITE_CODE = "K7P9M4X2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedPairedRoom() {
  const ts = pastDate(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("rooms").doc(ROOM_ID).set({
      createdBy: ALICE_UID,
      inviteCode: INVITE_CODE,
      joinCodeProof: INVITE_CODE,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      typingMap: { [ALICE_UID]: false, [BOB_UID]: false },
      onlineMap: { [ALICE_UID]: true, [BOB_UID]: true },
      status: "paired",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_ID).get());
  await assertFails(unauthDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_ID).collection("messages").get());
});

test("User profiles enforce owner-only PII isolation and reject shadow fields & list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      bio: "Hello!",
      activeRoomId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can read and partially update own profile
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice M.",
      updatedAt: pastDate(1000),
    })
  );

  // Reject list on users, cross-user get, immutable createdAt change, and ghost field
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Private two-user room creation, invite code join, and 3rd user blocking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const ts = pastDate(10000);

  // Alice creates waiting room and invite code
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).set({
      createdBy: ALICE_UID,
      inviteCode: INVITE_CODE,
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      typingMap: { [ALICE_UID]: false },
      onlineMap: { [ALICE_UID]: true },
      status: "waiting",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("inviteCodes").doc(INVITE_CODE).set({
      roomId: ROOM_ID,
      createdBy: ALICE_UID,
      active: true,
      createdAt: ts,
    })
  );

  // Invite codes cannot be listed
  await assertFails(malloryDb.collection("inviteCodes").get());

  // Mallory cannot join with wrong code proof
  await assertFails(
    malloryDb.collection("rooms").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, MALLORY_UID],
      memberNames: { [ALICE_UID]: "Alice", [MALLORY_UID]: "Mallory" },
      typingMap: { [ALICE_UID]: false, [MALLORY_UID]: false },
      onlineMap: { [ALICE_UID]: true, [MALLORY_UID]: true },
      status: "paired",
      joinCodeProof: "WRONGCOD",
      updatedAt: pastDate(2000),
    })
  );

  // Bob looks up exact invite code and joins room with valid joinCodeProof
  await assertSucceeds(bobDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      typingMap: { [ALICE_UID]: false, [BOB_UID]: false },
      onlineMap: { [ALICE_UID]: true, [BOB_UID]: true },
      status: "paired",
      joinCodeProof: INVITE_CODE,
      updatedAt: pastDate(2000),
    })
  );

  // Bob marks invite code inactive
  await assertSucceeds(
    bobDb.collection("inviteCodes").doc(INVITE_CODE).update({ active: false })
  );

  // Mallory CANNOT join a paired room even with the invite code (3rd user strictly blocked)
  await assertFails(
    malloryDb.collection("rooms").doc(ROOM_ID).update({
      memberUids: [ALICE_UID, BOB_UID, MALLORY_UID],
      status: "paired",
      joinCodeProof: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(malloryDb.collection("rooms").doc(ROOM_ID).get());

  // Scoped room list query succeeds for Alice & Bob; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("rooms").get());
});

test("Real-time chat messages enforce room membership, own-delete only, and reject future timestamps", async () => {
  await seedPairedRoom();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const ts = pastDate(3000);

  // Alice sends message
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hey there!",
      type: "text",
      memberUids: [ALICE_UID, BOB_UID],
      readBy: [ALICE_UID],
      savedToMemories: false,
      createdAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_future").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Future",
      type: "text",
      memberUids: [ALICE_UID, BOB_UID],
      readBy: [ALICE_UID],
      savedToMemories: false,
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Bob can list messages with memberUids filter and mark message read
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .doc(ROOM_ID)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").update({
      readBy: [ALICE_UID, BOB_UID],
    })
  );

  // Bob CANNOT delete Alice's message; Alice CAN delete her own message
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").delete()
  );
  // Mallory cannot read or send messages
  await assertFails(
    malloryDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    malloryDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_bad").set({
      senderId: MALLORY_UID,
      senderName: "Mallory",
      text: "Intruder",
      type: "text",
      memberUids: [MALLORY_UID],
      readBy: [MALLORY_UID],
      savedToMemories: false,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("messages").doc("msg_1").delete()
  );
});

test("Letters isolate private drafts to sender and allow opening sent letters", async () => {
  await seedPairedRoom();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  // Alice saves private draft (memberUids = [ALICE_UID])
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("letter_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      receiverId: "",
      title: "Secret Draft",
      content: "Work in progress...",
      status: "draft",
      opened: false,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob CANNOT read Alice's draft
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("letter_1").get()
  );

  // Alice sends the draft to Bob
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("letter_1").update({
      status: "sent",
      receiverId: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob can now read and mark opened
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("letter_1").get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("letters").doc("letter_1").update({
      opened: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Memories, Daily Questions, Shared Items, Games, and Call Signals enforce membership", async () => {
  await seedPairedRoom();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const ts = pastDate(4000);

  // Memory
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("memories").doc("mem_1").set({
      title: "First Stargazing",
      description: "Clear night sky by the lake",
      memoryDate: "2026-12-02",
      createdBy: ALICE_UID,
      createdByName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );
  await assertFails(
    malloryDb.collection("rooms").doc(ROOM_ID).collection("memories").doc("mem_1").get()
  );

  // Daily Question
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("dailyQuestions").doc("2026-12-02").set({
      dateKey: "2026-12-02",
      question: "What small moment made you smile today?",
      answers: { [ALICE_UID]: "Morning coffee together." },
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("dailyQuestions").doc("2026-12-02").update({
      answers: { [ALICE_UID]: "Morning coffee together.", [BOB_UID]: "Your text at noon." },
      updatedAt: pastDate(1000),
    })
  );

  // Shared Space Item
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("sharedItems").doc("item_1").set({
      kind: "todo",
      title: "Plan weekend hike",
      content: "Bring snacks and thermos",
      completed: false,
      eventDateMs: 0,
      updatedBy: ALICE_UID,
      updatedByName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("sharedItems").doc("item_1").update({
      completed: true,
      updatedBy: BOB_UID,
      updatedByName: "Bob",
      updatedAt: pastDate(1000),
    })
  );

  // Game Session
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("gameSessions").doc("game_1").set({
      gameType: "would_you_rather",
      prompt: "Cozy cabin in the mountains or sunset beach house?",
      optionA: "Cozy mountain cabin",
      optionB: "Sunset beach house",
      responses: { [ALICE_UID]: "Cozy mountain cabin" },
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Call Signal
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_ID).collection("callSignals").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      callType: "audio",
      status: "ringing",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_ID).collection("callSignals").doc("call_1").update({
      status: "ended",
      updatedAt: pastDate(1000),
    })
  );
  // Terminal call signal cannot be reopened
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_ID).collection("callSignals").doc("call_1").update({
      status: "accepted",
      updatedAt: pastDate(500),
    })
  );
});
