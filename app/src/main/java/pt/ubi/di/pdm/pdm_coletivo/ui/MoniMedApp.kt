package pt.ubi.di.pdm.pdm_coletivo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import pt.ubi.di.pdm.pdm_coletivo.ui.model.AlertaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.TipoAlerta
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.CuidadorLoginScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.CuidadorRegistoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.PinUtenteScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.SelecaoPerfilScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteHomeScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteMedicamentosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteSosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteTensaoScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppRoute {
    SELECAO_PERFIL,
    PIN_UTENTE,
    CUIDADOR_LOGIN,
    CUIDADOR_REGISTO,
    CUIDADOR_MAIN,
    UTENTE_HOME,
    UTENTE_MEDICAMENTOS,
    UTENTE_TENSAO,
    UTENTE_SOS
}

/**
 * Contentor principal da aplicação MoniMed em Jetpack Compose.
 * Mantém estado em memória com dados de exemplo (mock) partilhado entre
 * o Modo Utente e o Modo Cuidador, pronto para migração para ViewModels + Room.
 */
@Composable
fun MoniMedApp() {
    val context = LocalContext.current
    var currentRoute by remember { mutableStateOf(AppRoute.SELECAO_PERFIL) }
    var previousUtenteRoute by remember { mutableStateOf(AppRoute.UTENTE_HOME) }

    var definicoes by remember { mutableStateOf(MockData.definicoesIniciais) }
    val medicamentos = remember { mutableStateListOf(*MockData.medicamentosIniciais.toTypedArray()) }
    val consultas = remember { mutableStateListOf(*MockData.consultasIniciais.toTypedArray()) }
    val registosTensao = remember { mutableStateListOf(*MockData.registosTensaoIniciais.toTypedArray()) }
    val alertas = remember { mutableStateListOf(*MockData.alertasIniciais.toTypedArray()) }

    fun copiarCodigoParaClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Código do Utente", definicoes.codigoUtente)
        clipboard.setPrimaryClip(clip)
    }

    fun partilharTexto(resumo: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Histórico de Tensão Arterial - ${definicoes.nomeUtente}")
            putExtra(Intent.EXTRA_TEXT, resumo)
        }
        context.startActivity(Intent.createChooser(intent, "Partilhar histórico de tensão"))
    }

    fun abrirSos(origem: AppRoute) {
        previousUtenteRoute = origem
        currentRoute = AppRoute.UTENTE_SOS
    }

    when (currentRoute) {
        AppRoute.SELECAO_PERFIL -> {
            SelecaoPerfilScreen(
                onSelecionarUtente = { currentRoute = AppRoute.PIN_UTENTE },
                onSelecionarCuidador = { currentRoute = AppRoute.CUIDADOR_LOGIN }
            )
        }

        AppRoute.PIN_UTENTE -> {
            PinUtenteScreen(
                codigoEsperado = definicoes.codigoUtente,
                onVoltar = { currentRoute = AppRoute.SELECAO_PERFIL },
                onPinValido = { currentRoute = AppRoute.UTENTE_HOME }
            )
        }

        AppRoute.CUIDADOR_LOGIN -> {
            CuidadorLoginScreen(
                onVoltar = { currentRoute = AppRoute.SELECAO_PERFIL },
                onLoginSucesso = { currentRoute = AppRoute.CUIDADOR_MAIN },
                onIrParaRegisto = { currentRoute = AppRoute.CUIDADOR_REGISTO }
            )
        }

        AppRoute.CUIDADOR_REGISTO -> {
            CuidadorRegistoScreen(
                onVoltar = { currentRoute = AppRoute.SELECAO_PERFIL },
                onRegistoSucesso = { nomeUtente, telefoneSos ->
                    definicoes = definicoes.copy(
                        nomeUtente = nomeUtente,
                        telefoneSos = telefoneSos.ifBlank { definicoes.telefoneSos }
                    )
                    currentRoute = AppRoute.CUIDADOR_MAIN
                },
                onIrParaLogin = { currentRoute = AppRoute.CUIDADOR_LOGIN }
            )
        }

        AppRoute.CUIDADOR_MAIN -> {
            CuidadorMainScaffold(
                definicoes = definicoes,
                medicamentos = medicamentos,
                consultas = consultas,
                registosTensao = registosTensao,
                alertas = alertas,
                onCopiarCodigo = ::copiarCodigoParaClipboard,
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
                onApagarMedicamento = { med ->
                    medicamentos.removeAll { it.id == med.id }
                },
                onTirarFotoMedicamento = {
                    // Callback preparado para integrar ActivityResultContracts.TakePicture() / CameraX
                },
                onAdicionarConsulta = { especialidade, data, hora, local ->
                    val novoId = (consultas.maxOfOrNull { it.id } ?: 0L) + 1L
                    consultas.add(
                        ConsultaUi(
                            id = novoId,
                            especialidade = especialidade,
                            data = data,
                            dataCurta = extrairDataCurta(data),
                            hora = hora,
                            local = local
                        )
                    )
                },
                onApagarConsulta = { consulta ->
                    consultas.removeAll { it.id == consulta.id }
                },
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
                onPartilharTensao = ::partilharTexto,
                onGuardarDefinicoes = { nome, tel, quedas ->
                    definicoes = definicoes.copy(
                        nomeUtente = nome.ifBlank { definicoes.nomeUtente },
                        telefoneSos = tel.ifBlank { definicoes.telefoneSos },
                        detecaoQuedasAtiva = quedas
                    )
                },
                onTerminarSessao = {
                    currentRoute = AppRoute.SELECAO_PERFIL
                }
            )
        }

        AppRoute.UTENTE_HOME -> {
            UtenteHomeScreen(
                nomeUtente = definicoes.nomeUtente,
                proximaToma = medicamentos.firstOrNull { !it.tomadoHoje },
                proximaConsulta = consultas.firstOrNull(),
                onMarcarTomaComoTomada = { med ->
                    val idx = medicamentos.indexOfFirst { it.id == med.id }
                    if (idx >= 0) {
                        medicamentos[idx] = medicamentos[idx].copy(
                            tomadoHoje = true,
                            stockAtual = (medicamentos[idx].stockAtual - 1).coerceAtLeast(0)
                        )
                    }
                },
                onAbrirMedicamentos = { currentRoute = AppRoute.UTENTE_MEDICAMENTOS },
                onAbrirTensao = { currentRoute = AppRoute.UTENTE_TENSAO },
                onAcionarSos = { abrirSos(AppRoute.UTENTE_HOME) },
                onSairModoUtente = { currentRoute = AppRoute.SELECAO_PERFIL }
            )
        }

        AppRoute.UTENTE_MEDICAMENTOS -> {
            UtenteMedicamentosScreen(
                medicamentos = medicamentos,
                onVoltar = { currentRoute = AppRoute.UTENTE_HOME },
                onToggleTomado = { med ->
                    val idx = medicamentos.indexOfFirst { it.id == med.id }
                    if (idx >= 0) {
                        val novoEstado = !medicamentos[idx].tomadoHoje
                        val novoStock = if (novoEstado) {
                            (medicamentos[idx].stockAtual - 1).coerceAtLeast(0)
                        } else {
                            medicamentos[idx].stockAtual + 1
                        }
                        medicamentos[idx] = medicamentos[idx].copy(
                            tomadoHoje = novoEstado,
                            stockAtual = novoStock
                        )
                    }
                },
                onAcionarSos = { abrirSos(AppRoute.UTENTE_MEDICAMENTOS) }
            )
        }

        AppRoute.UTENTE_TENSAO -> {
            UtenteTensaoScreen(
                onVoltar = { currentRoute = AppRoute.UTENTE_HOME },
                onGuardarTensao = { maxima, minima ->
                    val novoId = (registosTensao.maxOfOrNull { it.id } ?: 0L) + 1L
                    val agora = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT"))
                        .format(Date())
                    registosTensao.add(
                        0,
                        RegistoTensaoUi(
                            id = novoId,
                            dataHora = agora,
                            maxima = maxima,
                            minima = minima
                        )
                    )
                    currentRoute = AppRoute.UTENTE_HOME
                },
                onAcionarSos = { abrirSos(AppRoute.UTENTE_TENSAO) }
            )
        }

        AppRoute.UTENTE_SOS -> {
            UtenteSosScreen(
                telefoneSos = definicoes.telefoneSos,
                onCancelarEstouBem = { currentRoute = previousUtenteRoute },
                onEnviarAgora = {
                    val novoId = (alertas.maxOfOrNull { it.id } ?: 0L) + 1L
                    val horaAgora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    alertas.add(
                        0,
                        AlertaUi(
                            id = novoId,
                            tipo = TipoAlerta.SOS,
                            titulo = "Alerta SOS acionado!",
                            descricao = "${definicoes.nomeUtente} pediu ajuda de emergência.",
                            hora = "Hoje, $horaAgora"
                        )
                    )
                }
            )
        }
    }
}

private fun extrairDataCurta(data: String): String {
    val partes = data.split("/", "-")
    if (partes.size >= 2) {
        val dia = partes[0].padStart(2, '0')
        val mes = when (partes[1].toIntOrNull()) {
            1 -> "Jan"
            2 -> "Fev"
            3 -> "Mar"
            4 -> "Abr"
            5 -> "Mai"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Ago"
            9 -> "Set"
            10 -> "Out"
            11 -> "Nov"
            12 -> "Dez"
            else -> partes[1]
        }
        return "$dia $mes"
    }
    return data.take(6)
}
