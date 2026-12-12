package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import android.app.NotificationManager
import android.content.ClipData
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.FullScreenIntentWarningCard
import pt.ubi.di.pdm.monimed.ui.components.SignOutConfirmDialog
import pt.ubi.di.pdm.monimed.ui.components.isIgnoringBatteryOptimizations
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.components.openBatteryOptimizationSettings
import pt.ubi.di.pdm.monimed.ui.components.openOverlayPermissionSettings
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.CaregiverSettingsUi
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver account settings, pairing PIN sharing, fall-detection toggle, and SOS notification permissions.
 */
@Composable
fun CaregiverSettingsScreen(
    settings: CaregiverSettingsUi,
    onSaveSettings: (fallDetectionEnabled: Boolean) -> Unit,
    onSignOut: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    needsRemoteReauth: Boolean = false,
    onCheckPendingUploads: suspend () -> Boolean = { false },
    notificationSettings: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val statusColors = LocalMoniMedStatusColors.current
    var fallDetectionEnabled by remember(settings.fallDetectionEnabled) {
        mutableStateOf(settings.fallDetectionEnabled)
    }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var hasPendingUploads by remember { mutableStateOf(false) }

    var needsFullScreenIntentPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm != null && !nm.canUseFullScreenIntent()
            } else {
                false
            }
        )
    }
    var needsOverlayPermission by remember {
        mutableStateOf(!Settings.canDrawOverlays(context))
    }
    var needsBatteryExemption by remember {
        mutableStateOf(!isIgnoringBatteryOptimizations(context))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(NotificationManager::class.java)
            needsFullScreenIntentPermission = nm != null && !nm.canUseFullScreenIntent()
        }
        needsOverlayPermission = !Settings.canDrawOverlays(context)
        needsBatteryExemption = !isIgnoringBatteryOptimizations(context)
    }

    if (showSignOutConfirmDialog) {
        SignOutConfirmDialog(
            title = stringResource(R.string.settings_sign_out_dialog_title),
            confirmBody = stringResource(R.string.settings_sign_out_confirm_body),
            pendingWarning = stringResource(R.string.settings_sign_out_pending_warning),
            confirmButtonText = stringResource(R.string.settings_sign_out_button),
            hasPendingChanges = hasPendingUploads,
            onConfirm = {
                showSignOutConfirmDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirmDialog = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = moniMedSafeContentInsets,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                windowInsets = moniMedTopBarInsets,
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            if (needsRemoteReauth) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = statusColors.warning.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = statusColors.warning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_reauth_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Profile Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = settings.caregiverName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = settings.caregiverPhone.ifBlank { stringResource(R.string.settings_no_phone) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    notificationSettings()
                }
            }

            // 6-digit pairing PIN Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = settings.caregiverCode.isNotBlank()) {
                            val pinLabel = settings.formattedCode
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipEntry(
                                        ClipData.newPlainText(
                                            pinLabel,
                                            settings.caregiverCode
                                        )
                                    )
                                )
                            }
                        }
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_pin_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = settings.formattedCode.ifBlank {
                                stringResource(R.string.settings_pin_placeholder)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_pin_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.dashboard_copy_code_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            // Full-Screen SOS permission prompt on Android 14+
            if (needsFullScreenIntentPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.settings_fsi_title),
                    body = stringResource(R.string.settings_fsi_description),
                    buttonText = stringResource(R.string.settings_fsi_button)
                )
            }

            if (needsOverlayPermission) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.permissions_item_overlay_title),
                    body = stringResource(R.string.permissions_item_overlay_caregiver_desc),
                    buttonText = stringResource(R.string.fall_overlay_prompt_button),
                    onGrantClick = { openOverlayPermissionSettings(context) }
                )
            }

            if (needsBatteryExemption) {
                FullScreenIntentWarningCard(
                    title = stringResource(R.string.battery_warning_title),
                    body = stringResource(R.string.battery_warning_body),
                    buttonText = stringResource(R.string.battery_warning_button),
                    onGrantClick = { openBatteryOptimizationSettings(context) }
                )
            }

            // Fall detection toggle
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = fallDetectionEnabled,
                            role = Role.Switch,
                            onValueChange = { checked ->
                                fallDetectionEnabled = checked
                                onSaveSettings(checked)
                            }
                        )
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_fall_detection_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.settings_fall_detection_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = fallDetectionEnabled,
                        onCheckedChange = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    scope.launch {
                        hasPendingUploads = onCheckPendingUploads()
                        showSignOutConfirmDialog = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_sign_out_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverSettingsScreenPreview() {
    MoniMedTheme {
        CaregiverSettingsScreen(
            settings = PreviewFixtures.caregiverSettings,
            onSaveSettings = {},
            onSignOut = {},
            onNavigateBack = {}
        )
    }
}
