package com.autoshoplist.work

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
import com.autoshoplist.R
import com.autoshoplist.data.Store
import com.autoshoplist.ui.MainActivity

object Notifier {
    private const val CHANNEL_ID = "new_deals"
    private const val NOTIFICATION_ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "New weekly deals", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Tells you when IKI or MAXIMA publish new deals"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** [picks] = how many of the new deals made it into "For you", per store. */
    fun notifyNewDeals(context: Context, picks: Map<Store, Int>) {
        if (picks.isEmpty() || !canNotify(context)) return
        val stores = picks.keys.joinToString(" & ") { it.label }
        val total = picks.values.sum()
        val text = if (total > 0) "$total deals picked for you. Tap to see your list." else "Tap to see this week's deals."

        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cart)
            .setContentTitle("New $stores deals")
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call.
        }
    }
}
