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
    PENDING("بانتظار التأكيد"),
    CONFIRMED("تم التأكيد"),
    DELIVERED("تم التسليم"),
    CANCELLED("ملغي"),
    DECLINED("مرفوض");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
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
    NEWEST("الأحدث"),
    PRICE_LOW_HIGH("الأقل سعراً"),
    PRICE_HIGH_LOW("الأعلى سعراً")
}

val REPORT_REASONS = listOf(
    "منتج مقلد أو غير أصلي",
    "صور أو وصف غير مطابق للحقيقة",
    "سعر مبالغ فيه أو احتيال",
    "منتج خارج الشوزات والملابس النسائية",
    "محتوى غير لائق أو مسيء"
)

// Launch geography: Malawy plus Assiut Governorate, with detailed localities for Dairut.
val ASSIUT_DAIRUT_ZONES = listOf(
    "ملوي", "ديروط", "أسيوط", "القوصية", "منفلوط", "أبنوب",
    "الفتح", "ساحل سليم", "البداري", "أبو تيج", "صدفا", "الغنايم"
)

val ASSIUT_DAIRUT_LOCATIONS = listOf(
    // مركز ملوي
    "ملوي - المدينة", "ملوي - شارع المجيدي", "ملوي - المحطة", "ملوي - السوق",
    "ملوي - إبشادات", "ملوي - تندة", "ملوي - أتقا", "ملوي - إتليدم",
    "ملوي - البرشا", "ملوي - الشيخ عبادة", "ملوي - سنجرج", "ملوي - أم قمص",
    // مركز ديروط والقرى التابعة له
    "ديروط - المدينة", "ديروط - ديروط الشريف", "ديروط - دشلوط", "ديروط - صنبو",
    "ديروط - مسارة", "ديروط - ساو", "ديروط - نزلة ساو", "ديروط - باويط",
    "ديروط - نزلة باويط", "ديروط - سرقنا", "ديروط - نزلة سرقنا",
    "ديروط - زاوية هارون", "ديروط - أبو الهدر", "ديروط - نزلة بدوي",
    "ديروط - نزلة فرج محمود", "ديروط - المطاوعة", "ديروط - الحواطة الشرقية",
    "ديروط - الحواطة الغربية", "ديروط - جرف سرحان", "ديروط - كودية الإسلام",
    "ديروط - كودية النصارى", "ديروط - كوم بوها بحري", "ديروط - كوم انجاشة",
    "ديروط - بني يحيى بحري", "ديروط - المندرة", "ديروط - شلش",
    "ديروط - نزلة عبد اللاه", "ديروط - نزلة بلال", "ديروط - مزينة",
    "ديروط - أبو كريم", "ديروط - بانوب", "ديروط - أمشول", "ديروط - قلانش",
    "ديروط - أبو جبل بحري", "ديروط - الشيخ مساعد", "ديروط - نزلة العوامر",
    "ديروط - بني مجد بحري", "ديروط - نزلة مصطفى النديم",
    // مدينة أسيوط ومراكز المحافظة
    "أسيوط - المدينة", "أسيوط - الوليدية", "أسيوط - منقباد", "أسيوط - درنكة",
    "أسيوط - المطيعة", "أسيوط - بني حسين", "أسيوط - علوان", "أسيوط - الهدايا",
    "القوصية - المدينة", "القوصية - مير", "القوصية - بني قرة", "القوصية - فزارة",
    "منفلوط - المدينة", "منفلوط - بني عديات", "منفلوط - الحواتكة",
    "أبنوب - المدينة", "أبنوب - بني إبراهيم", "أبنوب - كوم المنصورة",
    "الفتح - مدينة الفتح", "الفتح - عرب مطير",
    "ساحل سليم - المدينة", "ساحل سليم - الشامية",
    "البداري - المدينة", "البداري - العقال البحري",
    "أبو تيج - المدينة", "أبو تيج - النخيلة", "أبو تيج - الزرابي",
    "صدفا - المدينة", "صدفا - أولاد إلياس",
    "الغنايم - المدينة", "الغنايم - دير الجنادلة"
)

// Retain the legacy helper name for source compatibility; accept every configured launch area.
fun isAssiutDairutLocation(location: String): Boolean {
    val normalized = location.trim()
    return ASSIUT_DAIRUT_ZONES.any { normalized.startsWith(it) } ||
        ASSIUT_DAIRUT_LOCATIONS.any { normalized.equals(it, ignoreCase = true) }
}

val ASSIUT_DAIRUT_MEETING_SPOTS = listOf(
    "ميدان الساعة - ملوي", "محطة قطار ملوي", "موقف ملوي العمومي",
    "ميدان المحطة - ديروط", "موقف ديروط العمومي", "ميدان المجذوب - أسيوط",
    "محطة قطار أسيوط"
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
    val governorate: String = "ملوي - المدينة",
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
    val governorate: String = "ملوي - المدينة",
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
    val paymentMethod: String = "CASH_ON_DELIVERY",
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
    val zone: String = "مركز ملوي",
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
