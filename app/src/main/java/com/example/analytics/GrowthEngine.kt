package com.example.analytics

import com.example.model.Listing
import com.example.model.SellerReview
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Explainable, deterministic growth and discovery algorithms.
 *
 * These functions only score data supplied by the app. They do not fabricate
 * impressions, clicks, conversions, or seller reputation when those events are
 * not collected. Production business decisions must still be validated server-side.
 */
data class RecommendationContext(
    val category: String? = null,
    val size: String? = null,
    val governorate: String? = null,
    val preferredCondition: String? = null,
    val maxBudgetEgp: Long? = null,
    val nowEpochMillis: Long
)

data class RecommendedListing(
    val listing: Listing,
    val scorePercent: Int
)

object DiscoveryEngine {
    private const val CATEGORY_WEIGHT = 0.25
    private const val SIZE_WEIGHT = 0.20
    private const val LOCATION_WEIGHT = 0.15
    private const val CONDITION_WEIGHT = 0.10
    private const val FRESHNESS_WEIGHT = 0.10
    private const val PRICE_WEIGHT = 0.15
    private const val FEATURED_WEIGHT = 0.05
    private const val DAY_MILLIS = 86_400_000.0

    fun score(listing: Listing, context: RecommendationContext): Int {
        if (listing.statusEnum().name != "AVAILABLE" || listing.priceEgp <= 0L) return 0

        val category = matchScore(context.category, listing.category)
        val size = matchScore(context.size, listing.size)
        val location = matchScore(context.governorate, listing.governorate)
        val condition = matchScore(context.preferredCondition, listing.condition)

        // Missing timestamps are neutral, not treated as freshly published.
        val createdAt = listing.createdAt?.toDate()?.time
        val freshness = if (createdAt == null) 0.5 else {
            val ageMillis = (context.nowEpochMillis - createdAt).coerceAtLeast(0L)
            val ageDays = ageMillis / DAY_MILLIS
            // Exponential freshness decay: a listing's freshness halves roughly every 9.7 days.
            exp(-ageDays / 14.0).coerceIn(0.0, 1.0)
        }

        val budget = context.maxBudgetEgp?.takeIf { it > 0L }
        val price = when {
            budget == null -> 0.5
            listing.priceEgp <= budget -> 1.0 - (listing.priceEgp.toDouble() / budget) * 0.35
            else -> (budget.toDouble() / listing.priceEgp).coerceIn(0.0, 1.0) * 0.45
        }
        val featured = if (listing.isFeatured()) 1.0 else 0.0

        val weighted = category * CATEGORY_WEIGHT +
            size * SIZE_WEIGHT +
            location * LOCATION_WEIGHT +
            condition * CONDITION_WEIGHT +
            freshness * FRESHNESS_WEIGHT +
            price * PRICE_WEIGHT +
            featured * FEATURED_WEIGHT

        return (weighted * 100.0).roundToInt().coerceIn(0, 100)
    }

    /**
     * Ranks every eligible listing, then diversifies the first page so one seller
     * cannot occupy more than two of its ten positions when alternatives exist.
     * The score remains the primary ranking signal; deferred items are never dropped.
     */
    fun rank(listings: List<Listing>, context: RecommendationContext): List<RecommendedListing> {
        val ranked = listings.asSequence()
            .filter { it.statusEnum().name == "AVAILABLE" && it.priceEgp > 0L }
            .map { RecommendedListing(it, score(it, context)) }
            .sortedWith(compareByDescending<RecommendedListing> { it.scorePercent }
                .thenByDescending { it.listing.createdAt?.toDate()?.time ?: 0L })
            .toList()

        val firstPage = mutableListOf<RecommendedListing>()
        val deferred = mutableListOf<RecommendedListing>()
        val sellerCounts = mutableMapOf<String, Int>()

        ranked.forEach { candidate ->
            if (firstPage.size >= 10) {
                deferred += candidate
            } else {
                val sellerId = candidate.listing.sellerId
                if (sellerId.isNotBlank() && (sellerCounts[sellerId] ?: 0) >= 2) {
                    deferred += candidate
                } else {
                    firstPage += candidate
                    if (sellerId.isNotBlank()) {
                        sellerCounts[sellerId] = (sellerCounts[sellerId] ?: 0) + 1
                    }
                }
            }
        }

        return firstPage + deferred
    }

    private fun matchScore(preference: String?, actual: String): Double {
        if (preference.isNullOrBlank()) return 0.5
        return if (preference.trim().equals(actual.trim(), ignoreCase = true)) 1.0 else 0.0
    }
}

enum class PricePosition { BELOW_MARKET, FAIR, ABOVE_MARKET, INSUFFICIENT_DATA }

data class PriceFairnessResult(
    val position: PricePosition,
    val sampleCount: Int,
    val medianPriceEgp: Long,
    val deviationPercent: Int?,
    val fairnessScorePercent: Int?
)

object PriceIntelligence {
    private const val MIN_COMPARABLES = 5

    /**
     * Compares an asking price with the median of comparable listings.
     * Five observations are required to avoid presenting tiny samples as a market estimate.
     */
    fun evaluate(askingPriceEgp: Long, comparablePricesEgp: List<Long>): PriceFairnessResult {
        val prices = comparablePricesEgp.filter { it > 0L }.sorted()
        if (askingPriceEgp <= 0L || prices.size < MIN_COMPARABLES) {
            return PriceFairnessResult(
                PricePosition.INSUFFICIENT_DATA, prices.size, median(prices), null, null
            )
        }

        val marketMedian = median(prices)
        if (marketMedian <= 0L) {
            return PriceFairnessResult(
                PricePosition.INSUFFICIENT_DATA, prices.size, 0L, null, null
            )
        }

        val deviation = ((askingPriceEgp - marketMedian).toDouble() /
            marketMedian.toDouble()) * 100.0
        val deviationPercent = deviation.roundToInt()
        val score = (100.0 - abs(deviation) * 2.0).roundToInt().coerceIn(0, 100)
        val position = when {
            deviation < -10.0 -> PricePosition.BELOW_MARKET
            deviation > 10.0 -> PricePosition.ABOVE_MARKET
            else -> PricePosition.FAIR
        }
        return PriceFairnessResult(position, prices.size, marketMedian, deviationPercent, score)
    }

    private fun median(sorted: List<Long>): Long {
        if (sorted.isEmpty()) return 0L
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle]
        else ((sorted[middle - 1] / 2.0) + (sorted[middle] / 2.0)).roundToInt().toLong()
    }
}

data class SellerTrustResult(
    val sampleSize: Int,
    val positiveReviews: Int,
    val trustScorePercent: Int,
    val isReliableSample: Boolean
)

object SellerTrustEngine {
    private const val Z = 1.96
    private const val MIN_RELIABLE_REVIEWS = 10

    /** Wilson lower confidence bound for the share of 4-5 star reviews. */
    fun evaluate(reviews: List<SellerReview>): SellerTrustResult {
        val ratings = reviews.map { it.rating }.filter { it in 1L..5L }
        val n = ratings.size
        val positive = ratings.count { it >= 4L }
        if (n == 0) return SellerTrustResult(0, 0, 0, false)

        val observed = positive.toDouble() / n
        val z2 = Z * Z
        val denominator = 1.0 + z2 / n
        val center = observed + z2 / (2.0 * n)
        val margin = Z * sqrt((observed * (1.0 - observed) + z2 / (4.0 * n)) / n)
        val lowerBound = ((center - margin) / denominator).coerceIn(0.0, 1.0)

        return SellerTrustResult(
            sampleSize = n,
            positiveReviews = positive,
            trustScorePercent = (lowerBound * 100.0).roundToInt(),
            isReliableSample = n >= MIN_RELIABLE_REVIEWS
        )
    }
}

data class MarketplaceGrowthMetrics(
    val clickThroughRatePercent: Double,
    val favoriteRatePercent: Double,
    val contactRatePercent: Double,
    val orderConversionPercent: Double,
    val orderCompletionPercent: Double,
    val referralActivationPercent: Double,
    val returningUserRatePercent: Double,
    val costPerAcquiredUserEgp: Double?
)

object GrowthMetricsCalculator {
    /**
     * Pass actual event counts from analytics storage. Zero denominators return 0%;
     * acquisition cost is null when there are no acquired users.
     */
    fun calculate(
        impressions: Long,
        listingOpens: Long,
        favorites: Long,
        contactStarts: Long,
        orders: Long,
        completedOrders: Long,
        referredUsers: Long,
        activatedReferredUsers: Long,
        newUsers: Long,
        activeUsers: Long,
        returningUsers: Long,
        marketingSpendEgp: Long
    ): MarketplaceGrowthMetrics {
        val safeImpressions = impressions.coerceAtLeast(0L)
        val safeOpens = listingOpens.coerceAtLeast(0L)
        val safeOrders = orders.coerceAtLeast(0L)
        val safeActive = activeUsers.coerceAtLeast(0L)
        val safeReferrals = referredUsers.coerceAtLeast(0L)
        val acquired = newUsers.coerceAtLeast(0L)

        return MarketplaceGrowthMetrics(
            clickThroughRatePercent = rate(safeOpens, safeImpressions),
            favoriteRatePercent = rate(favorites, safeOpens),
            contactRatePercent = rate(contactStarts, safeOpens),
            orderConversionPercent = rate(safeOrders, safeOpens),
            orderCompletionPercent = rate(completedOrders, safeOrders),
            referralActivationPercent = rate(activatedReferredUsers, safeReferrals),
            returningUserRatePercent = rate(returningUsers, safeActive),
            costPerAcquiredUserEgp = if (acquired == 0L) null
                else marketingSpendEgp.coerceAtLeast(0L).toDouble() / acquired
        )
    }

    private fun rate(numerator: Long, denominator: Long): Double {
        if (denominator <= 0L) return 0.0
        return (numerator.coerceAtLeast(0L).toDouble() / denominator.toDouble() * 100.0)
            .coerceIn(0.0, 100.0)
    }
}
