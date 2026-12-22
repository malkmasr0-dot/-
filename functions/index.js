const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");

initializeApp();

// Match the named Firestore database used by both the Android and web clients.
const DATABASE_ID = "ai-studio-android-7b35a918-7e52-4acd-a366-7885bb8cabb2";
const db = getFirestore(undefined, DATABASE_ID);
const REGION = "us-central1";

function notificationRef(userId, eventKey) {
  return db.collection("users").doc(userId).collection("notifications").doc(eventKey);
}

async function notifyUser(userId, eventKey, { type, title, body, listingId = "", conversationId = "" }) {
  if (!userId) return;
  await notificationRef(userId, eventKey).set({
    senderId: "system",
    recipientId: userId,
    type,
    title: String(title).slice(0, 100),
    body: String(body).slice(0, 200),
    conversationId,
    listingId,
    read: false,
    createdAt: FieldValue.serverTimestamp()
  }, { merge: true });
}

async function grantPoints(userId, points, reason, sourceKey) {
  if (!userId || !Number.isInteger(points) || points <= 0) return false;
  const transactionRef = db.collection("reward_transactions").doc(sourceKey + "_" + userId);
  const walletRef = db.collection("reward_wallets").doc(userId);
  return db.runTransaction(async transaction => {
    const existing = await transaction.get(transactionRef);
    if (existing.exists) return false;
    const wallet = await transaction.get(walletRef);
    const current = wallet.exists ? wallet.data() : {};
    transaction.create(transactionRef, {
      userId,
      points,
      reason: String(reason).slice(0, 100),
      sourceKey,
      createdAt: FieldValue.serverTimestamp()
    });
    transaction.set(walletRef, {
      pointsBalance: Number(current.pointsBalance || 0) + points,
      lifetimePoints: Number(current.lifetimePoints || 0) + points,
      updatedAt: FieldValue.serverTimestamp()
    }, { merge: true });
    return true;
  });
}

// Price alerts are processed on the server, even when the buyer is offline.
exports.notifyPriceDrops = onDocumentUpdated(
  { document: "listings/{listingId}", database: DATABASE_ID, region: REGION },
  async event => {
    const before = event.data.before.data();
    const after = event.data.after.data();
    const oldPrice = Number(before.priceEgp || 0);
    const newPrice = Number(after.priceEgp || 0);
    if (!(newPrice > 0 && oldPrice > newPrice)) return;

    const alerts = await db.collection("price_alerts")
      .where("listingId", "==", event.params.listingId)
      .where("isActive", "==", true)
      .limit(500)
      .get();

    await Promise.all(alerts.docs.map(async snapshot => {
      const alertRef = snapshot.ref;
      const alert = snapshot.data();
      const target = Number(alert.targetPriceEgp || 0);
      if (!(oldPrice > target && newPrice <= target)) return;
      await db.runTransaction(async transaction => {
        const currentSnapshot = await transaction.get(alertRef);
        if (!currentSnapshot.exists || currentSnapshot.data().isActive !== true) return;
        transaction.update(alertRef, {
          isActive: false,
          lastKnownPriceEgp: newPrice,
          updatedAt: FieldValue.serverTimestamp()
        });
      });
      const refreshed = await alertRef.get();
      if (refreshed.exists && refreshed.data().isActive === false &&
          Number(refreshed.data().lastKnownPriceEgp) === newPrice) {
        await notifyUser(alert.userId, "price_drop_" + snapshot.id, {
          type: "PRICE_DROP",
          title: "السعر اللي مستنياه نزل",
          body: (alert.listingTitle || "منتجك المفضل") + " وصل إلى " + newPrice.toLocaleString("ar-EG") + " جنيه.",
          listingId: event.params.listingId
        });
      }
    }));
  }
);

// Award points only after the buyer's delivery PIN has been accepted and the order is delivered.
// Deterministic transaction IDs make retries idempotent.
exports.rewardCompletedOrders = onDocumentUpdated(
  { document: "orders/{orderId}", database: DATABASE_ID, region: REGION },
  async event => {
    const before = event.data.before.data();
    const after = event.data.after.data();
    if (before.status === "DELIVERED" || after.status !== "DELIVERED") return;
    const orderId = event.params.orderId;
    const participants = [
      { id: after.buyerId, name: after.listingTitle, reason: "مكافأة إتمام عملية شراء" },
      { id: after.sellerId, name: after.listingTitle, reason: "مكافأة إتمام عملية بيع" }
    ];
    await Promise.all(participants.map(async participant => {
      if (!participant.id) return;
      const awarded = await grantPoints(participant.id, 10, participant.reason, "order_" + orderId);
      if (awarded) {
        await notifyUser(participant.id, "reward_order_" + orderId, {
          type: "REWARD",
          title: "مبروك! كسبت 10 نقاط",
          body: "اتضافت 10 نقاط لمحفظتك بعد إتمام العملية."
        });
      }
    }));
  }
);

// Start scheduled auctions and close expired ones. The scheduler also records a winner
// from the highest accepted bid; it never trusts a client-supplied winner.
exports.advanceAuctions = onSchedule(
  { schedule: "every 1 minutes", region: REGION, timeZone: "Africa/Cairo" },
  async () => {
    const now = Date.now();
    const snapshot = await db.collection("product_auctions")
      .where("status", "in", ["SCHEDULED", "LIVE"])
      .limit(200)
      .get();

    await Promise.all(snapshot.docs.map(async auctionDoc => {
      const auction = auctionDoc.data();
      const startsAt = auction.startsAt && typeof auction.startsAt.toMillis === "function"
        ? auction.startsAt.toMillis() : 0;
      const endsAt = auction.endsAt && typeof auction.endsAt.toMillis === "function"
        ? auction.endsAt.toMillis() : 0;
      if (!startsAt || !endsAt) return;

      if (now >= endsAt) {
        let winnerId = "";
        let winnerName = "";
        let winningPriceEgp = Number(auction.startingPriceEgp || 0);
        let didClose = false;
        await db.runTransaction(async transaction => {
          const currentSnapshot = await transaction.get(auctionDoc.ref);
          if (!currentSnapshot.exists) return;
          const current = currentSnapshot.data();
          if (!["SCHEDULED", "LIVE"].includes(current.status) || current.endsAt.toMillis() > now) return;
          winnerId = current.highestBidderId || "";
          winnerName = current.highestBidderName || "";
          winningPriceEgp = Number(current.currentPriceEgp || current.startingPriceEgp || 0);
          transaction.update(auctionDoc.ref, {
            status: "ENDED",
            winnerId: winnerId || null,
            winnerName: winnerName || null,
            winningPriceEgp,
            endedAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()
          });
          didClose = true;
        });
        if (!didClose) return;
        await notifyUser(auction.sellerId, "auction_ended_" + auctionDoc.id, {
          type: "AUCTION_ENDED",
          title: "انتهى مزاد منتجك",
          body: winnerId ? "انتهى المزاد بسعر " + winningPriceEgp.toLocaleString("ar-EG") + " جنيه." : "انتهى المزاد بدون مزايدات."
        });
        if (winnerId) {
          await notifyUser(winnerId, "auction_won_" + auctionDoc.id, {
            type: "AUCTION_WON",
            title: "كسبتي المزاد!",
            body: "فزتِ بمزاد " + (auction.title || "منتج") + " بسعر " + winningPriceEgp.toLocaleString("ar-EG") + " جنيه."
          });
        }
      } else if (now >= startsAt && auction.status === "SCHEDULED") {
        await auctionDoc.ref.update({ status: "LIVE", updatedAt: FieldValue.serverTimestamp() });
      }
    }));
  }
);
