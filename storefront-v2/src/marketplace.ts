import {
  addDoc, collection, doc, onSnapshot, query, runTransaction,
  serverTimestamp, where, type Unsubscribe,
} from "firebase/firestore";
import { db } from "./firebase";

export type ListingInput = {
  title: string;
  description: string;
  category: string;
  price: number;
  condition: "new" | "like_new" | "good" | "fair";
  governorate: string;
  district: string;
  locality: string;
  imageUrls?: string[];
};

export type Listing = ListingInput & {
  id: string;
  sellerId: string;
  status: "pending_review" | "active" | "rejected" | "sold";
  createdAt?: unknown;
};

function requireDb() {
  if (!db) throw new Error("قاعدة البيانات غير مربوطة بعد. يلزم إعداد مشروع Firebase جديد.");
  return db;
}

export async function publishListing(input: ListingInput, sellerId: string) {
  const database = requireDb();
  if (!sellerId) throw new Error("يجب تسجيل الدخول أولاً.");
  if (input.title.trim().length < 4) throw new Error("عنوان المنتج قصير.");
  if (!Number.isFinite(input.price) || input.price <= 0) throw new Error("السعر غير صحيح.");
  if (!input.governorate || !input.district || !input.locality) {
    throw new Error("حدد المحافظة والمركز والقرية أو المدينة.");
  }
  const ref = await addDoc(collection(database, "storefront_v2_listings"), {
    ...input,
    title: input.title.trim(),
    description: input.description.trim(),
    sellerId,
    status: "pending_review",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  return ref.id;
}

export function watchActiveListings(
  onData: (items: Listing[]) => void,
  onError?: (error: Error) => void,
): Unsubscribe {
  const database = requireDb();
  const q = query(collection(database, "storefront_v2_listings"), where("status", "==", "active"));
  return onSnapshot(q, (snapshot) => {
    onData(snapshot.docs.map((item) => ({ id: item.id, ...item.data() } as Listing)));
  }, (error) => onError?.(error));
}

/**
 * Creates a buyer order with a server-side price snapshot.
 * Payment approval, PIN generation/verification, delivery confirmation,
 * commission calculation and seller payouts are intentionally backend-only.
 */
export async function createOrder(listingId: string, buyerId: string) {
  const database = requireDb();
  if (!buyerId) throw new Error("يجب تسجيل الدخول أولاً.");
  const listingRef = doc(database, "storefront_v2_listings", listingId);
  const orderRef = doc(collection(database, "storefront_v2_orders"));
  await runTransaction(database, async (transaction) => {
    const listingSnapshot = await transaction.get(listingRef);
    if (!listingSnapshot.exists()) throw new Error("المنتج غير موجود.");
    const listing = listingSnapshot.data();
    if (listing.status !== "active") throw new Error("المنتج غير متاح للطلب.");
    if (listing.sellerId === buyerId) throw new Error("لا يمكنك طلب منتجك.");
    transaction.set(orderRef, {
      listingId,
      buyerId,
      sellerId: listing.sellerId,
      titleSnapshot: listing.title,
      priceSnapshot: listing.price,
      status: "pending_payment",
      paymentStatus: "unverified",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  });
  return orderRef.id;
}
