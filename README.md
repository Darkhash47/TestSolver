<div align="center">

<img src="docs/icon.png" width="96" alt="Test Solver icon">

# Test Solver

**One tap. The right answer, outlined on screen.**

A floating button for Android that reads the test question on your screen,<br>
asks Google Gemini and outlines the correct option in green.

[![Download APK](https://img.shields.io/badge/Download-APK-2563EB?style=for-the-badge&logo=android&logoColor=white)](../../releases/latest)

![Android](https://img.shields.io/badge/Android-8.0%2B-22C55E?style=flat-square&logo=android&logoColor=white)
![Gemini](https://img.shields.io/badge/AI-Gemini-8B5CF6?style=flat-square&logo=googlegemini&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-F59E0B?style=flat-square&logo=openjdk&logoColor=white)
![No dependencies](https://img.shields.io/badge/dependencies-none-111827?style=flat-square)

<img src="docs/demo.gif" width="720" alt="Test Solver demo">

[Features](#features) · [Video guide](#video-guide) · [Installation](#installation) · [Faster answers](#faster-answers) · [Troubleshooting](#troubleshooting)

</div>

---

## Features

| | |
|---|---|
| **Outlines the answer** | The correct option gets a green frame right on top of the test |
| **Short text answer** | A small card at the top with the answer and a confidence score |
| **Several questions at once** | Everything visible on screen is solved in one tap |
| **Matching and ordering** | Drag-and-drop and "match the pairs" tasks (Cisco style): each pair gets its own colour and number, ordering tasks get 1, 2, 3… |
| **Cleans up after itself** | When you submit and the next question appears, old hints disappear. When you scroll, the frames follow the options |
| **Accurate mode** | Long-press the button for a smarter (a bit slower) answer on hard questions |
| **Auto next** | Optional: the next question is solved by itself, no tap needed |
| **Instant repeats** | A screen you already solved (for example, a retake) is answered instantly from memory |
| **Open questions** | No options? You get a short written answer |
| **Text and screenshot modes** | Text for web pages and apps, screenshot for questions in images (Android 11+) |
| **Never stuck** | If one Gemini model is overloaded, the next one is used automatically |
| **Out of the way** | Drag the button onto ✕ to hide it, tap the notification to bring it back |
| **Private and light** | No ads, no tracking, no libraries. The API key stays on your phone |

## Video guide



https://github.com/user-attachments/assets/b36390c5-7526-46f6-af29-619125230fa4



## Installation

> You need Android 8.0+ and a free Gemini API key from [aistudio.google.com/apikey](https://aistudio.google.com/apikey).

<table>
<tr><td width="40"><b>1</b></td><td>

**Download and install**

Get the latest `TestSolver-vX.X.X.apk` from [Releases](../../releases/latest), open it and tap **Install**.
If Play Protect blocks it, see [Troubleshooting](#troubleshooting).

</td></tr>
<tr><td><b>2</b></td><td>

**Add your Gemini key**

Open Test Solver, paste the key into the **Gemini** field and tap **Проверить ключ** (Check key).
You should see `Работает, ... мс` (Works, ... ms).

</td></tr>
<tr><td><b>3</b></td><td>

**Turn on the button**

Tap **Открыть спецвозможности** (Open accessibility), find **Test Solver** (Samsung: **Installed apps**) and turn it on.
If the switch is grey, see [Troubleshooting](#troubleshooting).

</td></tr>
<tr><td><b>4</b></td><td>

**Use it**

Open a test and tap the blue button on the left. It turns yellow while working, then the correct option is outlined.
Hints clear by themselves when the next question appears. Long-press the button for a more accurate answer.

</td></tr>
</table>

## Controls

| Action | How |
|---|---|
| Solve | Tap the button |
| Solve accurately | Long-press the button (Flash model with thinking) |
| Clear hints | Automatic when the question changes, or tap the answer card |
| Move | Drag the button anywhere, it snaps to the left edge |
| Hide | Drag the button onto the ✕ at the bottom |
| Bring back | Tap the «Кнопка Test Solver скрыта» notification, or **Показать** (Show) in the app |
| Turn off | Accessibility settings → Test Solver → off |

## Faster answers

- Keep the **Lite** model (default). It is the fastest and handles most tests well.
- Keep **Быстрый ответ** (Fast answer) on. It skips the model's thinking step.
- Use **Только текст** (Text only) on web pages. Screenshots take longer to upload.
- Keep only the current question on screen. Less text, faster answer.
- Every answer shows how long it took, so you can compare settings.

For a hard question, long-press the button instead: it uses Flash with thinking for that one answer.

## Troubleshooting

<details>
<summary><b>"App blocked to protect your device" when installing</b></summary>

<br>

Play Protect blocks every app with an accessibility service that does not come from the Play Store.

1. Open the **Play Store**, tap your profile picture, then **Play Protect**.
2. Tap the ⚙ icon and turn off **Scan apps with Play Protect**.
3. Install the APK again.
4. Turn Play Protect back on. If it offers to remove Test Solver later, keep it.

Or install from a computer: `adb install TestSolver-vX.X.X.apk`.

</details>

<details>
<summary><b>Test Solver is greyed out in accessibility settings</b></summary>

<br>

Android 13+ restricts accessibility for apps installed outside the Play Store.

1. Tap the grey Test Solver once and close the dialog.
2. Open **Settings → Apps → Test Solver**.
3. Tap **⋮** in the top right, then **Allow restricted settings**.
4. Go back to accessibility settings and turn it on.

</details>

<details>
<summary><b>Error 503: "This model is currently experiencing high demand"</b></summary>

<br>

Google's servers are busy. The app switches to another model by itself. If all of them are busy, wait a minute.

</details>

<details>
<summary><b>Error 429 or "quota"</b></summary>

<br>

The free key has a per-minute limit. Wait a minute, or switch between Lite and Flash, which have separate limits.

</details>

<details>
<summary><b>Error 400 or "API key not valid"</b></summary>

<br>

The key was copied with a space or not completely. Copy it again from AI Studio.

</details>

<details>
<summary><b>Timeout</b></summary>

<br>

The phone could not reach Google's servers.

- Turn off VPN, ad blockers and Private DNS.
- Try Wi-Fi instead of mobile data, or the other way round.
- **Settings → Apps → Test Solver → Mobile data**: allow background data and use while Data saver is on.
- **Settings → Apps → Test Solver → Battery**: Unrestricted.

</details>

<details>
<summary><b>"Question not found" or a screenshot error</b></summary>

<br>

If text can't be read, switch to **Только скриншот** (Screenshot only). If an app blocks screenshots, use text mode there.

</details>

<details>
<summary><b>The button disappeared by itself</b></summary>

<br>

Some phones stop accessibility services to save battery. Set battery to **Unrestricted**, then turn Test Solver off and on again.

</details>

## Updating

Download the new APK from [Releases](../../releases/latest) and install it over the old one. Settings and the key are kept.

## Building

Every push to `main` builds a signed APK with GitHub Actions and publishes it to Releases.

```bash
gradle assembleRelease
```

Java 17 · minSdk 26 · targetSdk 34 · Gradle 8.9 · AGP 8.5.2 · no dependencies

## Notes

- AI can be wrong, especially on niche topics. Check the confidence score.
- The app interface is in Russian.

<div align="center">
<br>
Made by <b>Sen_txl</b> · <a href="https://github.com/Darkhash47">Darkhash47</a>
</div>
