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


// --- 5. NEW MARKETPLACE FEATURES: SWAPS, AUCTIONS, PRICE ALERTS ---

async function seedFeatureListing(id, sellerId, status = "AVAILABLE", priceEgp = 500) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("listings").doc(id).set({
      sellerId,
      sellerName: sellerId === ALICE_UID ? "نور علي" : "كريم حسن",
      title: "إعلان اختبار",
      description: "وصف إعلان للاختبارات الأمنية",
      category: "WOMEN_SHOES",
      size: "38",
      condition: "GOOD",
      governorate: "ملوي - المدينة",
      priceEgp,
      featuredTier: "STANDARD",
      boostFeePaidEgp: 0,
      status,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });
}

test("Product swaps: both listings must exist, be available, and belong to the stated owners", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await seedFeatureListing("swap_target", ALICE_UID);
  await seedFeatureListing("swap_offer", BOB_UID);
  await seedFeatureListing("swap_sold", ALICE_UID, "SOLD");

  const validOffer = {
    listingId: "swap_target",
    listingTitle: "إعلان نور",
    listingOwnerId: ALICE_UID,
    listingOwnerName: "نور علي",
    offeredListingId: "swap_offer",
    offeredListingTitle: "إعلان كريم",
    offeredListingOwnerId: BOB_UID,
    offeredListingImageUrl: "",
    note: "ممكن نبدل؟",
    initiatorId: BOB_UID,
    recipientId: ALICE_UID,
    status: "PENDING",
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };
  await assertSucceeds(bobDb.collection("product_swaps").doc("swap_valid").set(validOffer));
  await assertFails(bobDb.collection("product_swaps").doc("swap_missing_target").set({
    ...validOffer, listingId: "missing_listing"
  }));
  await assertFails(bobDb.collection("product_swaps").doc("swap_wrong_owner").set({
    ...validOffer, listingId: "swap_sold"
  }));
});

test("Auctions: only an available listing owned by the seller can be auctioned", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await seedFeatureListing("auction_available", ALICE_UID, "AVAILABLE");
  await seedFeatureListing("auction_sold", ALICE_UID, "SOLD");
  const now = Date.now();
  const auction = {
    listingId: "auction_available",
    sellerId: ALICE_UID,
    sellerName: "نور علي",
    title: "مزاد اختبار",
    imageUrl: "",
    startingPriceEgp: 100,
    currentPriceEgp: 100,
    minimumIncrementEgp: 10,
    startsAt: new Date(now - 60_000),
    endsAt: new Date(now + 3_600_000),
    status: "SCHEDULED",
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };
  await assertSucceeds(aliceDb.collection("product_auctions").doc("auction_valid").set(auction));
  await assertFails(aliceDb.collection("product_auctions").doc("auction_sold_item").set({
    ...auction, listingId: "auction_sold"
  }));
});

test("Auction bids: a bid must atomically update the auction's current price and winner", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("product_auctions").doc("auction_live").set({
      listingId: "auction_listing",
      sellerId: ALICE_UID,
      sellerName: "نور علي",
      title: "مزاد مباشر",
      startingPriceEgp: 100,
      currentPriceEgp: 100,
      minimumIncrementEgp: 10,
      startsAt: new Date(Date.now() - 60_000),
      endsAt: new Date(Date.now() + 3_600_000),
      status: "LIVE",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    });
  });
  const auctionRef = bobDb.collection("product_auctions").doc("auction_live");
  const bidRef = bobDb.collection("auction_bids").doc("bid_valid");
  await assertFails(bidRef.set({
    auctionId: "auction_live",
    bidderId: BOB_UID,
    bidderName: "كريم حسن",
    amountEgp: 110,
    createdAt: pastDate(),
  }));
  const batch = bobDb.batch();
  batch.set(bidRef, {
    auctionId: "auction_live",
    bidderId: BOB_UID,
    bidderName: "كريم حسن",
    amountEgp: 110,
    createdAt: pastDate(),
  });
  batch.update(auctionRef, {
    currentPriceEgp: 110,
    highestBidderId: BOB_UID,
    highestBidderName: "كريم حسن",
    lastBidId: "bid_valid",
    status: "LIVE",
    updatedAt: pastDate(),
  });
  await assertSucceeds(batch.commit());
});

test("Price alerts: target must be below the real listing price and trigger only after an actual drop", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await seedFeatureListing("alert_listing", ALICE_UID, "AVAILABLE", 100);
  const alertRef = bobDb.collection("price_alerts").doc("alert_valid");
  const alert = {
    userId: BOB_UID,
    listingId: "alert_listing",
    listingTitle: "منتج اختبار",
    targetPriceEgp: 80,
    lastKnownPriceEgp: 100,
    isActive: true,
    createdAt: pastDate(),
    updatedAt: pastDate(),
  };
  await assertSucceeds(alertRef.set(alert));
  await assertFails(bobDb.collection("price_alerts").doc("alert_bad_target").set({
    ...alert, targetPriceEgp: 120
  }));
  await assertFails(alertRef.update({
    isActive: false,
    lastKnownPriceEgp: 75,
    updatedAt: pastDate(),
  }));
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("listings").doc("alert_listing").update({ priceEgp: 75 });
  });
  await assertSucceeds(alertRef.update({
    isActive: false,
    lastKnownPriceEgp: 75,
    updatedAt: pastDate(),
  }));
});
