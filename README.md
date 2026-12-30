# PY AFC Capstone

A native Android (Kotlin, Jetpack Compose, Material 3, Room) teaching demo of an integrated **Automatic Fare Collection (AFC)** system with **open payment** for the 36 operating stations of the MRT Putrajaya Line.

> **Disclaimer:** **Demo fare, not official.** All cards, account tokens, balances, and central server records are **mock data only**. Never enter real bank card numbers. No official transit logos are used.

---

## Key Features

- **36 Exact Operating Stations (`app/src/main/assets/stations.json`):** `PY01` Kwasa Damansara through `PY41` Putrajaya Sentral in exact order. Intentionally excludes gap codes **`PY02`, `PY25`, `PY26`, `PY30`, and `PY35`**.
- **Integer-Sen Demo Fare Engine (`FareCalculator`):** `RM1.20` (`120` sen) + `RM0.15` (`15` sen) per station travelled (computed by **list position**, not station code number), capped at **`RM6.00`** (`600` sen).
- **Three Roles:**
  1. **Passenger:** Register mock stored-value cards (`SVC-...`) or mock open-payment tokens (`TOK-...`), top up stored value, settle unpaid open-payment accounts, estimate demo fares between any two stations, and review journey history.
  2. **Gate:** Pick any of the 36 stations and **Entry / Exit**, select a card or token on screen, and view unmistakable **OPEN / CLOSED** gate decisions with reasons, fare breakdowns, unique transaction IDs, post-exit **Approve / Decline** simulation for open payment, and **Stored Value fallback** when an account is blocked.
  3. **Operator:** View entries, exits, revenue, rejected taps, and unpaid accounts across all 36 stations with **date** and **station** filters, an **audit log of rejections**, an **offline transaction queue**, and a **mock central server** that deduplicates by transaction ID.
- **NFC-Ready Reader Abstraction (`CardReaderSource`):** Card selection flows through `ManualScreenCardReader : CardReaderSource`. To add physical NFC later, implement `CardReaderSource` with Android `NfcAdapter` / `IsoDep` (or HCE) and emit `CardTapEvent(credentialId, TapSource.NFC_ISO_DEP)` without changing gate or fare logic.
- **Local Persistence (Room):** Stores credentials, journeys, queued transactions, rejection audit logs, and the mock central server's deduplicated ledger (`server_ledger` keyed by `transactionId`).

---

## End-to-End Test Walkthrough (Register → Enter → Exit → Synchronise → Report)

Follow these steps inside the app to verify the full AFC lifecycle:

1. **Register**
   - Open the **Passenger** tab and tap **Register**.
   - Create a **Stored Value** card (e.g., `Student Wallet`, starting balance `RM10.00`).
   - Optionally register an **Open Payment** token (e.g., `Demo Token B` — generates an opaque `TOK-...` ID with no card number).
2. **Enter**
   - Switch to the **Gate** tab.
   - Select station **`PY01 · Kwasa Damansara`** and direction **`ENTRY`**.
   - Choose your newly registered card and press **TAP ENTRY**.
   - Verify the gate panel turns green **OPEN** with a unique `ENT-...` transaction ID.
   - *(Edge-case check)* Tap **ENTRY** a second time with the same card → gate shows red **CLOSED (Double tap-in)**.
3. **Exit**
   - Switch direction to **`EXIT`** and pick **`PY04 · Sungai Buloh`** (2 stops by list position: `PY01 → PY03 → PY04`).
   - Tap the same card.
   - Verify gate shows **OPEN**, deducts **`RM1.50`** (`120 + 2 × 15 = 150` sen), updates balance to **`RM8.50`**, and generates an `EXT-...` transaction ID.
   - *(Open-payment decline check)* Enter with your **Open Token**, exit with **Simulate Decline** selected → account is marked **BLOCKED (Unpaid)**, logged in the Audit Log, and the next entry shows **CLOSED** with a **Use SVC** fallback option.
4. **Synchronise**
   - Switch to the **Operator** tab. Note the badge showing queued offline transactions.
   - Tap **Synchronise**. Verify **Queued** drops to `0`, **Synced** increases, and **Server** revenue matches the fare collected.
   - Tap **Test Dup** to replay the latest synced transaction ID → verify **Dupes** increments by `1` and **Server** revenue does **not** double-count.
5. **Report**
   - In the **Operator** tab, inspect the **Stations (36)** breakdown, filter by **date** or pick a specific station (e.g., `PY04`), and review the **Audit** tab for rejected/declined taps and the **Queue** tab for transaction IDs and sync states.

---

## Running Unit Tests

Run all local JVM / Robolectric unit tests (station data integrity, integer-sen fare calculator, gate & payment rules, open-payment decline/block/fallback, duplicate idempotency, and end-to-end repository flow):

```bash
./gradlew :app:testDebugUnitTest
```
