package com.example.domain

import com.example.data.model.CredentialEntity
import com.example.data.model.GateDecisionStatus
import com.example.data.model.GateDirection
import com.example.data.model.JourneyEntity
import com.example.data.model.OpenPaymentOutcome
import com.example.data.model.PaymentType
import com.example.data.model.RejectReason
import com.example.data.model.Station

/**
 * Pure deterministic decision result for a single gate tap event.
 * Evaluated before writing to Room so every gate rule is 100% unit-testable.
 */
data class GateDecision(
    val status: GateDecisionStatus,
    val direction: GateDirection,
    val station: Station,
    val credential: CredentialEntity?,
    val headline: String,
    val reason: String,
    val rejectReason: RejectReason? = null,
    val fareBreakdown: FareCalculator.FareBreakdown? = null,
    val updatedBalanceSen: Int? = null,
    val updatedUnpaidSen: Int? = null,
    val postExitDeclined: Boolean = false,
    val offerStoredValueFallback: Boolean = false,
    val transactionId: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val isOpen: Boolean get() = status == GateDecisionStatus.OPEN
}

object GateDecisionEngine {

    fun evaluate(
        station: Station,
        direction: GateDirection,
        credential: CredentialEntity?,
        activeJourney: JourneyEntity?,
        openPaymentOutcome: OpenPaymentOutcome = OpenPaymentOutcome.APPROVE,
        nowMillis: Long = System.currentTimeMillis()
    ): GateDecision {
        if (credential == null) {
            return GateDecision(
                status = GateDecisionStatus.CLOSED,
                direction = direction,
                station = station,
                credential = null,
                headline = "CLOSED",
                reason = RejectReason.CREDENTIAL_NOT_FOUND.detail,
                rejectReason = RejectReason.CREDENTIAL_NOT_FOUND,
                timestampMillis = nowMillis
            )
        }

        return when (direction) {
            GateDirection.ENTRY -> evaluateEntry(station, credential, activeJourney, nowMillis)
            GateDirection.EXIT -> evaluateExit(station, credential, activeJourney, openPaymentOutcome, nowMillis)
        }
    }

    private fun evaluateEntry(
        station: Station,
        credential: CredentialEntity,
        activeJourney: JourneyEntity?,
        nowMillis: Long
    ): GateDecision {
        // 1. Double tap-in check applies to both payment modes
        if (activeJourney != null) {
            return GateDecision(
                status = GateDecisionStatus.CLOSED,
                direction = GateDirection.ENTRY,
                station = station,
                credential = credential,
                headline = "CLOSED",
                reason = "Double tap-in: already entered at ${activeJourney.entryStationCode} ${activeJourney.entryStationName}",
                rejectReason = RejectReason.DOUBLE_TAP_IN,
                offerStoredValueFallback = false,
                timestampMillis = nowMillis
            )
        }

        return when (credential.type) {
            PaymentType.STORED_VALUE -> {
                if (credential.balanceSen < FareCalculator.MIN_ENTRY_BALANCE_SEN) {
                    GateDecision(
                        status = GateDecisionStatus.CLOSED,
                        direction = GateDirection.ENTRY,
                        station = station,
                        credential = credential,
                        headline = "CLOSED",
                        reason = "Insufficient balance (${FareCalculator.formatRm(credential.balanceSen)}). Minimum RM5.00 required at entry.",
                        rejectReason = RejectReason.INSUFFICIENT_BALANCE_ENTRY,
                        updatedBalanceSen = credential.balanceSen,
                        timestampMillis = nowMillis
                    )
                } else {
                    GateDecision(
                        status = GateDecisionStatus.OPEN,
                        direction = GateDirection.ENTRY,
                        station = station,
                        credential = credential,
                        headline = "OPEN",
                        reason = "Stored value entry approved. Balance ${FareCalculator.formatRm(credential.balanceSen)} (min RM5.00 met).",
                        updatedBalanceSen = credential.balanceSen,
                        timestampMillis = nowMillis
                    )
                }
            }

            PaymentType.OPEN_PAYMENT -> {
                if (credential.isBlocked || credential.unpaidBalanceSen > 0) {
                    GateDecision(
                        status = GateDecisionStatus.CLOSED,
                        direction = GateDirection.ENTRY,
                        station = station,
                        credential = credential,
                        headline = "CLOSED",
                        reason = "Account blocked: unpaid ${FareCalculator.formatRm(credential.unpaidBalanceSen)}. Settle account or use a Stored Value card.",
                        rejectReason = RejectReason.ACCOUNT_BLOCKED_UNPAID,
                        updatedUnpaidSen = credential.unpaidBalanceSen,
                        offerStoredValueFallback = true,
                        timestampMillis = nowMillis
                    )
                } else {
                    GateDecision(
                        status = GateDecisionStatus.OPEN,
                        direction = GateDirection.ENTRY,
                        station = station,
                        credential = credential,
                        headline = "OPEN",
                        reason = "Open-payment entry recorded. Mock account will be charged after exit.",
                        updatedUnpaidSen = credential.unpaidBalanceSen,
                        timestampMillis = nowMillis
                    )
                }
            }
        }
    }

    private fun evaluateExit(
        station: Station,
        credential: CredentialEntity,
        activeJourney: JourneyEntity?,
        openPaymentOutcome: OpenPaymentOutcome,
        nowMillis: Long
    ): GateDecision {
        // 1. Exit without entry check applies to both payment modes
        if (activeJourney == null) {
            return GateDecision(
                status = GateDecisionStatus.CLOSED,
                direction = GateDirection.EXIT,
                station = station,
                credential = credential,
                headline = "CLOSED",
                reason = "Exit without entry: no active tap-in recorded for ${credential.label}.",
                rejectReason = RejectReason.EXIT_WITHOUT_ENTRY,
                timestampMillis = nowMillis
            )
        }

        val breakdown = FareCalculator.calculateByIndices(activeJourney.entryIndex, station.index)
        val fareText = FareCalculator.formatRm(breakdown.finalFareSen)
        val capText = if (breakdown.capApplied) " (capped)" else ""

        return when (credential.type) {
            PaymentType.STORED_VALUE -> {
                if (credential.balanceSen < breakdown.finalFareSen) {
                    GateDecision(
                        status = GateDecisionStatus.CLOSED,
                        direction = GateDirection.EXIT,
                        station = station,
                        credential = credential,
                        headline = "CLOSED",
                        reason = "Insufficient balance at exit: fare $fareText$capText exceeds ${FareCalculator.formatRm(credential.balanceSen)}. Top up to exit.",
                        rejectReason = RejectReason.INSUFFICIENT_BALANCE_EXIT,
                        fareBreakdown = breakdown,
                        updatedBalanceSen = credential.balanceSen,
                        timestampMillis = nowMillis
                    )
                } else {
                    val newBalance = credential.balanceSen - breakdown.finalFareSen
                    GateDecision(
                        status = GateDecisionStatus.OPEN,
                        direction = GateDirection.EXIT,
                        station = station,
                        credential = credential,
                        headline = "OPEN",
                        reason = "Deducted $fareText$capText for ${breakdown.stationsTravelled} stop(s). Remaining: ${FareCalculator.formatRm(newBalance)}.",
                        fareBreakdown = breakdown,
                        updatedBalanceSen = newBalance,
                        timestampMillis = nowMillis
                    )
                }
            }

            PaymentType.OPEN_PAYMENT -> {
                if (openPaymentOutcome == OpenPaymentOutcome.APPROVE) {
                    GateDecision(
                        status = GateDecisionStatus.OPEN,
                        direction = GateDirection.EXIT,
                        station = station,
                        credential = credential,
                        headline = "OPEN",
                        reason = "Exit allowed. Post-exit mock account charge $fareText$capText APPROVED.",
                        fareBreakdown = breakdown,
                        updatedUnpaidSen = credential.unpaidBalanceSen,
                        postExitDeclined = false,
                        timestampMillis = nowMillis
                    )
                } else {
                    val newUnpaid = credential.unpaidBalanceSen + breakdown.finalFareSen
                    GateDecision(
                        status = GateDecisionStatus.OPEN,
                        direction = GateDirection.EXIT,
                        station = station,
                        credential = credential,
                        headline = "OPEN",
                        reason = "Exit allowed, but post-exit charge $fareText$capText DECLINED. Account blocked until ${FareCalculator.formatRm(newUnpaid)} is settled.",
                        rejectReason = RejectReason.OPEN_PAYMENT_DECLINED,
                        fareBreakdown = breakdown,
                        updatedUnpaidSen = newUnpaid,
                        postExitDeclined = true,
                        offerStoredValueFallback = true,
                        timestampMillis = nowMillis
                    )
                }
            }
        }
    }
}
