# RupeeRadar — personal Android expense tracker

**Tagline:** Every rupee in sight.

This is a single Android project with selectable **System Default**, **Light & Fresh**, and **Dark Premium** themes. It uses selective translucent/glass-inspired surfaces, a three-card financial summary, bottom navigation, transaction search, dashboard insights, and a basic monthly budget view. It is intended for personal testing, not as a production banking application.

## Included in this source update

- RupeeRadar branding and launcher icon.
- System theme follows the Android device appearance; Light & Fresh and Dark Premium can be selected in Settings.
- Three distinct summary cards: Income, Expenses, Net Balance.
- Bottom navigation: Home, Transactions, Reports, Budgets, Settings.
- Transaction filters labelled All, Income and Expenses.
- Search by payee, category, payment method or amount.
- Hide/show financial amounts on dashboard, transaction list, reports and budget screen.
- Dashboard cash-flow comparison and category-spending summaries.
- Reports with weekly/monthly/custom selector (Custom currently falls back to a 30-day view).
- Basic current-calendar-month INR budget limit and progress.
- Existing manual transaction entry and multi-currency selection (INR default).
- UPI notification listener for Google Pay, PhonePe and Paytm, with an in-app app allowlist.
- Each detected UPI notification is staged as `AWAITING_CONFIRMATION`; the app shows both an Android notification with YES/NO actions and an in-app review row.
- YES changes the transaction to `SUCCESS`; NO changes it to `REJECTED`. Only `SUCCESS` transactions contribute to income/expense totals.
- No response leaves the item awaiting confirmation. Rejected items remain visible in transaction history.
- SHA-256 notification fingerprints and a unique database index prevent repeated matching notifications from creating duplicate records.
- Existing Room database encrypted with SQLCipher; database passphrase is wrapped using Android Keystore.
- GitHub Actions workflow at `.github/workflows/build-apk.yml`.

## Not implemented in this build — do not assume these features are available

- PIN/password app lock or biometric authentication.
- Encrypted backup export, restore, or cross-device recovery.
- Universal UPI detection is not possible: only supported notification formats from the selected Google Pay, PhonePe and Paytm packages are currently parsed. Other UPI apps and changed/localised notification formats may be missed.
- Category-specific budgets, budget notifications, or recurring transactions.
- Editing/deleting transactions, duplicate detection, or custom date-range reports.
- Currency conversion. Totals for different currencies are displayed separately.
- Full blur-based glassmorphism; the current glass-inspired effect uses translucent colour surfaces.

## Privacy and safety notes

- No bank-account connection or SMS reading is included.
- The app does not request SMS, contacts, location, phone, accessibility, overlay, bank or INTERNET permissions. Android notification-listener special access and Android 13+ notification display permission are used only for the UPI confirmation flow.
- No account, advertising, analytics, or cloud sync is included.
- UPI monitoring requires the user to enable **Notification access** from RupeeRadar Settings and select the UPI apps to monitor. Android grants notification access at service level; RupeeRadar locally filters to the selected packages and ignores other apps.
- Do not enter UPI PINs, OTPs, bank passwords, CVVs, or other authentication secrets.
- Database encryption does not protect data while the device is unlocked or if the operating system is compromised.
- Because the database key is protected by Android Keystore and no portable encrypted backup is included yet, device reset, app-data removal, or key loss can make local data unrecoverable.
- Notification text is not proof of bank settlement. Always verify the payment in the UPI app or bank before tapping YES. Detection can fail if notifications are disabled, hidden, delayed, grouped, redacted or changed by the provider. Failed/pending-looking notifications are intentionally not staged as successful transactions.
- This source has not received an independent security audit.

## Build with GitHub Actions

1. Download and extract this ZIP. Open the extracted `RupeeRadar` folder.
2. In your GitHub repository, choose **Add file → Upload files**. Upload the *contents* of the `RupeeRadar` folder to the repository root. Do not upload an extra enclosing `RupeeRadar/RupeeRadar` directory. Include the hidden `.github` folder.
3. Commit the files to the `main` branch. A push to `main` starts the workflow automatically.
4. Open **Actions → RupeeRadar Android APK Build** and open the newest run.
5. If it fails, open the failed step and copy the complete error section from the log.
6. If it succeeds, scroll to **Artifacts** and download `RupeeRadar-debug-apk`.
7. Extract the artifact ZIP; it contains `app-debug.apk`. This is a debug APK for testing, not a signed production release.

The workflow uses Java 17, Gradle 8.9 and Android SDK 35. It builds `:app:assembleDebug`.

## Manual workflow run

If you need to run it without another code change: open **Actions**, select **RupeeRadar Android APK Build**, click **Run workflow**, choose `main`, and confirm.

## BrowserStack / device testing checklist

Use dummy transaction data in cloud testing. Notification-listener behaviour must be tested on a physical Android device with real notification access; BrowserStack may not provide the required Android special access or real UPI app notifications. Check: launch and branding; system/light/dark themes; all three summary cards; income/expense/all filters; add transaction; search by payee/category/method/amount; hide/show amounts; dashboard charts; weekly/monthly reports; current-month budget; currency dropdown; bottom navigation; and persistence after closing/reopening the app. For UPI: enable notification access, select an app, test a successful payment notification, confirm via notification YES, confirm via in-app YES, reject via notification NO, reject in-app, leave one pending, verify pending/rejected do not affect totals, and test duplicate notifications. Use only safe low-value test payments and verify each in the UPI app/bank.

## Application identity

The Android application ID remains `com.spendwise` to preserve compatibility with existing installations and local data. The visible app name is RupeeRadar.
