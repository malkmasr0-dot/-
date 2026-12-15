const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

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

test("Listings: shoes/bags enforcement, featured upgrade, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_1").set({
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      title: "شوز كاجوال جلد أصلي مقاس 42",
      description: "شوز بحالة ممتازة استخدام مرتين فقط بدون أي عيوب",
      category: "MEN_SHOES",
      size: "42",
      condition: "LIKE_NEW",
      brand: "Zara",
      governorate: "القاهرة",
      area: "المعادي",
      priceEgp: 550,
      originalPriceEgp: 1200,
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/listings%2Flisting_1%2Fcover.jpg?alt=media",
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status: "AVAILABLE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject non-shoe/bag category
  await assertFails(
    aliceDb.collection("listings").doc("listing_bad_cat").set({
      sellerId: ALICE_UID,
      sellerName: "نور",
      title: "جاكيت شتوي",
      description: "جاكيت قطن مريح جداً",
      category: "WOMEN",
      size: "L",
      condition: "GOOD",
      governorate: "الجيزة",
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
      category: "HANDBAGS",
      size: "متوسط",
      condition: "LIKE_NEW",
      governorate: "الإسكندرية",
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
      deliveryGovernorate: "القاهرة",
      deliveryAddress: "مدينة نصر شارع عباس العقاد",
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      paymentMethod: "CASH_ON_DELIVERY",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject a buyer trying to change the listing price/title in the order snapshot.
  const tamperedBatch = bobDb.batch();
  const tamperedOrderRef = bobDb.collection("orders").doc("order_tampered_snapshot");
  const tamperedPinRef = tamperedOrderRef.collection("protection").doc("pin");
  tamperedBatch.set(tamperedOrderRef, {
    listingId: "listing_bag_1",
    listingTitle: "سعر وهمي",
    listingSize: "متوسط",
    listingPriceEgp: 10,
    platformFeeEgp: 1,
    sellerNetEgp: 9,
    buyerId: BOB_UID,
    buyerName: "كريم حسن",
    buyerPhone: "01198765432",
    deliveryGovernorate: "القاهرة",
    deliveryAddress: "مدينة نصر شارع عباس العقاد",
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    paymentMethod: "CASH_ON_DELIVERY",
    status: "PENDING",
    createdAt: created,
    updatedAt: created,
  });
  tamperedBatch.set(tamperedPinRef, {
    orderId: "order_tampered_snapshot",
    buyerId: BOB_UID,
    sellerId: ALICE_UID,
    pin: "123456",
    createdAt: created,
  });
  await assertFails(tamperedBatch.commit());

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
    deliveryGovernorate: "القاهرة",
    deliveryAddress: "مدينة نصر شارع عباس العقاد عمارة 12",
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


test("Listings: clothing, accessories, and imported goods categories are accepted", async () => {
  const sellerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const categories = ["WOMEN_CLOTHING", "MEN_CLOTHING", "KIDS_CLOTHING", "JACKETS_COATS", "ACCESSORIES", "IMPORTED_GOODS", "FOOD_GROCERIES", "HOME_KITCHEN", "ELECTRONICS", "BEAUTY_CARE", "KIDS_BABY", "SPORTS_HOBBIES", "BOOKS_STATIONERY", "OTHER_PRODUCTS"];
  for (const [index, category] of categories.entries()) {
    await assertSucceeds(
      sellerDb.collection("listings").doc("new_category_" + index).set({
        sellerId: ALICE_UID,
        sellerName: "نور علي",
        title: "منتج جديد مناسب للاستخدام اليومي",
        description: "منتج بحالة ممتازة مع وصف واضح ومناسب للبيع",
        category,
        size: "M",
        condition: "NEW_WITH_TAGS",
        governorate: "أسيوط",
        priceEgp: 650,
        featuredTier: "STANDARD",
        boostFeePaidEgp: 0,
        status: "AVAILABLE",
        createdAt: created,
        updatedAt: created,
      })
    );
  }
});
