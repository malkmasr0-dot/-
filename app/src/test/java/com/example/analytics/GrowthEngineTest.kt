package com.example.analytics

import com.example.model.Listing
import com.example.model.SellerReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthEngineTest {
    @Test
    fun discoveryScoreRewardsMatchingPreferencesAndNeverExceedsBounds() {
        val now = 1_800_000_000_000L
        val matching = listing("1", category = "SNEAKERS", size = "42", governorate = "أسيوط")
        val mismatch = listing("2", category = "HANDBAGS", size = "M", governorate = "القاهرة")
        val context = RecommendationContext(
            category = "SNEAKERS",
            size = "42",
            governorate = "أسيوط",
            maxBudgetEgp = 2_000,
            nowEpochMillis = now
        )

        val matchingScore = DiscoveryEngine.score(matching, context)
        val mismatchScore = DiscoveryEngine.score(mismatch, context)

        assertTrue(matchingScore in 0..100)
        assertTrue(matchingScore > mismatchScore)
    }

    @Test
    fun discoveryExcludesUnavailableAndInvalidPriceListings() {
        val context = RecommendationContext(nowEpochMillis = 1_800_000_000_000L)
        val results = DiscoveryEngine.rank(
            listOf(
                listing("available"),
                listing("sold", status = "SOLD"),
                listing("invalid", price = 0L)
            ),
            context
        )
        assertEquals(listOf("available"), results.map { it.listing.id })
    }

    @Test
    fun recommendedFirstPageDiversifiesSellersWithoutDroppingListings() {
        val listings = listOf(
            listing("a1", sellerId = "seller-a"),
            listing("a2", sellerId = "seller-a"),
            listing("a3", sellerId = "seller-a"),
            listing("a4", sellerId = "seller-a"),
            listing("a5", sellerId = "seller-a"),
            listing("b1", sellerId = "seller-b"),
            listing("b2", sellerId = "seller-b"),
            listing("b3", sellerId = "seller-b"),
            listing("c1", sellerId = "seller-c"),
            listing("c2", sellerId = "seller-c"),
            listing("c3", sellerId = "seller-c")
        )
        val result = DiscoveryEngine.rank(
            listings,
            RecommendationContext(nowEpochMillis = 1_800_000_000_000L)
        )

        assertEquals(listings.size, result.size)
        assertEquals(listings.map { it.id }.toSet(), result.map { it.listing.id }.toSet())
        // With only three sellers, a two-per-seller cap yields six first-page slots.
        val firstPageCapacity = minOf(10, listings.map { it.sellerId }.distinct().size * 2)
        assertTrue(result.take(firstPageCapacity).count { it.listing.sellerId == "seller-a" } <= 2)
    }

    @Test
    fun priceIntelligenceRequiresEnoughComparableListings() {
        val result = PriceIntelligence.evaluate(1_000, listOf(900, 1_000, 1_100, 950))
        assertEquals(PricePosition.INSUFFICIENT_DATA, result.position)
        assertNull(result.fairnessScorePercent)
    }

    @Test
    fun priceIntelligenceUsesMedianAndClassifiesDeviation() {
        val result = PriceIntelligence.evaluate(
            askingPriceEgp = 1_300,
            comparablePricesEgp = listOf(900, 1_000, 1_050, 1_100, 1_200, 1_000)
        )
        assertEquals(1_025L, result.medianPriceEgp)
        assertEquals(PricePosition.ABOVE_MARKET, result.position)
        assertTrue(result.fairnessScorePercent!! in 0..100)
    }

    @Test
    fun sellerTrustUsesConservativeWilsonBoundAndMarksSmallSamples() {
        val reviews = listOf(
            review(5), review(5), review(5), review(4), review(5)
        )
        val result = SellerTrustEngine.evaluate(reviews)
        assertEquals(5, result.sampleSize)
        assertEquals(5, result.positiveReviews)
        assertFalse(result.isReliableSample)
        assertTrue(result.trustScorePercent in 0..100)
    }

    @Test
    fun sellerTrustDoesNotInventScoreWithoutReviews() {
        val result = SellerTrustEngine.evaluate(emptyList())
        assertEquals(0, result.trustScorePercent)
        assertFalse(result.isReliableSample)
    }

    @Test
    fun growthMetricsCalculateFunnelAndAcquisitionCost() {
        val result = GrowthMetricsCalculator.calculate(
            impressions = 1_000,
            listingOpens = 200,
            favorites = 40,
            contactStarts = 30,
            orders = 10,
            completedOrders = 8,
            referredUsers = 20,
            activatedReferredUsers = 12,
            newUsers = 50,
            activeUsers = 100,
            returningUsers = 35,
            marketingSpendEgp = 500
        )
        assertEquals(20.0, result.clickThroughRatePercent, 0.001)
        assertEquals(20.0, result.favoriteRatePercent, 0.001)
        assertEquals(15.0, result.contactRatePercent, 0.001)
        assertEquals(5.0, result.orderConversionPercent, 0.001)
        assertEquals(80.0, result.orderCompletionPercent, 0.001)
        assertEquals(60.0, result.referralActivationPercent, 0.001)
        assertEquals(35.0, result.returningUserRatePercent, 0.001)
        assertEquals(10.0, result.costPerAcquiredUserEgp!!, 0.001)
    }

    @Test
    fun growthMetricsAvoidDivisionByZeroAndDoNotInventAcquisitionCost() {
        val result = GrowthMetricsCalculator.calculate(
            impressions = 0,
            listingOpens = 0,
            favorites = 0,
            contactStarts = 0,
            orders = 0,
            completedOrders = 0,
            referredUsers = 0,
            activatedReferredUsers = 0,
            newUsers = 0,
            activeUsers = 0,
            returningUsers = 0,
            marketingSpendEgp = 500
        )
        assertEquals(0.0, result.clickThroughRatePercent, 0.001)
        assertNull(result.costPerAcquiredUserEgp)
    }

    private fun listing(
        id: String,
        category: String = "SNEAKERS",
        size: String = "42",
        governorate: String = "أسيوط",
        price: Long = 1_000,
        status: String = "AVAILABLE",
        sellerId: String = "seller"
    ) = Listing(
        id = id,
        sellerId = sellerId,
        sellerName = "Seller",
        title = "حذاء رياضي",
        description = "حالة ممتازة",
        category = category,
        size = size,
        governorate = governorate,
        priceEgp = price,
        status = status
    )

    private fun review(rating: Long) = SellerReview(
        orderId = "order-$rating",
        listingId = "listing",
        sellerId = "seller",
        buyerId = "buyer",
        rating = rating
    )
}
