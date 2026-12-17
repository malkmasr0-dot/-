const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const { deleteField } = require("firebase/firestore");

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
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("platform_config").doc("settings").set({
        commissionPercent: 5,
        boostFeeEgp: 40,
        updatedAt: new Date(),
      });
      // Seed the trusted admin allow-list used by rules tests that exercise
      // payment confirmation, refund and payout actions.
      await context.firestore().collection("admins").doc(ADMIN_UID).set({
        role: "owner",
        enabled: true,
      });
    });
  }
});

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

// --- 1. ADMIN & PLATFORM MONETIZATION CONFIG (INCLUDING SPOOFING CHECK) ---

test("Platform Config: verified admin can update; spoofed unverified email & regular users denied", async () => {
  const verifiedAdminDb = testEnv
    .authenticatedContext("verified_email_admin_uid", {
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

test("Kuwaiti products accept only internal seller metadata, product name and price", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const minimalListing = {
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    title: "شوكولاتة كويتية",
    category: "KUWAITI_PRODUCTS",
    priceEgp: 250,
    status: "AVAILABLE",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    aliceDb.collection("listings").doc("kuwaiti_product_minimal").set(minimalListing)
  );

  await assertFails(
    aliceDb.collection("listings").doc("kuwaiti_product_with_description").set({
      ...minimalListing,
      description: "وصف إضافي غير مسموح",
    })
  );

  await assertFails(
    aliceDb.collection("listings").doc("kuwaiti_product_bad_price").set({
      ...minimalListing,
      priceEgp: 0,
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
      paymentMethod: "INSTAPAY",
      buyerPaymentReference: "REF-12345",
    paymentStatus: "AWAITING_PAYMENT",
    sellerPayoutStatus: "NOT_READY",
    refundStatus: "NONE",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Client cannot understate the platform fee, even with a valid PIN document.
  const forgedBatch = bobDb.batch();
  const forgedOrderRef = bobDb.collection("orders").doc("order_forged_fee");
  forgedBatch.set(forgedOrderRef, {
    listingId: "listing_bag_1",
    listingTitle: "شنطة يد جلد طبيعي",
    listingSize: "متوسط",
    listingPriceEgp: 600,
    platformFeeEgp: 1,
    sellerNetEgp: 599,
    buyerId: BOB_UID,
    buyerName: "كريم حسن",
    buyerPhone: "01198765432",
    deliveryGovernorate: "القاهرة",
    deliveryAddress: "مدينة نصر شارع عباس العقاد عمارة 12",
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    paymentMethod: "INSTAPAY",
    paymentStatus: "AWAITING_PAYMENT",
    sellerPayoutStatus: "NOT_READY",
    refundStatus: "NONE",
    status: "PENDING",
    createdAt: created,
    updatedAt: created,
  });
  forgedBatch.set(forgedOrderRef.collection("protection").doc("pin"), {
    orderId: "order_forged_fee",
    buyerId: BOB_UID,
    sellerId: ALICE_UID,
    pin: "482910",
    createdAt: created,
  });
  await assertFails(forgedBatch.commit());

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
    paymentMethod: "INSTAPAY",
    paymentStatus: "AWAITING_PAYMENT",
    sellerPayoutStatus: "NOT_READY",
    refundStatus: "NONE",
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

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Neither buyer nor seller can mark a payment as received or progress before admin confirmation.
  await assertFails(
    bobDb.collection("orders").doc("order_pin_1").update({
      paymentStatus: "CONFIRMED",
      paymentConfirmedBy: BOB_UID,
      paymentConfirmedAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "CONFIRMED",
      updatedAt: pastDate(3000),
    })
  );

  // Only the verified administrator can record actual receipt of the transfer.
  await assertSucceeds(
    adminDb.collection("orders").doc("order_pin_1").update({
      paymentStatus: "CONFIRMED",
      paymentConfirmedBy: ADMIN_UID,
      paymentConfirmedAt: pastDate(3500),
      updatedAt: pastDate(3500),
    })
  );

  // Order-only confirmation is still forbidden: listing reservation must be atomic.
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      status: "CONFIRMED",
      updatedAt: pastDate(3000),
    })
  );

  const confirmBatch = aliceDb.batch();
  confirmBatch.update(aliceDb.collection("orders").doc("order_pin_1"), {
    status: "CONFIRMED",
    updatedAt: pastDate(3000),
  });
  confirmBatch.update(aliceDb.collection("listings").doc("listing_bag_1"), {
    status: "RESERVED",
    reservedOrderId: "order_pin_1",
    updatedAt: pastDate(3000),
  });
  await assertSucceeds(confirmBatch.commit());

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

  // Correct PIN still requires the listing to become SOLD in the same atomic batch.
  const deliveryBatch = aliceDb.batch();
  deliveryBatch.update(aliceDb.collection("orders").doc("order_pin_1"), {
    status: "DELIVERED",
    submittedPin: "482910",
    updatedAt: pastDate(1000),
  });
  deliveryBatch.update(aliceDb.collection("listings").doc("listing_bag_1"), {
    status: "SOLD",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(deliveryBatch.commit());

  // Seller cannot mark their own payout as paid. Admin records the manual transfer.
  await assertFails(
    aliceDb.collection("orders").doc("order_pin_1").update({
      sellerPayoutStatus: "PAID",
      sellerPayoutReference: "BANK-12345",
      sellerPayoutBy: ALICE_UID,
      sellerPayoutAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("order_pin_1").update({
      sellerPayoutStatus: "PAID",
      sellerPayoutReference: "BANK-12345",
      sellerPayoutBy: ADMIN_UID,
      sellerPayoutAt: pastDate(900),
      updatedAt: pastDate(900),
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

test("Admin refund releases a reserved listing atomically", async () => {
  const sellerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const created = pastDate(10000);

  await assertSucceeds(sellerDb.collection("listings").doc("listing_refund_1").set({
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    title: "شنطة اختبار الاسترداد",
    description: "حقيبة اختبار مخصصة للتحقق من مسار الاسترداد",
    category: "HANDBAGS",
    size: "متوسط",
    condition: "LIKE_NEW",
    governorate: "أسيوط",
    priceEgp: 600,
    featuredTier: "STANDARD",
    boostFeePaidEgp: 0,
    status: "AVAILABLE",
    createdAt: created,
    updatedAt: created,
  }));

  const orderRef = buyerDb.collection("orders").doc("order_refund_1");
  const batch = buyerDb.batch();
  batch.set(orderRef, {
    listingId: "listing_refund_1",
    listingTitle: "شنطة اختبار الاسترداد",
    listingSize: "متوسط",
    listingPriceEgp: 600,
    platformFeeEgp: 30,
    sellerNetEgp: 570,
    buyerId: BOB_UID,
    buyerName: "كريم حسن",
    buyerPhone: "01198765432",
    deliveryGovernorate: "أسيوط",
    deliveryAddress: "أسيوط شارع الجمهورية",
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    paymentMethod: "INSTAPAY",
    paymentStatus: "AWAITING_PAYMENT",
    sellerPayoutStatus: "NOT_READY",
    refundStatus: "NONE",
    status: "PENDING",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(orderRef.collection("protection").doc("pin"), {
    orderId: "order_refund_1",
    buyerId: BOB_UID,
    sellerId: ALICE_UID,
    pin: "123456",
    createdAt: created,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(adminDb.collection("orders").doc("order_refund_1").update({
    paymentStatus: "CONFIRMED",
    paymentConfirmedBy: ADMIN_UID,
    paymentConfirmedAt: pastDate(8000),
    updatedAt: pastDate(8000),
  }));

  const reserveBatch = sellerDb.batch();
  reserveBatch.update(sellerDb.collection("orders").doc("order_refund_1"), {
    status: "CONFIRMED",
    updatedAt: pastDate(7000),
  });
  reserveBatch.update(sellerDb.collection("listings").doc("listing_refund_1"), {
    status: "RESERVED",
    reservedOrderId: "order_refund_1",
    updatedAt: pastDate(7000),
  });
  await assertSucceeds(reserveBatch.commit());

  const refundBatch = adminDb.batch();
  refundBatch.update(adminDb.collection("orders").doc("order_refund_1"), {
    status: "CANCELLED",
    paymentStatus: "REFUNDED",
    refundStatus: "COMPLETED",
    refundReference: "REFUND-12345",
    refundBy: ADMIN_UID,
    refundAt: pastDate(6000),
    updatedAt: pastDate(6000),
  });
  refundBatch.update(adminDb.collection("listings").doc("listing_refund_1"), {
    status: "AVAILABLE",
    reservedOrderId: deleteField(),
    updatedAt: pastDate(6000),
  });
  await assertSucceeds(refundBatch.commit());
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
