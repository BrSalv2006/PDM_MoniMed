package pt.ubi.di.pdm.monimed.data.sync

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import co.touchlab.kermit.Logger
import com.powersync.ExperimentalPowerSyncAPI
import com.powersync.PowerSyncDatabase
import com.powersync.connector.supabase.SupabaseConnector
import com.powersync.db.schema.RawTable
import com.powersync.db.schema.RawTableSchema
import com.powersync.db.schema.Schema
import com.powersync.integrations.room.RoomConnectionPool
import com.powersync.integrations.room.loadPowerSyncExtension
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import pt.ubi.di.pdm.monimed.BuildConfig
import pt.ubi.di.pdm.monimed.data.local.MoniMedDatabase

/**
 * Gere a ligação única Supabase + PowerSync + Room 3.
 * Configurar SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY e POWERSYNC_URL em app/build.gradle.kts.
 */
@OptIn(ExperimentalPowerSyncAPI::class)
class MoniMedSyncManager(context: Context) {

    private val appContext = context.applicationContext
    private val schema = moniMedPowerSyncSchema()
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank() &&
            BuildConfig.POWERSYNC_URL.isNotBlank()

    val supabase: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth)
            install(Postgrest)
        }
    }

    val roomDb: MoniMedDatabase by lazy {
        val dbPath = appContext.getDatabasePath("monimed.db").absolutePath
        val driver = BundledSQLiteDriver().apply { loadPowerSyncExtension() }
        Room.databaseBuilder<MoniMedDatabase>(
            context = appContext,
            name = dbPath
        )
            .setDriver(driver)
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }

    private var powerSyncDb: PowerSyncDatabase? = null

    suspend fun iniciarSincronizacao() {
        check(isConfigured) {
            "Define SUPABASE_URL, SUPABASE_ANON_KEY e POWERSYNC_URL em app/build.gradle.kts"
        }

        val ps = powerSyncDb ?: PowerSyncDatabase.opened(
            pool = RoomConnectionPool(db = roomDb, schema = schema),
            scope = syncScope,
            schema = schema,
            identifier = "monimed.db",
            logger = Logger.withTag("MoniMedSync")
        ).also { powerSyncDb = it }

        val connector = SupabaseConnector(
            supabaseClient = supabase,
            powerSyncEndpoint = BuildConfig.POWERSYNC_URL
        )
        ps.connect(connector)
    }

    suspend fun loginCuidador(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        iniciarSincronizacao()
    }

    suspend fun registarCuidador(email: String, password: String) {
        supabase.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        iniciarSincronizacao()
    }

    /** Autentica o dispositivo do Utente anonimamente e associa-o ao código de 6 dígitos. */
    suspend fun entrarUtenteComCodigo(codigo: String): String {
        if (supabase.auth.currentSessionOrNull() == null) {
            supabase.auth.signInAnonymously()
        }
        val utenteId = supabase.postgrest.rpc(
            function = "vincular_utente",
            parameters = buildJsonObject { put("p_codigo", codigo.trim()) }
        ).decodeAs<String>()
        iniciarSincronizacao()
        return utenteId
    }

    suspend fun terminarSessao() {
        powerSyncDb?.disconnectAndClear()
        supabase.auth.signOut()
    }
}

private fun moniMedPowerSyncSchema(): Schema = Schema(
    RawTable(name = "perfis_utilizador", schema = RawTableSchema()),
    RawTable(name = "utentes", schema = RawTableSchema()),
    RawTable(name = "medicamentos", schema = RawTableSchema()),
    RawTable(name = "consultas", schema = RawTableSchema()),
    RawTable(name = "registos_tensao", schema = RawTableSchema()),
    RawTable(name = "alertas", schema = RawTableSchema()),
)
