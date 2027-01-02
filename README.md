<p align="center">
  <img src="assets/header.jpg" alt="PriSMS — Private. Organized. Offline SMS." width="100%" />
</p>

<h3 align="center">Turn a noisy SMS inbox into a calm, private, organized space — 100% on your device.</h3>

<p align="center">
  <a href="https://github.com/shrikant-joshi/PriSMS/releases/latest">
    <img src="https://img.shields.io/badge/Download-v0.3.3%20APK-38BDF8?style=for-the-badge&logo=android&logoColor=white" alt="Download PriSMS v0.3.3 APK" />
  </a>
  <a href="INSTALL.md">
    <img src="https://img.shields.io/badge/Guide-Install%20%26%20Setup-34D399?style=for-the-badge" alt="Install Guide" />
  </a>
  <a href="PRIVACY.md">
    <img src="https://img.shields.io/badge/Privacy-100%25%20Offline-A78BFA?style=for-the-badge" alt="100% Offline Privacy" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-BSD--3--Clause--NC--1.0-FBBF24?style=for-the-badge" alt="License" />
  </a>
</p>

---

Most SMS apps dump everything into one endless stream: bank alerts buried under promos, OTP codes hidden inside paragraphs of legal disclaimers, and train tickets lost before travel day.

**PriSMS** (*Prism + Private + SMS*) splits that clutter automatically right on your phone — **no cloud, no ads, no analytics, and no account required**. Built natively with **Kotlin, Jetpack Compose, and Material 3**.

---

## See PriSMS in Action

### Smart Notification Cards That Cut the Noise
Instead of dumping walls of text into your notification shade, PriSMS pulls out the exact facts you need and strips out disclaimers like *"Not you? Call 1800..."* or *"Do not share..."*.

<p align="center">
  <img src="assets/mockup-notifications.jpg" alt="PriSMS Smart Notification Cards — OTP, Debit, and Travel" width="96%" />
</p>

- **OTP Alerts:** Grouped monospace code (`482 913`), validity window, and one-tap inline **Copy** (raw digits) and **Delete** buttons.
- **Bank Debits, Credits & Balances:** Clear semantic badge (`DEBIT` / `CREDIT` / `REFUND` / `PAID` / `BALANCE`), signed red/green tabular amounts (`-₹2,450.00` / `+₹85,000.00`), merchant/counterparty, rail (`UPI`, `NEFT`, `IMPS`, `ATM`), masked account/card, and remaining balance or credit limit — with inline **Copy** & **Share/Star**.
- **Bills & Travel:** Highlighted bill amounts and due dates, train/flight routes (`MMCT → NDLS`), PNR, and coach/seat — with one-tap **Copy PNR** and **Add to Calendar** (zero extra permissions).
- **Consistent Muscle Memory:** Every smart SMS notification puts **`Mark Read`** on the left, a contextual reminder pill in the middle, and **`Delete`** on the right — inside a uniform, equal-width 3-button bar.
- **Two-Tap Expand & Exact Jump:** Tap a smart card once to expand the full SMS right inside the open notification drawer; tap again to jump straight to that exact message with a subtle highlight pulse (and clear that thread's SMS alerts automatically).

---

### A Calm, Sorted Inbox
PriSMS separates real conversations from bank updates and marketing spam automatically, with strong visual cues so unread items pop immediately.

<p align="center">
  <img src="assets/mockup-inbox.jpg" alt="PriSMS Organized Inbox and Thread Highlight View" width="96%" />
</p>

- **Instant Categories:** Horizontally scrollable pill tabs for **Personal**, **Transactions**, **Promotions**, **Starred**, and **All** — with support for Indian DLT headers (`-P`, `-S`, `-T`, `-G`), contact precedence, and one-tap manual overrides.
- **Smart Inline Tags:** Spot `OTP`, `Bill`, `Travel`, `Movie`, `Appointment`, and `Delivery` messages without opening them.
- **Read/Unread Clarity & Nudges:** Crisp left accent bars, tinted unread rows, bold sender names, **Mark as Unread** (from the thread menu or Inbox multi-select), and optional consolidated unread summary nudges (`Off` / `Every 2h` / `Every 6h` / `Daily`).
- **Bulk Multi-Select, Partial Copy & Safe Swipes:** Long-press conversations or messages for bulk actions (including **Change type**), tap any bubble to select & copy part of the text, and customize row swipes (`Delete`, `Archive`, `Change Type`, `Star`, `Mark Read`, `Switch Tab`, or `Off`) with safe defaults and **confirmation dialogs + 6-second `UNDO`**.

---

### Automatic Reminders & Make-It-Yours Themes
PriSMS quietly turns actionable texts into checkable reminders and lets you tune the look and layout to match your hand and eyes.

<p align="center">
  <img src="assets/mockup-reminders-themes.jpg" alt="PriSMS Smart Reminders and Appearance Settings" width="96%" />
</p>

- **Smart Reminders:** Auto-detects bill due dates, IRCTC trains/PNRs, flights, movies/showtimes, appointments, and deliveries. Tapping a reminder opens and highlights its original SMS; checking the box marks it done.
- **Multi-Option Snooze:** Fired reminders include inline **Done** + **Open SMS** buttons and **`Snooze 15m` | `Snooze 1h` | `Tomorrow`** pills.
- **Scheduled SMS:** Queue messages for later using reboot-safe `AlarmManager` scheduling.
- **Auto-Clean Rules:** Automatically clears expired OTPs (3d), Promotions (30d), and Blocked messages (7d) — **starred messages are always protected**.
- **Themes, Accents & Layout:** 4 base modes (**System**, **Light**, **Dark**, **AMOLED Black**) × 6 accent colors (**Sky**, **Emerald**, **Violet**, **Amber**, **Rose**, **Teal**) × 4 font sizes, 12/24-hour clock format, optional SMS signature, customizable Quick Reply pills, and **swappable top/bottom navigation bars**.

---

## Try It in Under a Minute

1. Download the latest APK from **[GitHub Releases](https://github.com/shrikant-joshi/PriSMS/releases/latest)**.
2. Open the APK to install. *(You can explore the app in **Demo Mode** right away with sample messages before granting SMS permissions!)*
3. When you're ready for live SMS, follow the **[Install & Setup Guide (INSTALL.md)](INSTALL.md)** — especially the one-time **Allow restricted settings** step required by Android 13–16 for sideloaded SMS apps.

> **Quick preview tip:** Once installed, open **⋮ → Settings → Notifications & Smart Features → Smart Notification Cards** and tap **Test alert** to see how OTP, Debit, Credit, Balance, Bill, and Travel cards look in your phone's notification shade!

---

## Privacy First — By Design

| Promise | How PriSMS keeps it |
| --- | --- |
| **100% on-device processing** | Classification, OTP extraction, transaction summaries, and reminders run locally in pure Kotlin. |
| **Zero cloud uploads** | Your messages never leave your phone. |
| **Zero ads or trackers** | No ad SDKs, no analytics, no telemetry, no accounts. |
| **Portable local backups** | Export lightweight **Settings** (`prisms-settings-*.json`) or optional **SMS Messages** (`prisms-messages-*.json`) whenever you want. |

Read the full policy in [PRIVACY.md](PRIVACY.md).

---

## Build from Source

```bash
# Run JVM unit tests + build debug APK
gradle testDebugUnitTest assembleDebug

# Output APK:
# app/build/outputs/apk/debug/app-debug.apk
```

See [INSTALL.md](INSTALL.md#building-from-source) for Android SDK requirements and `adb` commands.

---

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 (single-activity, reactive `StateFlow`)
- **Storage:** Android `Telephony.Sms` + Room 2.6.1 + DataStore Preferences
- **Background:** WorkManager 2.9.1 + AlarmManager
- **Targets:** `minSdk = 26` (Android 8.0+) • `compileSdk / targetSdk = 36` (Android 16)

## License
Source-available under the **BSD 3-Clause + NO CLAUDE License (`BSD-3-Clause-NC-1.0`)**. See [LICENSE](LICENSE) for full terms.

*Images above are stylized UI mockups showcasing PriSMS's interface and notification design.*
