package app.huecast.domain

class Release(val version: String, val date: String, val changes: List<String>)

/** What each version changed, newest first. The first one is the version in build.gradle.kts. */
val CHANGELOG = listOf(
    Release("1.14.0", "2 January 2027", listOf(
        "Warnings are on a timeline of the week, as bars that are as long as they last. Touch a day to see its warnings",
        "Warnings can be hidden to one line. They open again when there is a new or more serious one",
        "Huecast Glance shows strong wind on its lowest sizes too, and together with an official warning",
    )),
    Release("1.13.4", "2 January 2027", listOf(
        "The Huecast widget shows strong wind on every size. Where space is tight, the temperatures become plain blocks to make room for the arrows",
        "The hours in the Huecast widget count strong gusts as strong wind, as the app does",
    )),
    Release("1.13.3", "2 January 2027", listOf(
        "On the air quality page, each block fills with its value, from 0 to 100, so you see how good or bad the air is",
    )),
    Release("1.13.2", "2 January 2027", listOf(
        "The next days and their hours look like the next 24 hours: thin blocks that only get taller for an amount of rain or snow, with the wind right below them",
    )),
    Release("1.13.1", "2 January 2027", listOf(
        "Cloudy and overcast are easier to tell apart: a third of a block is partly cloudy, two thirds cloudy, and a full one overcast",
    )),
    Release("1.13.0", "2 January 2027", listOf(
        "Clouds are white, or light grey in light mode: half a block is partly cloudy and a full one cloudy. Overcast is a little greyer",
        "A dry day shows its usual sky by day, so a few cloudy hours no longer make it overcast",
        "Cloudy and overcast are told apart everywhere, from 85% cloud",
        "Snow has a snowflake on the grey of its sky, as white now means cloud",
    )),
    Release("1.12.0", "2 January 2027", listOf(
        "The next 24 hours show the amount of rain or snow, below its chance",
        "In the line view of the days, an opened day is a tab joined to its hours, and the other days get shorter",
        "The Huecast widget no longer says dry when it rains lightly",
    )),
    Release("1.11.5", "1 January 2027", listOf(
        "The current location has a map pin as its icon",
        "In the list of cities, the weather lines up",
    )),
    Release("1.11.4", "1 January 2027", listOf(
        "On the page behind a card, the days are tabs joined to the chart with their hours",
        "In the Huecast widget, rain on another day has its day, such as Sat 13:00",
    )),
    Release("1.11.3", "1 January 2027", listOf(
        "The Huecast widget swaps hours and days much faster",
        "A change of one degree shows in the height of the temperature chart",
        "Huecast Glance shows the chance of rain, and arrows for strong wind",
    )),
    Release("1.11.2", "1 January 2027", listOf(
        "In the Huecast widget, strong wind is below the sky of each day, so the temperatures keep their full width",
    )),
    Release("1.11.1", "1 January 2027", listOf(
        "Huecast Glance is simpler: the temperature, one sentence and one row of blocks. A larger widget shows the same things larger",
    )),
    Release("1.11.0", "1 January 2027", listOf(
        "Huecast Glance looks further ahead on quiet days: when the next rain comes, and the days until then in blocks",
        "Huecast Glance shows the temperature of the hours as steps, taller when it is warmer",
    )),
    Release("1.10.0", "1 January 2027", listOf(
        "Updates from inside the app: a dot on the gear says there is a new version, and Settings shows its changes and installs it. Settings > Check for updates looks for one right away",
    )),
    Release("1.9.1", "1 January 2027", listOf(
        "Wind arrows always have the same grey: more arrows, stronger wind",
        "The wind card and its chart turn violet with strong gusts too, in step with the arrows",
    )),
    Release("1.9.0", "1 January 2027", listOf(
        "Touch a day in the next 5 and 10 days to see its hours, in the list and in the lines",
        "Days run from morning to night, 06:00 to 06:00, also in the widget and on the pages behind the cards",
        "The low, high and chance of rain of a day count those same hours",
        "After midnight, the first row is Tonight, until 06:00",
    )),
    Release("1.8.0", "1 January 2027", listOf(
        "A new logo and app icon, made of blocks: the sky, rain and temperature",
        "Huecast Glance has a new look: each thing that is coming has a lane of 12 hours, in the same blocks and colours as the rest",
        "Huecast Glance decides by itself what to show, so its chart setting is gone",
        "The setup page that explains the Huecast widget opens again when you add it",
        "The smallest Huecast widget no longer squeezes in an hour that does not fit",
        "Two sets of colours replace the six temperature colours: Standard, and a new Colour-blind friendly one",
        "Settings show your choices in blocks, and What's new has its own row",
        "The list of cities shows the weather as a block, and the weather icons and their styles are gone",
    )),
    Release("1.7.1", "1 January 2027", listOf(
        "Wind arrows in the next 5 and 10 days stand below the weather block",
        "Air quality: one row of blocks, and the pollutants of every day",
        "The colour scale is at the bottom of each page, and pages keep their height when you change day",
        "The text at the bottom of the cards lines up",
    )),
    Release("1.7.0", "1 January 2027", listOf(
        "Days with strong gusts show their wind arrows, also when the steady wind is light",
        "Settings shows the right version, and touching it opens this list",
        "Widget: sky, rain and wind now are three lines with the same look and more room",
        "Widget: weather blocks no longer overlap with large text",
    )),
    Release("1.6.0", "1 January 2027", listOf(
        "Snow is white with a snowflake, in cm",
        "Wind arrows beside the next 5 and 10 days when the wind is strong",
        "Wind and humidity stay grey on a normal day and get colour when it matters",
        "Widget: rain and wind each on their own line, with a word for the wind",
        "Pages behind the cards show all their days, not only tomorrow",
    )),
    Release("1.5.1", "1 January 2027", listOf("The visibility scale has the colours of its chart")),
    Release("1.5.0", "1 January 2027", listOf(
        "New cards: the value, the next 24 hours in colour and what changes next",
        "A chart for each measure on the page behind its card",
        "Touch a day above the chart to see its hours",
    )),
    Release("1.4.0", "1 January 2027", listOf(
        "Sky and rain share one weather block",
        "Icons redrawn in one simple style",
        "New page: How to read Huecast",
        "Lightning on the rain colour for storms, and an outline for a clear night",
    )),
    Release("1.3.1", "1 January 2027", listOf("Thinner blocks, all with the same height")),
    Release("1.3.0", "1 January 2027", listOf(
        "One line that sums up the weather now",
        "Stronger colour in the temperature chart",
        "The next 5 days no longer slide sideways",
    )),
    Release("1.2.0", "31 December 2026", listOf("Now and the next 24 hours in one strip that you scroll")),
    Release("1.1.1", "31 December 2026", listOf("The app and the widget have the same background")),
    Release("1.1.0", "31 December 2026", listOf(
        "New Huecast widget: touch the forecast to change between hours and days",
        "Nimbus is now called Huecast",
    )),
    Release("1.0.0", "20 December 2026", listOf("First version")),
)
