import {
  addDoc, collection, doc, onSnapshot, query, serverTimestamp, where,
  type Unsubscribe,
} from "firebase/firestore";
import { db, storage } from "./firebase";
import { getDownloadURL, ref as storageRef, uploadBytes } from "firebase/storage";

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


export async function uploadListingImages(files: File[], sellerId: string): Promise<string[]> {
  const bucket = storage;
  if (!bucket) throw new Error("تخزين الصور غير مربوط بعد.");
  if (!sellerId) throw new Error("يجب تسجيل الدخول أولاً.");
  if (files.length > 8) throw new Error("الحد الأقصى 8 صور للإعلان.");
  const allowed = new Set(["image/jpeg", "image/png", "image/webp"]);
  for (const file of files) {
    if (!allowed.has(file.type)) throw new Error("ارفع صور JPG أو PNG أو WebP فقط.");
    if (file.size > 8 * 1024 * 1024) throw new Error("حجم الصورة الواحدة يجب ألا يتجاوز 8 ميجابايت.");
  }
  return Promise.all(files.map(async (file, index) => {
    const extension = file.type === "image/png" ? "png" : file.type === "image/webp" ? "webp" : "jpg";
    const path = `listing-images/${sellerId}/${Date.now()}-${index}-${crypto.randomUUID()}.${extension}`;
    const target = storageRef(bucket, path);
    await uploadBytes(target, file, { contentType: file.type });
    return getDownloadURL(target);
  }));
}

// Order creation, payment verification, PIN handling, receipt confirmation,
// 5% commission and seller payouts are intentionally reserved for trusted backend code.
export function getListingReference(listingId: string) {
  return doc(requireDb(), "storefront_v2_listings", listingId);
}
