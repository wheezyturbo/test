package com.wheezyturbo.kinspace

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.concurrent.thread

/** Days before a date on which to give notice. */
val NoticeDays = listOf(30L, 7L, 1L, 0L)

fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** One gentle check each morning. Exact timing does not matter, so it lets the phone sleep. */
fun scheduleReminders(context: Context) {
    val now = ZonedDateTime.now(ZoneId.systemDefault())
    val nine = now.with(LocalTime.of(9, 0)).let { if (it > now) it else it.plusDays(1) }
    val intent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).setAction("check"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    context.getSystemService(AlarmManager::class.java)
        .setInexactRepeating(AlarmManager.RTC_WAKEUP, nine.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, intent)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "check") {
            scheduleReminders(context)
            return
        }
        if (!canNotify(context)) return
        val pending = goAsync()
        thread {
            try {
                val today = LocalDate.now().toEpochDay()
                val vault = Store.get(context).load() ?: return@thread
                vault.dated().filter { it.due!! - today in NoticeDays }.forEach { notify(context, vault, it) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun notify(context: Context, vault: Vault, doc: Doc) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("dates", "Upcoming dates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
        )
        val who = vault.member(doc.memberId)?.name
        manager.notify(
            doc.id.hashCode(),
            Notification.Builder(context, "dates")
                .setSmallIcon(R.drawable.ic_fg)
                .setColor(0xFF0F4550.toInt())
                .setContentTitle(if (who == null) doc.title else "${doc.title}, $who")
                .setContentText("Due ${away(doc.due!!)}")
                // Names and titles stay hidden on a locked screen.
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }
}
