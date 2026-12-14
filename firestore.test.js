const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "gen-lang-client-0251355389";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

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

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore();
}

function unauthDb() {
  return testEnv.unauthenticatedContext().firestore();
}

test("unauthenticated users cannot read or write any path", async () => {
  const db = unauthDb();
  const now = new Date(Date.now() - 1000);

  await assertFails(db.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(db.doc(`users/${ALICE_UID}/chats/c1`).get());
  await assertFails(db.doc("other/doc1").get());
});

test("user profile CRUD enforces owner scope, immutable fields, and timestamp bounds", async () => {
  const aliceDb = dbFor(ALICE_UID);
  const bobDb = dbFor(BOB_UID);
  const aliceRef = aliceDb.doc(`users/${ALICE_UID}`);
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceRef.set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceRef.get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).get());

  // Allowed partial update
  await assertSucceeds(
    aliceRef.update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable userId
  await assertFails(
    aliceRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject undeclared extra field
  await assertFails(
    aliceRef.update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceRef.update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(aliceRef.delete());
});

test("chats and messages CRUD + queries enforce schema and cross-user isolation", async () => {
  const aliceDb = dbFor(ALICE_UID);
  const bobDb = dbFor(BOB_UID);
  const created = new Date(Date.now() - 5000);

  const chatRef = aliceDb.doc(`users/${ALICE_UID}/chats/chat_1`);
  await assertSucceeds(
    chatRef.set({
      title: "Quantum GHZ Proof",
      thinkingDepth: "LOW",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid thinkingDepth enum
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chats/bad_chat`).set({
      title: "Invalid",
      thinkingDepth: "EXTREME",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on chat metadata
  await assertSucceeds(
    chatRef.update({
      title: "GHZ Circuit",
      messageCount: 2,
      lastMessagePreview: "(|000> + |111>) / sqrt(2)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Add user message with attachment metadata
  const msg1Ref = aliceDb.doc(`users/${ALICE_UID}/chats/chat_1/messages/m1`);
  await assertSucceeds(
    msg1Ref.set({
      role: "user",
      content: "Summarize report.pdf",
      attachmentName: "report.pdf",
      attachmentMimeType: "application/pdf",
      usedFallbackModel: false,
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // Add model message with grounding sources
  const msg2Ref = aliceDb.doc(`users/${ALICE_UID}/chats/chat_1/messages/m2`);
  await assertSucceeds(
    msg2Ref.set({
      role: "model",
      content: "Here are the verified key findings.",
      groundingSourcesJson: '[{"title":"Example","url":"https://example.com"}]',
      usedFallbackModel: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Messages cannot be updated after creation
  await assertFails(
    msg1Ref.update({
      content: "Tampered",
    })
  );

  // Query chats and messages as owner
  const chatsSnap = await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .orderBy("updatedAt", "desc")
      .get()
  );
  assert.strictEqual(chatsSnap.size, 1);

  const msgsSnap = await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats/chat_1/messages`)
      .orderBy("createdAt", "asc")
      .get()
  );
  assert.strictEqual(msgsSnap.size, 2);

  // Cross-user isolation
  await assertFails(bobDb.doc(`users/${ALICE_UID}/chats/chat_1`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/chats/chat_1/messages/m1`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/chats/chat_1`).delete());

  // Owner can delete messages and chat
  await assertSucceeds(msg1Ref.delete());
  await assertSucceeds(chatRef.delete());
});

test("customThemes CRUD enforces valid enums, bounds, and ownership", async () => {
  const aliceDb = dbFor(ALICE_UID);
  const bobDb = dbFor(BOB_UID);
  const created = new Date(Date.now() - 5000);
  const themeRef = aliceDb.doc(`users/${ALICE_UID}/customThemes/stitch_1`);

  await assertSucceeds(
    themeRef.set({
      name: "Obsidian Gold",
      tagline: "Tuned live in Stitch Theme Studio",
      paletteJson: '{"dark":{"primaryHex":"#F5F5F7"}}',
      fontPreset: "SPACE_GROTESK",
      cornerStyle: "BALANCED",
      bubbleStyle: "GLASS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    themeRef.update({
      name: "Obsidian Silver",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/customThemes/bad_theme`).set({
      name: "Bad",
      tagline: "Invalid enum",
      paletteJson: "{}",
      fontPreset: "COMIC_SANS",
      cornerStyle: "BALANCED",
      bubbleStyle: "GLASS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/customThemes/stitch_1`).get());
  await assertSucceeds(themeRef.delete());
});
