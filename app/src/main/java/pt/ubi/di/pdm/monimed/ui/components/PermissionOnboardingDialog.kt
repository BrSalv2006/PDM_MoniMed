package pt.ubi.di.pdm.monimed.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.hasLocationPermission
import pt.ubi.di.pdm.monimed.ui.state.ActiveSessionRole
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors

data class SpecialPermissionsState(
    val showFullScreenIntent: Boolean,
    val fullScreenIntentGranted: Boolean,
    val showOverlay: Boolean,
    val overlayGranted: Boolean,
    val showBatteryOptimization: Boolean,
    val batteryOptimizationGranted: Boolean,
    val showExactAlarm: Boolean,
    val exactAlarmGranted: Boolean
) {
    val hasPending: Boolean
        get() = (showFullScreenIntent && !fullScreenIntentGranted) ||
            (showOverlay && !overlayGranted) ||
            (showBatteryOptimization && !batteryOptimizationGranted) ||
            (showExactAlarm && !exactAlarmGranted)
}

internal fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName)
        ?: true

internal fun readSpecialPermissionsState(
    context: Context,
    role: ActiveSessionRole
): SpecialPermissionsState {
    val isPatient = role == ActiveSessionRole.DEPENDENT_PATIENT ||
        role == ActiveSessionRole.AUTONOMOUS_PATIENT
    val isCaregiver = role == ActiveSessionRole.CAREGIVER

    val nm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        context.getSystemService(NotificationManager::class.java)
    } else {
        null
    }
    val fsiGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        (nm?.canUseFullScreenIntent() ?: true)

    val overlayGranted = Settings.canDrawOverlays(context)
    val batteryGranted = isIgnoringBatteryOptimizations(context)

    val am = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(AlarmManager::class.java)
    } else {
        null
    }
    val exactAlarmGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        (am?.canScheduleExactAlarms() ?: true)

    return SpecialPermissionsState(
        showFullScreenIntent = (isPatient || isCaregiver) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        fullScreenIntentGranted = fsiGranted,
        showOverlay = isPatient || isCaregiver,
        overlayGranted = overlayGranted,
        showBatteryOptimization = isPatient || isCaregiver,
        batteryOptimizationGranted = batteryGranted,
        showExactAlarm = isPatient && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        exactAlarmGranted = exactAlarmGranted
    )
}

internal fun collectMissingRuntimePermissions(
    context: Context,
    role: ActiveSessionRole
): List<String> {
    if (role == ActiveSessionRole.DISCONNECTED) return emptyList()
    val notificationsPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.POST_NOTIFICATIONS
    } else {
        null
    }
    val notificationsGranted = notificationsPermission == null ||
        ContextCompat.checkSelfPermission(context, notificationsPermission) ==
        PackageManager.PERMISSION_GRANTED
    val isPatient = role == ActiveSessionRole.DEPENDENT_PATIENT ||
        role == ActiveSessionRole.AUTONOMOUS_PATIENT
    return requiredRuntimePermissions(
        notificationsPermission = notificationsPermission,
        notificationsGranted = notificationsGranted,
        isPatient = isPatient,
        locationGranted = hasLocationPermission(context)
    )
}

internal fun requiredRuntimePermissions(
    notificationsPermission: String?,
    notificationsGranted: Boolean,
    isPatient: Boolean,
    locationGranted: Boolean
): List<String> = buildList {
    if (notificationsPermission != null && !notificationsGranted) {
        add(notificationsPermission)
    }
    if (isPatient && !locationGranted) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

internal fun openOverlayPermissionSettings(context: Context) {
    openSpecialPermissionSettings(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
}

@SuppressLint("BatteryLife")
internal fun openBatteryOptimizationSettings(context: Context) {
    val requestIntent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        "package:${context.packageName}".toUri()
    )
    try {
        context.startActivity(requestIntent)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
        }
    }
}

internal fun openSpecialPermissionSettings(context: Context, action: String) {
    val intent = Intent(action, "package:${context.packageName}".toUri())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Guided permission onboarding modal shown immediately after entering a profile
 * whenever special background/lockscreen permissions remain disabled.
 */
@Composable
fun PermissionOnboardingDialog(
    role: ActiveSessionRole,
    state: SpecialPermissionsState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isPatient = role == ActiveSessionRole.DEPENDENT_PATIENT ||
        role == ActiveSessionRole.AUTONOMOUS_PATIENT

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.permissions_onboarding_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        if (isPatient) {
                            R.string.permissions_onboarding_patient_subtitle
                        } else {
                            R.string.permissions_onboarding_caregiver_subtitle
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (state.showFullScreenIntent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    PermissionOnboardingRow(
                        title = stringResource(R.string.permissions_item_fsi_title),
                        description = stringResource(R.string.permissions_item_fsi_desc),
                        granted = state.fullScreenIntentGranted,
                        onEnableClick = {
                            openSpecialPermissionSettings(
                                context,
                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT
                            )
                        }
                    )
                }

                if (state.showOverlay) {
                    PermissionOnboardingRow(
                        title = stringResource(R.string.permissions_item_overlay_title),
                        description = stringResource(
                            if (isPatient) {
                                R.string.permissions_item_overlay_desc
                            } else {
                                R.string.permissions_item_overlay_caregiver_desc
                            }
                        ),
                        granted = state.overlayGranted,
                        onEnableClick = { openOverlayPermissionSettings(context) }
                    )
                }

                if (state.showBatteryOptimization) {
                    PermissionOnboardingRow(
                        title = stringResource(R.string.permissions_item_battery_title),
                        description = stringResource(R.string.permissions_item_battery_desc),
                        granted = state.batteryOptimizationGranted,
                        onEnableClick = { openBatteryOptimizationSettings(context) }
                    )
                }

                if (state.showExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionOnboardingRow(
                        title = stringResource(R.string.permissions_item_exact_alarm_title),
                        description = stringResource(R.string.permissions_item_exact_alarm_desc),
                        granted = state.exactAlarmGranted,
                        onEnableClick = {
                            openSpecialPermissionSettings(
                                context,
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                            )
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.permissions_onboarding_done),
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            if (state.hasPending) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.permissions_onboarding_later),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    )
}

@Composable
private fun PermissionOnboardingRow(
    title: String,
    description: String,
    granted: Boolean,
    onEnableClick: () -> Unit
) {
    val statusColors = LocalMoniMedStatusColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.permissions_status_enabled),
                    tint = statusColors.success
                )
            } else {
                FilledTonalButton(onClick = onEnableClick) {
                    Text(
                        text = stringResource(R.string.permissions_action_enable),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
