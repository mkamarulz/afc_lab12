package com.example.data.model

enum class PaymentType(val label: String, val shortLabel: String) {
    STORED_VALUE("Stored Value", "SVC"),
    OPEN_PAYMENT("Open Payment", "ABT")
}

enum class GateDirection(val label: String) {
    ENTRY("Entry"),
    EXIT("Exit")
}

enum class GateDecisionStatus {
    OPEN,
    CLOSED
}

enum class RejectReason(val label: String, val detail: String) {
    DOUBLE_TAP_IN("Double tap-in", "Credential already has an active open journey"),
    EXIT_WITHOUT_ENTRY("Exit without entry", "No active entry found for this credential"),
    INSUFFICIENT_BALANCE_ENTRY("Insufficient balance", "Stored value requires at least RM5.00 at entry"),
    INSUFFICIENT_BALANCE_EXIT("Insufficient balance", "Stored value balance is lower than exit fare"),
    ACCOUNT_BLOCKED_UNPAID("Account unpaid & blocked", "Open-payment token is blocked until unpaid fare is settled"),
    OPEN_PAYMENT_DECLINED("Post-exit charge declined", "Mock account declined post-exit fare; token blocked until settled"),
    CREDENTIAL_NOT_FOUND("Unrecognised credential", "Card or token is not registered in this demo")
}

enum class JourneyStatus(val label: String) {
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    UNPAID("Unpaid")
}

enum class SyncStatus(val label: String) {
    PENDING("Queued"),
    SYNCED("Synced"),
    DUPLICATE_IGNORED("Duplicate ignored")
}

enum class OpenPaymentOutcome(val label: String) {
    APPROVE("Approve"),
    DECLINE("Decline")
}

enum class TransactionKind(val label: String) {
    ENTRY("Entry"),
    EXIT_FARE("Exit Fare"),
    TOP_UP("Top-Up"),
    DEBT_SETTLEMENT("Settlement"),
    OPEN_PAYMENT_DECLINE("Charge Declined")
}
