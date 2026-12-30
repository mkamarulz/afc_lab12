package com.example.domain

import kotlin.math.abs

/**
 * Pure integer-sen fare calculator for the MRT Putrajaya Line teaching demo.
 * Demo fare (not official): RM1.20 base + RM0.15 per station travelled, capped at RM6.00.
 * Station distance is computed from list positions (0..35), NOT station code numbers,
 * because the operating station list intentionally skips PY02, PY25, PY26, PY30, and PY35.
 */
object FareCalculator {
    const val BASE_FARE_SEN = 120          // RM1.20
    const val PER_STATION_SEN = 15         // RM0.15
    const val MAX_FARE_SEN = 600           // RM6.00
    const val MIN_ENTRY_BALANCE_SEN = 500  // RM5.00 required for Stored Value entry
    const val DISCLAIMER = "demo fare, not official"

    data class FareBreakdown(
        val entryIndex: Int,
        val exitIndex: Int,
        val stationsTravelled: Int,
        val uncappedFareSen: Int,
        val finalFareSen: Int,
        val capApplied: Boolean
    )

    fun calculateByIndices(entryIndex: Int, exitIndex: Int): FareBreakdown {
        require(entryIndex >= 0 && exitIndex >= 0) { "Station indices must be non-negative" }
        val travelled = abs(exitIndex - entryIndex)
        val uncapped = BASE_FARE_SEN + (travelled * PER_STATION_SEN)
        val capped = uncapped.coerceAtMost(MAX_FARE_SEN)
        return FareBreakdown(
            entryIndex = entryIndex,
            exitIndex = exitIndex,
            stationsTravelled = travelled,
            uncappedFareSen = uncapped,
            finalFareSen = capped,
            capApplied = uncapped > MAX_FARE_SEN
        )
    }

    fun calculateFareSen(entryIndex: Int, exitIndex: Int): Int {
        return calculateByIndices(entryIndex, exitIndex).finalFareSen
    }

    /** Formats integer sen into ringgit string without floating-point rounding drift. */
    fun formatRm(sen: Int): String {
        val negative = sen < 0
        val absolute = abs(sen)
        val ringgit = absolute / 100
        val remainder = absolute % 100
        val prefix = if (negative) "-RM" else "RM"
        return "$prefix$ringgit.${remainder.toString().padStart(2, '0')}"
    }
}
