package app.huecast.ui.home

import androidx.compose.ui.graphics.Color
import app.huecast.ui.components.boardColors
import app.huecast.ui.components.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.huecast.domain.current
import app.huecast.domain.hiddenWarnings
import app.huecast.R
import app.huecast.domain.HomeCard
import app.huecast.domain.isHiddenWarning
import app.huecast.domain.Summary
import app.huecast.domain.warningsAreHidden
import app.huecast.domain.WeatherBundle
import app.huecast.ui.components.DailyCard
import app.huecast.ui.components.DetailSheet
import app.huecast.ui.components.DetailTile
import app.huecast.ui.components.NowAndNext
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.components.NextHourCard
import app.huecast.ui.components.Sign
import app.huecast.ui.components.hasSheet
import app.huecast.ui.components.hasTile
import app.huecast.ui.components.WarningsCard
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The scrolling forecast for one place. Stateless apart from scroll and sheet state. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onRestoreAlerts: (List<String>) -> Unit = {},
) {
    val f = LocalFormats.current
    val time = remember(bundle.utcOffsetSeconds, f.is24h) { f.time(bundle) }
    val listState = rememberLazyGridState()
    val warnings = remember(bundle.alerts, now) { bundle.alerts.current(now).isNotEmpty() }
    var openTile by rememberSaveable(bundle.place.id) { mutableStateOf<HomeCard?>(null) }
    var suppressClick by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val headerAlpha by remember {
        derivedStateOf {
            val header = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "header" }
            if (header == null) 0f else (1f + header.offset.y.toFloat() / header.size.height).coerceIn(0f, 1f)
        }
    }
    val c = Huecast.colors

    val haptics = LocalHapticFeedback.current
    var order by remember(cardOrder) { mutableStateOf(cardOrder) }
    var dragging by remember { mutableStateOf<HomeCard?>(null) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    var fingerDelta by remember { mutableStateOf(Offset.Zero) }
    var awaitingLayout by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }.collect { awaitingLayout = false }
    }

    fun layoutTop(card: HomeCard): Offset? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == cardKey(card) }?.offset?.let { Offset(it.x.toFloat(), it.y.toFloat()) }

    fun startDrag(card: HomeCard) {
        dragStart = layoutTop(card) ?: return
        fingerDelta = Offset.Zero
        dragging = card
        suppressClick = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Swap with the card the dragged card's centre has moved over; wait for the new layout before swapping again.
    fun drag(delta: Offset) {
        fingerDelta += delta
        val card = dragging ?: return
        if (awaitingLayout) return
        val items = listState.layoutInfo.visibleItemsInfo
        val cur = items.firstOrNull { it.key == cardKey(card) } ?: return
        val centre = dragStart + fingerDelta + Offset(cur.size.width / 2f, cur.size.height / 2f)
        val target = items.firstOrNull {
            it.key != cur.key && it.key.toString().startsWith("card-") &&
                centre.x >= it.offset.x && centre.x <= it.offset.x + it.size.width &&
                centre.y >= it.offset.y && centre.y <= it.offset.y + it.size.height
        } ?: return
        val to = HomeCard.valueOf(target.key.toString().removePrefix("card-"))
        order = order.toMutableList().apply { add(indexOf(to), removeAt(indexOf(card))) }
        awaitingLayout = true
    }

    fun endDrag() {
        dragging = null
        scope.launch { delay(400); suppressClick = false }
        if (order != cardOrder) onCardOrder(order)
    }

    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (LocalDensity.current.fontScale > PAIRED_TILES_MAX_FONT) 1 else 2),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Tokens.Space.lg, end = Tokens.Space.lg, bottom = Tokens.Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.md),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                NowAndNext(bundle, now, Modifier.graphicsLayer { alpha = headerAlpha; translationY = (1 - headerAlpha) * 60f })
            }
            if (error != null) {
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "$error Showing the forecast from ${time.clock(bundle.fetchedAt)}.",
                        style = HuecastType.small,
                        color = c.textSecondary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }
            val nextHourKey = "nexthour:${bundle.place.id}:${now / 10800}"
            val closedNextHour = HomeCard.NextHour !in hiddenCards && nextHourKey in dismissedAlerts && Summary.hasNextHourPrecip(bundle, now)
            if (warnings) item(key = "warnings", span = { GridItemSpan(maxLineSpan) }) {
                val hidden = remember(bundle.alerts, now, dismissedAlerts) { warningsAreHidden(bundle.place.id, bundle.alerts, now, dismissedAlerts) }
                key(bundle.place.id) {
                    WarningsCard(bundle.alerts, now, time, hidden, onHidden = {
                        if (it) onDismissAlerts(hiddenWarnings(bundle.place.id, bundle.alerts, now))
                        else onRestoreAlerts(dismissedAlerts.filter { key -> isHiddenWarning(bundle.place.id, key) })
                    })
                }
            }
            if (closedNextHour) {
                item(key = "signs", span = { GridItemSpan(maxLineSpan) }) {
                    val label = Summary.nextHourShort(bundle, now)
                    val colors = boardColors(c.background)
                    val snow = Summary.nextHourCondition(bundle).isSnow
                    Box(Modifier.padding(horizontal = 4.dp)) {
                        Sign(
                            painterResource(if (snow) R.drawable.ic_hazard_snow else R.drawable.ic_rain), label,
                            if (snow) Color(colors.snowEdge) else c.rain, if (snow) Color(colors.onSnow) else c.surface, label,
                            onClick = { onRestoreAlerts(listOf(nextHourKey)) },
                        )
                    }
                }
            }
            order.forEach { card ->
                if (card in hiddenCards) return@forEach
                if (card == HomeCard.NextHour && !Summary.hasNextHourPrecip(bundle, now)) return@forEach
                if (card == HomeCard.NextHour && nextHourKey in dismissedAlerts) return@forEach
                if (!hasTile(card, bundle)) return@forEach
                item(key = cardKey(card), span = { GridItemSpan(if (card.full) maxLineSpan else 1) }) {
                    val active = dragging == card
                    Box(
                        Modifier
                            .testTag(cardKey(card))
                            .clickable(enabled = hasSheet(card, bundle, now)) { if (!suppressClick) openTile = card }
                            .pointerInput(card) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startDrag(card) },
                                    onDrag = { change, amount -> change.consume(); drag(amount) },
                                    onDragEnd = { endDrag() },
                                    onDragCancel = { endDrag() },
                                )
                            }
                            .then(
                                if (active) {
                                    Modifier.zIndex(1f).graphicsLayer {
                                        val pos = layoutTop(card) ?: dragStart
                                        translationX = dragStart.x + fingerDelta.x - pos.x
                                        translationY = dragStart.y + fingerDelta.y - pos.y
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                } else Modifier.animateItem(),
                            ),
                    ) {
                        when (card) {
                            HomeCard.NextHour -> NextHourCard(bundle, now, onDismiss = { onDismissAlerts(listOf(nextHourKey)) })
                            HomeCard.Daily -> DailyCard(bundle, now, tenDays, onTenDays)
                            else -> DetailTile(card, bundle, now, Modifier.fillMaxWidth())
                        }
                        if (hasSheet(card, bundle, now)) {
                            Icon(
                                painterResource(R.drawable.ic_next), contentDescription = null, tint = c.textSecondary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = Tokens.Space.md, end = Tokens.Space.md).size(Tokens.Size.iconMd),
                            )
                        }
                    }
                }
            }
            item(key = "footer", span = { GridItemSpan(maxLineSpan) }) { Footer(bundle, time.clock(bundle.fetchedAt)) }
        }
    }

    openTile?.let { DetailSheet(it, bundle, now, onDismiss = { openTile = null }) }
}

/** Above this font size half a row is too narrow for a tile's value and unit. */
private const val PAIRED_TILES_MAX_FONT = 1.5f

private fun cardKey(card: HomeCard) = "card-${card.name}"

@Composable
private fun Footer(bundle: WeatherBundle, updated: String) {
    val c = Huecast.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Updated $updated", style = HuecastType.small, color = c.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                append("Weather data by Open-Meteo.com")
                if (bundle.alertsSupported) {
                    append(if (bundle.place.countryCode == "US") " · Alerts by NWS" else " · Alerts by MeteoAlarm")
                }
            },
            style = HuecastType.small,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (!bundle.alertsSupported) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Severe weather alerts aren't available for this region.",
                style = HuecastType.small,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
