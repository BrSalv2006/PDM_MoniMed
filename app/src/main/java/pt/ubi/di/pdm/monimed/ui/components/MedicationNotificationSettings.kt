package pt.ubi.di.pdm.monimed.ui.components

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler as Reminders
import pt.ubi.di.pdm.monimed.notifications.MedicationReminderScheduler.Delivery
import pt.ubi.di.pdm.monimed.notifications.MoniMedMessagingService
import pt.ubi.di.pdm.monimed.notifications.ReminderAccount
import pt.ubi.di.pdm.monimed.ui.state.MedicationUi

/** Settings control for local medication dose reminders and Android channel/alarm diagnostics. */
@Composable
internal fun MedicationNotificationSettings(
    medications: List<MedicationUi>,
    account: ReminderAccount,
    onEnabled: () -> Unit
): Unit = key(account.key) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(Reminders.isEnabled(context, account)) }
    var status by remember { mutableStateOf(Reminders.delivery(context)) }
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

    fun openSettings(channel: String? = null) {
        val action = if (channel != null) {
            Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
        } else {
            Settings.ACTION_APP_NOTIFICATION_SETTINGS
        }
        try {
            context.startActivity(
                Intent(action).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    if (channel != null) putExtra(Settings.EXTRA_CHANNEL_ID, channel)
                }
            )
        } catch (_: ActivityNotFoundException) {
        }
    }

    fun update(value: Boolean) {
        enabled = value
        scope.launch {
            withContext(Dispatchers.IO) {
                Reminders.setEnabled(context, value, medications, account)
            }
            if (value) onEnabled()
            status = Reminders.delivery(context)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = Reminders.isEnabled(context, account)
        status = Reminders.delivery(context)
        silentChannel = silent()
        blockedEscalation = missedDoseBlocked()
        val nowExact = exactAllowed()
        if (enabled && exact != nowExact) {
            scope.launch(Dispatchers.IO) {
                Reminders.syncAlarms(context, medications, account)
            }
        }
        exact = nowExact
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = Reminders.delivery(context)
        if (granted) {
            update(true)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<android.app.Activity>()
                .firstOrNull()
            if (activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
            ) {
                openSettings()
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val label = if (account.dependent) R.string.med_notification_title else R.string.notifications_title
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = enabled && status == Delivery.AVAILABLE,
                onCheckedChange = { value ->
                    when {
                        !value || status == Delivery.AVAILABLE -> update(value)
                        status == Delivery.PERMISSION_REQUIRED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        else -> {
                            update(true)
                            openSettings(if (status == Delivery.CHANNEL_BLOCKED) Reminders.CHANNEL_ID_REMINDER else null)
                        }
                    }
                }
            )
        }
        if (status != Delivery.AVAILABLE) {
            Text(
                text = stringResource(R.string.med_notification_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (enabled && silentChannel) {
            Text(
                text = stringResource(R.string.med_notification_silent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            Text(
                text = stringResource(R.string.med_notification_delay),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                openSpecialPermissionSettings(context, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }) {
                Text(stringResource(R.string.permissions_item_exact_alarm_title))
            }
        }
    }
}
