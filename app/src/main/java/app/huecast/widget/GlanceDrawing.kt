package app.huecast.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import app.huecast.R
import app.huecast.domain.OutlookHour
import app.huecast.domain.OutlookLine
import app.huecast.domain.Hazard
import app.huecast.domain.Signal
import app.huecast.domain.ColorSet
import app.huecast.ui.components.BlockPainter
import app.huecast.ui.components.BoardColors
import app.huecast.ui.components.GAP
import app.huecast.ui.components.LARGE_TEXT
import app.huecast.ui.components.SPACE
import app.huecast.ui.components.STRONG
import app.huecast.ui.components.WET
import app.huecast.ui.components.dayCell
import app.huecast.ui.components.hazardMark
import app.huecast.ui.components.windStep
import app.huecast.ui.theme.Tokens

private val PAD_X = Tokens.Widget.paddingHorizontal.toFloat()

/** Draws the widget at [w] by [h] dp: the temperature now, one sentence, and one row of blocks that shows the same. */
internal class GlanceDrawing(
    context: Context,
    canvas: Canvas,
    private val light: Boolean,
    private val fs: TextScale,
    private val w: Float,
    private val h: Float,
) : BlockPainter(context, canvas, fs.dp(Tokens.Widget.axisSize)) {
    private val metric = fs.dp(Tokens.Widget.metricSize)
    /** One launcher row: the temperature moves beside the sentence, and with [wide] beside the blocks too. */
    private val short = h < 60 + 80 * fs.rows
    private val wide = w >= (if (short) 290 else 230) * fs.rows
    private val padY = if (short) Tokens.Space.sm.value else Tokens.Widget.paddingVertical.toFloat()
    private val under = axis * 1.25f + GAP

    private lateinit var m: WidgetModel

    /** The days shown on a quiet day. */
    var days = 0
        private set

    /** Returns what the widget says, for screen readers. */
    fun draw(model: WidgetModel?): String {
        c = BoardColors(light, model?.palette ?: ColorSet.Standard)
        rect(0f, 0f, w, h, Tokens.Board.corner, c.background)
        if (model == null) return message("Open Huecast to set up", w, h, metric, PAD_X)
        m = model
        units = model.units
        val place = m.bundle.place.name
        val now = degrees(m.temperature)
        val line = m.outlook.lines.first()
        val step = if (short) 2 else if (!wide || h < 230 * fs.rows) 1 else 0
        val room = h - padY * 2
        val full = w - PAD_X * 2
        val sentence = if (step == 1 && !wide) 2 else step
        val size = fs.dp(Tokens.Widget.glanceSentenceSizes[sentence])
        fun temperature(x: Float, y: Float, size: Float) = label(now, x, y, size, c.temperatureText(m.temperature, size >= fs.dp(LARGE_TEXT)), true)

        if (short) {
            val big = minOf(fs.dp(Tokens.Widget.glanceTemperatureSizes[if (wide) 2 else 3]), room - if (wide) 0f else Tokens.Board.track + SPACE)
            val beside = width(now, big, true) + Tokens.Space.lg.value
            val top = if (wide) size * 1.35f else maxOf(big, size * 1.35f)
            val named = room - top - SPACE - under >= Tokens.Board.track
            val blocks = (room - top - SPACE - if (named) under else 0f).coerceAtMost(SHORT_TALLEST)
            val y = (h - top - SPACE - blocks - if (named) under else 0f) / 2
            temperature(PAD_X, if (wide) h / 2 else y + top / 2, big)
            words(line, PAD_X + beside, y + top / 2, full - beside, sentence)
            if (wide) row(line, PAD_X + beside, y + top + SPACE, full - beside, blocks, named) else row(line, PAD_X, y + top + SPACE, full, blocks, named, most = 5)
        } else {
            val big = Tokens.Widget.glanceTemperatureSizes.drop(step).map { fs.dp(it) }.let { all -> all.firstOrNull { width(now, it, true) <= full } ?: all.last() }
            val tall = big * .86f
            val spare = room - tall - size * 1.35f - under
            val blocks = (spare / 2).coerceAtMost(TALLEST)
            val gap = (spare - blocks) / 2
            temperature(PAD_X, padY + tall / 2, big)
            val right = PAD_X + width(now, big, true) + SPACE * 2
            m.outlook.lines.drop(1).firstOrNull { it.signal == Signal.Warning && it.start <= m.now }?.let { sign(it, right, padY + tall / 2, metric * 1.3f) }
            if (wide) label(clip(place, metric, w - PAD_X - right - metric * 2), w - PAD_X, padY + metric * .6f, metric, c.secondary, true, Paint.Align.RIGHT)
            words(line, PAD_X, padY + tall + gap + size * .67f, full, sentence)
            row(line, PAD_X, h - padY - under - blocks, full, blocks, named = true)
        }
        return (listOfNotNull(place, now, line.words.first(), highest(line), line.note) + m.outlook.week.take(days).map { "${it.name} ${if (it.wet) "${it.point.precipProbability}% rain" else it.point.condition.label}" }).joinToString(", ")
    }

    /** The days of a quiet week, or the next 12 hours, with their names below. */
    private fun row(line: OutlookLine, x: Float, y: Float, width: Float, room: Float, named: Boolean, most: Int = 7) {
        val week = m.outlook.week
        // Strong wind that the sentence is not about has its arrows below the blocks, which get lower to make room. On the lowest sizes they share it.
        val gusty = m.outlook.hours.indices.filter { m.outlook.hours[it].let { h -> windStep(h.wind, h.gust) >= STRONG } }
        fun arrows(windy: Boolean) = if (!windy) 0f else if (room >= row * 2) row else room / 2
        if (week.isEmpty()) {
            if (m.outlook.hours.isEmpty()) return
            val arrows = arrows(gusty.isNotEmpty() && line.signal != Signal.Gusts && !(line.signal == Signal.Warning && line.hazard == Hazard.Wind))
            val height = room - arrows
            val each = column(width)
            if (line.signal in TEMPERATURES) steps(x, y, width, height)
            else m.outlook.hours.forEachIndexed { i, hour ->
                val color = color(line, hour)
                fallBlock(x + i * (each + GAP), y, each, height, color)
                if (line.signal == Signal.Rain && color != c.quiet) chance(hour.chance, x + i * (each + GAP), y, each, height, color)
            }
            if (arrows > 0) m.outlook.hours[gusty.maxBy { m.outlook.hours[it].gust }].let {
                val step = windStep(it.wind, it.gust)
                val from = x + gusty.first() * (each + GAP)
                val to = x + gusty.last() * (each + GAP) + each
                val wide = windWidth(step)
                wind(step, it.direction, ((from + to - wide) / 2).coerceIn(x, x + width - wide), y + height + GAP / 2, wide, minOf(row, arrows))
            }
            if (named) times(x, y + room + GAP + axis * .65f, width)
            return
        }
        val narrowest = week.maxOf { width(it.name, axis) }
        days = ((width + GAP) / (narrowest + GAP)).toInt().coerceIn(1, minOf(most, week.size))
        val each = (width - GAP * (days - 1)) / days
        val cells = week.take(days).map { dayCell(it.point, it.strip, it.name, m.units, night = it.night) }
        val arrows = arrows(cells.any { it.step >= STRONG })
        val height = room - arrows
        week.take(days).forEachIndexed { i, day ->
            val left = x + i * (each + GAP)
            val cell = cells[i]
            val back = cellBlock(cell, left, y, each, height)
            if (cell.snows && height >= row * 2) {
                val snowflake = axis * 1.1f
                icon(R.drawable.ic_hazard_snow, left + each / 2, y + height / 2 - row / 2, snowflake, c.on(back))
                chance(cell.chance, left, y + height / 2, each, row, back)
            } else if (cell.wet) chance(cell.chance, left, y, each, height, back)
            if (arrows > 0 && cell.step >= STRONG) minOf(each, windWidth(cell.step)).let { wind(cell.step, cell.direction, left + (each - it) / 2, y + height + GAP / 2, it, minOf(row, arrows)) }
            if (named) label(day.name, left + each / 2, y + room + GAP + axis * .65f, axis, if (i == 0) c.ink else c.secondary, align = Paint.Align.CENTER)
        }
    }

    /** The chance of rain in its block, where it fits. */
    private fun chance(chance: Int, x: Float, y: Float, w: Float, h: Float, back: Int) {
        val said = "$chance%"
        if (chance == 0 || h < row || width(said, axis) > w - 1) return
        label(said, x + w / 2, y + h / 2, axis, if (back == c.snow) c.onSnow else c.on(back), align = Paint.Align.CENTER)
    }

    private fun column(width: Float) = (width - GAP * 11) / 12

    /** The temperature of each hour as the height of its block. */
    private fun steps(x: Float, y: Float, width: Float, height: Float) {
        val each = column(width)
        val hours = m.outlook.hours.map { it.temperature }
        val least = height * .3f
        val span = maxOf(hours.max() - hours.min(), SPAN)
        val from = (hours.max() + hours.min() - span) / 2
        hours.forEachIndexed { i, it ->
            val tall = least + (height - least) * ((it - from) / span).toFloat()
            fallBlock(x + i * (each + GAP), y + height - tall, each, tall, c.temperature(it))
        }
    }

    private fun color(line: OutlookLine, hour: OutlookHour): Int {
        val during = hour.end > maxOf(line.start, m.now) && hour.start < line.end
        return when (line.signal) {
            Signal.Warning -> if (during) c.severity(line.severity) else c.quiet
            Signal.Rain -> if (during || hour.likely) c.falling(maxOf(hour.rain, WET), hour.snow) else c.quiet
            Signal.Gusts -> if (hour.gust >= app.huecast.domain.Outlook.GUST) Tokens.Ramp.wind[maxOf(STRONG_LEVEL, Tokens.Steps.wind.indexOfLast { it.second <= hour.wind })].toArgb() else c.quiet
            else -> c.quiet
        }
    }

    /** "Now", then as many times as fit, each at the start of its block. */
    private fun times(x: Float, y: Float, width: Float) {
        val pitch = column(width) + GAP
        val hours = m.outlook.hours
        val names = hours.mapIndexed { i, it -> if (i == 0) "Now" else m.time.hour(it.start) }
        val widest = names.maxOf { width(it, axis) }
        val step = listOf(3, 4, 6).firstOrNull { widest + SPACE * 2 <= it * pitch } ?: 12
        for (i in hours.indices step step) if (i * pitch + width(names[i], axis) <= width) label(names[i], x + i * pitch, y, axis, if (i == 0) c.ink else c.secondary)
    }

    /** The longest words that fit, a shorter word before smaller text. A time or a number alone has its sign. */
    private fun words(line: OutlookLine, x: Float, y: Float, room: Float, step: Int) {
        val sizes = (Tokens.Widget.glanceSentenceSizes.drop(step) + Tokens.Widget.smallSize + Tokens.Widget.axisSize).map { fs.dp(it) }
        val whole = if (line.signal == Signal.Calm) line.words else line.words.dropLast(1)
        for (size in sizes) whole.firstOrNull { width(it, size, true) <= room }?.let {
            label(it, x, y, size, c.ink, true)
            val chance = highest(line) ?: return
            val small = fs.dp(Tokens.Widget.metricSize)
            if (width(it, size, true) + SPACE * 2 + width(chance, small) <= room) label(chance, x + room, y, small, c.secondary, align = Paint.Align.RIGHT)
            return
        }
        for (size in sizes) {
            val lead = signWidth(line, size) + SPACE * 1.5f
            if (lead + width(line.words.last(), size, true) > room) continue
            sign(line, x, y, size)
            return label(line.words.last(), x + lead, y, size, c.ink, true)
        }
        if (signWidth(line, sizes.last()) <= room) sign(line, x, y, sizes.last())
    }

    /** The highest chance of the rain the sentence is about, as an hour's block is too narrow for its own on most sizes. */
    private fun highest(line: OutlookLine) = m.outlook.hours.takeIf { line.signal == Signal.Rain && column(w - PAD_X * 2) <= width("100%", axis) }
        ?.filter { it.end > line.start && it.start < line.end }?.maxOfOrNull { it.chance }?.takeIf { it > 0 }?.let { "$it%" }

    private fun arrows(line: OutlookLine) = m.outlook.hours.filter { it.gust >= app.huecast.domain.Outlook.GUST && it.end > line.start }.maxByOrNull { it.gust }

    private fun signWidth(line: OutlookLine, size: Float) = when {
        line.signal == Signal.Gusts -> windWidth(arrows(line)?.let { windStep(it.wind, it.gust) } ?: 1)
        else -> size * 1.3f
    }

    private fun sign(line: OutlookLine, x: Float, y: Float, size: Float) {
        val width = signWidth(line, size)
        when (line.signal) {
            Signal.Warning -> {
                val back = c.severity(line.severity)
                fill(block(x, y - width / 2, width, width), back)
                icon(hazardMark(line.hazard), x + width / 2, y, width * .75f, c.onSnow)
            }
            Signal.Gusts -> arrows(line)?.let { wind(windStep(it.wind, it.gust), it.direction, x, y - row / 2, width, row) }
            Signal.Rain -> icon(if (line.snow) R.drawable.ic_hazard_snow else R.drawable.ic_rain, x + width / 2, y, width, c.secondary)
            Signal.Heat -> icon(R.drawable.ic_high, x + width / 2, y, width, c.secondary)
            Signal.Drop -> icon(R.drawable.ic_low, x + width / 2, y, width, c.secondary)
            Signal.Calm -> {}
        }
    }
}

private val TEMPERATURES = listOf(Signal.Heat, Signal.Drop, Signal.Calm)

/** Where the blocks stop growing, and on one launcher row. */
private const val TALLEST = 90f
private const val SHORT_TALLEST = 40f

/** The fewest degrees the steps cover. */
private const val SPAN = 8.0

/** Where strong wind starts in the wind colours. */
private const val STRONG_LEVEL = 3
