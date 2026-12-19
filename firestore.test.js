const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_padang_01";
const BOB_UID = "bob_bandung_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("gardenBlocks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scanHistory").get()
  );
  await assertFails(
    unauthDb.collection("forumPosts").where("visibility", "==", "PUBLIC").get()
  );
});

test("User profile create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Siti Rahma",
      locationName: "Padang, Sumatera Barat",
      latitude: -0.9471,
      longitude: 100.4172,
      preferredCrop: "Cabai Merah",
      offlineModeEnabled: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      locationName: "Bukittinggi, Sumatera Barat",
      latitude: -0.3056,
      longitude: 100.3692,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / immutable createdAt mutation / future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      locationName: "Padang",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("GardenBlocks and ScanHistory Kotlin-aligned payloads, updates, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gardenBlocks")
      .doc("block_1")
      .set({
        userId: ALICE_UID,
        name: "Blok A - Koto Tangah",
        cropName: "Cabai Merah",
        areaHa: 1.25,
        locationName: "Padang, Sumatera Barat",
        notes: "Drainase baik, pemupukan NPK minggu lalu",
        healthStatus: "SEHAT",
        scanCount: 0,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scanHistory")
      .doc("scan_1")
      .set({
        userId: ALICE_UID,
        blockId: "block_1",
        blockName: "Blok A - Koto Tangah",
        cropName: "Cabai Merah",
        diseaseName: "Bercak Daun Cercospora",
        pathogenType: "JAMUR",
        confidencePercent: 92,
        severity: "SEDANG",
        summary: "Terdeteksi bercak nekrotik melingkar dengan pusat abu-abu.",
        organicTreatment: "Semprot ekstrak mimba dan Trichoderma sp. 5 g/L.",
        chemicalTreatment: "Fungisida berbahan aktif Mankozeb 80% WP 2 g/L.",
        preventionTips: "Atur jarak tanam 60x60 cm dan hindari penyiraman dari atas.",
        alternatives: ["Antraknosa (8%)", "Defisiensi Magnesium (4%)"],
        analysisMode: "ONLINE_AI",
        locationName: "Padang, Sumatera Barat",
        latitude: -0.9471,
        longitude: 100.4172,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scanHistory")
      .doc("scan_bad")
      .set({
        id: "scan_bad",
        userId: ALICE_UID,
        blockName: "Blok A",
        cropName: "Padi",
        diseaseName: "Blas",
        pathogenType: "JAMUR",
        confidencePercent: 85,
        severity: "TINGGI",
        summary: "Bercak belah ketupat.",
        organicTreatment: "Kompos Trichoderma.",
        chemicalTreatment: "Trisiklazol 75 WP.",
        preventionTips: "Kurangi nitrogen berlebih.",
        alternatives: [],
        analysisMode: "ONLINE_AI",
        locationName: "Padang, Sumatera Barat",
        latitude: -0.9471,
        longitude: 100.4172,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Owner list succeeds; cross-user list & get fail
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scanHistory").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("scanHistory").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gardenBlocks")
      .doc("block_1")
      .delete()
  );
});

test("ForumPosts & Replies: visibility-filtered query succeeds, unfiltered list fails, reply increment succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("forumPosts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Siti Rahma",
      visibility: "PUBLIC",
      cropName: "Pisang",
      title: "Daun pisang menguning di tepi",
      question: "Apakah ini gejala layu fusarium atau bercak sigatoka?",
      diseaseGuess: "Bercak Daun Sigatoka",
      locationName: "Padang, Sumatera Barat",
      status: "OPEN",
      replyCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered query matching rule succeeds
  await assertSucceeds(
    bobDb.collection("forumPosts").where("visibility", "==", "PUBLIC").get()
  );

  // Unfiltered query on top-level collection fails
  await assertFails(bobDb.collection("forumPosts").get());

  // Bob posts an agronomist reply & increments replyCount atomically
  const replyTime = new Date(Date.now() - 1000);
  await assertSucceeds(
    bobDb
      .collection("forumPosts")
      .doc("post_1")
      .collection("replies")
      .doc("reply_1")
      .set({
        postId: "post_1",
        authorId: BOB_UID,
        authorName: "Dr. Hendra (Agronomi)",
        authorRole: "PAKAR_AGRONOMI",
        visibility: "PUBLIC",
        body: "Pangkas daun terinfeksi dan periksa apakah ada cincin cokelat di batang semu.",
        createdAt: replyTime,
      })
  );

  await assertSucceeds(
    bobDb.collection("forumPosts").doc("post_1").update({
      replyCount: 1,
      status: "ANSWERED",
      updatedAt: replyTime,
    })
  );

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("forumPosts").doc("post_1").delete());
});
