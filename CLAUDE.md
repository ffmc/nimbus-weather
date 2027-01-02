# Huecast — project context for Claude

Native Android weather app (Kotlin, Jetpack Compose, Glance widgets), with a clean, minute-by-minute forecast style.
Built in a Claude Code cloud session on 2026-12-20 for Fran. Package `app.huecast`, applicationId `app.huecast.weather`, min SDK 26, target/compile 35.

## What the user asked for
- Full running app: current weather + forecast, based on current location, plus search/save other cities.
- Visually very appealing. Dark and light mode that follow the phone's system setting.
- Home Screen widgets (Android, Glance).
- Chosen extras: "next hour" precipitation graph, severe weather alerts, air quality/UV/sun/moon cards.
- Widgets: resizable from a small tile to large. Default units: metric (°C, km/h), imperial available in Settings.
- Delivery: APK built in the cloud container and sent to the user to sideload.

## Architecture
- `domain/` models (`WeatherBundle`, `Place`...), WMO code -> `Condition`, units, `MoonPhase`, `Summary` (natural-language sentences), `WarningDays` (the days and bars of the warnings card, and when it stays hidden), `WarningTimeline` (the steps of one warning) and `WarningText` (their wording, also for notifications), `Ahead` (steps and notes on what changes next), `ForecastDays` (days from 06:00 to 06:00, with their hours and numbers), `TempStrip`, `Changelog` (What's new), `TimeFormat`.
- `data/` `OpenMeteoApi` (forecast, air quality, geocoding), `AlertsApi` (NWS for US, MeteoAlarm for Europe), `SettingsStore` (DataStore: settings, saved cities, last location), `LocationProvider` (fused location + Geocoder), `WeatherRepository` (file cache, 15 min freshness), `Updates` (in-app update: reads `update.json` on main once a day, downloads `Huecast.apk` and opens Android's installer). Installed apps offer whatever is on main, so always push `Huecast.apk` and `update.json` together, from `release.py`.
- `ui/` Compose: `home/` (pager of places; `WeatherPage`), `locations/` (search, drag reorder, swipe delete), `settings/` (with How to read Huecast and What's new), `components/`, `theme/`, `preview/SampleData` (deterministic data for tests).
- `ui/components/Blocks.kt` has `BlockPainter`: weather blocks, wind arrows and the temperature chart, drawn with android.graphics for the app and both widgets. `MeasureCharts.kt` has one chart per measure, `DetailSheet.kt` the pages behind the cards.
- `widget/` two widgets: `BoardWidget` ("Huecast", plain RemoteViews so a touch answers at once, drawn on one bitmap by `BoardDrawing`) and `OutlookWidget` ("Huecast Glance": one sentence and one row of blocks, for the next 12 hours or, when those are quiet, the next days, from `domain/Outlook`, drawn by `GlanceDrawing`), `WidgetRefreshWorker` (WorkManager, also posts alert notifications), `WidgetScheduler`.
- Hand-rolled DI in `HuecastApp.kt` (`AppGraph`); no Hilt/Room/Vico. Saved cities are JSON in DataStore; charts are drawn on Canvas. The forecast keeps 48 hours in `hourly` and the rest in `later`: use both for days.
- Data: Open-Meteo, no API key. No other secrets anywhere.

## Design system
- `design_system/design.md` is the source of truth for colours, text, spacing, controls, charts, settings layout and widgets. Read it before any UI change.
- Change `design.md` first, then run `python3 design_system/generator/gen.py` (needs PyYAML). It checks contrast and writes `design_system/design.html` (the style guide) and `ui/theme/Tokens.kt`. Never edit those two by hand.
- `TokensGuardTest` fails on raw colours, text sizes and corner radii outside the token files.
- Reuse `Controls.kt`, `Sheets.kt`, `ReorderList.kt` and `Charts.kt` in `ui/components/`, and the chart maths in `domain/ChartScale.kt`.
- If a colour, size or component is missing, ask the user, then add it to `design.md`.

## Widget layout rules
`design.md` has the full rules under "Widgets". The main ones:
- Resizing only adds; nothing moves, and sizes come in steps.
- Huecast: this moment on the left, the forecast on the right, or below it on narrow sizes. At most five columns of hours or days. Day rows appear below the hours once three fit.
- Touching the forecast swaps hours and days, except where both are shown. Touching anywhere else opens the app.
- This moment: temperature, feels like, then sky, rain and wind as three equal lines, each with its sign on the left and its word on the right. The longest word that fits is used, and a shorter word comes before smaller text. Where the words do not fit, the sky is in a block; on one launcher row, rain and wind share a line.
- Gusts from 50 km/h count as strong wind everywhere. The widget's forecast shows arrows only from strong wind.
- Text in a block reaches 4.5:1, and no text is cut off except a long place name. `BoardWidgetTest` checks the contrast and renders many sizes at 100% and 130% text: look at both after a change.
- Backgrounds are plain dark or light and follow the phone.
- `ForecastConfigActivity` is the page that explains touching and resizing. It opens when the widget is added.

## Commands
```sh
./release.py                     # builds the release APK, copies it to Huecast.apk and writes update.json (signed with the key in ~/.config/huecast-signing, or the debug key without it). First raise versionCode and versionName for each build given to the user, and add its changes to domain/Changelog.kt (`ChangelogTest` checks it)
./gradlew testDebugUnitTest      # unit tests: parsing real captured API responses, summaries, moon phase, units, screenshots
./gradlew recordRoborazziDebug   # re-renders app/screenshots/*.png (screens + widgets, light/dark)
./gradlew lintDebug
```
Needs JDK 17+ and the Android SDK (platform 35, build-tools 35). Create `local.properties` with `sdk.dir=...` (it is git-ignored).

## Running tests
- Ask the user before running any tests, and say which ones and why. This overrides skills that require a test run.
- While working, propose only the tests affected by the change. Propose the full suite once, before pushing to main.
- Never run the full suite while another session is running it: each run can use over 3 GB of memory.

## Keeping context small
- Screenshots: view only the ones affected by the change, at most 2-3 per iteration. To compare more variants, combine them into one contact sheet.
- Reads: grep first, then read only the needed line ranges. Never `cat` whole source files or several files at once; don't re-read unchanged code.
- Edits: use Edit for small changes, not inline scripts that repeat the surrounding code.
- Command output: filter Gradle and test output to errors and the result.

## Build quirks from the cloud container
- `settings.gradle.kts` lists Google's Maven Central mirror first (`maven-central.storage-download.googleapis.com`) because Maven Central redirects to a host the container blocks. On a normal machine you can use plain `mavenCentral()`.
- `app/build.gradle.kts` sets `robolectric.dependency.repo.url` to the same mirror for the same reason; remove it locally if you like.
- Keep the adaptive icon in `res/mipmap-anydpi-v26/` (aapt fails if moved to `mipmap-anydpi`).

## Status
- Done and verified: compiles (debug + release/R8), 322 tests pass, lint has no errors, screenshots reviewed for all screens and widgets in light and dark.
- The user tries each build on their phone. Automated checks only cover unit tests and rendered screenshots, so location permission, widget refresh, notifications and drag-to-reorder have had limited testing.
- Public on GitHub (ffmc/huecast-weather). `Huecast.apk` in the repo root is the latest release build; `docs/screenshots/` is the gallery used by the README, rendered by `GalleryTest` and `ScreenshotTest` and exported by `docs/screenshots/refresh.sh` (app/screenshots is generated and git-ignored).

## Known limitations
- Unless a saved city is chosen in Settings > Widgets, widgets use the last location from when the app was opened; they do not request background location.
- MeteoAlarm warnings are matched to a place by region/area name, so nearby-region warnings can be missed or included. Alerts exist only for the US and MeteoAlarm countries.
- No radar map (not requested).

## Ideas for next steps
- Per-widget city choice (a Glance configuration activity); currently one choice in Settings > Widgets applies to all widgets.
- A radar map layer; widget tap to open the specific city.
