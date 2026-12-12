package pt.ubi.di.pdm.monimed.data.sync

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.tink.AeadSerializer
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplate
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.KeyStore
import androidx.core.content.edit

@Serializable
internal data class StoredAuthSession(
    val sessionJson: String? = null
)

internal object StoredAuthSessionSerializer : Serializer<StoredAuthSession> {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    override val defaultValue: StoredAuthSession = StoredAuthSession()

    override suspend fun readFrom(input: InputStream): StoredAuthSession {
        val raw = withContext(Dispatchers.IO) { input.readBytes().decodeToString() }
        if (raw.isBlank()) return defaultValue
        return try {
            json.decodeFromString<StoredAuthSession>(raw)
        } catch (e: SerializationException) {
            throw CorruptionException("Unable to deserialize stored session", e)
        }
    }

    override suspend fun writeTo(t: StoredAuthSession, output: OutputStream) {
        val payload = json.encodeToString(t).encodeToByteArray()
        withContext(Dispatchers.IO) { output.write(payload) }
    }
}

/**
 * Android Keystore-backed Supabase [SessionManager] following Google's recommended standard:
 * Tink AEAD (`AES256_GCM` master key in `AndroidKeyStore`) + Jetpack DataStore [AeadSerializer].
 */
class EncryptedSessionManager(
    context: Context,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SessionManager {

    private val appContext = context.applicationContext
    private val storageScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val dataStore: DataStore<StoredAuthSession> by lazy {
        val aeadSerializer = AeadSerializer(
            aead = createAeadWithRecovery(),
            wrappedSerializer = StoredAuthSessionSerializer,
            associatedData = SESSION_FILE_NAME.encodeToByteArray()
        )
        DataStoreFactory.create(
            serializer = aeadSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { StoredAuthSession() },
            scope = storageScope,
            produceFile = { File(appContext.filesDir, "datastore/$SESSION_FILE_NAME") }
        )
    }

    private fun createAeadWithRecovery(): Aead {
        AeadConfig.register()
        val keysetHandle = try {
            buildKeysetHandle()
        } catch (e: Exception) {
            if (e !is GeneralSecurityException && e !is IOException) throw e
            resetCorruptedKeystore()
            buildKeysetHandle()
        }
        return keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun buildKeysetHandle() = AndroidKeysetManager.Builder()
        .withSharedPref(appContext, KEYSET_NAME, KEYSET_PREFS_NAME)
        .withKeyTemplate(KeyTemplate.createFrom(PredefinedAeadParameters.AES256_GCM))
        .withMasterKeyUri(MASTER_KEY_URI)
        .build()
        .keysetHandle

    private fun resetCorruptedKeystore() {
        appContext.getSharedPreferences(KEYSET_PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) {
				clear()
			}
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(MASTER_KEY_ALIAS)
        } catch (_: Exception) {
        }
        File(appContext.filesDir, "datastore/$SESSION_FILE_NAME").delete()
    }

    override suspend fun saveSession(session: UserSession) {
        val encoded = encodeUserSession(session)
        dataStore.updateData { StoredAuthSession(sessionJson = encoded) }
    }

    override suspend fun loadSession(): UserSession {
        val stored = try {
            dataStore.data.first().sessionJson
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (stored.isNullOrBlank()) throw NoSessionFoundException()
        return try {
            decodeUserSession(stored)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw NoSessionFoundException()
        }
    }

    override suspend fun deleteSession() {
        try {
            dataStore.updateData { StoredAuthSession() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun close() {
        storageScope.cancel()
    }

    internal companion object {
        private const val KEYSET_NAME = "monimed_session_keyset"
        private const val KEYSET_PREFS_NAME = "monimed_session_keyset_prefs"
        private const val MASTER_KEY_ALIAS = "monimed_session_master_key"
        private const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        private const val SESSION_FILE_NAME = "monimed_auth_session.enc"

        // encodeDefaults = true is mandatory so UserSession fields with default values survive restore.
        private val userSessionJson = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        internal fun encodeUserSession(session: UserSession): String =
            userSessionJson.encodeToString(session)

        internal fun decodeUserSession(rawJson: String): UserSession =
            userSessionJson.decodeFromString(rawJson)
    }
}
