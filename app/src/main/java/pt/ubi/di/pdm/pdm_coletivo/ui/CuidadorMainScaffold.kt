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
import pt.ubi.di.pdm.pdm_coletivo.ui.model.DefinicoesUtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorConsultasScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorDefinicoesScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorEditMedicamentoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorMedicamentosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorResumoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorResumoUiState
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorTensaoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorVerMedicamentoScreen

/**
 * Scaffold principal do Modo Cuidador com Bottom Navigation Bar de 5 separadores.
 * Os ecrãs secundários (Ver Medicamento e Adicionar/Editar Medicamento) ocultam
 * a Bottom Bar e apresentam TopAppBar com botão Voltar.
 */
@Composable
fun CuidadorMainScaffold(
    definicoes: DefinicoesUtenteUi,
    medicamentos: List<MedicamentoUi>,
    consultas: List<ConsultaUi>,
    registosTensao: List<RegistoTensaoUi>,
    alertas: List<AlertaUi>,
    onCopiarCodigo: () -> Unit,
    onGuardarMedicamento: (id: Long?, nome: String, dose: String, horarios: List<String>, stockAtual: Int, stockMinimo: Int) -> Unit,
    onApagarMedicamento: (MedicamentoUi) -> Unit,
    onTirarFotoMedicamento: () -> Unit,
    onAdicionarConsulta: (especialidade: String, data: String, hora: String, local: String) -> Unit,
    onApagarConsulta: (ConsultaUi) -> Unit,
    onAdicionarTensao: (maxima: Int, minima: Int, dataHora: String) -> Unit,
    onPartilharTensao: (String) -> Unit,
    onGuardarDefinicoes: (nomeUtente: String, telefoneSos: String, detecaoQuedas: Boolean) -> Unit,
    onTerminarSessao: () -> Unit,
    initialTab: CuidadorTab = CuidadorTab.RESUMO
) {
    var currentTab by remember { mutableStateOf(initialTab) }
    var medicamentoEmVisualizacaoId by remember { mutableStateOf<Long?>(null) }
    var isEditingMedicamento by remember { mutableStateOf(false) }
    var medicamentoEmEdicao by remember { mutableStateOf<MedicamentoUi?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    if (isEditingMedicamento) {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = medicamentoEmEdicao,
            onVoltar = {
                isEditingMedicamento = false
                medicamentoEmEdicao = null
            },
            onTirarFoto = {
                onTirarFotoMedicamento()
                scope.launch {
                    snackbarHostState.showSnackbar("Câmara pronta a integrar.")
                }
            },
            onGuardar = { id, nome, dose, horarios, stockAtual, stockMinimo ->
                onGuardarMedicamento(id, nome, dose, horarios, stockAtual, stockMinimo)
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
            CuidadorTab.RESUMO -> {
                val resumoState = CuidadorResumoUiState(
                    nomeUtente = definicoes.nomeUtente,
                    codigoUtenteFormatado = definicoes.codigoFormatado,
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
                    onNavigateToMedicacao = { currentTab = CuidadorTab.MEDICACAO },
                    onNavigateToConsultas = { currentTab = CuidadorTab.CONSULTAS },
                    onNavigateToTensao = { currentTab = CuidadorTab.TENSAO },
                    modifier = screenModifier
                )
            }

            CuidadorTab.MEDICACAO -> {
                CuidadorMedicamentosScreen(
                    medicamentos = medicamentos,
                    onVerMedicamento = { med ->
                        medicamentoEmVisualizacaoId = med.id
                    },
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
                CuidadorConsultasScreen(
                    consultas = consultas,
                    onAdicionarConsulta = { especialidade, data, hora, local ->
                        onAdicionarConsulta(especialidade, data, hora, local)
                        scope.launch {
                            snackbarHostState.showSnackbar("Consulta de $especialidade adicionada.")
                        }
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
                CuidadorTensaoScreen(
                    registos = registosTensao,
                    onAdicionarTensao = { maxima, minima, dataHora ->
                        onAdicionarTensao(maxima, minima, dataHora)
                        scope.launch {
                            snackbarHostState.showSnackbar("Medição $maxima/$minima mmHg registada.")
                        }
                    },
                    onPartilharHistorico = onPartilharTensao,
                    modifier = screenModifier
                )
            }

            CuidadorTab.DEFINICOES -> {
                CuidadorDefinicoesScreen(
                    definicoes = definicoes,
                    onCopiarCodigo = {
                        onCopiarCodigo()
                        scope.launch {
                            snackbarHostState.showSnackbar("Código copiado: ${definicoes.codigoFormatado}")
                        }
                    },
                    onGuardarAlteracoes = { nome, tel, quedas ->
                        onGuardarDefinicoes(nome, tel, quedas)
                        scope.launch {
                            snackbarHostState.showSnackbar("Alterações guardadas com sucesso.")
                        }
                    },
                    onTerminarSessao = onTerminarSessao,
                    modifier = screenModifier
                )
            }
        }
    }
}
