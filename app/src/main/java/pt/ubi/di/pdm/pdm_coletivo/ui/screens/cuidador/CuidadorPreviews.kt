package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import pt.ubi.di.pdm.pdm_coletivo.ui.CuidadorMainScaffold
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Catálogo completo de Compose Previews para o Modo Cuidador.
 *
 * Como usar no Android Studio:
 * 1. Abre este ficheiro e seleciona a vista "Split" (ou "Design") no canto superior direito.
 * 2. Vês todos os ecrãs do Modo Cuidador lado a lado, já com a Bottom Navigation Bar nos 5 separadores principais.
 * 3. No preview "0. Fluxo Interativo", clica em "Start Interactive Mode" para navegar
 *    entre os 5 separadores, abrir detalhes/edição de medicamentos, diálogos e TimePicker.
 */

@Preview(
    name = "0. Fluxo Interativo (5 Separadores)",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorFluxoInterativo() {
    MoniMedTheme {
        var definicoes by remember { mutableStateOf(MockData.definicoesIniciais) }
        val medicamentos = remember { mutableStateListOf(*MockData.medicamentosIniciais.toTypedArray()) }
        val consultas = remember { mutableStateListOf(*MockData.consultasIniciais.toTypedArray()) }
        val registosTensao = remember { mutableStateListOf(*MockData.registosTensaoIniciais.toTypedArray()) }
        val alertas = remember { mutableStateListOf(*MockData.alertasIniciais.toTypedArray()) }

        CuidadorMainScaffold(
            definicoes = definicoes,
            medicamentos = medicamentos,
            consultas = consultas,
            registosTensao = registosTensao,
            alertas = alertas,
            onCopiarCodigo = {},
            onGuardarMedicamento = { id, nome, dose, horarios, stockAtual, stockMinimo ->
                if (id == null) {
                    val novoId = (medicamentos.maxOfOrNull { it.id } ?: 0L) + 1L
                    medicamentos.add(
                        MedicamentoUi(
                            id = novoId,
                            nome = nome,
                            dose = dose,
                            horarios = horarios,
                            stockAtual = stockAtual,
                            stockMinimo = stockMinimo
                        )
                    )
                } else {
                    val index = medicamentos.indexOfFirst { it.id == id }
                    if (index >= 0) {
                        medicamentos[index] = medicamentos[index].copy(
                            nome = nome,
                            dose = dose,
                            horarios = horarios,
                            stockAtual = stockAtual,
                            stockMinimo = stockMinimo
                        )
                    }
                }
            },
            onApagarMedicamento = { med -> medicamentos.removeAll { it.id == med.id } },
            onTirarFotoMedicamento = {},
            onAdicionarConsulta = { especialidade, data, hora, local ->
                val novoId = (consultas.maxOfOrNull { it.id } ?: 0L) + 1L
                consultas.add(
                    ConsultaUi(
                        id = novoId,
                        especialidade = especialidade,
                        data = data,
                        dataCurta = data.take(6),
                        hora = hora,
                        local = local
                    )
                )
            },
            onApagarConsulta = { consulta -> consultas.removeAll { it.id == consulta.id } },
            onAdicionarTensao = { maxima, minima, dataHora ->
                val novoId = (registosTensao.maxOfOrNull { it.id } ?: 0L) + 1L
                registosTensao.add(
                    0,
                    RegistoTensaoUi(
                        id = novoId,
                        dataHora = dataHora,
                        maxima = maxima,
                        minima = minima
                    )
                )
            },
            onPartilharTensao = {},
            onGuardarDefinicoes = { nome, tel, quedas ->
                definicoes = definicoes.copy(
                    nomeUtente = nome.ifBlank { definicoes.nomeUtente },
                    telefoneSos = tel.ifBlank { definicoes.telefoneSos },
                    detecaoQuedasAtiva = quedas
                )
            },
            onTerminarSessao = {}
        )
    }
}

@Preview(
    name = "1a. Resumo (Com Alertas - Claro)",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Preview(
    name = "1b. Resumo (Com Alertas - Escuro)",
    showSystemUi = true,
    device = Devices.PIXEL_7,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun PreviewCuidadorResumoComAlertas() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.RESUMO, {}) }
        ) { innerPadding ->
            CuidadorResumoScreen(
                state = CuidadorResumoUiState(
                    nomeUtente = MockData.definicoesIniciais.nomeUtente,
                    codigoUtenteFormatado = MockData.definicoesIniciais.codigoFormatado,
                    tomasConcluidasHoje = 2,
                    totalTomasHoje = 4,
                    proximaToma = MockData.medicamentosIniciais.firstOrNull { !it.tomadoHoje },
                    medicamentosStockBaixo = 1,
                    proximaConsulta = MockData.consultasIniciais.first(),
                    ultimaTensao = MockData.registosTensaoIniciais.first(),
                    ultimasTensoes = MockData.registosTensaoIniciais,
                    alertas = MockData.alertasIniciais
                ),
                onCopiarCodigo = {},
                onNavigateToMedicacao = {},
                onNavigateToConsultas = {},
                onNavigateToTensao = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(
    name = "1c. Resumo (Sem Alertas)",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorResumoSemAlertas() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.RESUMO, {}) }
        ) { innerPadding ->
            CuidadorResumoScreen(
                state = CuidadorResumoUiState(
                    nomeUtente = MockData.definicoesIniciais.nomeUtente,
                    codigoUtenteFormatado = MockData.definicoesIniciais.codigoFormatado,
                    tomasConcluidasHoje = 4,
                    totalTomasHoje = 4,
                    proximaToma = null,
                    medicamentosStockBaixo = 0,
                    proximaConsulta = MockData.consultasIniciais.first(),
                    ultimaTensao = MockData.registosTensaoIniciais.first(),
                    ultimasTensoes = MockData.registosTensaoIniciais,
                    alertas = emptyList()
                ),
                onCopiarCodigo = {},
                onNavigateToMedicacao = {},
                onNavigateToConsultas = {},
                onNavigateToTensao = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(
    name = "2. Medicação",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorMedicamentos() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.MEDICACAO, {}) }
        ) { innerPadding ->
            CuidadorMedicamentosScreen(
                medicamentos = MockData.medicamentosIniciais,
                onVerMedicamento = {},
                onAdicionarMedicamento = {},
                onEditarMedicamento = {},
                onApagarMedicamento = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(
    name = "3a. Ver Medicamento (Detalhe)",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorVerMedicamento() {
    MoniMedTheme {
        CuidadorVerMedicamentoScreen(
            medicamento = MockData.medicamentosIniciais[1],
            onVoltar = {},
            onEditar = {},
            onApagar = {}
        )
    }
}

@Preview(
    name = "3b. Novo Medicamento",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorNovoMedicamento() {
    MoniMedTheme {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = null,
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _, _ -> }
        )
    }
}

@Preview(
    name = "3c. Editar Medicamento",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorEditarMedicamento() {
    MoniMedTheme {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = MockData.medicamentosIniciais.first(),
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _, _ -> }
        )
    }
}

@Preview(
    name = "4. Consultas",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorConsultas() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.CONSULTAS, {}) }
        ) { innerPadding ->
            CuidadorConsultasScreen(
                consultas = MockData.consultasIniciais,
                onAdicionarConsulta = { _, _, _, _ -> },
                onApagarConsulta = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(
    name = "5. Histórico de Tensão",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorTensao() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.TENSAO, {}) }
        ) { innerPadding ->
            CuidadorTensaoScreen(
                registos = MockData.registosTensaoIniciais,
                onAdicionarTensao = { _, _, _ -> },
                onPartilharHistorico = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(
    name = "6. Definições",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorDefinicoes() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.DEFINICOES, {}) }
        ) { innerPadding ->
            CuidadorDefinicoesScreen(
                definicoes = MockData.definicoesIniciais,
                onCopiarCodigo = {},
                onGuardarAlteracoes = { _, _, _ -> },
                onTerminarSessao = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
