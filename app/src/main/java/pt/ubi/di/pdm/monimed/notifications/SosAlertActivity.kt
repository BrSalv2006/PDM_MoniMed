package pt.ubi.di.pdm.monimed.notifications

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.monimed.ui.theme.OnSosEmergency
import pt.ubi.di.pdm.monimed.ui.theme.SosEmergencyBackground

class SosAlertActivity : ComponentActivity() {

    private var alertPayload by mutableStateOf(SosAlertPayload())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()

        updatePayloadFromIntent(intent)

        setContent {
            BackHandler {
                dismissAlertAndFinish(openMainApp = false)
            }
            MoniMedTheme {
                SosWakeContent(
                    patientName = alertPayload.patientName,
                    description = alertPayload.description,
                    timeLabel = alertPayload.timeLabel,
                    latitude = alertPayload.latitude,
                    longitude = alertPayload.longitude,
                    onOpenMap = { lat, lng, label ->
                        cancelActiveNotification()
                        openMapLocation(this, lat, lng, label)
                    },
                    onOpenApp = { dismissAlertAndFinish(openMainApp = true) },
                    onDismiss = { dismissAlertAndFinish(openMainApp = false) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val previousId = alertPayload.notificationId
        setIntent(intent)
        updatePayloadFromIntent(intent)
        if (previousId != NO_NOTIFICATION_ID && previousId != alertPayload.notificationId) {
            getSystemService(NotificationManager::class.java)?.cancel(previousId)
        }
    }

    private fun cancelActiveNotification() {
        val notificationId = alertPayload.notificationId
        if (notificationId != NO_NOTIFICATION_ID) {
            getSystemService(NotificationManager::class.java)?.cancel(notificationId)
        }
    }

    private fun dismissAlertAndFinish(openMainApp: Boolean) {
        cancelActiveNotification()
        if (openMainApp) {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
        }
        finish()
    }

    private fun updatePayloadFromIntent(intent: Intent?) {
        val patientName = intent?.getStringExtra(EXTRA_PATIENT_NAME)?.takeIf { it.isNotBlank() }
            ?: getString(R.string.label_patient_default)
        val description = intent?.getStringExtra(EXTRA_DESCRIPTION)?.takeIf { it.isNotBlank() }
            ?: getString(R.string.sos_default_description, patientName)
        val timeLabel = intent?.getStringExtra(EXTRA_TIME_LABEL)?.takeIf { it.isNotBlank() }
            ?: getString(R.string.sos_default_time_now)
        val notificationId = intent?.getIntExtra(EXTRA_NOTIFICATION_ID, NO_NOTIFICATION_ID)
            ?: NO_NOTIFICATION_ID
        val rawLat = intent?.getDoubleExtra(EXTRA_LATITUDE, Double.NaN) ?: Double.NaN
        val rawLng = intent?.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN) ?: Double.NaN
        val latitude = rawLat.takeIf { !it.isNaN() }
        val longitude = rawLng.takeIf { !it.isNaN() }
        alertPayload = SosAlertPayload(patientName, description, timeLabel, notificationId, latitude, longitude)
    }

    private data class SosAlertPayload(
        val patientName: String = "",
        val description: String = "",
        val timeLabel: String = "",
        val notificationId: Int = NO_NOTIFICATION_ID,
        val latitude: Double? = null,
        val longitude: Double? = null
    )

    companion object {
        const val EXTRA_PATIENT_NAME = "extra_patient_name"
        const val EXTRA_DESCRIPTION = "extra_description"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
        private const val NO_NOTIFICATION_ID = Int.MIN_VALUE
    }
}

@Composable
private fun SosWakeContent(
    patientName: String,
    description: String,
    timeLabel: String,
    latitude: Double?,
    longitude: Double?,
    onOpenMap: (Double, Double, String) -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val resolvedPatientName = patientName.ifBlank { stringResource(R.string.label_patient_default) }
    val resolvedDescription = description.ifBlank {
        stringResource(R.string.sos_default_description, resolvedPatientName)
    }
    val resolvedTimeLabel = timeLabel.ifBlank { stringResource(R.string.sos_default_time_now) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SosEmergencyBackground)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(24.dp))
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = stringResource(R.string.sos_alert_cd),
                tint = OnSosEmergency,
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.sos_alert_banner_title),
                style = MaterialTheme.typography.headlineLarge,
                color = OnSosEmergency,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = resolvedPatientName,
                style = MaterialTheme.typography.headlineMedium,
                color = OnSosEmergency,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = resolvedDescription,
                style = MaterialTheme.typography.bodyLarge,
                color = OnSosEmergency.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = resolvedTimeLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = OnSosEmergency.copy(alpha = 0.85f)
            )
            if (latitude != null && longitude != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.sos_coordinates_label,
                        formatCoordinates(latitude, longitude)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = OnSosEmergency,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (latitude != null && longitude != null) {
                Button(
                    onClick = { onOpenMap(latitude, longitude, resolvedPatientName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnSosEmergency,
                        contentColor = SosEmergencyBackground
                    )
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sos_open_map_button),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Button(
                onClick = onOpenApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OnSosEmergency,
                    contentColor = SosEmergencyBackground
                )
            ) {
                Text(
                    text = stringResource(R.string.sos_alert_open_app),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OnSosEmergency)
            ) {
                Text(
                    text = stringResource(R.string.sos_alert_dismiss),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
