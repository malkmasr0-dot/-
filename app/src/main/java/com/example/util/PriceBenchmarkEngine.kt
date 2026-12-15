package com.example.util

import com.example.model.Listing
import com.example.model.ListingStatus
import kotlin.math.roundToInt

data class PriceBenchmark(
    val sampleCount: Int,
    val medianPriceEgp: Long,
    val lowerQuartileEgp: Long,
    val upperQuartileEgp: Long,
    val differencePercent: Int,
    val assessment: PriceAssessment
)

enum class PriceAssessment {
    INSUFFICIENT_DATA, MUCH_BELOW_MARKET, BELOW_MARKET,
    IN_MARKET_RANGE, ABOVE_MARKET, MUCH_ABOVE_MARKET
}

/** Descriptive comparison with available listings matching category, condition and size. */
object PriceBenchmarkEngine {
    private const val MIN_COMPARABLES = 3

    fun benchmark(target: Listing, listings: List<Listing>): PriceBenchmark {
        val prices = listings.asSequence()
            .filter { it.id != target.id }
            .filter { it.statusEnum() == ListingStatus.AVAILABLE }
            .filter { it.categoryEnum() == target.categoryEnum() }
            .filter { it.conditionEnum() == target.conditionEnum() }
            .filter { it.size.trim().equals(target.size.trim(), ignoreCase = true) }
            .map { it.priceEgp }
            .filter { it > 0L }
            .sorted()
            .toList()

        if (target.priceEgp <= 0L || prices.size < MIN_COMPARABLES) {
            return PriceBenchmark(prices.size, median(prices), percentile(prices, .25),
                percentile(prices, .75), 0, PriceAssessment.INSUFFICIENT_DATA)
        }

        val median = median(prices)
        val difference = (((target.priceEgp - median).toDouble() / median) * 100.0).roundToInt()
        val assessment = when {
            difference <= -30 -> PriceAssessment.MUCH_BELOW_MARKET
            difference <= -10 -> PriceAssessment.BELOW_MARKET
            difference < 10 -> PriceAssessment.IN_MARKET_RANGE
            difference < 30 -> PriceAssessment.ABOVE_MARKET
            else -> PriceAssessment.MUCH_ABOVE_MARKET
        }
        return PriceBenchmark(prices.size, median, percentile(prices, .25),
            percentile(prices, .75), difference, assessment)
    }

    private fun median(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val middle = values.size / 2
        return if (values.size % 2 == 1) values[middle]
        else values[middle - 1] / 2L + values[middle] / 2L +
            (values[middle - 1] % 2L + values[middle] % 2L) / 2L
    }

    private fun percentile(values: List<Long>, fraction: Double): Long {
        if (values.isEmpty()) return 0L
        val index = ((values.size - 1) * fraction).roundToInt().coerceIn(values.indices)
        return values[index]
    }
}
