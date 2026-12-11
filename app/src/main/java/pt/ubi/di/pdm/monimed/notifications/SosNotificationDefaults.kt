package pt.ubi.di.pdm.monimed.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.R

internal object SosNotificationDefaults {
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
}
