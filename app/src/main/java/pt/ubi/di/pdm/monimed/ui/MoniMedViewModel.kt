package pt.ubi.di.pdm.monimed.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.monimed.data.local.AlertaEntity
import pt.ubi.di.pdm.monimed.data.local.ConsultaEntity
import pt.ubi.di.pdm.monimed.data.local.MedicamentoEntity
import pt.ubi.di.pdm.monimed.data.local.RegistoTensaoEntity
import pt.ubi.di.pdm.monimed.data.local.UtenteEntity
import pt.ubi.di.pdm.monimed.data.sync.MoniMedSyncManager
import pt.ubi.di.pdm.monimed.ui.model.AlertaUi
import pt.ubi.di.pdm.monimed.ui.model.ConsultaUi
import pt.ubi.di.pdm.monimed.ui.model.MedicamentoUi
import pt.ubi.di.pdm.monimed.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.monimed.ui.model.TipoAlerta
import pt.ubi.di.pdm.monimed.ui.model.UtenteUi
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MoniMedViewModel(application: Application) : AndroidViewModel(application) {

    val syncManager = MoniMedSyncManager(application)
    private val db = syncManager.roomDb
    private val uuidByLongId = ConcurrentHashMap<Long, String>()

    val utentes: StateFlow<List<UtenteUi>> = db.utenteDao().observarTodos()
        .map { list -> list.map { it.toUi().also { ui -> uuidByLongId[ui.id] = it.id } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val medicamentos: StateFlow<List<MedicamentoUi>> = db.medicamentoDao().observarTodos()
        .map { list -> list.map { it.toUi().also { ui -> uuidByLongId[ui.id] = it.id } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val consultas: StateFlow<List<ConsultaUi>> = db.consultaDao().observarTodas()
        .map { list -> list.map { it.toUi().also { ui -> uuidByLongId[ui.id] = it.id } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val registosTensao: StateFlow<List<RegistoTensaoUi>> = db.registoTensaoDao().observarTodos()
        .map { list -> list.map { it.toUi().also { ui -> uuidByLongId[ui.id] = it.id } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val alertas: StateFlow<List<AlertaUi>> = db.alertaDao().observarTodos()
        .map { list -> list.map { it.toUi().also { ui -> uuidByLongId[ui.id] = it.id } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun guardarMedicamento(
        id: Long?,
        utenteId: Long,
        nome: String,
        dose: String,
        horarios: List<String>,
        stockAtual: Int,
        stockMinimo: Int
    ) {
        viewModelScope.launch {
            val uuid = id?.let { uuidByLongId[it] } ?: UUID.randomUUID().toString()
            val utenteUuid = uuidByLongId[utenteId] ?: return@launch
            db.medicamentoDao().guardar(
                MedicamentoEntity(
                    id = uuid,
                    utenteId = utenteUuid,
                    nome = nome,
                    dose = dose,
                    horarios = horarios,
                    stockAtual = stockAtual,
                    stockMinimo = stockMinimo
                )
            )
        }
    }

    fun apagarMedicamento(id: Long) {
        val uuid = uuidByLongId[id] ?: return
        viewModelScope.launch { db.medicamentoDao().apagar(uuid) }
    }

    fun guardarConsulta(
        id: Long?,
        utenteId: Long,
        especialidade: String,
        data: String,
        dataCurta: String,
        hora: String,
        local: String
    ) {
        viewModelScope.launch {
            val uuid = id?.let { uuidByLongId[it] } ?: UUID.randomUUID().toString()
            val utenteUuid = uuidByLongId[utenteId] ?: return@launch
            db.consultaDao().guardar(
                ConsultaEntity(
                    id = uuid,
                    utenteId = utenteUuid,
                    especialidade = especialidade,
                    data = data,
                    dataCurta = dataCurta,
                    hora = hora,
                    local = local
                )
            )
        }
    }

    fun registarTensao(utenteId: Long, dataHora: String, maxima: Int, minima: Int, isoTimestamp: String) {
        viewModelScope.launch {
            val utenteUuid = uuidByLongId[utenteId] ?: return@launch
            db.registoTensaoDao().guardar(
                RegistoTensaoEntity(
                    id = UUID.randomUUID().toString(),
                    utenteId = utenteUuid,
                    dataHora = dataHora,
                    maxima = maxima,
                    minima = minima,
                    registadoEm = isoTimestamp
                )
            )
        }
    }
}

internal fun String.stableLongId(): Long =
    runCatching { UUID.fromString(this).mostSignificantBits and Long.MAX_VALUE }
        .getOrElse { hashCode().toLong() and Long.MAX_VALUE }

internal fun UtenteEntity.toUi(): UtenteUi = UtenteUi(
    id = id.stableLongId(),
    nome = nome,
    idade = idade,
    morada = morada,
    telefone = telefone,
    fotoUri = fotoUri
)

internal fun MedicamentoEntity.toUi(): MedicamentoUi = MedicamentoUi(
    id = id.stableLongId(),
    utenteId = utenteId.stableLongId(),
    nome = nome,
    dose = dose,
    horarios = horarios,
    stockAtual = stockAtual,
    stockMinimo = stockMinimo,
    fotoUri = fotoUri,
    tomadoHoje = tomadoHoje
)

internal fun ConsultaEntity.toUi(): ConsultaUi = ConsultaUi(
    id = id.stableLongId(),
    utenteId = utenteId.stableLongId(),
    especialidade = especialidade,
    data = data,
    dataCurta = dataCurta,
    hora = hora,
    local = local,
    isProxima = isProxima
)

internal fun RegistoTensaoEntity.toUi(): RegistoTensaoUi = RegistoTensaoUi(
    id = id.stableLongId(),
    utenteId = utenteId.stableLongId(),
    dataHora = dataHora,
    maxima = maxima,
    minima = minima
)

internal fun AlertaEntity.toUi(): AlertaUi = AlertaUi(
    id = id.stableLongId(),
    utenteId = utenteId.stableLongId(),
    tipo = TipoAlerta.entries.firstOrNull { it.name == tipo } ?: TipoAlerta.SOS,
    titulo = titulo,
    descricao = descricao,
    hora = hora
)
