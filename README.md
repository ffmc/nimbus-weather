# Nimbus

A native Android weather app with Home Screen widgets, styled after Dark Sky.

- Current conditions and forecast for your location, plus saved cities (swipe between them)
- Dark Sky–style "next hour" precipitation graph and natural-language summaries
- 24-hour timeline with weather icons, temperature curve and rain bars, 10-day forecast with range bars
- Severe weather alerts (MeteoAlarm in Europe, NWS in the US) with optional notifications
- Air quality, UV, wind, humidity, pressure, visibility, sun arc and moon phase
- Follows the phone's dark/light mode (or force either in Settings)
- Widgets: small (2×2), medium (4×2) and large (4×4), refreshed every 30 min by default

Data: [Open-Meteo](https://open-meteo.com) (forecast, air quality, city search; no API key needed).

## Install

Sideload `Nimbus.apk` (Android 8.0+): open it on your phone and allow "Install unknown apps" when asked.

## Build

Requires JDK 17+ and the Android SDK (platform 35).

```sh
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests
./gradlew recordRoborazziDebug     # screenshots of screens and widgets → app/screenshots/
```

## Layout

- `domain/` models, WMO condition mapping, units, moon phase, summary sentences
- `data/` Open-Meteo, alerts, settings (DataStore), location, repository with file cache
- `ui/` Compose screens (home pager, locations, settings) and components
- `ui/icons/WeatherIconPainter.kt` the weather icons, drawn once and shared by app (animated) and widgets (bitmaps)
- `widget/` Glance widgets, WorkManager refresh and alert notifications
