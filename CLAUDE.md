# Nimbus — project context for Claude

Native Android weather app (Kotlin, Jetpack Compose, Glance widgets), styled after the discontinued Dark Sky.
Built in a Claude Code cloud session on 2026-12-20 for Fran. Package `app.nimbus`, applicationId `app.nimbus.weather`, min SDK 26, target/compile 35.

## What the user asked for
- Full running app: current weather + forecast, based on current location, plus search/save other cities.
- Visually very appealing, inspired by Dark Sky. Dark and light mode that follow the phone's system setting.
- Home Screen widgets (Android, Glance).
- Chosen extras: "next hour" precipitation graph, severe weather alerts, air quality/UV/sun/moon cards.
- Widgets: small 2x2, medium 4x2, large 4x4. Default units: metric (°C, km/h), imperial available in Settings.
- Delivery: APK built in the cloud container and sent to the user to sideload.

## Architecture
- `domain/` models (`WeatherBundle`, `Place`...), WMO code -> `Condition`, units, `MoonPhase`, `Summary` (Dark Sky-style sentences), `TimeFormat`.
- `data/` `OpenMeteoApi` (forecast, air quality, geocoding), `AlertsApi` (NWS for US, MeteoAlarm for Europe), `SettingsStore` (DataStore: settings, saved cities, last location), `LocationProvider` (fused location + Geocoder), `WeatherRepository` (file cache, 15 min freshness).
- `ui/` Compose: `home/` (pager of places; `WeatherPage`), `locations/` (search, drag reorder, swipe delete), `settings/`, `components/`, `icons/WeatherIconPainter` (one android.graphics painter used by the app, animated, and by widgets, as bitmaps), `theme/`, `preview/SampleData` (deterministic data for tests).
- `widget/` Glance widgets (`SmallWeatherWidget`, `MediumWeatherWidget`, `LargeWeatherWidget`), `WidgetRefreshWorker` (WorkManager, also posts alert notifications), `WidgetScheduler`.
- Hand-rolled DI in `NimbusApp.kt` (`AppGraph`); no Hilt/Room/Vico. Saved cities are JSON in DataStore; charts are drawn on Canvas.
- Data: Open-Meteo, no API key. No other secrets anywhere.

## Commands
```sh
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk (signed with the debug key, sideloadable)
./gradlew testDebugUnitTest      # unit tests: parsing real captured API responses, summaries, moon phase, units, screenshots
./gradlew recordRoborazziDebug   # re-renders app/screenshots/*.png (screens + widgets, light/dark)
./gradlew lintDebug
```
Needs JDK 17+ and the Android SDK (platform 35, build-tools 35). Create `local.properties` with `sdk.dir=...` (it is git-ignored).

## Build quirks from the cloud container
- `settings.gradle.kts` lists Google's Maven Central mirror first (`maven-central.storage-download.googleapis.com`) because Maven Central redirects to a host the container blocks. On a normal machine you can use plain `mavenCentral()`.
- `app/build.gradle.kts` sets `robolectric.dependency.repo.url` to the same mirror for the same reason; remove it locally if you like.
- Keep the adaptive icon in `res/mipmap-anydpi-v26/` (aapt fails if moved to `mipmap-anydpi`).

## Status
- Done and verified: compiles (debug + release/R8), 25 tests pass, lint has no errors, screenshots reviewed for all screens and widgets in light and dark.
- NOT verified: it has never run on a real device or emulator (no KVM in the container). First on-device check is still to do: location permission flow, widget refresh, notifications, drag-to-reorder.
- Public on GitHub (ffmc/nimbus-weather). `Nimbus.apk` in the repo root is the latest release build; `docs/screenshots/` is the curated gallery used by the README (app/screenshots is generated and git-ignored).

## Known limitations
- Widgets use the last location from when the app was opened; they do not request background location.
- MeteoAlarm warnings are matched to a place by region/area name, so nearby-region warnings can be missed or included. Alerts exist only for the US and MeteoAlarm countries.
- Weather icons for "night" variants are simple (moon crescent + cloud); no radar map (not requested).

## Ideas for next steps
- Test on a phone; tune widget sizes for the user's launcher.
- Per-widget city choice (a Glance configuration activity); currently widgets always show current/last location.
- A radar map layer; widget tap to open the specific city.
