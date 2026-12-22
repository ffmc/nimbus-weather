# Weather icons, visible trend lines, honest rain bars

## Intent
The widget and app must be readable at a glance: weather by icon, temperature change by the line, rain amount by bar height without misleading.

## Design (approved 2026-12-22)
- Replace every condition bar/pill with the existing weather icon (`WeatherIconPainter`): widget hourly and daily charts, current condition, day rows; app 24-hour timeline. `WeatherPalette.band` goes away.
- Trend lines: guaranteed height, scaled to the hours/days shown, minimum range 5 degrees Celsius (9 Fahrenheit). Days view keeps separate high and low lines.
- Rain bars: one fixed linear scale, 0-8 mm per hour (the widget Days view shows numbers only, no bars), on the widget, 24-hour card and precipitation sheet. Hourly charts show labelled "moderate" (2.5) and "heavy" (7.6) lines. Amounts over the top fill the bar and are read from their number (the overflow arrow was dropped on review). Imperial uses the same physical scale.
- Widget: the mm figure sits at the bottom of its bar (no separate mm row) and must be clearly readable. The chance % row stays.

- Hourly rain bars and guides are hidden when none of the hours shown has rain; chance % stays.
- The widget Days view draws each day as a vertical low-high range bar with the temperatures in fixed rows.

## Approaches considered
- mm on the bar (chosen): keeps amount and chance in the 4x2 height.
- Keep the mm row, drop chance %: tidier, loses how likely the rain is.

## Non-goals
The Next hour curve (log scale with named lines) stays as is.
