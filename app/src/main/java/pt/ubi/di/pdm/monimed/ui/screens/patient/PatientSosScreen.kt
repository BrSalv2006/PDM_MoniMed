package pt.ubi.di.pdm.monimed.ui.screens.patient

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import co.touchlab.kermit.Logger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.notifications.FallDetectionService
import pt.ubi.di.pdm.monimed.notifications.GeoCoordinates
import pt.ubi.di.pdm.monimed.notifications.getCurrentCoordinatesOrNull
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyContent
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

private val sosLogger = Logger.withTag("PatientSosScreen")

/**
 * SOS confirmation screen with a 5-second safety countdown.
 * Dependent patients notify their Caregiver via push notification;
 * Autonomous patients record the SOS event and dial or message their configured SOS contact.
 */
@Composable
fun PatientSosScreen(
    patientName: String,
    onSendSosNow: (latitude: Double?, longitude: Double?) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    isAutonomous: Boolean = false,
    sosPhone: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var countdown by rememberSaveable { mutableIntStateOf(5) }
    var sent by rememberSaveable { mutableStateOf(false) }
    var capturedCoords by remember { mutableStateOf<GeoCoordinates?>(null) }

    LaunchedEffect(Unit) {
        capturedCoords = getCurrentCoordinatesOrNull(context, timeoutMs = 3_000L)
    }

    fun clearPendingFallAlert() {
        try {
            FallDetectionService.cancelPendingFall(context)
        } catch (e: Exception) {
            sosLogger.w(e) { "Failed to cancel pending fall alert" }
        }
    }

    fun completeSos() {
        if (!sent) {
            sent = true
            clearPendingFallAlert()
            scope.launch {
                val coords = capturedCoords ?: getCurrentCoordinatesOrNull(context, timeoutMs = 1_500L)
                capturedCoords = coords
                onSendSosNow(coords?.latitude, coords?.longitude)
            }
        }
    }

    fun cancelSosAndExit() {
        clearPendingFallAlert()
        onCancel()
    }

    LaunchedEffect(sent) {
        if (!sent) {
            while (countdown > 0) {
                delay(1_000)
                countdown--
            }
            completeSos()
        }
    }

    val countdownText = if (isAutonomous && sosPhone.isNotBlank()) {
        pluralStringResource(
            R.plurals.patient_sos_countdown_autonomous,
            countdown,
            sosPhone,
            countdown
        )
    } else {
        pluralStringResource(
            R.plurals.patient_sos_countdown_dependent,
            countdown,
            countdown
        )
    }

    val sendNowText = stringResource(
        if (isAutonomous && sosPhone.isNotBlank()) {
            R.string.patient_sos_call_send_now
        } else {
            R.string.patient_sos_send_now
        }
    )

    SosEmergencyContent(
        isSent = sent,
        headingText = stringResource(R.string.patient_sos_heading),
        countdownText = countdownText,
        sendNowText = sendNowText,
        cancelText = stringResource(R.string.patient_sos_cancel),
        patientName = patientName,
        isAutonomous = isAutonomous,
        sosPhone = sosPhone,
        latitude = capturedCoords?.latitude,
        longitude = capturedCoords?.longitude,
        onSendNow = ::completeSos,
        onCancel = ::cancelSosAndExit,
        onBackHome = onCancel,
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun PatientSosScreenPreview() {
    MoniMedTheme {
        val samplePatient = PreviewFixtures.patients.first()
        PatientSosScreen(
            patientName = samplePatient.name,
            isAutonomous = true,
            sosPhone = samplePatient.phone,
            onSendSosNow = { _, _ -> },
            onCancel = {}
        )
    }
}
