# Plutus: personal money tracker (Android)

Date: 2026-12-09. Status: draft for approval.

## Intent

The owner can't see where their money goes and can't answer "how much did I spend today, this week, this month?". That makes budgeting guesswork. Plutus is a personal Android app that records money in and out as it happens and shows spending against budgets for each period.

Almost all of the owner's spending goes through BCA, which they use with two apps, myBCA and BCA mobile. Both apps post a "Financial Diary" notification for each transaction. Plutus captures transactions automatically from those notifications. Cash and anything the parser misses are logged by hand with fast manual entry.

Success: the owner opens the app at any time and sees, without typing anything, how much they spent today, this week and this month, how much budget is left, and what came in versus what went out.

## Goals

- Automatically log BCA transactions from myBCA and BCA mobile notifications, with each real transaction recorded exactly once.
- Fast manual entry: amount, in or out, and category. Three taps plus typing the amount.
- Show spending for today, this week and this month against budget.
- Budgets for each period, plus optional limits per category.
- Spending by category. Pre-fill the category from BCA's own category in the notification.
- Show income against spending for each period.
- Export and import a backup file, so the data survives a phone reset.
- Clean mobile UI, using Mobbin references for the home, add-transaction and budget screens.

## Non-goals (v1)

- Other banks and e-wallets (GoPay, OVO, DANA, ShopeePay). The parser design makes these easy to add later.
- Cloud sync, accounts or a backend. The only copy that leaves the phone is the backup file, which the owner moves themselves.
- Investments, debts, bill splitting, multiple currencies.
- Importing BCA e-statements. BCA SMS alerts.
- Play Store release. The app is sideloaded.

## Anti-goals (failure even if it technically works)

- **Silent loss.** A real transaction is lost and nothing says so. If a notification from a BCA app looks financial but doesn't parse, store its raw text and show it under "needs review". Never drop it.
- **Double counting.** The same payment arrives twice, once from each BCA app, and Android can repost a notification. Both cases must produce one transaction.
- **Friction.** Categorizing and adding entries must feel effortless, or the owner stops, which is the current failure.
- **Leaking financial data.** No INTERNET permission, no analytics, and the database is excluded from Android auto-backup. Export happens only when the owner explicitly asks.

## Constraints

- Kotlin, Android only. The owner's phone runs MIUI/HyperOS (Xiaomi), judging by the screenshot. The phone had not connected over adb as of this writing, so its Android version is unknown.
- IDR only. Amounts are stored as whole rupiah in a `Long`. Notifications show amounts as `38,000.00`, so the parser removes the `.00` and the thousands commas.
- Capture uses `NotificationListenerService`. The owner grants Notification Access once, and the app detects when it's missing and guides the owner to grant it.
- **MIUI kills background apps.** The listener can be stopped by MIUI battery saving. Onboarding must also send the owner to the Autostart and "No restrictions" battery settings. The app shows a warning on Home if the listener hasn't connected recently (`onListenerConnected` and `requestRebind`).

## Observed notification formats (from the owner's screenshot, 2026-12-09)

Both apps post one notification each for the same transaction at the same minute.

| App | Title | Text |
|-----|-------|------|
| myBCA | `Financial Diary` | `You spent IDR 38,000.00 at Account Transfer.` |
| myBCA | `Financial Diary` | `You spent IDR 26,000.00 at Food & Beverage.` |
| BCA mobile | `BCA mobile` | `Financial Diary: Pengeluaran sebesar IDR 38,000.00 di kategori Transfer Rekening.` |
| BCA mobile | `BCA mobile` | `Financial Diary: Pengeluaran sebesar IDR 26,000.00 di kategori Makanan.` |

What these show:
- The text after "at" or "di kategori" is **BCA's category**, not a merchant. There's no merchant name, recipient or reference number.
- Only spending ("spent" or "Pengeluaran") has been seen so far. The text for incoming money isn't known yet. It's probably "Pemasukan" or "You received", but that's a guess.
- Package names aren't confirmed. Read them from the first captured notifications, or with `adb shell dumpsys notification --noredact` once the phone connects.

## Approaches considered

1. **Auto-capture from BCA notifications plus quick manual entry.** *Chosen.* It's the only option that is live and doesn't rely on the owner remembering to log, which is what fails today. The cost is depending on BCA's text format, which can change. The "needs review" inbox catches any change so nothing is lost.
2. **Manual entry only, made very fast (widget, quick entry).** Simpler and always accurate, but the owner is the sensor. Rejected because forgetting to log is the current failure.
3. **Importing BCA monthly e-statements.** Complete but a month late, so it isn't live. Dropped.

## Decided by the owner

- Approach 1.
- Capture from both myBCA and BCA mobile.
- Export and import backups.
- Personal use, Android, Kotlin, clean UI informed by Mobbin.

## Builder's calls (stated, open to correction)

- **Stack.** Jetpack Compose with Material 3, Room, coroutines and Flow, a single activity and Navigation Compose. Manual wiring with no DI framework. `minSdk 26`.
- **Data shape.**
  - `Transaction(id, amount: Long, direction: IN|OUT, occurredAt: Instant, categoryId: Long?, bankCategory: String?, note: String?, source: NOTIFICATION|MANUAL, sourceApp: String?, rawText: String?)`
  - `Category(id, name, icon, kind: EXPENSE|INCOME)`, seeded with Food, Transport, Shopping, Bills, Entertainment, Health, Transfer out, Own accounts, Other, Salary and Transfer in.
  - `Budget(id, period: DAILY|WEEKLY|MONTHLY, categoryId: Long?, limit: Long)`. A null `categoryId` means the overall budget.
  - `BankCategoryRule(bankCategoryNormalized, categoryId)`. Seeded with mappings in both languages (`Food & Beverage` and `Makanan` → Food, `Account Transfer` and `Transfer Rekening` → Transfer out, and so on). It learns when the owner recategorizes.
  - `CapturedNotification(id, packageName, key, postedAt, rawText, transactionId?, status: LINKED|NEEDS_REVIEW|IGNORED)` records every BCA notification. It's the source for review, dedup and debugging.
- **Parser.** A pure function, `parse(packageName, title, text) -> Spent(amount, bankCategory) | Received(amount, bankCategory?) | NotTransaction | Unrecognized`. Each app has its own regex set, unit-tested against the four sample texts above. Incoming-money patterns are added when the first real sample shows up in the review inbox.
- **Dedup.** In order:
  1. The same Android notification key and the same text means a repost, so it's ignored.
  2. A myBCA capture and a BCA mobile capture with the same amount and direction, posted within 3 minutes of each other, are one transaction. The second one links to the first, and the category comes from whichever arrived first.
  3. Two captures from the *same* app with the same amount close together are both kept, and the second is flagged "possible duplicate" for review. A missed payment is worse than a flagged one.
- **Manual entry versus capture.** When a capture matches a manual OUT entry with the same amount within 2 hours that has no link yet, link them. Keep the manual category and note, show a small "matched" marker, and let the owner undo it.
- **What counts as spending.** All OUT transactions except the "Own accounts" category (moving money between the owner's own accounts). "Transfer out", which is the default for BCA's Account Transfer, counts as spending, because sending money to someone is spending.
- **Budgets.** Only the overall monthly budget is required, and it's set during onboarding. The "today" bar shows the daily allowance unless a daily budget is set. The daily allowance is (monthly budget minus spent this month) divided by the days left in the month, counting today. The "this week" bar shows only when a weekly budget is set, and otherwise the week shows the amount spent. Category limits are monthly.
- **Periods.** Calendar day, ISO week starting Monday, calendar month, all in the phone's timezone.
- **Backup.** Export writes one versioned JSON file (`{ schemaVersion, exportedAt, categories, budgets, rules, transactions }`) through the Storage Access Framework (`ACTION_CREATE_DOCUMENT`). The owner chooses the location, such as Downloads or Drive. Import reads one through `ACTION_OPEN_DOCUMENT`, checks the version, shows the counts, and **replaces** all data after the owner confirms. There's no merge in v1. Room schema migrations are versioned from v1.
- **Signing.** One fixed release keystore from the first build, so a sideloaded update installs over the existing app and keeps the data.
- **Screens.** Home (period summaries, budget bars, recent transactions, banners for the needs-review count and a dead listener), Transactions (list and filters), Add/Edit, Budgets, Categories, Review inbox, Settings (backup, notification access) and Onboarding (access, battery and autostart, monthly budget).
- **Editing.** Captured transactions can be edited and deleted like manual ones.
- **Mobbin.** Pull references for a finance home dashboard, quick-add amount entry and budget progress before building the UI.

## Left to the builder

Visual design within Material 3, icons, exact default categories and BCA category mappings beyond the samples, screen build order, test layout, and how the review inbox looks.
