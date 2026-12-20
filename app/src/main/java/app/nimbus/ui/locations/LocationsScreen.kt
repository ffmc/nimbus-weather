package app.nimbus.ui.locations

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbus.domain.Place
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.components.SectionLabel
import app.nimbus.ui.icons.WeatherIcon
import app.nimbus.ui.theme.Nimbus
import kotlin.math.roundToInt

private val ROW_HEIGHT = 72.dp

@Composable
fun LocationsScreen(
    vm: LocationsViewModel,
    onBack: () -> Unit,
    /** Index in the home pager: 0 is the current location, saved cities follow. */
    onOpenPage: (Int) -> Unit,
) {
    val c = Nimbus.colors
    val search by vm.search.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val last by vm.lastLocation.collectAsStateWithLifecycle()
    val previews by vm.previews.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = c.text) }
            Text("Locations", style = MaterialTheme.typography.titleLarge, color = c.text)
        }
        SearchField(search.query, vm::onQuery, search.searching, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))

        if (search.query.trim().length >= 2) {
            SearchResults(search, saved, onPick = { place ->
                val existing = saved.indexOfFirst { it.id == place.id }
                if (existing >= 0) onOpenPage(existing + 1) else {
                    vm.add(place)
                    onOpenPage(saved.size + 1)
                }
            })
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            ) {
                PlaceRow(
                    title = "My location",
                    subtitle = last?.name ?: "Uses your device location",
                    bundle = last?.let { previews[it.id] },
                    leading = { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = c.precip, modifier = Modifier.size(18.dp)) },
                    onClick = { onOpenPage(0) },
                )
                Spacer(Modifier.height(20.dp))
                if (saved.isEmpty()) {
                    Text(
                        "Search for a city above to save it here. Swipe between saved cities on the main screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    Row(Modifier.padding(horizontal = 4.dp)) {
                        SectionLabel("Saved", Modifier.weight(1f))
                        Text("Hold ☰ to reorder · swipe to remove", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                    }
                    Spacer(Modifier.height(8.dp))
                    ReorderableSaved(
                        saved = saved,
                        previews = previews,
                        onOpen = { i -> onOpenPage(i + 1) },
                        onRemove = vm::remove,
                        onReorder = vm::persistOrder,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, searching: Boolean, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val focus = remember { FocusRequester() }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(c.surfaceRaised)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search for a city", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.precip),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (searching) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = c.textSecondary)
        } else if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = c.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SearchResults(state: SearchState, saved: List<Place>, onPick: (Place) -> Unit) {
    val c = Nimbus.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        when {
            state.error -> Hint("Couldn't search right now. Check your connection.")
            state.results.isEmpty() && !state.searching -> Hint("No places found for “${state.query}”.")
        }
        state.results.forEach { place ->
            val isSaved = saved.any { it.id == place.id }
            Row(
                Modifier.fillMaxWidth().clickable { onPick(place) }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(flag(place.countryCode), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(
                        listOfNotNull(place.region, place.country).distinct().joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isSaved) Text("Saved", style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Nimbus.colors.textSecondary, modifier = Modifier.padding(20.dp))
}

private fun flag(cc: String?): String {
    if (cc == null || cc.length != 2) return "🌐"
    val base = 0x1F1E6 - 'A'.code
    return String(Character.toChars(base + cc[0].uppercaseChar().code)) + String(Character.toChars(base + cc[1].uppercaseChar().code))
}

/**
 * Saved cities with long-press drag to reorder (on the handle) and swipe to delete.
 * The list is short, so a plain Column with offsets is simpler than a lazy list.
 */
@Composable
private fun ReorderableSaved(
    saved: List<Place>,
    previews: Map<String, WeatherBundle>,
    onOpen: (Int) -> Unit,
    onRemove: (Place) -> Unit,
    onReorder: (List<Place>) -> Unit,
) {
    val items = remember(saved) { saved.toMutableStateList() }
    var dragging by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { (ROW_HEIGHT + 8.dp).toPx() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { index, place ->
            val isDragging = index == dragging
            val elevation by animateDpAsState(if (isDragging) 12.dp else 0.dp, label = "lift")
            Box(
                Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .offset { IntOffset(0, if (isDragging) dragOffset.roundToInt() else 0) }
                    .graphicsLayer { scaleX = if (isDragging) 1.02f else 1f; scaleY = scaleX }
                    .shadow(elevation, RoundedCornerShape(20.dp)),
            ) {
                DismissibleRow(place, onRemove) {
                    PlaceRow(
                        title = place.name,
                        subtitle = listOfNotNull(place.region, place.country).distinct().joinToString(", "),
                        bundle = previews[place.id],
                        onClick = { onOpen(index) },
                        trailing = {
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = "Reorder ${place.name}",
                                tint = Nimbus.colors.textTertiary,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(22.dp)
                                    .pointerInput(place.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragging = items.indexOf(place); dragOffset = 0f },
                                            onDragEnd = { dragging = -1; dragOffset = 0f; onReorder(items.toList()) },
                                            onDragCancel = { dragging = -1; dragOffset = 0f },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount.y
                                                val from = dragging
                                                if (from < 0) return@detectDragGesturesAfterLongPress
                                                val target = when {
                                                    dragOffset > rowPx / 2 && from < items.lastIndex -> from + 1
                                                    dragOffset < -rowPx / 2 && from > 0 -> from - 1
                                                    else -> from
                                                }
                                                if (target != from) {
                                                    items.add(target, items.removeAt(from))
                                                    dragging = target
                                                    dragOffset -= (target - from) * rowPx
                                                }
                                            },
                                        )
                                    },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DismissibleRow(place: Place, onRemove: (Place) -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove(place); true
            } else false
        },
    )
    LaunchedEffect(place.id) { state.snapTo(SwipeToDismissBoxValue.Settled) }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(Color(0xFFE5484D)).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = Color.White)
            }
        },
    ) { content() }
}

@Composable
private fun PlaceRow(
    title: String,
    subtitle: String,
    bundle: WeatherBundle?,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Nimbus.colors
    val u = LocalFormats.current.units
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(6.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                bundle?.let { "${it.current.condition.label} · H ${u.temp(it.daily.firstOrNull()?.tempMax ?: it.current.temperature)} L ${u.temp(it.daily.firstOrNull()?.tempMin ?: it.current.temperature)}" }
                    ?: subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (bundle != null) {
            WeatherIcon(bundle.current.condition, bundle.current.isDay, Modifier.size(34.dp), animated = false)
            Spacer(Modifier.width(8.dp))
            Text(u.temp(bundle.current.temperature), style = MaterialTheme.typography.headlineMedium, color = c.text)
        }
        trailing?.invoke()
    }
}
