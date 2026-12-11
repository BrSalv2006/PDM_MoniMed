package pt.ubi.di.pdm.monimed

import android.app.Application
import pt.ubi.di.pdm.monimed.data.repository.MoniMedRepository
import pt.ubi.di.pdm.monimed.data.repository.SosAlertText
import pt.ubi.di.pdm.monimed.data.sync.MoniMedSyncManager

/**
 * Application entry point holding a single shared [MoniMedRepository] and [MoniMedSyncManager]
 * instance so background FCM callbacks and the UI ViewModel share one Room/PowerSync connection pool.
 */
class MoniMedApplication : Application() {
    val repository: MoniMedRepository by lazy {
        MoniMedRepository(
            syncManager = MoniMedSyncManager(applicationContext),
            formatSosAlert = { senderName, timeNow ->
                SosAlertText(
                    title = getString(R.string.sos_default_title),
                    description = getString(R.string.sos_default_description, senderName),
                    timeLabel = getString(R.string.sos_time_today, timeNow)
                )
            },
            formatBpCrisisAlert = { patientName, systolic, diastolic, timeNow ->
                SosAlertText(
                    title = getString(R.string.bp_crisis_alert_title, systolic, diastolic),
                    description = getString(
                        R.string.bp_crisis_alert_description,
                        patientName,
                        systolic,
                        diastolic
                    ),
                    timeLabel = getString(R.string.sos_time_today, timeNow)
                )
            }
        )
    }
}
