# Personal Money Tracker (Native Android App)

A lightweight, 100% offline native Android personal ledger built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room SQLite**.

## Features

- **Completely Offline & Private**: No internet permission (`INTERNET` is not declared), no accounts, no login, no cloud sync.
- **Dashboard**: 4 summary cards (*Total Money I Have Given*, *Total Money I Will Receive*, *Total Money I Owe*, *Net Balance*), People Overview, Recent Transactions, and Final Settlement shortcut.
- **People Management**: Add, edit, delete, and search contacts; view individual 5-card financial breakdown and complete history.
- **Transactions**: Record money exchanged between **any two people** (including yourself), with exact minor-unit (`Long` paise / `BigDecimal`) arithmetic, search, filters (person, direction, date range, min/max amount), and sorting.
- **Final Settlement**: Computes exact net balances across all people (`sum = 0` invariant), minimizes required payments (`Payer → Pay ₹X → Receiver`), and supports **Mark Settlement as Completed** while preserving original transaction history.
- **Offline Backup & Restore**: Export full JSON backups and CSV transaction spreadsheets via Android's Storage Access Framework (`CreateDocument` / `OpenDocument`), plus validated JSON import with preview, duplicate detection, and Merge/Replace options.
- **Themes & Currency**: Light, Dark, and System theme support; Indian Rupees (`₹`) default with Indian number grouping (`₹1,23,456`).

## Building the APK

1. Open the `android-app` folder in **Android Studio** (Ladybug or newer recommended).
2. Let Gradle sync dependencies.
3. Build a debug APK directly:
   - From Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**
   - Or from terminal inside `android-app/`:
     ```bash
     ./gradlew assembleDebug
     ```
   The installable APK will be generated at:
   `app/build/outputs/apk/debug/app-debug.apk`

4. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
