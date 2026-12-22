package com.wheezyturbo.vital

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.JsonFile
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.dial
import com.wheezyturbo.kit.edgeToEdge
import com.wheezyturbo.kit.palette

private const val CHANNEL = "card"
private const val NOTE = 1

fun canNotify(context: Context): Boolean {
    val granted = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    return granted && context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
}

/** Shows, refreshes or removes the lock-screen notice so it always matches the card. */
fun syncLockScreen(context: Context, card: Card) {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!card.onLockScreen || card.summary().isBlank() || !canNotify(context)) {
        manager.cancel(NOTE)
        return
    }
    // LOW is the quietest level that still appears on the lock screen.
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, "Emergency card", NotificationManager.IMPORTANCE_LOW).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        },
    )
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, LockActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    manager.notify(
        NOTE,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_fg)
            .setColor(0xFFC4122F.toInt())
            .setContentTitle("Emergency info: ${card.name.ifBlank { "tap to open" }}")
            .setContentText(card.summary().replace("\n", " · "))
            .setStyle(Notification.BigTextStyle().bigText(card.summary()))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .build(),
    )
}

fun loadCard(context: Context): Card =
    runCatching { JsonFile(context, "card").read()?.let(Card::fromJson) }.getOrNull() ?: Card()

/** Notices do not survive a restart, so put it back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            syncLockScreen(context, loadCard(context))
        }
    }
}

/** Read-only card that opens above the lock screen. Never shows documents. */
class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        val card = loadCard(this)
        setContent {
            VitalTheme {
                Box(Modifier.fillMaxSize().background(palette.bg)) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                            .navigationBarsPadding().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Hero(card)
                        Facts(card, onEdit = null)
                        card.contacts.forEach { ContactRow(it, onEdit = null) { dial(it.phone) } }
                        Pill("Close", fill = palette.surface, tint = palette.ink) { finish() }
                    }
                }
            }
        }
    }
}
