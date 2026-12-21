# Personal Money Tracker

An offline Android ledger for everyday spending, savings goals and shared expenses. Record a purchase or loan, check your available balance and review who still needs to settle up. No account or remote database is required.

[Live showcase](https://pranawkhandelwal.github.io/PersonalMoneyTracker-Android/) · [Build the app](#build-the-app) · [Contribute](#contribute) · [Showcase source](docs/)

![Overview on an Android tablet with an empty ledger](docs/assets/screenshots/overview.png)

[Planning](docs/assets/screenshots/planning.png) · [Analytics](docs/assets/screenshots/analytics.png)

## What you can do

- Track accounts, transfers, income, spending, refunds and recurring entries. Search by person, date or amount and attach receipt photos.
- Review outstanding balances between people and suggested settlement payments. Completing a settlement retains the original history.
- Set monthly budgets and manually update savings goals. Compare periods in Analytics and check upcoming entries on the calendar.
- Use an optional PIN or biometric gate. Export CSV for spreadsheets or JSON for backup and restore. Keep exported files private.

## Build the app

Use Git, JDK 17, Gradle 8.14.3 and Android SDK Platform 35 with platform tools and build tools 35.0.0. Install the SDK packages through Android Studio’s SDK Manager. Set JAVA_HOME and ANDROID_HOME to your local JDK and Android SDK directories and put Gradle on PATH. Alternatively, specify the SDK directory with sdk.dir in an untracked local.properties file at the repository root.

This repository includes wrapper properties but no wrapper executable or JAR. Use an installed Gradle distribution. The first build needs network access to resolve plugins and dependencies from the configured repositories.

```sh
git clone https://github.com/PranawKhandelwal/PersonalMoneyTracker-Android.git
cd PersonalMoneyTracker-Android
gradle testDebugUnitTest assembleDebug
```

Connect an Android 8.0+ (API 26+) emulator or test device with USB debugging enabled. Run `gradle installDebug` and launch Personal Money Tracker. The debug APK is in `app/build/outputs/apk/debug/app-debug.apk`. In Android Studio, open the repository root and select the installed Gradle distribution and JDK 17 before syncing.

For a separate test install, use `gradle -PisolatedLedger installDebug`. Run `gradle -PisolatedLedger connectedDebugAndroidTest` on a dedicated test device with no personal records.

## How it works

Under `app/src/main/java/com/personalmoneytracker/`, MainActivity hosts Jetpack Compose, Material 3 and Navigation. LedgerViewModel supplies UI state through Kotlin coroutines and flows. LedgerRepository coordinates data access and domain calculations. Money is stored as integer minor units.

Room creates a private SQLite database on first use. The schema and migrations from versions 1 through 4 live in [AppDatabase.kt](app/src/main/java/com/personalmoneytracker/data/local/AppDatabase.kt). No SQL setup, environment file, API key or server is needed. Start with a fresh install on your own emulator to get an independent ledger.

## Limitations

Android only. Entries are manual, with no bank connection, payment processing or cloud sync. Export a backup before changing devices or clearing storage. The app lock is an access control, not a guarantee of database encryption.

## Contribute

[Fork the project](https://github.com/PranawKhandelwal/PersonalMoneyTracker-Android/fork), clone your fork using its URL in the steps above and create a topic branch. Add tests for changes, run the applicable checks and open a pull request describing what changed and how you verified it. Use empty test data in screenshots. Keep credentials, backups, signing material and generated builds out of Git.

The standalone showcase uses HTML, CSS, SVG and vanilla JavaScript. Open [docs/index.html](docs/index.html) locally or serve docs with any static web server. GitHub Pages uses the docs folder on main.

## License

No license file is included. Contact the repository owner about reuse.
