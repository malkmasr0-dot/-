import { getApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import { getAuth, onAuthStateChanged } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import { getFirestore, collection, getDocs, query, where, limit, doc, writeBatch, serverTimestamp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

const ownerEmail = "malkmasr0@gmail.com";
const app = getApp();
const auth = getAuth(app);
const db = getFirestore(app, "ai-studio-android-7b35a918-7e52-4acd-a366-7885bb8cabb2");
const root = document.querySelector("#listings-list");
const safe = value => String(value ?? "").replace(/[&<>"']/g, char => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[char]));
let activeUser = null;
let cachedListings = [];
let lastRenderedHTML = "";

async function loadListings() {
  if (!activeUser || !root) return;
  root.innerHTML = '<p class="muted">جاري تحميل الإعلانات…</p>';
  try {
    const snapshot = await getDocs(query(collection(db, "listings"), where("status", "in", ["AVAILABLE", "RESERVED", "SOLD"]), limit(500)));
    cachedListings = snapshot.docs.map(item => ({ id: item.id, ...item.data() }));
    renderListings();
  } catch (error) {
    root.innerHTML = '<p class="muted">تعذر تحميل الإعلانات: ' + safe(error.message) + '</p>';
    lastRenderedHTML = root.innerHTML;
  }
}

function renderListings() {
  if (!cachedListings.length) {
    root.innerHTML = '<div class="empty">لا توجد إعلانات.</div>';
    lastRenderedHTML = root.innerHTML;
    return;
  }
  root.innerHTML = cachedListings.slice(0, 100).map(item => {
    const action = item.status === "AVAILABLE"
      ? '<button class="reject" data-listing-action="pause" data-id="' + safe(item.id) + '">إيقاف الإعلان</button>'
      : item.status === "RESERVED"
        ? '<button class="approve" data-listing-action="restore" data-id="' + safe(item.id) + '">إعادة إتاحة الإعلان</button>'
        : '<small>مباع — لا إجراء</small>';
    return '<article class="record"><div><b>' + safe(item.title || "إعلان") + '</b><p>' + safe(item.governorate || "") + ' · ' + safe(item.status) + '</p><small>' + safe(item.id) + '</small></div><div class="actions">' + action + '</div></article>';
  }).join("");
  lastRenderedHTML = root.innerHTML;
}

if (root) new MutationObserver(() => {
  if (root.innerHTML !== lastRenderedHTML && activeUser) renderListings();
}).observe(root, { childList: true });

root?.addEventListener("click", async event => {
  const button = event.target.closest("[data-listing-action]");
  if (!button || !activeUser) return;
  const nextStatus = button.dataset.listingAction === "pause" ? "RESERVED" : "AVAILABLE";
  const prompt = nextStatus === "RESERVED"
    ? "إيقاف ظهور الإعلان مؤقتًا؟ يمكن إتاحته مرة أخرى لاحقًا."
    : "إعادة إتاحة الإعلان للزوار؟";
  if (!confirm(prompt)) return;
  button.disabled = true;
  try {
    const batch = writeBatch(db);
    batch.update(doc(db, "listings", button.dataset.id), { status: nextStatus, updatedAt: serverTimestamp() });
    const audit = doc(collection(db, "owner_audit_logs"));
    batch.set(audit, {
      actorUid: activeUser.uid,
      actorEmail: activeUser.email || "",
      action: nextStatus === "RESERVED" ? "LISTING_PAUSED" : "LISTING_RESTORED",
      targetType: "listing",
      targetId: button.dataset.id,
      details: "تغيير حالة الإعلان من لوحة المالك",
      createdAt: serverTimestamp()
    });
    await batch.commit();
    await loadListings();
  } catch (error) {
    alert("تعذر تحديث الإعلان: " + error.message);
    button.disabled = false;
  }
});

onAuthStateChanged(auth, user => {
  activeUser = user && user.email === ownerEmail && user.emailVerified ? user : null;
  if (activeUser) loadListings();
});
document.querySelector("#refresh")?.addEventListener("click", () => loadListings());
