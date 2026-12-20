package app.nimbus.ui.home

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nimbus.R
import app.nimbus.domain.HomeCard
import app.nimbus.domain.Summary
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.components.AlertChip
import app.nimbus.ui.components.AlertsSheet
import app.nimbus.ui.components.DailyCard
import app.nimbus.ui.components.DetailsSection
import app.nimbus.ui.components.HourlyCard
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.components.NextHourCard
import app.nimbus.ui.icons.WeatherIcon
import app.nimbus.ui.theme.Nimbus

/** The scrolling forecast for one place. Stateless apart from scroll and sheet state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherPage(
    bundle: WeatherBundle,
    now: Long,
    refreshing: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    cardOrder: List<HomeCard> = HomeCard.default,
    tenDays: Boolean = false,
    onTenDays: (Boolean) -> Unit = {},
    onCardOrder: (List<HomeCard>) -> Unit = {},
    hiddenCards: Set<HomeCard> = emptySet(),
    dismissedAlerts: Set<String> = emptySet(),
    onDismissAlerts: (List<String>) -> Unit = {},
) {
    val f = LocalFormats.current
    val time = remember(bundle.utcOffsetSeconds, f.is24h) { f.time(bundle) }
    val listState = rememberLazyListState()
    var showAlerts by rememberSaveable(bundle.place.id) { mutableStateOf(false) }
    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 0f
            else (1f - listState.firstVisibleItemScrollOffset / 500f).coerceIn(0f, 1f)
        }
    }
    val c = Nimbus.colors

    val haptics = LocalHapticFeedback.current
    var order by remember(cardOrder) { mutableStateOf(cardOrder) }
    var dragging by remember { mutableStateOf<HomeCard?>(null) }
    var dragStartTop by remember { mutableFloatStateOf(0f) }
    var fingerDelta by remember { mutableFloatStateOf(0f) }
    var awaitingLayout by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }.collect { awaitingLayout = false }
    }

    fun layoutTop(card: HomeCard): Float? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == cardKey(card) }?.offset?.toFloat()

    fun startDrag(card: HomeCard) {
        dragStartTop = layoutTop(card) ?: return
        fingerDelta = 0f
        dragging = card
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Swap with the neighbouring card the dragged card's centre has moved into; wait for the new layout before swapping again.
    fun drag(dy: Float) {
        fingerDelta += dy
        val card = dragging ?: return
        if (awaitingLayout) return
        val items = listState.layoutInfo.visibleItemsInfo
        val cur = items.firstOrNull { it.key == cardKey(card) } ?: return
        val centre = dragStartTop + fingerDelta + cur.size / 2f
        val target = items.firstOrNull {
            it.key != cur.key && it.key.toString().startsWith("card-") && centre >= it.offset && centre <= it.offset + it.size
        } ?: return
        val to = HomeCard.valueOf(target.key.toString().removePrefix("card-"))
        order = order.toMutableList().apply { add(indexOf(to), removeAt(indexOf(card))) }
        awaitingLayout = true
    }

    fun endDrag() {
        dragging = null
        if (order != cardOrder) onCardOrder(order)
    }

    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Header(bundle, now, Modifier.graphicsLayer { alpha = headerAlpha; translationY = (1 - headerAlpha) * 60f })
            }
            if (error != null) {
                item(key = "error") {
                    Text(
                        "$error Showing the forecast from ${time.clock(bundle.fetchedAt)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }
            val shownAlerts = bundle.alerts.filter { it.id !in dismissedAlerts }
            if (shownAlerts.isNotEmpty()) {
                item(key = "alerts") {
                    AlertChip(
                        shownAlerts.first(), shownAlerts.size - 1, time, now,
                        onClick = { showAlerts = true },
                        onDismiss = { onDismissAlerts(shownAlerts.map { it.id }) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            order.forEach { card ->
                if (card in hiddenCards) return@forEach
                if (card == HomeCard.NextHour && !Summary.hasNextHourPrecip(bundle, now)) return@forEach
                item(key = cardKey(card)) {
                    val active = dragging == card
                    Box(
                        Modifier
                            .testTag(cardKey(card))
                            .pointerInput(card) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startDrag(card) },
                                    onDrag = { change, amount -> change.consume(); drag(amount.y) },
                                    onDragEnd = { endDrag() },
                                    onDragCancel = { endDrag() },
                                )
                            }
                            .then(
                                if (active) {
                                    Modifier.zIndex(1f).graphicsLayer {
                                        translationY = dragStartTop + fingerDelta - (layoutTop(card) ?: dragStartTop)
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                } else Modifier.animateItem(),
                            ),
                    ) {
                        when (card) {
                            HomeCard.NextHour -> NextHourCard(bundle, now)
                            HomeCard.Hourly -> HourlyCard(bundle, now)
                            HomeCard.Daily -> DailyCard(bundle, now, tenDays, onTenDays)
                            HomeCard.Details -> DetailsSection(bundle, now)
                        }
                    }
                }
            }
            item(key = "footer") { Footer(bundle, time.clock(bundle.fetchedAt)) }
        }
    }

    if (showAlerts) AlertsSheet(bundle.alerts, time, now, onDismiss = { showAlerts = false })
}

private fun cardKey(card: HomeCard) = "card-${card.name}"

@Composable
private fun Header(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val u = LocalFormats.current.units
    val cur = bundle.current
    val today = bundle.daily.firstOrNull()
    Column(modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 12.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                u.temp(cur.temperature),
                style = MaterialTheme.typography.displayLarge,
                color = c.text,
                modifier = Modifier.weight(1f),
            )
            WeatherIcon(cur.condition, cur.isDay, Modifier.size(116.dp))
        }
        Spacer(Modifier.height(4.dp))
        // When precipitation is coming, the next-hour card carries the sentence; the header names the sky.
        val headline = if (Summary.hasNextHourPrecip(bundle, now)) "${cur.condition.label}." else Summary.nextHour(bundle, now)
        Text(headline, style = MaterialTheme.typography.headlineSmall, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(
            buildString {
                append("Feels like ${u.temp(cur.feelsLike)}")
                if (today != null) append("  ·  H ${u.temp(today.tempMax)}  L ${u.temp(today.tempMin)}")
            },
            style = MaterialTheme.typography.bodyLarge,
            color = c.textSecondary,
        )
        bundle.yesterdayTemp?.let {
            Spacer(Modifier.height(2.dp))
            Text(u.sinceYesterday(cur.temperature, it), style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        }
        if (today != null) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                TodayStat(R.drawable.ic_rain, "Chance of rain", "${today.precipProbability}%", Modifier.weight(0.8f))
                TodayStat(R.drawable.ic_precip, "Precipitation", u.precip(today.precipSum), Modifier.weight(1f))
                TodayStat(R.drawable.ic_wind, "Wind", u.wind(today.windMax), Modifier.weight(1f))
                TodayStat(R.drawable.ic_humidity, "Humidity", "${cur.humidity}%", Modifier.weight(0.8f))
            }
        }
    }
}

@Composable
private fun TodayStat(icon: Int, label: String, value: String, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    Column(modifier) {
        Icon(painterResource(icon), contentDescription = label, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
    }
}

@Composable
private fun Footer(bundle: WeatherBundle, updated: String) {
    val c = Nimbus.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Updated $updated", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                append("Weather data by Open-Meteo.com")
                if (bundle.alertsSupported) {
                    append(if (bundle.place.countryCode == "US") " · Alerts by NWS" else " · Alerts by MeteoAlarm")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = c.textTertiary,
            textAlign = TextAlign.Center,
        )
        if (!bundle.alertsSupported) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Severe weather alerts aren't available for this region.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
