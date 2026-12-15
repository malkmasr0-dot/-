package com.example

import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.util.PriceAssessment
import com.example.util.PriceBenchmarkEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class PriceBenchmarkEngineTest {
    private fun listing(id: String, price: Long, status: String = ListingStatus.AVAILABLE.name) =
        Listing(id = id, category = "MEN_SHOES", condition = "GOOD", size = "42",
            priceEgp = price, status = status)

    @Test fun comparesOnlyMatchingAvailableListingsAndUsesMedian() {
        val target = listing("target", 900)
        val result = PriceBenchmarkEngine.benchmark(target, listOf(
            target, listing("a", 400), listing("b", 500), listing("c", 600),
            listing("reserved", 100, ListingStatus.RESERVED.name),
            Listing(id = "other-size", category = "MEN_SHOES", condition = "GOOD", size = "43", priceEgp = 100)
        ))
        assertEquals(3, result.sampleCount)
        assertEquals(500L, result.medianPriceEgp)
        assertEquals(PriceAssessment.MUCH_ABOVE_MARKET, result.assessment)
    }

    @Test fun refusesToClassifyWithFewerThanThreeComparables() {
        val target = listing("target", 700)
        val result = PriceBenchmarkEngine.benchmark(target, listOf(target, listing("a", 500), listing("b", 600)))
        assertEquals(2, result.sampleCount)
        assertEquals(PriceAssessment.INSUFFICIENT_DATA, result.assessment)
    }

    @Test fun identifiesPriceWithinMarketRange() {
        val target = listing("target", 520)
        val result = PriceBenchmarkEngine.benchmark(target,
            listOf(target, listing("a", 500), listing("b", 520), listing("c", 540)))
        assertEquals(PriceAssessment.IN_MARKET_RANGE, result.assessment)
        assertEquals(0, result.differencePercent)
    }
}
