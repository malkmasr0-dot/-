package com.example.analytics

import com.example.model.Listing
import com.example.model.ListingStatus
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Deterministic analytics over data already available to the app.
 * This deliberately does not invent views, clicks, or conversion data that the app
 * does not currently collect.
 */
data class MarketplaceAnalytics(
    val totalListings: Int,
    val availableListings: Int,
    val soldListings: Int,
    val reservedListings: Int,
    val averagePriceEgp: Long,
    val medianPriceEgp: Long,
    val minimumPriceEgp: Long,
    val maximumPriceEgp: Long,
    val categoryCounts: Map<String, Int>,
    val conditionCounts: Map<String, Int>,
    val possibleDuplicates: List<String>,
    val priceOutliers: List<PriceOutlier>,
    val dataCompletenessPercent: Int
) {
    companion object {
        fun from(listings: List<Listing>): MarketplaceAnalytics {
            val validPrices = listings.map { it.priceEgp }.filter { it > 0L }.sorted()
            val median = when {
                validPrices.isEmpty() -> 0L
                validPrices.size % 2 == 1 -> validPrices[validPrices.size / 2]
                else -> ((validPrices[validPrices.size / 2 - 1] / 2.0) +
                    (validPrices[validPrices.size / 2] / 2.0)).roundToLong()
            }
            val categoryCounts = listings.groupingBy { it.category }.eachCount()
            val conditionCounts = listings.groupingBy { it.condition }.eachCount()

            val duplicateGroups = listings
                .filter { it.title.isNotBlank() }
                .groupBy {
                    listOf(
                        normalize(it.title),
                        it.category,
                        normalize(it.size),
                        normalize(it.governorate)
                    ).joinToString("|")
                }
                .filterValues { it.size > 1 }
            val duplicateIds = duplicateGroups.values.flatten().map { it.id }.filter { it.isNotBlank() }

            val outliers = listings
                .filter { it.priceEgp > 0L }
                .groupBy { it.category }
                .flatMap { (category, categoryListings) ->
                    val prices = categoryListings.map { it.priceEgp }.sorted()
                    if (prices.size < 4) emptyList() else {
                        val q1 = percentile(prices, 0.25)
                        val q3 = percentile(prices, 0.75)
                        val iqr = (q3 - q1).coerceAtLeast(0L)
                        val lower = (q1 - 2L * iqr).coerceAtLeast(0L)
                        val upper = q3 + 2L * iqr
                        categoryListings.filter { it.priceEgp < lower || it.priceEgp > upper }
                            .map { PriceOutlier(it.id, it.title, category, it.priceEgp, lower, upper) }
                    }
                }

            val completeCount = listings.count { listing ->
                if (listing.categoryEnum().name == "KUWAITI_PRODUCTS") {
                    // Kuwaiti product listings intentionally use a minimal schema.
                    listing.title.isNotBlank() &&
                        listing.category.isNotBlank() &&
                        listing.priceEgp > 0L
                } else {
                    listing.title.isNotBlank() &&
                        listing.description.isNotBlank() &&
                        listing.category.isNotBlank() &&
                        listing.size.isNotBlank() &&
                        listing.governorate.isNotBlank() &&
                        listing.priceEgp > 0L
                }
            }
            val completeness = if (listings.isEmpty()) 100
                else ((completeCount * 100.0) / listings.size).roundToLong().toInt()

            return MarketplaceAnalytics(
                totalListings = listings.size,
                availableListings = listings.count { it.statusEnum() == ListingStatus.AVAILABLE },
                soldListings = listings.count { it.statusEnum() == ListingStatus.SOLD },
                reservedListings = listings.count { it.statusEnum() == ListingStatus.RESERVED },
                averagePriceEgp = if (validPrices.isEmpty()) 0L
                    else (validPrices.average()).roundToLong(),
                medianPriceEgp = median,
                minimumPriceEgp = validPrices.firstOrNull() ?: 0L,
                maximumPriceEgp = validPrices.lastOrNull() ?: 0L,
                categoryCounts = categoryCounts,
                conditionCounts = conditionCounts,
                possibleDuplicates = duplicateIds,
                priceOutliers = outliers,
                dataCompletenessPercent = completeness
            )
        }

        private fun normalize(value: String): String =
            value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

        private fun percentile(sorted: List<Long>, fraction: Double): Long {
            if (sorted.isEmpty()) return 0L
            val index = ((sorted.size - 1) * fraction).toInt().coerceIn(sorted.indices)
            return sorted[index]
        }
    }
}

data class PriceOutlier(
    val listingId: String,
    val title: String,
    val category: String,
    val priceEgp: Long,
    val expectedLowerEgp: Long,
    val expectedUpperEgp: Long
)
