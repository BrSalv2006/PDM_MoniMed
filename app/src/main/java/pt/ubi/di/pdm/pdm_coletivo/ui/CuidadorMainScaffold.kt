package pt.ubi.di.pdm.pdm_coletivo.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.model.AlertaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.DefinicoesCuidadorUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.comuns.ConsultaFormScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorConsultasScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorDefinicoesScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorEditMedicamentoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorEditUtenteScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorMedicamentosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorResumoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorResumoUiState
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorTensaoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorUtentesScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorVerMedicamentoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.UtenteResumoItem
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteTensaoScreen

/**
 * Scaffold principal do Modo Cuidador (Pontos 13 a 18 de wireframes.pdf).
 * - Bottom Bar de 5 separadores: Home | Utentes | Medicação | Consultas | Tensão
 * - Ecrãs secundários (sem Bottom Bar): Definições, Novo/Editar Utente,
 *   Ver/Editar Medicamento, Nova/Editar Consulta e Novo Registo de Tensão.
 */
@Composable
fun CuidadorMainScaffold(
    definicoes: DefinicoesCuidadorUi,
    utentes: List<UtenteUi>,
    medicamentos: List<MedicamentoUi>,
    consultas: List<ConsultaUi>,
    registosTensao: List<RegistoTensaoUi>,
    alertas: List<AlertaUi>,
    onCopiarCodigo: () -> Unit,
    onGuardarUtente: (id: Long?, nome: String, idade: Int, morada: String, telefone: String) -> Unit,
    onApagarUtente: (UtenteUi) -> Unit,
    onGuardarMedicamento: (id: Long?, utenteId: Long, nome: String, dose: String, horarios: List<String>, stockAtual: Int, stockMinimo: Int) -> Unit,
    onApagarMedicamento: (MedicamentoUi) -> Unit,
    onTirarFoto: () -> Unit,
    onGuardarConsulta: (id: Long?, utenteId: Long, especialidade: String, data: String, hora: String, local: String) -> Unit,
    onApagarConsulta: (ConsultaUi) -> Unit,
    onAdicionarTensao: (utenteId: Long, maxima: Int, minima: Int) -> Unit,
    onPartilharTensao: (String) -> Unit,
    onGuardarDefinicoes: (detecaoQuedas: Boolean) -> Unit,
    onTerminarSessao: () -> Unit,
    initialTab: CuidadorTab = CuidadorTab.HOME
) {
    var currentTab by remember { mutableStateOf(initialTab) }
    var utenteSelecionadoId by remember(utentes) {
        mutableStateOf(utentes.firstOrNull()?.id ?: 1L)
    }
    val utenteSelecionado = utentes.firstOrNull { it.id == utenteSelecionadoId } ?: utentes.firstOrNull()
    val utenteAtivoId = utenteSelecionado?.id ?: 1L

    // Estados dos ecrãs secundários (sem Bottom Bar)
    var showDefinicoes by remember { mutableStateOf(false) }
    var isEditingUtente by remember { mutableStateOf(false) }
    var utenteEmEdicao by remember { mutableStateOf<UtenteUi?>(null) }
    var medicamentoEmVisualizacaoId by remember { mutableStateOf<Long?>(null) }
    var isEditingMedicamento by remember { mutableStateOf(false) }
    var medicamentoEmEdicao by remember { mutableStateOf<MedicamentoUi?>(null) }
    var isEditingConsulta by remember { mutableStateOf(false) }
    var consultaEmEdicao by remember { mutableStateOf<ConsultaUi?>(null) }
    var isAddingTensao by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Ecrãs secundários (sem Bottom Bar)
    if (showDefinicoes) {
        CuidadorDefinicoesScreen(
            definicoes = definicoes,
            onVoltar = { showDefinicoes = false },
            onCopiarCodigo = {
                onCopiarCodigo()
                scope.launch {
                    snackbarHostState.showSnackbar("Código copiado: ${definicoes.codigoFormatado}")
                }
            },
            onGuardarAlteracoes = { quedas ->
                onGuardarDefinicoes(quedas)
                showDefinicoes = false
                scope.launch {
                    snackbarHostState.showSnackbar("Definições guardadas.")
                }
            },
            onTerminarSessao = onTerminarSessao
        )
        return
    }

    if (isEditingUtente) {
        CuidadorEditUtenteScreen(
            utenteExistente = utenteEmEdicao,
            onVoltar = {
                isEditingUtente = false
                utenteEmEdicao = null
            },
            onTirarFoto = {
                onTirarFoto()
                scope.launch { snackbarHostState.showSnackbar("Câmara pronta a integrar.") }
            },
            onGuardar = { id, nome, idade, morada, telefone ->
                onGuardarUtente(id, nome, idade, morada, telefone)
                isEditingUtente = false
                utenteEmEdicao = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (id == null) "Utente adicionado." else "Dados do utente atualizados."
                    )
                }
            }
        )
        return
    }

    if (isEditingMedicamento) {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = medicamentoEmEdicao,
            onVoltar = {
                isEditingMedicamento = false
                medicamentoEmEdicao = null
            },
            onTirarFoto = {
                onTirarFoto()
                scope.launch { snackbarHostState.showSnackbar("Câmara pronta a integrar.") }
            },
            onGuardar = { id, nome, dose, horarios, stockAtual, stockMinimo ->
                onGuardarMedicamento(
                    id,
                    medicamentoEmEdicao?.utenteId ?: utenteAtivoId,
                    nome,
                    dose,
                    horarios,
                    stockAtual,
                    stockMinimo
                )
                isEditingMedicamento = false
                medicamentoEmEdicao = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (id == null) "Medicamento adicionado." else "Medicamento atualizado."
                    )
                }
            }
        )
        return
    }

    val medicamentoParaVer = medicamentoEmVisualizacaoId?.let { id ->
        medicamentos.firstOrNull { it.id == id }
    }
    if (medicamentoParaVer != null) {
        CuidadorVerMedicamentoScreen(
            medicamento = medicamentoParaVer,
            onVoltar = { medicamentoEmVisualizacaoId = null },
            onTirarFoto = {
                onTirarFoto()
                scope.launch { snackbarHostState.showSnackbar("Câmara pronta a integrar.") }
            },
            onEditar = {
                medicamentoEmEdicao = medicamentoParaVer
                isEditingMedicamento = true
            },
            onApagar = {
                onApagarMedicamento(medicamentoParaVer)
                medicamentoEmVisualizacaoId = null
                scope.launch {
                    snackbarHostState.showSnackbar("${medicamentoParaVer.nome} removido.")
                }
            }
        )
        return
    }

    if (isEditingConsulta) {
        ConsultaFormScreen(
            consultaExistente = consultaEmEdicao,
            onVoltar = {
                isEditingConsulta = false
                consultaEmEdicao = null
            },
            onGuardar = { id, especialidade, data, hora, local ->
                onGuardarConsulta(
                    id,
                    consultaEmEdicao?.utenteId ?: utenteAtivoId,
                    especialidade,
                    data,
                    hora,
                    local
                )
                isEditingConsulta = false
                consultaEmEdicao = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (id == null) "Consulta de $especialidade adicionada." else "Consulta atualizada."
                    )
                }
            }
        )
        return
    }

    if (isAddingTensao) {
        UtenteTensaoScreen(
            onVoltar = { isAddingTensao = false },
            onGuardarTensao = { maxima, minima ->
                onAdicionarTensao(utenteAtivoId, maxima, minima)
                isAddingTensao = false
                scope.launch {
                    snackbarHostState.showSnackbar("Medição $maxima/$minima mmHg registada.")
                }
            },
            mostrarSosBar = false
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            CuidadorBottomNavigationBar(
                currentTab = currentTab,
                onTabSelected = { currentTab = it }
            )
        }
    ) { innerPadding ->
        val screenModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (currentTab) {
            CuidadorTab.HOME -> {
                val resumoState = CuidadorResumoUiState(
                    nomeCuidador = definicoes.nomeCuidador,
                    totalUtentes = utentes.size,
                    codigoCuidadorFormatado = definicoes.codigoFormatado,
                    tomasConcluidasHoje = medicamentos.count { it.tomadoHoje },
                    totalTomasHoje = medicamentos.size,
                    proximaToma = medicamentos.firstOrNull { !it.tomadoHoje },
                    medicamentosStockBaixo = medicamentos.count { it.isStockBaixo },
                    proximaConsulta = consultas.firstOrNull(),
                    ultimaTensao = registosTensao.firstOrNull(),
                    ultimasTensoes = registosTensao.take(5),
                    alertas = alertas
                )
                CuidadorResumoScreen(
                    state = resumoState,
                    onCopiarCodigo = {
                        onCopiarCodigo()
                        scope.launch {
                            snackbarHostState.showSnackbar("Código copiado: ${definicoes.codigoFormatado}")
                        }
                    },
                    onAbrirDefinicoes = { showDefinicoes = true },
                    onNavigateToUtentes = { currentTab = CuidadorTab.UTENTES },
                    onNavigateToMedicacao = { currentTab = CuidadorTab.MEDICACAO },
                    onNavigateToConsultas = { currentTab = CuidadorTab.CONSULTAS },
                    onNavigateToTensao = { currentTab = CuidadorTab.TENSAO },
                    modifier = screenModifier
                )
            }

            CuidadorTab.UTENTES -> {
                val utentesResumo = utentes.map { u ->
                    UtenteResumoItem(
                        utente = u,
                        totalMedicamentos = medicamentos.count { it.utenteId == u.id },
                        totalAvisos = alertas.count { it.utenteId == u.id }
                    )
                }
                CuidadorUtentesScreen(
                    utentes = utentesResumo,
                    onAdicionarUtente = {
                        utenteEmEdicao = null
                        isEditingUtente = true
                    },
                    onVerOuEditarUtente = { utente ->
                        utenteEmEdicao = utente
                        isEditingUtente = true
                    },
                    onApagarUtente = { utente ->
                        onApagarUtente(utente)
                        scope.launch {
                            snackbarHostState.showSnackbar("${utente.nome} removido.")
                        }
                    },
                    modifier = screenModifier
                )
            }

            CuidadorTab.MEDICACAO -> {
                val medsDoUtente = medicamentos.filter { it.utenteId == utenteAtivoId }
                CuidadorMedicamentosScreen(
                    utentes = utentes,
                    utenteSelecionado = utenteSelecionado,
                    onUtenteSelecionado = { utenteSelecionadoId = it.id },
                    medicamentos = medsDoUtente,
                    onVerMedicamento = { med -> medicamentoEmVisualizacaoId = med.id },
                    onAdicionarMedicamento = {
                        medicamentoEmEdicao = null
                        isEditingMedicamento = true
                    },
                    onEditarMedicamento = { med ->
                        medicamentoEmEdicao = med
                        isEditingMedicamento = true
                    },
                    onApagarMedicamento = { med ->
                        onApagarMedicamento(med)
                        scope.launch {
                            snackbarHostState.showSnackbar("${med.nome} removido.")
                        }
                    },
                    modifier = screenModifier
                )
            }

            CuidadorTab.CONSULTAS -> {
                val consultasDoUtente = consultas.filter { it.utenteId == utenteAtivoId }
                CuidadorConsultasScreen(
                    utentes = utentes,
                    utenteSelecionado = utenteSelecionado,
                    onUtenteSelecionado = { utenteSelecionadoId = it.id },
                    consultas = consultasDoUtente,
                    onAdicionarConsulta = {
                        consultaEmEdicao = null
                        isEditingConsulta = true
                    },
                    onEditarConsulta = { consulta ->
                        consultaEmEdicao = consulta
                        isEditingConsulta = true
                    },
                    onApagarConsulta = { consulta ->
                        onApagarConsulta(consulta)
                        scope.launch {
                            snackbarHostState.showSnackbar("Consulta removida.")
                        }
                    },
                    modifier = screenModifier
                )
            }

            CuidadorTab.TENSAO -> {
                val tensoesDoUtente = registosTensao.filter { it.utenteId == utenteAtivoId }
                CuidadorTensaoScreen(
                    utentes = utentes,
                    utenteSelecionado = utenteSelecionado,
                    onUtenteSelecionado = { utenteSelecionadoId = it.id },
                    registos = tensoesDoUtente,
                    onAbrirNovaTensao = { isAddingTensao = true },
                    onPartilharHistorico = onPartilharTensao,
                    modifier = screenModifier
                )
            }
        }
    }
}
