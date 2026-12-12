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
import android.media.AudioAttributes
import android.provider.Settings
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.repository.toUi
import pt.ubi.di.pdm.monimed.data.local.UserProfileEntity
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.state.MedicationReminderStage
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import pt.ubi.di.pdm.monimed.ui.state.parseScheduleSlot
import java.time.LocalDate
import java.time.LocalTime
import pt.ubi.di.pdm.monimed.ui.state.isTakenOn
import pt.ubi.di.pdm.monimed.ui.state.observeScheduledMedications
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal data class ReminderAccount(
    val key: String,
    val patients: List<PatientUi>,
    val caregiver: Boolean = false,
    val dependent: Boolean = false
) {
    fun owns(patientId: String) = patients.any { it.id == patientId }

    companion object {
        fun resolve(profile: UserProfileEntity?, patients: List<PatientUi>): ReminderAccount? {
            return when (profile?.profileType) {
                "CAREGIVER" -> ReminderAccount(
                    "caregiver:${profile.id}", patients.filter { it.caregiverId == profile.id }, caregiver = true
                )
                "AUTONOMOUS" -> ReminderAccount(
                    "autonomous:${profile.id}", patients.filter { it.caregiverId == profile.id }
                )
                else -> patients.firstOrNull()?.let {
                    ReminderAccount("patient:${it.id}", listOf(it), dependent = true)
                }
            }
        }
    }
}

/**
 * Schedules and dispatches local dose reminders (-30m, 0m, +30m, +1h, +1h30)
 * and +2h caregiver escalation alerts for untaken medication slots.
 */
object MedicationReminderScheduler {

    private const val PREFS_NAME = "monimed_med_alarms"
    private const val KEY_ACTIVE_ALARMS = "active_keys"
    internal const val CHANNEL_ID_REMINDER = "monimed_med_reminders"
    private const val KEY_ENABLED = "reminders_enabled"
    internal const val KEY_OWNER = "active_owner"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    internal fun isEnabled(context: Context, account: ReminderAccount): Boolean {
        if (account.dependent) return true
        return preferences(context).getBoolean(
            "$KEY_ENABLED:${account.key}",
            defaultLocalRemindersEnabled(account.caregiver)
        )
    }

    internal fun canReceive(context: Context, account: ReminderAccount): Boolean =
        preferences(context).getString(KEY_OWNER, null) == account.key && isEnabled(context, account)

    @Synchronized
    internal fun setEnabled(
        context: Context,
        enabled: Boolean,
        medications: List<MedicationUi>,
        account: ReminderAccount
    ) {
        val resolvedEnabled = if (account.dependent) true else enabled
        preferences(context).edit { putBoolean("$KEY_ENABLED:${account.key}", resolvedEnabled) }
        syncAlarms(context, medications, account)
    }

    internal enum class Delivery { AVAILABLE, PERMISSION_REQUIRED, APP_BLOCKED, CHANNEL_BLOCKED }

    internal fun delivery(context: Context): Delivery {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return Delivery.PERMISSION_REQUIRED
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return Delivery.APP_BLOCKED
        if (!manager.areNotificationsEnabled()) return Delivery.APP_BLOCKED
        ensureReminderChannel(context, manager)
        val channel = manager.getNotificationChannel(CHANNEL_ID_REMINDER)
        return if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
            Delivery.CHANNEL_BLOCKED
        } else Delivery.AVAILABLE
    }

    private const val RECEIVER_WAKE_LOCK_TIMEOUT_MS = 12_000L
    internal val ALARM_HANDLER_TIMEOUT = 7.seconds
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
    @Synchronized
    internal fun syncAlarms(
        context: Context,
        medications: List<MedicationUi>,
        account: ReminderAccount?
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val prefs = preferences(appContext)
        val previousKeys = prefs.getStringSet(KEY_ACTIVE_ALARMS, emptySet()).orEmpty()

        val dueKeys = mutableSetOf<String>()
        // The two-hour escalation is sent to the caregiver, independently of local notifications.
        val localEnabled = account != null && isEnabled(appContext, account)
        val stages = MedicationReminderStage.entries.filter {
            if (it == MedicationReminderStage.MISSED_120M) account?.dependent == true else localEnabled
        }
        val eligible = medications.filter { account?.owns(it.patientId) == true }
        val targets = buildUpcomingTargets(eligible, ZonedDateTime.now(), dueKeys, stages)
        // A sibling alarm can renew the schedule while Android still has a due
        // broadcast queued. Keep its PendingIntent without scheduling it again.
        val sameOwner = prefs.getString(KEY_OWNER, null) == account?.key
        val desiredKeys = targets.map { it.key }.toSet() +
            if (sameOwner) previousKeys.intersect(dueKeys) else emptySet()

        previousKeys
            .filter { !sameOwner || it !in desiredKeys }
            .forEach { staleKey -> cancelKey(appContext, alarmManager, staleKey) }

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        for (target in targets) {
            val pi = createPendingIntent(
                context = appContext,
                doseDate = target.doseDate,
                slot = target.slot,
                offsetMinutes = target.stage.offsetMinutes,
                key = target.key,
                owner = account?.key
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

        prefs.edit {
            putStringSet(KEY_ACTIVE_ALARMS, desiredKeys)
            putString(KEY_OWNER, account?.key)
        }
        reminderLogger.i {
            val next = targets.filter { it.stage == MedicationReminderStage.AT_TIME }.minByOrNull { it.triggerAtMs }
            "Scheduled=${targets.size} local=$localEnabled exact=$canUseExact next AT_TIME=${next?.key} zone=${ZonedDateTime.now().zone}"
        }
    }

    internal fun buildUpcomingTargets(
        medications: List<MedicationUi>,
        now: ZonedDateTime,
        dueKeys: MutableSet<String>? = null,
        stages: List<MedicationReminderStage> = MedicationReminderStage.entries
    ): List<AlarmTarget> {
        val nowMs = now.toInstant().toEpochMilli()
        val zone = now.zone
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        val activeMeds = medications.filter { it.isActive }
        val result = mutableListOf<AlarmTarget>()

        for (targetDate in listOf(today.minusDays(1), today, tomorrow, tomorrow.plusDays(1))) {
            // An early confirmation can leave tomorrow with no alarm to renew the schedule.
            if (targetDate > tomorrow && result.isNotEmpty()) break
            val dateStr = targetDate.toString()
            val pendingSlots = activeMeds
                .asSequence()
                .flatMap { med ->
                    med.schedules.asSequence().filter { slot ->
                        !med.isTakenOn(targetDate, slot, today)
                    }
                }
                .distinct()
                .toList()

            for (slot in pendingSlots) {
                val parsedTime = parseScheduleSlot(slot) ?: continue
                val baseZoned = ZonedDateTime.of(targetDate, parsedTime, zone)
                for (stage in stages) {
                    val triggerMs = baseZoned.plusMinutes(stage.offsetMinutes).toInstant().toEpochMilli()
                    val target = AlarmTarget(dateStr, slot, stage, triggerMs)
                    if (triggerMs > nowMs) {
                        result += target
                    } else {
                        dueKeys?.add(target.key)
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
        key: String,
        owner: String? = null
    ): PendingIntent {
        val intent = Intent(context, MedicationReminderReceiver::class.java).apply {
            action = ACTION_MED_REMINDER
            putExtra(KEY_OWNER, owner)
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
        stage: MedicationReminderStage,
        owner: String?
    ) {
        val app = context.applicationContext as? MoniMedApplication ?: return
        val repo = app.repository
        repo.ensureDatabaseReady()

        val profile = repo.observeCurrentProfile().first()
        val account = ReminderAccount.resolve(profile, repo.observePatients().first()) ?: return
        if (account.key != owner || preferences(context).getString(KEY_OWNER, null) != owner) {
            reminderLogger.i { "Skipped reminder for a different account" }
            return
        }

        val dosesForDate = repo.observeDosesByDate(doseDate).first()
        val untakenMeds = repo.observeMedications().first()
            .filter { it.isActive && slot in it.schedules && account.owns(it.patientId) }
            .map { it.toUi(dosesForDate) }
            .filter { slot !in it.takenSlotsToday }

        if (untakenMeds.isEmpty()) {
            reminderLogger.i { "No pending medication for $doseDate $slot" }
            return
        }

        if (stage == MedicationReminderStage.MISSED_120M) {
            if (!account.dependent) return
            val patient = account.patients.single()
            val medSummary = untakenMeds.joinToString(", ") { "${it.name} (${it.dosage})" }
            val alertId = UUID.nameUUIDFromBytes("missed|${patient.id}|$doseDate|$slot".toByteArray()).toString()
            repo.startSyncIfConfigured()
            repo.sendMissedDoseAlert(
                alertId = alertId,
                patientId = patient.id,
                title = context.getString(R.string.missed_dose_alert_title, slot),
                description = context.getString(R.string.missed_dose_alert_description, patient.name, medSummary, slot),
                timeLabel = context.getString(R.string.sos_time_today, LocalTime.now().format(timeNowFormatter))
            )
            return
        }

        val status = delivery(context)
        if (status != Delivery.AVAILABLE) {
            reminderLogger.w { "Notification blocked: $status" }
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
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

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_REMINDER)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setColor(ContextCompat.getColor(context, R.color.sos_red))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        for ((id, patientId, name, dosage) in untakenMeds) {
            if (!canReceive(context, account)) return
            val title = context.getString(titleRes, slot)
            val patientName = account.patients.first { it.id == patientId }.name
            builder.setContentTitle(if (account.caregiver) "$patientName · $title" else title)
            val body = context.getString(R.string.med_reminder_body, "$name ($dosage)")
            val notification = builder.setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .build()
            manager.notify("$doseDate|$slot|$id", 0, notification)
        }
        reminderLogger.i {
            val channel = manager.getNotificationChannel(CHANNEL_ID_REMINDER)
            "Posted=${untakenMeds.size} $doseDate $slot $stage " +
                "importance=${channel?.importance} sound=${channel?.sound != null}"
        }
    }

    private fun ensureReminderChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID_REMINDER) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID_REMINDER,
            context.getString(R.string.med_reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.med_reminder_channel_description)
            setSound(
                Settings.System.DEFAULT_NOTIFICATION_URI,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build()
            )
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
        val account = ReminderAccount.resolve(profile, patients)
        val meds = if (account == null) emptyList() else repo.observeScheduledMedications(LocalDate.now()).first()
        syncAlarms(context, meds, account)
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
                try {
                    Logger.withTag("MedReminder").i { "Received $doseDate $slot $stage" }
                    val completed = withTimeoutOrNull(MedicationReminderScheduler.ALARM_HANDLER_TIMEOUT) {
                        MedicationReminderScheduler.handleAlarmTrigger(
                            context, doseDate, slot, stage, intent.getStringExtra(MedicationReminderScheduler.KEY_OWNER)
                        )
                        true
                    } ?: false
                    if (!completed) {
                        Logger.withTag("MedReminder").w { "Alarm handler timed out for $doseDate $slot $stage" }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.withTag("MedReminder").w(e) { "Failed to handle medication reminder alarm" }
                }
                MedicationReminderScheduler.rescheduleFromDatabase(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.withTag("MedReminder").w(e) { "Failed to renew medication alarms" }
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
        val shouldRescheduleAlarms = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            isExactAlarmChanged
        if (!shouldRescheduleAlarms) {
            return
        }
        val shouldRestartFallService = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        val pendingResult = goAsync()
        val wakeLock = MedicationReminderScheduler.acquireShortWakeLock(context, "MoniMed::MedBoot")
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MedicationReminderScheduler.rescheduleFromDatabase(context)
                if (shouldRestartFallService) {
                    val app = context.applicationContext as? MoniMedApplication
                    val repo = app?.repository
                    if (repo != null) {
                        val profile = repo.observeCurrentProfile().first()
                        val patient = repo.observePatients().first().firstOrNull()
                        val isAutonomous = profile?.profileType == "AUTONOMOUS"
                        val shouldStartFallMonitor = patient != null && when {
                            isAutonomous -> profile.fallDetectionEnabled
                            profile == null -> patient.fallDetectionEnabled
                            else -> false
                        }
                        if (shouldStartFallMonitor) {
                            try {
                                FallDetectionService.start(
                                    context = context,
                                    patientId = patient.id,
                                    patientName = patient.name,
                                    isAutonomous = isAutonomous,
                                    sosPhone = if (isAutonomous) profile.sosPhone.orEmpty() else ""
                                )
                            } catch (e: Exception) {
                                Logger.withTag("MedReminder").w(e) { "Unable to restart fall detection on boot" }
                            }
                        }
                    }
                }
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

internal fun defaultLocalRemindersEnabled(isCaregiver: Boolean): Boolean = !isCaregiver
