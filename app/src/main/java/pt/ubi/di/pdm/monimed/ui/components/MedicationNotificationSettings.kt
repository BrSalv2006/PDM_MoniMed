package pt.ubi.di.pdm.monimed.ui.components

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler as Reminders
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler.Delivery
import pt.ubi.di.pdm.monimed.notifications.ReminderAccount
import pt.ubi.di.pdm.monimed.notifications.MoniMedMessagingService
import pt.ubi.di.pdm.monimed.ui.state.MedicationReminderStage
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi
import java.time.ZonedDateTime

@Composable
internal fun MedicationNotificationSettings(
    medications: List<MedicationUi>,
    account: ReminderAccount,
    firstReminderOnly: Boolean = false,
    onEnabled: () -> Unit,
    onHandled: () -> Unit = {}
): Unit = key(account.key) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Reminders.isEnabled(context, account)) }
    var status by remember { mutableStateOf(Reminders.delivery(context)) }
    var explain by rememberSaveable { mutableStateOf(false) }
    val manager = context.getSystemService(NotificationManager::class.java)
    fun silent(): Boolean {
        val channel = manager?.getNotificationChannel(Reminders.CHANNEL_ID_REMINDER) ?: return false
        return channel.sound == null || channel.importance < NotificationManager.IMPORTANCE_DEFAULT
    }
    var silentChannel by remember { mutableStateOf(silent()) }
    fun missedDoseBlocked() = account.caregiver &&
        manager?.getNotificationChannel(MoniMedMessagingService.CHANNEL_ID_MISSED_DOSE)?.importance ==
            NotificationManager.IMPORTANCE_NONE
    var blockedEscalation by remember { mutableStateOf(missedDoseBlocked()) }
    fun exactAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    var exact by remember { mutableStateOf(exactAllowed()) }

    fun update(value: Boolean) {
        Reminders.setEnabled(context, value, medications, account)
        if (value) onEnabled()
        enabled = value
        status = Reminders.delivery(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = Reminders.isEnabled(context, account)
        status = Reminders.delivery(context)
        silentChannel = silent()
        blockedEscalation = missedDoseBlocked()
        val nowExact = exactAllowed()
        if (enabled && exact != nowExact) {
            Reminders.syncAlarms(context, medications, account)
        }
        exact = nowExact
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = Reminders.delivery(context)
        if (granted) update(true)
        onHandled()
    }

    fun openSettings(channel: String? = null) {
        val action = if (channel != null) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            else Settings.ACTION_APP_NOTIFICATION_SETTINGS
        context.startActivity(Intent(action).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (channel != null) putExtra(Settings.EXTRA_CHANNEL_ID, channel)
        })
    }

    if (firstReminderOnly) {
        LaunchedEffect(medications, account, status) {
            if (!enabled || Reminders.wasPrompted(context) || status != Delivery.PERMISSION_REQUIRED) {
                onHandled()
            } else {
                val upcoming = Reminders.buildUpcomingTargets(
                    medications.filter { account.owns(it.patientId) }, ZonedDateTime.now()
                )
                explain = upcoming.any { it.stage != MedicationReminderStage.MISSED_120M }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val label = if (account.dependent) R.string.med_notification_title else R.string.notifications_title
            Text(stringResource(label), Modifier.weight(1f))
            Switch(
                checked = enabled && status == Delivery.AVAILABLE,
                onCheckedChange = { value ->
                    when {
                        !value || status == Delivery.AVAILABLE -> update(value)
                        status == Delivery.PERMISSION_REQUIRED -> explain = true
                        else -> {
                            update(true)
                            openSettings(if (status == Delivery.CHANNEL_BLOCKED) Reminders.CHANNEL_ID_REMINDER else null)
                        }
                    }
                }
            )
        }
        if (status != Delivery.AVAILABLE) {
            Text(stringResource(R.string.med_notification_blocked))
        } else if (enabled && silentChannel) {
            Text(stringResource(R.string.med_notification_silent))
        }
        if (enabled || status != Delivery.AVAILABLE) {
            TextButton(onClick = {
                val channel = status == Delivery.CHANNEL_BLOCKED || status == Delivery.AVAILABLE
                openSettings(if (channel) Reminders.CHANNEL_ID_REMINDER else null)
            }) {
                Text(stringResource(R.string.med_notification_settings))
            }
        }
        if (enabled && blockedEscalation) {
            TextButton(onClick = { openSettings(MoniMedMessagingService.CHANNEL_ID_MISSED_DOSE) }) {
                Text(stringResource(R.string.med_missed_blocked))
            }
        }
        if (status == Delivery.AVAILABLE && enabled && !exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Text(stringResource(R.string.med_notification_delay))
            TextButton(onClick = {
                openSpecialPermissionSettings(context, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }) {
                Text(stringResource(R.string.permissions_item_exact_alarm_title))
            }
        }
    }

    if (explain) {
        fun dismiss() {
            Reminders.markPrompted(context)
            explain = false
            onHandled()
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(stringResource(R.string.med_notification_title)) },
            text = { Text(stringResource(R.string.med_notification_reason)) },
            confirmButton = {
                Button(onClick = {
                    Reminders.markPrompted(context)
                    explain = false
                    if (!enabled) update(true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) { Text(stringResource(R.string.permissions_action_enable)) }
            },
            dismissButton = {
                TextButton(onClick = ::dismiss) { Text(stringResource(R.string.permissions_onboarding_later)) }
            }
        )
    }
}
