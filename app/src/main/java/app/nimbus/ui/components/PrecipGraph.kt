package app.nimbus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nimbus.domain.Summary
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Inter
import app.nimbus.ui.theme.Nimbus
import kotlin.math.ln

/** Maps mm/h onto 0..1 with a log curve so light rain is visible but heavy rain still fits. */
private fun level(mmPerHour: Double): Float = (ln(1 + mmPerHour) / ln(1 + 16.0)).toFloat().coerceIn(0f, 1f)

/** Dark Sky–style minute-by-minute precipitation for the next hour. */
@Composable
fun NextHourCard(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val series = remember(bundle.fetchedAt, now / 60) { Summary.minuteSeries(bundle.minutely, now) }
    NimbusCard(modifier) {
        SectionLabel("Next hour")
        Spacer(Modifier.height(6.dp))
        Text(Summary.nextHour(bundle, now), style = MaterialTheme.typography.titleMedium, color = Nimbus.colors.text)
        Spacer(Modifier.height(14.dp))
        PrecipGraph(series, Modifier.fillMaxWidth().height(132.dp))
    }
}

@Composable
fun PrecipGraph(series: List<Double>, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, color = c.textTertiary)
    Canvas(modifier) {
        val axisH = 20.dp.toPx()
        val labelW = 64.dp.toPx()
        val chartW = size.width - labelW
        val chartH = size.height - axisH
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))

        // Intensity guide lines.
        listOf("Heavy" to 7.6, "Moderate" to 2.5, "Light" to 0.5).forEach { (name, v) ->
            val y = chartH * (1 - level(v))
            drawLine(c.divider, Offset(0f, y), Offset(chartW, y), 1.dp.toPx(), pathEffect = dash)
            val t = measurer.measure(name, labelStyle)
            drawText(t, topLeft = Offset(chartW + 8.dp.toPx(), y - t.size.height / 2))
        }

        // Area under the intensity curve.
        val n = series.size - 1
        fun pt(i: Int) = Offset(chartW * i / n, chartH * (1 - level(series[i])))
        val line = Path().apply {
            moveTo(pt(0).x, pt(0).y)
            for (i in 1..n) lineTo(pt(i).x, pt(i).y)
        }
        val area = Path().apply {
            addPath(line)
            lineTo(chartW, chartH)
            lineTo(0f, chartH)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(c.precip.copy(alpha = 0.55f), c.precip.copy(alpha = 0.08f)), 0f, chartH))
        drawPath(line, c.precip, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawLine(c.divider, Offset(0f, chartH), Offset(chartW, chartH), 1.dp.toPx())

        // Time axis.
        listOf(0, 10, 20, 30, 40, 50, 60).forEach { m ->
            val x = chartW * m / 60
            val label = if (m == 0) "Now" else "${m}m"
            val t = measurer.measure(label, labelStyle)
            val tx = (x - t.size.width / 2).coerceIn(0f, chartW - t.size.width)
            drawText(t, topLeft = Offset(tx, chartH + 6.dp.toPx()))
        }
    }
}
