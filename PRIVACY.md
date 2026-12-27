# Privacy Policy — PriSMS

**Effective date:** December 23, 2026  
**Developer:** Shrikant Joshi (`42Quirks`)  
**App:** PriSMS: Smart Organizer (`com.fortytwoquirks.prisms`)  
**Contact:** `prisms@42quirks.com`

---

## Summary

**PriSMS is 100% offline-first and private by design.**

- **Zero data collection.** We do not collect, store, transmit, sell, or share any personal data, SMS messages, contacts, identifiers, or analytics.
- **No `INTERNET` permission.** PriSMS does not request the Android `INTERNET` permission and cannot send data over the network.
- **No ads, no trackers, no third-party SDKs.**

---

## Permissions & How They Are Used

PriSMS requests only the permissions required to operate as your Default SMS handler and smart organizer, strictly on your device:

| Permission | Purpose | Leaves device? |
| --- | --- | --- |
| `READ_SMS` | Read and display your SMS inbox, search history, categorize threads, extract OTP codes, and parse smart reminders locally. | **No** |
| `RECEIVE_SMS` | Receive incoming SMS messages and show categorized notifications (OTP Copy/Delete, Quick Reply, Mark Read, Block). | **No** |
| `SEND_SMS` | Send SMS replies, new messages, and user-scheduled messages. | **No** (sent only via your mobile carrier) |
| `RECEIVE_MMS` / `RECEIVE_WAP_PUSH` | Required by Android to hold the Default SMS app role (`ROLE_SMS`). | **No** |
| `READ_CONTACTS` | Resolve sender phone numbers to contact names and prioritize saved contacts as **Personal**. | **No** |
| `READ_PHONE_STATE` | *(Optional)* Read active SIM slot labels and carrier names on dual-SIM phones so you can choose which SIM sends each SMS. PriSMS never reads or shares IMEI, phone numbers, or call logs. | **No** |
| `POST_NOTIFICATIONS` | Display incoming SMS alerts, OTP actions, smart reminders, and scheduled message status notifications. | **No** |
| `RECEIVE_BOOT_COMPLETED` | Restore your pending reminders and scheduled messages after a device restart. | **No** |
| `SCHEDULE_EXACT_ALARM` | Trigger user-scheduled SMS messages and reminders at the exact time you choose. | **No** |
| `WAKE_LOCK` / `VIBRATE` | Deliver scheduled alarms and notification vibrations reliably. | **No** |

---

## Local Storage & Backups

- Message metadata (starred status, OTP flags), sender category/block rules, reminders, scheduled SMS queue, and preferences are stored **exclusively on your device** in local app storage (Room SQLite database and Jetpack DataStore).
- Android cloud auto-backup is disabled (`android:allowBackup="false"`).
- Optional **JSON Backup & Restore** uses Android's Storage Access Framework to save or read a file solely in the location you choose. PriSMS never uploads backups to any developer server.

---

## Data Retention & Deletion

- You control all data directly inside PriSMS: delete individual messages, delete conversations, clear archived/blocked rules, or configure **Auto-Clean** retention rules.
- Uninstalling PriSMS permanently deletes all app-local data (sender rules, reminders, scheduled SMS queue, and settings). Standard SMS threads remain governed by Android's `Telephony.Sms` provider.

---

## Children's Privacy

PriSMS does not collect personal information from anyone, including children under the age of 13.

---

## Changes to This Policy

If a future version of PriSMS changes how permissions or data are handled (for example, an optional user-enabled feature), this policy will be updated with a new effective date before the update is published.

---

## Contact

Questions about this Privacy Policy or PriSMS can be sent to **Shrikant Joshi** at `prisms@42quirks.com` (or via the public repository issue tracker).
