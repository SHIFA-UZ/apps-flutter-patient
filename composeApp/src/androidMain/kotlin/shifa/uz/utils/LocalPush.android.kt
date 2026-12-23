package shifa.uz.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import shifa.uz.showPush

@Composable
actual fun rememberLocalPush(): (title: String, body: String, data: Map<String, String>) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { title, body, data -> context.showPush(System.currentTimeMillis().toInt(), title, body, data) }
    }
}

/** The application, set by ShifaApp; null in unit tests, where there is no shade. */
internal var pushContext: Context? = null

actual fun clearDeliveredPushes() {
    pushContext?.let { NotificationManagerCompat.from(it).cancelAll() }
}
