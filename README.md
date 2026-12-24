<img src="docs/banner.png" width="100%" alt="Test Solver">

<div align="center">

[![Download APK](https://img.shields.io/badge/DOWNLOAD_APK-2340FF?style=for-the-badge&logoColor=white)](../../releases/latest)
&nbsp;
[![Guide](https://img.shields.io/badge/HOW_TO_SET_UP-0B0B10?style=for-the-badge)](#installation)

![Android](https://img.shields.io/badge/Android-8.0%2B-0B0B10?style=flat-square&logo=android&logoColor=34D399)
![Gemini](https://img.shields.io/badge/AI-Gemini-0B0B10?style=flat-square&logo=googlegemini&logoColor=6F8BFF)
![Languages](https://img.shields.io/badge/UI-RU%20%2F%20EN-0B0B10?style=flat-square)
![License](https://img.shields.io/badge/source-open-0B0B10?style=flat-square)

**A floating button for Android that reads the test on your screen, asks Google Gemini<br>and outlines the right answer or types it in for you. One tap, about a second and a half.**

`[ FEATURES ]` · `[ TASKS ]` · `[ VIDEO ]` · `[ INSTALL ]` · `[ CONTROLS ]` · `[ TROUBLESHOOTING ]`

</div>

<br>

<table>
<tr>
<td width="33%" align="center"><img src="docs/demo.gif" width="100%" alt="One tap"><br><code>[ 01 · ONE TAP ]</code></td>
<td width="33%" align="center"><img src="docs/fillin.gif" width="100%" alt="Fill in"><br><code>[ 02 · FILL IN ]</code></td>
<td width="33%" align="center"><img src="docs/matching.gif" width="100%" alt="Matching"><br><code>[ 03 · MATCHING ]</code></td>
</tr>
</table>

## Features

| | |
|:--|:--|
| **↳ Outlined answer** | The right option gets a green frame right on top of the test |
| **↳ Answer card** | The answer as text with a confidence score and the time it took |
| **↳ Fill-in answers** | Text fields, blanks in a sentence and dropdowns: the answer is shown on the field and typed in for you |
| **↳ Auto fill** | Optional: tick the right options and drag the pairs automatically. Submit is always up to you |
| **↳ Matching and ordering** | Drag-and-drop and "match the pairs" tasks: each pair gets its own colour and number, ordering tasks get 1, 2, 3 |
| **↳ Several questions at once** | Everything visible on screen is solved in one tap |
| **↳ Cleans up after itself** | Submit, and the old hints disappear. Scroll, and the frames follow the options |
| **↳ Accurate mode** | Long press for a smarter answer on hard questions |
| **↳ Auto next** | Optional: the next question is solved by itself |
| **↳ Instant repeats** | A screen you already solved (for example, a retake) is answered from memory |
| **↳ Never stuck** | If a Gemini model is overloaded or retired, the app switches to another one |
| **↳ Out of the way** | Drag the button onto ✕ to hide it, tap the notification to bring it back |
| **↳ Russian and English** | Switch the language in the top right corner of the app |
| **↳ Private and light** | No ads, no tracking, no libraries. Your key stays on your phone |

## The app

<img src="docs/screens.png" width="100%" alt="Home, Settings and Guide screens">

Three tabs: **Home** (status, key, quick tips and your stats), **Settings** (model, auto fill, reading mode, answers, button, language) and **Guide** (task types, setup with one-tap shortcuts, controls, troubleshooting).

## Video


https://github.com/user-attachments/assets/933d8109-0c36-476c-9583-baf31d5bd856


## Supported tasks

| Task | What you get |
|:--|:--|
| Single choice, True/False | Green frame on the right option |
| Multiple choice | Frames on every right option |
| Fill in the blank, short answer | Answer drawn on the field and typed in |
| Several blanks in one text | Each field gets its own answer |
| Dropdown | The right item is picked in the list |
| Matching, drag and drop | Pairs with the same colour and number, optional auto drag |
| Ordering | Numbers 1, 2, 3 on the items |
| Grid (rows × columns) | An answer in every row |
| Image hotspot | Frame on the right spot (screenshot mode) |
| Essay | 3-6 sentences typed into the field |
| Problems and maths | The number in the exact format the task expects |

## Installation

> You need Android 8.0+ and a free Gemini API key from [aistudio.google.com/apikey](https://aistudio.google.com/apikey).

| | Step | Details |
|:-:|:--|:--|
| `01` | **Install the APK** | Download the latest version from [Releases](../../releases/latest) and open it. If Play Protect blocks it, see [Troubleshooting](#troubleshooting) |
| `02` | **Add your key** | Open Test Solver, paste the key on the **Home** tab and tap **Check key**. You should see `Works, ... ms` |
| `03` | **Turn on the button** | Tap **Open accessibility**, find **Test Solver** (Samsung: **Installed apps**) and turn it on |
| `04` | **Use it** | Open a test and tap the blue button on the left. It turns yellow while working, then the answer is outlined |

The **Guide** tab inside the app has the same steps with buttons that open the right screens for you.

## Controls

| Action | Result |
|:--|:--|
| Tap the button | Fast answer |
| Long press | Accurate answer (smarter model with thinking) |
| Drag | Move the button, it snaps to the left edge |
| Drag onto ✕ | Hide the button |
| Tap the notification | Bring the button back |
| Tap the answer card | Clear the hints (they also clear by themselves on the next question) |

## Faster answers

- Keep the **Lite** model (default). It is the fastest and handles most tests.
- Keep **Fast answer** on. It skips the model's thinking step.
- Use **Text** mode on web pages. Screenshots take longer to upload.
- Keep only the current question on screen.
- For a hard question, long-press the button instead of switching models.

## Troubleshooting

<details>
<summary><b>"App blocked to protect your device" when installing</b></summary>
<br>

Play Protect blocks every app with an accessibility service that does not come from the Play Store.

1. Open the **Play Store**, tap your profile picture, then **Play Protect**.
2. Tap ⚙ and turn off **Scan apps with Play Protect**.
3. Install the APK again, then turn Play Protect back on.

Or install from a computer: `adb install TestSolver-vX.X.X.apk`.
</details>

<details>
<summary><b>Test Solver is greyed out in Accessibility</b></summary>
<br>

1. Tap the grey Test Solver once and close the dialog.
2. Open **Settings → Apps → Test Solver**.
3. Tap **⋮** in the top right, then **Allow restricted settings**.
4. Go back to Accessibility and turn it on.
</details>

<details>
<summary><b>Error 503, "model is experiencing high demand"</b></summary>
<br>

Google's servers are busy. The app tries other models by itself. If all of them are busy, wait a minute.
</details>

<details>
<summary><b>Error 429, quota</b></summary>
<br>

The free key has a per-minute limit. Wait a minute, or switch between Lite and Flash.
</details>

<details>
<summary><b>Error 400, "API key not valid"</b></summary>
<br>

The key was copied with a space or not completely. Copy it again from AI Studio.
</details>

<details>
<summary><b>Timeout</b></summary>
<br>

- Turn off VPN, ad blockers and Private DNS.
- **Settings → Apps → Test Solver → Mobile data**: allow background data.
- **Settings → Apps → Test Solver → Battery**: Unrestricted.
</details>

<details>
<summary><b>"No question found" or a screenshot error</b></summary>
<br>

Switch to **Screenshot** mode in Settings. If an app blocks screenshots, use **Text** mode there.
</details>

<details>
<summary><b>The button disappeared</b></summary>
<br>

The phone stopped the service to save battery. Set battery to **Unrestricted** and turn Test Solver on again.
</details>

## Updating

Download the new APK from [Releases](../../releases/latest) and install it over the old one. Your key and settings are kept.

## Building

Every push to `main` builds a signed APK with GitHub Actions and publishes it to Releases.

```bash
gradle assembleRelease
```

`Java 17` · `minSdk 26` · `targetSdk 34` · `Gradle 8.9` · `AGP 8.5.2` · `no dependencies`

<br>

<div align="center">

<img src="docs/icon.png" width="64" alt="">

**Test Solver** by **Sen_txl** · [Darkhash47](https://github.com/Darkhash47)

<sub>AI can be wrong. Check the confidence score.</sub>

</div>
