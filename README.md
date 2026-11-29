# ChargeGuard

A minimalist Android battery charge monitor that alerts you with a notification or a full-screen clock-style alarm when your device reaches your chosen charge percentage.

> **Built with Vibe Coding**
> This app was created through vibe coding—iteratively designed, refined, and debugged through natural-language prompts with a focus on simplicity, clean visual polish, and practical day-to-day usefulness.

---

## Features

- **Custom Target Charge Level** — Set any target between `20%` and `100%` using a smooth slider or quick presets (`80% Health`, `85%`, `90%`, `100% Full`).
- **Two Alert Modes**
  - **Notification:** High-priority alert banner with a brief tone and optional vibration.
  - **Alarm Clock:** Full-screen, lock-screen-ready alarm screen with live time, pulsing indicator, looping alarm audio, and a large **Dismiss Alarm** button. Unplugging the charger also stops the alarm automatically.
- **Silent Background Monitoring** — No annoying persistent notification in your status bar. Uses Android battery broadcasts and lightweight scheduled checks while charging.
- **Light & Dark Themes** — Curated Light (*Porcelain & Emerald*) and Dark (*Obsidian & Mint*) themes with an instant toggle in the header.
- **Master Power Toggle** — Turn battery monitoring on or off with a single tap, plus live battery gauge, charging source (`AC`, `USB`, `Wireless`), and battery temperature.
- **Built-in Alert Preview** — Test your notification or full-screen alarm immediately without waiting for your battery to charge.
- **Smart Options** — Toggle vibration and optionally restrict alerts to trigger only while plugged into a charger.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Typography:** Space Grotesk & Plus Jakarta Sans (bundled locally)
- **Persistence:** Jetpack DataStore Preferences
- **Architecture:** MVVM (`ViewModel` + `StateFlow`)
- **Monitoring & Alerts:** `ACTION_BATTERY_CHANGED`, `ACTION_POWER_CONNECTED` / `ACTION_POWER_DISCONNECTED`, `AlarmManager`, `MediaPlayer`, and a lock-screen `AlarmActivity`
- **Minimum SDK:** Android 7.0 (API 24) • **Target SDK:** API 36

---

## Permissions

ChargeGuard uses only the minimal permissions required for battery alerts:

| Permission | Why it's needed |
| :--- | :--- |
| `POST_NOTIFICATIONS` | Show charge-reached alerts on Android 13+. |
| `USE_FULL_SCREEN_INTENT` | Display the full-screen alarm dismissal screen when the alarm rings while locked. |
| `VIBRATE` | Optional vibration feedback when an alert triggers. |
| `WAKE_LOCK` | Keep alarm audio playing reliably while the screen is off. |

*Note: Standard non-rooted Android apps cannot physically cut off hardware charging power. ChargeGuard notifies or wakes you so you can unplug your device at your preferred level.*

---

## Building from Source

1. Clone this repository:
   ```bash
   git clone <your-repo-url>
   cd ChargeGuard
   ```
2. Open the project in **Android Studio** (or build via Gradle):
   ```bash
   gradle :app:assembleDebug
   ```
3. Run unit tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```

---

## Contributing

Since this is a vibe-coded project, issues, feature ideas, and pull requests are welcome! Feel free to fork it, tweak the UI or behavior, and make it your own.
