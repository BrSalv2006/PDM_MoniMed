package pt.ubi.di.pdm.monimed.notifications

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R

/**
 * Handles high-priority data-only SOS FCM messages and Firebase Installation ID registration callbacks.
 * Suppresses MissingFirebaseInstanceTokenRefresh because this app intentionally uses FID-based delivery
 * (`firebase_messaging_installation_id_enabled=true` + [onRegistered]) rather than deprecated `onNewToken()`.
 */
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class MoniMedMessagingService : FirebaseMessagingService() {

    override fun onRegistered(installationId: String) {
        super.onRegistered(installationId)
        try {
            runBlocking {
                withTimeoutOrNull(REGISTRATION_SYNC_TIMEOUT) {
                    val repo = (applicationContext as MoniMedApplication).repository
                    repo.syncFcmTokenIfCaregiver(installationId)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync caregiver FCM installation ID", e)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"] ?: return
        if (type !in setOf("SOS", "MISSED_DOSE", "BP_CRISIS")) return
        if (!acceptsCaregiverAlert(message)) {
            Log.i(TAG, "Skipped $type alert: inactive recipient, unlinked patient or notifications disabled")
            return
        }
        when (type) {
            "SOS" -> handleSosPush(message)
            "MISSED_DOSE" -> handleAlertPush(
                message = message,
                channelId = CHANNEL_ID_MISSED_DOSE,
                channelName = getString(R.string.missed_dose_channel_name),
                channelDescription = getString(R.string.missed_dose_channel_description),
                fallbackTitle = getString(R.string.missed_dose_alert_title, ""),
                isUrgent = false
            )
            "BP_CRISIS" -> handleAlertPush(
                message = message,
                channelId = SosNotificationDefaults.CHANNEL_ID_BP_CRISIS,
                channelName = getString(R.string.bp_crisis_channel_name),
                channelDescription = getString(R.string.bp_crisis_channel_description),
                fallbackTitle = getString(R.string.bp_crisis_dialog_title),
                isUrgent = true
            )
        }
    }

    // Firebase invokes this callback on a worker thread. Finish the recipient check
    // before returning, while the service still has a guaranteed execution window.
    private fun acceptsCaregiverAlert(message: RemoteMessage): Boolean {
        val patientId = message.data["patient_id"] ?: return false
        val app = applicationContext as MoniMedApplication
        return try {
            runBlocking {
                withTimeoutOrNull(5.seconds) {
                    val repo = app.repository
                    repo.ensureDatabaseReady()
                    val account = ReminderAccount.resolve(
                        repo.observeCurrentProfile().first(), repo.observePatients().first()
                    )
                    shouldAcceptMissedDoseAlert(account, patientId)
                } == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to verify caregiver alert recipient", e)
            false
        }
    }

    private fun handleSosPush(message: RemoteMessage) {
        val patientName = message.data["patient_name"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.label_patient_default)
        val title = message.data["title"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.sos_default_title)
        val description = message.data["description"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.sos_default_description, patientName)
        val timeLabel = message.data["time_label"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.sos_default_time_now)
        val alertId = message.data["alert_id"]?.takeIf { it.isNotBlank() }
            ?: System.currentTimeMillis().toString()
        val latitude = message.data["latitude"]?.toDoubleOrNull()
        val longitude = message.data["longitude"]?.toDoubleOrNull()
        val notificationId = alertId.hashCode()

        val manager = getSystemService(NotificationManager::class.java) ?: return
        SosNotificationDefaults.ensureAlarmChannel(
            context = this,
            manager = manager,
            channelId = CHANNEL_ID_SOS,
            channelName = getString(R.string.notification_channel_sos_name),
            channelDescription = getString(R.string.notification_channel_sos_description)
        )

        val fullScreenIntent = Intent(this, SosAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SosAlertActivity.EXTRA_PATIENT_NAME, patientName)
            putExtra(SosAlertActivity.EXTRA_DESCRIPTION, description)
            putExtra(SosAlertActivity.EXTRA_TIME_LABEL, timeLabel)
            putExtra(SosAlertActivity.EXTRA_NOTIFICATION_ID, notificationId)
            if (latitude != null && longitude != null) {
                putExtra(SosAlertActivity.EXTRA_LATITUDE, latitude)
                putExtra(SosAlertActivity.EXTRA_LONGITUDE, longitude)
            }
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

        val wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MoniMed::SosPushWake")
            ?.apply {
                setReferenceCounted(false)
                acquire(SOS_PUSH_WAKELOCK_TIMEOUT_MS)
            }
        try {
            manager.notify(notificationId, notification)
            if (Settings.canDrawOverlays(this)) {
                try {
                    startActivity(fullScreenIntent)
                } catch (e: Exception) {
                    Log.w(TAG, "Direct SosAlertActivity overlay launch failed; relying on notification", e)
                }
            }
        } finally {
            if (wakeLock?.isHeld == true) {
                try {
                    wakeLock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun handleAlertPush(
        message: RemoteMessage,
        channelId: String,
        channelName: String,
        channelDescription: String,
        fallbackTitle: String,
        isUrgent: Boolean
    ) {
        val patientName = message.data["patient_name"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.label_patient_default)
        val title = message.data["title"]?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val description = message.data["description"]?.takeIf { it.isNotBlank() } ?: patientName
        val alertId = message.data["alert_id"]?.takeIf { it.isNotBlank() }
            ?: System.currentTimeMillis().toString()
        val notificationId = alertId.hashCode()

        val manager = getSystemService(NotificationManager::class.java) ?: return
        SosNotificationDefaults.ensureHighPriorityChannel(
            manager = manager,
            channelId = channelId,
            channelName = channelName,
            channelDescription = channelDescription
        )

        val openAppIntent = PendingIntent.getActivity(
            this,
            notificationId,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setColor(ContextCompat.getColor(this, R.color.sos_red))
            .setContentTitle(title)
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        if (isUrgent) {
            builder.setCategory(NotificationCompat.CATEGORY_ALARM)
        }

        if (channelId == CHANNEL_ID_MISSED_DOSE) {
            val channel = manager.getNotificationChannel(channelId)
            if (!manager.areNotificationsEnabled() || channel?.importance == NotificationManager.IMPORTANCE_NONE) {
                Log.w(TAG, "Missed-dose notification blocked by Android")
                return
            }
            Log.i(TAG, "Posting missed-dose notification, sound=${channel?.sound != null}")
        }
        manager.notify(notificationId, builder.build())
    }

    companion object {
        private const val TAG = "MoniMedMessaging"
        private val REGISTRATION_SYNC_TIMEOUT = 8.seconds
        private const val SOS_PUSH_WAKELOCK_TIMEOUT_MS = 10_000L
        const val CHANNEL_ID_SOS = "monimed_sos"
        const val CHANNEL_ID_MISSED_DOSE = "monimed_missed_dose"
    }
}

internal fun shouldAcceptMissedDoseAlert(account: ReminderAccount?, patientId: String?): Boolean =
    patientId != null && account != null && account.caregiver && account.owns(patientId)
