import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import { getAuth, GoogleAuthProvider, signInWithPopup, signInWithRedirect, getRedirectResult, onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import { getFirestore, collection, getDocs, addDoc, doc, getDoc, query, where, orderBy, limit, updateDoc, setDoc, serverTimestamp, writeBatch } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";
const config={apiKey:"AIzaSyAN-sNPyPBeX3d5QES3ubeJvCokK2OR-pI",authDomain:"gen-lang-client-0472662070.firebaseapp.com",projectId:"gen-lang-client-0472662070",storageBucket:"gen-lang-client-0472662070.firebasestorage.app",messagingSenderId:"708529681695",appId:"1:708529681695:web:9a2700971200b9ea006c2a"};
const app=initializeApp(config),auth=getAuth(app),db=getFirestore(app,"ai-studio-android-7b35a918-7e52-4acd-a366-7885bb8cabb2"),provider=new GoogleAuthProvider();
const $=s=>document.querySelector(s), ownerEmail="malkmasr0@gmail.com";
const safe=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const fmt=v=>new Intl.NumberFormat("ar-EG").format(Number(v||0));
let current=null, rows={};
$("#login").onclick=async()=>{try{await signInWithPopup(auth,provider)}catch(e){if(e.code==="auth/popup-blocked")await signInWithRedirect(auth,provider);else $("#status").textContent=e.message}};
$("#logout").onclick=()=>signOut(auth);
$("#refresh").onclick=load;
getRedirectResult(auth).catch(e=>$("#status").textContent=e.message);
onAuthStateChanged(auth,async user=>{current=user;if(!user){$("#gate").hidden=false;$("#dashboard").hidden=true;$("#login").hidden=false;$("#logout").hidden=true;return}$("#login").hidden=true;$("#logout").hidden=false;$("#owner-label").textContent=user.email||"";if(user.email!==ownerEmail||!user.emailVerified){$("#status").textContent="الحساب غير مصرح له بدخول لوحة المالك.";$("#gate").hidden=false;$("#dashboard").hidden=true;return}$("#gate").hidden=true;$("#dashboard").hidden=false;await load()});
function addAuditToBatch(batch,action,targetType,targetId,details=""){const ref=doc(collection(db,"owner_audit_logs"));batch.set(ref,{actorUid:current.uid,actorEmail:current.email||"",action,targetType,targetId:String(targetId).slice(0,128),details:String(details).slice(0,300),createdAt:serverTimestamp()});return ref}
async function getRows(name,q){const s=await getDocs(q||collection(db,name));return s.docs.map(d=>({id:d.id,...d.data()}))}
function summarize(items,key){const counts=new Map();items.forEach(x=>{const label=String(x[key]||"غير محدد");counts.set(label,(counts.get(label)||0)+1)});return [...counts.entries()].sort((a,b)=>b[1]-a[1]).slice(0,4)}
function renderOverview(){const categories=summarize(rows.listings,"category"),regions=summarize(rows.listings,"governorate"),statuses=summarize(rows.orders,"status");const cards=[["الأقسام الأكثر نشاطًا",categories.map(([k,v])=>safe(k)+" ("+fmt(v)+")").join(" • ")||"لا توجد بيانات"],["المناطق النشطة",regions.map(([k,v])=>safe(k)+" ("+fmt(v)+")").join(" • ")||"لا توجد بيانات"],["حالات الطلبات",statuses.map(([k,v])=>safe(k)+" ("+fmt(v)+")").join(" • ")||"لا توجد بيانات"],["مراجعة البائعات",fmt(rows.verifications.length)+" طلب توثيق قيد المراجعة"]];$("#overview-content").innerHTML=cards.map(([a,b])=>'<div class="mini"><b>'+a+'</b><span>'+b+'</span></div>').join("")}
function statCards(){const items=[["إعلانات متاحة",rows.listings.length],["طلبات",rows.orders.length],["بلاغات مفتوحة",rows.reports.length],["طلبات توثيق",rows.verifications.length],["حسابات",rows.users.length],["عروض أسعار",rows.offers.length],["مزادات",rows.auctions.length],["إعلانات مميزة",rows.listings.filter(x=>x.featuredTier&&x.featuredTier!=="STANDARD").length]];$("#stats").innerHTML=items.map(([a,b])=>'<div class="stat"><b>'+fmt(b)+'</b><span>'+a+'</span></div>').join("")}
function recordList(id,data,type){const el=$(id);if(!data.length){el.innerHTML='<div class="empty">لا توجد سجلات.</div>';return}el.innerHTML=data.map(x=>{const title=x.action||x.title||x.listingTitle||x.sellerName||x.buyerName||x.id,detail=x.details||x.reason||x.status||x.governorate||x.documentType||((x.targetType||"")+" "+(x.targetId||""));let acts=type==="report"?'<button data-act="resolve" data-id="'+safe(x.id)+'">حل البلاغ</button><button class="reject" data-act="dismiss" data-id="'+safe(x.id)+'">رفض</button>':type==="verification"?'<button class="approve" data-act="verify" data-id="'+safe(x.id)+'">توثيق</button><button class="reject" data-act="reject" data-id="'+safe(x.id)+'">رفض</button>':"";return '<article class="record"><div><b>'+safe(title)+'</b><p>'+safe(detail)+'</p><small>'+safe(x.id)+'</small></div><div class="actions">'+acts+'</div></article>'}).join("")}
async function load(){if(!current)return;$("#status").textContent="جاري تحديث البيانات…";try{const [listings,orders,reports,verifications,users,offers,auctions,audits]=await Promise.all([getRows("listings",query(collection(db,"listings"),where("status","==","AVAILABLE"),limit(500))),getRows("orders",query(collection(db,"orders"),orderBy("createdAt","desc"),limit(200))),getRows("reports",query(collection(db,"reports"),where("status","==","OPEN"),limit(200))),getRows("seller_verifications",query(collection(db,"seller_verifications"),where("status","==","PENDING"),limit(200))),getRows("users",query(collection(db,"users"),limit(500))),getRows("price_offers",query(collection(db,"price_offers"),limit(200))),getRows("product_auctions",query(collection(db,"product_auctions"),limit(200))),getRows("owner_audit_logs",query(collection(db,"owner_audit_logs"),orderBy("createdAt","desc"),limit(100)))]);rows={listings,orders,reports,verifications,users,offers,auctions,audits};statCards();recordList("#reports-list",reports,"report");recordList("#verification-list",verifications,"verification");recordList("#listings-list",listings.slice(0,100),"listing");recordList("#orders-list",orders.slice(0,100),"order");recordList("#audit-list",audits,"audit");renderOverview();const cfg=await getDoc(doc(db,"platform_config","settings"));if(cfg.exists()){const f=$("#settings-form");f.elements.commissionPercent.value=cfg.data().commissionPercent??5;f.elements.boostFeeEgp.value=cfg.data().boostFeeEgp??35}$("#status").textContent="تم تحديث البيانات."}catch(e){$("#status").textContent="تعذر تحميل البيانات: "+e.message;console.error(e)}}
document.querySelectorAll(".tab").forEach(b=>b.onclick=()=>{document.querySelectorAll(".tab").forEach(x=>x.classList.toggle("active",x===b));document.querySelectorAll(".tab-panel").forEach(x=>x.hidden=x.dataset.panel!==b.dataset.tab)});
$("#reports-list").onclick=async e=>{const b=e.target.closest("[data-act]");if(!b)return;try{const batch=writeBatch(db);batch.update(doc(db,"reports",b.dataset.id),{status:b.dataset.act==="resolve"?"RESOLVED":"DISMISSED"});addAuditToBatch(batch,"REPORT_"+b.dataset.act,"report",b.dataset.id,"تحديث حالة البلاغ");await batch.commit();await load()}catch(err){alert("تعذر تعديل البلاغ: "+err.message)}};
$("#verification-list").onclick=async e=>{const b=e.target.closest("[data-act]");if(!b)return;try{const batch=writeBatch(db);batch.update(doc(db,"seller_verifications",b.dataset.id),{status:b.dataset.act==="verify"?"VERIFIED":"REJECTED",reviewerId:current.uid,reviewedAt:serverTimestamp()});addAuditToBatch(batch,"SELLER_"+b.dataset.act,"seller_verification",b.dataset.id,"مراجعة طلب توثيق");await batch.commit();await load()}catch(err){alert("تعذر تحديث التوثيق: "+err.message)}};
$("#broadcast-form").onsubmit=async e=>{e.preventDefault();if(!current||!rows.users?.length)return;const f=e.currentTarget,title=f.elements.title.value.trim(),body=f.elements.body.value.trim(),region=f.elements.region.value.trim();if(title.length<2||title.length>100||body.length<2||body.length>200)return;const audience=rows.users.filter(u=>!region||(u.governorate||"").includes(region));if(!audience.length){$("#broadcast-status").textContent="مفيش مستخدمين مطابقين للمنطقة دي.";return}if(!confirm("إرسال الإشعار إلى "+audience.length+" حساب؟"))return;const button=f.querySelector("button[type=submit]");button.disabled=true;try{const totalBatches=Math.ceil(audience.length/400);for(let i=0;i<audience.length;i+=400){const batch=writeBatch(db),chunk=audience.slice(i,i+400);chunk.forEach(u=>{const ref=doc(collection(db,"users",u.id,"notifications"));batch.set(ref,{senderId:current.uid,recipientId:u.id,type:"ADMIN_ANNOUNCEMENT",title,body,conversationId:"",read:false,createdAt:serverTimestamp()})});addAuditToBatch(batch,"BROADCAST_ANNOUNCEMENT","users",region||"all","دفعة "+(Math.floor(i/400)+1)+"/"+totalBatches+" — إرسال إلى "+chunk.length+" مستخدم");await batch.commit()}$("#broadcast-status").textContent="تم إرسال الإشعار إلى "+audience.length+" مستخدم من الحسابات المحملة (بحد أقصى 500).";f.reset()}catch(err){$("#broadcast-status").textContent="تعذر إكمال الإرسال: "+err.message}finally{button.disabled=false}};
$("#settings-form").onsubmit=async e=>{e.preventDefault();const f=e.currentTarget,commissionPercent=Number(f.elements.commissionPercent.value),boostFeeEgp=Number(f.elements.boostFeeEgp.value);if(!Number.isInteger(commissionPercent)||commissionPercent<1||commissionPercent>25||!Number.isInteger(boostFeeEgp)||boostFeeEgp<10||boostFeeEgp>5000)return;try{const batch=writeBatch(db);batch.set(doc(db,"platform_config","settings"),{commissionPercent,boostFeeEgp,updatedAt:serverTimestamp()});addAuditToBatch(batch,"UPDATE_PLATFORM_SETTINGS","platform_config","settings","تحديث العمولة ورسوم التمييز");await batch.commit();$("#settings-status").textContent="تم الحفظ."}catch(err){$("#settings-status").textContent="فشل الحفظ: "+err.message}};

function csvCell(value){
  let text=value==null?"":String(value);
  if(/^[=+\-@\t\r]/.test(text))text="'"+text;
  return '"'+text.replace(/"/g,'""').replace(/\r?\n/g," ")+'"';
}
function exportCsv(filename,columns,records){
  const lines=[columns.map(x=>csvCell(x.label)).join(",")];
  for(const record of records)lines.push(columns.map(x=>csvCell(x.value(record))).join(","));
  const blob=new Blob(["\uFEFF"+lines.join("\r\n")],{type:"text/csv;charset=utf-8"});
  const url=URL.createObjectURL(blob),link=document.createElement("a");
  link.href=url;link.download=filename;document.body.append(link);link.click();link.remove();setTimeout(()=>URL.revokeObjectURL(url),1000);
  $("#export-status").textContent="تم تجهيز "+records.length+" سجل في الملف "+filename;
}
function exportDate(value){
  if(value?.toDate)return value.toDate().toISOString();
  if(value instanceof Date)return value.toISOString();
  return value??"";
}
$("#export-listings").onclick=()=>exportCsv("mosta3mlak-listings.csv",[
  {label:"عنوان الإعلان",value:x=>x.title},{label:"القسم",value:x=>x.category},
  {label:"السعر بالجنيه",value:x=>x.priceEgp},{label:"الحالة",value:x=>x.status},
  {label:"المحافظة/المركز",value:x=>x.governorate},{label:"تاريخ الإنشاء",value:x=>exportDate(x.createdAt)}
],rows.listings||[]);
$("#export-orders").onclick=()=>exportCsv("mosta3mlak-orders.csv",[
  {label:"رقم الطلب",value:x=>x.id},{label:"المنتج",value:x=>x.listingTitle},
  {label:"السعر بالجنيه",value:x=>x.listingPriceEgp},{label:"رسوم المنصة المسجلة",value:x=>x.platformFeeEgp},
  {label:"الحالة",value:x=>x.status},{label:"تاريخ الإنشاء",value:x=>exportDate(x.createdAt)}
],rows.orders||[]);
$("#export-users").onclick=()=>exportCsv("mosta3mlak-users.csv",[
  {label:"اسم العرض",value:x=>x.displayName},{label:"المنطقة",value:x=>x.governorate},
  {label:"تاريخ التسجيل",value:x=>exportDate(x.createdAt)}
],rows.users||[]);

const tools=["إدارة الحسابات والحظر الآمن","سجل تدقيق إجراءات الإدارة","صلاحيات المشرفين","وضع الطوارئ وإيقاف النشر","تقارير الإيرادات والعمولات المحصلة","أكواد الخصم والحملات","كشف الإعلانات المكررة","تنبيهات البلاغات والأعطال","النسخ الاحتياطي الكامل (قيد التنفيذ)","إشعارات حسب المنطقة والفئة","إدارة البانرات والإعلانات المثبتة","ترتيب الأقسام والمنتجات","معاينة تجربة المستخدم","إدارة الشكاوى والمقترحات","الهوية البصرية والسياسات","تحليلات المناطق والأقسام","وضع الصيانة"];
$("#roadmap-list").innerHTML=tools.map((x,i)=>'<div class="roadmap-item"><b>'+String(i+1).padStart(2,"0")+". "+x+'</b><small>مرحلة تالية — غير مفعلة قبل إضافة صلاحيات واختبارات آمنة</small></div>').join("");
