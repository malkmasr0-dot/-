package com.example.util

import com.example.model.FavoriteItem
import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.model.Order
import com.example.model.OrderStatus
import kotlin.math.roundToInt

data class CategoryMarketMetric(
    val category: String,
    val listingCount: Int,
    val averagePriceEgp: Long,
    val medianPriceEgp: Long,
    val favoriteCount: Int,
    val completedOrders: Int
)

data class MarketplaceAnalytics(
    val availableListings: Int,
    val reservedListings: Int,
    val soldListings: Int,
    val totalFavorites: Int?,
    val completedOrders: Int,
    val averageAskingPriceEgp: Long,
    val medianAskingPriceEgp: Long,
    val discountedListings: Int,
    val categoryMetrics: List<CategoryMarketMetric>,
    val insights: List<String>
)

/**
 * Deterministic, explainable marketplace intelligence.
 * This engine only uses records supplied to it; it does not fabricate traffic,
 * views, conversion rates, or demand signals that the app does not collect.
 */
object MarketplaceAnalyticsEngine {
    fun analyze(
        listings: List<Listing>,
        favorites: List<FavoriteItem>?,
        orders: List<Order>
    ): MarketplaceAnalytics {
        val available = listings.filter { it.statusEnum() == ListingStatus.AVAILABLE }
        val reserved = listings.count { it.statusEnum() == ListingStatus.RESERVED }
        val sold = listings.count { it.statusEnum() == ListingStatus.SOLD }
        val validPrices = available.map { it.priceEgp }.filter { it > 0L }.sorted()
        val completedOrders = orders.filter { it.statusEnum() == OrderStatus.DELIVERED }
        val favoriteCounts = favorites.orEmpty().groupingBy { it.listingId }.eachCount()

        val categories = listings.groupBy { it.categoryEnum().name }.map { (category, items) ->
            val prices = items.map { it.priceEgp }.filter { it > 0L }.sorted()
            CategoryMarketMetric(
                category = category,
                listingCount = items.size,
                averagePriceEgp = prices.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong() ?: 0L,
                medianPriceEgp = median(prices),
                favoriteCount = items.sumOf { favoriteCounts[it.id] ?: 0 },
                completedOrders = completedOrders.count { order -> items.any { it.id == order.listingId } }
            )
        }.sortedWith(compareByDescending<CategoryMarketMetric> { it.favoriteCount }
            .thenByDescending { it.listingCount })

        val insights = buildList {
            if (available.isEmpty()) add("السوق محتاج إعلانات جديدة؛ مفيش منتجات متاحة حالياً.")
            val mostSaved = categories.firstOrNull { it.favoriteCount > 0 }
            if (favorites != null && mostSaved != null) add("أكثر قسم عليه حفظ للمفضلة حالياً: ${categoryLabel(mostSaved.category)} (${mostSaved.favoriteCount} حفظ).")
            val noFavorites = available.count { (favoriteCounts[it.id] ?: 0) == 0 }
            if (favorites != null && available.isNotEmpty() && noFavorites > 0) add("$noFavorites إعلان متاح لم يحصل على أي إضافة للمفضلة؛ راجع الصور والعنوان والسعر.")
            val discounted = available.count { MarketplaceSmartTools.discountPercent(it.priceEgp, it.originalPriceEgp) > 0 }
            if (discounted > 0) add("يوجد $discounted إعلان بسعر أقل من السعر الأصلي المسجل.")
            if (completedOrders.isNotEmpty()) add("تم تسجيل ${completedOrders.size} طلباً تم تسليمه؛ التحليل يعتمد على الطلبات المسجلة فقط.")
            if (available.size >= 5) {
                val median = median(validPrices)
                if (median > 0L) add("السعر الوسيط للمنتجات المتاحة $median ج.م؛ استخدمه كمرجع مبدئي للتسعير.")
            }
            if (isEmpty()) add("البيانات الحالية غير كافية لاستخراج فرص واضحة؛ زوّد المنصة بإعلانات ومفضلات وطلبات.")
        }

        return MarketplaceAnalytics(
            availableListings = available.size,
            reservedListings = reserved,
            soldListings = sold,
            totalFavorites = favorites?.size,
            completedOrders = completedOrders.size,
            averageAskingPriceEgp = validPrices.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong() ?: 0L,
            medianAskingPriceEgp = median(validPrices),
            discountedListings = available.count { MarketplaceSmartTools.discountPercent(it.priceEgp, it.originalPriceEgp) > 0 },
            categoryMetrics = categories,
            insights = insights
        )
    }

    private fun median(sorted: List<Long>): Long {
        if (sorted.isEmpty()) return 0L
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle]
        else ((sorted[middle - 1] + sorted[middle]) / 2L)
    }

    private fun categoryLabel(category: String): String = when (category) {
        "WOMEN_SHOES" -> "الشوزات الحريمي"
        "MEN_SHOES" -> "الشوزات الرجالي"
        "SNEAKERS" -> "الكوتشي والسنيكرز"
        "HANDBAGS" -> "شنط اليد والكتف"
        "BACKPACKS" -> "شنط الظهر والسفر"
        "CROSSBODY" -> "شنط الكروس"
        else -> category
    }
}
