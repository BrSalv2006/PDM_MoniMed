package pt.ubi.di.pdm.monimed.notifications

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.media.AudioAttributes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R

/**
 * Handles high-priority data-only SOS FCM messages and Firebase Installation ID registration callbacks.
 * Suppresses MissingFirebaseInstanceTokenRefresh because this app intentionally uses FID-based delivery
 * (`firebase_messaging_installation_id_enabled=true` + [onRegistered]) rather than deprecated `onNewToken()`.
 */
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class MoniMedMessagingService @JvmOverloads constructor(
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    override fun onRegistered(installationId: String) {
        super.onRegistered(installationId)
        serviceScope.launch {
            try {
                val repo = (applicationContext as MoniMedApplication).repository
                repo.syncFcmTokenIfCaregiver(installationId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        if (message.data["type"] != "SOS") return

        val patientName = message.data["patient_name"] ?: getString(R.string.label_patient_default)
        val title = message.data["title"] ?: getString(R.string.sos_default_title)
        val description = message.data["description"]
            ?: getString(R.string.sos_default_description, patientName)
        val timeLabel = message.data["time_label"] ?: getString(R.string.sos_default_time_now)
        val alertId = message.data["alert_id"] ?: System.currentTimeMillis().toString()
        val notificationId = alertId.hashCode()

        val manager = getSystemService(NotificationManager::class.java) ?: return
        ensureSosChannel(manager)

        val fullScreenIntent = Intent(this, SosAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SosAlertActivity.EXTRA_PATIENT_NAME, patientName)
            putExtra(SosAlertActivity.EXTRA_DESCRIPTION, description)
            putExtra(SosAlertActivity.EXTRA_TIME_LABEL, timeLabel)
            putExtra(SosAlertActivity.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID_SOS)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setColor(ContextCompat.getColor(this, R.color.sos_red))
            .setContentTitle(title)
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()
            .apply {
                flags = flags or Notification.FLAG_INSISTENT
            }

        manager.notify(notificationId, notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureSosChannel(manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID_SOS) != null) return
        val soundUri =
            "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/${R.raw.sos_siren}".toUri()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_ID_SOS,
            getString(R.string.notification_channel_sos_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.notification_channel_sos_description)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = SOS_VIBRATION_PATTERN
            setSound(soundUri, audioAttributes)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID_SOS = "monimed_sos"
        private val SOS_VIBRATION_PATTERN = longArrayOf(
            0,
            130, 70, 130, 70, 130,
            250
        )
    }
}
