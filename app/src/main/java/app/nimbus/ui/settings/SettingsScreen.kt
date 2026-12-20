package app.nimbus.ui.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.nimbus.data.Settings
import app.nimbus.data.ThemeMode
import app.nimbus.domain.HomeCard
import app.nimbus.domain.TempPalette
import app.nimbus.domain.UnitSystem
import app.nimbus.ui.components.NimbusCard
import app.nimbus.ui.components.SectionLabel
import app.nimbus.ui.theme.Nimbus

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
) {
    val c = Nimbus.colors
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = c.text) }
            Text("Settings", style = MaterialTheme.typography.titleLarge, color = c.text)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Group("Units") {
                Segmented(
                    listOf("Metric · °C, km/h" to UnitSystem.Metric, "Imperial · °F, mph" to UnitSystem.Imperial),
                    settings.units, onUnits,
                )
            }
            Group("Appearance") {
                Segmented(
                    listOf("System" to ThemeMode.System, "Light" to ThemeMode.Light, "Dark" to ThemeMode.Dark),
                    settings.theme, onTheme,
                )
                Spacer(Modifier.height(8.dp))
                Text("System follows your phone's dark mode setting.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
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
                        if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = c.precip)
                    }
                }
            }
            Group("Home cards") {
                settings.cardOrder.forEachIndexed { i, card ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(card.label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                        Switch(
                            checked = card !in settings.hiddenCards,
                            onCheckedChange = { onCardHidden(card, !it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.precip),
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
            Group("Widgets") {
                Text("Refresh every", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf("30 min" to 30, "1 hour" to 60, "2 hours" to 120), settings.refreshMinutes, onRefresh)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Widgets show your current location, or your first saved city if location is off.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                )
            }
            Group("Alerts") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Severe weather notifications", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Text(
                            "Official warnings for your location (Europe and US).",
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        )
                    }
                    Switch(
                        checked = settings.alertNotifications,
                        onCheckedChange = onAlerts,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.precip),
                    )
                }
            }
            Group("About") {
                Text("Nimbus 1.0", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Forecasts, air quality and city search by Open-Meteo.com (CC BY 4.0). " +
                        "Alerts by MeteoAlarm (EUMETNET) and the US National Weather Service. " +
                        "Design inspired by Dark Sky.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                )
            }
        }
    }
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
