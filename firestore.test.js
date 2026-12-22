const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const assert = require("node:assert/strict");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_seller_123";
const BOB_UID = "bob_buyer_456";
const CHARLIE_UID = "charlie_other_789";
const ADMIN_UID = "owner_admin_001";
const ADMIN_EMAIL = "malkmasr0@gmail.com";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

// --- 1. ADMIN & PLATFORM MONETIZATION CONFIG (INCLUDING SPOOFING CHECK) ---

test("Platform Config: verified admin can update; spoofed unverified email & regular users denied", async () => {
  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext("attacker_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  const regularDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  // Regular user and spoofed unverified admin cannot write config
  await assertFails(
    regularDb.collection("platform_config").doc("settings").set({
      commissionPercent: 1,
      boostFeeEgp: 10,
      updatedAt: now,
    })
  );
  await assertFails(
    spoofedAdminDb.collection("platform_config").doc("settings").set({
      commissionPercent: 1,
      boostFeeEgp: 10,
      updatedAt: now,
    })
  );

  // Verified admin succeeds
  await assertSucceeds(
    verifiedAdminDb.collection("platform_config").doc("settings").set({
      commissionPercent: 7,
      boostFeeEgp: 40,
      updatedAt: now,
    })
  );

  // Signed-in users can read settings via get
  await assertSucceeds(
    regularDb.collection("platform_config").doc("settings").get()
  );
});

// --- 2. LISTINGS WITH FEATURED BOOST ---

test("Marketplace listings: any category, featured upgrade, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_1").set({
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      title: "شوز كاجوال جلد أصلي مقاس 42",
      description: "شوز بحالة ممتازة استخدام مرتين فقط بدون أي عيوب",
      category: "WOMEN_SHOES",
      size: "38",
      condition: "LIKE_NEW",
      brand: "Zara",
      governorate: "ملوي - المدينة",
      area: "المحطة",
      priceEgp: 550,
      originalPriceEgp: 1200,
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status: "AVAILABLE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Any valid marketplace category is accepted for a signed-in seller.
  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_bad_cat").set({
      sellerId: ALICE_UID,
      sellerName: "نور",
      title: "جاكيت شتوي",
      description: "جاكيت قطن مريح جداً",
      category: "MEN_SHOES",
      size: "L",
      condition: "GOOD",
      governorate: "ملوي - المدينة",
      priceEgp: 350,
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status: "AVAILABLE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Seller upgrades listing to FEATURED
  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_1").update({
      featuredTier: "FEATURED",
      boostFeePaidEgp: 35,
      updatedAt: pastDate(2000),
    })
  );

  // Buyer cannot hijack or edit Alice's listing
  await assertFails(
    bobDb.collection("listings").doc("listing_1").update({
      priceEgp: 10,
      updatedAt: pastDate(1000),
    })
  );

  // Buyer filtered query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("listings").where("status", "==", "AVAILABLE").get()
  );
  await assertFails(bobDb.collection("listings").get());
});

test("Launch locations: Minya and all Assiut centers are accepted; outside locations are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const base = {
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    title: "منتج تجريبي",
    description: "وصف واضح للمنتج المعروض",
    category: "WOMEN_SHOES",
    size: "38",
    condition: "GOOD",
    priceEgp: 250,
    featuredTier: "STANDARD",
    boostFeePaidEgp: 0,
    status: "AVAILABLE",
    createdAt: created,
    updatedAt: created,
  };

  for (const [id, governorate] of [
    ["minya_center", "المنيا - المدينة"],
    ["abu_qurqas", "أبو قرقاص - المدينة"],
    ["samalout", "سمالوط - المدينة"],
    ["dairut_village", "ديروط - دشلوط"],
    ["assiut_center", "أسيوط - المدينة"],
    ["abu_tig", "أبو تيج - المدينة"],
    ["badari", "البداري - المدينة"],
  ]) {
    await assertSucceeds(
      aliceDb.collection("listings").doc(id).set({ ...base, governorate })
    );
  }

  await assertFails(
    aliceDb.collection("listings").doc("outside_launch").set({
      ...base,
      governorate: "القاهرة - مدينة نصر",
    })
  );
});

test("Legacy marketplace category remains valid for signed-in sellers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  await assertSucceeds(
    aliceDb.collection("listings").doc("out_of_scope_product").set({
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      title: "منتج من قسم جديد",
      description: "إعلان تجريبي لقسم قديم يعمل بنفس شروط السوق",
      category: "KUWAITI_PRODUCTS",
      size: "غير مطلوب",
      condition: "GOOD",
      governorate: "ملوي - المدينة",
      priceEgp: 250,
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status: "AVAILABLE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("out_of_scope_product").update({
      title: "منتج قديم تم تعديله",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 3. ORDERS + COMMISSION + 6-DIGIT HANDOVER PROTECTION PIN ---

test("Orders: atomic protection PIN, seller PIN isolation, commission math, and PIN-gated delivery", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_bag_1").set({
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      title: "شنطة يد جلد طبيعي",
      description: "حقيبة يد جلد طبيعي لون جملي حالة ممتازة",
      category: "BAGS",
      size: "متوسط",
      condition: "LIKE_NEW",
      governorate: "ملوي - المدينة",
      priceEgp: 600,
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status: "AVAILABLE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Order without protection PIN doc fails atomicity check
  await assertFails(
    bobDb.collection("orders").doc("order_no_pin").set({
      listingId: "listing_bag_1",
      listingTitle: "شنطة يد جلد طبيعي",
      listingSize: "متوسط",
      listingPriceEgp: 600,
      platformFeeEgp: 30,
      sellerNetEgp: 570,
      buyerId: BOB_UID,
      buyerName: "كريم حسن",
      buyerPhone: "01198765432",
      deliveryGovernorate: "ملوي - المدينة",
      deliveryAddress: "مدينة نصر شارع عباس العقاد",
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      paymentMethod: "CASH_ON_DELIVERY",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Atomic batch creating order + protection PIN succeeds
  const batch = bobDb.batch();
  const orderRef = bobDb.collection("orders").doc("order_pin_1");
  const pinRef = orderRef.collection("protection").doc("pin");
  batch.set(orderRef, {
    listingId: "listing_bag_1",
    listingTitle: "شنطة يد جلد طبيعي",
    listingSize: "متوسط",
    listingPriceEgp: 600,
    platformFeeEgp: 30,
    sellerNetEgp: 570,
    buyerId: BOB_UID,
    buyerName: "كريم حسن",
    buyerPhone: "01198765432",
    deliveryGovernorate: "ملوي - المدينة",
    deliveryAddress: "المحطة شارع السوق عمارة 12",
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    paymentMethod: "CASH_ON_DELIVERY",
    status: "PENDING",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(pinRef, {
    orderId: "order_pin_1",
    buyerId: BOB_UID,
    sellerId: ALICE_UID,
    pin: "482910",
    createdAt: created,
  });
  await assertSucceeds(batch.commit());

  // Buyer can read own PIN; Seller and Charlie CANNOT read buyer's PIN!
  await assertSucceeds(
    bobDb.collection("orders").doc("order_pin_1").collection("protection").doc("pin").get()
  );
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").collection("protection").doc("pin").get()
  );
  await assertFails(
    charlieDb.collection("orders").doc("order_pin_1").collection("protection").doc("pin").get()
  );

  // Seller confirms order
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "CONFIRMED",
      updatedAt: pastDate(3000),
    })
  );

  // Seller fails delivery with WRONG PIN or missing PIN
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "DELIVERED",
      submittedPin: "999999",
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "DELIVERED",
      updatedAt: pastDate(2000),
    })
  );

  // Seller succeeds delivery with EXACT buyer protection PIN
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "DELIVERED",
      submittedPin: "482910",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock after DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "DECLINED",
      updatedAt: pastDate(500),
    })
  );
});


test("Admin report moderation and audit append are atomic", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("reports").doc("atomic_report").set({
      listingId: "listing_bag_1",
      listingTitle: "شنطة جلد",
      sellerId: ALICE_UID,
      reporterId: BOB_UID,
      reason: "صور غير مطابقة",
      status: "OPEN",
      createdAt: pastDate(),
    });
  });

  const batch = adminDb.batch();
  batch.update(adminDb.collection("reports").doc("atomic_report"), {
    status: "RESOLVED",
  });
  batch.set(adminDb.collection("owner_audit_logs").doc("invalid_audit"), {
    actorUid: ADMIN_UID,
    actorEmail: ADMIN_EMAIL,
    action: "REPORT_resolve",
    targetType: "report",
    targetId: "atomic_report",
    details: "x".repeat(301),
    createdAt: pastDate(),
  });

  await assertFails(batch.commit());
  const unchanged = await assertSucceeds(
    adminDb.collection("reports").doc("atomic_report").get()
  );
  assert.equal(unchanged.data().status, "OPEN");
});

// --- 4. SAFETY REPORTS ---

test("Reports: buyer can submit report; non-admin cannot read other users' reports or resolve", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = pastDate();

  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      listingId: "listing_bag_1",
      listingTitle: "شنطة جلد",
      sellerId: ALICE_UID,
      reporterId: BOB_UID,
      reason: "صور غير مطابقة",
      details: "الصور مأخوذة من الإنترنت",
      status: "OPEN",
      createdAt: now,
    })
  );

  // Alice (reported seller) cannot read or resolve Bob's report
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertFails(
    aliceDb.collection("reports").doc("rep_1").update({ status: "DISMISSED" })
  );

  // Admin can list and resolve
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({ status: "RESOLVED" })
  );
});


test("Saved searches: private to owner, schema-validated, immutable except owner deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate();
  const savedSearch = {
    userId: ALICE_UID,
    name: "شوزات ملوي",
    searchTerm: "شوز",
    category: "WOMEN_SHOES",
    location: "ملوي - المدينة",
    minPriceEgp: 100,
    maxPriceEgp: 900,
    createdAt: created,
  };
  const ref = aliceDb.collection("users").doc(ALICE_UID)
    .collection("saved_searches").doc("search_1");

  await assertSucceeds(ref.set(savedSearch));
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID)
      .collection("saved_searches").doc("search_1").get()
  );
  await assertFails(
    ref.update({ maxPriceEgp: 50 })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("saved_searches").doc("bad_search").set({
        ...savedSearch,
        minPriceEgp: -10,
      })
  );
  await assertSucceeds(ref.delete());
});

// --- PRICE ALERT NOTIFICATION ATOMICITY ---

test("Price alert: buyer can atomically trigger one in-app alert after the listing reaches target", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  await assertSucceeds(aliceDb.collection("listings").doc("price_drop_listing").set({
    sellerId: ALICE_UID,
    sellerName: "نور",
    title: "حذاء تجريبي",
    description: "وصف منتج لاختبار تنبيه السعر",
    category: "WOMEN_SHOES",
    size: "38",
    condition: "GOOD",
    governorate: "ملوي - المدينة",
    priceEgp: 600,
    featuredTier: "STANDARD",
    boostFeePaidEgp: 0,
    status: "AVAILABLE",
    createdAt: created,
    updatedAt: created,
  }));
  await assertSucceeds(bobDb.collection("price_alerts").doc("alert_bob_1").set({
    userId: BOB_UID,
    listingId: "price_drop_listing",
    listingTitle: "حذاء تجريبي",
    targetPriceEgp: 300,
    lastKnownPriceEgp: 600,
    isActive: true,
    createdAt: created,
    updatedAt: created,
  }));
  await assertSucceeds(aliceDb.collection("listings").doc("price_drop_listing").update({
    priceEgp: 250,
    updatedAt: pastDate(1000),
  }));
  const batch = bobDb.batch();
  batch.update(bobDb.collection("price_alerts").doc("alert_bob_1"), {
    isActive: false,
    lastKnownPriceEgp: 250,
    updatedAt: pastDate(500),
  });
  batch.set(bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("price_notice_1"), {
    senderId: BOB_UID,
    recipientId: BOB_UID,
    type: "PRICE_ALERT",
    title: "السعر وصل للحد اللي حددته",
    body: "حذاء تجريبي أصبح بسعر 250 ج.م",
    conversationId: "",
    listingId: "price_drop_listing",
    alertId: "alert_bob_1",
    read: false,
    createdAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  // A second notification cannot be attached to an already-triggered alert.
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("price_notice_duplicate").set({
      senderId: BOB_UID,
      recipientId: BOB_UID,
      type: "PRICE_ALERT",
      title: "تكرار غير مسموح",
      body: "لا يجب تكرار التنبيه",
      conversationId: "",
      listingId: "price_drop_listing",
      alertId: "alert_bob_1",
      read: false,
      createdAt: pastDate(400),
    })
  );
});

test("Price alert: users cannot forge a notification without the matching triggered alert", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("fake_price_notice").set({
      senderId: BOB_UID,
      recipientId: BOB_UID,
      type: "PRICE_ALERT",
      title: "تنبيه مزيف",
      body: "رسالة مزيفة",
      conversationId: "",
      listingId: "not_a_real_listing",
      alertId: "not_a_real_alert",
      read: false,
      createdAt: pastDate(),
    })
  );
});

// --- SELLER VERIFICATION ADMIN REVIEW ---

test("Seller verification: only verified admin can list and approve pending seller documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const created = pastDate(10000);

  await assertSucceeds(aliceDb.collection("seller_verifications").doc(ALICE_UID).set({
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    status: "PENDING",
    documentType: "بطاقة شخصية",
    documentReference: "private-document-reference",
    submittedAt: created,
  }));

  await assertFails(bobDb.collection("seller_verifications").where("status", "==", "PENDING").get());
  await assertSucceeds(
    adminDb.collection("seller_verifications").where("status", "==", "PENDING").get()
  );

  await assertFails(aliceDb.collection("seller_verifications").doc(ALICE_UID).update({
    status: "VERIFIED",
    reviewerId: ALICE_UID,
    reviewedAt: pastDate(1000),
  }));

  await assertSucceeds(adminDb.collection("seller_verifications").doc(ALICE_UID).update({
    status: "VERIFIED",
    reviewerId: ADMIN_UID,
    reviewedAt: pastDate(1000),
  }));

  const approved = await aliceDb.collection("seller_verifications").doc(ALICE_UID).get();
  assert.equal(approved.data().status, "VERIFIED");
});


// --- OWNER AUDIT LOG IMMUTABILITY ---
test("Owner audit log: verified admin can append and read, but cannot edit or delete", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const regularDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const entry = { actorUid: ADMIN_UID, actorEmail: ADMIN_EMAIL, action: "UPDATE_PLATFORM_SETTINGS", targetType: "platform_config", targetId: "settings", details: "تحديث الإعدادات", createdAt: pastDate() };
  await assertSucceeds(adminDb.collection("owner_audit_logs").doc("audit_001").set(entry));
  await assertSucceeds(adminDb.collection("owner_audit_logs").get());
  await assertFails(regularDb.collection("owner_audit_logs").get());
  await assertFails(adminDb.collection("owner_audit_logs").doc("audit_001").update({ details: "tampered" }));
  await assertFails(adminDb.collection("owner_audit_logs").doc("audit_001").delete());
});


// --- OWNER DASHBOARD AUCTION VISIBILITY ---
test("Owner dashboard: verified admin can list private and ended auctions", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("product_auctions").doc("private_auction").set({
      sellerId: ALICE_UID,
      status: "CANCELLED",
      title: "مزاد خاص للاختبار",
    });
  });

  const auctions = await assertSucceeds(adminDb.collection("product_auctions").get());
  assert.equal(auctions.size, 1);
  assert.equal(auctions.docs[0].id, "private_auction");
});
