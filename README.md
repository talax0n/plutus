<div align="center">

# Plutus

**A private money tracker for Android that logs your BCA payments for you.**

Plutus reads the payment notifications from myBCA and BCA mobile, turns each one into a transaction, and shows what you spent today, this week and this month against your budget. Everything stays on your phone.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Room](https://img.shields.io/badge/Storage-Room%20(SQLite)-003B57?logo=sqlite&logoColor=white)
![No internet permission](https://img.shields.io/badge/Network-none-success)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

<p align="center">
  <img src="docs/screenshots/overview.png" width="24%" alt="Overview: left to spend, trend and tiles" />
  <img src="docs/screenshots/quick-tag.png" width="24%" alt="Sheet that pops up after a BCA payment" />
  <img src="docs/screenshots/transactions.png" width="24%" alt="Transactions grouped by day" />
  <img src="docs/screenshots/bills.png" width="24%" alt="Bills with due dates and paid status" />
</p>
<p align="center">
  <img src="docs/screenshots/overview-tiles.png" width="24%" alt="Overview tiles: top category, budget, money flow, savings, bills" />
  <img src="docs/screenshots/budgets.png" width="24%" alt="Budgets with category rings" />
  <img src="docs/screenshots/add.png" width="24%" alt="Manual entry keypad" />
  <img src="docs/screenshots/menu.png" width="24%" alt="Grid menu opened from the dock" />
</p>

<p align="center"><sub>Screenshots use demo data.</sub></p>

## Features

- **Automatic capture.** Every payment from myBCA or BCA mobile becomes a transaction within seconds, with no bank login and no scraping. Both apps notify for the same payment, so Plutus counts it once.
- **Tag it on the spot.** A bottom sheet slides up over whatever app you are in, so you can pick a category or add a note while you still remember what you bought.
- **Overview.** Shows what's left to spend, an "on pace / too fast" status, your spending against last month, your top categories, budget per day, money in vs out, your savings rate and bills still to pay. You can step back through earlier months.
- **Budgets.** One monthly limit, plus optional weekly, daily and per-category limits. When there's no daily limit, the daily allowance is what's left this month divided by the days left.
- **Bills.** Recurring monthly payments with due dates, shown as overdue, due today or days left. A BCA payment with the same amount near the due date marks the bill paid on its own.
- **BCA balance.** Enter your balance once and Plutus keeps it up to date from captured payments. One tap hides it.
- **Manual entry.** For cash, with a rupiah keypad that has a `000` key. If you log a payment yourself and the bank notification arrives later, the two merge into one transaction.
- **Review inbox.** Notifications Plutus can't read and possible duplicates wait here instead of being lost.
- **Backup and restore.** Export everything to a JSON file and import it on a new phone.

## How capture works

```mermaid
flowchart LR
    A[myBCA / BCA mobile<br/>notification] --> B[NotificationListenerService]
    B --> C{Parser}
    C -- payment --> D{Dedup}
    C -- unreadable --> R[Review inbox]
    D -- same payment, other app --> L[Link to existing]
    D -- matches a manual entry --> M[Merge into it]
    D -- new --> T[(Transaction)]
    T --> BL[Match unpaid bill]
    T --> Q[Quick-tag sheet]
```

1. `BcaListener` only receives notifications from `com.bca` and `com.bca.mybca.omni.android`.
2. `parseBca` reads the amount, the direction and BCA's own category from texts like `You spent IDR 38,000.00 at Account Transfer.` and `Pengeluaran sebesar IDR 26,000.00 di kategori Makanan.`
3. `decide` handles four cases. A repost of the same notification is ignored. The same payment reported by the other app within 3 minutes is linked to the existing transaction. A matching manual entry within 2 hours is merged. Anything else becomes a new transaction.
4. The category comes from rules that learn from you. When you recategorize a captured payment, Plutus remembers that BCA category for next time.

## Privacy

- The app has no `INTERNET` permission, so it cannot send data anywhere.
- Data lives in a local Room database. Android cloud backup is turned off (`allowBackup="false"`).
- Notification access is only used for the two BCA packages. Every other notification is ignored before anything is read.

## Getting started

### Install

There are no prebuilt releases yet, so build the APK from source as shown below and install it with `adb install app-release.apk`.

### Set up on the phone

1. **Notification access.** Allow Plutus in Settings → Notification access. Onboarding links straight there.
2. **Display over other apps.** Needed for the quick-tag sheet. Plutus → Settings → Ask after each payment.
3. **Keep it running.** Some phones, Xiaomi especially, stop background services. Allow autostart and set battery saver to "No restrictions". Plutus → Settings → Autostart & battery.
4. **Monthly budget.** Plutus asks for it during onboarding.

### Build from source

Requirements are JDK 17 and the Android SDK (compile SDK 36).

```bash
git clone https://github.com/talax0n/plutus.git
cd plutus
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # unit tests
```

Without signing config, builds use the standard debug key. To sign with your own key, so that updates install over existing data, create `keystore/keystore.properties`. The `keystore/` folder is gitignored.

```properties
storeFile=keystore/your-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.2, JDK 17 |
| UI | Jetpack Compose, Material 3 (BOM 2025.06.01), Navigation Compose 2.9 |
| Storage | Room 2.7 with KSP, auto-migrations, exported schemas in `app/schemas` |
| Capture | `NotificationListenerService`, `TYPE_APPLICATION_OVERLAY` window for the quick-tag sheet |
| Build | Android Gradle Plugin 8.11, min SDK 26, target SDK 36 |
| Tests | JUnit 4, 69 JVM unit tests for parsing, dedup, periods, pace, trends, bills and backups |

## Project structure

```
app/src/main/java/com/plutus/money/
├── capture/   Notification listener, source filter, listener health
├── domain/    Pure logic: parser, dedup decision, periods, pace, trend, bills
├── data/      Room entities, DAO, database, ingestor, seed, backup encode/decode
└── ui/
    ├── home/          Overview dashboard
    ├── transactions/  Day / week / month list with filters
    ├── budgets/       Overall and per-category limits
    ├── bills/         Recurring bills and paid status
    ├── add/           Manual entry and edit
    ├── quick/         Quick-tag overlay sheet
    ├── review/        Unreadable captures and possible duplicates
    ├── categories/    Category management
    ├── settings/      Permissions, backup, restore
    ├── onboarding/    First-run setup
    └── theme/         Colors and type scale
```

Business rules live in `domain/` as pure functions with JVM tests. `data/Ingestor` is the only place that turns a notification into database rows.

## Limitations

- Only BCA (myBCA and BCA mobile) is supported. Other banks need their own parser.
- The incoming-money pattern is a best guess until a real sample is seen. Anything that doesn't match lands in Review.
- Bills repeat monthly. Auto-matching needs the exact amount, so a subscription charged in a foreign currency is matched by hand.

## Acknowledgements

The visual design takes cues from [Worthful](https://worthful.app). Some early layout references came from [Mobbin](https://mobbin.com).

## License

Released under the [MIT License](LICENSE).
