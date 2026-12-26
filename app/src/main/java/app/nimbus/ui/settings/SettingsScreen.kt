package app.nimbus.ui.settings

import app.nimbus.ui.icons.WeatherIcon
import app.nimbus.ui.icons.LocalIconSet
import app.nimbus.domain.ForecastModel
import app.nimbus.domain.IconSet
import app.nimbus.domain.Condition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import app.nimbus.R
import app.nimbus.data.DarkStyle
import app.nimbus.data.Settings
import app.nimbus.data.ThemeMode
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.HomeCard
import app.nimbus.domain.Outlook
import app.nimbus.domain.Place
import app.nimbus.domain.Signal
import app.nimbus.domain.TempPalette
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.NimbusCard
import app.nimbus.ui.components.SectionLabel
import app.nimbus.ui.theme.Nimbus

private enum class Page(val title: String) {
    Appearance("Appearance"),
    HomeScreen("Home screen"),
    Units("Units"),
    Forecast("Forecast model"),
    Widgets("Widgets"),
    Notifications("Notifications"),
    About("About"),
}

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onTempPalette: (TempPalette) -> Unit,
    onCardOrder: (List<HomeCard>) -> Unit,
    onCardHidden: (HomeCard, Boolean) -> Unit,
    onRefresh: (Int) -> Unit,
    onAlerts: (Boolean) -> Unit,
    onIconSet: (IconSet) -> Unit = {},
    onForecastModel: (ForecastModel) -> Unit = {},
    onWeatherBackground: (Boolean) -> Unit = {},
    onWidgetWeatherBackground: (Boolean) -> Unit = {},
    onDarkStyle: (DarkStyle) -> Unit = {},
    onHiddenSignals: (Set<Signal>) -> Unit = {},
    onGlanceChart: (GlanceChart) -> Unit = {},
    savedPlaces: List<Place> = emptyList(),
    onWidgetPlace: (String?) -> Unit = {},
) {
    val c = Nimbus.colors
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    BackHandler(enabled = page != null) { page = null }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page == null) onBack() else page = null }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = c.text)
            }
            Text(page?.title ?: "Settings", style = MaterialTheme.typography.titleLarge, color = c.text)
        }
        key(page) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                when (page) {
                    null -> Menu(settings) { page = it }
                    Page.Appearance -> {
                    Group("Theme") {
                        Segmented(
                            listOf("System" to ThemeMode.System, "Light" to ThemeMode.Light, "Dark" to ThemeMode.Dark),
                            settings.theme, onTheme,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("System follows your phone's dark mode setting.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        Spacer(Modifier.height(16.dp))
                        Text("Dark shade", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Spacer(Modifier.height(8.dp))
                        Segmented(listOf("Black" to DarkStyle.Black, "Grey" to DarkStyle.Grey), settings.darkStyle, onDarkStyle)
                    }
                    Group("Background") {
                        Text("App", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Spacer(Modifier.height(8.dp))
                        Segmented(listOf("Weather" to true, "Light / dark" to false), settings.weatherBackground, onWeatherBackground)
                        Spacer(Modifier.height(16.dp))
                        Text("Widgets", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Spacer(Modifier.height(8.dp))
                        Segmented(listOf("Weather" to true, "Light / dark" to false), settings.widgetWeatherBackground, onWidgetWeatherBackground)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Weather matches the sky. Light / dark follows the theme above in the app, and the phone's dark mode on widgets.",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                    }
                    Group("Temperature colours") {
                        TempPalette.entries.forEach { palette ->
                            val selected = palette == settings.tempPalette
                            Row(
                                Modifier.fillMaxWidth().clickable { onTempPalette(palette) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .width(96.dp)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Brush.horizontalGradient(palette.stops.map { Color(it.second) })),
                                )
                                Text(
                                    palette.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) c.text else c.textSecondary,
                                    modifier = Modifier.weight(1f).padding(start = 14.dp),
                                )
                                SelectMark(selected)
                            }
                        }
                    }
                        Group("Weather icons") {
                            IconSet.entries.forEach { set ->
                                val selected = set == settings.iconSet
                                Row(
                                    Modifier.fillMaxWidth().clickable { onIconSet(set) }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CompositionLocalProvider(LocalIconSet provides set) {
                                        listOf(Condition.Clear, Condition.PartlyCloudy, Condition.Rain, Condition.Thunderstorm).forEach {
                                            WeatherIcon(it, isDay = true, modifier = Modifier.size(30.dp), animated = false)
                                        }
                                    }
                                    Text(
                                        set.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) c.text else c.textSecondary,
                                        modifier = Modifier.weight(1f).padding(start = 14.dp),
                                    )
                                    SelectMark(selected)
                                }
                            }
                        }
                    }
                    Page.HomeScreen -> {
                    Group("Home cards") {
                        settings.cardOrder.forEachIndexed { i, card ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(card.label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                                SlimSwitch(
                                    checked = card !in settings.hiddenCards,
                                    onCheckedChange = { onCardHidden(card, !it) },
                                )
                                IconButton(
                                    onClick = { onCardOrder(settings.cardOrder.moved(i, i - 1)) },
                                    enabled = i > 0,
                                ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${card.label} up", tint = if (i > 0) c.text else c.textTertiary) }
                                IconButton(
                                    onClick = { onCardOrder(settings.cardOrder.moved(i, i + 1)) },
                                    enabled = i < settings.cardOrder.lastIndex,
                                ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${card.label} down", tint = if (i < settings.cardOrder.lastIndex) c.text else c.textTertiary) }
                            }
                        }
                    }
                    }
                    Page.Units -> {
                    Group("Measurements") {
                        Segmented(
                            listOf("Metric · °C, km/h" to UnitSystem.Metric, "Imperial · °F, mph" to UnitSystem.Imperial),
                            settings.units, onUnits,
                        )
                    }
                    }
                    Page.Forecast -> {
                    Group("Weather model") {
                        ForecastModel.entries.forEach { model ->
                            val selected = model == settings.forecastModel
                            Row(
                                Modifier.fillMaxWidth().clickable { onForecastModel(model) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(model.label, style = MaterialTheme.typography.bodyMedium, color = if (selected) c.text else c.textSecondary)
                                    Text(model.detail, style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                                }
                                SelectMark(selected)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Forecasts still come from Open-Meteo, which runs each weather model. Models with a shorter range show fewer days, and some do not provide chance of rain, UV or visibility. Air quality and alerts are not affected.",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                    }
                    }
                    Page.Widgets -> {
                    Group("City") {
                        val chosen = savedPlaces.find { it.id == settings.widgetPlaceId }
                        (listOf(null) + savedPlaces).forEach { place ->
                            val selected = place == chosen
                            Row(
                                Modifier.fillMaxWidth().clickable { onWidgetPlace(place?.id) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(place?.name ?: "Current location", style = MaterialTheme.typography.bodyMedium, color = if (selected) c.text else c.textSecondary)
                                    val detail = if (place == null) "Your first saved city if location is off" else listOfNotNull(place.region, place.country).joinToString(", ")
                                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                                }
                                SelectMark(selected)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Applies to all Nimbus widgets. Add cities in the app's city list.",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                    }
                    Group("Refresh") {
                        Text("Refresh every", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Spacer(Modifier.height(8.dp))
                        Segmented(listOf("30 min" to 30, "1 hour" to 60, "2 hours" to 120), settings.refreshMinutes, onRefresh)
                    }
                    GlanceOptions(settings.hiddenSignals, settings.glanceChart, settings.units, onHiddenSignals, onGlanceChart)
                    }
                    Page.Notifications -> {
                    Group("Severe weather") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Severe weather notifications", style = MaterialTheme.typography.bodyMedium, color = c.text)
                                Text(
                                    "Official warnings for your location (Europe and US).",
                                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                                )
                            }
                            SlimSwitch(
                                checked = settings.alertNotifications,
                                onCheckedChange = onAlerts,
                            )
                        }
                    }
                    }
                    Page.About -> {
                    Group("Nimbus") {
                        Text("Nimbus 1.0", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Made in Porto by Francisco Cardoso.\n© 2026 Francisco Cardoso. All rights reserved.",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Forecasts, air quality and city search by Open-Meteo.com (CC BY 4.0). " +
                                "Alerts by MeteoAlarm (EUMETNET) and the US National Weather Service.",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                    }
                    }
                }
            }
        }
    }
}

/** What the Nimbus Glance widget shows. */
@Composable
internal fun GlanceOptions(
    hidden: Set<Signal>, chart: GlanceChart, system: UnitSystem,
    onHidden: (Set<Signal>) -> Unit, onChart: (GlanceChart) -> Unit,
) {
    Group("Nimbus Glance alerts") { SignalSwitches(hidden, system, onHidden) }
    Group("Nimbus Glance chart") {
        Segmented(GlanceChart.entries.map { it.label to it }, chart, onChart)
        Spacer(Modifier.height(8.dp))
        Text(
            "Shown when the widget is large. Automatic shows rain and wind when rain or strong gusts are coming, and temperature otherwise.",
            style = MaterialTheme.typography.bodySmall, color = Nimbus.colors.textSecondary,
        )
    }
}

@Composable
private fun SignalSwitches(hidden: Set<Signal>, system: UnitSystem, onChange: (Set<Signal>) -> Unit) {
    val c = Nimbus.colors
    val units = UnitFormatter(system)
    Signal.alerts.forEach { signal ->
        val detail = when (signal) {
            Signal.Warning -> "Official warnings, severe and extreme only"
            Signal.Gusts -> "${units.wind(Outlook.GUST)} or more"
            Signal.Rain -> "${Outlook.CHANCE}% chance or more"
            Signal.Heat -> "${units.temp(Outlook.HEAT)} or more"
            Signal.Drop -> "${units.tempValue(Outlook.DROP) - units.tempValue(0.0)}° or more within 3 hours"
            Signal.Calm -> ""
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(signal.label, style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            SlimSwitch(checked = signal !in hidden, onCheckedChange = { onChange(if (it) hidden - signal else hidden + signal) })
        }
    }
}

@Composable
private fun Menu(settings: Settings, onOpen: (Page) -> Unit) {
    val c = Nimbus.colors
    NimbusCard(Modifier.fillMaxWidth()) {
        Page.entries.forEachIndexed { i, page ->
            if (i > 0) HorizontalDivider(color = c.divider)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(page) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val icon = when (page) {
                    Page.Appearance -> painterResource(R.drawable.ic_set_appearance)
                    Page.HomeScreen -> rememberVectorPainter(Icons.Filled.Home)
                    Page.Units -> painterResource(R.drawable.ic_temp)
                    Page.Forecast -> painterResource(R.drawable.ic_precip)
                    Page.Widgets -> painterResource(R.drawable.ic_set_widgets)
                    Page.Notifications -> rememberVectorPainter(Icons.Filled.Notifications)
                    Page.About -> rememberVectorPainter(Icons.Filled.Info)
                }
                Icon(icon, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(page.title, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    Text(summary(page, settings), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = c.textTertiary)
            }
        }
    }
}

/** The current choice on each page, shown under its menu row. */
private fun summary(page: Page, s: Settings): String = when (page) {
    Page.Appearance -> "${s.theme.name} theme, ${if (s.weatherBackground) "weather" else "plain"} background"
    Page.HomeScreen -> "${s.cardOrder.count { it !in s.hiddenCards }} of ${s.cardOrder.size} cards shown"
    Page.Units -> if (s.units == UnitSystem.Metric) "°C, km/h, mm" else "°F, mph, in"
    Page.Forecast -> s.forecastModel.label
    Page.Widgets -> "Refresh every " + when (s.refreshMinutes) { 30 -> "30 min"; 60 -> "1 hour"; else -> "2 hours" }
    Page.Notifications -> if (s.alertNotifications) "Severe weather on" else "Off"
    Page.About -> "Version and data sources"
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        SectionLabel(title, Modifier.padding(start = 4.dp, bottom = 8.dp))
        NimbusCard(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun <T> Segmented(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    val c = Nimbus.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceRaised).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (label, value) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) c.surface else c.surfaceRaised)
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) c.text else c.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SlimSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = Nimbus.colors
    val track by animateColorAsState(if (checked) c.control else c.divider, label = "track")
    val knob by animateDpAsState(if (checked) 18.dp else 0.dp, label = "knob")
    // The touch area is larger than the drawn switch.
    Box(Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange).padding(horizontal = 4.dp, vertical = 13.dp)) {
        Box(Modifier.size(40.dp, 22.dp).clip(CircleShape).background(track).padding(2.dp)) {
            Box(Modifier.offset(x = knob).size(18.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
private fun SelectMark(selected: Boolean) {
    val c = Nimbus.colors
    if (selected) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(c.control), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    } else {
        Box(Modifier.size(20.dp).border(1.5.dp, c.textTertiary, CircleShape))
    }
}
