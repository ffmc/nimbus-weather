package app.nimbus.ui.icons

import app.nimbus.domain.IconSet
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalInspectionMode
import app.nimbus.domain.Condition
import app.nimbus.ui.theme.Nimbus

val LocalIconSet = compositionLocalOf { IconSet.Soft }

@Composable
fun rememberIconPainter(): WeatherIconPainter {
    val dark = Nimbus.colors.isDark
    val set = LocalIconSet.current
    return remember(dark, set) {
        val surface = if (dark) WeatherIconPainter.Surface.Dark else WeatherIconPainter.Surface.Light
        WeatherIconPainter(WeatherIconPainter.style(set, surface))
    }
}

/** A weather icon; animated by default (sun rays turn, rain falls, clouds drift). */
@Composable
fun WeatherIcon(condition: Condition, isDay: Boolean, modifier: Modifier = Modifier, animated: Boolean = true) {
    val painter = rememberIconPainter()
    val animate = animated && !LocalInspectionMode.current
    if (animate) {
        val transition = rememberInfiniteTransition(label = "icon")
        val phase = transition.animateFloat(
            initialValue = 0.0001f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
            label = "phase",
        )
        Canvas(modifier) { drawIcon(painter, condition, isDay, phase.value) }
    } else {
        Canvas(modifier) { drawIcon(painter, condition, isDay, 0f) }
    }
}

fun DrawScope.drawIcon(painter: WeatherIconPainter, condition: Condition, isDay: Boolean, phase: Float = 0f) {
    drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, condition, isDay, phase) }
}
