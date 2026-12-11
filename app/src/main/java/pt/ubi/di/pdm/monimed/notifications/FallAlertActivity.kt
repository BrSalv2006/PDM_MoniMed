package pt.ubi.di.pdm.monimed.notifications

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.components.SosEmergencyContent
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Full-screen lockscreen-capable Activity launched when accelerometer fall detection confirms a fall.
 * Observes [FallDetectionService.alertUiState] so countdown cancellation and SOS dispatch remain single-source.
 */
class FallAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()

        setContent {
            val alertState by FallDetectionService.alertUiState.collectAsStateWithLifecycle()

            LaunchedEffect(alertState) {
                if (alertState is FallAlertUiState.Idle) {
                    finish()
                }
            }

            BackHandler {
                when (alertState) {
                    is FallAlertUiState.Sent -> {
                        FallDetectionService.dismissSentAlert(this)
                        finish()
                    }
                    else -> {
                        FallDetectionService.cancelPendingFall(this)
                        finish()
                    }
                }
            }

            MoniMedTheme {
                when (val current = alertState) {
                    is FallAlertUiState.Countdown -> {
                        val countdownText = if (current.isAutonomous && current.sosPhone.isNotBlank()) {
                            pluralStringResource(
                                R.plurals.fall_detected_countdown_autonomous,
                                current.secondsRemaining,
                                current.sosPhone,
                                current.secondsRemaining
                            )
                        } else {
                            pluralStringResource(
                                R.plurals.fall_detected_countdown_dependent,
                                current.secondsRemaining,
                                current.secondsRemaining
                            )
                        }
                        val sendNowLabel = stringResource(
                            if (current.isAutonomous && current.sosPhone.isNotBlank()) {
                                R.string.patient_sos_call_send_now
                            } else {
                                R.string.patient_sos_send_now
                            }
                        )
                        SosEmergencyContent(
                            isSent = false,
                            headingText = stringResource(R.string.fall_detected_heading),
                            countdownText = countdownText,
                            sendNowText = sendNowLabel,
                            cancelText = stringResource(R.string.fall_detected_cancel_action),
                            patientName = current.patientName,
                            isAutonomous = current.isAutonomous,
                            sosPhone = current.sosPhone,
                            onSendNow = { FallDetectionService.sendNow(this) },
                            onCancel = {
                                FallDetectionService.cancelPendingFall(this)
                                finish()
                            },
                            onBackHome = {
                                FallDetectionService.dismissSentAlert(this)
                                finish()
                            }
                        )
                    }

                    is FallAlertUiState.Sent -> {
                        SosEmergencyContent(
                            isSent = true,
                            headingText = stringResource(R.string.fall_detected_heading),
                            countdownText = "",
                            sendNowText = "",
                            cancelText = "",
                            patientName = current.patientName,
                            isAutonomous = current.isAutonomous,
                            sosPhone = current.sosPhone,
                            latitude = current.latitude,
                            longitude = current.longitude,
                            onSendNow = {},
                            onCancel = {},
                            onBackHome = {
                                FallDetectionService.dismissSentAlert(this)
                                finish()
                            }
                        )
                    }

                    FallAlertUiState.Idle -> Unit
                }
            }
        }
    }
}
