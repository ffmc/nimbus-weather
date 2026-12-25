package app.nimbus.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import app.nimbus.data.DarkStyle
import app.nimbus.data.Settings
import app.nimbus.data.ThemeMode
import app.nimbus.domain.GlanceChart
import app.nimbus.domain.Signal
import app.nimbus.domain.UnitSystem
import app.nimbus.graph
import app.nimbus.ui.settings.GlanceOptions
import app.nimbus.ui.theme.Nimbus
import app.nimbus.ui.theme.NimbusTheme
import kotlinx.coroutines.launch

/** Shown when a Nimbus Glance widget is added or edited: which alerts and chart it shows. */
class OutlookConfigActivity : ComponentActivity() {
    private var settings by mutableStateOf<Settings?>(null)
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without Done cancels adding the widget.
        setResult(RESULT_CANCELED, result)
        lifecycleScope.launch { settings = graph.settings.current() }
        setContent {
            val s = settings ?: return@setContent
            val dark = when (s.theme) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            NimbusTheme(dark, grey = s.darkStyle == DarkStyle.Grey) {
                OutlookConfig(s.hiddenSignals, s.glanceChart, s.units, { settings = s.copy(hiddenSignals = it) }, { settings = s.copy(glanceChart = it) }) {
                    if (!saving) {
                        saving = true
                        lifecycleScope.launch {
                            graph.settings.setHiddenSignals(s.hiddenSignals)
                            graph.settings.setGlanceChart(s.glanceChart)
                            // Android sends no first update to a widget with a setup screen.
                            OutlookWidget().update(this@OutlookConfigActivity, GlanceAppWidgetManager(this@OutlookConfigActivity).getGlanceIdBy(widgetId))
                            WidgetUpdater.updateAll(this@OutlookConfigActivity)
                            setResult(RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OutlookConfig(
    hidden: Set<Signal>, chart: GlanceChart, units: UnitSystem,
    onHidden: (Set<Signal>) -> Unit, onChart: (GlanceChart) -> Unit, onDone: () -> Unit,
) {
    val c = Nimbus.colors
    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Nimbus Glance", style = MaterialTheme.typography.titleLarge, color = c.text)
        Text(
            "Choose what to show. You can change this later in the app, in Settings > Widgets. The choice applies to every Nimbus Glance widget.",
            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
        )
        GlanceOptions(hidden, chart, units, onHidden, onChart)
        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(containerColor = c.control, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Done") }
    }
}
