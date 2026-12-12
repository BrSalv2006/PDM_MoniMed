package pt.ubi.di.pdm.monimed.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R
import java.util.concurrent.TimeUnit

/**
 * Guaranteed background WorkManager retry worker that dispatches unresolved urgent alerts
 * and triggers PowerSync uploads once connectivity returns after Doze or app freezing.
 */
class SosAlertSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (manager != null && manager.getNotificationChannel(CHANNEL_ID_SOS_SYNC) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_SOS_SYNC,
                    applicationContext.getString(R.string.notification_channel_sos_sync_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = applicationContext.getString(R.string.notification_channel_sos_sync_description)
                }
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID_SOS_SYNC)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setContentTitle(applicationContext.getString(R.string.notification_channel_sos_sync_name))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()
        return ForegroundInfo(
            NOTIFICATION_ID_SYNC,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
    }

    override suspend fun doWork(): Result {
        if (runAttemptCount >= MAX_RETRY_ATTEMPTS) {
            Log.w(TAG, "Giving up background SOS sync after $runAttemptCount attempts")
            return Result.failure()
        }
        val app = applicationContext as? MoniMedApplication ?: return Result.failure()
        val repo = app.repository
        return try {
            repo.ensureDatabaseReady()
            val flushed = repo.flushPendingAlertsAndSync()
            if (flushed) Result.success() else Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Background SOS sync failed; scheduling WorkManager retry", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "SosAlertSyncWorker"
        private const val UNIQUE_WORK_NAME = "monimed_sos_alert_sync"
        private const val CHANNEL_ID_SOS_SYNC = "monimed_sos_sync"
        private const val NOTIFICATION_ID_SYNC = 3099
        private const val INITIAL_BACKOFF_SECONDS = 15L
        private const val MAX_RETRY_ATTEMPTS = 8

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SosAlertSyncWorker>()
                .setConstraints(constraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    INITIAL_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
