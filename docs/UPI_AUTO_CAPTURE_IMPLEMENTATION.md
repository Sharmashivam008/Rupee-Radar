# RupeeRadar UPI auto-capture implementation

## Approved user decisions

- Confirmation method: **both** Android notification actions and an in-app review row.
- YES: mark the detected item `SUCCESS`; it then contributes to income/expense totals.
- NO: mark it `REJECTED`; retain it in transaction history, excluded from totals.
- No response: leave it `AWAITING_CONFIRMATION` for later in-app review.
- No SMS access and no bank connection.

## Implemented flow

1. The Android `NotificationListenerService` receives posted notifications.
2. It checks the local allowlist (Google Pay, PhonePe, Paytm by default). Other packages are ignored.
3. A conservative parser looks for an amount and success/credit/debit wording. Notifications that look failed, declined, pending, processing or reversed are not staged as successful transactions.
4. A staged item is inserted into the encrypted Room database with status `AWAITING_CONFIRMATION` and source `UPI_NOTIFICATION`.
5. RupeeRadar posts an Android notification with YES and NO actions and displays the item in Transactions for in-app review.
6. Either YES action changes the status to `SUCCESS`; either NO action changes it to `REJECTED`. Only `SUCCESS` is counted by the existing summary/report calculations.
7. A SHA-256 fingerprint plus a unique database index blocks repeat inserts with the same fingerprint.

## Android permissions and settings

- The user must explicitly enable RupeeRadar under Android **Notification access** from RupeeRadar Settings.
- Android 13+ also requires notification display permission for the YES/NO notification to appear.
- Android grants notification-listener access at service level, not as an OS-level per-app grant. RupeeRadar filters packages locally using the selected Google Pay, PhonePe and Paytm checkboxes.
- No `READ_SMS`, contacts, location, phone, accessibility, overlay, bank or `INTERNET` permission is added.

## Data states

| State | Meaning | Included in totals? |
|---|---|---:|
| `AWAITING_CONFIRMATION` | Notification detected; user has not answered | No |
| `SUCCESS` | User tapped YES | Yes |
| `REJECTED` | User tapped NO | No |
| `FAILED` / `PENDING` / `REVERSED` | Reserved for future explicit status handling | No |

## Known limitations and safeguards

- This is notification-based detection, not bank verification. The app cannot prove settlement and asks the user to verify in the UPI app/bank before YES.
- It will miss payments if the source app does not post a visible notification, notification content is hidden/redacted, notifications are disabled, the service is stopped, or wording changes.
- Only current supported English-like notification patterns are parsed. Google Pay, PhonePe and Paytm notification formats must be tested on real devices; app package IDs and text patterns may change.
- A notification that appears pending/failed is intentionally ignored rather than treated as a confirmed expense. A later success notification may still be detected.
- Duplicate fingerprinting is conservative but not perfect. If a provider omits a transaction reference, two identical payments to the same party in the same time bucket could be treated as duplicates.
- Rejected records remain in transaction history. There is no automatic deletion of rejected items.
- BrowserStack may not expose Android's special notification-listener settings or real installed UPI apps. Validate this feature on a physical Android device.

## Test checklist

- Enable/disable notification access and verify service behaviour.
- Select/deselect each supported app and verify other packages are ignored.
- Test outgoing success, incoming credit, failed, pending, refund/reversal and unrelated notifications.
- Test YES from Android notification and from the in-app row.
- Test NO from Android notification and from the in-app row.
- Leave an item unanswered and verify it remains pending after app restart.
- Verify pending and rejected items do not change dashboard/report totals; YES does.
- Deliver the same notification twice and verify only one record is inserted.
- Test notifications with redacted content, no payee, commas/decimals in amounts and multiple same-value payments.
