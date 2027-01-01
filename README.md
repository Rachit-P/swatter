# Swatter

[![CI](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml/badge.svg)](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

Swatter helps people who aren't comfortable with phones get rid of the apps that flood an Android phone with pop-up ads and slow it down. Think of a phone that someone else (often kids) has filled with games and junk apps.

<p align="center">
  <img src="docs/screenshot-cleanup.png" alt="Swatter's clean-up screen, titled Which app is troubling your phone? Super Cleaner is at the top in red with three warnings: shows pop-ups over other apps, was on screen 20 seconds ago, hidden from home screen. Below it, Bubble Game uses a lot of space. Each app has a big red Remove button, with Ask for help and Close at the bottom" width="300">
  <img src="docs/screenshot-cleanup-hi.png" alt="The same screen in Hindi" width="300">
</p>

## How it works

1. **One-time setup, by a helper** (a relative, employer or phone shop): install Swatter on the owner's phone, allow *Usage access*, and turn on Swatter's accessibility shortcut ("hold both volume keys").
2. **When pop-ups take over**, the owner holds both volume buttons for 3 seconds. Swatter's clean-up screen opens.
3. The screen lists the downloaded apps. **The ones that were just on screen come first**, the latest at the top, because that is often the app that popped up. The rest follow, newest first. Each has simple warnings:
   - Shows pop-ups over other apps (it has "Display over other apps" permission)
   - Was on screen just now, or how many seconds or minutes ago (up to 15 minutes)
   - Uses a lot of space
   - Hidden from home screen (installed, but no icon)
   - Not from an app store (someone opened a downloaded file to install it)
   - Blocks its own removal (it is a "device admin app", which Android refuses to uninstall)
   - Can read and tap your screen (it is switched on in Accessibility settings, which scam apps ask for)
   - Can read your notifications (it has *Notification access*, which can show it private messages and one-time passwords)
   - Replaced your home screen (it opens in place of the home screen the phone came with)

   Apps with two or more warnings are shown in red. (For a home screen app, "was on screen" doesn't count, because a home screen always was.) Each has a big **Remove** button, which opens Android's own uninstall confirmation. An app that blocks its own removal has **Switch it off first** instead, which opens the phone's list of device admin apps. Once it is off there, the Remove button appears.
4. **Not sure which one?** *Ask for help* opens the phone's share menu with a ready-made message naming the suspicious apps and their warnings, to send to someone the owner trusts. Swatter has no internet access and sends nothing itself.

The app, including the setup screen, is available in English and Hindi.

## Install

There is no Play Store listing yet. To try it:

1. On the phone, open the [latest release](https://github.com/Rachit-P/swatter/releases/latest) and download the `swatter-v….apk` file.
2. Open it. Android will ask you to allow installs from your browser or file app; allow it, then tap **Install**.
3. Open Swatter and follow the setup steps on screen.

To try an unreleased change, download the `swatter-debug-apk` artifact from the latest successful [CI run on `main`](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml?query=branch%3Amain+is%3Asuccess) instead (you need to be signed in to GitHub).

## What Android doesn't allow (by design)

- Android records which app's *screen* was in front, but not pop-ups drawn as a floating window on top of another app. For those, the top app can be the innocent one underneath, so look for the "Shows pop-ups over other apps" warning too.
- Android doesn't always say where an app came from, for example after moving to a new phone. Swatter shows "Not from an app store" only when Android is sure.
- A normal app can't see other apps' memory use or which apps are running, so Swatter uses the signals above instead.
- Some honest apps are device admins too, such as work email or a find-my-phone app, and some need Accessibility access, such as screen readers and password managers. Smartwatch apps need Notification access, and some people choose a different home screen app. One warning alone doesn't mean an app is bad.
- Uninstalling always needs the owner's tap on Android's confirmation dialog.
- The volume-button shortcut needs Android 11 or newer. On older phones, open Swatter from its icon.

## Project layout

- `core/`: plain Kotlin logic that ranks apps and assigns warnings (unit tested on the JVM).
- `app/`: the Android app (Jetpack Compose).
- `.github/dependabot.yml`: weekly update PRs for Gradle dependencies and GitHub Actions.
- `docs/`: the screenshots above, drawn from the real screen by `ReadmeScreenshotTest`, which fails when they no longer match the app.
- `.github/workflows/ci.yml`: builds, runs unit tests, and runs the instrumented tests on Android emulators (API 30, 34 and 35) on every push and pull request.
- `.github/workflows/release.yml`: on a version tag, builds the APK and publishes it on the Releases page.

## Building

```
./gradlew :core:test :app:testDebugUnitTest assembleDebug
./gradlew connectedDebugAndroidTest   # with an emulator or device attached
```

## Releasing

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName` (for example `0.2.0`).
2. Merge to `main`, then tag it: `git tag v0.2.0 && git push origin v0.2.0`.
3. The [release workflow](.github/workflows/release.yml) checks the tag against `versionName`, runs the unit tests and publishes `swatter-v0.2.0.apk` with its SHA-256 on the [Releases](https://github.com/Rachit-P/swatter/releases) page.

To sign releases with your own key, so each release installs over the last one, add the four `SWATTER_*` secrets described at the top of the workflow. Without them it publishes the debug APK and says so in the notes.

## Contributing

Issues and pull requests are welcome. A few things that help:

- **Translations.** Strings live in `app/src/main/res/values/strings.xml`. To add a language, copy it to `values-<code>/strings.xml` (see `values-hi/` for Hindi) and translate every string except `app_name`. Keep the wording short and plain: the people using the clean-up screen are often not comfortable with phones.
- **Logic changes** belong in `core/` where possible, with a unit test next to the existing ones in `core/src/test/`.
- **UI changes** should keep or add an instrumented test in `app/src/androidTest/`. CI runs them on three Android versions. If the clean-up screen looks different, redraw the README screenshots with `./gradlew :app:testDebugUnitTest -PupdateScreenshots`.

Run `./gradlew :core:test :app:testDebugUnitTest assembleDebug` before opening a pull request.

## License

[Apache License 2.0](LICENSE)
