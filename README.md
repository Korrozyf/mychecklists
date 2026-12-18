# MyChecklists

[![Android](https://github.com/Korrozyf/mychecklists/actions/workflows/android.yml/badge.svg)](https://github.com/Korrozyf/mychecklists/actions/workflows/android.yml)
[![MIT License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A simple, private checklist app for Android. Checklists stay on your phone: no account, no internet access.

**[Download the latest APK](https://github.com/Korrozyf/mychecklists/releases/latest)** · [Installation guide](docs/INSTALL.md)

## Features

- Create, rename and delete checklists, with an emoji and a colour.
- Add, edit, check and uncheck items. Quick entry keeps the field open for the next item.
- Two sections: items to do at the top, checked items at the bottom (collapsible, with "Uncheck all").
- Sort by creation order, alphabetically, or manually with drag and drop — saved per checklist.
- Swipe to delete with undo.
- Home screen with progress, drag-and-drop ordering and search.
- Duplicate a checklist as a template.
- Share as text, export to a file, import from a file; back up and restore everything.
- Reminders (once, daily, weekly) with notifications.
- Home-screen widget: check items without opening the app.
- English (default) and French, chosen in the app.
- Light, dark or system theme; Material You colours on Android 12+.

Requires Android 8.0 or later.

## Build

Requirements: JDK 17 and the Android SDK (platform 35).

```sh
./gradlew testDebugUnitTest assembleDebug
```

Release builds are signed in CI; see [docs/SIGNING.md](docs/SIGNING.md).

## Continuous integration

Every push runs unit tests, builds the debug and release APKs, runs instrumented UI tests on an Android 14 emulator (screenshots are attached to the run) and a smoke test of the minified, signed release APK.
Pushing a tag `vX.Y.Z` that matches `versionName` publishes a GitHub Release with the APK and the notes of `CHANGELOG.md`.

## Tech

Kotlin, Jetpack Compose (Material 3), kotlinx.serialization, Glance (widget), [Reorderable](https://github.com/Calvin-LL/Reorderable) (drag and drop).

## License

[MIT](LICENSE)
