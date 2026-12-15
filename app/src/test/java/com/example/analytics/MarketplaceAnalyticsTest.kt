package com.example.analytics

import com.example.model.Listing
import com.example.model.ListingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceAnalyticsTest {
    @Test
    fun summarizesListingsAndCompleteness() {
        val rows = listOf(
            listing("1", "حذاء رياضي", 1000, "AVAILABLE"),
            listing("2", "شنطة يد", 500, "SOLD"),
            listing("3", "حذاء رياضي", 1200, "RESERVED")
        )

        val result = MarketplaceAnalytics.from(rows)

        assertEquals(3, result.totalListings)
        assertEquals(1, result.availableListings)
        assertEquals(1, result.soldListings)
        assertEquals(1, result.reservedListings)
        assertEquals(1000L, result.medianPriceEgp)
        assertEquals(100, result.dataCompletenessPercent)
    }

    @Test
    fun detectsDuplicateListingsWithoutCountingThemAsEngagement() {
        val result = MarketplaceAnalytics.from(
            listOf(
                listing("a", "حذاء   رياضي", 900),
                listing("b", " حذاء رياضي ", 950)
            )
        )
        assertEquals(listOf("a", "b"), result.possibleDuplicates.sorted())
    }

    @Test
    fun emptyDatasetReturnsSafeZeroMetrics() {
        val result = MarketplaceAnalytics.from(emptyList())
        assertEquals(0, result.totalListings)
        assertEquals(0L, result.averagePriceEgp)
        assertEquals(100, result.dataCompletenessPercent)
        assertTrue(result.priceOutliers.isEmpty())
    }

    private fun listing(
        id: String,
        title: String,
        price: Long,
        status: String = ListingStatus.AVAILABLE.name
    ) = Listing(
        id = id,
        sellerId = "seller",
        sellerName = "Seller",
        title = title,
        description = "وصف كافٍ للمنتج",
        category = "SNEAKERS",
        size = "42",
        governorate = "أسيوط - المدينة",
        priceEgp = price,
        status = status
    )
}

class CommissionCalculatorTest {
    @Test
    fun splitsPlatformBrokerAndSellerAmounts() {
        val quote = CommissionCalculator.quote(
            itemPriceEgp = 10_000,
            commissionPercent = 5,
            discountEgp = 500,
            brokerCommissionPercent = 3
        )
        assertEquals(9_500L, quote.buyerPayableEgp)
        assertEquals(500L, quote.platformFeeEgp)
        assertEquals(300L, quote.brokerCommissionEgp)
        assertEquals(9_200L, quote.sellerNetEgp)
    }

    @Test
    fun brokerFeeCannotExceedRemainderAfterPlatformFee() {
        val quote = CommissionCalculator.quote(
            itemPriceEgp = 100,
            commissionPercent = 25,
            brokerCommissionPercent = 15
        )
        assertEquals(25L, quote.platformFeeEgp)
        assertEquals(15L, quote.brokerCommissionEgp)
        assertEquals(60L, quote.sellerNetEgp)
    }
}
