const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

const pastTime = (msAgo = 2000) => new Date(Date.now() - msAgo);
const futureTime = () => new Date(Date.now() + 60000);

function validUserProfile(uid, ts = pastTime(5000)) {
  return {
    userId: uid,
    displayName: "Nguyen Van A",
    email: "a@example.com",
    photoUrl: "https://example.com/a.jpg",
    autoReportEnabled: true,
    reportHour: 21,
    reportMinute: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validFacebookPage(uid, fbPageId = "1029384756", ts = pastTime(5000)) {
  return {
    userId: uid,
    fbPageId,
    name: "Cà Phê Sáng",
    category: "Coffee Shop",
    avatarUrl: "https://graph.facebook.com/pic.jpg",
    followersCount: 15200,
    fansCount: 14900,
    dailyReach: 4200,
    dailyLikes: 380,
    dailyComments: 45,
    dailyShares: 21,
    engagementRate: 2.93,
    recentPostCount: 10,
    selectedForBroadcast: true,
    lastSyncedAt: Date.now(),
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPostRecord(uid, status = "SCHEDULED", ts = pastTime(5000)) {
  return {
    userId: uid,
    title: "Ưu đãi cà phê cuối tuần",
    content: "Thưởng thức bộ sưu tập mùa đông giảm 20% cuối tuần này!",
    hashtags: "#caphe #uudai",
    status,
    scheduledTimeMillis: Date.now() + 3600000,
    dayLabel: "Thứ 7 (19/12)",
    targetPageIds: ["1029384756"],
    targetPageNames: ["Cà Phê Sáng"],
    publishedCount: 0,
    failedCount: 0,
    aiGenerated: true,
    tone: "Chuyên nghiệp & Gần gũi",
    publishNote: "Gợi ý Gemini: Khung giờ vàng",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDailyReport(uid, dateKey = "2026-12-14", ts = pastTime(5000)) {
  return {
    userId: uid,
    dateKey,
    totalPages: 2,
    totalFollowers: 25000,
    totalReach: 6400,
    totalInteractions: 620,
    avgEngagementRate: 2.48,
    topPageName: "Cà Phê Sáng",
    aiSummary: "Hiệu suất tương tác tăng tốt nhờ bài đăng khung giờ 20:00.",
    aiRecommendations: [
      "Tăng tần suất bài hỏi đáp ngắn vào thứ 3.",
      "Thêm hình ảnh thực tế để nâng tỷ lệ chia sẻ.",
    ],
    triggeredBy: "AUTO",
    createdAt: ts,
    updatedAt: ts,
  };
}

// 1. Unauthenticated access denied everywhere
test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("pages").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("posts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("reports").get()
  );
});

// 2. User profile CRUD, partial updates, shadow update rejection & PII isolation
test("User profile: owner CRUD succeeds, cross-user PII read & shadow update fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update: schedule action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoReportEnabled: false,
      reportHour: 19,
      reportMinute: 0,
      updatedAt: pastTime(500),
    })
  );

  // Partial update: 2FA & hardware encryption settings action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      twoFactorEnabled: true,
      screenShieldEnabled: true,
      autoLockEnabled: true,
      recoveryCodeCount: 8,
      updatedAt: pastTime(400),
    })
  );

  // Out-of-bounds recoveryCodeCount rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      twoFactorEnabled: true,
      screenShieldEnabled: true,
      autoLockEnabled: true,
      recoveryCodeCount: 99,
      updatedAt: pastTime(350),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Cross-user PII read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastTime(500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID, futureTime()))
  );
});

// 3. Facebook Pages subcollection parity & security
test("Facebook pages: owner create/list/update/delete succeed; extra id & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const pagesCol = aliceDb.collection("users").doc(ALICE_UID).collection("pages");

  // Empty subcollection list succeeds
  await assertSucceeds(pagesCol.get());

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(pagesCol.doc("1029384756").set(validFacebookPage(ALICE_UID)));

  // Reject create containing redundant `id` field
  await assertFails(
    pagesCol.doc("999").set({
      id: "999",
      ...validFacebookPage(ALICE_UID, "999"),
    })
  );

  // Partial update: toggle broadcast selection
  await assertSucceeds(
    pagesCol.doc("1029384756").update({
      selectedForBroadcast: false,
      updatedAt: pastTime(500),
    })
  );

  // Partial update: Graph API metrics sync
  await assertSucceeds(
    pagesCol.doc("1029384756").update({
      name: "Cà Phê Sáng Official",
      category: "Cafe",
      followersCount: 15400,
      fansCount: 15000,
      dailyReach: 4800,
      dailyLikes: 410,
      dailyComments: 52,
      dailyShares: 30,
      engagementRate: 3.19,
      recentPostCount: 10,
      lastSyncedAt: Date.now(),
      updatedAt: pastTime(400),
    })
  );

  // Immutable fbPageId mutation rejected
  await assertFails(
    pagesCol.doc("1029384756").update({
      fbPageId: "hijacked_id",
      updatedAt: pastTime(300),
    })
  );

  // Cross-user list & get denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("pages").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("pages").doc("1029384756").get()
  );
});

// 4. Posts & Weekly Schedule with terminal PUBLISHED state locking
test("Posts: owner create/list/publish succeed; terminal PUBLISHED state is locked from updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const postsCol = aliceDb.collection("users").doc(ALICE_UID).collection("posts");

  await assertSucceeds(postsCol.get());
  await assertSucceeds(postsCol.doc("post_1").set(validPostRecord(ALICE_UID, "SCHEDULED")));

  // Transition SCHEDULED -> PUBLISHED succeeds
  await assertSucceeds(
    postsCol.doc("post_1").update({
      status: "PUBLISHED",
      scheduledTimeMillis: Date.now(),
      publishedCount: 1,
      failedCount: 0,
      publishNote: "Đã đăng thành công (1/1)",
      targetPageIds: ["1029384756"],
      targetPageNames: ["Cà Phê Sáng"],
      updatedAt: pastTime(500),
    })
  );

  // Terminal state lock: once PUBLISHED, further updates MUST fail
  await assertFails(
    postsCol.doc("post_1").update({
      title: "Tampered after publish",
      updatedAt: pastTime(300),
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").get()
  );
});

// 5. Daily Reports CRUD & ownership isolation
test("Daily reports: owner create/update/list succeed; invalid trigger & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const reportsCol = aliceDb.collection("users").doc(ALICE_UID).collection("reports");

  await assertSucceeds(reportsCol.get());
  await assertSucceeds(
    reportsCol.doc("report_2026-12-14").set(validDailyReport(ALICE_UID))
  );

  // Re-running today's report updates metrics and AI summary
  await assertSucceeds(
    reportsCol.doc("report_2026-12-14").update({
      totalPages: 2,
      totalFollowers: 25100,
      totalReach: 6800,
      totalInteractions: 700,
      avgEngagementRate: 2.79,
      topPageName: "Cà Phê Sáng",
      aiSummary: "Cập nhật báo cáo cuối ngày: tăng trưởng +12% tương tác.",
      aiRecommendations: ["Tiếp tục phát video ngắn lúc 20:00."],
      triggeredBy: "MANUAL",
      updatedAt: pastTime(300),
    })
  );

  // Invalid triggeredBy enum fails
  await assertFails(
    reportsCol.doc("report_bad").set({
      ...validDailyReport(ALICE_UID, "2026-12-15"),
      triggeredBy: "HACKED",
    })
  );

  // Cross-user access fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reports").get()
  );
});

// 6. Remote app release metadata: signed-in single-doc get allowed, list & all writes denied
test("App releases: signed-in get succeeds; unauth, list, and client writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("app_releases").doc("android_latest").set({
      versionCode: 2,
      versionName: "1.1.0",
      releaseNotes: "Cải thiện tốc độ đăng bài 1 chạm.",
      downloadUrl: "https://example.com/pagepulse-release",
      mandatory: false,
      publishedAt: Date.now(),
    });
  });

  await assertSucceeds(
    aliceDb.collection("app_releases").doc("android_latest").get()
  );
  await assertFails(
    unauthDb.collection("app_releases").doc("android_latest").get()
  );
  await assertFails(aliceDb.collection("app_releases").get());
  await assertFails(
    aliceDb.collection("app_releases").doc("android_latest").set({
      versionCode: 999,
      versionName: "9.9.9",
      downloadUrl: "https://evil.example.com",
    })
  );
  await assertFails(
    aliceDb.collection("app_releases").doc("android_latest").delete()
  );
});

// 7. Real-time live cloud config: signed-in single-doc get allowed, list & all writes denied
test("App live config: signed-in get succeeds; unauth, list, and client writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("app_config").doc("live_sync").set({
      bannerActive: true,
      bannerTitle: "Cập nhật hệ thống",
      bannerMessage: "Đã tối ưu tốc độ đăng 1 chạm.",
      githubRepoSlug: "namlee/pagepulse",
      updatedAtMillis: Date.now(),
    });
  });

  await assertSucceeds(
    aliceDb.collection("app_config").doc("live_sync").get()
  );
  await assertFails(
    unauthDb.collection("app_config").doc("live_sync").get()
  );
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(
    aliceDb.collection("app_config").doc("live_sync").set({
      bannerActive: false,
    })
  );
});
