package pt.ubi.di.pdm.monimed.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.R

internal object SosNotificationDefaults {
    const val CHANNEL_ID_BP_CRISIS = "monimed_bp_crisis"
    val VIBRATION_PATTERN = longArrayOf(0, 130, 70, 130, 70, 130, 250)

    fun ensureAlarmChannel(
        context: Context,
        manager: NotificationManager,
        channelId: String,
        channelName: String,
        channelDescription: String? = null
    ) {
        if (manager.getNotificationChannel(channelId) != null) return
        val soundUri =
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.sos_siren}".toUri()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            if (!channelDescription.isNullOrBlank()) {
                description = channelDescription
            }
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = VIBRATION_PATTERN
            setSound(soundUri, audioAttributes)
        }
        manager.createNotificationChannel(channel)
    }

    fun ensureHighPriorityChannel(
        manager: NotificationManager,
        channelId: String,
        channelName: String,
        channelDescription: String
    ) {
        if (manager.getNotificationChannel(channelId) != null) return
        manager.createNotificationChannel(
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
                description = channelDescription
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
            }
        )
    }

    fun showBpCrisisNotification(context: Context, systolic: Int, diastolic: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureHighPriorityChannel(
            manager = manager,
            channelId = CHANNEL_ID_BP_CRISIS,
            channelName = context.getString(R.string.bp_crisis_channel_name),
            channelDescription = context.getString(R.string.bp_crisis_channel_description)
        )
        val openAppIntent = PendingIntent.getActivity(
            context,
            R.string.bp_crisis_dialog_title,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = context.getString(R.string.bp_crisis_alert_title, systolic, diastolic)
        val body = context.getString(R.string.bp_crisis_dialog_body_patient, systolic, diastolic)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_BP_CRISIS)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setColor(ContextCompat.getColor(context, R.color.sos_red))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        manager.notify(R.string.bp_crisis_dialog_title, notification)
    }
}
