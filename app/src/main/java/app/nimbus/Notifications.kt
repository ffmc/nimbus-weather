package app.nimbus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.nimbus.domain.Place
import app.nimbus.domain.Severity
import app.nimbus.domain.WeatherAlert

object Notifications {
    private const val ALERTS = "alerts"

    fun createChannels(context: Context) {
        val channel = NotificationChannel(ALERTS, "Severe weather alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Official weather warnings for your location"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun showAlert(context: Context, place: Place, alert: WeatherAlert) {
        if (!canNotify(context)) return
        if (alert.severity == Severity.Minor) return
        val intent = PendingIntent.getActivity(
            context, alert.id.hashCode(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, ALERTS)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("${alert.event} · ${place.name}")
            .setContentText(alert.headline ?: alert.description?.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.description ?: alert.headline))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
    }
}
