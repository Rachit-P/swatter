# Swatter

[![CI](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml/badge.svg)](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

Swatter helps people who aren't comfortable with phones get rid of the apps that flood an Android phone with pop-up ads and slow it down. Think of a phone that someone else (often kids) has filled with games and junk apps.

## How it works

1. **One-time setup, by a helper** (a relative, employer or phone shop): install Swatter on the owner's phone, allow *Usage access*, and turn on Swatter's accessibility shortcut ("hold both volume keys").
2. **When pop-ups take over**, the owner holds both volume buttons for 3 seconds. Swatter's clean-up screen opens.
3. The screen lists the downloaded apps, **newest first**, with simple warnings:
   - Shows pop-ups over other apps (it has "Display over other apps" permission)
   - Was open in the last 15 minutes (e.g. when the ads appeared)
   - Uses a lot of space
   - Hidden from home screen (installed, but no icon)

   Apps with two or more warnings are shown in red. Each has a big **Remove** button, which opens Android's own uninstall confirmation.

The app, including the setup screen, is available in English and Hindi.

## Install

There is no Play Store listing yet. To try it:

1. Open the latest successful [CI run on `main`](https://github.com/Rachit-P/swatter/actions/workflows/ci.yml?query=branch%3Amain+is%3Asuccess).
2. Download the `swatter-debug-apk` artifact (you need to be signed in to GitHub) and unzip it.
3. Copy the APK to the phone and open it. Android will ask you to allow installs from that source.
4. Open Swatter and follow the setup steps on screen.

## What Android doesn't allow (by design)

- A normal app can't see other apps' memory use or which apps are running, so Swatter uses the signals above instead.
- Uninstalling always needs the owner's tap on Android's confirmation dialog.
- The volume-button shortcut needs Android 11 or newer. On older phones, open Swatter from its icon.

## Project layout

- `core/`: plain Kotlin logic that ranks apps and assigns warnings (unit tested on the JVM).
- `app/`: the Android app (Jetpack Compose).
- `.github/dependabot.yml`: weekly update PRs for Gradle dependencies and GitHub Actions.
- `.github/workflows/ci.yml`: builds, runs unit tests, and runs the instrumented tests on Android emulators (API 30, 34 and 35) on every push and pull request.

## Building

```
./gradlew :core:test assembleDebug
./gradlew connectedDebugAndroidTest   # with an emulator or device attached
```

## Contributing

Issues and pull requests are welcome. A few things that help:

- **Translations.** Strings live in `app/src/main/res/values/strings.xml`. To add a language, copy it to `values-<code>/strings.xml` (see `values-hi/` for Hindi) and translate every string except `app_name`. Keep the wording short and plain: the people using the clean-up screen are often not comfortable with phones.
- **Logic changes** belong in `core/` where possible, with a unit test next to the existing ones in `core/src/test/`.
- **UI changes** should keep or add an instrumented test in `app/src/androidTest/`. CI runs them on three Android versions.

Run `./gradlew :core:test assembleDebug` before opening a pull request.

## License

[Apache License 2.0](LICENSE)
