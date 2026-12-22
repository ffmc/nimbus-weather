package app.nimbus.ui.icons

import app.nimbus.domain.IconSet
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import app.nimbus.domain.Condition
import kotlin.math.PI
import kotlin.math.sin

/**
 * Draws Nimbus weather icons with android.graphics so the same artwork is used in the
 * Compose UI (animated) and in Home Screen widgets (as bitmaps). Coordinates are in a
 * unit square scaled to the requested size. Not thread-safe: use one instance per thread.
 */
class WeatherIconPainter(private val style: Style) {

    data class Style(
        val sun: Int,
        val moon: Int,
        val cloud: Int,
        val cloudBack: Int,
        val cloudStorm: Int,
        val rain: Int,
        val snow: Int,
        val bolt: Int,
        val fog: Int,
        /** Thickness of rays, drops and fog lines; above 1 keeps them legible at small sizes. */
        val weight: Float = 1f,
        /** Shapes are drawn as lines instead of filled. */
        val outline: Boolean = false,
    )

    enum class Surface { Dark, Light, Widget }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        style = Paint.Style.FILL_AND_STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /**
     * @param phase 0..1 animation phase; every motion loops seamlessly. Use 0 for static icons.
     */
    fun draw(canvas: Canvas, width: Float, height: Float, condition: Condition, isDay: Boolean, phase: Float = 0f) {
        val size = minOf(width, height)
        val save = canvas.saveLayer(0f, 0f, width, height, null)
        canvas.translate((width - size) / 2, (height - size) / 2)
        canvas.scale(size, size)
        val drift = (sin(2 * PI * phase) * 0.012).toFloat()
        when (condition) {
            Condition.Clear -> celestial(canvas, 0.5f, 0.5f, 0.2f, isDay, phase)
            Condition.MostlyClear -> {
                celestial(canvas, 0.44f, 0.44f, 0.18f, isDay, phase)
                cloud(canvas, 0.64f + drift, 0.7f, 0.44f, style.cloud, cut = true)
            }
            Condition.PartlyCloudy -> {
                celestial(canvas, 0.37f, 0.36f, 0.15f, isDay, phase)
                cloud(canvas, 0.56f + drift, 0.6f, 0.66f, style.cloud, cut = true)
            }
            Condition.Cloudy -> {
                cloud(canvas, 0.62f - drift, 0.42f, 0.5f, style.cloudBack)
                cloud(canvas, 0.46f + drift, 0.62f, 0.7f, style.cloud, cut = true)
            }
            Condition.Fog -> {
                cloud(canvas, 0.5f, 0.42f, 0.66f, style.cloud)
                fog(canvas, phase)
            }
            Condition.Drizzle -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloud)
                drops(canvas, 3, 0.75f, phase)
            }
            Condition.Rain -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloud)
                drops(canvas, 4, 1f, phase)
            }
            Condition.HeavyRain -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloudStorm)
                drops(canvas, 6, 1.1f, phase)
            }
            Condition.FreezingRain, Condition.Sleet -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloud)
                drops(canvas, 2, 1f, phase)
                flakes(canvas, 2, phase, offset = 0.5f)
            }
            Condition.Snow -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloud)
                flakes(canvas, 4, phase)
            }
            Condition.HeavySnow -> {
                cloud(canvas, 0.49f + drift, 0.44f, 0.74f, style.cloudStorm)
                flakes(canvas, 6, phase)
            }
            Condition.Thunderstorm -> {
                cloud(canvas, 0.49f + drift, 0.42f, 0.74f, style.cloudStorm)
                drops(canvas, 2, 1f, phase, xs = floatArrayOf(0.3f, 0.72f))
                bolt(canvas, phase)
            }
        }
        canvas.restoreToCount(save)
    }

    fun bitmap(sizePx: Int, condition: Condition, isDay: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), sizePx.toFloat(), sizePx.toFloat(), condition, isDay, 0f)
        return bmp
    }

    // ---- elements ----

    private fun celestial(c: Canvas, cx: Float, cy: Float, r: Float, isDay: Boolean, phase: Float) =
        if (isDay) sun(c, cx, cy, r, phase) else moon(c, cx, cy, r * 1.05f)

    private fun sun(c: Canvas, cx: Float, cy: Float, r: Float, phase: Float) {
        val body = shapePaint(style.sun)
        c.drawCircle(cx, cy, r, body)
        stroke.color = style.sun
        stroke.strokeWidth = r * 0.2f * style.weight
        c.save()
        c.rotate(phase * 45f, cx, cy)
        for (i in 0 until 8) {
            c.drawLine(cx, cy - r * 1.4f, cx, cy - r * 1.78f, stroke)
            c.rotate(45f, cx, cy)
        }
        c.restore()
    }

    /** The paint for a solid shape in this style: filled, or its outline. */
    private fun shapePaint(color: Int): Paint {
        if (!style.outline) return fill.apply { this.color = color }
        return stroke.apply {
            this.color = color
            strokeWidth = if (this@WeatherIconPainter.style.weight > 1f) 0.065f else 0.05f
            strokeJoin = Paint.Join.ROUND
        }
    }

    private val moonPath = Path()
    private val cutPath = Path()

    private fun moon(c: Canvas, cx: Float, cy: Float, r: Float) {
        moonPath.reset()
        moonPath.addCircle(cx, cy, r, Path.Direction.CW)
        cutPath.reset()
        cutPath.addCircle(cx + r * 0.55f, cy - r * 0.38f, r * 0.82f, Path.Direction.CW)
        moonPath.op(cutPath, Path.Op.DIFFERENCE)
        c.drawPath(moonPath, shapePaint(style.moon))
    }

    private val cloudPath = Path()
    private val tmp = Path()
    private val rect = RectF()

    private fun buildCloud(cx: Float, cy: Float, w: Float): Path {
        cloudPath.reset()
        rect.set(cx - w * 0.42f, cy - w * 0.02f, cx + w * 0.45f, cy + w * 0.21f)
        cloudPath.addRoundRect(rect, w * 0.115f, w * 0.115f, Path.Direction.CW)
        circle(cx - w * 0.21f, cy + w * 0.02f, w * 0.19f)
        circle(cx + w * 0.06f, cy - w * 0.06f, w * 0.27f)
        circle(cx + w * 0.3f, cy + w * 0.06f, w * 0.15f)
        return cloudPath
    }

    private fun circle(x: Float, y: Float, r: Float) {
        tmp.reset()
        tmp.addCircle(x, y, r, Path.Direction.CW)
        cloudPath.op(tmp, Path.Op.UNION)
    }

    /** @param cut erase a thin margin around the cloud first, separating it from what is behind. */
    private fun cloud(c: Canvas, cx: Float, cy: Float, w: Float, color: Int, cut: Boolean = false) {
        val path = buildCloud(cx, cy, w)
        if (cut) {
            clear.strokeWidth = 0.05f
            c.drawPath(path, clear)
        }
        c.drawPath(path, shapePaint(color))
    }

    private fun drops(
        c: Canvas,
        n: Int,
        speed: Float,
        phase: Float,
        xs: FloatArray? = null,
    ) {
        stroke.color = style.rain
        stroke.strokeWidth = 0.045f * style.weight
        val positions = xs ?: FloatArray(n) { 0.31f + 0.4f * it / (n - 1) }
        positions.forEachIndexed { i, x ->
            // Each drop falls from just under the cloud and fades out; staggered per drop.
            val t = ((phase * 4 * speed + i * 0.37f) % 1f)
            val y = 0.68f + t * 0.2f
            val alpha = if (phase == 0f) 255 else (255 * (1f - t * t)).toInt()
            stroke.alpha = alpha
            val yy = if (phase == 0f) 0.7f + (i % 2) * 0.08f else y
            c.drawLine(x + 0.02f, yy, x - 0.015f, yy + 0.11f, stroke)
        }
        stroke.alpha = 255
    }

    private fun flakes(c: Canvas, n: Int, phase: Float, offset: Float = 0f) {
        fill.color = style.snow
        for (i in 0 until n) {
            val x = 0.3f + 0.42f * (i + 0.5f) / n + (i % 2) * 0.02f
            val t = ((phase * 2 + offset + i * 0.31f) % 1f)
            val y = if (phase == 0f) 0.72f + ((i + offset * 2).toInt() % 2) * 0.1f else 0.68f + t * 0.24f
            val sway = if (phase == 0f) 0f else (sin(2 * PI * (t + i * 0.25f)) * 0.02f).toFloat()
            fill.alpha = if (phase == 0f) 255 else (255 * (1f - t * t)).toInt()
            c.drawCircle(x + sway, y, 0.036f * style.weight, fill)
        }
        fill.alpha = 255
    }

    private val boltPath = Path()

    private fun bolt(c: Canvas, phase: Float) {
        boltPath.reset()
        boltPath.moveTo(0.54f, 0.6f)
        boltPath.lineTo(0.42f, 0.79f)
        boltPath.lineTo(0.51f, 0.79f)
        boltPath.lineTo(0.46f, 0.96f)
        boltPath.lineTo(0.64f, 0.72f)
        boltPath.lineTo(0.55f, 0.72f)
        boltPath.lineTo(0.6f, 0.6f)
        boltPath.close()
        val paint = shapePaint(style.bolt)
        // A quick double flash once per cycle.
        paint.alpha = if (phase == 0f) 255 else {
            val p = (phase * 2) % 1f
            if (p in 0.0f..0.05f || p in 0.1f..0.14f) 255 else 170
        }
        c.drawPath(boltPath, paint)
        paint.alpha = 255
    }

    private fun fog(c: Canvas, phase: Float) {
        stroke.color = style.fog
        stroke.strokeWidth = 0.045f * style.weight
        val shift = (sin(2 * PI * phase) * 0.03).toFloat()
        c.drawLine(0.22f + shift, 0.72f, 0.7f + shift, 0.72f, stroke)
        c.drawLine(0.32f - shift, 0.82f, 0.8f - shift, 0.82f, stroke)
        c.drawLine(0.26f + shift, 0.92f, 0.6f + shift, 0.92f, stroke)
    }

    companion object {
        fun style(set: IconSet, surface: Surface): Style = when (set) {
            IconSet.Soft -> soft(surface)
            IconSet.Outline -> soft(surface).copy(outline = true)
            IconSet.Vivid -> vivid(surface)
            IconSet.Mono -> mono(surface)
        }

        private fun soft(surface: Surface) = when (surface) {
            Surface.Dark -> style(0xFFFFB84D, 0xFFE3E7EF, 0xFFD3D9E2, 0xFF7F8896, 0xFF8D95A3, 0xFF5EA2F0, 0xFFE6ECF7, 0xFFFFD34D, 0xFF8F97A3)
            Surface.Light -> style(0xFFF5A623, 0xFF9AA6BE, 0xFFC4CCD7, 0xFF96A0AE, 0xFF8B94A2, 0xFF3D86DA, 0xFF9DB4E0, 0xFFF5B800, 0xFFA4AAB4)
            // High contrast for the widget's blue-grey sky gradients.
            Surface.Widget -> style(0xFFFFD24D, 0xFFFFF0C2, 0xFFFFFFFF, 0xFFC5CFDD, 0xFFB7C0CF, 0xFFA8DCFF, 0xFFFFFFFF, 0xFFFFE14D, 0xFFE6ECF3).copy(weight = 1.6f)
        }

        private fun vivid(surface: Surface) = when (surface) {
            Surface.Dark -> style(0xFFFFC400, 0xFFFFE27A, 0xFFE8F0FF, 0xFF6F93D6, 0xFF8A7BD8, 0xFF2FB8FF, 0xFF9FE8FF, 0xFFFFE000, 0xFF7FB0E0)
            Surface.Light -> style(0xFFFF9800, 0xFF6C7BE0, 0xFF8FBBF5, 0xFF5B86D6, 0xFF6A5ACD, 0xFF0077E6, 0xFF22A7E0, 0xFFF2A900, 0xFF5F93C8)
            Surface.Widget -> style(0xFFFFC400, 0xFFFFE27A, 0xFFFFFFFF, 0xFF9CC4FF, 0xFFB9A8FF, 0xFF4FD0FF, 0xFFD6F6FF, 0xFFFFE000, 0xFFBFE0FF).copy(weight = 1.6f)
        }

        /** One ink for everything, with a dimmer shade for the cloud behind. */
        private fun mono(surface: Surface): Style {
            val (ink, dim) = when (surface) {
                Surface.Dark -> 0xFFE6EBF2 to 0xFF8B93A1
                Surface.Light -> 0xFF4A5565 to 0xFF98A1AE
                Surface.Widget -> 0xFFFFFFFF to 0xFFB9C4D4
            }
            val base = style(ink, ink, ink, dim, ink, ink, ink, ink, ink)
            return if (surface == Surface.Widget) base.copy(weight = 1.6f) else base
        }

        private fun style(sun: Long, moon: Long, cloud: Long, cloudBack: Long, cloudStorm: Long, rain: Long, snow: Long, bolt: Long, fog: Long) =
            Style(
                sun.toInt(), moon.toInt(), cloud.toInt(), cloudBack.toInt(), cloudStorm.toInt(),
                rain.toInt(), snow.toInt(), bolt.toInt(), fog.toInt(),
            )
    }
}
