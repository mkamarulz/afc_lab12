package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AfcDatabase
import com.example.data.local.StationRepository
import com.example.data.model.CredentialEntity
import com.example.data.model.GateDecisionStatus
import com.example.data.model.GateDirection
import com.example.data.model.JourneyEntity
import com.example.data.model.JourneyStatus
import com.example.data.model.OpenPaymentOutcome
import com.example.data.model.PaymentType
import com.example.data.model.RejectReason
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionKind
import com.example.domain.AfcRepository
import com.example.domain.FareCalculator
import com.example.domain.GateDecisionEngine
import com.example.domain.InMemoryMockCentralServer
import com.example.domain.ServerIngestResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AfcCoreTests {

    private lateinit var context: Context
    private lateinit var db: AfcDatabase
    private lateinit var stationRepo: StationRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AfcDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        stationRepo = StationRepository.loadFromAssets(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- 1. Station Data Tests ---

    @Test
    fun stationAsset_hasExactly36UniqueOperatingStationsInExactOrder() {
        val stations = stationRepo.stations
        assertEquals(36, stations.size)
        assertEquals(36, stations.map { it.code }.toSet().size)

        // Forbidden gap codes must never be present
        for (forbidden in listOf("PY02", "PY25", "PY26", "PY30", "PY35")) {
            assertFalse("Forbidden gap code $forbidden present", stations.any { it.code == forbidden })
        }

        val expectedOrder = listOf(
            "PY01" to "Kwasa Damansara",
            "PY03" to "Kampung Selamat",
            "PY04" to "Sungai Buloh",
            "PY05" to "Damansara Damai",
            "PY06" to "Sri Damansara Barat",
            "PY07" to "Sri Damansara Sentral",
            "PY08" to "Sri Damansara Timur",
            "PY09" to "Metro Prima",
            "PY10" to "Kepong Baru",
            "PY11" to "Jinjang",
            "PY12" to "Sri Delima",
            "PY13" to "Kampung Batu",
            "PY14" to "Kentonmen",
            "PY15" to "Jalan Ipoh",
            "PY16" to "Sentul Barat",
            "PY17" to "Titiwangsa",
            "PY18" to "Hospital Kuala Lumpur",
            "PY19" to "Raja Uda",
            "PY20" to "Ampang Park",
            "PY21" to "Persiaran KLCC",
            "PY22" to "Conlay",
            "PY23" to "Tun Razak Exchange",
            "PY24" to "Chan Sow Lin",
            "PY27" to "Kuchai",
            "PY28" to "Taman Naga Emas",
            "PY29" to "Sungai Besi",
            "PY31" to "Serdang Raya Utara",
            "PY32" to "Serdang Raya Selatan",
            "PY33" to "Serdang Jaya",
            "PY34" to "UPM",
            "PY36" to "Taman Equine",
            "PY37" to "Putra Permai",
            "PY38" to "16 Sierra",
            "PY39" to "Cyberjaya Utara",
            "PY40" to "Cyberjaya City Centre",
            "PY41" to "Putrajaya Sentral"
        )
        assertEquals(expectedOrder, stations.map { it.code to it.name })
        stations.forEachIndexed { idx, station -> assertEquals(idx, station.index) }
    }

    // --- 2. Fare Calculator Tests (Integer Sen, List Position, RM6.00 Cap) ---

    @Test
    fun fareCalculator_computesIntegerSenAndCapsAtRm6() {
        // Same station: 0 stops -> RM1.20 (120 sen)
        assertEquals(120, FareCalculator.calculateFareSen(0, 0))
        // 1 stop (PY01 -> PY03 despite gap at PY02!): RM1.20 + RM0.15 = RM1.35 (135 sen)
        val py01 = stationRepo.findByCode("PY01")!!
        val py03 = stationRepo.findByCode("PY03")!!
        assertEquals(135, FareCalculator.calculateFareSen(py01.index, py03.index))
        // Reverse travel is identical
        assertEquals(135, FareCalculator.calculateFareSen(py03.index, py01.index))
        // 10 stops -> 120 + 150 = 270 sen (RM2.70)
        assertEquals(270, FareCalculator.calculateFareSen(5, 15))
        // 32 stops -> 120 + 480 = 600 sen (exact cap)
        assertEquals(600, FareCalculator.calculateFareSen(0, 32))
        // Full line (35 stops, PY01 index 0 -> PY41 index 35) -> uncapped 645 sen, capped 600 sen
        val fullLine = FareCalculator.calculateByIndices(0, 35)
        assertEquals(35, fullLine.stationsTravelled)
        assertEquals(645, fullLine.uncappedFareSen)
        assertEquals(600, fullLine.finalFareSen)
        assertTrue(fullLine.capApplied)
        // Formatting
        assertEquals("RM1.20", FareCalculator.formatRm(120))
        assertEquals("RM6.00", FareCalculator.formatRm(600))
        assertEquals("RM0.05", FareCalculator.formatRm(5))
    }

    // --- 3. Gate & Payment Engine Tests ---

    @Test
    fun gateEngine_storedValue_enforcesMinRm5EntryAndDeductsAtExit() {
        val py01 = stationRepo.findByCode("PY01")!!
        val py04 = stationRepo.findByCode("PY04")!! // index 2 (2 stops -> RM1.50)

        val lowCard = CredentialEntity(
            credentialId = "SVC-LOW",
            label = "Low Card",
            holderName = "Student",
            paymentType = PaymentType.STORED_VALUE.name,
            mockIssuer = "Mock SVC",
            balanceSen = 499 // RM4.99 < RM5.00
        )
        val entryRejected = GateDecisionEngine.evaluate(py01, GateDirection.ENTRY, lowCard, null)
        assertEquals(GateDecisionStatus.CLOSED, entryRejected.status)
        assertEquals(RejectReason.INSUFFICIENT_BALANCE_ENTRY, entryRejected.rejectReason)

        val okCard = lowCard.copy(balanceSen = 500) // exact RM5.00
        val entryOk = GateDecisionEngine.evaluate(py01, GateDirection.ENTRY, okCard, null)
        assertEquals(GateDecisionStatus.OPEN, entryOk.status)

        val activeJourney = JourneyEntity(
            journeyId = "JRN-1",
            credentialId = okCard.credentialId,
            credentialLabel = okCard.label,
            paymentType = okCard.paymentType,
            entryStationCode = py01.code,
            entryStationName = py01.name,
            entryIndex = py01.index,
            entryTimestampMillis = 1000L,
            status = JourneyStatus.IN_PROGRESS.name,
            dateKey = "2026-12-30"
        )
        val exitOk = GateDecisionEngine.evaluate(py04, GateDirection.EXIT, okCard, activeJourney)
        assertEquals(GateDecisionStatus.OPEN, exitOk.status)
        assertEquals(150, exitOk.fareBreakdown?.finalFareSen)
        assertEquals(350, exitOk.updatedBalanceSen)

        // Exiting far away (RM6.00 > RM5.00 balance) rejects exit due to insufficient balance
        val py41 = stationRepo.findByCode("PY41")!!
        val exitInsufficient = GateDecisionEngine.evaluate(py41, GateDirection.EXIT, okCard, activeJourney)
        assertEquals(GateDecisionStatus.CLOSED, exitInsufficient.status)
        assertEquals(RejectReason.INSUFFICIENT_BALANCE_EXIT, exitInsufficient.rejectReason)
    }

    @Test
    fun gateEngine_rejectsDoubleTapInAndExitWithoutEntry() {
        val py01 = stationRepo.findByCode("PY01")!!
        val py03 = stationRepo.findByCode("PY03")!!
        val card = CredentialEntity("SVC-1", "Card", "A", PaymentType.STORED_VALUE.name, "Mock", balanceSen = 1000)
        val activeJourney = JourneyEntity(
            journeyId = "JRN-X",
            credentialId = card.credentialId,
            credentialLabel = card.label,
            paymentType = card.paymentType,
            entryStationCode = py01.code,
            entryStationName = py01.name,
            entryIndex = py01.index,
            entryTimestampMillis = 1000L,
            status = JourneyStatus.IN_PROGRESS.name,
            dateKey = "2026-12-30"
        )

        val doubleTap = GateDecisionEngine.evaluate(py03, GateDirection.ENTRY, card, activeJourney)
        assertEquals(GateDecisionStatus.CLOSED, doubleTap.status)
        assertEquals(RejectReason.DOUBLE_TAP_IN, doubleTap.rejectReason)

        val exitWithoutEntry = GateDecisionEngine.evaluate(py03, GateDirection.EXIT, card, null)
        assertEquals(GateDecisionStatus.CLOSED, exitWithoutEntry.status)
        assertEquals(RejectReason.EXIT_WITHOUT_ENTRY, exitWithoutEntry.rejectReason)
    }

    @Test
    fun gateEngine_openPaymentDeclineBlocksTokenAndOffersStoredValueFallback() {
        val py01 = stationRepo.findByCode("PY01")!!
        val py23 = stationRepo.findByCode("PY23")!!
        val token = CredentialEntity(
            credentialId = "TOK-1",
            label = "Open Token",
            holderName = "B",
            paymentType = PaymentType.OPEN_PAYMENT.name,
            mockIssuer = "Mock ABT",
            balanceSen = 0,
            unpaidBalanceSen = 0,
            isBlocked = false
        )
        val journey = JourneyEntity(
            journeyId = "JRN-ABT",
            credentialId = token.credentialId,
            credentialLabel = token.label,
            paymentType = token.paymentType,
            entryStationCode = py01.code,
            entryStationName = py01.name,
            entryIndex = py01.index,
            entryTimestampMillis = 1000L,
            status = JourneyStatus.IN_PROGRESS.name,
            dateKey = "2026-12-30"
        )

        val declinedExit = GateDecisionEngine.evaluate(
            station = py23,
            direction = GateDirection.EXIT,
            credential = token,
            activeJourney = journey,
            openPaymentOutcome = OpenPaymentOutcome.DECLINE
        )
        assertEquals(GateDecisionStatus.OPEN, declinedExit.status)
        assertTrue(declinedExit.postExitDeclined)
        assertTrue(declinedExit.offerStoredValueFallback)
        assertEquals(RejectReason.OPEN_PAYMENT_DECLINED, declinedExit.rejectReason)

        val blockedToken = token.copy(isBlocked = true, unpaidBalanceSen = declinedExit.updatedUnpaidSen ?: 0)
        val blockedEntry = GateDecisionEngine.evaluate(py01, GateDirection.ENTRY, blockedToken, null)
        assertEquals(GateDecisionStatus.CLOSED, blockedEntry.status)
        assertEquals(RejectReason.ACCOUNT_BLOCKED_UNPAID, blockedEntry.rejectReason)
        assertTrue(blockedEntry.offerStoredValueFallback)
    }

    // --- 4. Duplicate Handling & End-to-End Repository Flow ---

    @Test
    fun mockCentralServer_ignoresDuplicateTransactionIds() = runTest {
        val server = InMemoryMockCentralServer()
        val tx = TransactionEntity(
            transactionId = "EXT-DUP001",
            journeyId = "JRN-1",
            credentialId = "SVC-1",
            credentialLabel = "Wallet",
            paymentType = PaymentType.STORED_VALUE.name,
            kind = TransactionKind.EXIT_FARE.name,
            stationCode = "PY23",
            stationName = "Tun Razak Exchange",
            amountSen = 270,
            approved = true,
            note = "Fare RM2.70",
            syncStatus = SyncStatus.PENDING.name,
            createdAtMillis = 1000L,
            dateKey = "2026-12-30"
        )
        assertEquals(ServerIngestResult.ACCEPTED, server.ingest(tx, 2000L))
        assertEquals(ServerIngestResult.DUPLICATE_IGNORED, server.ingest(tx, 3000L))
        assertEquals(1, server.receivedCount)
        assertEquals(270, server.totalApprovedRevenueSen)
    }

    @Test
    fun repositoryEndToEnd_registerEnterExitSyncAndReplayDuplicate() = runTest {
        val repo = AfcRepository(db.afcDao(), stationRepo)
        val py01 = stationRepo.findByCode("PY01")!!
        val py04 = stationRepo.findByCode("PY04")!! // 2 stops -> RM1.50

        val card = repo.registerCredential("Test SVC", "Alice", PaymentType.STORED_VALUE, "Mock Wallet", 1000)
        val entry = repo.processGateTap(py01, GateDirection.ENTRY, card.credentialId)
        assertTrue(entry.isOpen)

        val exit = repo.processGateTap(py04, GateDirection.EXIT, card.credentialId)
        assertTrue(exit.isOpen)
        assertEquals(150, exit.fareBreakdown?.finalFareSen)
        assertEquals(850, exit.updatedBalanceSen)

        // First sync accepts both entry and exit transactions
        val firstSync = repo.syncPendingQueue()
        assertEquals(2, firstSync.attempted)
        assertEquals(2, firstSync.accepted)
        assertEquals(0, firstSync.duplicatesIgnored)

        // Replaying latest synced transaction ignores duplicate safely
        val replay = repo.replayLatestSyncedTransaction()
        assertEquals(1, replay.attempted)
        assertEquals(0, replay.accepted)
        assertEquals(1, replay.duplicatesIgnored)

        // Ledger still has exactly 2 rows (no duplicate revenue)
        val ledger = repo.serverLedgerFlow.first()
        assertEquals(2, ledger.size)
        assertEquals(150, ledger.filter { it.kind == TransactionKind.EXIT_FARE.name }.sumOf { it.amountSen })
    }

    @Test
    fun repositoryOpenPaymentDeclineBlocksUntilSettledAndAuditsRejections() = runTest {
        val repo = AfcRepository(db.afcDao(), stationRepo)
        val py01 = stationRepo.findByCode("PY01")!!
        val py03 = stationRepo.findByCode("PY03")!! // 1 stop -> RM1.35

        val token = repo.registerCredential("Test Token", "Bob", PaymentType.OPEN_PAYMENT, "Mock Bank", 0)
        assertTrue(repo.processGateTap(py01, GateDirection.ENTRY, token.credentialId).isOpen)

        val declinedExit = repo.processGateTap(
            py03, GateDirection.EXIT, token.credentialId, OpenPaymentOutcome.DECLINE
        )
        assertTrue(declinedExit.isOpen)
        assertTrue(declinedExit.postExitDeclined)

        // Subsequent entry is blocked
        val blockedEntry = repo.processGateTap(py01, GateDirection.ENTRY, token.credentialId)
        assertFalse(blockedEntry.isOpen)
        assertEquals(RejectReason.ACCOUNT_BLOCKED_UNPAID, blockedEntry.rejectReason)
        assertTrue(blockedEntry.offerStoredValueFallback)

        // Audit log contains decline + blocked entry
        val logs = repo.auditLogsFlow.first()
        assertEquals(2, logs.size)

        // Settle debt -> unblocks future entry
        val settled = repo.settleUnpaidAccount(token.credentialId)!!
        assertFalse(settled.isBlocked)
        assertEquals(0, settled.unpaidBalanceSen)
        assertTrue(repo.processGateTap(py01, GateDirection.ENTRY, token.credentialId).isOpen)
    }
}
