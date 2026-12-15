package com.example

import com.example.model.FavoriteItem
import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.util.MarketplaceAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceAnalyticsEngineTest {
    @Test fun computesInventoryPricingFavoritesAndDeliveredOrders() {
        val listings = listOf(
            Listing(id = "shoe1", title = "كوتشي", category = "MEN_SHOES", priceEgp = 500, originalPriceEgp = 800),
            Listing(id = "shoe2", title = "سنيكرز", category = "MEN_SHOES", priceEgp = 700),
            Listing(id = "bag1", title = "شنطة", category = "HANDBAGS", priceEgp = 900, status = ListingStatus.SOLD.name),
            Listing(id = "bag2", title = "شنطة تانية", category = "HANDBAGS", priceEgp = 600, status = ListingStatus.RESERVED.name)
        )
        val favorites = listOf(
            FavoriteItem(listingId = "shoe1"),
            FavoriteItem(listingId = "shoe1"),
            FavoriteItem(listingId = "bag1")
        )
        val orders = listOf(
            Order(listingId = "bag1", status = OrderStatus.DELIVERED.name),
            Order(listingId = "shoe2", status = OrderStatus.PENDING.name)
        )

        val result = MarketplaceAnalyticsEngine.analyze(listings, favorites, orders)
        assertEquals(2, result.availableListings)
        assertEquals(1, result.reservedListings)
        assertEquals(1, result.soldListings)
        assertEquals(3, result.totalFavorites)
        assertEquals(1, result.completedOrders)
        assertEquals(600L, result.averageAskingPriceEgp)
        assertEquals(600L, result.medianAskingPriceEgp)
        assertEquals(1, result.discountedListings)
        assertEquals(2, result.categoryMetrics.first().favoriteCount)
        assertTrue(result.insights.any { it.contains("أكثر قسم") })
    }

    @Test fun emptyDataReturnsSafeZeroMetricsAndUsefulInsight() {
        val result = MarketplaceAnalyticsEngine.analyze(emptyList(), emptyList(), emptyList())
        assertEquals(0, result.availableListings)
        assertEquals(0L, result.medianAskingPriceEgp)
        assertTrue(result.insights.isNotEmpty())
    }

    @Test fun pendingOrdersAreNotCountedAsCompleted() {
        val result = MarketplaceAnalyticsEngine.analyze(
            listOf(Listing(id = "x", priceEgp = 100)),
            emptyList(),
            listOf(Order(listingId = "x", status = OrderStatus.PENDING.name))
        )
        assertEquals(0, result.completedOrders)
    }
}
