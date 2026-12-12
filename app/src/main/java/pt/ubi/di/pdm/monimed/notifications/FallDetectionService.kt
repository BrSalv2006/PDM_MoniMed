package pt.ubi.di.pdm.monimed.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import androidx.core.net.toUri
import pt.ubi.di.pdm.monimed.MainActivity
import pt.ubi.di.pdm.monimed.MoniMedApplication
import pt.ubi.di.pdm.monimed.R

sealed interface FallAlertUiState {
    data object Idle : FallAlertUiState

    data class Countdown(
        val patientName: String,
        val secondsRemaining: Int,
        val isAutonomous: Boolean,
        val sosPhone: String
    ) : FallAlertUiState

    data class Sent(
        val patientName: String,
        val isAutonomous: Boolean,
        val sosPhone: String,
        val latitude: Double? = null,
        val longitude: Double? = null
    ) : FallAlertUiState
}

class FallDetectionService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fallDetector = FallDetector()
    private val stateLock = Any()

    private var sensorManager: SensorManager? = null
    private var sensorThread: HandlerThread? = null
    private var fallCountdownJob: Job? = null
    private var pendingLocationDeferred: Deferred<GeoCoordinates?>? = null
    private var fallWakeLock: PowerManager.WakeLock? = null
    private var isDispatchingFall = false

    @Volatile
    private var activePatientId: String = ""
    @Volatile
    private var activePatientName: String = ""
    @Volatile
    private var activeIsAutonomous: Boolean = false
    @Volatile
    private var activeSosPhone: String = ""
    @Volatile
    private var isSensorRegistered = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_CANCEL_FALL -> {
                cancelPendingFallAlert()
                if (!isSensorRegistered) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                return START_STICKY
            }

            ACTION_DISMISS_RESULT -> {
                dismissResultState()
                if (!isSensorRegistered) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                return START_STICKY
            }

            ACTION_SEND_NOW -> {
                triggerImmediateFallDispatch()
                if (!isSensorRegistered && fallCountdownJob?.isActive != true) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                return START_STICKY
            }

            ACTION_START, null -> {
                if (intent != null) {
                    synchronized(stateLock) {
                        activePatientId = intent.getStringExtra(EXTRA_PATIENT_ID).orEmpty()
                        activePatientName = intent.getStringExtra(EXTRA_PATIENT_NAME).orEmpty().trim()
                        activeIsAutonomous = intent.getBooleanExtra(EXTRA_IS_AUTONOMOUS, false)
                        activeSosPhone = intent.getStringExtra(EXTRA_SOS_PHONE).orEmpty()
                    }
                }
                if (activePatientId.isBlank() || activePatientName.isBlank()) {
                    serviceScope.launch { restorePatientMetadataIfNeeded() }
                }
                ensureChannels()
                promoteToForeground()
                registerAccelerometer()
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private suspend fun restorePatientMetadataIfNeeded() {
        try {
            val repo = (applicationContext as MoniMedApplication).repository
            repo.ensureDatabaseReady()
            val profile = repo.observeCurrentProfile().first()
            val patient = repo.observePatients().first().firstOrNull()
            val isAutonomous = profile?.profileType == "AUTONOMOUS"
            val shouldMonitor = patient != null && when {
                isAutonomous -> profile.fallDetectionEnabled
                profile == null -> patient.fallDetectionEnabled
                else -> false
            }
            if (!shouldMonitor) {
                stopMonitoring()
                stopSelf()
                return
            }
            synchronized(stateLock) {
                if (activePatientId.isBlank()) {
                    activePatientId = patient.id
                }
                if (activePatientName.isBlank()) {
                    activePatientName = patient.name
                }
                activeIsAutonomous = isAutonomous
                activeSosPhone = if (isAutonomous) profile.sosPhone.orEmpty() else ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore fall monitor patient metadata", e)
        }
    }

    private fun promoteToForeground() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID_MONITOR)
            .setSmallIcon(R.drawable.ic_sos_notification)
            .setContentTitle(getString(R.string.fall_monitor_notification_title))
            .setContentText(getString(R.string.fall_monitor_notification_body))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fgsType = if (canUseBackgroundLocationFgs(this)) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            }
            try {
                startForeground(NOTIFICATION_ID_MONITOR, notification, fgsType)
            } catch (e: SecurityException) {
                // No arranque em segundo plano sem ACCESS_BACKGROUND_LOCATION o tipo LOCATION falha; mantém HEALTH.
                Log.w(TAG, "Location FGS type rejected in background; falling back to HEALTH", e)
                startForeground(
                    NOTIFICATION_ID_MONITOR,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                )
            }
        } else {
            startForeground(NOTIFICATION_ID_MONITOR, notification)
        }
    }

    private fun registerAccelerometer() {
        synchronized(stateLock) {
            if (isSensorRegistered) return
            val manager = getSystemService(SensorManager::class.java) ?: return
            val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val thread = sensorThread?.takeIf { it.isAlive }
                ?: HandlerThread("FallSensorThread").apply { start() }.also { sensorThread = it }
            sensorManager = manager
            isSensorRegistered = manager.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_GAME,
                0,
                Handler(thread.looper)
            )
            if (!isSensorRegistered) {
                thread.quitSafely()
                sensorThread = null
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || event.values.size < 3) return
        val timestampMs = event.timestamp / 1_000_000L
        val fallDetected = fallDetector.onAccelerometerSample(
            x = event.values[0],
            y = event.values[1],
            z = event.values[2],
            timestampMs = timestampMs
        )
        if (fallDetected) {
            onConfirmedFall()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun onConfirmedFall() {
        synchronized(stateLock) {
            if (fallCountdownJob?.isActive == true) return
        }
        serviceScope.launch {
            if (activePatientId.isBlank() || activePatientName.isBlank()) {
                restorePatientMetadataIfNeeded()
            }
            val idSnapshot: String
            val nameSnapshot: String
            val autonomousSnapshot: Boolean
            val sosPhoneSnapshot: String
            synchronized(stateLock) {
                idSnapshot = activePatientId
                nameSnapshot = activePatientName.ifBlank { getString(R.string.label_patient_default) }
                autonomousSnapshot = activeIsAutonomous
                sosPhoneSnapshot = activeSosPhone
                if (idSnapshot.isBlank() || fallCountdownJob?.isActive == true) return@launch
            }
            startFallCountdown(
                patientIdSnapshot = idSnapshot,
                patientNameSnapshot = nameSnapshot,
                autonomousSnapshot = autonomousSnapshot,
                sosPhoneSnapshot = sosPhoneSnapshot
            )
        }
    }

    private fun startFallCountdown(
        patientIdSnapshot: String,
        patientNameSnapshot: String,
        autonomousSnapshot: Boolean,
        sosPhoneSnapshot: String
    ) {
        synchronized(stateLock) {
            if (fallCountdownJob?.isActive == true) return
            acquireFallWakeLock()
            ensureChannels()

            _alertUiState.value = FallAlertUiState.Countdown(
                patientName = patientNameSnapshot,
                secondsRemaining = FALL_COUNTDOWN_SECONDS,
                isAutonomous = autonomousSnapshot,
                sosPhone = sosPhoneSnapshot
            )

            val fallActivityIntent = createFallActivityIntent()
            val fullScreenPendingIntent = PendingIntent.getActivity(
                this,
                REQ_OPEN_FALL_ACTIVITY,
                fallActivityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelPendingIntent = PendingIntent.getService(
                this,
                REQ_CANCEL_FALL,
                Intent(this, FallDetectionService::class.java).apply { action = ACTION_CANCEL_FALL },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val sendNowPendingIntent = PendingIntent.getService(
                this,
                REQ_SEND_NOW,
                Intent(this, FallDetectionService::class.java).apply { action = ACTION_SEND_NOW },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val sendNowActionRes = if (autonomousSnapshot && sosPhoneSnapshot.isNotBlank()) {
                R.string.patient_sos_call_send_now
            } else {
                R.string.patient_sos_send_now
            }

            val manager = getSystemService(NotificationManager::class.java)
            val alertNotification = NotificationCompat.Builder(this, CHANNEL_ID_FALL_ALERT)
                .setSmallIcon(R.drawable.ic_sos_notification)
                .setColor(ContextCompat.getColor(this, R.color.sos_red))
                .setContentTitle(getString(R.string.fall_detected_notification_title))
                .setContentText(getString(R.string.fall_detected_notification_body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setFullScreenIntent(fullScreenPendingIntent, true)
                .setContentIntent(fullScreenPendingIntent)
                .addAction(
                    R.drawable.ic_sos_notification,
                    getString(sendNowActionRes),
                    sendNowPendingIntent
                )
                .addAction(
                    R.drawable.ic_sos_notification,
                    getString(R.string.fall_detected_cancel_action),
                    cancelPendingIntent
                )
                .build()
                .apply {
                    flags = flags or Notification.FLAG_INSISTENT
                }
            manager?.notify(NOTIFICATION_ID_FALL_ALERT, alertNotification)

            if (android.provider.Settings.canDrawOverlays(this)) {
                try {
                    startActivity(fallActivityIntent)
                } catch (e: Exception) {
                    Log.d(TAG, "Direct FallAlertActivity launch deferred to FullScreenIntent", e)
                }
            }

            val locationDeferred = serviceScope.async {
                getCurrentCoordinatesOrNull(this@FallDetectionService, timeoutMs = 4_000L)
            }
            pendingLocationDeferred = locationDeferred

            fallCountdownJob = serviceScope.launch {
                val thisJob = currentCoroutineContext()[Job]
                try {
                    for (remaining in FALL_COUNTDOWN_SECONDS downTo 1) {
                        _alertUiState.value = FallAlertUiState.Countdown(
                            patientName = patientNameSnapshot,
                            secondsRemaining = remaining,
                            isAutonomous = autonomousSnapshot,
                            sosPhone = sosPhoneSnapshot
                        )
                        delay(1.seconds)
                    }
                    synchronized(stateLock) {
                        if (isDispatchingFall) return@launch
                        isDispatchingFall = true
                    }
                    val coords = withTimeoutOrNull(1_500.milliseconds) { locationDeferred.await() }
                    dispatchFallSosAlert(
                        patientIdSnapshot = patientIdSnapshot,
                        patientNameSnapshot = patientNameSnapshot,
                        autonomousSnapshot = autonomousSnapshot,
                        sosPhoneSnapshot = sosPhoneSnapshot,
                        coordinates = coords
                    )
                } finally {
                    synchronized(stateLock) {
                        if (fallCountdownJob === thisJob) {
                            isDispatchingFall = false
                            releaseFallWakeLock()
                        }
                    }
                }
            }
        }
    }

    private fun triggerImmediateFallDispatch() {
        val currentState = _alertUiState.value as? FallAlertUiState.Countdown ?: return
        synchronized(stateLock) {
            if (isDispatchingFall) return
            isDispatchingFall = true
            fallCountdownJob?.cancel()
            val locationDeferred = pendingLocationDeferred
            fallCountdownJob = serviceScope.launch {
                val thisJob = currentCoroutineContext()[Job]
                acquireFallWakeLock()
                try {
                    if (activePatientId.isBlank()) {
                        restorePatientMetadataIfNeeded()
                    }
                    val targetId = activePatientId
                    if (targetId.isBlank()) {
                        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_FALL_ALERT)
                        _alertUiState.value = FallAlertUiState.Idle
                        return@launch
                    }
                    val coords = withTimeoutOrNull(2.seconds) { locationDeferred?.await() }
                        ?: getCurrentCoordinatesOrNull(this@FallDetectionService, timeoutMs = 2_000L)
                    dispatchFallSosAlert(
                        patientIdSnapshot = targetId,
                        patientNameSnapshot = currentState.patientName,
                        autonomousSnapshot = currentState.isAutonomous,
                        sosPhoneSnapshot = currentState.sosPhone,
                        coordinates = coords
                    )
                } finally {
                    synchronized(stateLock) {
                        isDispatchingFall = false
                        if (fallCountdownJob === thisJob) {
                            releaseFallWakeLock()
                        }
                    }
                }
            }
        }
    }

    private suspend fun dispatchFallSosAlert(
        patientIdSnapshot: String,
        patientNameSnapshot: String,
        autonomousSnapshot: Boolean,
        sosPhoneSnapshot: String,
        coordinates: GeoCoordinates?
    ) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.cancel(NOTIFICATION_ID_FALL_ALERT)
        try {
            val repo = (applicationContext as MoniMedApplication).repository
            repo.ensureDatabaseReady()
            repo.startSyncIfConfigured()
            repo.sendSosAlert(
                patientId = patientIdSnapshot,
                senderName = patientNameSnapshot,
                latitude = coordinates?.latitude,
                longitude = coordinates?.longitude
            )
            _alertUiState.value = FallAlertUiState.Sent(
                patientName = patientNameSnapshot,
                isAutonomous = autonomousSnapshot,
                sosPhone = sosPhoneSnapshot,
                latitude = coordinates?.latitude,
                longitude = coordinates?.longitude
            )

            // Aguarda brevemente o escoamento da fila PowerSync; força reconexão se estiver parada em segundo plano.
            val nudgeAtMs = System.currentTimeMillis() + 2_000L
            val deadlineMs = System.currentTimeMillis() + SYNC_FLUSH_WAIT_MS
            var forcedReconnect = false
            while (System.currentTimeMillis() < deadlineMs && repo.hasPendingUploads()) {
                if (!forcedReconnect && System.currentTimeMillis() >= nudgeAtMs) {
                    forcedReconnect = true
                    repo.startSyncIfConfigured(forceReconnect = true)
                }
                delay(250.milliseconds)
            }

            if (repo.hasPendingUploads()) {
                SosAlertSyncWorker.enqueue(this)
            }

            if (android.provider.Settings.canDrawOverlays(this)) {
                try {
                    startActivity(createFallActivityIntent())
                } catch (e: Exception) {
                    Log.d(TAG, "Unable to launch sent FallAlertActivity via overlay", e)
                }
            }

            val sentTextRes = if (autonomousSnapshot) {
                R.string.patient_sos_sent_autonomous_title
            } else {
                R.string.patient_sos_sent_dependent_title
            }
            val openFallPendingIntent = PendingIntent.getActivity(
                this,
                REQ_OPEN_FALL_ACTIVITY,
                createFallActivityIntent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val sentBuilder = NotificationCompat.Builder(this, CHANNEL_ID_FALL_ALERT)
                .setSmallIcon(R.drawable.ic_sos_notification)
                .setColor(ContextCompat.getColor(this, R.color.sos_red))
                .setContentTitle(getString(R.string.sos_default_title))
                .setContentText(getString(sentTextRes))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openFallPendingIntent)
                .setSilent(true)
                .setAutoCancel(true)

            if (autonomousSnapshot && sosPhoneSnapshot.isNotBlank()) {
                val dialPendingIntent = PendingIntent.getActivity(
                    this,
                    REQ_DIAL_SOS,
                    Intent(Intent.ACTION_DIAL, "tel:${sosPhoneSnapshot.trim()}".toUri()),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                sentBuilder.addAction(
                    R.drawable.ic_sos_notification,
                    getString(R.string.patient_sos_open_or_call),
                    dialPendingIntent
                )
            }

            manager?.notify(NOTIFICATION_ID_FALL_ALERT, sentBuilder.build())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to dispatch fall SOS alert", e)
            _alertUiState.value = FallAlertUiState.Idle
        }
    }

    private fun createFallActivityIntent(): Intent =
        Intent(this, FallAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    private fun cancelPendingFallAlert() {
        synchronized(stateLock) {
            pendingLocationDeferred?.cancel()
            pendingLocationDeferred = null
            fallCountdownJob?.cancel()
            fallCountdownJob = null
            isDispatchingFall = false
            releaseFallWakeLock()
        }
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_FALL_ALERT)
        _alertUiState.value = FallAlertUiState.Idle
    }

    private fun dismissResultState() {
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_FALL_ALERT)
        if (_alertUiState.value is FallAlertUiState.Sent) {
            _alertUiState.value = FallAlertUiState.Idle
        }
    }

    private fun acquireFallWakeLock() {
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        val lock = fallWakeLock ?: powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        ).also {
            it.setReferenceCounted(false)
            fallWakeLock = it
        }
        if (!lock.isHeld) {
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseFallWakeLock() {
        val lock = fallWakeLock ?: return
        if (lock.isHeld) {
            try {
                lock.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun stopMonitoring() {
        cancelPendingFallAlert()
        synchronized(stateLock) {
            if (isSensorRegistered) {
                sensorManager?.unregisterListener(this)
                isSensorRegistered = false
            }
            sensorThread?.quitSafely()
            sensorThread = null
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun ensureChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID_MONITOR) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_MONITOR,
                    getString(R.string.fall_monitor_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        SosNotificationDefaults.ensureAlarmChannel(
            context = this,
            manager = manager,
            channelId = CHANNEL_ID_FALL_ALERT,
            channelName = getString(R.string.fall_alert_channel_name)
        )
    }

    override fun onDestroy() {
        stopMonitoring()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "pt.ubi.di.pdm.monimed.action.START_FALL_MONITOR"
        const val ACTION_STOP = "pt.ubi.di.pdm.monimed.action.STOP_FALL_MONITOR"
        const val ACTION_CANCEL_FALL = "pt.ubi.di.pdm.monimed.action.CANCEL_FALL_ALERT"
        const val ACTION_SEND_NOW = "pt.ubi.di.pdm.monimed.action.SEND_FALL_NOW"
        const val ACTION_DISMISS_RESULT = "pt.ubi.di.pdm.monimed.action.DISMISS_FALL_RESULT"
        const val EXTRA_PATIENT_ID = "extra_patient_id"
        const val EXTRA_PATIENT_NAME = "extra_patient_name"
        const val EXTRA_IS_AUTONOMOUS = "extra_is_autonomous"
        const val EXTRA_SOS_PHONE = "extra_sos_phone"

        private val _alertUiState = MutableStateFlow<FallAlertUiState>(FallAlertUiState.Idle)
        val alertUiState: StateFlow<FallAlertUiState> = _alertUiState.asStateFlow()

        private const val TAG = "FallDetectionService"
        private const val WAKE_LOCK_TAG = "MoniMed::FallAlertWakeLock"
        private const val CHANNEL_ID_MONITOR = "monimed_fall_monitor"
        private const val CHANNEL_ID_FALL_ALERT = "monimed_fall_alert"
        private const val NOTIFICATION_ID_MONITOR = 3001
        private const val NOTIFICATION_ID_FALL_ALERT = 3002
        private const val REQ_OPEN_APP = 3101
        private const val REQ_CANCEL_FALL = 3102
        private const val REQ_OPEN_FALL_ACTIVITY = 3103
        private const val REQ_SEND_NOW = 3104
        private const val REQ_DIAL_SOS = 3105
        private const val FALL_COUNTDOWN_SECONDS = 10
        private const val WAKE_LOCK_TIMEOUT_MS = 45_000L
        private const val SYNC_FLUSH_WAIT_MS = 10_000L

        fun start(
            context: Context,
            patientId: String,
            patientName: String,
            isAutonomous: Boolean = false,
            sosPhone: String = ""
        ) {
            val intent = Intent(context, FallDetectionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PATIENT_ID, patientId)
                putExtra(EXTRA_PATIENT_NAME, patientName)
                putExtra(EXTRA_IS_AUTONOMOUS, isAutonomous)
                putExtra(EXTRA_SOS_PHONE, sosPhone)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FallDetectionService::class.java))
        }

        fun cancelPendingFall(context: Context) {
            if (_alertUiState.value is FallAlertUiState.Idle) return
            try {
                context.startService(
                    Intent(context, FallDetectionService::class.java).apply {
                        action = ACTION_CANCEL_FALL
                    }
                )
            } catch (_: Exception) {
                _alertUiState.value = FallAlertUiState.Idle
            }
        }

        fun sendNow(context: Context) {
            if (_alertUiState.value is FallAlertUiState.Idle) return
            try {
                context.startService(
                    Intent(context, FallDetectionService::class.java).apply {
                        action = ACTION_SEND_NOW
                    }
                )
            } catch (_: Exception) {
            }
        }

        fun dismissSentAlert(context: Context) {
            if (_alertUiState.value is FallAlertUiState.Idle) return
            try {
                context.startService(
                    Intent(context, FallDetectionService::class.java).apply {
                        action = ACTION_DISMISS_RESULT
                    }
                )
            } catch (_: Exception) {
                _alertUiState.value = FallAlertUiState.Idle
            }
        }
    }
}
