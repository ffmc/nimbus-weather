package app.huecast.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.huecast.R
import app.huecast.domain.Hazard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Severity
import app.huecast.domain.TimeFormat
import app.huecast.domain.WarningDay
import app.huecast.domain.WarningStep
import app.huecast.domain.WarningTimeline
import app.huecast.domain.WeatherAlert
import app.huecast.domain.daySpoken
import app.huecast.domain.dayText
import app.huecast.domain.hazardPeriods
import app.huecast.domain.hazardsSpoken
import app.huecast.domain.label
import app.huecast.domain.ordinalRank
import app.huecast.domain.sameAsText
import app.huecast.domain.stepTime
import app.huecast.domain.timelineDay
import app.huecast.domain.timelineDays
import app.huecast.domain.warningBars
import app.huecast.domain.warningDays
import app.huecast.domain.warningTimelines
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette

/** The frame of a sign. It is drawn smaller than its tap area. */
@Composable
private fun SignFrame(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val c = Huecast.colors
    val shape = RoundedCornerShape(Tokens.Radius.sm)
    Box(
        Modifier.clip(shape).clickable(onClickLabel = "Show", onClick = onClick).heightIn(min = Tokens.Size.hit),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.clip(shape).background(c.surface).border(1.dp, c.border, shape).padding(Tokens.Space.xs).padding(end = Tokens.Space.xs)
                .heightIn(min = Tokens.Size.iconSm + Tokens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun SignIcon(icon: Painter, color: Color, mark: Color) =
    Box(Modifier.clip(RoundedCornerShape(Tokens.Space.xs)).background(color).padding(Tokens.Space.xs)) {
        Icon(icon, contentDescription = null, tint = mark, modifier = Modifier.size(Tokens.Size.iconSm))
    }

@Composable
private fun SignLabel(label: String, spoken: String) =
    Text(label, style = HuecastType.label, color = Huecast.colors.text, maxLines = 1, modifier = Modifier.semantics { contentDescription = spoken })

/** Brings back a closed card. */
@Composable
fun Sign(icon: Painter, label: String, color: Color, mark: Color, spoken: String, onClick: () -> Unit) = SignFrame(onClick) {
    SignIcon(icon, color, mark)
    SignLabel(label, spoken)
}

@Composable
private fun HazardMark(hazard: Hazard, severity: Severity) = SignIcon(hazardIcon(hazard), WeatherPalette.severity(severity, LocalColorSet.current), Huecast.colors.onSun)

internal fun hazardMark(hazard: Hazard): Int = when (hazard) {
    Hazard.Rain -> R.drawable.ic_rain
    Hazard.Wind -> R.drawable.ic_wind
    Hazard.Storm -> R.drawable.ic_hazard_storm
    Hazard.Coast -> R.drawable.ic_hazard_coast
    Hazard.Flood -> R.drawable.ic_hazard_flood
    Hazard.Snow -> R.drawable.ic_hazard_snow
    Hazard.Ice -> R.drawable.ic_hazard_ice
    Hazard.Cold -> R.drawable.ic_low
    Hazard.Heat -> R.drawable.ic_high
    Hazard.Fog -> R.drawable.ic_hazard_fog
    Hazard.Air -> R.drawable.ic_hazard_air
    Hazard.Fire -> R.drawable.ic_hazard_fire
    Hazard.Other -> R.drawable.ic_stat_alert
}

@Composable
internal fun hazardIcon(hazard: Hazard): Painter = painterResource(hazardMark(hazard))

/** The warnings of the week as bars across its days. Touching a day shows its warnings, and [hidden] leaves one line with their signs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarningsCard(alerts: List<WeatherAlert>, now: Long, time: TimeFormat, hidden: Boolean, onHidden: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    val timelines = remember(alerts, now) { warningTimelines(alerts, now) }
    val periods = remember(alerts, now) { hazardPeriods(alerts, now) }
    val days = remember(alerts, now, time) { warningDays(alerts, now, time) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    HuecastCard(modifier.fillMaxWidth(), padding = 0.dp) {
        val spoken = "Warnings: " + hazardsSpoken(timelines.map { it.hazard to it.worst.severity })
        Row(
            Modifier.fillMaxWidth().opens(!hidden, "warnings") { onHidden(!hidden) }.heightIn(min = Tokens.Size.hit).padding(horizontal = Tokens.Space.md, vertical = Tokens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Warnings", style = HuecastType.heading, color = c.text, modifier = Modifier.semantics { heading(); contentDescription = spoken })
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
            ) { if (hidden) timelines.forEach { HazardMark(it.hazard, it.worst.severity) } }
            OpenIcon(!hidden)
        }
        if (hidden) return@HuecastCard
        WarningBars(timelines.map { it.hazard to warningBars(periods.getValue(it.hazard), now, time) }, timelineDays(alerts, now, time), days, selected, now, time) { selected = if (selected == it) null else it }
        val day = days.find { it.start == selected }
        if (day != null) Column(
            Modifier.fillMaxWidth().padding(horizontal = Tokens.Space.sm).clip(RoundedCornerShape(Tokens.Radius.sm)).background(c.surfaceRaised).padding(horizontal = Tokens.Space.md),
        ) {
            day.hazards.forEach { hazard ->
                key(day.start, hazard.hazard) {
                    var open by rememberSaveable { mutableStateOf(false) }
                    HazardRow(hazard.hazard, hazard.severity, dayText(hazard.severity, periods.getValue(hazard.hazard), day.start, now, time), open) { open = !open }
                    if (open) Timeline(timelines.first { it.hazard == hazard.hazard }, time, now)
                }
            }
        }
        Spacer(Modifier.height(Tokens.Space.sm))
    }
}

/** One row of bars for each hazard, over columns for the days. The columns scroll sideways when they do not fit. */
@Composable
private fun WarningBars(rows: List<Pair<Hazard, List<List<LevelPeriod>>>>, columns: List<Long>, days: List<WarningDay>, selected: Long?, now: Long, time: TimeFormat, onDay: (Long) -> Unit) =
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Tokens.Space.sm)) {
        val c = Huecast.colors
        val names = columns.map { timelineDay(it, now, time) }
        val measurer = rememberTextMeasurer()
        val sizes = names.map { measurer.measure(it, HuecastType.smallStrong).size }
        val (widest, tallest) = with(LocalDensity.current) { sizes.maxOf { it.width }.toDp() to sizes.maxOf { it.height }.toDp() }
        val each = maxOf(maxWidth / 7, widest + Tokens.Space.xs)
        val from = columns.first()
        val until = columns.last() + DAY_SECONDS
        fun x(epoch: Long) = each * ((epoch - from) / DAY_SECONDS.toFloat())
        Box(Modifier.horizontalScroll(rememberScrollState()).width(each * columns.size).height(IntrinsicSize.Min)) {
            Row(Modifier.fillMaxHeight()) {
                columns.forEachIndexed { i, day ->
                    val hazards = days.find { it.start == day }?.hazards.orEmpty()
                    val on = day == selected && hazards.isNotEmpty()
                    val spoken = daySpoken(day, hazards, now, time)
                    Box(
                        Modifier.width(each).fillMaxHeight().clip(RoundedCornerShape(Tokens.Radius.sm)).background(if (on) c.surfaceRaised else Color.Transparent)
                            .then(if (hazards.isEmpty()) Modifier else Modifier.selectable(on, role = Role.Button) { onDay(day) })
                            .semantics(mergeDescendants = true) { contentDescription = spoken },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            names[i], style = if (on) HuecastType.smallStrong else HuecastType.small, color = if (on) c.text else c.textSecondary,
                            maxLines = 1, softWrap = false, modifier = Modifier.padding(top = Tokens.Space.xs).clearAndSetSemantics {},
                        )
                    }
                }
            }
            Column(
                Modifier.padding(top = Tokens.Space.xs + tallest + Tokens.Space.sm, bottom = Tokens.Space.sm),
                verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
            ) {
                rows.forEach { (hazard, bars) ->
                    Box(Modifier.fillMaxWidth().height(Tokens.Size.mark)) {
                        var free = 0.dp
                        bars.map { bar -> bar.filter { it.start!! < until }.map { it.copy(end = minOf(it.end!!, until)) } }.filter { it.isNotEmpty() }.forEach { bar ->
                            // Short warnings still have room for their icon, without reaching into the next day.
                            val width = maxOf(x(bar.last().end!!) - x(bar.first().start!!), Tokens.Size.mark)
                            val left = maxOf(free, minOf(x(bar.first().start!!), x(time.startOfDay(bar.last().end!! - 1) + DAY_SECONDS) - width))
                            WarningBar(hazard, bar, Modifier.offset(x = left).width(width))
                            free = left + width + Tokens.Space.xxs
                        }
                    }
                }
            }
        }
    }

/** A stretch of one hazard in the colours of its levels, with its icon on the longest part of the most serious one. */
@Composable
private fun WarningBar(hazard: Hazard, bar: List<LevelPeriod>, modifier: Modifier) =
    BoxWithConstraints(modifier.fillMaxHeight().clip(RoundedCornerShape(Tokens.Space.xs))) {
        fun LevelPeriod.length() = (end!! - start!!).toFloat()
        Row(Modifier.fillMaxSize()) {
            bar.forEach { Box(Modifier.weight(it.length()).fillMaxHeight().background(WeatherPalette.severity(it.severity, LocalColorSet.current))) }
        }
        val from = bar.first().start!!
        val worst = bar.maxWith(compareBy({ it.severity.ordinalRank() }, { it.length() }))
        val centre = maxWidth * ((worst.start!! - from + worst.length() / 2) / (bar.last().end!! - from))
        val half = Tokens.Size.iconSm / 2
        Icon(
            hazardIcon(hazard), contentDescription = null, tint = Huecast.colors.onSun,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = centre.coerceIn(half, maxWidth - half) - half).size(Tokens.Size.iconSm),
        )
    }

private const val DAY_SECONDS = 86400L

@Composable
private fun OpenIcon(open: Boolean) =
    Icon(painterResource(if (open) R.drawable.ic_up else R.drawable.ic_down), null, tint = Huecast.colors.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))

private fun Modifier.opens(open: Boolean, what: String, onClick: () -> Unit) =
    clickable(onClickLabel = if (open) "Hide $what" else "Show $what", onClick = onClick)
        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }

@Composable
private fun HazardRow(hazard: Hazard, severity: Severity, text: String, open: Boolean, onClick: () -> Unit) {
    val c = Huecast.colors
    Row(
        Modifier.fillMaxWidth().opens(open, "timeline", onClick).heightIn(min = Tokens.Size.hit).padding(vertical = Tokens.Space.sm),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HazardMark(hazard, severity)
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "${hazard.label}, ${text.lowercase()}" }) {
            Text(hazard.label, style = HuecastType.heading, color = c.text)
            Text(text, style = HuecastType.body, color = c.textSecondary)
        }
        OpenIcon(open)
    }
}

@Composable
private fun Timeline(timeline: WarningTimeline, time: TimeFormat, now: Long) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val timeWidth = if (density.fontScale > STACKED_TIMES_MIN_FONT) null else with(density) {
        timeline.steps.maxOf { measurer.measure(stepTime(it, now, time), HuecastType.label).size.width }.toDp()
    }
    Column(Modifier.padding(top = Tokens.Space.xs, bottom = Tokens.Space.lg)) {
        timeline.steps.forEachIndexed { i, step -> key(i) { TimelineStep(step, timeWidth, time, now) } }
        Text("Source: ${timeline.sources.joinToString()}", style = HuecastType.small, color = Huecast.colors.textSecondary, modifier = Modifier.padding(top = Tokens.Space.lg))
    }
}

@Composable
private fun TimelineStep(step: WarningStep, timeWidth: Dp?, time: TimeFormat, now: Long) {
    val c = Huecast.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md)) {
        if (timeWidth != null) StepTime(step, time, now, Modifier.width(timeWidth).padding(top = Tokens.Space.xxs))
        Rail(step.level)
        Column(Modifier.weight(1f).padding(bottom = if (step.level == null) Tokens.Space.sm else Tokens.Space.lg)) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs)) {
                if (timeWidth == null) StepTime(step, time, now)
                val spoken = listOf(stepTime(step, now, time, short = false), step.change).filter { it.isNotEmpty() }.joinToString()
                Text(step.change, style = HuecastType.heading, color = c.text, modifier = Modifier.semantics { contentDescription = spoken })
                if (step.sameAs != null) Text(sameAsText(step.sameAs, now, time), style = HuecastType.body, color = c.textSecondary)
                else OfficialTexts(step.alerts.map { it.description }, c.textSecondary)
            }
            if (step.level != null && step.sameAs == null) FullText(step)
        }
    }
}

@Composable
private fun StepTime(step: WarningStep, time: TimeFormat, now: Long, modifier: Modifier = Modifier) =
    Text(stepTime(step, now, time), style = HuecastType.label, color = Huecast.colors.text, softWrap = false, modifier = modifier.clearAndSetSemantics {})

/** The dot of a step and the line to the next one; the end has an empty dot and no line. */
@Composable
private fun Rail(level: Severity?) = Column(
    Modifier.fillMaxHeight().padding(top = Tokens.Space.xs),
    verticalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val dot = Modifier.size(Tokens.Space.md)
    if (level == null) Box(dot.border(Tokens.Space.xxs, Huecast.colors.textSecondary, CircleShape))
    else {
        val color = WeatherPalette.severity(level, LocalColorSet.current)
        Box(dot.background(color, CircleShape))
        Box(Modifier.width(Tokens.Space.xs).weight(1f).background(color, CircleShape))
    }
}

@Composable
private fun FullText(step: WarningStep) {
    val c = Huecast.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.opens(open, "full text") { open = !open }.heightIn(min = Tokens.Size.hit),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Full text", style = HuecastType.label, color = c.textSecondary)
        OpenIcon(open)
    }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        OfficialTexts(step.alerts.flatMap { listOf(it.event, it.usefulHeadline(), it.instruction) }, c.text)
        step.overlapped.groupBy { it.severity }.toSortedMap(compareByDescending { it.ordinalRank() }).forEach { (severity, group) ->
            Text("Also in effect: ${severity.label.lowercase()}", style = HuecastType.label, color = c.text, modifier = Modifier.padding(top = Tokens.Space.xs))
            OfficialTexts(group.flatMap { listOf(it.event, it.usefulHeadline(), it.description, it.instruction) }, c.text)
        }
    }
}

@Composable
private fun OfficialTexts(texts: List<String?>, color: Color) =
    texts.mapNotNull { it?.trim() }.distinct().forEach { Text(it, style = HuecastType.body, color = color) }

private fun isMoreThanAName(c: Char) = c.isDigit() || c in ",.;:"

/** Null when the headline only repeats the name and the place. */
private fun WeatherAlert.usefulHeadline() = headline?.takeUnless { h ->
    h == event || h.removePrefix("$event for ").let { place -> place != h && place.none(::isMoreThanAName) }
}

private const val STACKED_TIMES_MIN_FONT = 1.5f
