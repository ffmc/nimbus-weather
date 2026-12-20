package app.nimbus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.UnitFormatter
import app.nimbus.domain.UnitSystem
import app.nimbus.domain.WeatherBundle
import app.nimbus.ui.theme.Nimbus

/** Display preferences available throughout the UI. */
data class Formats(val units: UnitFormatter, val is24h: Boolean) {
    fun time(bundle: WeatherBundle) = TimeFormat(bundle.utcOffsetSeconds, is24h)
}

val LocalFormats = compositionLocalOf { Formats(UnitFormatter(UnitSystem.Metric), true) }

val CardShape = RoundedCornerShape(24.dp)

@Composable
fun NimbusCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Nimbus.colors
    Column(
        modifier
            .clip(CardShape)
            .background(c.surface.copy(alpha = if (c.isDark) 0.82f else 0.9f))
            .border(1.dp, c.divider.copy(alpha = if (c.isDark) 0.7f else 0.9f), CardShape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = Nimbus.colors.textSecondary,
    )
}
