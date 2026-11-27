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
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.comuns.ConsultaFormScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Catálogo completo de Compose Previews para o Modo Cuidador (Pontos 13 a 18 de wireframes.pdf).
 */

@Preview(
    name = "0. Fluxo Interativo (5 Separadores)",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun PreviewCuidadorFluxoInterativo() {
    MoniMedTheme {
        var definicoes by remember { mutableStateOf(MockData.definicoesCuidadorIniciais) }
        val utentes = remember { mutableStateListOf(*MockData.utentesIniciais.toTypedArray()) }
        val medicamentos = remember { mutableStateListOf(*MockData.medicamentosIniciais.toTypedArray()) }
        val consultas = remember { mutableStateListOf(*MockData.consultasIniciais.toTypedArray()) }
        val registosTensao = remember { mutableStateListOf(*MockData.registosTensaoIniciais.toTypedArray()) }
        val alertas = remember { mutableStateListOf(*MockData.alertasIniciais.toTypedArray()) }

        CuidadorMainScaffold(
            definicoes = definicoes,
            utentes = utentes,
            medicamentos = medicamentos,
            consultas = consultas,
            registosTensao = registosTensao,
            alertas = alertas,
            onCopiarCodigo = {},
            onGuardarUtente = { id, nome, idade, morada, telefone ->
                if (id == null) {
                    val novoId = (utentes.maxOfOrNull { it.id } ?: 0L) + 1L
                    utentes.add(UtenteUi(novoId, nome, idade, morada, telefone))
                } else {
                    val idx = utentes.indexOfFirst { it.id == id }
                    if (idx >= 0) utentes[idx] = utentes[idx].copy(nome = nome, idade = idade, morada = morada, telefone = telefone)
                }
            },
            onApagarUtente = { u -> utentes.removeAll { it.id == u.id } },
            onGuardarMedicamento = { id, utenteId, nome, dose, horarios, stockAtual, stockMinimo ->
                if (id == null) {
                    val novoId = (medicamentos.maxOfOrNull { it.id } ?: 0L) + 1L
                    medicamentos.add(MedicamentoUi(novoId, utenteId, nome, dose, horarios, stockAtual, stockMinimo))
                } else {
                    val idx = medicamentos.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        medicamentos[idx] = medicamentos[idx].copy(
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
            onTirarFoto = {},
            onGuardarConsulta = { id, utenteId, especialidade, data, hora, local ->
                if (id == null) {
                    val novoId = (consultas.maxOfOrNull { it.id } ?: 0L) + 1L
                    consultas.add(ConsultaUi(novoId, utenteId, especialidade, data, data.take(6), hora, local))
                } else {
                    val idx = consultas.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        consultas[idx] = consultas[idx].copy(especialidade = especialidade, data = data, hora = hora, local = local)
                    }
                }
            },
            onApagarConsulta = { c -> consultas.removeAll { it.id == c.id } },
            onAdicionarTensao = { utenteId, maxima, minima ->
                val novoId = (registosTensao.maxOfOrNull { it.id } ?: 0L) + 1L
                registosTensao.add(0, RegistoTensaoUi(novoId, utenteId, "Hoje, agora", maxima, minima))
            },
            onPartilharTensao = {},
            onGuardarDefinicoes = { quedas -> definicoes = definicoes.copy(detecaoQuedasAtiva = quedas) },
            onTerminarSessao = {}
        )
    }
}

@Preview(name = "1a. Home (Claro)", showSystemUi = true, device = Devices.PIXEL_7)
@Preview(name = "1b. Home (Escuro)", showSystemUi = true, device = Devices.PIXEL_7, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PreviewCuidadorHome() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.HOME, {}) }
        ) { innerPadding ->
            CuidadorResumoScreen(
                state = CuidadorResumoUiState(
                    nomeCuidador = MockData.definicoesCuidadorIniciais.nomeCuidador,
                    totalUtentes = MockData.utentesIniciais.size,
                    codigoCuidadorFormatado = MockData.definicoesCuidadorIniciais.codigoFormatado,
                    tomasConcluidasHoje = 3,
                    totalTomasHoje = 7,
                    proximaToma = MockData.medicamentosIniciais.firstOrNull { !it.tomadoHoje },
                    medicamentosStockBaixo = 2,
                    proximaConsulta = MockData.consultasIniciais.first(),
                    ultimaTensao = MockData.registosTensaoIniciais.first(),
                    ultimasTensoes = MockData.registosTensaoIniciais,
                    alertas = MockData.alertasIniciais
                ),
                onCopiarCodigo = {},
                onAbrirDefinicoes = {},
                onNavigateToUtentes = {},
                onNavigateToMedicacao = {},
                onNavigateToConsultas = {},
                onNavigateToTensao = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(name = "2. Definições (Secundário)", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorDefinicoes() {
    MoniMedTheme {
        CuidadorDefinicoesScreen(
            definicoes = MockData.definicoesCuidadorIniciais,
            onVoltar = {},
            onCopiarCodigo = {},
            onGuardarAlteracoes = {},
            onTerminarSessao = {}
        )
    }
}

@Preview(name = "3a. Utentes", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorUtentes() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.UTENTES, {}) }
        ) { innerPadding ->
            CuidadorUtentesScreen(
                utentes = MockData.utentesIniciais.map { u ->
                    UtenteResumoItem(
                        utente = u,
                        totalMedicamentos = MockData.medicamentosIniciais.count { it.utenteId == u.id },
                        totalAvisos = MockData.alertasIniciais.count { it.utenteId == u.id }
                    )
                },
                onAdicionarUtente = {},
                onVerOuEditarUtente = {},
                onApagarUtente = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(name = "3b. Novo Utente", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorNovoUtente() {
    MoniMedTheme {
        CuidadorEditUtenteScreen(
            utenteExistente = null,
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "4a. Medicação", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorMedicamentos() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.MEDICACAO, {}) }
        ) { innerPadding ->
            CuidadorMedicamentosScreen(
                utentes = MockData.utentesIniciais,
                utenteSelecionado = MockData.utentesIniciais.first(),
                onUtenteSelecionado = {},
                medicamentos = MockData.medicamentosIniciais.filter { it.utenteId == 1L },
                onVerMedicamento = {},
                onAdicionarMedicamento = {},
                onEditarMedicamento = {},
                onApagarMedicamento = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(name = "4b. Ver Medicamento", showSystemUi = true, device = Devices.PIXEL_7)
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

@Preview(name = "4c. Editar Medicamento", showSystemUi = true, device = Devices.PIXEL_7)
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

@Preview(name = "5a. Consultas", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorConsultas() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.CONSULTAS, {}) }
        ) { innerPadding ->
            CuidadorConsultasScreen(
                utentes = MockData.utentesIniciais,
                utenteSelecionado = MockData.utentesIniciais.first(),
                onUtenteSelecionado = {},
                consultas = MockData.consultasIniciais.filter { it.utenteId == 1L },
                onAdicionarConsulta = {},
                onEditarConsulta = {},
                onApagarConsulta = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Preview(name = "5b. Nova Consulta", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorNovaConsulta() {
    MoniMedTheme {
        ConsultaFormScreen(
            consultaExistente = null,
            onVoltar = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "6. Histórico de Tensão", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
fun PreviewCuidadorTensao() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.TENSAO, {}) }
        ) { innerPadding ->
            CuidadorTensaoScreen(
                utentes = MockData.utentesIniciais,
                utenteSelecionado = MockData.utentesIniciais.first(),
                onUtenteSelecionado = {},
                registos = MockData.registosTensaoIniciais.filter { it.utenteId == 1L },
                onAbrirNovaTensao = {},
                onPartilharHistorico = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
