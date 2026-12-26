package app.nimbus.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.nimbus.Notifications
import app.nimbus.graph
import java.util.concurrent.TimeUnit

object WidgetScheduler {
    private const val PERIODIC = "widget-refresh"
    private const val NOW = "widget-refresh-now"
    private const val REDRAW = "widget-redraw"

    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(context: Context, minutes: Int, replace: Boolean = false) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(minutes.toLong().coerceAtLeast(15), TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC,
            if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /** Redraws from the cache when a headline or warning is due to change. */
    fun redrawAt(context: Context, epoch: Long, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<WidgetRedrawWorker>()
            .setInitialDelay((epoch * 1000 - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(REDRAW, policy, request)
    }

    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>().setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }
}

object WidgetUpdater {
    suspend fun updateAll(context: Context, redraw: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        update(context, NimbusWidget())
        update(context, DailyWidget())
        if (update(context, OutlookWidget())) {
            WidgetData.load(context, fetch = false)?.outlook?.changesAt?.let { WidgetScheduler.redrawAt(context, it, redraw) }
        }
    }

    private suspend fun update(context: Context, widget: GlanceAppWidget): Boolean {
        val ids = GlanceAppWidgetManager(context).getGlanceIds(widget.javaClass)
        ids.forEach { id ->
            updateAppWidgetState(context, id) { it[REFRESH_KEY] = System.currentTimeMillis() }
            widget.update(context, id)
        }
        return ids.isNotEmpty()
    }
}

class WidgetRedrawWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Replacing the redraw work from inside it would cancel this run, so the next one is appended.
        WidgetUpdater.updateAll(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

/** Refreshes the widget forecast in the background and posts notifications for new severe alerts. */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val g = applicationContext.graph
        val chosen = g.settings.chosenWidgetPlace()
        val place = g.repository.locationPlace() ?: chosen ?: return Result.success()
        val bundle = try {
            if (chosen != null && chosen.id != place.id) g.repository.weather(chosen, force = true)
            // Warnings are always for the location, whatever city the widgets show.
            g.repository.weather(place, force = true)
        } catch (e: Exception) {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
        WidgetUpdater.updateAll(applicationContext)

        // Alerts that cannot be posted stay unmarked, so they go out once notifications are allowed.
        if (g.settings.current().alertNotifications && Notifications.canNotify(applicationContext) && bundle.alerts.isNotEmpty()) {
            val fresh = g.settings.markNotified(bundle.alerts.map { it.id })
            bundle.alerts.filter { it.id in fresh }.forEach { Notifications.showAlert(applicationContext, place, it) }
        }
        return Result.success()
    }
}
