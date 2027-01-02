---
version: alpha
name: Huecast
description: The visual system for the Huecast Android weather app and its Home Screen widgets.
colors:
  background:    { light: "#F1F4F9", dark: "#1A212C" }
  surface:       { light: "#FFFFFF", dark: "#222B38" }
  surfaceRaised: { light: "#E7EBF2", dark: "#2D3747" }
  segment:       { light: "#FFFFFF", dark: "#435067" }
  border:        { light: "#DDE3EC", dark: "#364254" }
  textPrimary:   { light: "#15171A", dark: "#F1F2F4" }
  textSecondary: { light: "#5C6470", dark: "#A9B4C3" }
  textDisabled:  { light: "#A2A6AD", dark: "#6B778A" }
  focusRing:     { light: "#15171A", dark: "#F1F2F4" }
  sun:           { light: "#F2A93B", dark: "#FFB84D" }
  onSun:         { light: "#15171A", dark: "#15171A" }
  danger:        { light: "#C9382A", dark: "#FF6B5E" }
  onDanger:      { light: "#FFFFFF", dark: "#15171A" }
data:
  rain:     { light: "#2B6FBF", dark: "#5EA2F0" }
  wind:     { light: "#12806F", dark: "#22B8A0" }
  humidity: { light: "#1A7F9C", dark: "#4CC3E0" }
  air:      { light: "#5E7391", dark: "#8DA2C0" }
levels:
  good:     "#5DB075"
  fair:     "#A3B84F"
  moderate: "#E8B931"
  high:     "#F28C28"
  veryHigh: "#E5484D"
  extreme:  "#9B59D0"
  unknown:  "#8B929C"
ramps:
  rain:     ["#8A93A0", "#8FD0FF", "#3D86DA", "#1F4FB8", "#7C3AED"]
  wind:     ["#8A93A0", "#B4BDCB", "#8E9AAD", "#B565D2", "#C93A9E", "#E8317C"]
  humidity: ["#CFC6F2", "#B4BDCB", "#8E9AAD", "#766BD6"]
  air:      ["#4F6077", "#6F84A3", "#94A8C4", "#B9C7DA"]
# Where each colour of a ramp starts: rain in mm/h, wind in km/h.
steps:
  rain: { None: 0, Light: 0.1, Moderate: 2.5, Heavy: 7.6, Violent: 50 }
  wind: { Calm: 0, Light: 2, Moderate: 20, Strong: 39, Gale: 62, Storm: 89 }
  # Snow in cm an hour. It has words but no ramp, as every amount of snow is white.
  snow: { None: 0, Light: 0.1, Moderate: 0.5, Heavy: 4 }
# The two sets of colours: temperature in degrees C and its colour, then the levels above and these.
temperature:
  standard:   [[-15, "#8E7CF0"], [-5, "#5A8DF0"], [5, "#4FB6E8"], [13, "#5DCBA5"], [20, "#C9D157"], [26, "#F5B240"], [33, "#F2763C"], [40, "#E0443A"]]
  colorBlind: [[-15, "#4A5FD0"], [-5, "#4B86E0"], [5, "#78B0EE"], [14, "#A5CDF0"], [16, "#E8DAD4"], [18, "#F3DD86"], [26, "#F2B53A"], [33, "#DD812B"], [40, "#B4531C"]]
levelsColorBlind:
  good:     "#4A86D8"
  fair:     "#9CC4EE"
  moderate: "#F2DF7A"
  high:     "#EFA22F"
  veryHigh: "#C95A1E"
  extreme:  "#7A3A8C"
  unknown:  "#8B929C"
drawings:
  sunNight:       "#1B2A4A"
  sunTwilight:    "#5468A0"
  sunGolden:      "#F2A93B"
  sunDay:         "#F7D774"
moon:
  moonLit:   { light: "#C3CAD6", dark: "#E9ECF2" }
  moonShade: { light: "#5F6A7E", dark: "#3A4252" }
widget:
  background:   { light: "#F1F4F9", dark: "#1A212C" }
  ink:          { light: "#1B2433", dark: "#FFFFFF" }
  inkSecondary: { light: "#44546A", dark: "#B4C2D4" }
  padding:      { horizontal: 16, vertical: 12 }
  type:
    temperature: [46, 38, 32, 26]
    headline:    15
    value:       14
    metric:      13
    small:       12
    axis:        11
    # Huecast Glance has one message, so its texts are larger.
    glanceTemperature: [64, 42, 36, 26]
    glanceSentence:    [26, 20, 15]
board:
  night:    { light: "#4A5A8C", dark: "#E9ECF2" }
  # Grey reads as rain or storm, so dry clouds are white, or light where white would not show on the page.
  cloud:    { light: "#D0D9E5", dark: "#FFFFFF" }
  overcast: { light: "#AEB9C8", dark: "#CBD3DE" }
  storm:    { light: "#515870", dark: "#515870" }
  quiet:    { light: "#E3E8F0", dark: "#252E3B" }
  # Amounts of snow are white in both modes. The edge keeps it visible on a white card.
  snow:     { light: "#FFFFFF", dark: "#FFFFFF" }
  snowEdge: { light: "#9FB0C6", dark: "#FFFFFF" }
  corner: 24
  # Blocks: a track only has colour, a word block holds the condition. Corners are this share of a block's height, up to a word block's.
  track: 10
  word: 26
  blockCorner: 0.25
  # How much of the temperature colour the chart's fill keeps over the background: below the line, at the bottom, and below the lows of the days.
  shade: { light: 0.85, dark: 0.75 }
  shadeEnd: { light: 0.5, dark: 0.4 }
  faint: { light: 0.4, dark: 0.35 }
typography:
  fontFamily: { app: "Inter", widgets: "system", newWidget: "Inter" }
  ratio: "1.25 (major third) from 16 up, rounded to even sizes; 2 sp steps below 16"
  scale:
    hero:    { size: 104, lineHeight: 108, weight: 400, letterSpacing: -0.04 }
    display: { size: 44,  lineHeight: 48,  weight: 500, letterSpacing: -0.02 }
    value:   { size: 30,  lineHeight: 38,  weight: 500, letterSpacing: -0.02 }
    titleLg: { size: 24,  lineHeight: 30,  weight: 500, letterSpacing: -0.01 }
    title:   { size: 20,  lineHeight: 26,  weight: 500, letterSpacing: -0.01 }
    heading: { size: 16,  lineHeight: 22,  weight: 500, letterSpacing: 0 }
    bodyLg:  { size: 16,  lineHeight: 23,  weight: 400, letterSpacing: 0 }
    body:    { size: 14,  lineHeight: 20,  weight: 400, letterSpacing: 0 }
    label:   { size: 14,  lineHeight: 18,  weight: 500, letterSpacing: 0 }
    small:   { size: 12,  lineHeight: 16,  weight: 400, letterSpacing: 0 }
    smallStrong: { size: 12, lineHeight: 16, weight: 500, letterSpacing: 0 }
    section: { size: 11,  lineHeight: 14,  weight: 500, letterSpacing: 0.06 }
    axis:    { size: 11,  lineHeight: 14,  weight: 400, letterSpacing: 0 }
spacing: { xxs: 2, xs: 4, sm: 8, md: 12, lg: 16, xl: 20, xxl: 24 }
radius:  { sm: 8, card: 20, full: 999 }
elevation:
  flat:   "1dp border, no shadow"
  lifted: "12dp shadow, only while a row is being dragged"
size:
  hit: 48
  icon: { sm: 16, md: 20, lg: 24 }
  sign: 32
  switch: { width: 44, height: 26, knob: 20 }
  logo: { width: 36, height: 34 }
  mark: 20
motion:
  quick:  { ms: 180, easing: ease-out }
  screen: { ms: 250, easing: ease-out }
chart:
  line: 2.5
  dot: 3.5
  dotGap: 6
  rule: 1
  dash: [3, 5]
  barRadius: 4
  barMinHeight: 2
  meter: 6
  meterMarker: 5
  meterMarkerGap: 8
  stripPastOpacity: 0.35
  lineRoom: 0.33
  rainHourMax: 8
components:
  card:
    variants: [default]
    states: [default]
    tokens: { background: "{colors.surface}", border: "{colors.border}", radius: "{radius.card}", padding: "{spacing.lg}" }
  sectionLabel:
    variants: [default]
    states: [default]
    tokens: { type: "{typography.section}", text: "{colors.textSecondary}" }
  switch:
    variants: [default]
    states: [off, on, disabled]
    tokens: { trackOn: "{colors.sun}", knobOn: "{colors.onSun}", trackOff: "{colors.surfaceRaised}", knobOff: "{colors.textSecondary}", hit: "{size.hit}" }
  segmented:
    variants: [inline, full, icon]
    states: [unselected, selected]
    tokens: { track: "{colors.surfaceRaised}", selected: "{colors.segment}", text: "{colors.textSecondary}", textSelected: "{colors.textPrimary}", radius: "{radius.full}", type: "{typography.label}", hit: "{size.hit}" }
  selectRow:
    variants: [text, preview]
    states: [unselected, selected]
    tokens: { text: "{colors.textPrimary}", detail: "{colors.textSecondary}", mark: "{colors.sun}", tick: "{colors.onSun}", hit: "{size.hit}" }
  settingsRow:
    variants: [value, switch, segmented]
    states: [default, pressed]
    tokens: { type: "{typography.body}", text: "{colors.textPrimary}", value: "{colors.textSecondary}", divider: "{colors.border}", hit: "{size.hit}" }
  reorderRow:
    variants: [switch, city]
    states: [default, dragging]
    tokens: { background: "{colors.surface}", handle: "{colors.textSecondary}", dragging: "{elevation.lifted}", remove: "{colors.danger}", hit: "{size.hit}" }
  sheet:
    variants: [choice, detail]
    states: [open]
    tokens: { background: "{colors.surface}", radius: "{radius.card}", padding: "{spacing.xl}", handle: "{colors.border}" }
  button:
    variants: [primary, icon]
    states: [default, pressed, disabled]
    tokens: { background: "{colors.textPrimary}", text: "{colors.surface}", icon: "{colors.textPrimary}", radius: "{radius.full}", type: "{typography.label}", hit: "{size.hit}" }
  sign:
    variants: [restore]
    states: [default, pressed]
    tokens: { background: "{colors.surface}", border: "{colors.border}", text: "{colors.textPrimary}", mark: "{colors.surface}", radius: "{radius.sm}", type: "{typography.label}", icon: "{size.icon.sm}", hit: "{size.hit}" }
  warningsCard:
    variants: [default]
    states: [hidden, open, dayOpen]
    tokens: { extends: "{components.card}", title: "{typography.heading}", day: "{typography.small}", daySelected: "{typography.smallStrong}", dayBackground: "{colors.surfaceRaised}", bar: "{size.mark}", mark: "{colors.onSun}", hazard: "{typography.heading}", text: "{typography.body}", source: "{typography.small}", hit: "{size.hit}" }
  searchField:
    variants: [default]
    states: [empty, typing, searching]
    tokens: { background: "{colors.surface}", border: "{colors.border}", placeholder: "{colors.textSecondary}", radius: "{radius.card}", type: "{typography.bodyLg}", hit: "{size.hit}" }
  tile:
    variants: [default]
    states: [default, pressed]
    tokens: { extends: "{components.card}", value: "{typography.value}", note: "{typography.small}", word: "{typography.smallStrong}", track: "{board.track}", axis: "{typography.axis}" }
  factRow:
    variants: [default]
    states: [default]
    tokens: { type: "{typography.body}", label: "{colors.textSecondary}", value: "{colors.textPrimary}", divider: "{colors.border}" }
  lineChart:
    variants: [extremes]
    states: [default]
    tokens: { line: "{chart.line}", dot: "{chart.dot}", rule: "{colors.border}", axis: "{typography.axis}", axisText: "{colors.textSecondary}" }
  nextHourChart:
    variants: [default]
    states: [default]
    tokens: { line: "{data.rain}", rule: "{colors.border}", axis: "{typography.axis}" }
  meter:
    variants: [levels, fill]
    states: [default]
    tokens: { height: "{board.track}", current: "{colors.textPrimary}", other: "{colors.textSecondary}" }
  temperatureStrip:
    variants: [default]
    states: [default]
    tokens: { height: "{board.track}", gap: "{spacing.xxs}", rain: "{data.rain}", marker: "{colors.textPrimary}", track: "{colors.border}", past: "{chart.stripPastOpacity}", partIcon: "{size.icon.sm}", partIconColor: "{colors.textSecondary}" }
---

# Huecast Design System

## How to build with this

> Read this file before building any UI. `design_system/design.md` is the single source of truth; `design.html`
> and the token file are generated from it. Edit this file, then regenerate them, never the reverse.
> Bind every visual value to a token; never hardcode a colour, dp or sp that has a token. Use only the variants
> and states listed per component: the lists are CLOSED. If a feature needs a token, variant or component that
> isn't defined here, STOP and flag the user, then add it to this file deliberately. Do not improvise it.
> Honor the Do's and Don'ts; avoid the named clichés.

Sizes are dp, text is sp, letter spacing is em. Text always follows the phone's font size.

**This system is alive.** When two parts of the app do the same job differently:
1. Show the user both versions and recommend one.
2. Change this file.
3. Regenerate the mirrors.
4. Change the code.

**Other colours.** There are none outside this file.

## Overview

Huecast answers "what is the weather about to do?" on a phone, usually in a few seconds. The interface is quiet so the forecast is the most noticeable thing on the screen. Colour belongs to the weather: a colour in a chart, icon or warning always tells you something. Interface controls stay neutral, with one exception, the sun.

The sun colour marks what is on or selected. It is also the colour of the sun in the app, which ties the controls to the subject instead of adding a brand colour from outside it.

Huecast should never look like a settings-heavy utility, a dashboard of competing colours, or a generic dark app with a neon accent.

## Colors

**Two modes, light and dark.** Light uses warm off-white. Dark uses a blue-tinted near-black. Each is designed separately; dark is not an inversion of light. There are no other shades. The Theme setting follows the phone by default, or stays on one mode.

**Two levels of text.** `textPrimary` for what you came to read, `textSecondary` for everything supporting it. Both reach 4.5:1 on cards and raised surfaces in both modes. `textDisabled` is only for controls that can't be used, never for text someone needs to read. Low values, such as a 5% chance of rain, use `textSecondary`. Widgets on a sky are the exception; see Widgets.

**Sun.** Used only for switches that are on, selection ticks, and the sun itself. Marks on it are always `onSun`. In light mode the sun is pale against white, so the dark knob or tick carries the meaning and must never be removed. Sun is never used for text or for buttons.

**Data colours.** One per measure, the same everywhere:
- `rain`: rain amount and chance. No other measure uses it.
- `wind`: wind and gusts.
- `humidity`: humidity.
- `air`: pressure and visibility.
- Temperature: the scale of the chosen set of colours.
- UV, air quality and pollen: the level they are at.

**Two sets of colours.** Standard, and Colour-blind friendly. They differ in temperature and levels; the second goes from blue to orange, so green is never beside red. Rain and wind are the same in both, as their steps differ for colour-blind people too. A new colour for temperature or levels needs a value in both sets, and must not look like a step of rain or wind.

**Levels.** One scale from good to extreme for UV, air quality and pollen. UV skips `fair`, because it has five steps. Official warnings keep their public meaning: minor is `good`, moderate is `moderate`, severe is `high`, extreme is `veryHigh`, unrated is `unknown`. Levels are never used as text colour and always have a written label beside them.

**Ramps.** Rain, wind, humidity and air strength, weakest to strongest. Wind is grey until it is strong, and humidity unless it is dry or very humid, so colour there means it is worth a look. Used only for meters, the matching metric icons and weather blocks. `steps` says where each rain and wind colour starts, with the same steps in the app and the widget.

**Temperature.** The scales in `temperature` colour every temperature in the app and the widgets. The user picks one in Settings.

**One source.** Colours and steps for sky, rain, wind and temperature are defined in this file only. Code reads them from `Tokens.kt`.

**Drawings.** Reserved for two small pictures and nothing else: `sun…` for the day strip in the sun sheet, `moonLit` and `moonShade` for the moon. They are the same in both modes, except the moon. The moon's two sides stay at least 3:1 apart.

## Typography

Inter is the only face in the app. It is a deliberate choice to keep: its figures are clear at every size, and the app is mostly numbers. Character comes from scale, with a very large, tight temperature against small, plain text. Widgets use the phone's own font, because Android's widget toolkit can't use Inter for its text, and one widget must not mix two fonts. The new widget is drawn as one picture, so it uses Inter throughout, regular and medium.

- `hero`: the current temperature. It may shrink to fit.
- `display`: the main value in a detail sheet.
- `value`: the value on a tile.
- `titleLg`: temperatures in the city list.
- `title`: screen titles.
- `heading`: city names, the summary sentence and hazards in the warnings card.
- `bodyLg`: text fields.
- `body`: rows and running text, at most 60 to 75 characters per line.
- `label`: controls, and values written on temperature charts.
- `small` and `smallStrong`: supporting text, other chart values, current hour and day names.
- `section`: section labels, in capitals.
- `axis`: chart axes and guide names.

Weights are 400 and 500 only.

## Layout

One column. The screen margin is `lg`, cards are `md` apart, and groups with a section label are `xxl` apart. Inside a card, related lines are `xs` apart and separate parts are `lg` apart, so the space between groups is always visibly larger than the space inside them.

Anything that can be tapped has a hit area of at least `size.hit`, even when it is drawn smaller.

**Settings** is one list with four groups: Look, Forecast, Widgets and Help. Every row shows its current value, except How to read Huecast, which has none. A row about colour shows blocks before its value.
- On/off, or two short options: change it in the row.
- One choice from a longer list: open a `choice` sheet.
- Several things to arrange or switch: open a page. Home cards and Huecast Glance do this.
- A choice that needs to be seen: open a page with a card for each option. Only Colours does this. The card in use has a tick and a `sun` border.
- Reference: How to read Huecast opens the help page. It draws the app's own blocks, icons and colours, never pictures of them.
- Explanations go in the sheet or page, not in the main list.
- Update is first, above Look, only while there is a newer version: a card with its version in `title`, its changes in `body` and one `primary` button. The same card shows the download as a track filling with `textPrimary`, then the install, and what to do when either fails. On the home screen, a `sun` dot on the gear is the only sign of it. No pop-ups or notifications.
- About is at the bottom: the logo and name, with the version below. Touching either opens the same page as What's new What's new: each version in `title` with its date, its changes in `body`, and the data sources at the end.

| Group | Row | Control |
|---|---|---|
| Look | Theme | Sheet: System, Light, Dark |
| Look | Colours | Page: Standard, Colour-blind friendly |
| Look | Home cards | Page: drag to reorder, switch to show |
| Forecast | Units | Inline: Metric, Imperial |
| Forecast | Weather model | Sheet |
| Forecast | Severe weather alerts | Switch |
| Widgets | City | Sheet |
| Widgets | Refresh | Sheet: 30 min, 1 hour, 2 hours |
| Widgets | Huecast Glance | Page: alerts |
| Help | How to read Huecast | Page: the help page |
| Help | What's new | Page: the versions |
| Help | Check for updates | Acts in place: Checking, Up to date, Could not check. Hidden while the update card is shown; finding a version scrolls up to that card |

**Widget layout** follows the rules in `CLAUDE.md`, "Widget layout rules". This file covers how widgets look, not what they show.

## Elevation & Depth

Huecast is flat. Cards are separated from the background by a 1dp border, because shadows barely show on dark surfaces. The one shadow, `lifted`, appears while a row is being dragged. Sheets sit above a dimmed screen. No glows and no blur.

## Icons

One set, in `res/drawable`: a 24 grid, 2 wide lines with round ends and joins, outlined, never filled. Each meaning has one drawing, used everywhere for it, and controls follow the same style. An icon is shown only where a word does not fit. The weather itself is a weather block, never a picture.

## Shapes

The radius tells you what kind of thing it is. `full` means a control you can tap. `card` means a container. `sm` is for small labels inside a container. Chart bars have their own small radius, so data never looks like a button.

## Components

**Card.** The container for all content on a page. Cards are never nested.

**Section label.** Names a group, in capitals, above or at the top of a card.

**Switch.** For something that is on or off and takes effect at once. On is a sun track with a dark knob on the right; off is a raised track with a grey knob on the left. The whole row toggles it.

**Segmented.** For two or three short options that fit on one line. `inline` sits at the end of a settings row, `full` spans a sheet, and `icon` switches a card between two views. The selected segment is always lighter than its track. It doesn't use sun, because its position already shows the choice. In `icon`, each option has a spoken name.

**Select row.** For one choice from four or more, or for options that need an explanation or preview. The selected row has a tick inside a small sun. Other rows have no mark. Names stay in `textPrimary` whether selected or not. `preview` puts a palette bar or icons before the name.

**Settings row.** Name on the left, current value or control on the right. `value` rows end in a chevron, except a row that acts in place.

**Help page.** "How to read Huecast" explains the blocks with the blocks themselves. One card for each part, in the order of the home screen: sky, rain and snow, temperature, wind, icons. Each card has a title, one short rule and samples with their names below. Warnings, UV with air quality and pollen, and Huecast Glance are pages of guide rows, linked at the end. On a new install the page opens once, before the location question, without links or a back button and with "Start" fixed at the bottom. Updating never shows it.

**Widget guide.** Shown when a widget with a forecast is added. It explains with the widget's own drawing of the phone's weather, not with text. "Touch it" is a medium widget that reacts like the real one, with what each half does written below it. "Resize it" shows small, medium and large at one scale, with Android's resize dots and what each size shows. "Add widget" stays fixed at the bottom.

**Guide row.** Explains one icon or colour on the pages linked from the help page: the icon or a round swatch on the left, its name in `body`, and an optional line in `small`. It cannot be tapped. Icons that stand for two things share one row that names both.

**Reorder row.** Used for home cards (`switch`) and the city list (`city`). The drag handle is always on the left. City rows can be swiped to remove, on `danger`. Their weather blocks line up: every temperature has the width of the widest one and ends at the same edge. Screen readers get "Move up" and "Move down" actions.

**Sheet.** Slides up over the page. `choice` has a title in `title`, select rows and optional help text, and closes once a choice is made. `detail` has a section label, one `display` value, a chart, facts, then a meter.

**Button.** `primary` is filled with the text colour; one per screen at most. `icon` has no background and always has a spoken name.

**Sign.** A card-coloured label with a small coloured square that holds an icon. `restore` brings back a closed card, in a row below the warnings, in `rain`. It can be tapped but uses the `sm` radius, because it looks like a sign and not a button. This is the one exception to "Shapes".

**Warnings card.** Under the current conditions, only while there are warnings. Titled "Warnings", with an arrow that hides or shows them.
- **Days.** Seven equal columns from today: "Today", then the short weekday; from a week ahead, the date. There are more when a warning starts later, and they scroll sideways when they do not fit. Days run from midnight to midnight.
- **Bars.** One row per hazard, the most serious first, then the one that starts first. A bar is as long as the warning lasts and has the colour of each level, with the hazard's icon, always dark, on the longest part of the most serious level. A short warning is still as wide as its icon. One without an end time fills the day it starts.
- **A day.** Touching a day opens its warnings below the bars, and touching it again closes them. Days without warnings cannot be touched. Each warning has its square, its name and when its most serious level holds that day: "Severe, 09:00 to Fri 06:00", "until 06:00", "all day". Touching it opens its timeline, and several can be open.
- **Hidden.** One line: the title and one square for each hazard in the colour of its most serious level. It stays hidden for that place until there is a new hazard, a more serious level or a later warning.
- Expired warnings and green "nothing expected" entries are not shown. Where levels overlap, the most serious one is shown.
- Bars show no hazard names, so every hazard has its own icon. Screen readers hear the hazards and their levels for each day.
- Official text is never shortened or reworded. A step shows the description, and "Full text" opens the official name, the headline when it adds something, and the advice. Text that repeats an earlier step says "Same as Thu 03:00".

**Timeline.** What happens in one warning, from top to bottom. Each step has its time on the left, a dot, and what changes: "Moderate", "Rises to severe", "Back to moderate", "Ends".
- The dot is `md` and the line to the next step is `xs` wide, both in the level's colour. The end is an empty dot in `textSecondary`, with no line after it.
- It is never cut at midnight. Times use the weekday, or the date from a week ahead. A warning in effect starts with "Now"; one without an end finishes with "No end time given".
- Above 150% font size the time goes above its step.

**Search field.** One per screen, at the top of the city list.

**Tile.** A small card with one measure: section label, value with its unit in `small`, the word for it at the right in `smallStrong`, the next 24 hours as tracks, their times and one line in `small` that says when it changes. All tiles have the same height, which grows with the phone's font size. Tiles sit two to a row, or one to a row above 150% font size. Tapping it opens the `detail` sheet.

- **Tracks.** Eight, `board.track` high, one for every three hours from now, in the colour of their level, or of their temperature for feels like. Rain, UV and pollen take the highest value of the three hours, visibility the lowest. None is `board.quiet`.
- **Times** are in `axis` below the tracks, "Now" in `textPrimary`, and as many as fit without touching.
- **The word** moves to the start of the line below when it does not fit beside the value.
- **Precipitation** is the total of the same 24 hours, so the number matches the tracks.
- The sun and moon cards keep their pictures.

**Fact row.** A label and value inside a detail sheet, separated by dividers.

### Charts

These rules apply to every chart, in the app and on widgets.

- **Lines** are `chart.line` thick and use one smooth curve that never goes past the values it joins.
- **`extremes`** puts dots and numbers on the highest and lowest points, and a dot on now. The app's hourly and daily charts follow "Forecast in the app" instead.
- **Room below a line.** Where the axis is not zero, as for temperature and pressure, the lowest point stays at least `chart.lineRoom` of the height from the highest point to the axis above that axis, so a low value does not look like none. Charts that start at zero keep zero on their own scale.
- **Dots** have a gap around them in the surface colour.
- **Guides** are dashed; the baseline is solid. Both use `border`. A thin solid line also separates the temperature chart from the rain below it.
- **The time axis** starts at "Now" in `textPrimary`. Midnight shows the day name. Other times use `textSecondary`.
- **Numbers** never touch a line, the baseline or each other. A number is always outside its bar.

**Next hour.** The card has a track for every five minutes, coloured by its heaviest rain, with the time below every 15 minutes. Its headline says how heavy the rain is and when it starts or stops.

**Measure charts.** On a detail sheet every measure has the chart that suits it. All show 24 hours in the width of the sheet, without scrolling, with a column and a time for every three hours. The unit is in the sheet's label, never in the chart.
- **Wind** is a horizontal band as thick as the wind, with a pale edge as thick as the gusts. Each hour has the ramp colour of its step, and gusts from 50 km/h count as strong, as for the arrows; the wind card's tracks follow the same rule. Three hours have the arrows of their strongest. The speeds and the wind arrows are below, and the same arrows stand above the scale and in the period row, so they are the key to each other. A gale fills the height.
- **Precipitation** has a bar for every three hours, coloured by its wettest hour, with the amount above and the highest chance below. When some of it is snow, the unit is below each amount. The bar is full at `rainHourMax`, or at the highest amount when that is more.
- **Feels like** is drawn as the forecast's temperature, with a dashed line in `textSecondary` for the real one.
- **Humidity** fills a glass from 0 to 100%.
- **UV** is a hill from sunrise to sunset of the day with the next peak, with its number on top and a line below the hours that need protection (3 or more).
- **Air quality** has a block for every three hours that fills from 0 to 100 in the colour of its level. The value is at the top of the fill, or right above it where the fill is too low. Over 100 the block is full. Below it the pollutants stand in one row, each with its value and the colour of its level: now, or the day's worst.
- **Pollen** has a stack of tracks for every three hours, filled up to the level.
- Every page has the same order: value, days, chart, facts, and the colour scale last. A page keeps its tallest height when another day is touched, with the scale at the bottom.
- **Pressure** is a plain line with up to nine hours of the past faded and a dot on now. A change under 10 hPa never fills the height.
- **Visibility** has blocks that fill with `air` as the fog thickens, so a clear day is almost empty. Its levels take the same colours, on the scale and on the tile.

**Period row.** Above the chart on a detail sheet: "24 h" and the next five days with hours until midnight at least, from 06:00 to 06:00, as columns, each with its name in `small`, its value in `label` and a track in the colour of its level (the wind arrows for wind). The value is the strongest wind, highest UV, warmest, worst air or pollen, rain total, or mean humidity. Touching one shows it in the label, the value, the chart and the facts. The columns are tabs: the selected one is on `surfaceRaised` and joined to a panel of the same colour with `radius.sm`, which holds the chart. The panel is titled in `label` with whose hours it shows, "Next 24 hours" or "Tuesday, hour by hour", so the days never read as headings of the chart. UV shows one day, so its first tab says "Today" or "Tomorrow". On the panel, empty tracks and the gaps around dots swap `surface` and `surfaceRaised`. Air quality reaches four days and pollen three, as far as their forecast goes. Pressure and visibility have no row: pressure is about the next hours, and visibility cannot be forecast well for days. The row scrolls when the texts do not fit.

**Meter.** `levels` is a row of tracks, one for each level, with its name and where it starts below; the current one is in `textPrimary`. When the labels do not all fit complete, only the current one is shown. `fill` is a single value filling a track.

**Temperature strip.** One day in the app's daily list or in the Huecast widget's day rows, from 06:00 to 06:00 the next day, in four blocks of six hours: morning, afternoon, evening and night. The low, high, weather, rain and wind beside it count the same hours.
- The four are tracks, `board.track` high.
- Hours take the chosen temperature colours, each blended with the two hours on either side. Hours without a forecast show the track.
- A line above the strip covers the hours with at least 0.1 mm, coloured by amount with the rain ramp.
- Today has the meter's marker at the current time, and the hours before it are dimmed, fading in over the last three hours.
- The blocks are named once, above the first day, by small outline icons centred on them: sunrise, sun, sunset and moon. They are always `textSecondary`, and each has a spoken name. They leave when there are no strips or the four do not fit side by side.
- The low is on the left of the strip, the high on the right. In the app both have their temperature colour, and the weather block takes the place of the weather icon and rain chance.
- In the app the strip leaves when less than 32 dp is free.

**Forecast in the app.** The current conditions, the next 24 hours and the 10 days use the Huecast widget's blocks, colours and text rules, mixed into the app's own `background` or `surface`. There are no weather or measure icons in them; only the day list keeps the icons for the parts of the day above its strips.
- **Now and the next 24 hours** are one strip at the top of the page, from edge to edge, without a card. It scrolls sideways.
  - The temperature now is in `hero`, in its colour, over its own point on the curve, with a thin line and a dot. "Overcast, feels 11°" is below it, with at most one thing worth knowing after it. The first that applies: rain in the next hour ("rain in 15 min"), rain in the next 12 hours ("rain at 12:00"), strong wind, or "humid" from 80%. While it rains, only strong wind is added. It scrolls away with its hour, so its place always means now.
  - Above it, for each hour: the time, the weather block and the wind arrows.
  - An hour with rain or snow has its amount below the chance, in a block one text row higher. The other blocks stay thin, and each hour's arrows stay right under its own block.
  - From strong wind the speed is written below the arrows in `textPrimary`; when only the gusts are strong, it is their speed.
  - The two hours before now fade out towards the left edge.
  - The curve takes at most 12 dp per degree and never touches the temperature now or the blocks. Its numbers sit below the line.
- **Columns.** Days in the line view are equal columns. Five days always fit the card and do not move, unless the phone's font is so large that their text would not fit. Ten days scroll sideways. Where a rain amount does not fit its column, all amounts leave. Each column has the name, weather block and wind of the next 24 hours, by the same rules: only a block with an amount is one text row higher, the wind arrows are right under their own block, and the speed is below them only from strong wind. The temperature chart is last, with its top at the same height in every column. "Now", "Today" and midnight's day name are in `textPrimary`. Each column is read out as one item.
- **Day list.** Each row has the weather block, then the temperature strip. When a day shown has strong wind or gusts from 50 km/h, its block is as low as a text row and its wind arrows stand below it; the other days keep the full block. An opened day names its values with words, with Gusts and their speed in place of Wind when only they are strong.
  - After midnight the first row is "Tonight", with "to 06:00" in place of the date. It has only the hours from midnight, in the strip's last block.
  - Touching a day opens it: its hours as columns, sideways, then its values. Today's hours start at "Now". In the line view the day becomes a tab on `surfaceRaised`, joined to a panel with its hours and values, titled "Tuesday 22, hour by hour" as on the detail sheets. While a day is open, the days keep their places but lose their chart: name, weather block without the amount, wind arrows, and high and low. Closing the day brings the chart back.

### Widgets

**Touch.** A touch on a widget opens the app, except on Huecast's forecast, which swaps hours and days. Each widget remembers its choice. Nothing on the widget marks this, so a setup page explains it, and resizing, when the widget is added.

**Resizing.** A widget is the same widget at every size. Making Huecast larger only adds, and Huecast Glance shows the same things larger; making it smaller only takes away.
- **Always there:** Huecast shows the current temperature at every size. Huecast Glance shows the temperature, its sentence and one row of blocks at every size.
- **Nothing disappears when a widget grows.** Every metric, hour and day shown at one size is also shown at any size at least as wide and as tall.
- **Nothing moves around.** The temperature comes first, and metrics keep their order.
- **Items keep their form.** A metric has the same icon, text size and unit at every size. If it does not fit complete, it leaves.
- **Sizes come in steps.** Temperature uses the steps in `widget.type`, never a size in between. Other text has one size. Padding is `widget.padding`, with 8 dp above and below on one launcher row.
- **Short words.** Where the words of Huecast Glance do not fit, they get shorter before they get smaller: "Strong gusts from 14:00", "Gusts 14:00", "14:00".
- The phone's font size counts as a smaller widget: the same rules decide what leaves. No text is cut off, except a long place name, which ends in "…".

**Background.** The app and the widgets share the same two backgrounds, dark and light (`background` and `widget.background` have the same values), never one that follows the weather. In dark mode the app's quiet blocks are `surfaceRaised`, so they show on cards. Widgets use `widget.background` with the light or dark inks, following the phone's mode. Rain uses the app's `rain`.

**Huecast.** One resizable widget: the current moment on the left, the forecast on the right. It always has the plain background (`widget.background`) and uses the widget inks, text sizes, padding and font scaling. Colour carries the weather.
- **Blocks.** One shape everywhere, in the app and here, `spacing.xxs` apart, with corners a quarter of the height (`board.blockCorner`), so every size looks the same. The size says what is inside: a *track* only has colour, a *weather block* can hold a number (one text row and 5 dp), a *word block* holds the condition (`board.word`). Spare height goes to the temperature chart. A day's hours are shown as eight tracks of three hours.
- **Weather block.** One block for the sky and the rain of an hour or a day. It shows the sky, and turns to the rain's colour with the chance in it when rain is likely.
  - Sky: an outline is clear, a fill is cloud. The outline is `sun` by day and `board.night` at night: the moon's white on dark, night blue on light. The level of cloud tells the skies apart, as two greys would not: partly cloudy fills the lower third with `board.cloud` and cloudy the lower two thirds, both inside the outline. Full blocks have no outline: overcast, fog and wet weather use `board.overcast`; a thunderstorm uses `board.storm`. In a word block, the word is above the cloud of partly cloudy and inside that of cloudy. The sky is cloudy below 85% cloud cover and overcast from there, in blocks and in words.
  - Days: a day with a thunderstorm, snow or likely rain shows its most severe hour. Any other day shows the middle one of its daylight hours, ordered from clear to overcast and fog, and tonight the middle one of its night hours.
  - Thunder: a thunderstorm always has the storm icon in its block, on the rain's colour when rain is likely. Each sign has one meaning: the bolt is thunder, the colour is how much rain, the number is the chance. Where both do not fit, the bolt stays and the number leaves.
- **Snow.** A weather block with snow keeps its sky, `board.overcast`, with a snowflake before the chance, or above it in tall blocks; without room for both, only the chance. Where only the amount is shown, as in the precipitation charts and tracks, snow is `board.snow` with a `board.snowEdge` edge, whatever the amount. Snow is written in centimetres (inches in imperial) and rain in millimetres. A day or a group of hours counts as snow when at least half of its water falls as snow. Sleet and freezing rain are rain, as they fall wet. The thin line above the day strips uses `board.snowEdge`.
- **Sky, rain and wind now.** Three lines with the same logic, evenly spaced: a sign on the left and its word beside it in the metric size. Sky: a small weather block without the chance, and the condition. Rain: the umbrella (a snowflake for snow) with the time of the next rain, "Now" or "Dry". When the condition is rain or snow it always says "Now", even if the amount rounds to nothing. Rain on another day has the day first ("Sat 13:00"), and only the day where both do not fit. Wind: the arrows with Calm, Gentle breeze or Gentle, Breezy, Strong wind or Strong, Gale, Storm, and Strong gusts or Gusty when only the gusts are strong. The words start at the same place, except beside three or four arrows. The longest word that fits is used, and a shorter word comes before smaller text. Calm has its ring, so the line never goes. Where the words do not fit, the condition is in a word block, with rain and wind below it. On one launcher row, rain and wind share a line in the small size, without the word.
- **Wind arrows.** Arrows with a shaft, straight on the background, pointing where the wind blows to. Their number is the strength, by `steps.wind`: one for light, two for moderate, three for strong, four for a gale or storm; a small ring when calm. Gusts from 50 km/h count as strong. They are always `inkSecondary`, so only their number shows the strength. Arrows shrink to fit; none is left out. In this widget's forecast only strong wind and gales have them, below the weather blocks. In the day rows the block gets lower to make room for them, as in the app. Where the hours or days have no room for them above the temperature chart, the weather blocks get lower and the temperatures become plain blocks with their number. On the lowest widgets, the arrows take the place of the chance in the weather block, beside the icon of thunder or snow. In the current moment, the hour of the rain leaves before strong wind does. So strong wind never leaves.
- **Rain.** Coloured by amount with the rain ramp at `steps.rain`, blending between steps. Rain is likely from 0.1 mm or from a 30% chance, and then the chance is shown, however low. A likely hour without an amount has the lightest rain colour. Without a chance in the forecast, only the colour shows.
- **The current moment** has the sky, rain and wind in three lines, as described above.
- **Temperature chart.** The temperature colours under a line of `chart.line`, cut into the same columns, with the number inside. The height follows the numbers shown and covers at least 3°: a number that changes always moves the line, and a small change stays small. The line stays `spacing.xs` below the top where there is room, and never goes above its highest value.
- **Hours and days.** At most five columns of either, with the same blocks. A day's rain has the colour of its wettest hour, and its column has two curves, the high and the low, with the colour going from one to the other. Below the low curve the colour is faint. Each number sits under its curve.
- **Text in a block** has the block's own hue, darkened or lightened just until it reaches 4.5:1, so numbers blend in with their colour. A block on which neither `onSun` nor white would be readable is lightened first. Supporting text on the background or on `board.quiet` is `inkSecondary`.
- **Chart fill.** On the temperature chart the lines carry the full colour. The fill keeps `board.shade` of it from the line to below the number, then fades to `board.shadeEnd`. Between a day's two curves it stays at `board.shade`, and below the low curve it is `board.faint`. Its numbers have the colour of their line, darkened or lightened, whichever reads better on the fill, only until they reach 4.5:1, in the regular weight. Weather blocks and the day bars keep their full colours.
- **The current temperature** is text in its temperature colour, as close to the scale as large text allows: 3:1 from 24 sp, 4.5:1 below that.
- **Other temperatures** outside blocks take their temperature colour, darkened in light mode or lightened in dark mode to reach 4.5:1. Yellows turn to amber when darkened, not olive.
- **Day rows** show below the hours when three fit, then four, up to seven: a day is added only when every row keeps at least 28 dp. They are the temperature strips with the same blocks.
- **Touch.** Where only one forecast fits, touching it swaps hours and days. Sizes with room for three day rows show them below the hours instead. Touching anywhere else opens the app.
- **Little room.** In a day column without room for two numbers, the low moves beside the high, then leaves. In a day row the date leaves first. In the current moment the word block. Text never goes below `axis`; the chart gets flat instead.

**Huecast Glance.** One message at a time: the temperature, one sentence, and one row of blocks that shows the same. Less is more: a larger widget shows the same things larger, and spare room stays empty instead of getting more.
- **Sentence.** The most important thing in the next 12 hours: "Rain at 12:00", "Strong gusts from 14:00". When nothing is coming, when the next rain comes: "Dry until Sunday", "Chance of rain" below the 50% that counts as coming, "No rain this week". No sign, no numbers beside it. Where only a time or a temperature fits ("12:00"), it has its sign: the umbrella, the gusts' arrows, the warning's hazard in its colour or the thermometer.
- **Row.** With something coming, 12 blocks, one for each hour from now, in its colour while it lasts and in `board.quiet` otherwise, with the hours below. Otherwise up to seven days as weather blocks, with their names below. The chance of rain is in its block where it fits. An hour's block is usually too narrow, and then the highest chance of that rain is once at the end of the sentence's line, in `inkSecondary`. Today counts only the hours left.
- **Wind.** Strong wind that the sentence is not about has its arrows below the blocks: each day's below its block, and the strongest of the next 12 hours once, below the hours it lasts. The blocks get lower to make room, and on the lowest sizes the two share the height, so strong wind never leaves. An official warning has the arrows too, unless it is for wind.
- **Colours.** Days and rain as in the weather block. Hours of snow are `board.snow`, as no clouds are shown beside them. Strong gusts in the wind ramp from Strong up. Official warnings in the colour of their level (`levels.high` for severe, `levels.veryHigh` for extreme). Heat and a drop show the temperature of each hour.
- **Steps.** The height of an hour's temperature block follows the temperature, as neighbouring temperatures have nearly the same colour. The scale runs from the lowest to the highest hour and never covers less than 8°, so a day that hardly changes looks level.
- **Order.** Severe and extreme warnings, then gusts from 70 km/h, rain, gusts from 50 km/h, 32° or more, and, without heat, a drop of 6° within 3 hours. Only the first is shown; the app has the rest. A warning that started more than an hour ago goes last, and then has its sign beside the temperature. Each can be switched off.
- **Size.** Texts use `glanceTemperature` and `glanceSentence`, a step for each size of the widget. Half of the spare height goes to the blocks, up to 90 dp, and the rest around the sentence. On one launcher row the temperature is on the left of the sentence and the row, and at two columns only of the sentence. The place is shown from two launcher rows and four columns.

## Logo

The Huecast logo is three blocks, one for each thing the app shows first: the sky, rain and temperature. They step across like the hours of a forecast.

- **Sky:** the outline of a clear hour, in `sun`, in its light or dark value.
- **Rain:** a full block in the third colour of `ramps.rain`, one step to the right.
- **Temperature:** the widest block, below both, from 5° to 33° in the standard set. The colours do not change with the set the user chose.
- **Shape:** the corners are a quarter of a block's height, as in the forecast. The gaps between the blocks are equal.
- **App icon:** on dark `background`. Use the light version only where the logo sits on a light page.
- **One colour:** the same three blocks in a single colour, with the sky still an outline, for Android themed icons.
- **Name:** "Huecast" in `textPrimary`, to the right of the logo. It uses `display`, or `titleLg` with the logo at `size.logo` in Settings.
- **In the app:** drawn straight on the background, without the icon's square. The sky follows the app's light or dark theme.
- Never add a word, an icon, a shadow, a glow or other colours.

The files are `docs/logo/huecast.svg` and `huecast-light.svg`, and the launcher icon in `res/drawable/ic_launcher_*.xml`. They hold the colours as plain values, so update them if the standard set, `sun`, `ramps.rain` or `background` changes. In the app it is `Logo` in `SettingsScreen.kt`.

## Do's and Don'ts

**Do**
- Use blue for rain and nothing else.
- Show the current value on every settings row.
- Pair every level colour with a word.
- Check a changed widget with the size sweep test, not only at its default size.
- Keep supporting text readable; use `textSecondary`, not something fainter.
- Check light and dark, plus the largest font size, before calling a screen finished.
- Reuse the shared chart code for any new chart.

**Don't**
- Use sun for text, buttons, warnings or decoration.
- Add a second way to show that something is selected, apart from the card in use on the Colours page.
- Colour a background by the weather.
- Stretch a rain chart to fit its highest bar.
- Put a card inside a card, or add a shadow to one.
- Use emoji as icons, except country flags in city search, where they tell apart cities with the same name.
- Use coloured side bars on cards, blur, glows or bouncing motion.
- Add a colour, size or component without adding it here first.
