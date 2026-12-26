# Nimbus — project context for Claude

Native Android weather app (Kotlin, Jetpack Compose, Glance widgets), with a clean, minute-by-minute forecast style.
Built in a Claude Code cloud session on 2026-12-20 for Fran. Package `app.nimbus`, applicationId `app.nimbus.weather`, min SDK 26, target/compile 35.

## What the user asked for
- Full running app: current weather + forecast, based on current location, plus search/save other cities.
- Visually very appealing. Dark and light mode that follow the phone's system setting.
- Home Screen widgets (Android, Glance).
- Chosen extras: "next hour" precipitation graph, severe weather alerts, air quality/UV/sun/moon cards.
- Widgets: small 2x2, medium 4x2, large 4x4. Default units: metric (°C, km/h), imperial available in Settings.
- Delivery: APK built in the cloud container and sent to the user to sideload.

## Architecture
- `domain/` models (`WeatherBundle`, `Place`...), WMO code -> `Condition`, units, `MoonPhase`, `Summary` (natural-language sentences), `TimeFormat`.
- `data/` `OpenMeteoApi` (forecast, air quality, geocoding), `AlertsApi` (NWS for US, MeteoAlarm for Europe), `SettingsStore` (DataStore: settings, saved cities, last location), `LocationProvider` (fused location + Geocoder), `WeatherRepository` (file cache, 15 min freshness).
- `ui/` Compose: `home/` (pager of places; `WeatherPage`), `locations/` (search, drag reorder, swipe delete), `settings/`, `components/`, `icons/WeatherIconPainter` (one android.graphics painter used by the app, animated, and by widgets, as bitmaps), `theme/`, `preview/SampleData` (deterministic data for tests).
- `widget/` Glance widgets: `NimbusWidget` ("Nimbus Hourly"), `DailyWidget` ("Nimbus Daily", same layout code with a day chart) and `OutlookWidget` ("Nimbus Glance": next-12-hours headline from `domain/Outlook`, colour by signal), `WidgetRefreshWorker` (WorkManager, also posts alert notifications), `WidgetScheduler`.
- Hand-rolled DI in `NimbusApp.kt` (`AppGraph`); no Hilt/Room/Vico. Saved cities are JSON in DataStore; charts are drawn on Canvas.
- Data: Open-Meteo, no API key. No other secrets anywhere.

## Widget layout rules
- Priority in the left column, most important first: place and temperature (condition icon to its right, as tall as the digits and level with them), feels like, high and low, wind, rain chance and amount (with room for three rows or fewer, rain replaces wind). Feels like is drawn just below the temperature, as a person icon and the value, without the word. Drop from the end when space runs out; shrink temperature and row heights before dropping rows.
- Day rows below the hourly chart show rain chance, amount and wind, in that order; when width runs out wind goes first, then amount. The high/low bar takes what is left.
- Nimbus Daily's chart starts tomorrow; today is in the block beside or above it. As height grows, that block adds wind right below high and low, then rain, humidity, air quality, sunrise and sunset (with room for one row only, rain). At about 395 dp high the chart moves below a three-column grid of these plus UV.
- Nimbus Hourly and Daily share the same current-conditions block (`CurrentColumn`, `TodayMetrics`). Every metric has its own icon, never two values behind one. Icons line up in columns, rows are evenly spaced, and no text is cut off (a pair that does not fit is split).
- The day chart gets rain bars (day totals, 20 mm full scale) when it is tall enough and a day shown has rain.
- Rain amounts are written above their bars, never on them. No "mod"/"heavy" guide lines or words on the widgets. Bars use the app's rain colour and shape (`precip` in `Theme.kt`), with a lighter tint only on a clear blue sky.
- The last row on the left is always level with the last row of the chart on the right (`TodayMetrics` spaces its rows down to it).
- Rain amounts keep their decimals. Day rows: every row has the umbrella with chance · amount split by a dot, then the wind icon and speed, in fixed columns; low values are greyed, not hidden.
- There is no hourly/daily toggle: they are separate widgets.
- High and low are shown with the thermometer icons, coloured by temperature, not as "H"/"L" text. The condition name is not written out.
- A thin line separates the temperature chart from the rain below it.
- No metric goes between the left column and the hourly/daily chart on the right. That space stays empty.

## Commands
```sh
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk (signed with the debug key, sideloadable)
./gradlew testDebugUnitTest      # unit tests: parsing real captured API responses, summaries, moon phase, units, screenshots
./gradlew recordRoborazziDebug   # re-renders app/screenshots/*.png (screens + widgets, light/dark)
./gradlew lintDebug
```
Needs JDK 17+ and the Android SDK (platform 35, build-tools 35). Create `local.properties` with `sdk.dir=...` (it is git-ignored).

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
- Done and verified: compiles (debug + release/R8), 25 tests pass, lint has no errors, screenshots reviewed for all screens and widgets in light and dark.
- NOT verified: it has never run on a real device or emulator (no KVM in the container). First on-device check is still to do: location permission flow, widget refresh, notifications, drag-to-reorder.
- Public on GitHub (ffmc/nimbus-weather). `Nimbus.apk` in the repo root is the latest release build; `docs/screenshots/` is the curated gallery used by the README (app/screenshots is generated and git-ignored).

## Known limitations
- Unless a saved city is chosen in Settings > Widgets, widgets use the last location from when the app was opened; they do not request background location.
- MeteoAlarm warnings are matched to a place by region/area name, so nearby-region warnings can be missed or included. Alerts exist only for the US and MeteoAlarm countries.
- Weather icons for "night" variants are simple (moon crescent + cloud); no radar map (not requested).

## Ideas for next steps
- Test on a phone; tune widget sizes for the user's launcher.
- Per-widget city choice (a Glance configuration activity); currently one choice in Settings > Widgets applies to all widgets.
- A radar map layer; widget tap to open the specific city.
