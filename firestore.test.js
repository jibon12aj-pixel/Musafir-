const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SUPER_ADMIN_UID = "jibon_super_uid";
const CLUB_ADMIN_UID = "club_admin_uid";
const MEMBER_ALICE_UID = "alice_member_uid";
const MEMBER_BOB_UID = "bob_member_uid";
const CLUB_ID = "mymensingh_musafir_main";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function serverTimestamp() {
  return new Date();
}

function superAdminDb() {
  return testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: "jibon12aj@gmail.com",
    email_verified: true,
  }).firestore();
}

function spoofedAdminDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: "jibon12aj@gmail.com",
    email_verified: false,
  }).firestore();
}

function clubAdminDb() {
  return testEnv.authenticatedContext(CLUB_ADMIN_UID, {
    email: "clubadmin@test.com",
    email_verified: true,
  }).firestore();
}

function memberDb(uid = MEMBER_ALICE_UID, email = "alice@test.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  }).firestore();
}

async function seedClubAndUsers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date();
    await db.collection("clubs").doc(CLUB_ID).set({
      name: "Mymensingh Musafir Bikers",
      nameBn: "ময়মনসিংহ মুসাফির বাইকার্স",
      city: "Mymensingh",
      description: "Central Flagship Club",
      descriptionBn: "কেন্দ্রীয় ফ্ল্যাগশিপ ক্লাব",
      adminUid: CLUB_ADMIN_UID,
      adminName: "Club Admin",
      adminEmail: "clubadmin@test.com",
      memberCount: 2,
      isActive: true,
      createdBy: SUPER_ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(MEMBER_ALICE_UID).set({
      uid: MEMBER_ALICE_UID,
      displayName: "Alice Rider",
      email: "alice@test.com",
      role: "member",
      primaryClubId: CLUB_ID,
      membershipStatus: "approved",
      languagePref: "bn",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(MEMBER_BOB_UID).set({
      uid: MEMBER_BOB_UID,
      displayName: "Bob Rider",
      email: "bob@test.com",
      role: "public_visitor",
      primaryClubId: "",
      membershipStatus: "none",
      languagePref: "bn",
      createdAt: now,
      updatedAt: now,
    });
  });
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("clubs").where("isActive", "==", true).get());
  await assertFails(unauthDb.collection("activities").where("isPublished", "==", true).get());
  await assertFails(unauthDb.collection("users").doc("any").get());
});

test("Email spoofing attack: unverified email matching Super Admin is rejected", async () => {
  const spoofDb = spoofedAdminDb();
  const ts = serverTimestamp();
  await assertFails(
    spoofDb.collection("clubs").doc("fake_club").set({
      name: "Fake Club",
      nameBn: "ভুয়া ক্লাব",
      city: "Dhaka",
      description: "Spoofed",
      descriptionBn: "ভুয়া",
      adminUid: "spoof_uid",
      adminName: "Spoof",
      memberCount: 0,
      isActive: true,
      createdBy: "spoof_uid",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Privilege escalation prevention: normal user cannot create user doc with super_admin role or ghost field", async () => {
  const alice = memberDb(MEMBER_ALICE_UID);
  const ts = serverTimestamp();
  await assertFails(
    alice.collection("users").doc(MEMBER_ALICE_UID).set({
      uid: MEMBER_ALICE_UID,
      displayName: "Alice",
      email: "alice@test.com",
      role: "super_admin",
      membershipStatus: "approved",
      languagePref: "bn",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(MEMBER_ALICE_UID).set({
      uid: MEMBER_ALICE_UID,
      displayName: "Alice",
      email: "alice@test.com",
      role: "public_visitor",
      membershipStatus: "none",
      languagePref: "bn",
      isVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(MEMBER_ALICE_UID).set({
      uid: MEMBER_ALICE_UID,
      displayName: "Alice",
      email: "alice@test.com",
      role: "public_visitor",
      membershipStatus: "none",
      languagePref: "bn",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Bootstrapped Super Admin (Jibon) can create club and assign Club Admin", async () => {
  const jibon = superAdminDb();
  const ts = serverTimestamp();
  await assertSucceeds(
    jibon.collection("clubs").doc(CLUB_ID).set({
      name: "Mymensingh Musafir Bikers",
      nameBn: "ময়মনসিংহ মুসাফির বাইকার্স",
      city: "Mymensingh",
      description: "Main club",
      descriptionBn: "মূল ক্লাব",
      adminUid: CLUB_ADMIN_UID,
      adminName: "Club Admin",
      adminEmail: "clubadmin@test.com",
      memberCount: 1,
      isActive: true,
      createdBy: SUPER_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Member registration + PII isolation: other members cannot read private/details", async () => {
  await seedClubAndUsers();
  const bob = memberDb(MEMBER_BOB_UID, "bob@test.com");
  const alice = memberDb(MEMBER_ALICE_UID, "alice@test.com");
  const clubAdmin = clubAdminDb();
  const ts = serverTimestamp();
  const membershipId = `${CLUB_ID}_${MEMBER_BOB_UID}`;

  await assertSucceeds(
    bob.collection("memberships").doc(membershipId).set({
      uid: MEMBER_BOB_UID,
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      fullName: "Bob Rider",
      occupation: "Engineer",
      bloodGroup: "",
      bikeBrandModel: "Yamaha FZ-S",
      bikeCc: "150cc",
      bikeRegNumberPublic: "",
      privacyShowBloodGroup: false,
      privacyShowBikeReg: false,
      privacyShowContactToClub: false,
      status: "pending",
      role: "member",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bob.collection("memberships").doc(membershipId).collection("private").doc("details").set({
      uid: MEMBER_BOB_UID,
      clubId: CLUB_ID,
      clubAdminUid: CLUB_ADMIN_UID,
      dateOfBirth: "1998-05-10",
      calculatedAge: 28,
      gender: "Male",
      bloodGroup: "O+",
      presentAddress: "Mymensingh Sadar",
      permanentAddress: "Netrokona",
      mobileNumber: "01711000000",
      whatsappNumber: "01711000000",
      email: "bob@test.com",
      facebookProfileLink: "https://fb.com/bob",
      emergencyContactName: "Father",
      emergencyContactRelationship: "Father",
      emergencyContactPhone: "01711000001",
      registrationNumber: "MYM-LA-12-3456",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice (another member) must be DENIED reading Bob's private PII!
  await assertFails(
    alice.collection("memberships").doc(membershipId).collection("private").doc("details").get()
  );

  // Club Admin CAN read Bob's private details and approve Bob's membership
  await assertSucceeds(
    clubAdmin.collection("memberships").doc(membershipId).collection("private").doc("details").get()
  );
  await assertSucceeds(
    clubAdmin.collection("memberships").doc(membershipId).update({
      status: "approved",
      reviewedByUid: CLUB_ADMIN_UID,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Humanitarian activities, donations & expenses: public visitors see published only; financial records immutable", async () => {
  await seedClubAndUsers();
  const clubAdmin = clubAdminDb();
  const bobVisitor = memberDb(MEMBER_BOB_UID, "bob@test.com");
  const ts = serverTimestamp();

  // Club admin creates unpublished draft and published activity
  await assertSucceeds(
    clubAdmin.collection("activities").doc("act_draft").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      title: "Draft Relief",
      description: "Internal draft",
      activityDate: "2026-11-20",
      location: "Mymensingh",
      beneficiaryCount: 50,
      photoUrls: [],
      receiptUrls: [],
      totalDonations: 0,
      totalExpenses: 0,
      isPublished: false,
      status: "ongoing",
      createdByUid: CLUB_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    clubAdmin.collection("activities").doc("act_pub").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      title: "Winter Blanket Drive",
      description: "Distributing blankets",
      activityDate: "2026-11-15",
      location: "Char Nilakshmia",
      beneficiaryCount: 200,
      photoUrls: [],
      receiptUrls: [],
      totalDonations: 50000,
      totalExpenses: 32000,
      isPublished: true,
      status: "completed",
      createdByUid: CLUB_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Public visitor CAN query published activities, CANNOT read draft
  await assertSucceeds(
    bobVisitor.collection("activities").where("isPublished", "==", true).get()
  );
  await assertFails(bobVisitor.collection("activities").doc("act_draft").get());

  // Record donation & expense
  await assertSucceeds(
    clubAdmin.collection("donations").doc("don_1").set({
      activityId: "act_pub",
      activityTitle: "Winter Blanket Drive",
      clubId: CLUB_ID,
      clubAdminUid: CLUB_ADMIN_UID,
      donorDisplayName: "Anonymous",
      isAnonymousDonor: true,
      amount: 10000,
      donationDate: "2026-11-14",
      paymentMethod: "bKash",
      recordedByUid: CLUB_ADMIN_UID,
      isPublished: true,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    clubAdmin.collection("expenses").doc("exp_1").set({
      activityId: "act_pub",
      activityTitle: "Winter Blanket Drive",
      clubId: CLUB_ID,
      clubAdminUid: CLUB_ADMIN_UID,
      category: "Blankets",
      description: "100 blankets",
      amount: 32000,
      expenseDate: "2026-11-14",
      recordedByUid: CLUB_ADMIN_UID,
      isPublished: true,
      createdAt: ts,
    })
  );

  // Financial & audit records cannot be modified or deleted even by Super Admin
  const jibon = superAdminDb();
  await assertFails(jibon.collection("donations").doc("don_1").delete());
  await assertFails(jibon.collection("donations").doc("don_1").update({ amount: 1 }));
  await assertFails(jibon.collection("expenses").doc("exp_1").delete());
  await assertFails(jibon.collection("clubs").doc(CLUB_ID).delete());
});

test("Tours, Notices, Gallery & Activity Logs rules enforcement", async () => {
  await seedClubAndUsers();
  const clubAdmin = clubAdminDb();
  const alice = memberDb(MEMBER_ALICE_UID, "alice@test.com");
  const bobVisitor = memberDb(MEMBER_BOB_UID, "bob@test.com");
  const ts = serverTimestamp();

  // Club Admin creates tour
  await assertSucceeds(
    clubAdmin.collection("tours").doc("tour_1").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      title: "Birishiri Ride",
      destination: "Susang Durgapur",
      tourDate: "2026-12-01",
      description: "Weekend group ride",
      status: "upcoming",
      photoUrls: [],
      participantCount: 0,
      createdByUid: CLUB_ADMIN_UID,
      createdByName: "Club Admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Approved member Alice CAN join tour; unapproved visitor Bob CANNOT join tour
  await assertSucceeds(
    alice.collection("tours").doc("tour_1").collection("participants").doc(MEMBER_ALICE_UID).set({
      uid: MEMBER_ALICE_UID,
      tourId: "tour_1",
      clubId: CLUB_ID,
      fullName: "Alice Rider",
      bikeBrandModel: "Suzuki Gixxer",
      bikeCc: "155cc",
      status: "registered",
      joinedAt: ts,
    })
  );
  await assertFails(
    bobVisitor.collection("tours").doc("tour_1").collection("participants").doc(MEMBER_BOB_UID).set({
      uid: MEMBER_BOB_UID,
      tourId: "tour_1",
      clubId: CLUB_ID,
      fullName: "Bob Rider",
      bikeBrandModel: "Yamaha FZ",
      bikeCc: "150cc",
      status: "registered",
      joinedAt: ts,
    })
  );

  // Regular member cannot publish notice or gallery photo
  await assertFails(
    alice.collection("notices").doc("notice_1").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      title: "Unauthorized Notice",
      body: "Test",
      priority: "normal",
      authorUid: MEMBER_ALICE_UID,
      authorName: "Alice",
      isPublished: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    clubAdmin.collection("notices").doc("notice_1").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      title: "Helmet Mandatory",
      body: "Full face helmet mandatory for all rides",
      priority: "urgent",
      authorUid: CLUB_ADMIN_UID,
      authorName: "Club Admin",
      isPublished: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    clubAdmin.collection("gallery").doc("photo_1").set({
      clubId: CLUB_ID,
      clubName: "Mymensingh Musafir Bikers",
      clubAdminUid: CLUB_ADMIN_UID,
      eventTitle: "Birishiri Ride",
      eventDate: "2026-12-01",
      caption: "Group photo at Someshwari",
      imageUrl: "https://example.com/photo.jpg",
      category: "tour",
      uploadedByUid: CLUB_ADMIN_UID,
      uploadedByName: "Club Admin",
      isPublished: true,
      createdAt: ts,
    })
  );

  // Activity log append-only
  await assertSucceeds(
    clubAdmin.collection("activity_logs").doc("log_1").set({
      actorUid: CLUB_ADMIN_UID,
      actorName: "Club Admin",
      clubId: CLUB_ID,
      clubAdminUid: CLUB_ADMIN_UID,
      actionType: "notice_published",
      targetCollection: "notices",
      targetId: "notice_1",
      summary: "Published Helmet Mandatory notice",
      createdAt: ts,
    })
  );
  await assertFails(clubAdmin.collection("activity_logs").doc("log_1").delete());
});
