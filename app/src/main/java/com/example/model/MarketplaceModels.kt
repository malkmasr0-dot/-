package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ClothingCategory(
    val labelAr: String,
    val isShoeCategory: Boolean,
    val isBagCategory: Boolean = false,
    val isFoodCategory: Boolean = false
) {
    WOMEN_SHOES("شوزات حريمي", true),
    MEN_SHOES("شوزات رجالي", true),
    SNEAKERS("كوتشي وسنيكرز", true),
    HANDBAGS("شنط يد وكتف", false, true),
    BACKPACKS("شنط ظهر وسفر", false, true),
    CROSSBODY("شنط كروس", false, true),
    WOMENS_CLOTHING("ملابس حريمي", false),
    MENS_CLOTHING("ملابس رجالي", false),
    ACCESSORIES("إكسسوارات", false),
    WATCHES("ساعات", false),
    KIDS_CLOTHING("ملابس أطفال", false),
    KIDS_TOYS("ألعاب أطفال", false),
    KUWAITI_PRODUCTS("منتجات كويتية", false, false, true);

    companion object {
        fun fromRaw(raw: String?): ClothingCategory = when (raw) {
            "SHOES" -> SNEAKERS
            "BAGS" -> HANDBAGS
            else -> entries.firstOrNull { it.name == raw } ?: SNEAKERS
        }
    }
}

enum class ItemCondition(val labelAr: String, val badgeShortAr: String) {
    NEW_WITH_TAGS("زيرو بالكرتونة / التيكت", "بالكرتونة"),
    LIKE_NEW("كالجديد تماماً", "كالجديد"),
    GOOD("استعمال نظيف ممتاز", "ممتاز"),
    FAIR("حالة جيدة", "جيد");

    companion object {
        fun fromRaw(raw: String?): ItemCondition =
            entries.firstOrNull { it.name == raw } ?: GOOD
    }
}

enum class ListingStatus(val labelAr: String) {
    AVAILABLE("متاح"),
    RESERVED("محجوز"),
    SOLD("تم البيع");

    companion object {
        fun fromRaw(raw: String?): ListingStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class OrderStatus(val labelAr: String) {
    PENDING("بانتظار تأكيد الدفع"),
    CONFIRMED("تم تأكيد الدفع والحجز"),
    DELIVERED("تم التسليم"),
    CANCELLED("ملغي"),
    DECLINED("مرفوض");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentStatus(val labelAr: String) {
    AWAITING_PAYMENT("بانتظار الدفع"),
    CONFIRMED("الدفع مؤكد من الإدارة"),
    REFUNDED("تم رد المبلغ")
}

enum class SellerPayoutStatus(val labelAr: String) {
    NOT_READY("لم يحن موعد التحويل"),
    PENDING("مستحق التحويل"),
    PAID("تم تحويل مستحق البائع")
}

enum class FeaturedTier(val labelAr: String) {
    STANDARD("عادي"),
    FEATURED("إعلان مميز");

    companion object {
        fun fromRaw(raw: String?): FeaturedTier =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class ReportStatus(val labelAr: String) {
    OPEN("قيد المراجعة"),
    RESOLVED("تم الإجراء"),
    DISMISSED("مرفوض / لا مخالفة");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class OfferStatus(val labelAr: String) {
    PENDING("بانتظار رد البائع"),
    ACCEPTED("تم قبول العرض"),
    DECLINED("مرفوض");

    companion object {
        fun fromRaw(raw: String?): OfferStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class SortOption(val labelAr: String) {
    RECOMMENDED("الأقرب لذوقك"),
    NEWEST("الأحدث"),
    PRICE_LOW_HIGH("الأقل سعراً"),
    PRICE_HIGH_LOW("الأعلى سعراً")
}

val REPORT_REASONS = listOf(
    "منتج مقلد أو غير أصلي",
    "صور أو وصف غير مطابق للحقيقة",
    "سعر مبالغ فيه أو احتيال",
    "منتج خارج الشوزات والشنط",
    "محتوى غير لائق أو مسيء"
)

val ASSIUT_DAIRUT_ZONES = listOf(
    "أسيوط",
    "ديروط",
    "منفلوط",
    "القوصية",
    "أبنوب",
    "أبو تيج",
    "الغنايم",
    "ساحل سليم",
    "البداري",
    "صدفا",
    "الفتح",
    "أسيوط الجديدة",
    "ملوي",
    "ديرمواس"
)

/**
 * Supported marketplace delivery areas in Assiut and the southern Minya centers.
 * Names are stored with their governorate/center prefix to avoid collisions.
 * Village lists are based on public administrative/locality references; the UI
 * also keeps center-level choices for places not individually enumerated here.
 */
val ASSIUT_DAIRUT_LOCATIONS = (
    listOf(
        "أسيوط - المدينة", "أسيوط - الوليدية", "أسيوط - فريال والنميس",
        "أسيوط - الجامعة والأزهر", "أسيوط - الحمراء", "أسيوط الجديدة - المدينة",
        "أسيوط - مركز أسيوط", "أسيوط - بني حسين", "أسيوط - المطيعة",
        "أسيوط - منقباد", "أسيوط - درنكة", "أسيوط - نجع سبع", "أسيوط - الروضة",
        "أسيوط - موشا", "أسيوط - بني غالب", "أسيوط - شطب", "أسيوط - ريفا",
        "أسيوط - أولاد إبراهيم", "أسيوط - علوان", "أسيوط - الشغبة", "أسيوط - قرقارص",
        "أسيوط - دير درنكة", "أسيوط - مركز ديروط", "أسيوط - ديروط المدينة",
        "أسيوط - ديروط الشريف", "أسيوط - زاوية هارون", "أسيوط - أبو الهدر",
        "أسيوط - نزلة سرقنا", "أسيوط - الحوطا الغربية", "أسيوط - نزلة عبد الله",
        "أسيوط - العوامر", "أسيوط - دشلوط", "أسيوط - أبو كريم", "أسيوط - باويط",
        "أسيوط - نزلة ساو", "أسيوط - ساو", "أسيوط - صنبو", "أسيوط - بلاو",
        "أسيوط - خرافة", "أسيوط - نجع خضر", "أسيوط - جرف سرحان", "أسيوط - الكودية",
        "أسيوط - المناشي", "أسيوط - كوم انجاشة", "أسيوط - عواجة", "أسيوط - الرياض",
        "أسيوط - مسارة", "أسيوط - كوم بوها بحري", "أسيوط - مزينة",
        "أسيوط - الحوطا الشرقية", "أسيوط - بني يحيى", "أسيوط - نزلة بدوي",
        "أسيوط - قصر حيدر", "أسيوط - نزلة ظاهر", "أسيوط - بانوب ظهر الجمل",
        "أسيوط - نزلة مصطفى", "أسيوط - أمشول", "أسيوط - شلش",
        "أسيوط - نزلة العوامر", "أسيوط - بني مجد بحري", "أسيوط - ديروط المحطة",
        "أسيوط - نزلة مصطفى النديم", "أسيوط - أشلول", "أسيوط - نزلة باويط",
        "أسيوط - كودية النصارى", "أسيوط - كودية الإسلام", "أسيوط - خازندة",
        "أسيوط - النهاية", "أسيوط - المشاي", "أسيوط - النادرة بحري",
        "أسيوط - النادرة قبلي", "أسيوط - العارية", "أسيوط - العارية الشرقية",
        "أسيوط - نزلة محمد سلطان", "أسيوط - بني عمران", "أسيوط - نزلة العساوية",
        "أسيوط - منشأة خزام القبلية", "أسيوط - أمير العوس", "أسيوط - بني حمام",
        "أسيوط - ضرب بني حمام", "أسيوط - التصرية", "أسيوط - المطاهرة",
        "أسيوط - نزلة فرج محمود",
        "أسيوط - مركز منفلوط", "أسيوط - منفلوط المدينة", "أسيوط - بني عديات",
        "أسيوط - الحواتكة", "أسيوط - بني رافع", "أسيوط - بني شعران",
        "أسيوط - بني شقير", "أسيوط - جحدم", "أسيوط - كوم بوها",
        "أسيوط - مركز القوصية", "أسيوط - القوصية المدينة", "أسيوط - بني قرة",
        "أسيوط - بني يحيى قبلي", "أسيوط - المنشأة الكبرى", "أسيوط - التمساحية",
        "أسيوط - فزارة", "أسيوط - مير", "أسيوط - بني هلال", "أسيوط - عنك",
        "أسيوط - الأنصار", "أسيوط - الصبحة", "أسيوط - دير العمارنة",
        "أسيوط - مركز أبنوب", "أسيوط - أبنوب المدينة", "أسيوط - بني إبراهيم",
        "أسيوط - المعابدة", "أسيوط - الحمام", "أسيوط - عرب العوامر",
        "أسيوط - مركز أبو تيج", "أسيوط - أبو تيج المدينة", "أسيوط - الزرابي",
        "أسيوط - النخيلة", "أسيوط - بني سميع", "أسيوط - دكران",
        "أسيوط - مركز الغنايم", "أسيوط - الغنايم المدينة", "أسيوط - دير الجنادلة",
        "أسيوط - العزايزة", "أسيوط - مركز ساحل سليم", "أسيوط - ساحل سليم المدينة",
        "أسيوط - الشامية", "أسيوط - العونة", "أسيوط - بويط",
        "أسيوط - مركز البداري", "أسيوط - البداري المدينة", "أسيوط - العقال البحري",
        "أسيوط - النواورة", "أسيوط - العتمانية", "أسيوط - مركز صدفا",
        "أسيوط - صدفا المدينة", "أسيوط - أولاد إلياس", "أسيوط - مجريس",
        "أسيوط - البربا", "أسيوط - الدوير", "أسيوط - مركز الفتح",
        "أسيوط - الفتح", "أسيوط - الناصرية", "أسيوط - عرب مطير",
        "أسيوط - بني زيد", "أسيوط - الطوابية", "أسيوط - جزيرة الأكراد",
        "أسيوط - مركز أسيوط الجديدة"
    ) +
    listOf(
        "المدينة", "أبشادات", "أبو قلتة", "اتقا", "الإدارة", "الأشمونين",
        "البراجيل", "البرشا", "البركة", "البياضية", "الروضة", "الحرية",
        "الريرمون", "السواهجة", "الشيخ حسين", "الشيخ شبيكة", "الشيخ عبادة",
        "العرين بحري", "العرين قبلي", "المحرص", "المعصرة بحري", "أم قمص",
        "بني حافظ", "بني خالد", "بني روح", "تنده", "تونة الجبل",
        "جلال الشرقية", "دروة", "دير أبو حنس", "دير البرشا", "ديروط أم نخلة",
        "سنجرج", "شعراوي", "منشأة جلال الغربية", "عزبة مصطفى حمدي",
        "قصر هور", "قلبا", "قلندول", "منشأة المغالقة",
        "منشأة سيف النصر الشرقية", "منشأة سيف النصر الغربية", "نجع مركب",
        "نزلة العرين القبلي", "نزلة تنده", "نزلة تونة", "نزلة حمزاوي",
        "نزلة شروخ", "نواي", "هور"
    ).map { "المنيا - ملوي - $it" } +
    listOf(
        "المدينة", "أبو خلقة", "أسمو العروس", "البدرمان", "الحاج قنديل",
        "الرحمانية", "السوالم", "العمارية الغربية", "العمارية الشرقية",
        "الناصرية", "بني حرام", "بني سالم", "بني عمران", "تانوف",
        "تل بني عمران", "جزيرة تل بني عمران", "دلجا", "زعبرة", "طوخ",
        "تل العمارنة الغربي", "كفر خزام", "منشأة خزام الغربية",
        "منشأة سمهان", "نزلة البدرمان", "نزلة الحسايبة",
        "نزلة أولاد مرجان", "نزلة سعيد", "نزلة عبد المسيح",
        "نزلة محمد سمهان", "نزلة محمود"
    ).map { "المنيا - ديرمواس - $it" }
).distinct()

fun isAssiutDairutLocation(location: String): Boolean {
    val value = location.trim()
    return value.startsWith("أسيوط") ||
        value.startsWith("المنيا - ملوي") ||
        value.startsWith("المنيا - ديرمواس") ||
        value == "ملوي" ||
        value == "ديرمواس"
}

val ASSIUT_DAIRUT_MEETING_SPOTS = listOf(
    "أمام بوابة جامعة أسيوط",
    "محطة قطار أسيوط",
    "شارع الجمهورية - أسيوط",
    "ميدان أسماء الله الحسنى",
    "ميدان المحطة - ديروط",
    "موقف ديروط العمومي",
    "محطة قطار ملوي",
    "ميدان مجلس مدينة ملوي",
    "موقف ديرمواس العمومي",
    "ميدان مجلس مدينة ديرمواس"
)

val SHOE_SIZES = listOf(
    "36", "37", "38", "39", "40", "41", "42", "43", "44", "45", "46"
)

val BAG_SIZES = listOf(
    "صغير", "متوسط", "كبير", "مقاس موحد"
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val governorate: String = "أسيوط - المدينة",
    val phone: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val listingId: String = "",
    val title: String = "",
    val priceEgp: Long = 0L,
    val size: String = "",
    val governorate: String = "",
    val category: String = ClothingCategory.SNEAKERS.name,
    val imageBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun categoryEnum(): ClothingCategory = ClothingCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class Listing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = ClothingCategory.SNEAKERS.name,
    val size: String = "",
    val condition: String = ItemCondition.GOOD.name,
    val brand: String? = null,
    val governorate: String = "أسيوط - المدينة",
    val area: String? = null,
    val priceEgp: Long = 0L,
    val originalPriceEgp: Long? = null,
    val imageBase64: String? = null,
    val featuredTier: String = FeaturedTier.STANDARD.name,
    val boostFeePaidEgp: Long = 0L,
    val status: String = ListingStatus.AVAILABLE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ClothingCategory = ClothingCategory.fromRaw(category)
    fun conditionEnum(): ItemCondition = ItemCondition.fromRaw(condition)
    fun statusEnum(): ListingStatus = ListingStatus.fromRaw(status)
    fun featuredTierEnum(): FeaturedTier = FeaturedTier.fromRaw(featuredTier)
    fun isFeatured(): Boolean = featuredTierEnum() == FeaturedTier.FEATURED
    fun verificationCode(): String = if (id.isBlank()) "DA-NEW" else "DA-${id.takeLast(4).uppercase()}"
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val listingSize: String = "",
    val listingPriceEgp: Long = 0L,
    val platformFeeEgp: Long = 0L,
    val sellerNetEgp: Long = 0L,
    val listingImageBase64: String? = null,
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val deliveryGovernorate: String = "",
    val deliveryAddress: String = "",
    val buyerNote: String? = null,
    val sellerId: String = "",
    val sellerName: String = "",
    val paymentMethod: String = "INSTAPAY",
    val buyerPaymentReference: String? = null,
    val paymentStatus: String = "AWAITING_PAYMENT",
    val paymentConfirmedBy: String? = null,
    @ServerTimestamp val paymentConfirmedAt: Timestamp? = null,
    val sellerPayoutStatus: String = "NOT_READY",
    val sellerPayoutReference: String? = null,
    val sellerPayoutBy: String? = null,
    @ServerTimestamp val sellerPayoutAt: Timestamp? = null,
    val refundStatus: String = "NONE",
    val refundReference: String? = null,
    val refundBy: String? = null,
    @ServerTimestamp val refundAt: Timestamp? = null,
    val promoCode: String? = null,
    val discountEgp: Long = 0L,
    val brokerId: String? = null,
    val brokerCode: String? = null,
    val brokerName: String? = null,
    val brokerCommissionEgp: Long = 0L,
    val submittedPin: String? = null,
    val status: String = OrderStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromRaw(status)
    fun trackingCode(): String = if (id.isBlank()) "ORD-NEW" else "ORD-${id.takeLast(5).uppercase()}"
    fun effectiveFinalPriceEgp(): Long = (listingPriceEgp - discountEgp).coerceAtLeast(10L)
}

@Keep
@IgnoreExtraProperties
data class OrderProtectionPin(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val buyerId: String = "",
    val sellerId: String = "",
    val pin: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "settings",
    val commissionPercent: Long = 5L,
    val boostFeeEgp: Long = 35L,
    val instapayHandle: String = "",
    val vodafoneCashNumber: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PromoCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountPercent: Long = 10L,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BrokerProfile(
    @DocumentId val id: String = "",
    val code: String = "",
    val brokerId: String = "",
    val brokerName: String = "",
    val phone: String = "",
    val zone: String = "أسيوط والمنيا",
    val commissionPercent: Long = 5L,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceOffer(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val listingPriceEgp: Long = 0L,
    val offeredPriceEgp: Long = 0L,
    val listingImageBase64: String? = null,
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val note: String? = null,
    val status: String = OfferStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): OfferStatus = OfferStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SellerReview(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val sellerId: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val rating: Long = 5L,
    val comment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ListingReport(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val sellerId: String = "",
    val reporterId: String = "",
    val reason: String = "",
    val details: String? = null,
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun statusEnum(): ReportStatus = ReportStatus.fromRaw(status)
}



@Keep
@IgnoreExtraProperties
data class OrderDispute(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val reporterId: String = "",
    val otherPartyId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null
)
