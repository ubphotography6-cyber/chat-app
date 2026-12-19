const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles or chats", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("chats").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      nickname: "Hack",
      age: 20,
      gender: "Man",
      lookingForGender: "Woman",
      minAge: 18,
      maxAge: 28,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update profile, enforces 18+ minimum and immutability", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const profileRef = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      nickname: "Appu kl",
      age: 18,
      gender: "Man",
      intent: "Make new friends",
      zodiac: "Leo",
      bio: "Hello",
      interests: ["Travel", "Coffee"],
      avatarUrl: "",
      lookingForGender: "Woman",
      minAge: 18,
      maxAge: 28,
      darkTheme: false,
      wallpaperKey: "doodle_warm",
      readReceiptsEnabled: true,
      photoConsentRequired: true,
      seedInitialized: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid looking-for partial update
  await assertSucceeds(
    profileRef.update({
      lookingForGender: "All genders",
      minAge: 20,
      maxAge: 32,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject underage (< 18)
  await assertFails(
    profileRef.update({
      minAge: 16,
      maxAge: 25,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      darkTheme: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write denied
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("chats").get());
});

test("Owner can manage chats, messages, photo consent, reports, and queue", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const chatRef = alice.collection("users").doc(ALICE_UID).collection("chats").doc("chat_sofia");

  await assertSucceeds(
    chatRef.set({
      userId: ALICE_UID,
      peerName: "Sofia",
      peerAge: 27,
      peerGender: "Woman",
      peerIntent: "Make new friends",
      peerZodiac: "Sagittarius",
      peerBio: "Coffee lover",
      peerInterests: ["Travel", "Coffee"],
      peerAvatarKey: "res:sofia",
      peerPhotoUrls: ["res:sofia"],
      peerOnline: true,
      peerTyping: false,
      lastMessage: "Hey!",
      lastMessageType: "text",
      lastMessageTimeLabel: "10:14",
      lastMessageOutgoing: false,
      lastMessageRead: true,
      unreadCount: 1,
      favorited: false,
      blocked: false,
      wallpaperKey: "default",
      sortOrder: 800,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("chats").orderBy("sortOrder", "desc").get());
  await assertSucceeds(chatRef.update({ favorited: true, updatedAt: new Date(Date.now() - 1000) }));

  const msgRef = chatRef.collection("messages").doc("m_s5");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      senderRole: "peer",
      senderName: "Sofia",
      text: "Sofia sent you photos",
      messageType: "photos",
      audioDurationSec: 0,
      replyToId: "",
      replySender: "",
      replyText: "",
      photoUrls: ["res:sofia"],
      photosConsented: false,
      photosDismissed: false,
      readReceipt: "read",
      timeLabel: "10:19",
      sortOrder: 50,
      createdAt: past,
    })
  );

  await assertSucceeds(msgRef.update({ photosConsented: true, photosDismissed: false }));

  // Ghost field rejected
  await assertFails(chatRef.update({ isAdmin: true, updatedAt: new Date(Date.now() - 1000) }));

  // Report creation
  const reportRef = alice.collection("users").doc(ALICE_UID).collection("reports").doc("r_123");
  await assertSucceeds(
    reportRef.set({
      userId: ALICE_UID,
      chatId: "chat_sofia",
      peerName: "Sofia",
      reason: "Spam or scam",
      details: "Test report",
      createdAt: past,
    })
  );
  // Reports immutable
  await assertFails(reportRef.update({ reason: "Edited" }));

  // Queue ticket
  const ticketRef = alice.collection("users").doc(ALICE_UID).collection("queue").doc("t_123");
  await assertSucceeds(
    ticketRef.set({
      userId: ALICE_UID,
      lookingForGender: "Woman",
      minAge: 18,
      maxAge: 28,
      status: "matched",
      matchedChatId: "chat_sofia",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Admin role grants moderation access only to verified unniunni907@gmail.com or /admins UID", async () => {
  const past = new Date(Date.now() - 3000);
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: "unniunni907@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdmin = testEnv.authenticatedContext("admin_uid", {
    email: "unniunni907@gmail.com",
    email_verified: true,
  }).firestore();

  const reportRef = alice.collection("safety_reports").doc("sr_1");
  await assertSucceeds(
    reportRef.set({
      userId: ALICE_UID,
      chatId: "chat_sofia",
      peerName: "Sofia",
      reason: "Spam or scam",
      details: "Suspicious link",
      status: "open",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Regular user & spoofed unverified email cannot read or triage reports or list users
  await assertFails(alice.collection("safety_reports").get());
  await assertFails(alice.collection("users").get());
  await assertFails(spoofedAdmin.collection("safety_reports").get());
  await assertFails(spoofedAdmin.collection("admins").doc("spoof_uid").set({
    email: "unniunni907@gmail.com",
    addedBy: "spoof_uid",
    createdAt: past,
  }));

  // Verified admin can read/update/delete safety reports, list users, and manage /admins
  await assertSucceeds(realAdmin.collection("safety_reports").get());
  await assertSucceeds(realAdmin.collection("safety_reports").doc("sr_1").update({
    status: "reviewed",
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(realAdmin.collection("users").get());
  await assertSucceeds(realAdmin.collection("admins").doc("delegate_uid").set({
    email: "helper@example.com",
    addedBy: "admin_uid",
    createdAt: past,
  }));
});

