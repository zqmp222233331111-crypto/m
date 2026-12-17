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

function validConfigPayload(uid, now) {
  return {
    userId: uid,
    assistantName: "Lia",
    personalityId: "normal",
    customPersonalityPrompt: "",
    secretPartOneSystemPrompt: "Be helpful and concise.",
    secretPartTwoCustomPrompt: "",
    language: "Auto",
    responseStyle: "Balanced",
    voiceName: "Kore",
    voiceFilter: "natural",
    voiceModel: "Gemini 4 Hydrogen",
    speechSpeed: 1.0,
    voiceVolume: 80,
    listenOnOpen: true,
    themeMode: "Dark",
    orbStyle: "Classic",
    homeCharacter: "original",
    reduceMotion: false,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write chats or assistant_config", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").set({
      userId: ALICE_UID,
      title: "Hello",
      lastMessagePreview: "Hi",
      personality: "normal",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("assistant_config").set(
      validConfigPayload(ALICE_UID, now)
    )
  );
});

test("Owner can create, update, list, and delete chat sessions and messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const chatRef = aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1");
  await assertSucceeds(
    chatRef.set({
      userId: ALICE_UID,
      title: "Morning check-in",
      lastMessagePreview: "Hello Lia",
      personality: "normal",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    chatRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "user",
      text: "Hello Lia",
      mode: "chat",
      hasImage: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    chatRef.update({
      lastMessagePreview: "Hi! How can I help?",
      messageCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertSucceeds(chatRef.collection("messages").get());

  // Reject mutating createdAt or injecting @DocumentId id field
  await assertFails(
    chatRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_2").set({
      id: "chat_2",
      userId: ALICE_UID,
      title: "Bad payload",
      lastMessagePreview: "",
      personality: "normal",
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can save and update two-part secret system prompt in assistant_config", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const configRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("assistant_config");

  await assertSucceeds(configRef.set(validConfigPayload(ALICE_UID, created)));
  await assertSucceeds(
    configRef.update({
      personalityId: "custom",
      secretPartOneSystemPrompt: "Updated core instructions",
      secretPartTwoCustomPrompt: "Custom mode allowed and disallowed rules authored by owner.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("assistant_config").set(
      validConfigPayload(ALICE_UID, created)
    )
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("assistant_config").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chats").get()
  );
});
