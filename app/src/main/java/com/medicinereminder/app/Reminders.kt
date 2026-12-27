package com.medicinereminder.app

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

private const val CHANNEL = "alarms"
private const val ACTION_TEST = "com.medicinereminder.app.TEST"
private const val DATA_KEY = "app-data"
private const val NEXT_KEY = "next-wake"

private fun prefs(context: Context) = context.getSharedPreferences("medicine-reminder", Context.MODE_PRIVATE)

fun loadData(context: Context): AppData {
    val text = prefs(context).getString(DATA_KEY, null) ?: return AppData()
    return runCatching { parseAppData(text) }.getOrNull() ?: AppData().also {
        // Keep the unreadable copy rather than let the next save destroy it.
        prefs(context).edit().putString("$DATA_KEY.damaged", text).apply()
    }
}

fun saveData(context: Context, data: AppData): Boolean =
    prefs(context).edit().putString(DATA_KEY, data.toJson().toString()).commit()

/**
 * The only scheduler. Shows anything that has come due and sets one alarm for the next reminder.
 * Call it after every data change and every wake-up; there are no notification ids to keep track of.
 */
@Synchronized
fun syncReminders(context: Context, data: AppData = loadData(context)) {
    val now = System.currentTimeMillis()
    val from = prefs(context).getLong(NEXT_KEY, Long.MAX_VALUE)
    if (from <= now) {
        // Missed while the phone was off: deliver at most the last day.
        reminders(data, maxOf(from, now - 24 * 3_600_000L), now).forEach { notify(context, "${it.key}@${it.at}", it.title, it.body) }
    }
    val next = nextWake(data, now)
    prefs(context).edit().putLong(NEXT_KEY, next).commit()
    setAlarm(context, next, alarmIntent(context, null))
}

fun scheduleTest(context: Context) =
    setAlarm(context, System.currentTimeMillis() + 5_000, alarmIntent(context, ACTION_TEST))

private fun alarmIntent(context: Context, action: String?): PendingIntent = PendingIntent.getBroadcast(
    context, 0, Intent(context, ReminderReceiver::class.java).setAction(action),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun setAlarm(context: Context, at: Long, intent: PendingIntent) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    } else {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }
}

@SuppressLint("MissingPermission")
private fun notify(context: Context, key: String, title: String, body: String) {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return
    val sound = Uri.parse("android.resource://${context.packageName}/raw/notification")
    val vibration = longArrayOf(0, 300, 200, 300)
    manager.createNotificationChannel(
        NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName("Reminders")
            .setSound(sound, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build())
            .setVibrationEnabled(true)
            .setVibrationPattern(vibration)
            .build(),
    )
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_monochrome)
        .setColor(0xFF5FF5D2.toInt())
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(open)
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setSound(sound)
        .setVibrate(vibration)
        .build()
    manager.notify(key, 0, notification)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TEST) {
            notify(context, "test@${System.currentTimeMillis()}", "Test reminder", "This is what your reminders will look and sound like.")
        } else {
            syncReminders(context)
        }
    }
}
