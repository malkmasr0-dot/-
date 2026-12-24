import { useEffect, useMemo, useState, type FormEvent } from "react";
import { Search, Heart, ShoppingBag, UserRound, MapPin, Plus, SlidersHorizontal, ArrowLeft, Menu, X, Sparkles, ShieldCheck, Truck, Headphones } from "lucide-react";
import { categories } from "./catalog";
import { watchActiveListings, type Listing } from "./marketplace";
import { firebaseReady, auth } from "./firebase";
import { onAuthStateChanged, createUserWithEmailAndPassword, signInWithEmailAndPassword, signOut, type User } from "firebase/auth";
import { publishListing, uploadListingImages, type ListingInput } from "./marketplace";

type Product = {
  id: string;
  title: string;
  category: string;
  price: number;
  city: string;
  condition: Listing["condition"];
  seller: string;
  imageUrls: string[];
  description: string;
};

const toProduct = (item: Listing): Product => ({
  id: item.id,
  title: item.title,
  category: item.category,
  price: item.price,
  city: [item.governorate, item.district, item.locality].filter(Boolean).join("، "),
  condition: item.condition,
  seller: "بائع على مستعملك",
  imageUrls: item.imageUrls ?? [],
  description: item.description ?? "لا يوجد وصف إضافي لهذا المنتج.",
});
const money = (n: number) => new Intl.NumberFormat("ar-EG").format(n) + " ج.م";

export default function App() {
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("الكل");
  const [favorites, setFavorites] = useState<string[]>([]);
  const [favoritesOnly, setFavoritesOnly] = useState(false);
  const [minPrice, setMinPrice] = useState("");
  const [maxPrice, setMaxPrice] = useState("");
  const [conditionFilter, setConditionFilter] = useState("الكل");
  const [selectedProduct, setSelectedProduct] = useState<Product | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);
  const [notice, setNotice] = useState("");
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(firebaseReady);
  const [loadError, setLoadError] = useState("");
  const [user, setUser] = useState<User | null>(null);
  const [accountOpen, setAccountOpen] = useState(false);
  const [registerMode, setRegisterMode] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [authBusy, setAuthBusy] = useState(false);
  const [publishOpen, setPublishOpen] = useState(false);
  const [publishBusy, setPublishBusy] = useState(false);
  const [selectedImages, setSelectedImages] = useState<File[]>([]);
  const [listingForm, setListingForm] = useState<ListingInput>({
    title: "", description: "", category: "أحذية حريمي", price: 0,
    condition: "good", governorate: "المنيا", district: "ملوي", locality: "ملوي",
  });

  useEffect(() => {
    if (!auth) return;
    return onAuthStateChanged(auth, setUser);
  }, []);

  useEffect(() => {
    if (!firebaseReady) {
      setLoading(false);
      return;
    }
    try {
      return watchActiveListings(
        (items) => {
          setProducts(items.map(toProduct));
          setLoading(false);
          setLoadError("");
        },
        (error) => {
          setLoadError(error.message);
          setLoading(false);
        },
      );
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : "تعذر تحميل المنتجات");
      setLoading(false);
    }
  }, []);

  const filtered = useMemo(() => products.filter((product) =>
    (category === "الكل" || product.category === category) &&
    (!favoritesOnly || favorites.includes(product.id)) &&
    (!minPrice || product.price >= Number(minPrice)) &&
    (!maxPrice || product.price <= Number(maxPrice)) &&
    (conditionFilter === "الكل" || product.condition === conditionFilter) &&
    (!query || [product.title, product.category, product.city].some((value) =>
      value.toLowerCase().includes(query.toLowerCase()))),
  ), [products, category, query, favoritesOnly, favorites, minPrice, maxPrice, conditionFilter]);

  const toggleFavorite = (id: string) => {
    setFavorites((current) => current.includes(id)
      ? current.filter((item) => item !== id)
      : [...current, id]);
  };
  const showPublishNotice = () => {
    if (!firebaseReady) { setNotice("نشر المنتجات غير متاح حاليًا لأن إعدادات Firebase الحالية غير محمّلة."); return; }
    if (!user) { setAccountOpen(true); setNotice("سجّل الدخول أولًا علشان تقدر تنشر إعلان."); return; }
    setPublishOpen(true);
  };

  const handleAuth = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!auth) { setNotice("إعدادات Firebase الحالية غير متاحة."); return; }
    setAuthBusy(true);
    try {
      if (registerMode) await createUserWithEmailAndPassword(auth, email.trim(), password);
      else await signInWithEmailAndPassword(auth, email.trim(), password);
      setAccountOpen(false);
      setPassword("");
      setNotice("تم تسجيل الدخول بنجاح.");
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "تعذر تسجيل الدخول.");
    } finally { setAuthBusy(false); }
  };

  const handlePublish = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!user) { setPublishOpen(false); setAccountOpen(true); return; }
    setPublishBusy(true);
    try {
      const imageUrls = selectedImages.length ? await uploadListingImages(selectedImages, user.uid) : [];
      await publishListing({...listingForm, imageUrls}, user.uid);
      setPublishOpen(false);
      setSelectedImages([]);
      setListingForm({
        title: "", description: "", category: "أحذية حريمي", price: 0,
        condition: "good", governorate: "المنيا", district: "ملوي", locality: "ملوي",
      });
      setNotice("تم إرسال إعلانك للمراجعة. هيظهر بعد موافقة الإدارة.");
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "تعذر نشر الإعلان.");
    } finally { setPublishBusy(false); }
  };

  return <div className="site-shell">
    <div className="top-strip">أهلاً بيك في مستعملك <span>سوق البيع والشراء الأقرب ليك في مصر</span></div>
    <header className="header">
      <button className="icon-btn mobile-menu" onClick={() => setMenuOpen(!menuOpen)} aria-label="القائمة">{menuOpen ? <X /> : <Menu />}</button>
      <a className="brand" href="#"><span className="brand-mark">م</span><span>مستعملك<small>اختار. قارن. اشتري.</small></span></a>
      <div className="search-box"><Search size={19} /><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="بتدور على إيه؟ اكتب اسم المنتج أو المكان" /><button onClick={() => setQuery("")}>مسح</button></div>
      <div className="header-actions">
        <button className={"icon-btn " + (favoritesOnly ? "saved" : "")} aria-label="عرض المفضلة" aria-pressed={favoritesOnly} onClick={() => setFavoritesOnly((value) => !value)}><Heart /><b>{favorites.length}</b></button>
        <button className="icon-btn" aria-label="السلة" onClick={() => setNotice("السلة والطلبات هيتفعّلوا بعد استكمال الحسابات والـBackend.")}><ShoppingBag /></button>
        <button className="account-btn" onClick={() => user ? void signOut(auth!) : setAccountOpen(true)}><UserRound size={18} /> {user ? "خروج" : "حسابي"}</button>
      </div>
    </header>
    <nav className={menuOpen ? "nav open" : "nav"}>{categories.map((item) => <button key={item} className={category === item ? "active" : ""} onClick={() => { setCategory(item); setMenuOpen(false); }}>{item}</button>)}</nav>
    <main>
      <section className="hero">
        <div className="hero-copy">
          <span className="eyebrow"><Sparkles size={15} /> سوقك بقى أسهل</span>
          <h1>كل اللي محتاجه<br /><em>هتلاقيه مستعملك</em></h1>
          <p>منصة لبيع وشراء المنتجات النسائية ومنتجات الأطفال والمنزل، من ناس قريبة منك وبخطوات واضحة.</p>
          <div className="hero-actions">
            <button className="primary-btn" onClick={() => document.getElementById("products")?.scrollIntoView({ behavior: "smooth" })}>تصفح المنتجات <ArrowLeft size={17} /></button>
            <button className="secondary-btn" onClick={showPublishNotice}>اعرض منتجك <Plus size={17} /></button>
          </div>
          <div className="hero-proof"><span><ShieldCheck /> تجربة تسوق أوضح</span><span><MapPin /> منتجات من منطقتك</span></div>
        </div>
        <div className="hero-art"><div className="hero-orbit orbit-one"></div><div className="hero-orbit orbit-two"></div><div className="hero-bag">🛍️</div><div className="floating-card card-one">✨ عروض مميزة</div><div className="floating-card card-two">📦 اختيارات قريبة منك</div><div className="hero-sticker">مستعملك<br /><small>اختيار أذكى</small></div></div>
      </section>

      {!firebaseReady && <div className="empty-state">المتجر في مرحلة التجهيز. إعدادات Firebase الحالية غير متاحة للموقع حاليًا.</div>}
      {firebaseReady && loadError && <div className="empty-state">تعذر تحميل المنتجات حاليًا: {loadError}</div>}

      <section className="benefits">
        <div><ShieldCheck /><span><b>خطوات بيع وشراء واضحة</b><small>متابعة منظمة للطلبات والتأكيد</small></span></div>
        <div><Truck /><span><b>قريب منك</b><small>ابحث حسب محافظتك ومركزك</small></span></div>
        <div><Headphones /><span><b>دعم ومساعدة</b><small>متابعة للطلبات والمشكلات</small></span></div>
      </section>

      <section className="section-heading" id="products">
        <div><span className="eyebrow">اختيارات مستعملك</span><h2>اكتشف المنتجات</h2><p>إعلانات منشورة ومعتمدة من البائعين</p></div>
        <button className="filter-btn" onClick={() => { setCategory("الكل"); setQuery(""); }}><SlidersHorizontal size={17} /> مسح الفلاتر</button>
      </section>
      <div className="category-pills">{categories.map((item) => <button key={item} onClick={() => setCategory(item)} className={category === item ? "selected" : ""}>{item}</button>)}</div>
      <div className="listing-filters" aria-label="تصفية المنتجات">
        <label>أقل سعر<input aria-label="أقل سعر" type="number" min="0" placeholder="من" value={minPrice} onChange={(event) => setMinPrice(event.target.value)} /></label>
        <label>أعلى سعر<input aria-label="أعلى سعر" type="number" min="0" placeholder="إلى" value={maxPrice} onChange={(event) => setMaxPrice(event.target.value)} /></label>
        <label>حالة المنتج<select aria-label="حالة المنتج" value={conditionFilter} onChange={(event) => setConditionFilter(event.target.value)}><option value="الكل">كل الحالات</option><option value="new">جديد</option><option value="like_new">شبه جديد</option><option value="good">جيد</option><option value="fair">مقبول</option></select></label>
        <button className="filter-btn" onClick={() => { setMinPrice(""); setMaxPrice(""); setConditionFilter("الكل"); setCategory("الكل"); setQuery(""); }}>إعادة ضبط</button>
      </div>
      <div className="product-grid">
        {filtered.map((product) => <article className="product-card" key={product.id}>
          <div className="product-visual">{product.imageUrls[0] ? <img className="product-image" src={product.imageUrls[0]} alt={product.title} loading="lazy" /> : <span className="product-emoji">🛍️</span>}<button className={"favorite " + (favorites.includes(product.id) ? "saved" : "")} onClick={() => toggleFavorite(product.id)} aria-label="أضف للمفضلة"><Heart size={18} fill={favorites.includes(product.id) ? "currentColor" : "none"} /></button></div>
          <div className="product-info">
            <div className="product-meta"><span>{product.category}</span><span>{({new:"جديد",like_new:"شبه جديد",good:"جيد",fair:"مقبول"} as Record<Listing["condition"], string>)[product.condition]}</span></div>
            <h3>{product.title}</h3>
            <div className="price-line"><strong>{money(product.price)}</strong></div>
            <div className="seller-line"><span><MapPin size={14} />{product.city}</span><span>{product.seller}</span></div>
            <button className="add-cart" onClick={() => setSelectedProduct(product)}>تفاصيل المنتج</button>
            <button className="add-cart" onClick={() => setNotice("إتمام الطلب سيتاح بعد تفعيل الحسابات ونظام الطلبات الآمن.")}><ShoppingBag size={16} /> اطلب المنتج</button>
          </div>
        </article>)}
      </div>
      {loading && <div className="empty-state">جاري تحميل المنتجات...</div>}
      {!loading && !loadError && filtered.length === 0 && <div className="empty-state">{products.length === 0 ? "لسه مفيش منتجات منشورة ومعتمدة." : "مفيش منتجات مطابقة للبحث دلوقتي. جرّب كلمة تانية."}</div>}

      <section className="sell-banner"><div><span className="eyebrow">عندك حاجة مش محتاجها؟</span><h2>حوّلها لفرصة بيع مع مستعملك</h2><p>جهّز منتجك وخليك مستعد تنشره وتوصله للمشتري المناسب.</p></div><button className="primary-btn" onClick={showPublishNotice}>ابدأ البيع <Plus size={18} /></button></section>
    </main>
    <footer><a className="brand footer-brand" href="#"><span className="brand-mark">م</span><span>مستعملك<small>سوقك أقرب ليك</small></span></a><p>منصة مصرية للمنتجات النسائية والأطفال والمنزل.</p><div className="footer-links"><a href="#products">المنتجات</a><a href="#products">الأقسام</a><a href="#products">سياسة الاستخدام</a><a href="#products">تواصل معنا</a></div><small>© {new Date().getFullYear()} مستعملك. جميع الحقوق محفوظة.</small></footer>
    {selectedProduct && <div className="modal-backdrop" onClick={() => setSelectedProduct(null)}><section className="dialog product-dialog" role="dialog" aria-modal="true" aria-label="تفاصيل المنتج" onClick={(event) => event.stopPropagation()}><button className="dialog-close" onClick={() => setSelectedProduct(null)} aria-label="إغلاق">×</button>{selectedProduct.imageUrls[0] && <img className="detail-image" src={selectedProduct.imageUrls[0]} alt={selectedProduct.title} />}<span className="eyebrow">{selectedProduct.category}</span><h2>{selectedProduct.title}</h2><strong className="detail-price">{money(selectedProduct.price)}</strong><p>{selectedProduct.description}</p><div className="detail-meta"><span>الحالة: {({new:"جديد",like_new:"شبه جديد",good:"جيد",fair:"مقبول"} as Record<Listing["condition"],string>)[selectedProduct.condition]}</span><span><MapPin size={15} /> {selectedProduct.city}</span></div><button className="primary-btn" onClick={() => { setSelectedProduct(null); setNotice("إتمام الطلب سيتاح بعد تفعيل نظام الطلبات الآمن."); }}>اطلب المنتج</button></section></div>}
    {accountOpen && <div className="modal-backdrop" onClick={() => setAccountOpen(false)}><section className="dialog" role="dialog" aria-modal="true" aria-label="حساب مستعملك" onClick={(event) => event.stopPropagation()}><button className="dialog-close" onClick={() => setAccountOpen(false)} aria-label="إغلاق">×</button><h2>{registerMode ? "إنشاء حساب جديد" : "تسجيل الدخول"}</h2><p>استخدم بريدك الإلكتروني وكلمة المرور.</p><form onSubmit={handleAuth}><label>البريد الإلكتروني<input type="email" required value={email} onChange={(event) => setEmail(event.target.value)} /></label><label>كلمة المرور<input type="password" minLength={6} required value={password} onChange={(event) => setPassword(event.target.value)} /></label><button className="primary-btn" disabled={authBusy}>{authBusy ? "جاري التنفيذ..." : registerMode ? "إنشاء الحساب" : "دخول"}</button></form><button className="text-action" onClick={() => setRegisterMode(!registerMode)}>{registerMode ? "عندي حساب بالفعل" : "إنشاء حساب جديد"}</button></section></div>}
    {publishOpen && <div className="modal-backdrop" onClick={() => setPublishOpen(false)}><section className="dialog listing-dialog" role="dialog" aria-modal="true" aria-label="نشر إعلان" onClick={(event) => event.stopPropagation()}><button className="dialog-close" onClick={() => setPublishOpen(false)} aria-label="إغلاق">×</button><h2>انشر منتجك</h2><p>الإعلان هيتراجع من الإدارة قبل ظهوره للناس.</p><form onSubmit={handlePublish}><label>اسم المنتج<input required minLength={4} maxLength={100} value={listingForm.title} onChange={(event) => setListingForm({...listingForm,title:event.target.value})} /></label><label>وصف المنتج<textarea rows={3} maxLength={3000} value={listingForm.description} onChange={(event) => setListingForm({...listingForm,description:event.target.value})} /></label><label>صور المنتج (حتى 8 صور)<input type="file" accept="image/jpeg,image/png,image/webp" multiple onChange={(event) => setSelectedImages(Array.from(event.target.files ?? []).slice(0,8))} /><small>{selectedImages.length} صور مختارة - أقصى حجم 8 ميجابايت للصورة</small></label><div className="dialog-grid"><label>القسم<select value={listingForm.category} onChange={(event) => setListingForm({...listingForm,category:event.target.value})}>{categories.filter((item) => item !== "الكل").map((item) => <option key={item}>{item}</option>)}</select></label><label>السعر بالجنيه<input type="number" min="1" required value={listingForm.price || ""} onChange={(event) => setListingForm({...listingForm,price:Number(event.target.value)})} /></label><label>الحالة<select value={listingForm.condition} onChange={(event) => setListingForm({...listingForm,condition:event.target.value as ListingInput["condition"]})}><option value="new">جديد</option><option value="like_new">شبه جديد</option><option value="good">جيد</option><option value="fair">مقبول</option></select></label><label>المحافظة<input required value={listingForm.governorate} onChange={(event) => setListingForm({...listingForm,governorate:event.target.value})} /></label><label>المركز<input required value={listingForm.district} onChange={(event) => setListingForm({...listingForm,district:event.target.value})} /></label><label>القرية / المدينة<input required value={listingForm.locality} onChange={(event) => setListingForm({...listingForm,locality:event.target.value})} /></label></div><button className="primary-btn" disabled={publishBusy}>{publishBusy ? "جاري إرسال الإعلان..." : "إرسال للمراجعة"}</button></form></section></div>}
    {notice && <div className="toast" role="status">{notice}<button onClick={() => setNotice("")} aria-label="إغلاق">×</button></div>}
  </div>;
}
