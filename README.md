# Nimbus

Made in Porto by Francisco Cardoso.

A free, open-source Android weather app with Home Screen widgets and a minute-by-minute rain forecast. No account, no ads, no API key.

<p>
  <img src="docs/screenshots/home_rainy_dark.png" width="240" alt="Home screen, dark">
  <img src="docs/screenshots/home_clear_day_light.png" width="240" alt="Home screen, light">
  <img src="docs/screenshots/home_clear_night_dark.png" width="240" alt="Home screen, clear night">
</p>

## Features

- **Current weather** for your location, with a one-line summary ("Overcast. 3° warmer than yesterday") and a background that changes with the conditions and time of day.
- **Saved cities.** Search for any city, save it, and swipe between places on the main screen. Reorder them by holding the handle and dragging, remove them by swiping.
- **Next hour:** a graph of rain over the next 60 minutes.
- **Next 24 hours:** weather icons, temperature curve, rain amount bars, chance of rain and wind for each hour.
- **Next 5 or 10 days** as a list with temperature range bars, or as a scrollable line chart of highs and lows (switch with the pill in the card's corner).
- **Severe weather alerts** (US via the National Weather Service, Europe via MeteoAlarm), with optional notifications.
- **Detail cards** for wind, humidity, UV index, air quality, pollen, feels like, precipitation, pressure, visibility, sun and moon. Tap a card for a chart and more numbers.
- **Dark and light mode** that follow the phone, or force either in Settings. The home screen and widgets can use a background that matches the weather, or a plain light/dark one.
- **Choose the forecast model:** Best match (default), ECMWF, NOAA GFS, DWD ICON, Météo-France, UK Met Office or Canada GEM, all served by Open-Meteo. Handy when models disagree about your area.
- **Customisable:** four icon styles, several temperature colour palettes, metric or imperial units, and you can hide or reorder the home screen cards.

<p>
  <img src="docs/screenshots/home_scrolled_dark.png" width="240" alt="Daily forecast and detail cards">
  <img src="docs/screenshots/daily_line_dark.png" width="240" alt="Daily forecast as a line chart">
  <img src="docs/screenshots/sheet_precipitation_dark.png" width="240" alt="Precipitation details">
  <img src="docs/screenshots/sheet_sun_dark.png" width="240" alt="Sun details">
</p>

<p>
  <img src="docs/screenshots/sheet_airquality_dark.png" width="240" alt="Air quality details">
  <img src="docs/screenshots/settings_appearance_dark.png" width="240" alt="Appearance settings">
  <img src="docs/screenshots/settings_home_dark.png" width="240" alt="Home screen card settings">
</p>

## Widgets

Three resizable widgets, whose layouts adapt to their size.

**Nimbus Hourly** shows the current weather and the next hours, plus a list of the coming days with rain and wind when large.

**Nimbus Daily** shows the current weather and the coming days: a line of highs, a line of lows, and the chance of rain. Taller sizes add wind, humidity, air quality, sunrise, sunset and bars for the amount of rain.

Widgets refresh every 30 minutes by default (30 min, 1 hour or 2 hours in Settings), and tapping one opens the app.

**Nimbus Glance** says what is coming in the next 12 hours in one or two lines, and its background colour shows which kind: red for severe official warnings, amber for gusts from 50 km/h, blue for rain, orange for 32° or more, violet for a drop of 6° within 3 hours, and neutral when nothing is coming. It goes from 2x1 to 4x4, where it adds a chart: rain and wind when either is coming, temperature otherwise, or always the one you pick. You choose the alerts and the chart when you add it, and can change them later in Settings > Widgets.

Widgets show your current location (the last one the app saw), or your first saved city if location is off. You can pick a saved city for them instead in Settings > Widgets.

<p>
  <img src="docs/screenshots/widget_small_dark.png" width="150" alt="Small widget">
  <img src="docs/screenshots/widget_medium_dark.png" width="330" alt="Nimbus Hourly">
  <img src="docs/screenshots/widget_medium_daily_dark.png" width="330" alt="Nimbus Daily">
</p>
<p>
  <img src="docs/screenshots/widget_large_dark.png" width="250" alt="Large widget, dark">
  <img src="docs/screenshots/widget_daily_large_dark.png" width="250" alt="Nimbus Daily, large">
  <img src="docs/screenshots/widget_large_light.png" width="250" alt="Large widget, light">
  <img src="docs/screenshots/widget_plain_light.png" width="330" alt="Widget with the plain light background">
</p>

<p>
  <img src="docs/screenshots/outlook_medium_rain_dark.png" width="330" alt="Nimbus Glance, rain coming">
  <img src="docs/screenshots/outlook_large_rain_dark.png" width="250" alt="Nimbus Glance, large, rain and wind chart">
  <img src="docs/screenshots/outlook_large_heat_light.png" width="250" alt="Nimbus Glance, large, temperature chart">
</p>

## Install

Requires Android 8.0 (API 26) or newer.

1. Download [`Nimbus.apk`](Nimbus.apk) on your phone (use the "Download raw file" button on GitHub).
2. Open it. When Android asks, allow installing apps from your browser or file manager ("Install unknown apps").
3. Open Nimbus and allow location access to see your local weather. You can skip it and search for a city instead.
4. For widgets: long-press the Home Screen, choose Widgets, and look for Nimbus.

The APK is signed with a debug key, so it is not on the Play Store and cannot be updated over a Play Store version. To update, install a newer APK over it.

### Permissions

| Permission | Why |
| --- | --- |
| Location | Weather for where you are. Optional. |
| Internet | Fetching forecasts. |
| Notifications | Severe weather alerts. Optional, can be turned off in Settings. |

## Privacy

Nimbus has no account, analytics or ads. Forecasts and city searches go to [Open-Meteo](https://open-meteo.com) (no API key) and alerts to the National Weather Service or MeteoAlarm. Those requests contain the coordinates of the place you are looking at, and your search text when you search for a city. Saved cities and settings stay on the phone.

## Data sources

- Forecast, air quality, pollen and city search: [Open-Meteo](https://open-meteo.com)
- Alerts: [NWS](https://www.weather.gov) (US), [MeteoAlarm](https://meteoalarm.org) (Europe)

## Known limitations

- There is no radar map.
- Alerts exist only for the US and MeteoAlarm countries. MeteoAlarm warnings are matched to a place by region name, so a nearby region's warning can be missed or included.
- Widgets use the last location from when the app was opened and do not request background location. A city chosen in Settings > Widgets applies to all of them.
- Tested through unit tests and rendered screenshots; the on-device behaviour (permission flow, widget refresh, notifications) has had limited testing.

## Build from source

Requires JDK 17+ and the Android SDK (platform 35, build-tools 35). Create `local.properties` with `sdk.dir=/path/to/android/sdk`.

```sh
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests
./gradlew recordRoborazziDebug     # renders screens and widgets to app/screenshots/
```

`settings.gradle.kts` lists a Google-hosted Maven Central mirror first because Maven Central was blocked in the environment where the app was first built. On a normal machine you can use plain `mavenCentral()`.

## Project layout

Kotlin, Jetpack Compose and Glance, with hand-written dependency injection (no Hilt or Room). Package `app.nimbus`.

- `domain/` models, weather code mapping, units, moon phase, summary sentences
- `data/` Open-Meteo and alerts clients, settings (DataStore), location, repository with file cache
- `ui/` Compose screens (home pager, locations, settings) and components; charts are drawn on Canvas
- `ui/icons/WeatherIconPainter.kt` the weather icons, drawn once and shared by the app (animated) and the widgets (bitmaps)
- `widget/` Glance widget, WorkManager refresh and alert notifications

## License

Copyright (c) 2026 Francisco Cardoso. All rights reserved. See [LICENSE](LICENSE). You are welcome to install and use the app, but the code may not be copied, modified or redistributed without permission.
