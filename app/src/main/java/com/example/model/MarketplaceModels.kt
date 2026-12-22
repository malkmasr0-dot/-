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
    BAGS("شنط", false, true),
    HANDBAGS("شنط يد وكتف", false, true),
    BACKPACKS("شنط ظهر وسفر", false, true),
    CROSSBODY("شنط كروس", false, true),
    WOMENS_CLOTHING("ملابس حريمي", false),
    MENS_CLOTHING("ملابس رجالي", false),
    ACCESSORIES("إكسسوارات", false),
    WATCHES("ساعات", false),
    BEAUTY("ميك أب وعناية", false),
    KIDS_CLOTHING("ملابس أطفال", false),
    KIDS_TOYS("ألعاب أطفال", false),
    KUWAITI_PRODUCTS("منتجات كويتية", false, false, true);

    companion object {
        fun fromRaw(raw: String?): ClothingCategory = when (raw?.trim()?.uppercase()) {
            "SHOES", "WOMEN_SHOES" -> WOMEN_SHOES
            // Legacy bag values now resolve to the dedicated bags category.
            "HANDBAGS", "BACKPACKS", "CROSSBODY" -> BAGS
            else -> entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: WOMEN_SHOES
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

val ASSIUT_DAIRUT_ZONES = listOf(
    "ملوي", "ديرمواس", "أبو قرقاص", "المنيا", "سمالوط", "مطاي",
    "بني مزار", "مغاغة", "العدوة",
    "أسيوط", "ديروط", "القوصية", "منفلوط", "أبنوب", "الفتح",
    "أبو تيج", "صدفا", "الغنايم", "ساحل سليم", "البداري"
)

val ASSIUT_DAIRUT_LOCATIONS = listOf(
    "ملوي - المدينة", "ملوي - إبشادات", "ملوي - تندة", "ملوي - أتقا",
    "ملوي - إتليدم", "ملوي - البرشا", "ملوي - الشيخ عبادة", "ملوي - سنجرج",
    "ملوي - أم قمص", "ديرمواس - المدينة", "ديرمواس - دلجا",
    "ديرمواس - بني حرام", "ديرمواس - نزلة البدرمان",
    "أبو قرقاص - المدينة", "المنيا - المدينة", "سمالوط - المدينة",
    "مطاي - المدينة", "بني مزار - المدينة", "مغاغة - المدينة", "العدوة - المدينة",
    "ديروط - المدينة", "ديروط - ديروط الشريف", "ديروط - دشلوط",
    "ديروط - صنبو", "ديروط - مسارة", "ديروط - ساو", "القوصية - المدينة",
    "منفلوط - المدينة", "أبنوب - المدينة", "الفتح - مدينة أسيوط الجديدة",
    "أسيوط - المدينة", "أسيوط - الوليدية", "أسيوط - فريال والنميس",
    "أسيوط - الجامعة والأزهر", "أسيوط - الحمراء", "أسيوط الجديدة",
    "أبو تيج - المدينة", "صدفا - المدينة", "الغنايم - المدينة",
    "ساحل سليم - المدينة", "البداري - المدينة"
)

fun isAssiutDairutLocation(location: String): Boolean {
    val normalized = location.trim().replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
    return ASSIUT_DAIRUT_ZONES.any { zone ->
        val normalizedZone = zone.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
        normalized.contains(normalizedZone, ignoreCase = true)
    }
}

val ASSIUT_DAIRUT_MEETING_SPOTS = listOf(
    "ميدان الساعة - ملوي",
    "محطة قطار ملوي",
    "موقف ملوي العمومي",
    "ميدان المحطة - ديروط",
    "موقف ديروط العمومي",
    "ميدان أسماء الله الحسنى - أسيوط",
    "محطة قطار أسيوط",
    "موقف ديرمواس العمومي",
    "محطة قطار ديرمواس"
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
data class SavedSearch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val searchTerm: String = "",
    val category: String = "ALL",
    val location: String = "",
    val minPriceEgp: Long? = null,
    val maxPriceEgp: Long? = null,
    val size: String = "",
    val condition: String = "",
    val onlyFeatured: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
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
    val category: String = ClothingCategory.WOMEN_SHOES.name,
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
    val imageUrl: String? = null,
    val imagePath: String? = null,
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
    val zone: String = "أسيوط وديروط",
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


@Keep
@IgnoreExtraProperties
data class MarketplaceConversation(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val participants: List<String> = emptyList(),
    val lastMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketplaceMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)


@Keep
@IgnoreExtraProperties
data class MarketplaceNotification(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val conversationId: String = "",
    val listingId: String? = null,
    val alertId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
