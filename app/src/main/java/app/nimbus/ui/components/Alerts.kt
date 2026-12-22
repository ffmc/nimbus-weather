package app.nimbus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nimbus.domain.Severity
import app.nimbus.domain.TimeFormat
import app.nimbus.domain.WeatherAlert
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.WeatherPalette

@Composable
fun AlertChip(alert: WeatherAlert, more: Int, time: TimeFormat, now: Long, onClick: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val color = WeatherPalette.severity(alert.severity)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .clip(shape)
            .background(color.copy(alpha = if (c.isDark) 0.16f else 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            buildString {
                append(alert.event)
                append(" · ")
                append(alertWindow(alert, time, now))
                if (more > 0) append(" · +$more")
            },
            style = MaterialTheme.typography.labelLarge,
            color = c.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).padding(vertical = 6.dp),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = c.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

/** A closed warning or card, shrunk to a chip that brings it back when tapped. */
@Composable
fun HiddenChip(icon: Painter, label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nimbus.colors
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .clip(shape)
            .background(color.copy(alpha = if (c.isDark) 0.16f else 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .clickable(onClickLabel = "Show", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.text)
    }
}

fun alertWindow(alert: WeatherAlert, time: TimeFormat, now: Long): String {
    val onset = alert.onset
    val expires = alert.expires
    return when {
        onset != null && onset > now -> "From ${time.relativeDay(onset, now, short = false).let { if (it == "Today") "" else "$it " }}${time.clock(onset)}"
        expires != null -> "Until ${time.relativeDay(expires, now, short = false).let { if (it == "Today") "" else "$it " }}${time.clock(expires)}"
        else -> "In effect"
    }
}

private fun severityLabel(s: Severity) = when (s) {
    Severity.Extreme -> "Extreme"
    Severity.Severe -> "Severe"
    Severity.Moderate -> "Moderate"
    Severity.Minor -> "Minor"
    Severity.Unknown -> "Advisory"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSheet(alerts: List<WeatherAlert>, time: TimeFormat, now: Long, onDismiss: () -> Unit) {
    val c = Nimbus.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            alerts.forEachIndexed { i, alert ->
                if (i > 0) Spacer(Modifier.height(28.dp))
                val color = WeatherPalette.severity(alert.severity)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(severityLabel(alert.severity).uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(alertWindow(alert, time, now), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                Spacer(Modifier.height(10.dp))
                Text(alert.event, style = MaterialTheme.typography.headlineMedium, color = c.text)
                alert.headline?.takeIf { it != alert.event }?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                }
                alert.description?.let {
                    Spacer(Modifier.height(14.dp))
                    Text(it.trim(), style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
                alert.instruction?.let {
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("What to do")
                    Spacer(Modifier.height(4.dp))
                    Text(it.trim(), style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
                Spacer(Modifier.height(14.dp))
                Text("Source: ${alert.source}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
            }
        }
    }
}
