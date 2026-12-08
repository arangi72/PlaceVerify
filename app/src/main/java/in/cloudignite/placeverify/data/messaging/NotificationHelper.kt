package `in`.cloudignite.placeverify.data.messaging

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import `in`.cloudignite.placeverify.MainActivity
import `in`.cloudignite.placeverify.R

object NotificationHelper {
    const val CHANNEL_DEADLINE_REMINDERS = "deadline_reminders"
    const val CHANNEL_NEW_OPPORTUNITIES = "new_opportunities"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val deadlineChannel = NotificationChannel(
                CHANNEL_DEADLINE_REMINDERS,
                context.getString(R.string.channel_deadlines_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_deadlines_desc)
                enableVibration(true)
            }

            val newOppsChannel = NotificationChannel(
                CHANNEL_NEW_OPPORTUNITIES,
                context.getString(R.string.channel_new_opps_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_new_opps_desc)
            }

            manager.createNotificationChannel(deadlineChannel)
            manager.createNotificationChannel(newOppsChannel)
        }
    }

    fun showOpportunityNotification(
        context: Context,
        type: String?,
        opportunityId: String?,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val channelId = if (type == "deadline_reminder") {
            CHANNEL_DEADLINE_REMINDERS
        } else {
            CHANNEL_NEW_OPPORTUNITIES
        }

        val deepLinkIntent = Intent(
            Intent.ACTION_VIEW,
            if (!opportunityId.isNullOrBlank()) {
                Uri.parse("placeverify://opportunity/$opportunityId")
            } else {
                Uri.parse("placeverify://opportunity")
            },
            context,
            MainActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!opportunityId.isNullOrBlank()) {
                putExtra("deep_link_opportunity_id", opportunityId)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            (opportunityId ?: title).hashCode(),
            deepLinkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == CHANNEL_DEADLINE_REMINDERS) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title.take(100))
            .setContentText(body.take(240))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.take(400)))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify((opportunityId ?: title).hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }
}
