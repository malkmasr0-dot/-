package com.example.util

import com.example.model.ClothingCategory
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.SellerReview
import java.text.Normalizer
import java.util.Locale

/** Deterministic offline-first marketplace helpers; no AI/API calls. */
object MarketplaceSmartTools {
    private val synonyms = mapOf(
        "كوتشي" to listOf("سنيكرز", "حذاء", "شوز"),
        "سنيكرز" to listOf("كوتشي", "حذاء", "شوز"),
        "شنطه" to listOf("شنطة", "حقيبة", "شنط"),
        "حريمي" to listOf("نسائي", "نساء"),
        "رجالي" to listOf("رجال"),
        "باك" to listOf("ظهر", "backpack")
    )

    // 1
    fun normalizeArabicText(value: String): String {
        val normalized = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه')
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        return normalized.replace(Regex("\\s+"), " ").trim()
    }

    // 2
    fun tokenizeSearch(value: String): List<String> =
        normalizeArabicText(value).split(' ').filter { it.length > 1 }.distinct()

    // 3
    fun expandSearchTerms(value: String): Set<String> {
        val terms = tokenizeSearch(value).toMutableSet()
        terms.toList().forEach { term -> synonyms[term]?.forEach { terms += normalizeArabicText(it) } }
        return terms
    }

    // 4
    fun matchesListingSearch(listing: Listing, query: String): Boolean {
        val queryTokens = tokenizeSearch(query)
        if (queryTokens.isEmpty()) return true
        val haystack = normalizeArabicText(
            listOfNotNull(listing.title, listing.description, listing.brand,
                listing.governorate, listing.area, listing.size).joinToString(" ")
        )

        // Each query token must match either itself or one of its synonyms.
        // This prevents a broad single-word match from returning unrelated items
        // when the user enters a more specific multi-word search.
        return queryTokens.all { token ->
            val alternatives = buildList {
                add(token)
                synonyms[token]?.mapTo(this) { normalizeArabicText(it) }
            }
            alternatives.any { term -> term in haystack }
        }
    }

    /**
     * Offline discovery ranking based only on visible listing quality signals.
     * It deliberately does not pretend to use clicks or sales data that the app
     * does not currently collect.
     */
    fun discoveryScore(listing: Listing): Int {
        val completeness = listingCompleteness(listing)
        val condition = conditionScore(listing.conditionEnum())
        val discount = discountPercent(listing.priceEgp, listing.originalPriceEgp)
        return (completeness * 35 / 100) +
            (condition * 25 / 100) +
            (discount * 20 / 100) +
            if (listing.isFeatured()) 5 else 0
    }

    fun rankForDiscovery(listings: List<Listing>): List<Listing> =
        listings.sortedWith(
            compareByDescending<Listing> { discoveryScore(it) }
                .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
        )

    // 5
    fun discountPercent(price: Long, originalPrice: Long?): Int {
        if (originalPrice == null || originalPrice <= 0L || price >= originalPrice) return 0
        return (((originalPrice - price).toDouble() / originalPrice) * 100).toInt().coerceIn(0, 100)
    }

    // 6
    fun savingsEgp(price: Long, originalPrice: Long?): Long =
        if (originalPrice != null && originalPrice > price) originalPrice - price else 0L

    // 7
    fun fitsBudget(price: Long, minPrice: Long?, maxPrice: Long?): Boolean =
        (minPrice == null || price >= minPrice) && (maxPrice == null || price <= maxPrice)

    // 8
    fun priceBand(price: Long): String = when {
        price < 250L -> "اقتصادي جداً"
        price < 600L -> "اقتصادي"
        price < 1200L -> "متوسط"
        price < 2500L -> "مرتفع"
        else -> "مميز"
    }

    // 9
    fun conditionScore(condition: ItemCondition): Int = when (condition) {
        ItemCondition.NEW_WITH_TAGS -> 100
        ItemCondition.LIKE_NEW -> 90
        ItemCondition.GOOD -> 75
        ItemCondition.FAIR -> 55
    }

    // 10
    fun listingCompleteness(listing: Listing): Int {
        val checks = listOf(
            listing.title.isNotBlank(), listing.description.length >= 20,
            listing.size.isNotBlank(), listing.brand?.isNotBlank() == true,
            listing.governorate.isNotBlank(), listing.area?.isNotBlank() == true,
            listing.priceEgp > 0, !listing.imageBase64.isNullOrBlank()
        )
        return checks.count { it } * 100 / checks.size
    }

    // 11
    fun missingListingDetails(listing: Listing): List<String> = buildList {
        if (listing.title.isBlank()) add("اسم القطعة")
        if (listing.description.length < 20) add("وصف أوضح")
        if (listing.size.isBlank()) add("المقاس")
        if (listing.brand.isNullOrBlank()) add("الماركة")
        if (listing.area.isNullOrBlank()) add("المنطقة")
        if (listing.imageBase64.isNullOrBlank()) add("صورة واضحة")
        if (listing.priceEgp <= 0) add("السعر")
    }

    // 12
    fun sellerAverageRating(reviews: List<SellerReview>, sellerId: String): Double? {
        val ratings = reviews.filter { it.sellerId == sellerId }.map { it.rating.coerceIn(1L, 5L) }
        return ratings.takeIf { it.isNotEmpty() }?.average()
    }

    // 13
    fun sellerReviewCount(reviews: List<SellerReview>, sellerId: String): Int =
        reviews.count { it.sellerId == sellerId }

    // 14
    fun normalizeEgyptianPhone(raw: String): String {
        val digits = raw.filter(Char::isDigit).map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                else -> ch
            }
        }.joinToString("")
        return when {
            digits.startsWith("0020") -> "+${digits.drop(2)}"
            digits.startsWith("20") && digits.length == 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 11 -> "+20${digits.drop(1)}"
            digits.length == 10 && digits.startsWith("1") -> "+20$digits"
            else -> digits
        }
    }

    // 15
    fun isValidEgyptianMobile(raw: String): Boolean =
        normalizeEgyptianPhone(raw).matches(Regex("\\+201[0125]\\d{8}"))

    // 16
    fun normalizeSize(raw: String): String = raw.map { ch ->
        when (ch) {
            in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
            in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
            else -> ch
        }
    }.joinToString("").trim()

    // 17
    fun suggestCategory(text: String): ClothingCategory {
        val value = normalizeArabicText(text)
        return when {
            listOf("شنطه ظهر", "باك باك", "backpack").any { normalizeArabicText(it) in value } -> ClothingCategory.BACKPACKS
            listOf("كروس", "crossbody").any { normalizeArabicText(it) in value } -> ClothingCategory.CROSSBODY
            listOf("شنطه", "شنطة", "حقيبه", "حقيبة").any { normalizeArabicText(it) in value } -> ClothingCategory.HANDBAGS
            listOf("حريمي", "نسائي").any { normalizeArabicText(it) in value } -> ClothingCategory.WOMEN_SHOES
            "رجالي" in value -> ClothingCategory.MEN_SHOES
            else -> ClothingCategory.SNEAKERS
        }
    }

    // 18
    fun conditionGuidance(condition: ItemCondition): String = when (condition) {
        ItemCondition.NEW_WITH_TAGS -> "اطلب صورة التيكت والكرتونة وتأكد من المقاس."
        ItemCondition.LIKE_NEW -> "راجع النعل والبطانة وأي آثار استخدام قبل الاستلام."
        ItemCondition.GOOD -> "اطلب صوراً قريبة لأي خدوش أو علامات استعمال."
        ItemCondition.FAIR -> "افحص القطعة بنفسك قبل الدفع واتفق على العيوب بوضوح."
    }

    // 19
    fun shareListingText(listing: Listing): String = buildString {
        append(listing.title.ifBlank { "قطعة للبيع" })
        append("\nالسعر: ").append(listing.priceEgp).append(" ج.م")
        append("\nالمقاس: ").append(listing.size.ifBlank { "غير محدد" })
        append("\nالحالة: ").append(listing.conditionEnum().labelAr)
        append("\nالمكان: ").append(listOfNotNull(listing.governorate, listing.area).joinToString(" - "))
        append("\nمن سوق دولاب أسيوط وديروط")
    }

    // 20
    fun buyerSafetyChecklist(): List<String> = listOf(
        "قابل البائع في مكان عام ومضاء.",
        "افحص الشوز أو الشنطة بنفسك قبل الدفع.",
        "لا تحول عربوناً لشخص لا تعرفه.",
        "طابق وصف الإعلان مع القطعة المستلمة.",
        "لا تشارك كود حماية الطلب مع أي شخص غير البائع وقت التسليم."
    )
}
