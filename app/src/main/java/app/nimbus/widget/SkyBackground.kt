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
import androidx.compose.ui.graphics.toArgb
import app.nimbus.domain.Condition
import app.nimbus.ui.theme.WeatherPalette

/** Widget background as a bitmap (Glance has no gradients): a plain diagonal gradient coloured by the current weather. */
object SkyBackground {

    fun bitmap(w: Int, h: Int, corner: Float, condition: Condition, isDay: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val (from, to) = WeatherPalette.skyGradient(condition, isDay).let { it.first.toArgb() to it.second.toArgb() }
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

    /** A plain rounded background in the app's dark or light surface colour. */
    fun plain(w: Int, h: Int, corner: Float, light: Boolean, grey: Boolean = false): Bitmap =
        solid(w, h, corner, if (light) 0xFFF1F4F9.toInt() else if (grey) 0xFF2A2C30.toInt() else 0xFF1A212C.toInt())

    fun solid(w: Int, h: Int, corner: Float, color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = color
        Canvas(bmp).drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, p)
        return bmp
    }
}
