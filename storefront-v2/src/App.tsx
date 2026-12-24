import { useMemo, useState } from "react";
import { Search, Heart, ShoppingBag, UserRound, MapPin, Plus, SlidersHorizontal, ArrowLeft, Star, Menu, X, Sparkles, ShieldCheck, Truck, Headphones } from "lucide-react";

type Product = { id:number; title:string; category:string; price:number; oldPrice?:number; city:string; condition:string; seller:string; featured?:boolean; tone:string; icon:string };
const categories = ["الكل","أحذية حريمي","أحذية رجالي","شنط","ملابس","إلكترونيات","منزل وحديقة","أطفال"];
const products:Product[] = [
 {id:1,title:"شنطة كتف أنيقة — حالة ممتازة",category:"شنط",price:420,oldPrice:550,city:"ملوي",condition:"مستعمل بحالة ممتازة",seller:"متجر لمسة",featured:true,tone:"rose",icon:"👜"},
 {id:2,title:"كوتشي رياضي مريح",category:"أحذية رجالي",price:650,city:"أسيوط",condition:"جديد",seller:"أحمد",tone:"lavender",icon:"👟"},
 {id:3,title:"حذاء كعب كلاسيك",category:"أحذية حريمي",price:380,city:"ملوي",condition:"مستعمل بحالة ممتازة",seller:"سارة",featured:true,tone:"sand",icon:"👠"},
 {id:4,title:"ساعة ذكية بإمكانيات مميزة",category:"إلكترونيات",price:900,city:"ديروط",condition:"شبه جديد",seller:"محمود",tone:"mint",icon:"⌚"},
 {id:5,title:"طقم خروج شيك",category:"ملابس",price:500,city:"أبو قرقاص",condition:"جديد",seller:"دنيا",tone:"peach",icon:"👗"},
 {id:6,title:"شنطة ظهر عملية",category:"شنط",price:300,city:"القوصية",condition:"مستعمل بحالة جيدة",seller:"مريم",tone:"blue",icon:"🎒"}
];
const money = (n:number) => new Intl.NumberFormat("ar-EG").format(n) + " ج.م";
export default function App() {
 const [query,setQuery] = useState("");
 const [category,setCategory] = useState("الكل");
 const [favorites,setFavorites] = useState<number[]>([]);
 const [cart,setCart] = useState<number[]>([]);
 const [menuOpen,setMenuOpen] = useState(false);
 const [notice,setNotice] = useState("");
 const filtered = useMemo(()=>products.filter(p=>(category==="الكل"||p.category===category)&&(!query||[p.title,p.category,p.city,p.seller].some(v=>v.toLowerCase().includes(query.toLowerCase())))),[category,query]);
 const toggleFavorite=(id:number)=>setFavorites(old=>old.includes(id)?old.filter(x=>x!==id):[...old,id]);
 const addCart=(id:number)=>{setCart(old=>[...old,id]);setNotice("اتضاف المنتج لسلة المشتريات");window.setTimeout(()=>setNotice(""),2200)};
 return <div className="site-shell">
  <div className="top-strip">أهلاً بيك في مستعملك <span>سوق البيع والشراء الأقرب ليك في مصر</span></div>
  <header className="header">
   <button className="icon-btn mobile-menu" onClick={()=>setMenuOpen(!menuOpen)} aria-label="القائمة">{menuOpen?<X/>:<Menu/>}</button>
   <a className="brand" href="#"><span className="brand-mark">م</span><span>مستعملك<small>اختار. قارن. اشتري.</small></span></a>
   <div className="search-box"><Search size={19}/><input value={query} onChange={e=>setQuery(e.target.value)} placeholder="بتدور على إيه؟ اكتب اسم المنتج أو المكان"/><button onClick={()=>setQuery("")}>مسح</button></div>
   <div className="header-actions"><button className="icon-btn" aria-label="المفضلة"><Heart/><b>{favorites.length}</b></button><button className="icon-btn" aria-label="السلة"><ShoppingBag/><b>{cart.length}</b></button><button className="account-btn"><UserRound size={18}/> حسابي</button></div>
  </header>
  <nav className={menuOpen?"nav open":"nav"}>{categories.map(c=><button key={c} className={category===c?"active":""} onClick={()=>{setCategory(c);setMenuOpen(false)}}>{c}</button>)}</nav>
  <main>
   <section className="hero">
    <div className="hero-copy"><span className="eyebrow"><Sparkles size={15}/> سوقك بقى أسهل</span><h1>كل اللي محتاجه<br/><em>هتلاقيه مستعملك</em></h1><p>بيع واشتري الجديد والمستعمل من ناس قريبة منك، بأسعار تناسبك وتجربة آمنة وسهلة.</p><div className="hero-actions"><button className="primary-btn" onClick={()=>document.getElementById("products")?.scrollIntoView({behavior:"smooth"})}>تصفح المنتجات <ArrowLeft size={17}/></button><button className="secondary-btn" onClick={()=>setNotice("قريباً: هنفعّل نشر المنتجات بعد ربط الحسابات")}>اعرض منتجك <Plus size={17}/></button></div><div className="hero-proof"><span><ShieldCheck/> تجربة تسوق أوضح</span><span><MapPin/> منتجات من منطقتك</span></div></div>
    <div className="hero-art"><div className="hero-orbit orbit-one"></div><div className="hero-orbit orbit-two"></div><div className="hero-bag">🛍️</div><div className="floating-card card-one">✨ عروض مميزة</div><div className="floating-card card-two">📦 اختيارات قريبة منك</div><div className="hero-sticker">مستعملك<br/><small>اختيار أذكى</small></div></div>
   </section>
   <section className="benefits"><div><ShieldCheck/><span><b>تجربة أكثر أماناً</b><small>نظام واضح للطلبات والتأكيد</small></span></div><div><Truck/><span><b>قريب منك</b><small>ابحث حسب محافظتك ومركزك</small></span></div><div><Headphones/><span><b>دعم ومساعدة</b><small>متابعة للطلبات والمشكلات</small></span></div></section>
   <section className="section-heading" id="products"><div><span className="eyebrow">اختيارات مستعملك</span><h2>اكتشف المنتجات</h2><p>اختار القسم وشوف المنتجات المتاحة حواليك</p></div><button className="filter-btn"><SlidersHorizontal size={17}/> تصفية</button></section>
   <div className="category-pills">{categories.map(c=><button key={c} onClick={()=>setCategory(c)} className={category===c?"selected":""}>{c}</button>)}</div>
   <div className="product-grid">{filtered.map(p=><article className="product-card" key={p.id}><div className={"product-visual "+p.tone}><span className="product-emoji">{p.icon}</span>{p.featured&&<span className="featured-tag">مميز</span>}<button className={"favorite "+(favorites.includes(p.id)?"saved":"")} onClick={()=>toggleFavorite(p.id)} aria-label="أضف للمفضلة"><Heart size={18} fill={favorites.includes(p.id)?"currentColor":"none"}/></button></div><div className="product-info"><div className="product-meta"><span>{p.category}</span><span>{p.condition}</span></div><h3>{p.title}</h3><div className="price-line"><strong>{money(p.price)}</strong>{p.oldPrice&&<del>{money(p.oldPrice)}</del>}</div><div className="seller-line"><span><MapPin size={14}/>{p.city}</span><span>{p.seller}</span></div><button className="add-cart" onClick={()=>addCart(p.id)}><ShoppingBag size={16}/> أضف للسلة</button></div></article>)}</div>
   {filtered.length===0&&<div className="empty-state">مفيش منتجات مطابقة للبحث دلوقتي. جرّب كلمة تانية.</div>}
   <section className="sell-banner"><div><span className="eyebrow">عندك حاجة مش محتاجها؟</span><h2>حوّلها لفرصة بيع مع مستعملك</h2><p>جهّز منتجك وخليك مستعد تنشره وتوصله للمشتري المناسب.</p></div><button className="primary-btn" onClick={()=>setNotice("قريباً: نشر المنتجات بعد إكمال ربط الخدمات")}>ابدأ البيع <Plus size={18}/></button></section>
  </main>
  <footer><a className="brand footer-brand" href="#"><span className="brand-mark">م</span><span>مستعملك<small>سوقك أقرب ليك</small></span></a><p>منصة مصرية للبيع والشراء — تجربة أسهل لاختيار أذكى.</p><div className="footer-links"><a href="#products">المنتجات</a><a href="#products">الأقسام</a><a href="#products">سياسة الاستخدام</a><a href="#products">تواصل معنا</a></div><small>© {new Date().getFullYear()} مستعملك. جميع الحقوق محفوظة.</small></footer>
  {notice&&<div className="toast">{notice}</div>}
 </div>;
}