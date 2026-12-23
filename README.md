# SMS Revival

An offline-first, privacy-focused Android SMS app built with **Kotlin + Jetpack Compose + Material 3**.

## Features
- **On-device sorting** into **Personal**, **Transactions**, **Promotions**, **Starred**, and **All** (supports Indian DLT sender headers `-P`, `-S`, `-T`, `-G`, contact precedence, and manual overrides)
- **Smart OTP handling**: detects 4–8 digit, `G-XXXXXX`, hyphenated, and parenthetical OTP codes with high-priority notification **Copy** and **Delete** buttons plus inline Copy chips
- **Quick Reply & Moderation**: direct reply from notifications (`RemoteInput`), **Mark Read**, and **Block** sender
- **Smart Reminders**: offline detection for bills, IRCTC trains/PNRs, flights, movies, appointments, and deliveries — plus custom reminders and tap-to-open source message
- **Scheduled Messages**: reboot-safe SMS scheduling via `AlarmManager`
- **Auto-Clean Rules**: daily `WorkManager` retention job (defaults: Promos 30d, OTPs 3d, Blocked 7d; starred messages are always protected)
- **Safe Gestures**: customizable left/right row swipes (`Delete`, `Archive`, `Change Type`, `Star`, `Mark Read`, `Switch Tab`, `Off`) + optional edge hotspot strips for tab switching, with confirmation dialogs and 6-second `UNDO` snackbars
- **Customization**: 4 base themes (System, Light, Dark, **AMOLED Black**) × 6 accent colors × 4 font sizes, plus collapsible Settings and swappable top/bottom navigation bars
- **Local Backup & Restore**: portable JSON export/import via Android Storage Access Framework

All SMS processing runs 100% locally on your device — no ads, no analytics, and no cloud uploads.

## Build & Run
```bash
gradle testDebugUnitTest assembleDebug
```
The compiled debug APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

Install onto an Android device with USB debugging enabled:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
> **Note for sideloaded installs (Android 13+):** Open **App info → ⋮ → Allow restricted settings** once before setting the app as your default SMS handler.

## License
Distributed under the **BSD 3-Clause + NO CLAUDE License (`BSD-3-Clause-NC-1.0`)**. See [LICENSE](LICENSE) for full terms.
