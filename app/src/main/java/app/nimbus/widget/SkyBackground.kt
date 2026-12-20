package app.nimbus.widget

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import app.nimbus.domain.Condition
import java.util.Random
import kotlin.math.min

/** Widget background drawn as a bitmap (Glance has no gradients): a sky that follows the weather, with sun, moon, stars, clouds and precipitation. */
object SkyBackground {

    fun bitmap(w: Int, h: Int, corner: Float, condition: Condition, isDay: Boolean, seed: Long): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(seed)
        val (top, bottom) = gradient(condition, isDay)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        val clearish = condition == Condition.Clear || condition == Condition.MostlyClear || condition == Condition.PartlyCloudy
        val u = min(w, h).toFloat()
        if (!isDay && clearish) stars(c, p, rnd, w, h, if (condition == Condition.PartlyCloudy) 0.5f else 1f)
        if (clearish) {
            if (isDay) sun(c, p, w * 0.84f, h * 0.24f, u) else moon(c, p, w * 0.84f, h * 0.24f, u, top)
        }

        val cloudColor = when {
            !isDay && clearish -> 0xFFB6C2DC.toInt()
            !isDay -> 0xFF8E9BB0.toInt()
            condition.isPrecip -> 0xFF2B374A.toInt()
            condition == Condition.Cloudy || condition == Condition.Fog -> 0xFF8C9DB0.toInt()
            else -> 0xFFE6EEF8.toInt()
        }
        when (condition) {
            Condition.Clear -> {}
            Condition.MostlyClear -> cloud(c, p, w * 0.62f, h * 0.30f, u * 0.55f, cloudColor, 0.4f)
            Condition.PartlyCloudy -> {
                cloud(c, p, w * 0.70f, h * 0.30f, u * 0.75f, cloudColor, 0.4f)
                cloud(c, p, w * 0.93f, h * 0.46f, u * 0.55f, cloudColor, 0.35f)
            }
            Condition.Fog -> fog(c, p, w, h)
            else -> {
                val dark = condition.isPrecip
                val n = 5
                for (i in 0 until n) {
                    cloud(c, p, w * (0.08f + 0.9f * i / (n - 1)) + rnd.nextInt(30), h * (0.05f + 0.1f * rnd.nextFloat()), u * (0.7f + 0.3f * rnd.nextFloat()), cloudColor, if (dark) 0.55f else 0.45f)
                }
                if (condition == Condition.Thunderstorm) bolt(c, p, w * 0.78f, h * 0.2f, u)
            }
        }
        if (condition.isPrecip) {
            val snow = condition == Condition.Snow || condition == Condition.HeavySnow
            if (snow) flakes(c, p, rnd, w, h, if (condition == Condition.HeavySnow) 1.8f else 1f)
            else rain(c, p, rnd, w, h, if (condition == Condition.HeavyRain || condition == Condition.Thunderstorm) 1.7f else 1f)
        }

        p.shader = LinearGradient(0f, h * 0.45f, 0f, h.toFloat(), 0x00000000, 0x40000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        val outside = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, Path.Direction.CW)
            fillType = Path.FillType.INVERSE_WINDING
        }
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawPath(outside, p)
        p.xfermode = null
        return bmp
    }

    private fun gradient(c: Condition, day: Boolean): Pair<Int, Int> = if (day) when (c) {
        Condition.Clear, Condition.MostlyClear -> 0xFF2A6CC8.toInt() to 0xFF5B9FE4.toInt()
        Condition.PartlyCloudy -> 0xFF3A76C0.toInt() to 0xFF6BA2D6.toInt()
        Condition.Cloudy -> 0xFF5C7086.toInt() to 0xFF8296AA.toInt()
        Condition.Fog -> 0xFF76848F.toInt() to 0xFFA0ABB5.toInt()
        Condition.Snow, Condition.HeavySnow -> 0xFF6C8199.toInt() to 0xFFA4B5C8.toInt()
        Condition.Thunderstorm -> 0xFF2A2E41.toInt() to 0xFF515870.toInt()
        Condition.HeavyRain -> 0xFF2E3B4F.toInt() to 0xFF546478.toInt()
        else -> 0xFF3E506A.toInt() to 0xFF6A7E96.toInt()
    } else when (c) {
        Condition.Clear, Condition.MostlyClear -> 0xFF070E2A.toInt() to 0xFF2A3F78.toInt()
        Condition.PartlyCloudy -> 0xFF0C1530.toInt() to 0xFF2D3E69.toInt()
        Condition.Cloudy -> 0xFF19212F.toInt() to 0xFF3A4658.toInt()
        Condition.Fog -> 0xFF29313B.toInt() to 0xFF4B5663.toInt()
        Condition.Snow, Condition.HeavySnow -> 0xFF29344A.toInt() to 0xFF54647C.toInt()
        Condition.Thunderstorm -> 0xFF14131F.toInt() to 0xFF38364E.toInt()
        else -> 0xFF111A2B.toInt() to 0xFF34435A.toInt()
    }

    private fun stars(c: Canvas, p: Paint, rnd: Random, w: Int, h: Int, density: Float) {
        val n = (w * h / 9000f * density).toInt()
        repeat(n) {
            p.color = 0xFFFFFFFF.toInt()
            p.alpha = (80 + rnd.nextInt(175))
            c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.8f, 0.8f + rnd.nextFloat() * 1.6f, p)
        }
        p.alpha = 255
    }

    private fun sun(c: Canvas, p: Paint, x: Float, y: Float, u: Float) {
        p.shader = RadialGradient(x, y, u * 0.9f, intArrayOf(0x88FFF1BD.toInt(), 0x33FFE08A, 0x00FFE08A), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, u * 0.9f, p)
        p.shader = null
        p.color = 0xFFFFF0B8.toInt()
        c.drawCircle(x, y, u * 0.12f, p)
    }

    private fun moon(c: Canvas, p: Paint, x: Float, y: Float, u: Float, sky: Int) {
        p.shader = RadialGradient(x, y, u * 0.6f, intArrayOf(0x33DCE6FF, 0x00DCE6FF), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, u * 0.6f, p)
        p.shader = null
        val r = u * 0.11f
        val moon = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        val cut = Path().apply { addCircle(x + r * 0.55f, y - r * 0.25f, r * 0.88f, Path.Direction.CW) }
        moon.op(cut, Path.Op.DIFFERENCE)
        p.color = 0xFFF4F1E2.toInt()
        c.drawPath(moon, p)
    }

    private fun cloud(c: Canvas, p: Paint, x: Float, y: Float, size: Float, color: Int, alpha: Float) {
        val r = size * 0.22f
        p.color = color
        p.alpha = (alpha * 255).toInt()
        p.maskFilter = BlurMaskFilter(r * 0.22f, BlurMaskFilter.Blur.NORMAL)
        c.drawCircle(x - r * 1.5f, y + r * 0.35f, r * 0.75f, p)
        c.drawCircle(x - r * 0.55f, y - r * 0.25f, r * 1.05f, p)
        c.drawCircle(x + r * 0.55f, y - r * 0.05f, r * 0.9f, p)
        c.drawCircle(x + r * 1.5f, y + r * 0.35f, r * 0.7f, p)
        c.drawRoundRect(RectF(x - r * 2.1f, y + r * 0.1f, x + r * 2.1f, y + r * 1.05f), r * 0.5f, r * 0.5f, p)
        p.maskFilter = null
        p.alpha = 255
    }

    private fun fog(c: Canvas, p: Paint, w: Int, h: Int) {
        for (i in 0 until 4) {
            val y = h * (0.2f + 0.2f * i)
            p.shader = LinearGradient(0f, y - 18f, 0f, y + 18f, intArrayOf(0x00FFFFFF, 0x40FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, y - 18f, w.toFloat(), y + 18f, p)
        }
        p.shader = null
    }

    private fun rain(c: Canvas, p: Paint, rnd: Random, w: Int, h: Int, density: Float) {
        p.color = 0xFFCFE4FF.toInt()
        p.alpha = 70
        p.strokeWidth = 2.2f
        p.strokeCap = Paint.Cap.ROUND
        repeat((w * h / 3200f * density).toInt()) {
            val x = rnd.nextFloat() * w
            val y = h * 0.2f + rnd.nextFloat() * h * 0.8f
            val len = 18f + rnd.nextFloat() * 18f
            c.drawLine(x, y, x - len * 0.28f, y + len, p)
        }
        p.alpha = 255
    }

    private fun flakes(c: Canvas, p: Paint, rnd: Random, w: Int, h: Int, density: Float) {
        p.color = 0xFFFFFFFF.toInt()
        repeat((w * h / 5000f * density).toInt()) {
            p.alpha = 110 + rnd.nextInt(120)
            c.drawCircle(rnd.nextFloat() * w, h * 0.2f + rnd.nextFloat() * h * 0.8f, 1.6f + rnd.nextFloat() * 2.4f, p)
        }
        p.alpha = 255
    }

    private fun bolt(c: Canvas, p: Paint, x: Float, y: Float, u: Float) {
        val s = u * 0.18f
        val path = Path().apply {
            moveTo(x + s * 0.2f, y)
            lineTo(x - s * 0.5f, y + s * 1.1f)
            lineTo(x - s * 0.05f, y + s * 1.1f)
            lineTo(x - s * 0.35f, y + s * 2.1f)
            lineTo(x + s * 0.55f, y + s * 0.85f)
            lineTo(x + s * 0.1f, y + s * 0.85f)
            close()
        }
        p.color = 0xFFFFE27A.toInt()
        p.alpha = 230
        c.drawPath(path, p)
        p.alpha = 255
    }
}
