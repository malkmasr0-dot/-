package com.example.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CommissionCalculatorTest {
    @Test
    fun couponIsFundedByPlatformAndDoesNotReduceSellerOrBrokerProceeds() {
        val quote = CommissionCalculator.quote(
            itemPriceEgp = 1_000L,
            commissionPercent = 10L,
            discountEgp = 100L,
            brokerCommissionPercent = 5L
        )

        assertEquals(900L, quote.buyerPayableEgp)
        assertEquals(100L, quote.platformFeeEgp)
        assertEquals(0L, quote.platformNetEgp)
        assertEquals(50L, quote.brokerCommissionEgp)
        assertEquals(850L, quote.sellerNetEgp)
    }

    @Test
    fun couponLargerThanPlatformFeeIsReportedAsPlatformSubsidy() {
        val quote = CommissionCalculator.quote(
            itemPriceEgp = 1_000L,
            commissionPercent = 10L,
            discountEgp = 150L
        )

        assertEquals(-50L, quote.platformNetEgp)
        assertEquals(900L, quote.sellerNetEgp)
    }

    @Test
    fun buyerPayableNeverFallsBelowTenPounds() {
        assertThrows(IllegalArgumentException::class.java) {
            CommissionCalculator.quote(
                itemPriceEgp = 10L,
                commissionPercent = 10L,
                discountEgp = 1L
            )
        }
    }
}
