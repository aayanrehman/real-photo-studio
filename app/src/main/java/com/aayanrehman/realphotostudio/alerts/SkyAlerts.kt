package com.aayanrehman.realphotostudio.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.aayanrehman.realphotostudio.MainActivity
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.SkyAlert
import com.aayanrehman.realphotostudio.shoot.nextGoldenAlert
import com.aayanrehman.realphotostudio.shoot.nextMoonAlert
import com.aayanrehman.realphotostudio.shoot.readSettings
import com.aayanrehman.realphotostudio.ui.pick
import com.composables.icons.lucide.R as Lucide
import java.time.Instant
import java.time.OffsetDateTime

/** Opens the camera in Moon mode. */
const val OPEN_MOON = "com.aayanrehman.realphotostudio.MOON"
private const val CHANNEL = "sky"

private fun Context.settingsStore() = getSharedPreferences("settings", Context.MODE_PRIVATE)

/** Tells the user about a full moon and about good evening light. The time can be some minutes late: this uses less battery. */
class SkyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = context.settingsStore().readSettings()
        // After a restart of the phone, all alarms are gone. The other actions come from the alarms.
        when (intent.action) {
            SkyAlert.FULL_MOON.name -> if (settings.moonAlert) context.tell(SkyAlert.FULL_MOON, settings)
            SkyAlert.GOLDEN_HOUR.name -> if (settings.goldenAlert) context.tell(SkyAlert.GOLDEN_HOUR, settings)
        }
        planAlerts(context, settings)
    }
}

/** Sets the next alarm of each alert that is on, and removes the others. */
fun planAlerts(context: Context, settings: AppSettings) {
    val now = Instant.now()
    val offset = OffsetDateTime.now().offset
    val store = context.settingsStore()
    val golden = if (settings.goldenAlert && store.contains("latitude")) {
        nextGoldenAlert(now, offset, store.getFloat("latitude", 0f).toDouble(), store.getFloat("longitude", 0f).toDouble())
    } else {
        null
    }
    context.setAlarm(SkyAlert.FULL_MOON, if (settings.moonAlert) nextMoonAlert(now, offset) else null)
    context.setAlarm(SkyAlert.GOLDEN_HOUR, golden)
}

private fun Context.setAlarm(alert: SkyAlert, time: Instant?) {
    val alarms = getSystemService(AlarmManager::class.java)
    val action = PendingIntent.getBroadcast(
        this, alert.ordinal, Intent(this, SkyReceiver::class.java).setAction(alert.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (time == null) alarms.cancel(action) else alarms.set(AlarmManager.RTC_WAKEUP, time.toEpochMilli(), action)
}

@SuppressLint("MissingPermission") // The function stops when the user did not allow it.
private fun Context.tell(alert: SkyAlert, settings: AppSettings) {
    val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (!allowed) return
    val language = settings.language
    val moon = alert == SkyAlert.FULL_MOON
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, language.pick("Moon and golden hour", "चाँद और सुनहरी रोशनी"), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val open = Intent(this, MainActivity::class.java).setAction(if (moon) OPEN_MOON else Intent.ACTION_MAIN)
    manager.notify(
        alert.ordinal,
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(if (moon) Lucide.drawable.lucide_ic_moon_star else Lucide.drawable.lucide_ic_sunset)
            .setContentTitle(if (moon) language.pick("Full moon tonight", "आज पूरा चाँद है") else language.pick("Golden light in a few minutes", "कुछ मिनट में सुनहरी रोशनी"))
            .setContentText(if (moon) language.pick("Tap to take a clear photo of it.", "साफ़ फ़ोटो लेने के लिए टैप कीजिए।") else language.pick("The last hour before sunset is best for portraits.", "सूरज ढलने से पहले का एक घंटा पोर्ट्रेट के लिए सबसे अच्छा है।"))
            .setContentIntent(PendingIntent.getActivity(this, alert.ordinal, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build(),
    )
}

/** Finds the area of the user for the sunset time, and keeps it on the phone. [onDone] gets false when there is no location. */
@SuppressLint("MissingPermission") // The caller asks for the permission first.
fun saveArea(context: Context, onDone: (Boolean) -> Unit) {
    val manager = context.getSystemService(LocationManager::class.java)
    val providers = manager.getProviders(true)
    fun save(latitude: Double, longitude: Double) {
        context.settingsStore().edit().putFloat("latitude", latitude.toFloat()).putFloat("longitude", longitude.toFloat()).apply()
        onDone(true)
    }
    val known = providers.firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
    if (known != null) return save(known.latitude, known.longitude)
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers } ?: return onDone(false)
    LocationManagerCompat.getCurrentLocation(manager, provider, null as android.os.CancellationSignal?, ContextCompat.getMainExecutor(context)) {
        if (it == null) onDone(false) else save(it.latitude, it.longitude)
    }
}
