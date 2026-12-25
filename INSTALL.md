# Installing & Setting Up PriSMS

Welcome! This guide walks you through installing **PriSMS** on your Android phone, unlocking the Default SMS role on Android 13–16, and trying out the main features safely.

> **Requirements:** Android 8.0 or newer (`minSdk = 26`). Tested through Android 16 (`targetSdk = 36`).

---

## Option A — Install the APK (Recommended for Testers)

### 1. Download the latest APK
Grab the newest `PriSMS-vX.Y.Z-debug.apk` from **[GitHub Releases](https://github.com/shrikant-joshi/PriSMS/releases/latest)**.

### 2. Allow installing from your browser / file manager
Tap the downloaded APK file. If Android asks, toggle **"Allow from this source"** for your browser or Files app, then tap **Install**.

### 3. Explore in Demo Mode (Optional)
Open **PriSMS**. Before you grant SMS permissions, PriSMS loads a small set of realistic sample messages (coffee invite, OTP, train PNR, bank debit, bill due, promo) so you can safely try tabs, themes, reminders, and swipes right away.

> As soon as you grant live SMS permission, all demo messages and demo auto-reminders are automatically cleaned up.

### 4. Unlock & Set PriSMS as Your Default SMS App
On **Android 13, 14, 15, and 16**, Android restricts sensitive permissions (like SMS) for apps installed outside the Play Store until you unlock them once:

1. Long-press the **PriSMS** icon → tap **App info** *(or open **Settings → Apps → PriSMS**)*.
2. Tap the **⋮** menu in the top-right corner.
3. Tap **Allow restricted settings** and confirm with your fingerprint/PIN.
4. Go back to **PriSMS** and tap **Enable** on the *"Set as Default SMS App"* banner (or go to **⋮ → Settings → Set**).
5. Approve the Default SMS prompt and the requested runtime permissions (**SMS**, **Contacts**, **Notifications**).

*(If you don't see **Allow restricted settings**, your phone's Android version either already allows it or unlocked it automatically — just proceed to step 4.)*

---

## First-Time Tour: What to Try First

1. **Test Smart Notification Cards:** Open **⋮ → Settings → Notifications & Smart Features → Smart Notification Cards**. Switch between **OTP**, **Debit**, **Credit**, **Balance**, **Bill**, and **Travel** and tap **Test alert** to see real interactive cards in your notification shade.
2. **Customize the Look:** Open **⋮ → Settings → Appearance & Layout** to pick between **System / Light / Dark / AMOLED Black**, 6 accent colors, font sizes, 12/24-hour time, and top/bottom menu bar positions.
3. **Tune Swipes & Edge Switching:** Open **⋮ → Settings → Swipe Actions**. By default, swiping anywhere flips tabs so you never accidentally delete a chat. If you assign row actions (`Delete`, `Archive`, `Star`, etc.), invisible edge strips still let you swipe inward from the screen edges to flip tabs.
4. **Set Up Auto-Clean:** Open **⋮ → Settings → Auto-Clean Rules** to choose how long Promotions, OTPs, and Blocked messages are kept. **Starred messages are never auto-deleted.**

---

## Permissions Explained

PriSMS processes everything 100% locally on your phone. Here is why each permission is requested:

| Permission | Why PriSMS needs it |
| --- | --- |
| **SMS (`READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`)** | Core Default SMS app functionality: read your inbox, sort incoming texts, copy/delete OTPs, reply, and send scheduled messages. |
| **MMS / WAP Push (`RECEIVE_MMS`, `RECEIVE_WAP_PUSH`)** | Required by Android to qualify as a Default SMS handler. |
| **Contacts (`READ_CONTACTS`)** | Shows contact names instead of raw phone numbers and keeps known contacts inside **Personal**. |
| **Notifications (`POST_NOTIFICATIONS`)** | Displays smart OTP, transaction, personal, and reminder alerts (Android 13+). |
| **Exact Alarms (`SCHEDULE_EXACT_ALARM`)** | Fires reminders and scheduled SMS right on time. |
| **Boot Completed (`RECEIVE_BOOT_COMPLETED`)** | Re-arms pending reminders and scheduled SMS after your phone restarts. |

PriSMS has **no internet analytics, no ads, and no cloud upload of SMS content**.

---

## Updating, Backing Up & Uninstalling

- **Updating in place:** Download the newer APK signed with the same key and tap **Install** — Android updates PriSMS in place and keeps all your settings, rules, and reminders.
- **If you ever see a *"package conflicts with an existing package"* error:** That means the APK was signed with a different key (for example, a build you compiled yourself vs. a release APK). Export your settings first via **⋮ → Settings → Backup & Restore → Export Settings**, uninstall the old copy, install the new one, and tap **Restore**. *(Your real SMS messages live in Android's system SMS database and are safe when uninstalling.)*
- **Switching back to another SMS app:** Open your preferred SMS app (e.g., Google Messages) and accept its prompt to set it back as default.

---

## Building from Source

### Prerequisites
- **JDK 17+** (JDK 21 works too)
- **Android SDK** with **API 36** (`platforms;android-36`)
- **Gradle 8.8+**

### Commands
```bash
# Run JVM unit tests + compile debug APK
gradle testDebugUnitTest assembleDebug

# Output:
# app/build/outputs/apk/debug/app-debug.apk

# Install over USB (ADB)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Troubleshooting
- **HTTP 429 from Maven Central:** `settings.gradle.kts` already places Google's official Maven Central mirror ahead of `mavenCentral()` to avoid shared-IP rate limiting.
- **Missing Android SDK location:** Set `ANDROID_HOME` or create a local `local.properties` file containing `sdk.dir=/path/to/android-sdk` (never commit `local.properties`).
