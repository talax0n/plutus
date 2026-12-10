<div align="center">

# Plutus

**A private money tracker for Android that logs your BCA payments for you.**

Plutus reads the payment notifications from myBCA and BCA mobile, turns each one into a transaction, and shows what you spent today, this week and this month against your budget. Everything stays on your phone.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Room](https://img.shields.io/badge/Storage-Room%20(SQLite)-003B57?logo=sqlite&logoColor=white)
[![CI](https://github.com/talax0n/plutus/actions/workflows/ci.yml/badge.svg)](https://github.com/talax0n/plutus/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/talax0n/plutus?label=Download&logo=android)](https://github.com/talax0n/plutus/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

<p align="center">
  <img src="docs/screenshots/overview.png" width="24%" alt="Overview: left to spend, trend and spending calendar" />
  <img src="docs/screenshots/quick-tag.png" width="24%" alt="Sheet that pops up after a BCA payment" />
  <img src="docs/screenshots/spending.png" width="24%" alt="Spending heatmap with daily average and change vs last month" />
  <img src="docs/screenshots/donut.png" width="24%" alt="Spending donut by category" />
</p>
<p align="center">
  <img src="docs/screenshots/overview-tiles.png" width="24%" alt="Overview tiles: top category, budget, money flow, savings, bills" />
  <img src="docs/screenshots/budgets.png" width="24%" alt="Budgets with safe-to-spend per day and category rings" />
  <img src="docs/screenshots/bills.png" width="24%" alt="Bills as stacked cards with due dates and paid status" />
  <img src="docs/screenshots/transactions.png" width="24%" alt="Transactions grouped by day" />
</p>
<p align="center">
  <img src="docs/screenshots/split.png" width="24%" alt="Split a bill equally or with custom amounts" />
  <img src="docs/screenshots/owed.png" width="24%" alt="To be paid back, grouped by friend" />
  <img src="docs/screenshots/add.png" width="24%" alt="Manual entry keypad" />
  <img src="docs/screenshots/menu.png" width="24%" alt="Grid menu opened from the dock" />
</p>

<p align="center"><sub>Screenshots use demo data.</sub></p>

## Features

- **Automatic capture.** Every payment from myBCA or BCA mobile becomes a transaction within seconds, with no bank login and no scraping. Both apps notify for the same payment, so Plutus counts it once.
- **Tag it on the spot.** A bottom sheet slides up over whatever app you are in, so you can pick a category or add a note while you still remember what you bought.
- **Nothing slips through.** Dismissed the pop-up, or paid while busy? The payment waits in Review with its category pre-filled when Plutus has learned one, and a quiet "Waiting for your check" notification appears 90 seconds later. Pick a category and save, save every ready one at once, or keep one as it is.
- **Overview.** Shows what's left to spend, an "on pace / too fast" status, your spending against last month, your top categories, budget per day, money in vs out, your savings rate and bills still to pay. You can step back through earlier months.
- **Spending calendar.** One square per day of the month, darker the more you spent and red on days over your even daily share of the budget. Tap a day for its total and number of payments.
- **Spending.** A three-month heatmap (one square per day, so heavy days stand out) or a donut by category, with today, daily average and the change against the same days last month. Switch between expenses and income.
- **Split bills.** Tap "Split bill" on the pop-up after a BCA payment, or on any payment. Add friends, split equally or set custom amounts, and Plutus keeps the leftover rupiah as your share so it always adds up. Each friend's share joins "To be paid back", grouped by friend, with a Remind button that sends a WhatsApp-ready message and "Paid back" when they settle.
- **Repayments settle themselves.** When money comes in that matches what a friend owes, Plutus settles it. It does this automatically when the notification names the friend, and otherwise asks "Is this Darren paying you back?" on the pop-up. Deleting that incoming transfer reopens the share.
- **To be paid back.** Lent the whole amount? Mark the payment "To be paid back" and tap "Paid back" when it returns.
- **Budgets.** What's left to spend this month, whether you're on pace or too fast, what's safe to spend each day, days left, and a monthly limit for each category with a ring showing how much is used. Weekly and daily limits are optional.
- **Bills.** Recurring monthly payments as stacked cards with due dates (overdue, due today, days left), split into upcoming and paid, with what's left to pay and the change against last month. A BCA payment with the same amount near the due date marks the bill paid on its own.
- **BCA balance.** Enter your balance once and Plutus keeps it up to date from captured payments. One tap hides it.
- **Manual entry.** For cash, with a rupiah keypad that has a `000` key. If you log a payment yourself and the bank notification arrives later, the two merge into one transaction.
- **Review inbox.** Notifications Plutus can't read and possible duplicates wait here instead of being lost. Other BCA notifications are kept too, with codes hidden, so new formats (like incoming transfers) can be taught to the parser.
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

- Your money data never leaves the phone. The only network request Plutus makes is a check of this repo's latest GitHub release, at most every 6 hours, and it sends nothing about you. Settings → Updates → Check for updates turns that off too.
- Data lives in a local Room database. Android cloud backup is turned off (`allowBackup="false"`).
- Notification access is only used for the two BCA packages. Every other notification is ignored before anything is read.

## Getting started

### Install

1. Download `plutus-x.y.z.apk` from the [latest release](https://github.com/talax0n/plutus/releases/latest) on your phone.
2. Open it and allow your browser to install unknown apps when Android asks.

### Updates

When a new release is published, Overview shows a "Plutus x.y.z is available" banner. Tap it, read what changed, and tap **Update now**. Plutus downloads the release, checks it is Plutus at that version, and installs it with Android's own installer. Your data stays. The first time, Android asks you to allow Plutus to install apps (on Xiaomi, confirm the extra warning screen). After that, each update is one tap plus Android's confirmation. Android only accepts the update if it is signed with the same key as the app you have. If you'd rather keep Plutus fully offline, turn off the update check and track releases with [Obtainium](https://github.com/ImranR98/Obtainium) using `https://github.com/talax0n/plutus`.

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

## Releasing

Releases are signed on the maintainer's machine. The signing key never leaves it, so every release installs as an update over the previous one.

```bash
scripts/release.sh 1.1.0 "What changed, in a line or two"
```

The script refuses to run without `keystore/keystore.properties`, with uncommitted changes, from a branch other than `main`, or before the [CI workflow](.github/workflows/ci.yml) has passed on that exact commit. CI runs the unit tests, Android lint (any lint error fails it) and a release build on every push and pull request. It bumps `versionCode` and `versionName`, runs the tests, builds and signs the APK, then tags and pushes `v1.1.0` and attaches `plutus-1.1.0.apk` to a GitHub release. Installed copies pick it up on their next check.

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.2, JDK 17 |
| UI | Jetpack Compose, Material 3 (BOM 2025.06.01), Navigation Compose 2.9 |
| Storage | Room 2.7 with KSP, auto-migrations, exported schemas in `app/schemas` |
| Capture | `NotificationListenerService`, `TYPE_APPLICATION_OVERLAY` window for the quick-tag sheet |
| Build | Android Gradle Plugin 8.11, min SDK 26, target SDK 36 |
| Tests | JUnit 4, 87 JVM unit tests for parsing, dedup, periods, pace, trends, bills, backups and update checks |

## Project structure

```
app/src/main/java/com/plutus/money/
├── capture/   Notification listener, source filter, listener health
├── update/    GitHub release check and version comparison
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
