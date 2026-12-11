package pt.ubi.di.pdm.monimed.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.repository.toUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationReminderStage
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.parseScheduleSlot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Schedules and dispatches exact dose reminders (-30m, 0m, +30m, +1h, +1h30 to the patient)
 * and +2h caregiver escalation alerts for untaken medication slots.
 */
object MedicationReminderScheduler {

    private const val PREFS_NAME = "monimed_med_alarms"
    private const val KEY_ACTIVE_ALARMS = "active_keys"
    private const val CHANNEL_ID_REMINDER = "monimed_med_reminders"
    private const val HORIZON_MS = 24 * 60 * 60_000L
    private const val RECEIVER_WAKE_LOCK_TIMEOUT_MS = 12_000L
    private const val SYNC_FLUSH_WAIT_MS = 6_000L
    private val reminderLogger = Logger.withTag("MedReminder")
    private val timeNowFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    const val ACTION_MED_REMINDER = "pt.ubi.di.pdm.monimed.action.MED_REMINDER"
    const val EXTRA_SLOT = "extra_slot"
    const val EXTRA_DOSE_DATE = "extra_dose_date"
    const val EXTRA_STAGE_OFFSET = "extra_stage_offset"

    internal data class AlarmTarget(
        val doseDate: String,
        val slot: String,
        val stage: MedicationReminderStage,
        val triggerAtMs: Long
    ) {
        val key: String get() = "$doseDate|$slot|${stage.offsetMinutes}"
    }

    /** Reconciles scheduled [AlarmManager] triggers with the patient's active untaken doses. */
    fun syncAlarms(
        context: Context,
        medications: List<MedicationUi>,
        enabled: Boolean
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousKeys = prefs.getStringSet(KEY_ACTIVE_ALARMS, emptySet()).orEmpty()

        val targets = if (enabled) {
            buildUpcomingTargets(medications, ZonedDateTime.now())
        } else {
            emptyList()
        }
        val desiredKeys = targets.map { it.key }.toSet()

        previousKeys
            .filter { it !in desiredKeys }
            .forEach { staleKey -> cancelKey(appContext, alarmManager, staleKey) }

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        for (target in targets) {
            val pi = createPendingIntent(
                context = appContext,
                doseDate = target.doseDate,
                slot = target.slot,
                offsetMinutes = target.stage.offsetMinutes,
                key = target.key
            )
            try {
                if (canUseExact) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.triggerAtMs, pi)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.triggerAtMs, pi)
                }
            } catch (e: SecurityException) {
                reminderLogger.w(e) { "Exact alarm rejected; falling back to inexact allowWhileIdle" }
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.triggerAtMs, pi)
            }
        }

        prefs.edit { putStringSet(KEY_ACTIVE_ALARMS, desiredKeys) }
    }

    internal fun buildUpcomingTargets(
        medications: List<MedicationUi>,
        now: ZonedDateTime
    ): List<AlarmTarget> {
        val nowMs = now.toInstant().toEpochMilli()
        val horizonMs = nowMs + HORIZON_MS
        val zone = now.zone
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        val activeMeds = medications.filter { it.isActive }
        val result = mutableListOf<AlarmTarget>()

        for (targetDate in listOf(today, tomorrow)) {
            val dateStr = targetDate.toString()
            val pendingSlots = activeMeds
                .asSequence()
                .flatMap { med ->
                    med.schedules.asSequence().filter { slot ->
                        targetDate != today || slot !in med.takenSlotsToday
                    }
                }
                .distinct()
                .toList()

            for (slot in pendingSlots) {
                val parsedTime = parseScheduleSlot(slot) ?: continue
                val baseZoned = ZonedDateTime.of(targetDate, parsedTime, zone)
                for (stage in MedicationReminderStage.entries) {
                    val triggerMs = baseZoned.plusMinutes(stage.offsetMinutes).toInstant().toEpochMilli()
                    if (triggerMs in (nowMs + 1_000L)..horizonMs) {
                        result += AlarmTarget(dateStr, slot, stage, triggerMs)
                    }
                }
            }
        }
        return result
    }

    private fun cancelKey(context: Context, alarmManager: AlarmManager, key: String) {
        val parts = key.split('|')
        if (parts.size != 3) return
        val offset = parts[2].toLongOrNull() ?: return
        val pi = createPendingIntent(context, parts[0], parts[1], offset, key)
        alarmManager.cancel(pi)
        pi.cancel()
    }

    private fun createPendingIntent(
        context: Context,
        doseDate: String,
        slot: String,
        offsetMinutes: Long,
        key: String
    ): PendingIntent {
        val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
            action = ACTION_MED_REMINDER
            putExtra(EXTRA_DOSE_DATE, doseDate)
            putExtra(EXTRA_SLOT, slot)
            putExtra(EXTRA_STAGE_OFFSET, offsetMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal suspend fun handleAlarmTrigger(
        context: Context,
        doseDate: String,
        slot: String,
        stage: MedicationReminderStage
    ) {
        val app = context.applicationContext as? MoniMedApplication ?: return
        val repo = app.repository
        repo.ensureDatabaseReady()

        val profile = repo.observeCurrentProfile().first()
        if (profile?.profileType == "CAREGIVER") return
        val patient = repo.observePatients().first().firstOrNull() ?: return

        val dosesForDate = repo.observeDosesByDate(doseDate).first()
        val untakenMeds = repo.observeMedications().first()
            .filter { it.isActive && slot in it.schedules }
            .map { it.toUi(dosesForDate) }
            .filter { slot !in it.takenSlotsToday }

        if (untakenMeds.isEmpty()) return

        val medSummary = untakenMeds.joinToString(", ") { "${it.name} (${it.dosage})" }
        if (stage == MedicationReminderStage.MISSED_120M) {
            if (profile?.profileType == "AUTONOMOUS") return
            val alertId = UUID.nameUUIDFromBytes("missed|${patient.id}|$doseDate|$slot".toByteArray()).toString()
            repo.startSyncIfConfigured()
            repo.sendMissedDoseAlert(
                alertId = alertId,
                patientId = patient.id,
                title = context.getString(R.string.missed_dose_alert_title, slot),
                description = context.getString(R.string.missed_dose_alert_description, patient.name, medSummary, slot),
                timeLabel = context.getString(R.string.sos_time_today, LocalTime.now().format(timeNowFormatter))
            )
            val deadline = System.currentTimeMillis() + SYNC_FLUSH_WAIT_MS
            while (System.currentTimeMillis() < deadline && repo.hasPendingUploads()) {
                delay(250L)
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureReminderChannel(context, manager)

        val titleRes = when (stage) {
            MedicationReminderStage.BEFORE_30M -> R.string.med_reminder_before_30m_title
            MedicationReminderStage.AT_TIME -> R.string.med_reminder_at_time_title
            MedicationReminderStage.AFTER_30M -> R.string.med_reminder_after_30m_title
            MedicationReminderStage.AFTER_60M -> R.string.med_reminder_after_60m_title
            MedicationReminderStage.AFTER_90M -> R.string.med_reminder_after_90m_title
            MedicationReminderStage.MISSED_120M -> return
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            "$doseDate|$slot".hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = context.getString(R.string.med_reminder_body, medSummary)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDER)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setColor(ContextCompat.getColor(context, R.color.sos_red))
            .setContentTitle(context.getString(titleRes, slot))
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        manager.notify("$doseDate|$slot".hashCode(), notification)
    }

    private fun ensureReminderChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID_REMINDER) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID_REMINDER,
            context.getString(R.string.med_reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.med_reminder_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    internal suspend fun rescheduleFromDatabase(context: Context) {
        val app = context.applicationContext as? MoniMedApplication ?: return
        val repo = app.repository
        repo.ensureDatabaseReady()
        val profile = repo.observeCurrentProfile().first()
        val patients = repo.observePatients().first()
        val isPatientRole = (profile?.profileType == "AUTONOMOUS" ||
            (profile == null && patients.isNotEmpty()))
        if (!isPatientRole) {
            syncAlarms(context, emptyList(), enabled = false)
            return
        }
        val todayStr = LocalDate.now().toString()
        val doses = repo.observeDosesByDate(todayStr).first()
        val medsUi = repo.observeMedications().first().map { it.toUi(doses) }
        syncAlarms(context, medsUi, enabled = true)
    }

    internal fun acquireShortWakeLock(context: Context, tag: String): PowerManager.WakeLock? {
        val pm = context.getSystemService(PowerManager::class.java) ?: return null
        return pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag).apply {
            setReferenceCounted(false)
            acquire(RECEIVER_WAKE_LOCK_TIMEOUT_MS)
        }
    }

    internal fun releaseShortWakeLock(wakeLock: PowerManager.WakeLock?) {
        if (wakeLock?.isHeld == true) {
            try {
                wakeLock.release()
            } catch (e: Exception) {
                reminderLogger.w(e) { "Failed to release reminder wake lock" }
            }
        }
    }
}

class MedicationReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MedicationReminderScheduler.ACTION_MED_REMINDER) return
        val doseDate = intent.getStringExtra(MedicationReminderScheduler.EXTRA_DOSE_DATE) ?: return
        val slot = intent.getStringExtra(MedicationReminderScheduler.EXTRA_SLOT) ?: return
        val stage = MedicationReminderStage.fromOffset(
            intent.getLongExtra(MedicationReminderScheduler.EXTRA_STAGE_OFFSET, Long.MIN_VALUE)
        ) ?: return

        val pendingResult = goAsync()
        val wakeLock = MedicationReminderScheduler.acquireShortWakeLock(context, "MoniMed::MedReminder")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MedicationReminderScheduler.handleAlarmTrigger(context, doseDate, slot, stage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.withTag("MedReminder").w(e) { "Failed to handle medication reminder alarm" }
            } finally {
                MedicationReminderScheduler.releaseShortWakeLock(wakeLock)
                pendingResult.finish()
            }
        }
    }
}

class MedicationReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isExactAlarmChanged = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (action != Intent.ACTION_BOOT_COMPLETED && !isExactAlarmChanged) {
            return
        }
        val pendingResult = goAsync()
        val wakeLock = MedicationReminderScheduler.acquireShortWakeLock(context, "MoniMed::MedBoot")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MedicationReminderScheduler.rescheduleFromDatabase(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.withTag("MedReminder").w(e) { "Failed to reschedule medication alarms after boot/permission" }
            } finally {
                MedicationReminderScheduler.releaseShortWakeLock(wakeLock)
                pendingResult.finish()
            }
        }
    }
}
