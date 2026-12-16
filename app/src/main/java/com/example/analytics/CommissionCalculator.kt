package com.example.analytics

/**
 * Mirrors the current marketplace's cash-on-delivery commission split.
 * Amounts are whole Egyptian pounds. This is a preview/calculation utility only:
 * authoritative fees must be recalculated by a trusted backend before payment/settlement.
 */
data class CommissionQuote(
    val itemPriceEgp: Long,
    val discountEgp: Long,
    val buyerPayableEgp: Long,
    val platformFeeEgp: Long,
    /** Platform margin after funding the buyer discount; may be negative for subsidized orders. */
    val platformNetEgp: Long,
    val brokerCommissionEgp: Long,
    val sellerNetEgp: Long
)

object CommissionCalculator {
    fun quote(
        itemPriceEgp: Long,
        commissionPercent: Long,
        discountEgp: Long = 0L,
        brokerCommissionPercent: Long = 0L
    ): CommissionQuote {
        require(itemPriceEgp in 10L..500_000L) { "سعر المنتج غير صالح" }
        require(commissionPercent in 1L..25L) { "نسبة عمولة المنصة غير صالحة" }
        require(discountEgp in 0L..(itemPriceEgp - 10L)) { "قيمة الخصم غير صالحة؛ يجب ألا يقل المبلغ المستحق عن 10 جنيهات" }
        require(brokerCommissionPercent == 0L || brokerCommissionPercent in 2L..15L) {
            "نسبة عمولة الوسيط غير صالحة"
        }

        val platformFee = ((itemPriceEgp * commissionPercent) / 100L)
            .coerceAtLeast(1L)
            .coerceAtMost(itemPriceEgp)
        val brokerFee = if (brokerCommissionPercent == 0L) 0L else {
            ((itemPriceEgp * brokerCommissionPercent) / 100L)
                .coerceAtLeast(1L)
                .coerceAtMost((itemPriceEgp - platformFee).coerceAtLeast(0L))
        }
        return CommissionQuote(
            itemPriceEgp = itemPriceEgp,
            discountEgp = discountEgp,
            buyerPayableEgp = itemPriceEgp - discountEgp,
            platformFeeEgp = platformFee,
            // Coupons are explicitly platform-funded: seller and broker proceeds do not change.
            platformNetEgp = platformFee - discountEgp,
            brokerCommissionEgp = brokerFee,
            sellerNetEgp = itemPriceEgp - platformFee - brokerFee
        )
    }
}
