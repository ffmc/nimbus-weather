package app.nimbus.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import app.nimbus.domain.Condition

/** Widget background as a bitmap (Glance has no gradients): a plain diagonal gradient coloured by the current weather. */
object SkyBackground {

    fun bitmap(w: Int, h: Int, corner: Float, condition: Condition, isDay: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val (from, to) = gradient(condition, isDay)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), from, to, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        val outside = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, Path.Direction.CW)
            fillType = Path.FillType.INVERSE_WINDING
        }
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawPath(outside, p)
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
}
