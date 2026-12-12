package pt.ubi.di.pdm.monimed.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.PowerManager
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import co.touchlab.kermit.Logger
import com.google.firebase.FirebaseApp
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import com.powersync.ExperimentalPowerSyncAPI
import com.powersync.PowerSyncDatabase
import com.powersync.connector.supabase.SupabaseAuthenticator
import com.powersync.connectors.MutationUploader
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.UpdateType
import com.powersync.db.schema.RawTable
import com.powersync.db.schema.RawTableSchema
import com.powersync.db.schema.Schema
import com.powersync.integrations.room.RoomConnectionPool
import com.powersync.integrations.room.loadPowerSyncExtension
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pt.ubi.di.pdm.monimed.BuildConfig
import pt.ubi.di.pdm.monimed.data.local.AlertEntity
import pt.ubi.di.pdm.monimed.data.local.MoniMedDatabase
import pt.ubi.di.pdm.monimed.data.local.PatientEntity
import pt.ubi.di.pdm.monimed.data.local.UserProfileEntity
import pt.ubi.di.pdm.monimed.data.repository.CaregiverPinRateLimitedException
import pt.ubi.di.pdm.monimed.notifications.GeoCoordinates
import pt.ubi.di.pdm.monimed.notifications.SosAlertSyncWorker
import pt.ubi.di.pdm.monimed.notifications.getCurrentCoordinatesOrNull
import kotlin.coroutines.resume

@Serializable
private data class RemoteUserProfileDto(
    val id: String,
    @SerialName("profile_type") val profileType: String,
    val name: String,
    val phone: String,
    @SerialName("sos_phone") val sosPhone: String? = null,
    @SerialName("caregiver_code") val caregiverCode: String? = null,
    @SerialName("photo_uri") val photoUri: String? = null,
    @SerialName("fcm_token") val fcmToken: String? = null,
    @SerialName("fall_detection_enabled") val fallDetectionEnabled: Boolean = true,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
private data class RemotePatientDto(
    val id: String,
    @SerialName("caregiver_id") val caregiverId: String,
    @SerialName("patient_auth_id") val patientAuthId: String? = null,
    @SerialName("patient_code") val patientCode: String? = null,
    val name: String,
    val age: Int = 0,
    val address: String = "",
    val phone: String = "",
    @SerialName("fall_detection_enabled") val fallDetectionEnabled: Boolean = true,
    @SerialName("photo_uri") val photoUri: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
private data class RemoteAlertInsertDto(
    val id: String,
    @SerialName("patient_id") val patientId: String,
    val type: String,
    val title: String,
    val description: String,
    @SerialName("time_label") val timeLabel: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val resolved: Boolean = false,
    @SerialName("created_at") val createdAt: String
)

@Serializable
private data class IdOnlyDto(val id: String)

private val uploadJson = Json { encodeDefaults = true }

private fun UserProfileEntity.toRemoteDto(): RemoteUserProfileDto = RemoteUserProfileDto(
    id = id,
    profileType = profileType,
    name = name,
    phone = phone,
    sosPhone = sosPhone,
    caregiverCode = caregiverCode,
    photoUri = photoUri,
    fcmToken = fcmToken,
    fallDetectionEnabled = fallDetectionEnabled,
    createdAt = createdAt
)

private fun PatientEntity.toRemoteDto(): RemotePatientDto = RemotePatientDto(
    id = id,
    caregiverId = caregiverId,
    patientAuthId = patientAuthId,
    patientCode = patientCode,
    name = name,
    age = age,
    address = address,
    phone = phone,
    fallDetectionEnabled = fallDetectionEnabled,
    photoUri = photoUri,
    createdAt = createdAt
)

private fun AlertEntity.toRemoteDto(): RemoteAlertInsertDto = RemoteAlertInsertDto(
    id = id,
    patientId = patientId,
    type = type,
    title = title,
    description = description,
    timeLabel = timeLabel,
    latitude = latitude,
    longitude = longitude,
    resolved = resolved,
    createdAt = createdAt
)

private inline fun <reified T> encodeDtoWithoutBlankTimestamp(
    dto: T,
    timestampKey: String = "created_at"
): JsonObject {
    val obj = uploadJson.encodeToJsonElement(dto).jsonObject
    val tsValue = obj[timestampKey]?.jsonPrimitive?.contentOrNull
    return if (tsValue.isNullOrBlank()) {
        JsonObject(obj.filterKeys { it != timestampKey })
    } else {
        obj
    }
}

data class AuthenticatedUserSummary(
    val id: String,
    val isAnonymous: Boolean,
    val metadataName: String? = null,
    val metadataPhone: String? = null,
    val metadataSosPhone: String? = null
)

/**
 * Backend contract abstracted from [MoniMedSyncManager] so repository and ViewModel unit tests
 * can run cleanly on the JVM with test doubles.
 */
interface MoniMedBackend {
    val isConfigured: Boolean
    val sessionStatus: Flow<SessionStatus>
    fun currentUserOrNull(): AuthenticatedUserSummary?
    suspend fun ensureDatabaseReady()
    suspend fun startSync(forceReconnect: Boolean = false)
    suspend fun requestPhoneOtp(e164Phone: String, createUser: Boolean, userMetadata: JsonObject? = null)
    suspend fun verifyPhoneOtp(e164Phone: String, otpCode: String)
    suspend fun resendPhoneOtp(e164Phone: String)
    suspend fun fetchRemoteProfile(userId: String): UserProfileEntity?
    suspend fun hasRemotePatient(caregiverId: String): Boolean
    suspend fun updateRemoteFcmToken(userId: String, token: String)
    suspend fun clearRemoteFcmToken(userId: String)
    suspend fun linkPatientWithCode(code: String): String
    suspend fun verifyCaregiverCode(code: String): Boolean
    suspend fun fetchFcmTokenOrNull(): String?
    suspend fun dispatchAlertImmediate(alert: AlertEntity): Boolean
    fun enqueueBackgroundAlertFlush() {}
    suspend fun resolveCurrentCoordinatesOrNull(): GeoCoordinates? = null
    suspend fun hasPendingUploads(): Boolean
    suspend fun clearLocalDatabase()
    suspend fun signOut()
    fun close()
}

private val E164_REGEX = Regex("""^\+[1-9]\d{7,14}$""")
private val PT_LOCAL_REGEX = Regex("""^[29]\d{8}$""")

/**
 * Normalizes a phone number into E.164 format, defaulting 9-digit Portuguese numbers to `+351`.
 * Returns `null` when the cleaned input does not match a valid phone pattern.
 */
fun normalizePortuguesePhone(raw: String): String? {
    val compact = raw.trim().replace(Regex("""[\s\-().]"""), "")
    if (compact.isEmpty()) return null
    val withPlus = if (compact.startsWith("00")) "+${compact.drop(2)}" else compact
    return when {
        withPlus.startsWith("+") -> withPlus.takeIf { E164_REGEX.matches(it) }
        PT_LOCAL_REGEX.matches(withPlus) -> "+351$withPlus"
        else -> null
    }
}

/**
 * Formats an E.164 phone string (especially `+351`) for readable display on OTP screens.
 */
fun formatPhoneForDisplay(e164Phone: String): String {
    if (e164Phone.startsWith("+351") && e164Phone.length == 13) {
        val local = e164Phone.removePrefix("+351")
        return "+351 ${local.substring(0, 3)} ${local.substring(3, 6)} ${local.substring(6, 9)}"
    }
    return e164Phone
}

/**
 * Manages the unified Supabase + PowerSync + Room 3 + FCM token connection.
 * Configure SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, and POWERSYNC_URL in app/build.gradle.kts.
 */
@OptIn(ExperimentalPowerSyncAPI::class)
class MoniMedSyncManager(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : MoniMedBackend {

    private val appContext = context.applicationContext
    private val schema = moniMedPowerSyncSchema()
    private val syncScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val syncMutex = Mutex()
    private val sessionManager by lazy { EncryptedSessionManager(appContext, ioDispatcher) }

    @Volatile
    private var isRoomInitialized = false

    override val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank() &&
            BuildConfig.POWERSYNC_URL.isNotBlank()

    val supabase: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth) {
                sessionManager = this@MoniMedSyncManager.sessionManager
            }
            install(Postgrest)
        }
    }

    override val sessionStatus: Flow<SessionStatus>
        get() = supabase.auth.sessionStatus

    val roomDb: MoniMedDatabase by lazy {
        val dbPath = appContext.getDatabasePath("monimed.db").absolutePath
        val driver = BundledSQLiteDriver().apply { loadPowerSyncExtension() }
        Room.databaseBuilder<MoniMedDatabase>(
            context = appContext,
            name = dbPath
        )
            .setDriver(driver)
            .setQueryCoroutineContext(ioDispatcher)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()
            .also { isRoomInitialized = true }
    }

    private val syncLogger = Logger.withTag("MoniMedSync")
    private var powerSyncDb: PowerSyncDatabase? = null
    private var isSyncConnected = false

    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var sawNetworkLoss = false

    override fun currentUserOrNull(): AuthenticatedUserSummary? {
        val user = supabase.auth.currentUserOrNull() ?: return null
        val metadata = user.userMetadata
        return AuthenticatedUserSummary(
            id = user.id,
            isAnonymous = user.isAnonymous == true,
            metadataName = metadata?.get("name")?.jsonPrimitive?.contentOrNull,
            metadataPhone = metadata?.get("phone")?.jsonPrimitive?.contentOrNull ?: user.phone,
            metadataSosPhone = metadata?.get("sos_phone")?.jsonPrimitive?.contentOrNull
        )
    }

    override suspend fun ensureDatabaseReady() {
        syncMutex.withLock {
            ensureOpenPowerSyncLocked()
        }
    }

    override suspend fun startSync(forceReconnect: Boolean) {
        check(isConfigured) {
            "Define SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, and POWERSYNC_URL in app/build.gradle.kts"
        }

        syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            if (forceReconnect && isSyncConnected) {
                ps.disconnect()
                isSyncConnected = false
            }

            if (!isSyncConnected) {
                val authenticator = SupabaseAuthenticator(supabase)
                val uploader = MoniMedSupabaseUploader(
                    supabaseClient = supabase,
                    roomDb = roomDb,
                    syncLogger = syncLogger
                )
                ps.connect(
                    endpoint = BuildConfig.POWERSYNC_URL,
                    authenticator = authenticator,
                    uploader = uploader
                )
                isSyncConnected = true
            }
        }
    }

    private suspend fun ensureOpenPowerSyncLocked(): PowerSyncDatabase {
        ensureNetworkCallbackRegisteredLocked()
        return powerSyncDb ?: PowerSyncDatabase.opened(
            pool = RoomConnectionPool(db = roomDb, schema = schema),
            scope = syncScope,
            schema = schema,
            identifier = "monimed.db",
            logger = syncLogger
        ).also { opened ->
            // Wait for PowerSync core initialization (powersync_init + powersync_replace_schema) before triggers.
            opened.getPowerSyncVersion()
            ensureCrudTriggers(opened, schema)
            powerSyncDb = opened
        }
    }

    private fun ensureNetworkCallbackRegisteredLocked() {
        if (networkCallback != null) return
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val hasValidatedInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        sawNetworkLoss = !hasValidatedInternet

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                sawNetworkLoss = true
            }

            override fun onUnavailable() {
                sawNetworkLoss = true
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!validated || !sawNetworkLoss) return
                sawNetworkLoss = false
                syncScope.launch {
                    handleNetworkRestored()
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }.onFailure { error ->
            syncLogger.w(error) { "Failed to register network callback for offline sync recovery" }
        }
    }

    private suspend fun handleNetworkRestored() {
        if (!isConfigured) return
        refreshSessionIfExpiredOrStale()
        val shouldFlushPending = syncMutex.withLock {
            val ps = powerSyncDb
            isSyncConnected && ps != null && runCatching { ps.getNextCrudTransaction() != null }.getOrDefault(false)
        }
        if (shouldFlushPending) {
            try {
                startSync(forceReconnect = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                syncLogger.w(e) { "Failed to wake PowerSync upload queue on connectivity restore" }
            }
        }
    }

    private suspend fun refreshSessionIfExpiredOrStale(): Boolean {
        val status = supabase.auth.sessionStatus.value
        val session = supabase.auth.currentSessionOrNull() ?: return false
        val nowEpochSeconds = System.currentTimeMillis() / 1_000L
        val needsRefresh = needsSessionRefreshForEpoch(
            isRefreshFailure = status is SessionStatus.RefreshFailure,
            expiresAtEpochSeconds = session.expiresAt.epochSeconds,
            nowEpochSeconds = nowEpochSeconds
        )
        if (!needsRefresh) return true
        return try {
            withTimeoutOrNull(SESSION_REFRESH_TIMEOUT_MS) {
                supabase.auth.refreshCurrentSession()
            }
            supabase.auth.currentSessionOrNull() != null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncLogger.w(e) { "Background Supabase session refresh failed" }
            false
        }
    }

    private suspend fun ensureCrudTriggers(ps: PowerSyncDatabase, schema: Schema) {
        ps.writeTransaction { tx ->
            installCrudTriggersLocked(schema) { sql, params -> tx.execute(sql, params) }
        }
    }

    private fun installCrudTriggersLocked(
        schema: Schema,
        executeSql: (sql: String, parameters: List<Any?>?) -> Unit
    ) {
        for (table in schema.rawTables) {
            val tableJson = table.jsonDescription()
            for (op in CRUD_TRIGGER_OPS) {
                val triggerName = "${table.name}_${op.lowercase()}"
                executeSql("DROP TRIGGER IF EXISTS $triggerName", emptyList())
                executeSql(
                    "SELECT powersync_create_raw_table_crud_trigger(?, ?, ?)",
                    listOf(tableJson, triggerName, op)
                )
            }
        }
    }

    /**
     * Stops sync and clears both PowerSync internal tables (`ps_*`) and all local Room raw tables
     * without queueing remote `DELETE` mutations in `ps_crud`.
     */
    private suspend fun clearLocalTablesLocked(ps: PowerSyncDatabase) {
        isSyncConnected = false
        ps.disconnectAndClear()
        ps.writeTransaction { tx ->
            for (table in schema.rawTables) {
                for (op in CRUD_TRIGGER_OPS) {
                    tx.execute("DROP TRIGGER IF EXISTS ${table.name}_${op.lowercase()}")
                }
                tx.execute("DELETE FROM ${table.name}")
            }
            installCrudTriggersLocked(schema) { sql, params -> tx.execute(sql, params) }
        }
    }

    private suspend fun signOutSupabaseLocally() {
        withTimeoutOrNull(REMOTE_LOGOUT_TIMEOUT_MS) {
            try {
                if (supabase.auth.currentUserOrNull()?.isAnonymous == true) {
                    supabase.postgrest.rpc("unlink_patient")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                syncLogger.w(e) { "Failed to unlink anonymous patient before sign-out" }
            }
            try {
                supabase.auth.signOut(SignOutScope.LOCAL)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                syncLogger.w(e) { "Remote Supabase sign-out failed; clearing local session" }
            }
        }
        supabase.auth.clearSession()
    }

    override suspend fun requestPhoneOtp(
        e164Phone: String,
        createUser: Boolean,
        userMetadata: JsonObject?
    ) {
        supabase.auth.signInWith(OTP) {
            phone = e164Phone
            this.createUser = createUser
            if (userMetadata != null) {
                data = userMetadata
            }
        }
    }

    override suspend fun verifyPhoneOtp(e164Phone: String, otpCode: String) {
        supabase.auth.verifyPhoneOtp(
            type = OtpType.Phone.SMS,
            phone = e164Phone,
            token = otpCode
        )
    }

    override suspend fun resendPhoneOtp(e164Phone: String) {
        supabase.auth.resendPhone(
            type = OtpType.Phone.SMS,
            phone = e164Phone
        )
    }

    override suspend fun fetchRemoteProfile(userId: String): UserProfileEntity? =
        supabase.postgrest["user_profiles"]
            .select { filter { eq("id", userId) } }
            .decodeSingleOrNull<RemoteUserProfileDto>()
            ?.let {
                UserProfileEntity(
                    id = it.id,
                    profileType = it.profileType,
                    name = it.name,
                    phone = it.phone,
                    sosPhone = it.sosPhone,
                    caregiverCode = it.caregiverCode,
                    photoUri = it.photoUri,
                    fcmToken = it.fcmToken,
                    fallDetectionEnabled = it.fallDetectionEnabled,
                    createdAt = it.createdAt
                )
            }

    private suspend fun fetchRemotePatient(patientId: String): PatientEntity? =
        supabase.postgrest["patients"]
            .select { filter { eq("id", patientId) } }
            .decodeSingleOrNull<RemotePatientDto>()
            ?.let {
                PatientEntity(
                    id = it.id,
                    caregiverId = it.caregiverId,
                    patientAuthId = it.patientAuthId,
                    patientCode = it.patientCode,
                    name = it.name,
                    age = it.age,
                    address = it.address,
                    phone = it.phone,
                    fallDetectionEnabled = it.fallDetectionEnabled,
                    photoUri = it.photoUri,
                    createdAt = it.createdAt
                )
            }

    override suspend fun hasRemotePatient(caregiverId: String): Boolean =
        supabase.postgrest["patients"]
            .select(Columns.list("id")) {
                filter { eq("caregiver_id", caregiverId) }
                limit(1)
            }
            .decodeList<IdOnlyDto>()
            .isNotEmpty()

    override suspend fun updateRemoteFcmToken(userId: String, token: String) {
        try {
            supabase.postgrest["user_profiles"].update({
                set("fcm_token", token)
            }) {
                filter {
                    eq("id", userId)
                    eq("profile_type", "CAREGIVER")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncLogger.w(e) { "Failed to update caregiver FCM token remotely" }
        }
    }

    override suspend fun clearRemoteFcmToken(userId: String) {
        try {
            supabase.postgrest["user_profiles"].update({
                set("fcm_token", null as String?)
            }) {
                filter { eq("id", userId) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncLogger.w(e) { "Failed to clear caregiver FCM token remotely" }
        }
    }

    /** Signs the dependent patient in anonymously and links the device using the 6-digit code. */
    override suspend fun linkPatientWithCode(code: String): String {
        syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            val existingSession = supabase.auth.currentSessionOrNull()
            // Never reuse a previous caregiver/autonomous user session when linking a dependent device.
            if (existingSession?.user?.isAnonymous != true) {
                if (existingSession != null) {
                    signOutSupabaseLocally()
                }
                clearLocalTablesLocked(ps)
            } else if (roomDb.patientDao().observeAll().first().isNotEmpty()) {
                clearLocalTablesLocked(ps)
            }
        }
        if (supabase.auth.currentSessionOrNull() == null) {
            supabase.auth.signInAnonymously()
        }
        val patientId = supabase.postgrest.rpc(
            function = "link_patient",
            parameters = buildJsonObject { put("p_code", code.trim()) }
        ).decodeAs<String>()
        startSync(forceReconnect = true)
        val ps = syncMutex.withLock { ensureOpenPowerSyncLocked() }
        withTimeoutOrNull(FIRST_SYNC_WAIT_TIMEOUT_MS) {
            ps.waitForFirstSync()
        }
        // Fallback: if initial PowerSync snapshot hasn't written the patient row yet, seed it
        // directly with CRUD triggers temporarily paused so no invalid dependent INSERT enters ps_crud.
        if (roomDb.patientDao().getById(patientId) == null) {
            val remotePatient = try {
                fetchRemotePatient(patientId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                syncLogger.w(e) { "Fallback fetchRemotePatient failed after linking" }
                null
            }
            if (remotePatient != null) {
                seedPatientWithoutCrudLocked(remotePatient)
            }
        }
        return patientId
    }

    override suspend fun verifyCaregiverCode(code: String): Boolean {
        if (!isConfigured || supabase.auth.currentSessionOrNull() == null) {
            throw IllegalStateException("Sessão Supabase indisponível.")
        }
        return try {
            supabase.postgrest.rpc(
                function = "verify_caregiver_code",
                parameters = buildJsonObject { put("p_code", code.trim()) }
            ).decodeAs<Boolean>()
        } catch (e: RestException) {
            if (e.error == "P0429" ||
                e.description?.contains("Demasiadas tentativas", ignoreCase = true) == true
            ) {
                throw CaregiverPinRateLimitedException()
            }
            throw e
        }
    }

    private suspend fun seedPatientWithoutCrudLocked(patient: PatientEntity) {
        syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            val patientsTable = schema.rawTables.first { it.name == "patients" }
            val patientsJson = patientsTable.jsonDescription()
            ps.writeTransaction { tx ->
                for (op in CRUD_TRIGGER_OPS) {
                    tx.execute("DROP TRIGGER IF EXISTS patients_${op.lowercase()}")
                }
                tx.execute(
                    """
                    INSERT OR REPLACE INTO patients (
                        id, caregiver_id, patient_auth_id, patient_code,
                        name, age, address, phone, fall_detection_enabled, photo_uri, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    listOf(
                        patient.id,
                        patient.caregiverId,
                        patient.patientAuthId,
                        patient.patientCode,
                        patient.name,
                        patient.age,
                        patient.address,
                        patient.phone,
                        if (patient.fallDetectionEnabled) 1 else 0,
                        patient.photoUri,
                        patient.createdAt
                    )
                )
                for (op in CRUD_TRIGGER_OPS) {
                    val triggerName = "patients_${op.lowercase()}"
                    tx.execute(
                        "SELECT powersync_create_raw_table_crud_trigger(?, ?, ?)",
                        listOf(patientsJson, triggerName, op)
                    )
                }
            }
        }
    }

    override suspend fun fetchFcmTokenOrNull(): String? {
        if (FirebaseApp.getApps(appContext).isEmpty()) return null
        return withTimeoutOrNull(FCM_TOKEN_TIMEOUT_MS) {
            val registered = suspendCancellableCoroutine<Boolean> { continuation ->
                FirebaseMessaging.getInstance().register()
                    .addOnSuccessListener {
                        if (continuation.isActive) continuation.resume(true)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(false)
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) continuation.resume(false)
                    }
            }
            if (!registered) return@withTimeoutOrNull null
            suspendCancellableCoroutine<String?> { continuation ->
                FirebaseInstallations.getInstance().id
                    .addOnSuccessListener { fid ->
                        if (continuation.isActive) continuation.resume(fid)
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
            }
        }
    }

    override suspend fun dispatchAlertImmediate(alert: AlertEntity): Boolean {
        if (!isConfigured || supabase.auth.currentSessionOrNull() == null) return false
        val wakeLock = appContext.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MoniMed::SosDispatch")
            ?.apply {
                setReferenceCounted(false)
                acquire(ALERT_WAKELOCK_TIMEOUT_MS)
            }
        return try {
            refreshSessionIfExpiredOrStale()
            val acked = withTimeoutOrNull(ALERT_DISPATCH_TIMEOUT_MS) {
                supabase.postgrest[TABLE_ALERTS].upsert(alert.toRemoteDto()) {
                    onConflict = "id"
                    ignoreDuplicates = true
                }
                true
            } ?: false
            if (!acked) {
                syncLogger.w { "Immediate alert cloud dispatch timed out; keeping WorkManager retry" }
            }
            acked
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncLogger.w(e) { "Immediate alert cloud dispatch failed; queued for PowerSync upload" }
            false
        } finally {
            if (wakeLock?.isHeld == true) {
                try {
                    wakeLock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun enqueueBackgroundAlertFlush() {
        SosAlertSyncWorker.enqueue(appContext)
    }

    override suspend fun resolveCurrentCoordinatesOrNull(): GeoCoordinates? =
        getCurrentCoordinatesOrNull(appContext, timeoutMs = SOS_FALLBACK_LOCATION_TIMEOUT_MS)

    override suspend fun hasPendingUploads(): Boolean {
        return syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            try {
                ps.getNextCrudTransaction() != null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                syncLogger.w(e) { "Failed to check pending CRUD uploads" }
                false
            }
        }
    }

    override suspend fun clearLocalDatabase() {
        syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            clearLocalTablesLocked(ps)
        }
    }

    override suspend fun signOut() {
        syncMutex.withLock {
            val ps = ensureOpenPowerSyncLocked()
            // Clear auth state before truncating Room so collectors never see Authenticated + empty DB.
            signOutSupabaseLocally()
            clearLocalTablesLocked(ps)
        }
    }

    private companion object {
        val CRUD_TRIGGER_OPS = listOf("INSERT", "UPDATE", "DELETE")
        const val REMOTE_LOGOUT_TIMEOUT_MS = 1_500L
        const val FIRST_SYNC_WAIT_TIMEOUT_MS = 2_500L
        const val FCM_TOKEN_TIMEOUT_MS = 2_500L
        const val ALERT_DISPATCH_TIMEOUT_MS = 8_000L
        const val SESSION_REFRESH_TIMEOUT_MS = 5_000L
        const val ALERT_WAKELOCK_TIMEOUT_MS = 15_000L
        const val SOS_FALLBACK_LOCATION_TIMEOUT_MS = 1_500L
    }

    override fun close() {
        networkCallback?.let { callback ->
            try {
                appContext.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
            networkCallback = null
        }
        syncScope.cancel()
        sessionManager.close()
        if (isRoomInitialized) {
            roomDb.close()
        }
    }
}

private const val TABLE_ALERTS = "alerts"
private const val SESSION_REFRESH_MARGIN_SECONDS = 60L

internal fun needsSessionRefreshForEpoch(
    isRefreshFailure: Boolean,
    expiresAtEpochSeconds: Long?,
    nowEpochSeconds: Long
): Boolean =
    isRefreshFailure ||
        expiresAtEpochSeconds == null ||
        expiresAtEpochSeconds <= nowEpochSeconds + SESSION_REFRESH_MARGIN_SECONDS

private val FATAL_POSTGRES_CODE_PATTERNS = listOf(
    Regex("^22...$"),
    Regex("^23...$"),
    Regex("^42501$")
)

internal fun isFatalPostgresError(code: String?): Boolean {
    val normalized = code?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    return FATAL_POSTGRES_CODE_PATTERNS.any { it.matches(normalized) }
}

/**
 * Discards a queued CRUD transaction only when Supabase returns an actual [PostgrestRestException]
 * carrying a non-retryable Postgres SQLSTATE. Network/offline errors and stale state never discard.
 */
internal fun shouldDiscardCrudException(throwable: Throwable): Boolean =
    throwable is PostgrestRestException && isFatalPostgresError(throwable.code)

/**
 * Stateless PowerSync [MutationUploader] replacing deprecated `SupabaseConnector`.
 */
@OptIn(ExperimentalPowerSyncAPI::class)
private class MoniMedSupabaseUploader(
    private val supabaseClient: SupabaseClient,
    private val roomDb: MoniMedDatabase,
    private val syncLogger: Logger
) : MutationUploader {

    override suspend fun uploadMutations(onDatabase: PowerSyncDatabase) {
        val transaction = onDatabase.getNextCrudTransaction() ?: return
        var lastEntry: CrudEntry? = null
        try {
            for (entry in transaction.crud) {
                lastEntry = entry
                uploadCrudEntry(entry)
            }
            transaction.complete(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (shouldDiscardCrudException(e)) {
                val pgCode = (e as? PostgrestRestException)?.code
                syncLogger.e(e) { "Fatal Postgres error ($pgCode) uploading $lastEntry; discarding" }
                transaction.complete(null)
                return
            }
            syncLogger.w(e) { "Transient error uploading $lastEntry; keeping in ps_crud for retry" }
            throw e
        }
    }

    private suspend fun uploadCrudEntry(entry: CrudEntry) {
        val table = supabaseClient.from(entry.table)
        when (entry.op) {
            UpdateType.PUT -> {
                val data = buildMap {
                    put("id", JsonPrimitive(entry.id))
                    entry.opData?.jsonValues?.let { putAll(it) }
                }
                table.upsert(data) {
                    if (entry.table == TABLE_ALERTS) {
                        onConflict = "id"
                        ignoreDuplicates = true
                    }
                }
            }

            UpdateType.PATCH -> {
                val patchValues = entry.opData?.jsonValues
                if (patchValues == null || patchValues.isEmpty()) return
                val updated = table.update(patchValues) {
                    select(Columns.list("id"))
                    filter { eq("id", entry.id) }
                }.decodeList<IdOnlyDto>()
                if (updated.isEmpty()) {
                    // PostgREST returns 204/[] when no row matched; recover by upserting full local row.
                    val fullRow = readLocalRowAsJson(entry.table, entry.id)
                    if (fullRow != null) {
                        table.upsert(fullRow) {
                            if (entry.table == TABLE_ALERTS) {
                                onConflict = "id"
                                ignoreDuplicates = true
                            }
                        }
                    }
                }
            }

            UpdateType.DELETE -> {
                table.delete {
                    filter { eq("id", entry.id) }
                }
            }
        }
    }

    private suspend fun readLocalRowAsJson(tableName: String, id: String): JsonObject? = when (tableName) {
        "user_profiles" -> roomDb.userProfileDao().getById(id)?.let { row ->
            encodeDtoWithoutBlankTimestamp(row.toRemoteDto())
        }

        "patients" -> roomDb.patientDao().getById(id)?.let { row ->
            encodeDtoWithoutBlankTimestamp(row.toRemoteDto())
        }

        "medications" -> roomDb.medicationDao().getById(id)?.let { row ->
            buildJsonObject {
                put("id", row.id)
                put("patient_id", row.patientId)
                put("name", row.name)
                put("dosage", row.dosage)
                put("schedules", Json.encodeToString(row.schedules))
                put("current_stock", row.currentStock)
                put("minimum_stock", row.minimumStock)
                put("photo_uri", row.photoUri)
                put("is_active", row.isActive)
            }
        }

        "doses" -> roomDb.doseDao().getById(id)?.let { row ->
            buildJsonObject {
                put("id", row.id)
                put("patient_id", row.patientId)
                put("medication_id", row.medicationId)
                put("dose_date", row.doseDate)
                put("scheduled_time", row.scheduledTime)
                put("taken", row.taken)
                put("taken_at", row.takenAt)
                if (row.createdAt.isNotBlank()) put("created_at", row.createdAt)
            }
        }

        "appointments" -> roomDb.appointmentDao().getById(id)?.let { row ->
            buildJsonObject {
                put("id", row.id)
                put("patient_id", row.patientId)
                put("specialty", row.specialty)
                put("date", row.date)
                put("short_date", row.shortDate)
                put("time", row.time)
                put("location", row.location)
                put("notes", row.notes)
                put("is_upcoming", row.isUpcoming)
            }
        }

        "blood_pressure_records" -> roomDb.bloodPressureDao().getById(id)?.let { row ->
            buildJsonObject {
                put("id", row.id)
                put("patient_id", row.patientId)
                put("recorded_label", row.recordedLabel)
                put("systolic", row.systolic)
                put("diastolic", row.diastolic)
                if (row.recordedAt.isNotBlank()) put("recorded_at", row.recordedAt)
            }
        }

        TABLE_ALERTS -> roomDb.alertDao().getById(id)?.let { row ->
            encodeDtoWithoutBlankTimestamp(row.toRemoteDto())
        }

        else -> null
    }
}

private fun moniMedPowerSyncSchema(): Schema = Schema(
    RawTable(name = "user_profiles", schema = RawTableSchema()),
    RawTable(name = "patients", schema = RawTableSchema()),
    RawTable(name = "medications", schema = RawTableSchema()),
    RawTable(name = "doses", schema = RawTableSchema()),
    RawTable(name = "appointments", schema = RawTableSchema()),
    RawTable(name = "blood_pressure_records", schema = RawTableSchema()),
    RawTable(name = "alerts", schema = RawTableSchema()),
)
