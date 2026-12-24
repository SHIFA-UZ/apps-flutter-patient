package shifa.uz

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import shifa.uz.data.notifications.Push
import shifa.uz.data.storage.TokenStorage
import shifa.uz.utils.PUSH_CHANNEL

/**
 * 13 §3.2, §8.2 (NOTIF-03). A foreground push becomes a tray notification whose tap opens MainActivity with the
 * data; in the background the OS draws it from the manifest's defaults.
 * ponytail: the foreground text is the backend's, like the background's; Flutter localized the foreground one.
 */
class ShifaMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Push.token.value = token
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // Signed out (the unregistration at logout is best effort): a push for the old account is not shown.
        if (!TokenStorage().isLoggedIn()) return
        val data = message.data
        Push.arrived.tryEmit(data["type"])
        // Tray id = server id (13 §11.8), folded into the Int Android takes (the same number for an id below 2^31).
        // ponytail: ids 2^32 apart share a tray entry (the later replaces the earlier); a per-id map if that matters.
        val id =
            (data["notificationId"] ?: data["id"])?.toLongOrNull()?.hashCode()
                ?: System.currentTimeMillis().toInt()
        showPush(id, message.notification?.title ?: data["title"], message.notification?.body ?: data["message"], data)
    }
}

/** A tray notification whose tap opens MainActivity with [data], as a push's does. False when notifications are off. */
@SuppressLint("MissingPermission") // areNotificationsEnabled() is the check.
internal fun Context.showPush(
    id: Int,
    title: String?,
    body: String?,
    data: Map<String, String>,
): Boolean {
    val tap =
        PendingIntent.getActivity(
            this,
            id,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { data.forEach { (key, value) -> putExtra(key, value) } },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    val manager = NotificationManagerCompat.from(this)
    if (!manager.areNotificationsEnabled()) return false
    manager.notify(
        id,
        NotificationCompat
            .Builder(this, PUSH_CHANNEL)
            .setSmallIcon(R.drawable.splash_logo)
            .setColor(getColor(R.color.ic_launcher_background))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build(),
    )
    return true
}
