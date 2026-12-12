package pt.ubi.di.pdm.monimed.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.buildGoogleMapsUrl
import pt.ubi.di.pdm.monimed.notifications.formatCoordinates
import pt.ubi.di.pdm.monimed.notifications.openMapLocation
import pt.ubi.di.pdm.monimed.ui.theme.LocalMoniMedStatusColors
import pt.ubi.di.pdm.monimed.ui.theme.OnSosEmergency
import pt.ubi.di.pdm.monimed.ui.theme.SosEmergencyBackground

@Composable
fun SosEmergencyContent(
    isSent: Boolean,
    headingText: String,
    countdownText: String,
    sendNowText: String,
    cancelText: String,
    patientName: String,
    isAutonomous: Boolean,
    sosPhone: String,
    onSendNow: () -> Unit,
    onCancel: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier,
    latitude: Double? = null,
    longitude: Double? = null
) {
    val context = LocalContext.current
    val statusColors = LocalMoniMedStatusColors.current
    val smsBody = if (latitude != null && longitude != null) {
        stringResource(
            R.string.patient_sos_sms_body_with_location,
            patientName,
            buildGoogleMapsUrl(latitude, longitude)
        )
    } else {
        stringResource(R.string.patient_sos_sms_body, patientName)
    }

    var hasAutoDialed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isSent, isAutonomous, sosPhone) {
        if (isSent && isAutonomous && sosPhone.isNotBlank() && !hasAutoDialed) {
            hasAutoDialed = true
            launchSosDial(context, sosPhone)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (isSent) MaterialTheme.colorScheme.background else SosEmergencyBackground,
        contentWindowInsets = moniMedSafeContentInsets
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!isSent) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = OnSosEmergency.copy(alpha = 0.2f),
                    modifier = Modifier.size(110.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = stringResource(R.string.patient_sos_cd),
                        tint = OnSosEmergency,
                        modifier = Modifier.padding(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = headingText,
                    style = MaterialTheme.typography.headlineLarge,
                    color = OnSosEmergency,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.titleMedium,
                    color = OnSosEmergency,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(36.dp))

                Button(
                    onClick = onSendNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnSosEmergency,
                        contentColor = SosEmergencyBackground
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Text(
                        text = sendNowText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = OnSosEmergency),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = cancelText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.patient_sos_sent_cd),
                    tint = statusColors.success,
                    modifier = Modifier.size(96.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(
                        if (isAutonomous) {
                            R.string.patient_sos_sent_autonomous_title
                        } else {
                            R.string.patient_sos_sent_dependent_title
                        }
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when {
                        isAutonomous && sosPhone.isNotBlank() ->
                            stringResource(R.string.patient_sos_sent_autonomous_with_phone, sosPhone)
                        isAutonomous ->
                            stringResource(R.string.patient_sos_sent_autonomous_no_phone)
                        else ->
                            stringResource(R.string.patient_sos_sent_dependent_body)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (isAutonomous && sosPhone.isNotBlank()) {
                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = { launchSosDial(context, sosPhone) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SosEmergencyBackground,
                            contentColor = OnSosEmergency
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.patient_sos_call_phone, sosPhone),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { launchSosSms(context, sosPhone, smsBody) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.patient_sos_send_sms),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (latitude != null && longitude != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            R.string.sos_coordinates_label,
                            formatCoordinates(latitude, longitude)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { openMapLocation(context, latitude, longitude, patientName) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sos_open_map_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onBackHome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = stringResource(R.string.patient_sos_back_home),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun launchSosDial(context: Context, sosPhone: String) {
    val dialIntent = Intent(Intent.ACTION_DIAL, "tel:${sosPhone.trim()}".toUri())
    try {
        context.startActivity(dialIntent)
    } catch (_: ActivityNotFoundException) {
    }
}

private fun launchSosSms(context: Context, sosPhone: String, smsBody: String) {
    val smsIntent = Intent(Intent.ACTION_SENDTO, "smsto:${sosPhone.trim()}".toUri()).apply {
        putExtra("sms_body", smsBody)
    }
    try {
        context.startActivity(smsIntent)
    } catch (_: ActivityNotFoundException) {
    }
}
