# Trackd

**Your media backlog, right on your home screen.**

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![No AndroidX](https://img.shields.io/badge/AndroidX-none-161618)](#architecture)
[![Release APK](https://img.shields.io/badge/release%20APK-~96%20KB-F2F2F2)](#build)
[![License](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

**[Português (BR)](README.md) · English**

Trackd is a native, **100% offline** Android app to track what you're enjoying right now —
books, games and series — with an **interactive home-screen widget** to
adjust progress without opening the app.

---

## Table of contents

- [Highlights](#highlights)
- [Features](#features)
  - [App](#app)
  - [Progress rules](#progress-rules)
  - [Widget](#widget)
  - [Per-widget customization](#per-widget-customization)
  - [Languages](#languages)
- [Privacy and footprint](#privacy-and-footprint)
- [Architecture](#architecture)
- [Repository layout](#repository-layout)
- [Build](#build)
- [Tests and quality](#tests-and-quality)
- [Install and signing](#install-and-signing)
- [Known limitations](#known-limitations)
- [License](#license)

---

## Highlights

- **Truly offline**: no login, cloud, ads, APIs or internet permission.
- **No runtime dependencies**: just Kotlin + the Android SDK (Views/XML, `SQLiteOpenHelper`,
  `SharedPreferences`, `RemoteViews`). No AndroidX, Compose, Room, Hilt or Coil.
- **Interactive, adaptive widget**: 1 full-row column or 2 to 4 cover-first compact grid
  columns, plus a per-category summary, with `−/+` buttons that write straight to the database.
- **Per-widget customization**: 6 ready-made styles, background and accent colors,
  transparency and text tone, with a live preview.
- **Dark look**: near-black/gray app with white text and a matching adaptive icon.
- **Tiny**: R8 release APK around **96 KB**.
- **Bilingual**: Portuguese (default) and English.

## Features

### App

- **Active / Backlog / Completed**: three filters on the main screen with covers, title,
  subtitle (category + progress) and progress bar.
- **Manual catalog**: title, category (3 fixed), progress unit, total, current progress,
  `−/+` step and an optional cover.
- **Categories**: Books (`pages`), Games (`minutes`) and Series (`episodes`). Any category
  can also use `percentage`.
- **Migration from v1.0.0**: on upgrade, items in the old Movies and Podcasts categories are
  deleted from the database (schema v2) together with their covers.
- **Covers**: picked from the gallery through the system picker (no storage permission),
  center-cropped to 3:4 and saved as a 384×512 PNG with rounded corners under
  `filesDir/covers`. Without a cover, the app draws a placeholder with the title's initial
  and the category color.
- **Status actions**: start now, complete, move to backlog, reopen in backlog (progress 0)
  and delete (also removes the cover).

### Progress rules

| Rule | Behavior |
|---|---|
| Active limit | At most **4**. Creating or starting a 5th item moves it to the backlog and the app warns you. |
| Percentage | **Floored**; only reaches 100% when `current >= total`. |
| `−/+` buttons | Apply the item's step (`current ± step`), always clamped between `0` and the total. |
| 100% | The item **stays active** until you tap "Complete". |
| Reopen | Goes back to the backlog with progress `0`. |

The rules live in `ProgressRules`, a plain Kotlin object with no Android APIs, covered by JVM
tests.

### Widget

- Shows the active count, an empty state and a footer with active items per category
  (Books, Games and Series).
- **Responsive layout** (`WidgetRenderer.planFor`):
  - **1 column**: full rows with cover, title, subtitle, bar and `−/+` buttons.
  - **2 to 4 columns**: compact grid where the **cover is the star**; the title disappears on
    narrow columns, the bar becomes a thin version next to the percentage and, on even
    narrower cells, only the percentage remains. The header is hidden when that frees room
    for one more grid row (e.g. all 4 active items in 2×2 on a 2×2 widget).
  - The footer only appears when there is height to spare; the counter always shows the total
    number of active items.
- **Adaptive**: columns, rows, header and footer depend on available width and height
  (resizable horizontally and vertically). With unknown size it shows every item in 1 column.
- **Interactive without opening the app**:
  - `−/+` adjust progress directly in SQLite and refresh the widget;
  - tapping a row or cell opens that item's form;
  - `+` opens quick add and the palette opens customization for that widget (when the header
    is visible).
- **Multi-widget**: each widget keeps its own configuration keyed by `appWidgetId`.

### Per-widget customization

Stored per `appWidgetId` in `SharedPreferences`:

- **6 presets**: Wine (default, `#4B1018` / `#F6C6C0`), Graphite (`#1E1F22` / `#9AD1FF`),
  Blue (`#10233F` / `#8FC7FF`), Green (`#173327` / `#A8E6B8`), Rosé (`#F3D7D6` / `#9C3D58`)
  and Paper (`#F3EFE7` / `#2F5D50`).
- **Background and accent colors**: quick swatches plus a custom HSV picker with a hex field.
- **Transparency**: 0% to 100%, applied as alpha only (no blur).
- **Text**: Auto (computed contrast), Light or Dark.
- **Live preview**: the configuration screen renders the widget with the same `WidgetRenderer`
  as the real widget; when there are no active items yet it uses sample items.

### Languages

- Every visible string (app and widget) comes from string resources.
- **Portuguese (pt-BR)** is the default in `app/src/main/res/values/strings.xml`.
- **English** lives in `app/src/main/res/values-en/strings.xml`.
- The system picks by device language; any other language falls back to Portuguese.
- Changing the system language re-renders widgets (`ACTION_LOCALE_CHANGED`).
- To add a language, create `app/src/main/res/values-<code>/strings.xml` with the same
  110 keys.

## Privacy and footprint

| Item | Setting |
|---|---|
| Permissions | None — not even `INTERNET` |
| Cloud backup | Off (`allowBackup=false`, `fullBackupContent=false`) |
| Device-to-device transfer | Blocked via `res/xml/data_extraction_rules.xml` |
| Account / login | None |
| Runtime libraries | None beyond the Kotlin stdlib |
| Data | Local SQLite (`trackd.db`), covers under `filesDir/covers`, local preferences |

## Architecture

```
Activities / widget receivers ──► AppGraph (TrackdApp)
                                  single IO executor ("trackd-io") + main Handler
                                  repository · coverStore
                                        │
                 ┌──────────────────────┴──────────────────────┐
                 ▼                                             ▼
        TrackdRepository                               CoverStore
        single write path                             3:4 PNGs, LRU, placeholders
                 │
        ┌────────┴─────────┐
        ▼                  ▼
  TrackdDbHelper      WidgetUpdater ──► WidgetRenderer ──► RemoteViews
  SQLite              (all widgets)     WidgetBitmaps
                                        WidgetConfigStore (per-widget theme)
```

**Design decisions**

- **Minimal stack**: Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, `compileSdk`/`targetSdk` 35,
  `minSdk` 26, Java 17. No AndroidX — even rotation and edge-to-edge are handled with SDK APIs
  (`Ui.edgeToEdge`).
- **Single write path**: every mutation goes through `TrackdRepository`, which runs on the
  single IO thread and triggers a widget refresh after each change.
- **Widget without heavy XML**: background, tiles, buttons, circles and progress bar are small
  bitmaps generated by `WidgetBitmaps`; rows and grids are added dynamically via
  `removeAllViews`/`addView` (`widget_row.xml` for 1 column, `widget_grid_row.xml` with 4 fixed
  cells for 2–4 columns). Covers are 120×160 px in rows and 84×112 px in the grid.
- **Widget text in `dp`**: row (50 dp), grid row (44 dp) and footer (38 dp) heights are fixed,
  so `dp` keeps text from clipping under large system fonts.
- **App theme**: palette in `values/colors.xml` (near-black/gray with white text) and the same
  scheme in the adaptive icon. The widget keeps its own customizable presets.
- **Per-widget theme**: `WidgetTheme.kt` holds presets and color/contrast math
  (`ThemeResolver`), shared by the widget and its live preview.
- **R8 + shrinkResources** strip unused code from the release build.

## Repository layout

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/jonn/trackd/
│       │   │   ├── TrackdApp.kt              Application + AppGraph
│       │   │   ├── data/                     Models, ProgressRules, DB, repository, covers
│       │   │   ├── theme/WidgetTheme.kt      Presets and color/contrast math
│       │   │   ├── ui/                       Activities, adapter, color picker, ItemText, insets
│       │   │   └── widget/                   Provider, receiver, renderer, bitmaps, updater, store
│       │   └── res/                          Layouts, drawables, values (pt), values-en, xml
│       └── test/java/com/jonn/trackd/        ProgressRulesTest, WidgetThemeTest, WidgetRendererLayoutTest
├── gradle/wrapper/                           Gradle 8.9
├── build.gradle.kts · settings.gradle.kts · gradle.properties
├── .gitattributes · .gitignore
├── LICENSE                                   MIT
├── README.md                                 Portuguese README
└── README.en.md                              This file
```

See the Portuguese [README](README.md#estrutura-do-repositório) for the annotated tree with
every file.

## Build

**Requirements**

- JDK 17
- Android SDK with `platforms;android-35` and `build-tools;35.0.0`
- SDK path in `local.properties` (not versioned):
  `sdk.dir=C\:\\Users\\<user>\\AppData\\Local\\Android\\Sdk`

**Commands**

```powershell
# Windows (PowerShell) — adjust paths if needed
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot'

.\gradlew.bat assembleDebug          # installable debug APK
.\gradlew.bat testDebugUnitTest      # JVM tests
.\gradlew.bat assembleRelease        # release with R8 + shrinkResources
.\gradlew.bat lintDebug              # lint report
```

On Linux/macOS use `./gradlew` with the same task names.

**Outputs**

| Variant | File | Approx. size | Notes |
|---|---|---|---|
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | ~1.0 MB | Signed with the debug key; installable |
| Release | `app/build/outputs/apk/release/app-release-unsigned.apk` | ~96 KB | **Unsigned**; sign before installing |

## Tests and quality

**20 JVM tests** (JUnit 4), all passing:

| Suite | Tests | Coverage |
|---|---|---|
| `ProgressRulesTest` | 6 | Floored percentage and 100% exception, clamped step, duration, subtitles per unit in pt and en, validation errors |
| `WidgetThemeTest` | 6 | Auto text contrast, transparency, manual tone, color on accent, color math |
| `WidgetRendererLayoutTest` | 8 | 1–4 columns, compact header on tight grids, footer visibility, title/bar cut-off by cell width |

- `lintDebug`: **0 errors** (remaining warnings are cosmetic).
- The release APK was inspected with `aapt2`/`dexdump`: no permissions, R8-kept components,
  `onReceive`/`onUpdate`/`onCreate` present, locales `pt` + `en`.

## Install and signing

**Debug** (already signed):

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**Release**: the generated APK is unsigned. Sign it with your key before installing:

```powershell
$bt = "$env:ANDROID_HOME\build-tools\35.0.0"
& "$bt\zipalign.exe" -p -f 4 app-release-unsigned.apk app-release-aligned.apk
& "$bt\apksigner.bat" sign --ks my-key.jks --out app-release.apk app-release-aligned.apk
adb install -r app-release.apk
```

To have Gradle produce a signed release, configure `signingConfigs` in
`app/build.gradle.kts` (never commit the `.jks` or passwords).

## Known limitations

- **Not validated on a device/emulator in this environment**: no device was connected and no
  emulator was installed. Debug/release builds, JVM tests, lint and APK inspection were
  verified. Manual checks still recommended: add/resize the widget in the launcher, `−/+`
  taps, cover picker and color picker.
- Movies and Podcasts items created in v1.0.0 are deleted when upgrading to v1.0.1 (no backup,
  by privacy design).
- The form keeps typed input across rotation (`configChanges`); if the process is killed in
  the background, unsaved edits are lost.
- UI is only in Portuguese (pt-BR) and English (en).
- Covers come only from the gallery (3:4 center crop); no online search.
- No export/import or backup — by design.
- The custom color picker is HSV + hex (no third-party palette).

## License

Released under the **MIT License**. See [LICENSE](LICENSE).
