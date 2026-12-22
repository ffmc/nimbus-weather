# Icons, Trend Lines and Rain Bars Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Weather icons instead of condition bars, trend lines that visibly move, rain bars on a fixed labelled scale.

**Architecture:** The two chart calculations (temperature y positions, rain bar fraction) become pure functions in `domain/`, tested directly. Widget bitmaps and Compose canvases call them. Icons reuse `WeatherIconPainter`.

**Tech Stack:** Kotlin, Compose Canvas, Glance, android.graphics, JUnit, Roborazzi.

**Spec:** `docs/superpowers/specs/2026-12-22-icons-trends-rain-design.md`

## Global Constraints

- Rain scale is linear and fixed: 0-8 mm per hour, 0-20 mm per day. Guide lines `Intensity.MODERATE` (2.5) and `Intensity.HEAVY` (7.6), labelled "mod" / "heavy" (widget) and "Moderate" / "Heavy" (app), hourly charts only.
- Imperial uses the same physical scale.
- Minimum temperature range on a trend line: 5 degrees metric, 9 imperial.
- Widget: mm figure at the bottom of its bar, no separate mm row, chance % row stays.
- The Next hour graph (`PrecipGraph`) is unchanged.
- No commits unless Fran asks.

## Review Focus

- Rain over the scale (12 mm/h, 40 mm/day): full bar, overflow mark, real number shown.
- Imperial figures ("0.09", "<0.01") fit on a widget bar and stay readable.
- All temperatures equal: flat centred line, no crash.
- Font scale 1.3: nothing clipped or overlapping.
- Trace rain (0.05 mm): a minimum-height bar and "<0.1", distinct from dry "0".

---

### Task 1: Chart maths

**Files:**
- Create: `app/src/main/java/app/nimbus/domain/ChartScale.kt`
- Test: `app/src/test/java/app/nimbus/ChartScaleTest.kt`

**Interfaces (Produces):**
- `fun lineYs(lines: List<List<Double>>, top: Float, bottom: Float, minRange: Double): List<List<Float>>`: one shared scale over all lines, centred between `top` and `bottom`; larger value gives smaller y.
- `object RainScale { const val HOUR_MAX = 8.0; const val DAY_MAX = 20.0; fun fraction(mm: Double, max: Double): Float; fun overflows(mm: Double, max: Double): Boolean }`

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun smallRiseStaysVisible() {
    val ys = lineYs(listOf(listOf(15.0, 16.0, 16.0, 17.0)), 0f, 20f, 5.0)[0]
    assertEquals(8f, ys.first() - ys.last(), 0.01f)
}
@Test fun highAndLowShareOneScaleAndStayApart() {
    val (hi, lo) = lineYs(listOf(listOf(16.0, 15.0), listOf(10.0, 9.0)), 0f, 21f, 5.0)
    assertEquals(18f, lo[0] - hi[0], 0.01f)
}
@Test fun equalTemperaturesAreCentred() =
    assertEquals(listOf(10f, 10f), lineYs(listOf(listOf(12.0, 12.0)), 0f, 20f, 5.0)[0])
@Test fun rainScaleIsLinearAndCapped() {
    assertEquals(0.3f, RainScale.fraction(2.4, RainScale.HOUR_MAX), 0.001f)
    assertEquals(1f, RainScale.fraction(12.0, RainScale.HOUR_MAX), 0f)
    assertTrue(RainScale.overflows(12.0, RainScale.HOUR_MAX))
    assertFalse(RainScale.overflows(8.0, RainScale.HOUR_MAX))
}
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests app.nimbus.ChartScaleTest` - expect compile failure.
- [ ] **Step 3:** Implement the two declarations.
- [ ] **Step 4:** Same command - expect PASS.

### Task 2: Widget

**Files:**
- Modify: `app/src/main/java/app/nimbus/widget/WeatherWidgets.kt`
- Modify: `app/src/main/java/app/nimbus/ui/icons/WeatherIconPainter.kt`
- Test: `app/src/test/java/app/nimbus/ScreenshotTest.kt`

**Interfaces:** Consumes Task 1.

- [ ] **Step 1:** Add screenshot tests `widgetHeavyRainDark` (360x170, hourly precipitation `[0.05, 2.5, 7.6, 12.0]` for the shown hours) and `widgetImperialDark` (360x170, `UnitSystem.Imperial`); give the `widget()` helper `bundle` and `system` parameters.
- [ ] **Step 2:** Add `WeatherIconPainter.Widget` style for contrast on the blue-grey gradients, replacing `Neutral` in the widget: sun `FFD24D`, moon `FFF0C2`, cloud `FFFFFF`, cloudBack `C5CFDD`, cloudStorm `B7C0CF`, rain `A8DCFF`, snow `FFFFFF`, bolt `FFE14D`, fog `E6ECF3`. Delete `Neutral`.
- [ ] **Step 3:** In `lineChart`, replace the sky band with one icon per column (20dp, 16dp when the bitmap is under 64dp high) and take y positions from `lineYs`; remove the `scale` parameter. Top of the line area is icon bottom + 17dp for the label; bottom is height - 5dp, or - 20dp with a low line.
- [ ] **Step 4:** Rewrite `rainBars(mm, full, labels, guides: Boolean, widthDp, heightDp, fontScale)`: `LANE = 32` (font-scaled), bars 30dp wide using `RainScale.fraction` over height - 6dp, minimum 4dp when mm > 0. Label every column at the bottom of the lane, over the bar: 12sp bold white with a `10233F` outline, dry "0" in the tertiary colour. Overflow: white up-triangle inside the top of the bar.
- [ ] **Step 5:** In `Chart`, drop the mm `ChartRow` from `HourChart` and `DayChart`. In hourly block mode the left column is 26dp, holding "mod"/"heavy" aligned with the guide lines and the wind/chance row icons; column count uses the remaining width. Days use `RainScale.DAY_MAX`, no guides.
- [ ] **Step 6:** Update thresholds in `Content`: `MIN_CHART = 74`; `fullTop = hourRow + MIN_CHART + lane + valueRow`; `block = spare >= lane + valueRow`; `showWind = block && spare >= lane + 2 * valueRow`; `showPop = !block && chartHeight - hourRow - valueRow >= 64`.
- [ ] **Step 7:** Replace `skyPill` with the icon in `CurrentColumn` (22dp, also when compact) and `DayRows` (24dp, `contentDescription = condition.label`). Delete `skyPill`.
- [ ] **Step 8:** `./gradlew recordRoborazziDebug`, then read every `app/screenshots/widget_*.png`. Pass: each icon's condition is recognisable; high and low lines are separate; the hourly line visibly slopes; every mm figure is readable; nothing clipped. Check each Review Focus line.

### Task 3: App 24-hour card and precipitation sheet

**Files:**
- Modify: `app/src/main/java/app/nimbus/ui/components/HourlyTimeline.kt`
- Modify: `app/src/main/java/app/nimbus/ui/components/DetailSheet.kt`
- Modify: `app/src/main/java/app/nimbus/ui/theme/WeatherPalette.kt`

**Interfaces:** Consumes Task 1.

- [ ] **Step 1:** Timeline: replace the band with a 26dp static icon per hour, keeping the condition name above the first hour of each run when it fits. Curve y positions from `lineYs`.
- [ ] **Step 2:** Timeline rain lane: 48dp high, `RainScale.HOUR_MAX`, dashed guides, amount shown on every wet hour, same overflow mark. "Moderate"/"Heavy" go in a fixed column left of the scrolling canvas so they do not scroll away.
- [ ] **Step 3:** Sheet: add `guides: List<Pair<Double, String>> = emptyList()` to `SheetData`. Precipitation sets `ceiling = RainScale.HOUR_MAX` and the two guides; when `guides` is non-empty draw them (fixed label column) instead of the three generic grid lines, and draw the overflow mark. Other sheets unchanged.
- [ ] **Step 4:** Delete `WeatherPalette.band`; `grep -rn "band(" app/src/main/java` returns nothing.
- [ ] **Step 5:** `./gradlew testDebugUnitTest recordRoborazziDebug lintDebug assembleRelease` - all succeed, lint has no errors. Read `home_rainy_*`, `full_page_*`, `sheet_precipitation_dark`.
