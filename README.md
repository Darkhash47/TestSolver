# Test Solver

A small Android app that adds a floating button to the left edge of the screen. Tap it on any test or quiz, and it reads the question, asks Google Gemini, and outlines the correct option in green. The answer is also shown as text at the top of the screen.

Author: Sen_txl ([Darkhash47](https://github.com/Darkhash47))

![Test Solver in action](docs/demo.png)

## Features

- Outlines the correct option right on top of the test, plus a short text answer with a confidence score
- Solves several questions at once if they are all visible
- Open questions (no options) get a short text answer
- Text mode for web pages and apps, screenshot mode for questions in images (Android 11+)
- Falls back to another Gemini model automatically if one is overloaded
- Hide the button in one move: drag it onto the ✕ at the bottom of the screen
- No ads, no tracking, no third-party libraries. Your API key stays on the phone

## Requirements

- Android 8.0 or newer (screenshot mode needs Android 11+)
- A free Gemini API key from [aistudio.google.com/apikey](https://aistudio.google.com/apikey)
- Internet connection

## Installation

### 1. Download the APK

Open [Releases](../../releases) and download the latest `TestSolver-vX.X.X.apk`.

### 2. Install it

Open the downloaded file and tap **Install**.

If Google Play Protect says **"App blocked to protect your device"**, see [Troubleshooting](#troubleshooting). This happens because the app uses an accessibility service, and Play Protect blocks every such app that does not come from the Play Store.

### 3. Add your Gemini key

1. Open Test Solver.
2. Paste your API key into the **Gemini** field.
3. Tap **Проверить ключ** (Check key). You should see `Работает, ... мс` (Works, ... ms).

### 4. Turn on the button

1. Tap **Открыть спецвозможности** (Open accessibility settings).
2. Find **Test Solver** (on Samsung it is under **Installed apps**) and turn it on.

If the switch is greyed out, see [Troubleshooting](#troubleshooting).

### 5. Use it

1. Open a test.
2. Tap the blue button on the left. It turns yellow while it is working.
3. The correct option gets a green outline, and the answer appears at the top.
4. Tap the answer box, or long-press the button, to clear the hints.

## Hiding the button

| Action | How |
|---|---|
| Hide quickly | Drag the button down onto the ✕ that appears at the bottom |
| Bring it back | Tap the "Кнопка Test Solver скрыта" (button hidden) notification, or tap **Показать** (Show) in the app |
| Turn it off completely | Accessibility settings → Test Solver → off |
| Move it | Drag it anywhere. It snaps to the left edge |

Tip: in Accessibility settings → Test Solver you can enable a shortcut (for example, holding both volume keys) to turn the service on and off without opening settings.

## Getting answers faster

- Use the **Lite** model (default). It is the fastest and is good enough for most tests.
- Keep **Быстрый ответ** (Fast answer) on. It turns off the model's "thinking" step.
- Use **Только текст** (Text only) mode on web pages. Screenshot mode is slower because the image has to be uploaded.
- Scroll so that only the current question is on screen. Less text means a faster answer.
- The time it took is shown under each answer, so you can compare settings.

Switch to **Flash** if you need better accuracy on harder questions.

## Troubleshooting

**"App blocked to protect your device" during install**

1. Open the **Play Store**, tap your profile picture, then **Play Protect**.
2. Tap the gear icon and turn off **Scan apps with Play Protect**.
3. Install the APK again.
4. Turn Play Protect back on afterwards. If it offers to remove Test Solver later, choose to keep it.

Alternative: install from a computer with `adb install TestSolver-vX.X.X.apk`. Play Protect does not block USB installs.

**Test Solver is greyed out in accessibility settings**

Android 13+ restricts accessibility for apps installed outside the Play Store.

1. Tap the greyed-out Test Solver once and close the dialog.
2. Go to **Settings → Apps → Test Solver**.
3. Tap **⋮** in the top right, then **Allow restricted settings**, and confirm.
4. Go back to accessibility settings and turn Test Solver on.

**Error 503: "This model is currently experiencing high demand"**

Google's servers are busy. The app tries other models automatically. If every model is busy, wait a minute and try again.

**Error 429 / quota**

The free key has a per-minute limit. Wait a minute, or switch between Lite and Flash (they have separate limits).

**Error 400 / "API key not valid"**

The key was copied incompletely or with a space. Copy it again from AI Studio.

**Timeout**

The phone could not reach Google's servers.

- Turn off VPN, ad blockers and Private DNS.
- Try switching between Wi-Fi and mobile data.
- Settings → Apps → Test Solver → **Mobile data**: allow background data and data usage while Data saver is on.
- Settings → Apps → Test Solver → **Battery**: set to Unrestricted.

**"Question not found on screen"**

The app could not read text on this page. Switch to **Только скриншот** (Screenshot only) mode.

**Screenshot error**

Some apps block screenshots. Use text mode there.

**The button disappeared**

Samsung and other phones sometimes stop accessibility services to save battery. Set battery to Unrestricted (see Timeout above), then turn Test Solver off and on again in accessibility settings.

## Updating

Download the new APK from Releases and install it over the old one. Your settings and key are kept. Each new version is signed with the same key, so no uninstall is needed.

## Building

Every push to `main` builds the APK with GitHub Actions and publishes it to Releases.

To build locally:

```bash
gradle assembleRelease
```

Java 17, minSdk 26, targetSdk 34, Gradle 8.9, AGP 8.5.2, no dependencies.

## Limitations

- Needs internet.
- AI can be wrong, especially on niche topics. Check the confidence score.
- Some apps block screenshots, so only text mode works there.
- The app interface is in Russian.
