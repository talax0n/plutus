# Plutus Money Tracker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A sideloaded Android app that logs BCA transactions automatically from notifications, accepts quick manual entries, and shows spending for each period against budgets.

**Architecture:** One `:app` module. Pure Kotlin domain code in `domain/` (parser, periods, dedup decision, backup codec) with JVM unit tests. Room handles persistence in `data/`. A `NotificationListenerService` in `capture/` sends parsed results through one `Ingestor`. The Compose UI in `ui/` reads Room Flows through a single `AppGraph` (manual wiring).

**Tech Stack:** Kotlin 2.2.0, AGP 8.11.1, Gradle 8.14.3, Compose BOM 2025.06.01 + Material 3, Navigation Compose 2.9.0, Room 2.7.2 + KSP 2.2.0-2.0.2, org.json (platform) for backups, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-09-plutus-money-tracker-design.md`

## Global Constraints

- Amounts are a `Long` of whole rupiah, never floating point.
- `minSdk 26`, `compileSdk 36`, `targetSdk 36`, applicationId `com.plutus.money`.
- No `INTERNET` permission. `android:allowBackup="false"`.
- Signed with one fixed keystore, `keystore/plutus.jks`, for both debug and release.
- Never drop a BCA notification that looks financial. If it doesn't parse, it becomes `NEEDS_REVIEW`.
- A myBCA and BCA mobile pair with the same amount and direction within 3 minutes is one transaction.
- Two same-app captures with the same amount within 3 minutes are both kept, and the second is flagged as a possible duplicate.
- Spending is every OUT transaction except those in the "Own accounts" category.
- Week runs ISO Monday through Sunday, in the phone's time zone.

## Review Focus

1. **The BCA package name differs from the guess.** The listener accepts any package starting with `com.bca` and parses by text, not package. Test: `ingest_acceptsUnknownBcaPackage`.
2. **Amount format variants** (`IDR 1,250,000.00`, `IDR 500.00`, `Rp`, no decimals). Test: `parse_amountVariants`.
3. **A notification is reposted with an identical key and text.** It's ignored, not double counted. Test: `decide_repostIgnored`.
4. **The pair arrives out of order** (BCA mobile before myBCA). Still one transaction. Test: `decide_pairEitherOrder`.
5. **Import of a file from a newer schema or a corrupt file.** It's rejected with a message and existing data is untouched. Test: `decode_rejectsFutureVersion`, `decode_rejectsGarbage`.

---

### Task 1: Project scaffold that builds and installs

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/plutus/money/MainActivity.kt`, `keystore/plutus.jks`, `.gitignore`, `local.properties` (ignored, `sdk.dir=/Users/theo/Library/Android/sdk`)

- [ ] Generate the wrapper (download Gradle 8.14.3 into scratchpad, run `gradle wrapper --gradle-version 8.14.3`).
- [ ] Create the keystore with `keytool -genkeypair -keystore keystore/plutus.jks -alias plutus -storepass REDACTED -keypass REDACTED -keyalg RSA -validity 36500 -dname CN=Plutus`. It's committed on purpose, since this is a personal sideload.
- [ ] `MainActivity` shows the text "Plutus".
- [ ] Verify with `./gradlew :app:assembleDebug testDebugUnitTest`. Expect BUILD SUCCESSFUL.
- [ ] If a device is connected, run `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Expect Success.
- [ ] Commit `chore: scaffold android project`.

### Task 2: Notification parser

**Files:** Create `domain/Parser.kt`. Test `app/src/test/.../ParserTest.kt`.

**Produces:**
```kotlin
enum class Direction { IN, OUT }
sealed interface ParseResult {
  data class Txn(val direction: Direction, val amount: Long, val bankCategory: String?) : ParseResult
  data object NotTransaction : ParseResult
  data object Unrecognized : ParseResult
}
fun parseBca(title: String?, text: String?): ParseResult
fun parseAmount(s: String): Long?   // "38,000.00" -> 38000
```
Rules. A text containing `Financial Diary`, `IDR`, or `Rp` is a financial candidate. A candidate that no pattern matches returns `Unrecognized`. Anything else returns `NotTransaction`. OUT patterns are `You spent IDR (amt) at (cat).` and `Pengeluaran sebesar IDR (amt) di kategori (cat).` IN patterns are guesses: `You received IDR (amt) (from|at) (cat).` and `Pemasukan sebesar IDR (amt) di kategori (cat).`

- [ ] Tests (assert exact values):
  - `parse_myBcaSpent`: `parseBca("Financial Diary","You spent IDR 38,000.00 at Account Transfer.") == Txn(OUT,38000,"Account Transfer")`
  - `parse_bcaMobileSpent`: `parseBca("BCA mobile","Financial Diary: Pengeluaran sebesar IDR 26,000.00 di kategori Makanan.") == Txn(OUT,26000,"Makanan")`
  - also `Food & Beverage` with 26000 and `Transfer Rekening` with 38000
  - `parse_incomingGuess`: `"Financial Diary: Pemasukan sebesar IDR 1,500,000.00 di kategori Gaji."` gives `Txn(IN,1500000,"Gaji")`
  - `parse_amountVariants`: `parseAmount("1,250,000.00")==1250000`, `"500.00"==500`, `"1.250.000"==1250000`, `"abc"==null`
  - `parse_unknownFinancial`: `"Financial Diary: something new IDR 5,000.00"` gives `Unrecognized`
  - `parse_promo`: `("BCA","Login berhasil")` gives `NotTransaction`
- [ ] Run and see the tests fail. Implement. Run and see them pass. Commit `feat: BCA notification parser`.

### Task 3: Periods and budget math

**Files:** `domain/Periods.kt`, test `PeriodsTest.kt`.

**Produces:**
```kotlin
enum class Period { DAILY, WEEKLY, MONTHLY }
fun periodRange(p: Period, now: ZonedDateTime): Pair<Instant, Instant> // [start, end)
fun dailyAllowance(monthlyLimit: Long, spentThisMonth: Long, today: LocalDate): Long // floor, min 0
```
- [ ] Tests:
  - On Wed 2026-12-09 in Asia/Jakarta, weekly runs from Mon 2026-12-07 00:00 to Mon 2026-12-14 00:00.
  - Monthly runs from 2026-12-01 to 2027-01-01.
  - `dailyAllowance(3_000_000, 690_000, 2026-12-09) == 99_000` (2,310,000 / 23 days, floored).
  - When spending is over budget the result is 0.
- [ ] Red, then green. Commit `feat: period ranges and daily allowance`.

### Task 4: Dedup and link decision

**Files:** `domain/Dedup.kt`, test `DedupTest.kt`.

**Produces:**
```kotlin
data class Capture(val pkg: String, val key: String, val text: String, val postedAt: Instant, val direction: Direction, val amount: Long)
data class PriorCapture(val pkg: String, val key: String, val text: String, val postedAt: Instant, val direction: Direction, val amount: Long, val transactionId: Long)
data class ManualCandidate(val transactionId: Long, val occurredAt: Instant, val amount: Long, val direction: Direction)
sealed interface Decision {
  data object Ignore : Decision
  data class LinkTo(val transactionId: Long) : Decision
  data class LinkManual(val transactionId: Long) : Decision
  data class Create(val possibleDuplicate: Boolean) : Decision
}
fun decide(c: Capture, priors: List<PriorCapture>, manuals: List<ManualCandidate>): Decision
```
Order. If any prior has the same pkg, key and text, return Ignore. A prior from a different pkg with the same direction and amount and `|Δt| ≤ 3min`, whose transaction isn't already linked from c's pkg, gives `LinkTo`. A manual with the same direction and amount and `|Δt| ≤ 2h` gives `LinkManual`. A same-pkg prior with the same amount within 3 minutes gives `Create(true)`. Otherwise `Create(false)`. The caller passes only priors and manuals whose transactions don't yet have a capture from c's pkg.
- [ ] Tests: `decide_repostIgnored`, `decide_pairEitherOrder` (myBCA→mobile and mobile→myBCA both give LinkTo), `decide_pairTooFar` (4 minutes gives Create(false)), `decide_sameAppTwice` (gives Create(true)), `decide_manualMatch`, `decide_manualTooOld` (3h gives Create(false)).
- [ ] Red, then green. Commit `feat: capture dedup decision`.

### Task 5: Room database, seeds, ingestor

**Files:** `data/Entities.kt`, `data/Daos.kt`, `data/PlutusDb.kt`, `data/Seed.kt`, `data/Ingestor.kt`, `AppGraph.kt`, `PlutusApp.kt`.

**Produces:** The entities follow the spec's data shape. `Transaction` also gets `possibleDuplicate: Boolean`. `CapturedNotification` has `status: LINKED|NEEDS_REVIEW|IGNORED`. Interfaces:
```kotlin
class Ingestor(db: PlutusDb) { suspend fun ingest(pkg: String, key: String, title: String?, text: String?, postedAt: Instant) }
fun normalizeBankCategory(s: String): String // lowercase, trim
object AppGraph { lateinit var db: PlutusDb; val ingestor: Ingestor }
```
`ingest` runs in one `withTransaction`. It parses, calls `decide`, and writes. `Unrecognized` gives a CapturedNotification with status NEEDS_REVIEW. `NotTransaction` writes nothing. For Create, the category comes from the BankCategoryRule, otherwise null. The seed adds the spec's categories and bilingual rules (Food & Beverage/Makanan → Food, Account Transfer/Transfer Rekening → Transfer out, Transportation/Transportasi → Transport, Shopping/Belanja → Shopping, Bills/Tagihan → Bills, Entertainment/Hiburan → Entertainment, Health/Kesehatan → Health) through a `RoomDatabase.Callback.onCreate`. `exportSchema = true` goes to `app/schemas`.
- [ ] Build passes. Commit `feat: room db, seeds, ingestor`.

### Task 6: Capture service

**Files:** `capture/BcaListener.kt`, manifest entry with `BIND_NOTIFICATION_LISTENER_SERVICE`, `capture/ListenerHealth.kt`.

- [ ] In `onNotificationPosted`, accept `pkg.startsWith("com.bca")`, plus `com.android.shell` in debug builds only (`BuildConfig.DEBUG`). Read `EXTRA_TITLE` and `EXTRA_TEXT` (falling back to `EXTRA_BIG_TEXT`) and call `ingestor.ingest` on a service-scoped coroutine.
- [ ] In `onListenerConnected`, store a timestamp in SharedPreferences `listener_last_connected`. `ListenerHealth.isGranted(ctx)` checks `NotificationManagerCompat.getEnabledListenerPackages`.
- [ ] Verify on the device. Grant access with `adb shell cmd notification allow_listener com.plutus.money/com.plutus.money.capture.BcaListener`, then `adb shell cmd notification post -S bigtext -t "Financial Diary" t1 "You spent IDR 12,000.00 at Food \& Beverage."`. Check that the transaction appears in the app or `run-as` DB. Post the same tag again (a repost) and check that the count doesn't change.
- [ ] Commit `feat: notification capture service`.

### Task 7: Backup codec and SAF

**Files:** `domain/Backup.kt` (pure, org.json), test `BackupTest.kt` (testImplementation `org.json:json:20240303`), and the wiring in the Settings screen (Task 9).

**Produces:**
```kotlin
data class BackupData(val categories: List<Category>, val budgets: List<Budget>, val rules: List<BankCategoryRule>, val transactions: List<Transaction>)
fun encodeBackup(d: BackupData, exportedAt: Instant): String // {"schemaVersion":1,...}
sealed interface DecodeResult { data class Ok(val data: BackupData): DecodeResult; data class Error(val message: String): DecodeResult }
fun decodeBackup(json: String): DecodeResult
suspend fun PlutusDb.replaceAll(d: BackupData)
```
- [ ] Tests: `roundTrip` (encode then decode equals the original), `decode_rejectsFutureVersion` (schemaVersion 2 gives an Error containing "newer"), `decode_rejectsGarbage` ("hello" gives an Error).
- [ ] Red, then green. Commit `feat: backup codec`.

### Task 8: Mobbin research, theme, and Home

- [ ] Search Mobbin screens for a finance dashboard with budget progress, quick-add amount entry, and a transaction list. Note the patterns adopted in `docs/ui-references.md`, with links.
- [ ] `ui/theme/*`: a Material 3 light/dark theme with dynamic color off, one brand color, and tabular figures for amounts.
- [ ] `ui/Format.kt`: `formatRupiah(38000) == "Rp38.000"`, unit-tested.
- [ ] `ui/home/HomeScreen.kt` contains: a hero card with "Left today" (daily allowance) and spent today, period rows (today, week, month) with budget bars, an In vs Out row for the month, the recent 10 transactions, banners for the needs-review count and for access missing or a stale listener, and a FAB to add.
- [ ] Commit `feat: theme and home screen`.

### Task 9: Remaining screens and navigation

`ui/add/AddScreen.kt`: amount keypad, In/Out toggle, category chips, note, save. Also used to edit, with delete. `ui/transactions/TransactionsScreen.kt` groups the list by day and filters by period and category. `ui/budgets/BudgetsScreen.kt` sets the monthly overall budget (required), optional daily and weekly budgets, and per-category monthly limits. `ui/categories/CategoriesScreen.kt`. `ui/review/ReviewScreen.kt` shows NEEDS_REVIEW raw text and possible duplicates, with actions to dismiss, convert to a transaction, or delete the duplicate. Changing the category of a captured transaction upserts a BankCategoryRule. `ui/settings/SettingsScreen.kt` has export/import (SAF, with a confirm dialog showing counts before replacing) and notification access. `ui/onboarding/OnboardingScreen.kt` covers notification access, Xiaomi autostart and battery (intent to `miui.intent.action.OP_AUTO_START`, falling back to app details settings), and the monthly budget. It shows until a monthly budget exists. Navigation lives in `ui/PlutusNav.kt` with a bottom bar (Home, Transactions, Budgets, Settings).
- [ ] Build, install, and walk through each screen on the device with screenshots. Commit per screen group.

### Task 10: End-to-end proof on device

- [ ] Fresh install. Complete onboarding with a monthly budget of 3,000,000. Grant listener access over adb. Post the 4 sample texts from the spec (as shell notifications, in the debug build) as two pairs. Expect exactly 2 transactions, 64,000 spent today, categories Food and Transfer out.
- [ ] Add a manual cash entry of 15,000. Home updates.
- [ ] Export the backup to Downloads, clear app data, and import. The data is restored.
- [ ] Build the release APK (`assembleRelease`), install it, and smoke-test it.
- [ ] Commit `chore: verified build`.
