import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import { getAuth, GoogleAuthProvider, signInWithPopup, signInWithRedirect, getRedirectResult, setPersistence, browserLocalPersistence, signOut, onAuthStateChanged } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import { getFirestore, collection, query, where, getDocs, addDoc, serverTimestamp, doc, getDoc, setDoc, updateDoc, deleteDoc, writeBatch, onSnapshot, orderBy, limit } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";
import { getStorage, ref as storageRef, uploadBytes, getDownloadURL } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-storage.js";

// Public Firebase client configuration for the existing مستعملك project.
const firebaseConfig = {
  apiKey: "AIzaSyAN-sNPyPBeX3d5QES3ubeJvCokK2OR-pI",
  authDomain: "gen-lang-client-0472662070.firebaseapp.com",
  projectId: "gen-lang-client-0472662070",
  storageBucket: "gen-lang-client-0472662070.firebasestorage.app",
  messagingSenderId: "708529681695",
  appId: "1:708529681695:web:9a2700971200b9ea006c2a"
};
const FIRESTORE_DATABASE_ID = "(default)";
const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);
const storage = getStorage(app);
const provider = new GoogleAuthProvider();
provider.setCustomParameters({ prompt: "select_account" });

const $ = (s) => document.querySelector(s);
const state = { user: null, listings: [], category: "ALL", search: "", view: "all", location: "", minPrice: "", maxPrice: "", activeConversationId: null, conversations: [], savedSearches: [], selectedSellerId: null, selectedSellerName: "", visualSearchActive: false, visualSearchMatches: [] };
const DISCOVERY_PREFS_KEY = "mosta3mlak_discovery_preferences_v1";
function readDiscoveryPrefs() {
  try { return JSON.parse(localStorage.getItem(DISCOVERY_PREFS_KEY) || "{}"); } catch (_) { return {}; }
}
function saveDiscoveryPrefs(prefs) {
  try { localStorage.setItem(DISCOVERY_PREFS_KEY, JSON.stringify(prefs)); } catch (_) {}
}
function recordDiscoverySignal(item) {
  const prefs=readDiscoveryPrefs(); prefs.categories=prefs.categories||{}; prefs.locations=prefs.locations||{};
  prefs.categories[item.category]=Math.min(100,Number(prefs.categories[item.category]||0)+1);
  if(item.governorate) prefs.locations[item.governorate]=Math.min(100,Number(prefs.locations[item.governorate]||0)+1);
  prefs.lastSeenAt=Date.now(); saveDiscoveryPrefs(prefs);
}
function listingTimestamp(item) {
  return Number(item.createdAt?.seconds || (item.createdAt?.toDate ? item.createdAt.toDate().getTime()/1000 : 0));
}
function listingPopularity(item) {
  return Number(item.viewsCount||item.viewCount||item.views||0)+Number(item.favoriteCount||item.favoritesCount||0)*3+Number(item.inquiriesCount||item.messagesCount||0)*4;
}
function personalizedScore(item,prefs) {
  let score=0;
  for(const saved of state.savedSearches) if(matchesSavedSearch(item,saved)) score+=12;
  score+=Number(prefs.categories?.[item.category]||0)*2;
  score+=Number(prefs.locations?.[item.governorate]||0)*1.5;
  score+=Math.max(0,8-Math.max(0,(Date.now()/1000-listingTimestamp(item))/86400));
  return score;
}
function renderDiscovery() {
  const host=$("#discovery-hub"); if(!host) return;
  const available=state.listings.filter(x=>x.status==="AVAILABLE"||!x.status);
  if(!available.length){host.hidden=true;return;} host.hidden=false;
  const prefs=readDiscoveryPrefs();
  const latest=[...available].sort((a,b)=>listingTimestamp(b)-listingTimestamp(a)).slice(0,6);
  const recommended=[...available].sort((a,b)=>personalizedScore(b,prefs)-personalizedScore(a,prefs)).slice(0,6);
  const popular=[...available].sort((a,b)=>listingPopularity(b)-listingPopularity(a)||listingTimestamp(b)-listingTimestamp(a)).slice(0,6);
  const groups=new Map(); for(const x of available){const k=x.category||"OTHER";if(!groups.has(k))groups.set(k,[]);groups.get(k).push(Number(x.priceEgp||0));}
  const deals=[];
  for(const x of available){const prices=(groups.get(x.category||"OTHER")||[]).filter(v=>v>0).sort((a,b)=>a-b);if(prices.length<3)continue;const median=prices[Math.floor(prices.length/2)];if(Number(x.priceEgp||0)<=median*.8)deals.push({...x,dealReferencePrice:median});}
  deals.sort((a,b)=>(a.priceEgp/a.dealReferencePrice)-(b.priceEgp/b.dealReferencePrice));
  const cards=items=>items.map(x=>{const img=x.displayImageUrl||"";return `<button type="button" class="discovery-card" data-discovery-id="${safe(x.id)}"><span class="discovery-image">${img?`<img loading="lazy" src="${safe(img)}" alt="">`:"🛍️"}</span><b>${safe(x.title)}</b><strong>${money(x.priceEgp)}</strong><small>📍 ${safe(x.governorate||"ملوي")}</small></button>`;}).join("");
  const section=(title,note,items)=>items.length?`<section class="discovery-section"><div class="discovery-heading"><h2>${title}</h2><p>${note}</p></div><div class="discovery-row">${cards(items)}</div></section>`:"";
  host.innerHTML=section("اختارنا لك","اقتراحات حسب الأقسام والأماكن اللي بتتابعها وبحثك المحفوظ.",recommended)+section("نبض مستعملك","أحدث الإعلانات المتاحة في سوقك المحلي.",latest)+section("الأكثر نشاطًا","ترتيب حسب إشارات المشاهدة والمفضلة والاستفسارات المسجلة إن توفرت.",popular)+section("لقطات وأسعار مميزة","سعر أقل من وسيط أسعار نفس القسم عند توافر بيانات مقارنة كافية.",deals.slice(0,6));
}

let conversationsUnsubscribe = null;
let messagesUnsubscribe = null;
let notificationsUnsubscribe = null;
let listingsUnsubscribe = null;
let savedSearchesUnsubscribe = null;
let activePriceAlertListing = null;
let activeSwapTargetListing = null;
let activeAuctionListing = null;
let listingSnapshotInitialized = false;
let knownListingIds = new Set();
const money = (v) => new Intl.NumberFormat("ar-EG").format(Number(v || 0)) + " ج.م";
const MARKET_CATEGORIES = [
  ["WOMEN_SHOES","شوزات حريمي","👠","photo-1543163521-1bf539c55dd2"],
  ["WOMENS_CLOTHING","ملابس حريمي","👗","photo-1483985988355-763728e1935b"],
  ["KIDS_CLOTHING","ملابس أطفال","🧒","photo-1519238263530-99bdd11df2ea"],
  ["ACCESSORIES","إكسسوارات","💍","photo-1611652022419-a9419f74343d"],
  ["BAGS","شنط","👜","photo-1584917865442-de89df76afd3"],
  ["BEAUTY","ميك أب وعناية","💄","photo-1596462502278-27bfdc403348"],
  ["WATCHES","ساعات","⌚","photo-1523275335684-37898b6baf30"]
];
const ALLOWED_CATEGORIES = new Set(MARKET_CATEGORIES.map(([id])=>id));
const categoryNames = Object.fromEntries(MARKET_CATEGORIES.map(([id,label])=>[id,label]));
function setupCategories() {
  const tiles=$("#category-tiles"), chips=$("#category-chips"), select=document.querySelector('[name="category"]');
  if (tiles) tiles.innerHTML=MARKET_CATEGORIES.map(([id,label,emoji,photo])=>{const image=`https://images.unsplash.com/${photo}?auto=format&fit=crop&w=900&q=85`;return `<button type="button" class="category-tile" data-category="${id}" aria-label="${label}"><img src="${image}" alt="" loading="lazy" decoding="async"><span class="category-emoji" aria-hidden="true">${emoji}</span><b>${label}</b><i aria-hidden="true">‹</i></button>`;}).join("");
  if (chips) chips.innerHTML='<button class="chip active" data-category="ALL">الكل</button>'+MARKET_CATEGORIES.map(([id,label])=>`<button class="chip" data-category="${id}">${label}</button>`).join("");
  if (select) select.innerHTML=MARKET_CATEGORIES.map(([id,label])=>`<option value="${id}">${label}</option>`).join("");
}
setupCategories();
// Keep listings created before the bags-to-women's-clothing change visible.
const normalizeCategory = (value) => {
  const category = String(value || "").trim().toUpperCase();
  if (["HANDBAGS", "BACKPACKS", "CROSSBODY"].includes(category)) return "BAGS";
  if (category === "SHOES") return "WOMEN_SHOES";
  return category;
};
const normalizeArabicLocation = (value) => String(value || "").trim().replace(/[أإآ]/g, "ا").replace(/ى/g, "ي").replace(/\s+/g, " ");
const LAUNCH_CENTERS = ["ملوي","ديرمواس","أبو قرقاص","المنيا","سمالوط","مطاي","بني مزار","مغاغة","العدوة","أسيوط","ديروط","القوصية","منفلوط","أبنوب","الفتح","أبو تيج","صدفا","الغنايم","ساحل سليم","البداري"].map(normalizeArabicLocation);
const isLaunchArea = (value) => {
  const location = normalizeArabicLocation(value);
  return LAUNCH_CENTERS.some(center => location.includes(center));
};
const conditionNames = { NEW_WITH_TAGS:"جديد بالتيكت", LIKE_NEW:"كالجديد", GOOD:"استعمال نظيف ممتاز", FAIR:"حالة جيدة" };
const safe = (v) => String(v ?? "").replace(/[&<>"']/g, c => ({ "&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;" }[c]));
function toast(message) { const el=$("#toast"); el.textContent=message; el.classList.add("show"); setTimeout(()=>el.classList.remove("show"),2600); }
function notice(message, error=false) { const el=$("#notice"); el.textContent=message; el.classList.toggle("error",error); }
function imageSource(value) {
  if (value == null || value === "") return "";
  let candidate = value;
  if (typeof candidate === "object") {
    candidate = candidate.url || candidate.downloadURL || candidate.downloadUrl ||
      candidate.imageUrl || candidate.src || candidate.dataUrl || candidate.data ||
      candidate.imageBase64 || candidate.base64 || "";
  }
  if (typeof candidate !== "string") return "";
  let s = candidate.trim();
  if (!s) return "";
  if ((s.startsWith("{") && s.endsWith("}")) || (s.startsWith("[") && s.endsWith("]"))) {
    try { return imageSource(JSON.parse(s)); } catch (_) {}
  }
  if (/^(https?:\/\/|data:image\/|blob:)/i.test(s)) return s;
  if (/^gs:\/\//i.test(s)) return "";
  if (/^data:/i.test(s)) return s;
  // Raw Base64 (including URL-safe Base64) from older Android and web records.
  s = s.replace(/^base64,/i, "").replace(/\s+/g, "").replace(/-/g, "+").replace(/_/g, "/");
  if (!/^[A-Za-z0-9+/]*={0,2}$/.test(s) || s.length < 16) return "";
  const mime = s.startsWith("iVBOR") ? "image/png" :
    (s.startsWith("UklGR") ? "image/webp" :
    (s.startsWith("R0lGOD") ? "image/gif" : "image/jpeg"));
  return "data:" + mime + ";base64," + s;
}
async function resolveImageSource(value) {
  let candidate = value;
  if (candidate && typeof candidate === "object") {
    candidate = candidate.url || candidate.downloadURL || candidate.downloadUrl || candidate.imageUrl || candidate.src || candidate.dataUrl || candidate.data || candidate.imageBase64 || candidate.base64 || "";
  }
  if (typeof candidate === "string" && /^gs:\/\//i.test(candidate.trim())) {
    try { return await getDownloadURL(storageRef(storage, candidate.trim())); }
    catch (error) { console.warn("Could not resolve Firebase Storage image:", error); return ""; }
  }
  return imageSource(candidate);
}
async function resolveListingImage(item) {
  for (const candidate of [item.imageUrl, item.photoUrl, item.imageBase64, item.image, item.photo]) {
    const resolved = await resolveImageSource(candidate);
    if (resolved) return resolved;
  }
  return "";
}
function updatePriceSuggestion() {
  const hint = $("#price-suggestion");
  const category = $("#listing-form")?.elements?.category?.value;
  if (!hint || !category) return;
  const prices = state.listings
    .filter(item => item.category === category && Number(item.priceEgp) > 0)
    .map(item => Number(item.priceEgp))
    .sort((a,b) => a-b);
  if (!prices.length) { hint.textContent = ""; return; }
  const middle = Math.floor(prices.length / 2);
  const median = prices.length % 2 ? prices[middle] : Math.round((prices[middle-1] + prices[middle]) / 2);
  hint.textContent = `وسيط الأسعار المعروضة في القسم حاليًا: ${money(median)} — مؤشر استرشادي فقط.`;
}
function refreshLocationFilter() {
  const select = $("#location-filter");
  if (!select) return;
  const current = state.location;
  // Show every supported town/village from the listing form, even before it has listings.
  const listingLocationSelect = document.querySelector('#listing-form [name="governorate"]');
  const locations = [...new Set(
    [...(listingLocationSelect?.options || [])]
      .map(option => option.value || option.textContent.trim())
      .filter(Boolean)
  )].sort((a,b) => a.localeCompare(b, "ar"));
  select.innerHTML = '<option value="">كل الأماكن</option>' + locations.map(location => `<option value="${safe(location)}">${safe(location)}</option>`).join("");
  select.value = locations.includes(current) ? current : "";
  if (!locations.includes(current)) state.location = "";
}

const visualHistogramCache = new Map();
function imageHistogram(source) {
  const width = 28, height = 28;
  const canvas = document.createElement("canvas"); canvas.width = width; canvas.height = height;
  const context = canvas.getContext("2d", { willReadFrequently: true });
  context.drawImage(source, 0, 0, width, height);
  const pixels = context.getImageData(0, 0, width, height).data;
  const bins = new Array(64).fill(0);
  for (let i = 0; i < pixels.length; i += 4) {
    if (pixels[i + 3] < 32) continue;
    const r = pixels[i] >> 6, g = pixels[i + 1] >> 6, b = pixels[i + 2] >> 6;
    bins[r * 16 + g * 4 + b]++;
  }
  const total = bins.reduce((sum, value) => sum + value, 0) || 1;
  return bins.map(value => value / total);
}
function loadVisualImage(url) {
  return new Promise((resolve, reject) => {
    const image = new Image(); image.crossOrigin = "anonymous";
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error("image-load-failed"));
    image.src = url;
  });
}
function visualSimilarity(a, b) {
  let intersection = 0;
  for (let i = 0; i < a.length; i++) intersection += Math.min(a[i], b[i]);
  return intersection;
}
async function runVisualSearch(file) {
  const status = $("#visual-search-status");
  if (!file || !file.type.startsWith("image/")) { toast("اختاري ملف صورة صالح."); return; }
  if (file.size > 12 * 1024 * 1024) { toast("حجم الصورة لازم يكون أقل من 12 ميجابايت."); return; }
  state.visualSearchActive = false; state.visualSearchMatches = [];
  status.textContent = "بنحلل الصورة ونقارنها بصور المنتجات المتاحة…";
  try {
    const queryImage = await createImageBitmap(file);
    const queryHistogram = imageHistogram(queryImage);
    queryImage.close?.();
    const candidates = await Promise.all(state.listings.filter(item => item.displayImageUrl).map(async item => {
      try {
        let histogram = visualHistogramCache.get(item.displayImageUrl);
        if (!histogram) {
          const image = await loadVisualImage(item.displayImageUrl);
          histogram = imageHistogram(image);
          visualHistogramCache.set(item.displayImageUrl, histogram);
        }
        return { id: item.id, score: visualSimilarity(queryHistogram, histogram) };
      } catch (_) { return null; }
    }));
    const matches = candidates.filter(Boolean).sort((a,b)=>b.score-a.score).slice(0,12);
    if (!matches.length || matches[0].score < 0.22) {
      status.textContent = "ملقيناش صور منتجات قابلة للمقارنة حاليًا. جرّبي صورة أوضح أو ارجعي للبحث النصي.";
      toast("مفيش صور مشابهة كفاية في الإعلانات المتاحة.");
      return;
    }
    state.visualSearchMatches = matches;
    state.visualSearchActive = true;
    state.search = ""; $("#search-input").value = "";
    status.textContent = `تم العثور على ${matches.length} منتجات مرتبة حسب التشابه البصري التقريبي. اضغطي مسح البحث للرجوع لكل المنتجات.`;
    render();
  } catch (error) {
    console.warn("Visual search failed:", error);
    status.textContent = "الصورة دي مش مدعومة في المتصفح. جرّبي JPG أو PNG أو WebP.";
    toast("تعذر قراءة الصورة. جرّبي صيغة JPG أو PNG.");
  }
}
function render() {
  const term=state.search.trim().toLocaleLowerCase("ar");
  const minPrice = state.minPrice === "" ? 0 : Number(state.minPrice);
  const maxPrice = state.maxPrice === "" ? Number.POSITIVE_INFINITY : Number(state.maxPrice);
  let items=state.listings.filter(x => (state.category==="ALL" || x.category===state.category) &&
    (state.view!=="mine" || (state.user && x.sellerId===state.user.uid)) &&
    (state.view!=="seller" || (state.selectedSellerId && x.sellerId===state.selectedSellerId)) &&
    (!state.location || x.governorate === state.location) &&
    Number(x.priceEgp || 0) >= minPrice && Number(x.priceEgp || 0) <= maxPrice &&
    (!term || [x.title,x.description,x.brand,x.governorate,x.area].join(" ").toLocaleLowerCase("ar").includes(term)));
  if (state.visualSearchActive) {
    const scores = new Map(state.visualSearchMatches.map(match => [match.id, match.score]));
    items = items.filter(item => scores.has(item.id)).sort((a,b) => scores.get(b.id) - scores.get(a.id));
  }
  if (!state.visualSearchActive) {
    const sort=$("#sort-select").value;
    if(sort==="low") items.sort((a,b)=>(a.priceEgp||0)-(b.priceEgp||0));
    else if(sort==="high") items.sort((a,b)=>(b.priceEgp||0)-(a.priceEgp||0));
    else items.sort((a,b)=>Number(b.createdAt?.seconds||0)-Number(a.createdAt?.seconds||0));
  }
  $("#results-count").textContent=state.view==="seller" ? `متجر ${state.selectedSellerName || "البائع"} · ${items.length} إعلان` : items.length+" إعلان";
  $("#product-grid").innerHTML=items.map(x=>{
    const img=x.displayImageUrl || "";
    return `<article class="product-card" data-id="${safe(x.id)}">
      <div class="product-image">${img?`<img loading="lazy" src="${safe(img)}" alt="${safe(x.title)}" decoding="async">`:'<span class="image-placeholder">🛍️</span>'}
      <span class="product-tag">${safe(categoryNames[x.category]||"منتج")}</span></div>
      <div class="product-info"><h3>${safe(x.title)}</h3><div class="product-price">${money(x.priceEgp)}</div>
      <div class="product-meta"><span>📍 ${safe(x.governorate||"ملوي")}</span><span>${safe(conditionNames[x.condition]||"متاح")}</span></div></div></article>`;
  }).join("");
  $("#empty-state").hidden=items.length!==0;
  $("#product-grid").hidden=items.length===0;
  renderDiscovery();
}
function matchesSavedSearch(item, saved) {
  const term = String(saved.searchTerm || "").trim().toLocaleLowerCase("ar");
  const min = saved.minPriceEgp == null ? 0 : Number(saved.minPriceEgp);
  const max = saved.maxPriceEgp == null ? Number.POSITIVE_INFINITY : Number(saved.maxPriceEgp);
  return (saved.category === "ALL" || !saved.category || item.category === saved.category) &&
    (!saved.location || item.governorate === saved.location) &&
    Number(item.priceEgp || 0) >= min && Number(item.priceEgp || 0) <= max &&
    (!term || [item.title,item.description,item.brand,item.governorate,item.area].join(" ").toLocaleLowerCase("ar").includes(term));
}
function watchSavedSearches(user) {
  if (savedSearchesUnsubscribe) savedSearchesUnsubscribe();
  savedSearchesUnsubscribe = null;
  state.savedSearches = [];
  if (!user) return;
  savedSearchesUnsubscribe = onSnapshot(
    query(collection(db, "users", user.uid, "saved_searches"), orderBy("createdAt", "desc"), limit(30)),
    snapshot => { state.savedSearches = snapshot.docs.map(item => ({ id:item.id, ...item.data() })); },
    error => console.warn("Saved search listener failed:", error)
  );
}

let priceAlertCheckRunning = false;
async function checkPriceAlertsAgainstCurrentListings() {
  if (!state.user || priceAlertCheckRunning || !state.listings.length) return;
  priceAlertCheckRunning = true;
  const uid = state.user.uid;
  try {
    const snapshot = await getDocs(query(collection(db, "price_alerts"), where("userId", "==", uid)));
    if (!state.user || state.user.uid !== uid) return;
    const activeAlerts = snapshot.docs.map(d => ({ id: d.id, ...d.data() })).filter(a => a.isActive);
    for (const alert of activeAlerts) {
      const listing = state.listings.find(item => item.id === alert.listingId);
      if (!listing || Number(listing.priceEgp) > Number(alert.targetPriceEgp)) continue;
      const batch = writeBatch(db);
      batch.update(doc(db, "price_alerts", alert.id), {
        isActive: false,
        lastKnownPriceEgp: Number(listing.priceEgp),
        updatedAt: serverTimestamp()
      });
      const notificationRef = doc(collection(db, "users", uid, "notifications"));
      batch.set(notificationRef, {
        senderId: uid,
        recipientId: uid,
        type: "PRICE_ALERT",
        title: "السعر وصل للحد اللي حددته",
        body: String(alert.listingTitle || "إعلان مستعملك").slice(0, 100) + " أصبح بسعر " + money(listing.priceEgp),
        conversationId: "",
        listingId: alert.listingId,
        alertId: alert.id,
        read: false,
        createdAt: serverTimestamp()
      });
      await batch.commit();
      toast("السعر نزل! " + alert.listingTitle + " وصل إلى " + money(listing.priceEgp));
    }
  } catch (error) {
    console.warn("Price alert check failed:", error);
  } finally {
    priceAlertCheckRunning = false;
  }
}

function loadListings() {
  // Browsing is public; new listings stream in while the storefront is open.
  if (listingsUnsubscribe) return;
  notice("بنحمّل الإعلانات المتاحة…");
  const q=query(collection(db,"listings"),where("status","==","AVAILABLE"));
  listingsUnsubscribe = onSnapshot(q, async snap => {
    const rawListings=snap.docs.map(d=>{const data=d.data();return {id:d.id,...data,category:normalizeCategory(data.category)};}).filter(x=>isLaunchArea(x.governorate) && ALLOWED_CATEGORIES.has(x.category));
    const currentIds = new Set(rawListings.map(item => item.id));
    if (listingSnapshotInitialized) {
      const newItems = rawListings.filter(item => !knownListingIds.has(item.id));
      const matchedCount = newItems.filter(item => state.savedSearches.some(saved => matchesSavedSearch(item, saved))).length;
      if (matchedCount) toast(`ظهر ${matchedCount} إعلان جديد يطابق بحثك المحفوظ.`);
    }
    knownListingIds = currentIds;
    listingSnapshotInitialized = true;
    state.listings=await Promise.all(rawListings.map(async item=>({...item,displayImageUrl:await resolveListingImage(item)})));
    checkPriceAlertsAgainstCurrentListings();
    notice(state.listings.length ? "الإعلانات المتاحة من سوق مستعملك المحلي." : "مفيش إعلانات منشورة لسه — كن أول واحد يعرض منتجه.");
    refreshLocationFilter();
    updatePriceSuggestion();
    render();
  }, err => {
    console.error("Listings listener failed:", err);
    state.listings=[];
    render();
    notice(err.code==="permission-denied"
      ? "الموقع شغال، لكن قراءة الإعلانات للزوار محتاجة السماح بالقراءة العامة في قواعد Firestore."
      : "تعذر تحميل الإعلانات حاليًا. حدّث الصفحة وجرب تاني.",true);
    $("#results-count").textContent="تعذر التحميل";
  });
}
let loginPending = false;
function updateLoginButton() {
  const button = $("#login-btn");
  button.disabled = loginPending;
  if (loginPending) {
    button.innerHTML = '<span class="login-label">جاري…</span>';
    button.title = "جاري تسجيل الدخول";
    button.setAttribute("aria-label", button.title);
    return;
  }
  if (state.user) {
    const photo = state.user.photoURL
      ? `<img class="header-avatar" src="${safe(state.user.photoURL)}" alt="">`
      : '<span class="header-avatar avatar-fallback">👤</span>';
    const name = safe((state.user.displayName || state.user.email || "حسابي").split(" ")[0]);
    button.innerHTML = `${photo}<span class="account-short-name">${name}</span>`;
    button.title = state.user.displayName || state.user.email || "حسابي";
  } else {
    button.innerHTML = '<span class="login-icon" aria-hidden="true">↪</span><span class="login-label">دخول</span>';
    button.title = "تسجيل الدخول";
  }
  button.setAttribute("aria-label", button.title);
}
function authErrorMessage(err) {
  const messages = {
    "auth/unauthorized-domain":"نطاق الموقع غير مضاف في Firebase Authentication.",
    "auth/popup-blocked":"المتصفح منع نافذة الدخول. افتح الموقع في Chrome وجرب تاني.",
    "auth/operation-not-allowed":"تسجيل الدخول باستخدام Google غير مفعّل في Firebase.",
    "auth/network-request-failed":"مشكلة في الاتصال بالإنترنت. حاول تاني.",
    "auth/unauthorized-continue-uri":"رابط الرجوع بعد تسجيل الدخول غير مسموح به.",
    "auth/popup-closed-by-user":"تم إغلاق نافذة Google قبل اكتمال تسجيل الدخول.",
    "auth/cancelled-popup-request":"فيه محاولة دخول أخرى مفتوحة. اقفلها وجرب تاني.",
    "auth/web-storage-unsupported":"المتصفح مانع التخزين اللازم لتسجيل الدخول. افتح الموقع في Chrome.",
    "auth/invalid-api-key":"مفتاح Firebase غير صحيح؛ راجع إعدادات المشروع.",
    "auth/invalid-continue-uri":"رابط الرجوع بعد تسجيل الدخول غير صحيح.",
    "auth/operation-not-supported-in-this-environment":"المتصفح لا يدعم طريقة تسجيل الدخول دي. افتح الموقع في Chrome."
  };
  return messages[err?.code] || "تعذر تسجيل الدخول. افتح الموقع في Chrome وحاول مرة تانية.";
}
async function login() {
  if (loginPending) return;
  loginPending = true;
  updateLoginButton();
  try {
    // Keep the user session on this browser, then prefer the direct popup flow.
    await setPersistence(auth, browserLocalPersistence);
    await signInWithPopup(auth, provider);
  } catch(err) {
    console.error("Google sign-in failed:", err?.code, err);
    // Some mobile browsers block popups; use redirect only as a fallback.
    if (["auth/popup-blocked", "auth/operation-not-supported-in-this-environment"].includes(err?.code)) {
      try {
        await signInWithRedirect(auth, provider);
        return;
      } catch(redirectErr) {
        console.error("Google redirect sign-in failed:", redirectErr?.code, redirectErr);
        toast(authErrorMessage(redirectErr));
      }
    } else {
      toast(authErrorMessage(err));
    }
  } finally {
    loginPending = false;
    updateLoginButton();
  }
}

// Complete and surface errors from Google redirect sign-in after returning.
getRedirectResult(auth).then(result => {
  if (result?.user) {
    state.user = result.user;
    updateLoginButton();
    toast("تم تسجيل الدخول بنجاح.");
  }
}).catch(err => {
  console.error("Google redirect result failed:", err?.code, err);
  toast(authErrorMessage(err));
});
$("#login-btn").addEventListener("click", async () => {
  if (state.user) {
    $("#account-name").textContent = state.user.displayName || "حسابي";
    $("#account-email").textContent = state.user.email || "";
    $("#account-avatar").innerHTML = state.user.photoURL
      ? `<img src="${safe(state.user.photoURL)}" alt="صورة الحساب">`
      : "👤";
    $("#account-dialog").showModal();
  } else {
    await login();
  }
});
$("#account-signout").addEventListener("click", async () => {
  try { await signOut(auth); $("#account-dialog").close(); toast("تم تسجيل الخروج."); }
  catch(err) { console.error("Sign-out failed:", err); toast("تعذر تسجيل الخروج. حاول تاني."); }
});
async function saveCurrentSearch() {
  if (!state.user) { toast("سجّل الدخول لحفظ البحث."); login(); return; }
  const searchTerm = state.search.trim().slice(0,80);
  const category = state.category || "ALL";
  const location = state.location || "";
  const minPriceEgp = state.minPrice === "" ? null : Math.trunc(Number(state.minPrice));
  const maxPriceEgp = state.maxPrice === "" ? null : Math.trunc(Number(state.maxPrice));
  if (minPriceEgp !== null && maxPriceEgp !== null && minPriceEgp > maxPriceEgp) {
    toast("أقل سعر لازم يكون أقل من أعلى سعر."); return;
  }
  if (!searchTerm && category === "ALL" && !location && minPriceEgp === null && maxPriceEgp === null) {
    toast("اختار كلمة بحث أو فلتر واحد على الأقل."); return;
  }
  const name = searchTerm || categoryNames[category] || (location ? "إعلانات " + location : "بحث محفوظ");
  try {
    await addDoc(collection(db, "users", state.user.uid, "saved_searches"), {
      userId: state.user.uid, name: name.slice(0,80), searchTerm, category, location,
      minPriceEgp, maxPriceEgp, createdAt: serverTimestamp()
    });
    toast("اتحفظ البحث في حسابك.");
  } catch (error) {
    console.error("Could not save search:", error);
    toast("تعذر حفظ البحث. حاول تاني.");
  }
}
async function openSavedSearches() {
  if (!state.user) { toast("سجّل الدخول لعرض بحثك المحفوظ."); login(); return; }
  $("#saved-searches-dialog").showModal();
  const list = $("#saved-search-list");
  list.innerHTML = '<p class="dialog-sub">بنحمّل عمليات البحث المحفوظة…</p>';
  try {
    const snapshot = await getDocs(query(
      collection(db, "users", state.user.uid, "saved_searches"),
      orderBy("createdAt", "desc"), limit(30)
    ));
    state.savedSearches = snapshot.docs.map(item => ({ id:item.id, ...item.data() }));
    renderSavedSearches();
  } catch (error) {
    console.error("Could not load saved searches:", error);
    list.innerHTML = '<p class="dialog-sub">تعذر تحميل بحثك المحفوظ.</p>';
  }
}
function renderSavedSearches() {
  const list = $("#saved-search-list");
  if (!state.savedSearches.length) {
    list.innerHTML = '<p class="dialog-sub">لسه مفيش عمليات بحث محفوظة.</p>'; return;
  }
  list.innerHTML = state.savedSearches.map(item => `
    <article class="saved-search-row">
      <div><b>${safe(item.name || "بحث محفوظ")}</b><small>${safe(item.location || "كل الأماكن")} · ${safe(item.category === "ALL" ? "كل الأقسام" : categoryNames[item.category] || "قسم محدد")}</small></div>
      <div class="saved-search-buttons">
        <button type="button" data-saved-apply="${safe(item.id)}">عرض</button>
        <button type="button" data-saved-delete="${safe(item.id)}" aria-label="حذف البحث">حذف</button>
      </div>
    </article>`).join("");
}
$("#save-search-btn")?.addEventListener("click", saveCurrentSearch);
$("#saved-searches-btn")?.addEventListener("click", openSavedSearches);
$("#saved-search-list")?.addEventListener("click", async event => {
  const apply = event.target.closest("[data-saved-apply]");
  const remove = event.target.closest("[data-saved-delete]");
  if (apply) {
    const item = state.savedSearches.find(entry => entry.id === apply.dataset.savedApply);
    if (!item) return;
    state.search = item.searchTerm || "";
    state.category = item.category || "ALL";
    state.location = item.location || "";
    state.minPrice = item.minPriceEgp == null ? "" : String(item.minPriceEgp);
    state.maxPrice = item.maxPriceEgp == null ? "" : String(item.maxPriceEgp);
    $("#search-input").value = state.search;
    $("#location-filter").value = state.location;
    $("#min-price").value = state.minPrice;
    $("#max-price").value = state.maxPrice;
    document.querySelectorAll("#category-chips [data-category]").forEach(button => button.classList.toggle("active", button.dataset.category === state.category));
    $("#saved-searches-dialog").close();
    render();
  } else if (remove && state.user) {
    const id = remove.dataset.savedDelete;
    try {
      await deleteDoc(doc(db, "users", state.user.uid, "saved_searches", id));
      state.savedSearches = state.savedSearches.filter(entry => entry.id !== id);
      renderSavedSearches();
      toast("تم حذف البحث المحفوظ.");
    } catch (error) {
      console.error("Could not delete saved search:", error);
      toast("تعذر حذف البحث.");
    }
  }
});
$("#account-listings").addEventListener("click", () => {
  $("#account-dialog").close();
  state.view = "mine"; state.selectedSellerId = null; state.selectedSellerName = ""; state.category = "ALL"; render();
  $("#product-grid").scrollIntoView({behavior:"smooth",block:"start"});
});
onAuthStateChanged(auth,user=>{
  state.user=user;
  watchSavedSearches(user);
  updateLoginButton();
  $("#user-label").textContent=user?(user.displayName||"أهلاً بيك"):"";
  $("#account-name").textContent=user?.displayName||"حسابي";
  $("#account-email").textContent=user?.email||"";
  $("#account-avatar").innerHTML=user?.photoURL? `<img src="${safe(user.photoURL)}" alt="صورة الحساب">` : "👤";
  loadListings();
});
function openSell() {
  if(!state.user){toast("سجّل دخولك الأول بحساب Google");login();return;}
  $("#form-error").textContent="";
  updatePriceSuggestion();
  $("#sell-dialog").showModal();
}
$("#listing-form")?.elements?.category?.addEventListener("change", updatePriceSuggestion);
["#sell-btn","#hero-sell","#empty-sell"].forEach(s=>{const el=$(s);if(el)el.addEventListener("click",openSell);});
document.addEventListener("click",e=>{const close=e.target.closest("[data-close]");if(!close)return;const dialog=$("#"+close.dataset.close);if(dialog?.open)dialog.close();});
$("#search-input").addEventListener("input",e=>{state.search=e.target.value;state.visualSearchActive=false;state.visualSearchMatches=[];$("#visual-search-status").textContent="اختاري صورة منتج لعرض أقرب المنتجات المشابهة بصريًا.";render();});
$("#search-clear").addEventListener("click",()=>{$("#search-input").value="";state.search="";state.visualSearchActive=false;state.visualSearchMatches=[];$("#visual-search-status").textContent="اختاري صورة منتج لعرض أقرب المنتجات المشابهة بصريًا.";render();});
$("#visual-search-file")?.addEventListener("change",event=>{const file=event.target.files?.[0];if(file)runVisualSearch(file);event.target.value="";});

$("#open-buyer-request")?.addEventListener("click",()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#buyer-request-error").textContent="";
  $("#buyer-request-dialog").showModal();
});

$("#buyer-request-form")?.addEventListener("submit",async event=>{
  event.preventDefault();
  if(!state.user){toast("سجّلي الدخول أولاً");return;}
  const formEl=event.currentTarget;
  const form=new FormData(formEl);
  const minRaw=String(form.get("minPriceEgp")||"").trim();
  const maxRaw=String(form.get("maxPriceEgp")||"").trim();
  const min=minRaw?Number(minRaw):null, max=maxRaw?Number(maxRaw):null;
  const error=$("#buyer-request-error"); error.textContent="";
  if(min!==null&&max!==null&&min>max){error.textContent="الحد الأدنى أكبر من الحد الأقصى.";return;}
  const button=formEl.querySelector('[type="submit"]');button.disabled=true;
  try{
    await addDoc(collection(db,"buyer_requests"),{
      buyerId:state.user.uid,buyerName:(state.user.displayName||"عضو مستعملك").slice(0,60),
      title:String(form.get("title")||"").trim(),description:String(form.get("description")||"").trim().slice(0,500),
      category:String(form.get("category")||"WOMENS_CLOTHING"),size:String(form.get("size")||"").slice(0,20),
      condition:"",governorate:String(form.get("governorate")||"ملوي - المدينة"),
      minPriceEgp:min,maxPriceEgp:max,status:"OPEN",createdAt:serverTimestamp(),updatedAt:serverTimestamp()
    });
    formEl.reset();$("#buyer-request-dialog").close();toast("تم نشر طلب الشراء بنجاح.");
  }catch(err){console.error(err);error.textContent=err.message||"تعذر نشر الطلب. جرّبي مرة تانية.";}
  finally{button.disabled=false;}
});


$("#auction-create-form")?.addEventListener("submit",async event=>{
  event.preventDefault();
  const item=activeAuctionListing;
  if(!state.user||!item||item.sellerId!==state.user.uid)return;
  const startPrice=Number($("#auction-start-price").value);
  const increment=Number($("#auction-min-increment").value);
  const hours=Number($("#auction-duration").value);
  const error=$("#auction-create-error");error.textContent="";
  if(!Number.isInteger(startPrice)||startPrice<10||startPrice>500000||!Number.isInteger(increment)||increment<1||increment>50000){error.textContent="راجعي سعر البداية والزيادة.";return;}
  const button=event.currentTarget.querySelector('[type="submit"]');button.disabled=true;
  try{
    const startsAt=new Date(),endsAt=new Date(startsAt.getTime()+hours*3600000);
    await addDoc(collection(db,"product_auctions"),{
      listingId:item.id,sellerId:state.user.uid,sellerName:(state.user.displayName||"بائعة مستعملك").slice(0,60),
      title:item.title.slice(0,100),imageUrl:item.displayImageUrl||item.imageUrl||"",
      startingPriceEgp:startPrice,currentPriceEgp:startPrice,minimumIncrementEgp:increment,
      startsAt,endsAt,status:"SCHEDULED",createdAt:serverTimestamp(),updatedAt:serverTimestamp()
    });
    $("#auction-create-dialog").close();$("#detail-dialog").close();toast("تم إنشاء المزاد.");
  }catch(err){console.error(err);error.textContent=err.message||"تعذر إنشاء المزاد.";}
  finally{button.disabled=false;}
});
$("#open-auctions")?.addEventListener("click",async()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#auctions-list").innerHTML='<p class="dialog-sub">جاري تحميل المزادات…</p>';
  $("#auctions-dialog").showModal();
  try{
    const snap=await getDocs(query(collection(db,"product_auctions"),where("status","in",["SCHEDULED","LIVE"]),limit(40)));
    const auctions=snap.docs.map(d=>({id:d.id,...d.data()})).sort((a,b)=>(a.endsAt?.seconds||0)-(b.endsAt?.seconds||0));
    $("#auctions-list").innerHTML=auctions.length?auctions.map(a=>'<article class="saved-search-item"><div><b>'+safe(a.title)+'</b><small>السعر الحالي '+money(a.currentPriceEgp)+' · أقل زيادة '+money(a.minimumIncrementEgp)+' · '+safe(a.status)+'</small></div><button type="button" data-auction-bid="'+safe(a.id)+'">زايدي</button></article>').join(""):'<p class="dialog-sub">لا توجد مزادات متاحة حاليًا.</p>';
  }catch(err){console.error(err);$("#auctions-list").innerHTML='<p class="dialog-sub">تعذر تحميل المزادات.</p>';}
});
$("#auctions-list")?.addEventListener("click",async event=>{
  const button=event.target.closest("[data-auction-bid]");if(!button||!state.user)return;
  button.disabled=true;
  try{
    const auctionRef=doc(db,"product_auctions",button.dataset.auctionBid);
    const snap=await getDoc(auctionRef);if(!snap.exists())throw new Error("المزاد لم يعد متاحًا.");
    const auction=snap.data(),now=Date.now();
    const starts=auction.startsAt?.toDate?.().getTime?.()??0,ends=auction.endsAt?.toDate?.().getTime?.()??0;
    if(auction.sellerId===state.user.uid||now<starts||now>=ends||!["SCHEDULED","LIVE"].includes(auction.status))throw new Error("المزاد غير متاح للمزايدة الآن.");
    const minimum=Number(auction.currentPriceEgp)+Number(auction.minimumIncrementEgp);
    const amount=Number(window.prompt("أقل مزايدة "+money(minimum)+". اكتبي المبلغ:",""+minimum));
    if(!Number.isInteger(amount)||amount<minimum)throw new Error("المزايدة لازم تكون أعلى من الحد الأدنى.");
    const bidRef=doc(collection(db,"auction_bids")),batch=writeBatch(db);
    batch.set(bidRef,{auctionId:auctionRef.id,bidderId:state.user.uid,bidderName:(state.user.displayName||"عضو مستعملك").slice(0,60),amountEgp:amount,createdAt:serverTimestamp()});
    batch.update(auctionRef,{currentPriceEgp:amount,highestBidderId:state.user.uid,highestBidderName:(state.user.displayName||"عضو مستعملك").slice(0,60),lastBidId:bidRef.id,status:"LIVE",updatedAt:serverTimestamp()});
    await batch.commit();toast("تم تسجيل مزايدتك.");
    $("#open-auctions").click();
  }catch(err){toast(err.message||"تعذرت المزايدة.");}
  finally{button.disabled=false;}
});
$("#open-seller-verification")?.addEventListener("click",async()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#seller-verification-error").textContent="";
  $("#seller-verification-status").textContent="جاري التحقق من حالة طلبك…";
  $("#seller-verification-dialog").showModal();
  try{
    const snap=await getDoc(doc(db,"seller_verifications",state.user.uid));
    const data=snap.exists()?snap.data():null;
    const labels={PENDING:"طلبك قيد المراجعة.",VERIFIED:"حسابك موثّق بالفعل.",REJECTED:"تم رفض الطلب السابق. يمكنك تعديل البيانات وإعادة الإرسال."};
    $("#seller-verification-status").textContent=data?(labels[data.status]||"حالة التوثيق: "+data.status):"لم تقدمي طلب توثيق بعد.";
    $("#seller-verification-type").value=data?.documentType||"";
    $("#seller-verification-reference").value=data?.documentReference||"";
    $("#seller-verification-form").dataset.status=data?.status||"";
    $("#seller-verification-form").querySelector('[type="submit"]').disabled=!!data&&data.status!=="REJECTED";
  }catch(err){$("#seller-verification-status").textContent="تعذر تحميل حالة التوثيق.";}
});
$("#seller-verification-form")?.addEventListener("submit",async event=>{
  event.preventDefault();if(!state.user)return;
  const type=$("#seller-verification-type").value.trim(),reference=$("#seller-verification-reference").value.trim();
  const error=$("#seller-verification-error");error.textContent="";
  if(type.length<2||reference.length<5){error.textContent="اكتبي نوع الإثبات ورابطًا صالحًا.";return;}
  const button=event.currentTarget.querySelector('[type="submit"]');button.disabled=true;
  const payload={sellerId:state.user.uid,sellerName:(state.user.displayName||"بائعة مستعملك").slice(0,60),status:"PENDING",documentType:type.slice(0,40),documentReference:reference.slice(0,500),submittedAt:serverTimestamp()};
  try{
    const ref=doc(db,"seller_verifications",state.user.uid),existing=await getDoc(ref);
    if(existing.exists()){
      if(existing.data().status!=="REJECTED")throw new Error("طلبك موجود بالفعل أو تم توثيقه.");
      await updateDoc(ref,{status:"PENDING",documentType:payload.documentType,documentReference:payload.documentReference,submittedAt:serverTimestamp()});
    }else await setDoc(ref,payload);
    $("#seller-verification-status").textContent="تم إرسال طلب التوثيق للمراجعة.";
    $("#seller-verification-dialog").close();toast("تم إرسال طلب التوثيق.");
  }catch(err){error.textContent=err.message||"تعذر إرسال الطلب.";}
  finally{button.disabled=false;}
});
$("#open-rewards")?.addEventListener("click",async()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#rewards-balance").textContent="جاري تحميل رصيد النقاط…";$("#rewards-history").innerHTML="";
  $("#rewards-dialog").showModal();
  try{
    const [walletSnap,txSnap]=await Promise.all([
      getDoc(doc(db,"reward_wallets",state.user.uid)),
      getDocs(query(collection(db,"reward_transactions"),where("userId","==",state.user.uid),limit(30)))
    ]);
    const wallet=walletSnap.exists()?walletSnap.data():{pointsBalance:0,lifetimePoints:0};
    const formatPoints=(value)=>new Intl.NumberFormat("ar-EG").format(Number(value||0));
    $("#rewards-balance").innerHTML='<strong>'+formatPoints(wallet.pointsBalance)+' نقطة</strong><small>إجمالي النقاط المكتسبة: '+formatPoints(wallet.lifetimePoints)+' نقطة</small>';
    const tx=txSnap.docs.map(d=>d.data()).sort((a,b)=>(b.createdAt?.seconds||0)-(a.createdAt?.seconds||0));
    $("#rewards-history").innerHTML=tx.length?tx.map(x=>'<article class="saved-search-item"><div><b>'+safe(x.reason||"نقاط مستعملك")+'</b><small>'+formatPoints(x.points)+' نقطة</small></div></article>').join(""):'<p class="dialog-sub">لا توجد حركات نقاط مسجلة حتى الآن.</p>';
  }catch(err){console.error(err);$("#rewards-balance").textContent="تعذر تحميل رصيد النقاط.";}
});


$("#open-buyer-requests")?.addEventListener("click",async()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#buyer-requests-list").innerHTML='<p class="dialog-sub">جاري تحميل الطلبات…</p>';
  $("#buyer-requests-dialog").showModal();
  try{
    const snap=await getDocs(query(collection(db,"buyer_requests"),where("status","==","OPEN"),limit(40)));
    const requests=snap.docs.map(d=>({id:d.id,...d.data()})).sort((a,b)=>(b.createdAt?.seconds||0)-(a.createdAt?.seconds||0));
    $("#buyer-requests-list").innerHTML=requests.length?requests.map(r=>'<article class="saved-search-item"><div><b>'+safe(r.title)+'</b><small>'+safe(r.description||"")+' · '+safe(r.governorate||"")+' · '+safe(categoryNames[r.category]||r.category||"")+'</small><small>'+((r.minPriceEgp||r.maxPriceEgp)?'الميزانية: '+money(r.minPriceEgp||0)+' - '+money(r.maxPriceEgp||0):"بدون ميزانية محددة")+'</small></div></article>').join(""):'<p class="dialog-sub">لا توجد طلبات شراء مفتوحة حاليًا.</p>';
  }catch(err){console.error(err);$("#buyer-requests-list").innerHTML='<p class="dialog-sub">تعذر تحميل طلبات الشراء.</p>';}
});
$("#price-alert-form")?.addEventListener("submit",async event=>{
  event.preventDefault();
  const item=activePriceAlertListing;
  if(!state.user||!item)return;
  const target=Number($("#price-alert-target").value);
  const error=$("#price-alert-error");error.textContent="";
  if(!Number.isInteger(target)||target<10||target>=Number(item.priceEgp)){error.textContent="اختاري سعراً أقل من السعر الحالي.";return;}
  const button=event.currentTarget.querySelector('[type="submit"]');button.disabled=true;
  try{
    await addDoc(collection(db,"price_alerts"),{
      userId:state.user.uid,listingId:item.id,listingTitle:item.title.slice(0,100),
      targetPriceEgp:target,lastKnownPriceEgp:Number(item.priceEgp),isActive:true,
      createdAt:serverTimestamp(),updatedAt:serverTimestamp()
    });
    $("#price-alert-dialog").close();toast("اتفعّل تنبيه انخفاض السعر.");
  }catch(err){console.error(err);error.textContent=err.message||"تعذر تفعيل التنبيه.";}
  finally{button.disabled=false;}
});

$("#open-price-alerts")?.addEventListener("click",async()=>{
  if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
  $("#price-alerts-list").innerHTML='<p class="dialog-sub">جاري تحميل التنبيهات…</p>';
  $("#price-alerts-dialog").showModal();
  try{
    const snap=await getDocs(query(collection(db,"price_alerts"),where("userId","==",state.user.uid)));
    const alerts=snap.docs.map(d=>({id:d.id,...d.data()})).sort((a,b)=>(b.createdAt?.seconds||0)-(a.createdAt?.seconds||0));
    $("#price-alerts-list").innerHTML=alerts.length?alerts.map(a=>'<article class="saved-search-item"><div><b>'+safe(a.listingTitle)+'</b><small>نبّهيني عند '+money(a.targetPriceEgp)+' · آخر سعر '+money(a.lastKnownPriceEgp)+'</small></div><button type="button" data-delete-price-alert="'+safe(a.id)+'">حذف</button></article>').join(""):'<p class="dialog-sub">لسه مفيش تنبيهات أسعار.</p>';
  }catch(err){console.error(err);$("#price-alerts-list").innerHTML='<p class="dialog-sub">تعذر تحميل التنبيهات.</p>';}
});

$("#price-alerts-list")?.addEventListener("click",async event=>{
  const button=event.target.closest("[data-delete-price-alert]");if(!button||!state.user)return;
  button.disabled=true;
  try{await deleteDoc(doc(db,"price_alerts",button.dataset.deletePriceAlert));button.closest(".saved-search-item")?.remove();toast("تم حذف التنبيه.");}
  catch(err){button.disabled=false;toast("تعذر حذف التنبيه.");}
});

$("#swap-form")?.addEventListener("submit",async event=>{
  event.preventDefault();
  const target=activeSwapTargetListing;
  if(!state.user||!target)return;
  const own=state.listings.find(x=>x.id===$("#swap-own-listing").value&&x.sellerId===state.user.uid);
  const error=$("#swap-error");error.textContent="";
  if(!own){error.textContent="اختاري إعلاناً من إعلاناتك.";return;}
  const button=event.currentTarget.querySelector('[type="submit"]');button.disabled=true;
  try{
    await addDoc(collection(db,"product_swaps"),{
      listingId:target.id,listingTitle:target.title.slice(0,100),listingOwnerId:target.sellerId,listingOwnerName:(target.sellerName||"").slice(0,60),
      offeredListingId:own.id,offeredListingTitle:own.title.slice(0,100),offeredListingOwnerId:state.user.uid,offeredListingImageUrl:own.displayImageUrl||"",
      note:$("#swap-note").value.trim().slice(0,300),initiatorId:state.user.uid,recipientId:target.sellerId,
      status:"PENDING",createdAt:serverTimestamp(),updatedAt:serverTimestamp()
    });
    $("#swap-dialog").close();toast("تم إرسال طلب التبديل للبائع.");
  }catch(err){console.error(err);error.textContent=err.message||"تعذر إرسال طلب التبديل.";}
  finally{button.disabled=false;}
});

$("#sort-select").addEventListener("change",render);
$("#location-filter").addEventListener("change",e=>{state.location=e.target.value;render();});
$("#min-price").addEventListener("input",e=>{state.minPrice=e.target.value;render();});
$("#max-price").addEventListener("input",e=>{state.maxPrice=e.target.value;render();});
$("#clear-filters").addEventListener("click",()=>{
  state.location="";state.minPrice="";state.maxPrice="";state.view="all";state.selectedSellerId=null;state.selectedSellerName="";
  $("#location-filter").value="";$("#min-price").value="";$("#max-price").value="";
  render();
});
$("#category-chips").addEventListener("click",e=>{
  const b=e.target.closest("[data-category]"); if(!b)return;
  state.category=b.dataset.category;
  state.view="all"; state.selectedSellerId = null; state.selectedSellerName = "";
  document.querySelectorAll(".chip").forEach(x=>x.classList.toggle("active",x===b)); render();
});
$("#discovery-hub").addEventListener("click",event=>{
  const card=event.target.closest("[data-discovery-id]");if(!card)return;
  const target=$("#product-grid").querySelector(`[data-id="${CSS.escape(card.dataset.discoveryId)}"]`);
  if(target) target.click();
});
$("#product-grid").addEventListener("click",e=>{
  const card=e.target.closest("[data-id]");if(!card)return;
  const item=state.listings.find(x=>x.id===card.dataset.id);if(!item)return;
  recordDiscoverySignal(item);
  const img=item.displayImageUrl || "";
  $("#detail-content").innerHTML=`<button type="button" class="dialog-close" data-close="detail-dialog">×</button>
    ${img?`<img class="detail-image" src="${safe(img)}" alt="${safe(item.title)}">`:'<div class="product-image">🛍️</div>'}
    <h2>${safe(item.title)}</h2><div class="detail-price">${money(item.priceEgp)}</div>
    <div class="detail-meta"><span>${safe(categoryNames[item.category]||"منتج")}</span><span>${safe(conditionNames[item.condition]||"متاح")}</span><span>المقاس: ${safe(item.size||"—")}</span><span>📍 ${safe(item.governorate||"ملوي")}</span></div>
    <p class="detail-desc">${safe(item.description||"لا يوجد وصف إضافي.")}</p><p class="detail-desc">البائع: ${safe(item.sellerName||"عضو مستعملك")}</p>
    <a class="btn btn-ghost" target="_blank" rel="noopener" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(item.governorate||"ملوي")}">📍 افتحي المنطقة على الخريطة</a>
    <div class="detail-actions">
      <button type="button" class="btn btn-ghost" id="detail-store">زيارة متجر البائع</button>
      <button type="button" class="btn btn-ghost" id="detail-price-alert">🔔 تنبيه انخفاض السعر</button>
      <button type="button" class="btn btn-ghost" id="detail-swap">🔄 اقترحي تبديل</button>
      <a class="btn btn-ghost" target="_blank" rel="noopener" href="https://wa.me/?text=${encodeURIComponent("إعلان على مستعملك: "+item.title+" بسعر "+money(item.priceEgp)+" · "+window.location.origin)}">مشاركة واتساب</a>
    </div>
    ${state.user && item.sellerId===state.user.uid ? "<button type=\"button\" class=\"btn btn-ghost\" id=\"detail-create-auction\">🔨 اطرحيه في مزاد</button>" : ""}
    <button class="btn btn-primary btn-submit" id="detail-contact">راسل البائع</button>
    <section class="similar-products"><h3>منتجات شبهه</h3><div class="similar-row">${state.listings.filter(x=>x.id!==item.id&&x.category===item.category).sort((a,b)=>Math.abs(Number(a.priceEgp||0)-Number(item.priceEgp||0))-Math.abs(Number(b.priceEgp||0)-Number(item.priceEgp||0))).slice(0,4).map(x=>`<button type="button" class="similar-item" data-similar-id="${safe(x.id)}"><b>${safe(x.title)}</b><span>${money(x.priceEgp)}</span></button>`).join("")||"<p>مفيش منتجات مشابهة حاليًا.</p>"}</div></section>`;
  $("#detail-dialog").showModal();
  $("#detail-contact").addEventListener("click",()=>startConversation(item));

  $("#detail-create-auction")?.addEventListener("click",()=>{
    if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
    activeAuctionListing=item;
    $("#auction-listing-title").textContent=item.title;
    $("#auction-start-price").value=Math.max(10,Number(item.priceEgp||100));
    $("#auction-create-error").textContent="";
    $("#auction-create-dialog").showModal();
  });
  $("#detail-price-alert").addEventListener("click",()=>{
    if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
    activePriceAlertListing=item;
    $("#price-alert-listing-title").textContent=item.title+" · السعر الحالي "+money(item.priceEgp);
    $("#price-alert-target").max=Math.max(10,Number(item.priceEgp)-1);
    $("#price-alert-target").value=Math.max(10,Math.floor(Number(item.priceEgp)*.85));
    $("#price-alert-error").textContent="";
    $("#price-alert-dialog").showModal();
  });
  $("#detail-swap").addEventListener("click",()=>{
    if(!state.user){toast("سجّلي الدخول أولاً");login();return;}
    if(item.sellerId===state.user.uid){toast("اختاري إعلان بائع تاني عشان تعرضي التبديل");return;}
    activeSwapTargetListing=item;
    const own=state.listings.filter(x=>x.sellerId===state.user.uid&&x.status==="AVAILABLE"&&x.id!==item.id);
    if(!own.length){toast("لازم يكون عندك إعلان متاح عشان تعرضي التبديل");return;}
    $("#swap-target-title").textContent="مقابل: "+item.title;
    $("#swap-own-listing").innerHTML=own.map(x=>'<option value="'+safe(x.id)+'">'+safe(x.title)+' · '+money(x.priceEgp)+'</option>').join("");
    $("#swap-note").value="";
    $("#swap-error").textContent="";
    $("#swap-dialog").showModal();
  });

  $("#detail-content").querySelectorAll("[data-similar-id]").forEach(button=>button.addEventListener("click",()=>{
    const related=state.listings.find(x=>x.id===button.dataset.similarId);
    if(related) $("#product-grid").querySelector(`[data-id="${CSS.escape(related.id)}"]`)?.click();
  }));
  $("#detail-store").addEventListener("click",()=>{
    state.view="seller"; state.selectedSellerId=item.sellerId; state.selectedSellerName=item.sellerName||"البائع";
    state.category="ALL"; $("#detail-dialog").close(); render();
    $("#product-grid").scrollIntoView({behavior:"smooth",block:"start"});
  });
});
async function uploadListingImage(file) {
  if (!file || !file.size) return null;
  if (!file.type.startsWith("image/")) throw new Error("اختار ملف صورة صحيح.");

  let cloudinaryError = null;
  // Cloudinary is the preferred image host. Keep the original phone image
  // when it is within the unsigned-upload limit.
  if (file.size <= 10 * 1024 * 1024) {
    try {
      const form = new FormData();
      form.append("file", file, file.name || `mosta3mlak-${Date.now()}`);
      form.append("upload_preset", "mosta3mlak_upload");
      form.append("folder", "mosta3mlak/listings");
      const response = await fetch("https://api.cloudinary.com/v1_1/agdfqpdi/image/upload", {
        method: "POST",
        body: form
      });
      const result = await response.json();
      if (!response.ok || !result.secure_url) {
        throw new Error(result.error?.message || "تعذر رفع الصورة إلى خدمة الصور.");
      }
      const optimizedUrl = result.secure_url.replace("/image/upload/", "/image/upload/f_auto,q_auto/");
      return {
        imageUrl: optimizedUrl,
        imagePath: result.public_id,
        imagePublicId: result.public_id,
        imageProvider: "cloudinary",
        imageFormat: result.format || ""
      };
    } catch (error) {
      cloudinaryError = error;
      console.warn("Cloudinary upload failed; trying a compressed Firestore image:", error);
    }
  }

  // Reliable fallback: resize/compress on the device and store a small JPEG
  // directly in the listing document. Firestore rules cap this at 200 KB.
  try {
    const imageBase64 = await compressImage(file);
    if (!imageBase64 || imageBase64.length > 200000) {
      throw new Error("الصورة بعد الضغط ما زالت أكبر من الحد المسموح.");
    }
    return { imageBase64, imageFormat: "jpeg" };
  } catch (error) {
    console.error("Both image upload paths failed:", { cloudinaryError, error });
    if (file.size > 10 * 1024 * 1024 && !cloudinaryError) {
      throw new Error("الصورة كبيرة على الرفع المباشر وتعذر ضغطها. اختار صورة أصغر.");
    }
    throw new Error("تعذر رفع الصورة: " + (error.message || "جرّب صورة JPG أو PNG أصغر."));
  }
}
async function compressImage(file) {
  if(!file)return null;
  if(!file.type.startsWith("image/"))throw new Error("اختار ملف صورة صحيح.");
  const url=URL.createObjectURL(file);
  try {
    const img=new Image(); img.src=url; await img.decode();
    const canvas=document.createElement("canvas"); const scale=Math.min(1,1000/Math.max(img.width,img.height));
    canvas.width=Math.round(img.width*scale);canvas.height=Math.round(img.height*scale);
    canvas.getContext("2d").drawImage(img,0,0,canvas.width,canvas.height);
    let quality=.72, data=canvas.toDataURL("image/jpeg",quality);
    while(data.length>185000 && quality>.35){quality-=.08;data=canvas.toDataURL("image/jpeg",quality);}
    if(data.length>200000)throw new Error("الصورة كبيرة جدًا، اختار صورة أصغر.");
    return data;
  } finally {URL.revokeObjectURL(url);}
}
$("#listing-form").addEventListener("submit",async e=>{
  e.preventDefault();
  if(!state.user){toast("سجّل دخولك الأول");return;}
  const form=e.currentTarget, fd=new FormData(form), btn=form.querySelector("button[type=submit]");
  const error=$("#form-error"); error.textContent="";btn.disabled=true;btn.textContent="جاري نشر الإعلان…";
  try{
    const title=String(fd.get("title")||"").trim(), description=String(fd.get("description")||"").trim();
    const priceEgp=Number(fd.get("priceEgp")), size=String(fd.get("size")||"غير مطلوب").trim() || "غير مطلوب";
    const governorate=String(fd.get("governorate")||"");
    if(title.length<3||description.length<5||!Number.isInteger(priceEgp)||priceEgp<10||priceEgp>500000||size.length>20)throw new Error("راجع البيانات المطلوبة والسعر.");
    const uploadedImage=await uploadListingImage(fd.get("photo"));
    await addDoc(collection(db,"listings"),{
      sellerId:state.user.uid,sellerName:(state.user.displayName||"عضو مستعملك").slice(0,60),
      title,description,category:String(fd.get("category")),size,condition:String(fd.get("condition")),
      governorate,priceEgp,...(uploadedImage?uploadedImage:{}),
      featuredTier:"STANDARD",boostFeePaidEgp:0,status:"AVAILABLE",
      createdAt:serverTimestamp(),updatedAt:serverTimestamp()
    });
    form.reset();$("#sell-dialog").close();toast("تم نشر إعلانك بنجاح 🎉");await loadListings();
  }catch(err){console.error(err);error.textContent=err.code==="permission-denied"?"قواعد Firestore رفضت العملية. تأكد من إعدادات المشروع.":(err.message||"حصل خطأ أثناء النشر.");}
  finally{btn.disabled=false;btn.textContent="نشر الإعلان";}
});
$("#year").textContent=new Date().getFullYear();


// Homepage interactions
// Category tiles use delegation so taps keep working after any UI re-render.
$("#category-tiles")?.addEventListener("click", e=>{
  const tile=e.target.closest(".category-tile[data-category]");
  if(!tile) return;
  e.preventDefault();
  state.category=tile.dataset.category;
  state.view="all";
  document.querySelectorAll(".chip").forEach(chip=>chip.classList.toggle("active",chip.dataset.category===state.category));
  render();
  $("#product-grid")?.scrollIntoView({behavior:"smooth",block:"start"});
});
$("#show-all").addEventListener("click",()=>{
  state.category="ALL";state.view="all";
  document.querySelectorAll(".chip").forEach(chip=>chip.classList.toggle("active",chip.dataset.category==="ALL"));
  render();
});
$("#my-listings-nav").addEventListener("click",()=>{
  if(!state.user){toast("سجّلي الدخول لعرض إعلاناتك");login();return;}
  state.view="mine";state.category="ALL";render();
  $("#product-grid").scrollIntoView({behavior:"smooth",block:"start"});
});
$("#messages-nav").addEventListener("click",openMessages);
$("#more-nav").addEventListener("click",()=>{$("#how")?.scrollIntoView({behavior:"smooth",block:"start"});});
$("#notification-btn").addEventListener("click",openNotifications);


// Realtime buyer/seller conversations and private in-app notifications.
function openMessages() {
  if (!state.user) { toast("سجّل الدخول لعرض محادثاتك."); login(); return; }
  $("#messages-dialog").showModal();
  if (conversationsUnsubscribe) conversationsUnsubscribe();
  const conversationsQuery = query(
    collection(db, "conversations"),
    where("participants", "array-contains", state.user.uid)
  );
  conversationsUnsubscribe = onSnapshot(conversationsQuery, snapshot => {
    state.conversations = snapshot.docs.map(item => ({ id: item.id, ...item.data() }))
      .sort((a,b) => (b.updatedAt?.seconds || 0) - (a.updatedAt?.seconds || 0));
    renderConversationList();
  }, error => {
    console.error("Conversation listener failed:", error);
    $("#conversation-list").innerHTML = '<p class="dialog-sub">تعذر تحميل المحادثات. حاول مرة تانية.</p>';
  });
}
function renderConversationList() {
  const host = $("#conversation-list");
  if (!state.conversations.length) {
    host.innerHTML = '<p class="dialog-sub">لسه مفيش محادثات. افتح إعلان واضغط «راسل البائع».</p>';
    return;
  }
  host.innerHTML = state.conversations.map(item => {
    const otherName = item.buyerId === state.user.uid ? (item.sellerName || "البائع") : (item.buyerName || "المشتري");
    return `<button type="button" class="conversation-row ${item.id === state.activeConversationId ? "active" : ""}" data-conversation-id="${safe(item.id)}">
      <b>${safe(item.listingTitle || "محادثة مستعملك")}</b>
      <span>${safe(otherName)}</span>
      <small>${safe(item.lastMessage || "ابدأ المحادثة")}</small>
    </button>`;
  }).join("");
}
async function startConversation(listing) {
  if (!state.user) { toast("سجّل الدخول الأول عشان تراسل البائع."); login(); return; }
  if (!listing.sellerId || listing.sellerId === state.user.uid) {
    toast("ده إعلانك؛ مش محتاج تراسل نفسك.");
    return;
  }
  const participants = [state.user.uid, listing.sellerId].sort();
  const conversationId = [listing.id, ...participants].join("__");
  const conversationRef = doc(db, "conversations", conversationId);
  try {
    const existing = await getDoc(conversationRef);
    if (!existing.exists()) {
      await setDoc(conversationRef, {
        listingId: listing.id,
        listingTitle: String(listing.title || "إعلان مستعملك").slice(0,100),
        buyerId: state.user.uid,
        sellerId: listing.sellerId,
        buyerName: String(state.user.displayName || "مستخدم مستعملك").slice(0,60),
        sellerName: String(listing.sellerName || "البائع").slice(0,60),
        participants,
        lastMessage: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
    $("#detail-dialog").close();
    $("#messages-dialog").showModal();
    openMessages();
    openConversation(conversationId);
  } catch (error) {
    console.error("Could not start conversation:", error);
    toast(error.code === "permission-denied" ? "تعذر بدء المحادثة بسبب صلاحيات قاعدة البيانات." : "تعذر فتح المحادثة. حاول تاني.");
  }
}
function openConversation(conversationId) {
  const conversation = state.conversations.find(item => item.id === conversationId);
  state.activeConversationId = conversationId;
  renderConversationList();
  if (conversation) {
    const otherName = conversation.buyerId === state.user.uid ? (conversation.sellerName || "البائع") : (conversation.buyerName || "المشتري");
    $("#chat-heading").textContent = `${otherName} — ${conversation.listingTitle || "إعلان"}`;
  } else {
    $("#chat-heading").textContent = "محادثة مستعملك";
  }
  $("#chat-input").disabled = false;
  $("#chat-form").querySelector("button").disabled = false;
  if (messagesUnsubscribe) messagesUnsubscribe();
  const messagesQuery = query(
    collection(db, "conversations", conversationId, "messages"),
    orderBy("createdAt", "asc"),
    limit(150)
  );
  messagesUnsubscribe = onSnapshot(messagesQuery, snapshot => {
    const messages = snapshot.docs.map(item => ({ id: item.id, ...item.data() }));
    $("#chat-thread").innerHTML = messages.length ? messages.map(message => `
      <div class="chat-bubble ${message.senderId === state.user.uid ? "mine" : "theirs"}">
        <p>${safe(message.text)}</p><small>${message.createdAt?.toDate ? message.createdAt.toDate().toLocaleString("ar-EG") : "الآن"}</small>
      </div>`).join("") : '<p class="dialog-sub">ابدأ المحادثة برسالة للبائع.</p>';
    $("#chat-thread").scrollTop = $("#chat-thread").scrollHeight;
  }, error => {
    console.error("Messages listener failed:", error);
    $("#chat-thread").innerHTML = '<p class="dialog-sub">تعذر تحميل الرسائل.</p>';
  });
}
$("#conversation-list").addEventListener("click", event => {
  const row = event.target.closest("[data-conversation-id]");
  if (row) openConversation(row.dataset.conversationId);
});
$("#chat-form").addEventListener("submit", async event => {
  event.preventDefault();
  const input = $("#chat-input");
  const text = input.value.trim();
  if (!text || !state.user || !state.activeConversationId) return;
  const conversation = state.conversations.find(item => item.id === state.activeConversationId);
  if (!conversation) { toast("المحادثة غير متاحة. افتحها من جديد."); return; }
  const recipientId = conversation.participants.find(uid => uid !== state.user.uid);
  const button = event.currentTarget.querySelector("button");
  button.disabled = true;
  try {
    const batch = writeBatch(db);
    const messageRef = doc(collection(db, "conversations", conversation.id, "messages"));
    const notificationRef = doc(collection(db, "users", recipientId, "notifications"));
    const now = serverTimestamp();
    batch.set(messageRef, { senderId: state.user.uid, recipientId, text, createdAt: now });
    batch.update(doc(db, "conversations", conversation.id), { lastMessage: text.slice(0,2000), lastMessageAt: now, updatedAt: now });
    batch.set(notificationRef, {
      senderId: state.user.uid, recipientId, type: "MESSAGE",
      title: "رسالة جديدة على مستعملك", body: text.slice(0,200),
      conversationId: conversation.id, read: false, createdAt: now
    });
    await batch.commit();
    input.value = "";
  } catch (error) {
    console.error("Could not send message:", error);
    toast(error.code === "permission-denied" ? "قاعدة البيانات رفضت إرسال الرسالة. راجع نشر قواعد المحادثات." : "تعذر إرسال الرسالة.");
  } finally {
    button.disabled = false;
  }
});
function openNotifications() {
  if (!state.user) { toast("سجّل الدخول لعرض إشعاراتك."); login(); return; }
  $("#notifications-dialog").showModal();
  if (notificationsUnsubscribe) notificationsUnsubscribe();
  const notificationsQuery = query(
    collection(db, "users", state.user.uid, "notifications"),
    orderBy("createdAt", "desc"),
    limit(50)
  );
  notificationsUnsubscribe = onSnapshot(notificationsQuery, snapshot => {
    const items = snapshot.docs.map(item => ({ id: item.id, ...item.data() }));
    const badge = $("#notification-btn i");
    const unreadCount = items.filter(item => item.read !== true).length;
    if (badge) { badge.textContent = unreadCount > 9 ? "9+" : String(unreadCount); badge.hidden = unreadCount === 0; }
    $("#notification-list").innerHTML = items.length ? items.map(item => `
      <button type="button" class="notification-row" data-notification-conversation="${safe(item.conversationId)}" data-notification-listing="${safe(item.listingId || "")}" data-notification-id="${safe(item.id)}">
        <b>${safe(item.title || "إشعار جديد")}</b><span>${safe(item.body || "")}</span>
        <small>${item.createdAt?.toDate ? item.createdAt.toDate().toLocaleString("ar-EG") : "الآن"}</small>
      </button>`).join("") : '<p class="dialog-sub">مفيش إشعارات جديدة.</p>';
  }, error => {
    console.error("Notification listener failed:", error);
    $("#notification-list").innerHTML = '<p class="dialog-sub">تعذر تحميل الإشعارات.</p>';
  });
}
$("#notification-list").addEventListener("click", event => {
  const row = event.target.closest("[data-notification-id]");
  if (!row) return;
  const conversationId = row.dataset.notificationConversation || "";
  const notificationId = row.dataset.notificationId;
  const listingId = row.dataset.notificationListing || "";
  if (state.user && notificationId) {
    updateDoc(doc(db, "users", state.user.uid, "notifications", notificationId), { read: true })
      .catch(error => console.warn("Could not mark notification as read:", error));
  }
  $("#notifications-dialog").close();
  if (conversationId) {
    openMessages();
    openConversation(conversationId);
    return;
  }
  if (listingId) {
    const card = [...document.querySelectorAll("#product-grid [data-id]")]
      .find(element => element.dataset.id === listingId);
    if (card) { card.click(); return; }
  }
  const body = row.querySelector("span")?.textContent?.trim();
  if (body) toast(body);
});
