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
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.ConfirmacaoSmsScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.CuidadorLoginScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.CuidadorRegistoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.PinUtenteScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth.SelecaoPerfilScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.comuns.ConsultaFormScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorEditMedicamentoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador.CuidadorVerMedicamentoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.AutonomoConsultasScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.AutonomoTensaoHistoricoScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteHomeScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteMedicamentosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteSosScreen
import pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente.UtenteTensaoScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppRoute {
    // Fluxo inicial e autenticação (Pontos 1, 2, 7, 8, 9)
    SELECAO_PERFIL,
    PIN_UTENTE,
    AUTH_LOGIN,
    AUTH_REGISTO,
    AUTH_CONFIRMACAO_SMS,

    // Fluxo Utente Dependente (Pontos 3 a 6)
    UTENTE_HOME,
    UTENTE_MEDICAMENTOS,
    UTENTE_TENSAO,
    UTENTE_SOS,

    // Fluxo Utente Autónomo (Pontos 10 a 12)
    AUTONOMO_HOME,
    AUTONOMO_MEDICAMENTOS,
    AUTONOMO_VER_MEDICAMENTO,
    AUTONOMO_EDIT_MEDICAMENTO,
    AUTONOMO_TENSAO_HISTORICO,
    AUTONOMO_TENSAO_NOVA,
    AUTONOMO_CONSULTAS,
    AUTONOMO_CONSULTA_FORM,

    // Fluxo Cuidador (Pontos 13 a 18)
    CUIDADOR_MAIN
}

/**
 * Contentor principal da aplicação MoniMed em Jetpack Compose.
 * Implementa os 3 fluxos completos definidos em wireframes.pdf:
 * 1. Utente Dependente (Pontos 1-6)
 * 2. Utente Autónomo (Pontos 1, 7-12)
 * 3. Cuidador Multi-Utente (Pontos 1, 7-9, 13-18)
 */
@Composable
fun MoniMedApp() {
    val context = LocalContext.current
    var currentRoute by remember { mutableStateOf(AppRoute.SELECAO_PERFIL) }
    var isFluxoAutonomo by remember { mutableStateOf(false) }
    var telefonePendenteSms by remember { mutableStateOf("") }
    var previousSosOrigin by remember { mutableStateOf(AppRoute.UTENTE_HOME) }

    // Estado em memória (mock) partilhado entre os 3 fluxos
    var definicoesCuidador by remember { mutableStateOf(MockData.definicoesCuidadorIniciais) }
    var perfilAutonomo by remember { mutableStateOf(MockData.perfilAutonomoInicial) }
    val utentes = remember { mutableStateListOf(*MockData.utentesIniciais.toTypedArray()) }
    val medicamentos = remember { mutableStateListOf(*MockData.medicamentosIniciais.toTypedArray()) }
    val consultas = remember { mutableStateListOf(*MockData.consultasIniciais.toTypedArray()) }
    val registosTensao = remember { mutableStateListOf(*MockData.registosTensaoIniciais.toTypedArray()) }
    val alertas = remember { mutableStateListOf(*MockData.alertasIniciais.toTypedArray()) }

    // Estado auxiliar de sub-ecrãs do Utente Autónomo
    var autonomoMedVerId by remember { mutableStateOf<Long?>(null) }
    var autonomoMedEditar by remember { mutableStateOf<MedicamentoUi?>(null) }
    var autonomoConsultaEditar by remember { mutableStateOf<ConsultaUi?>(null) }

    val utentePrincipalId = utentes.firstOrNull()?.id ?: 1L

    fun copiarCodigoParaClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Código do Cuidador", definicoesCuidador.codigoCuidador)
        clipboard.setPrimaryClip(clip)
    }

    fun partilharTexto(resumo: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Histórico de Tensão Arterial - MoniMed")
            putExtra(Intent.EXTRA_TEXT, resumo)
        }
        context.startActivity(Intent.createChooser(intent, "Partilhar histórico de tensão"))
    }

    fun abrirSos(origem: AppRoute) {
        previousSosOrigin = origem
        currentRoute = AppRoute.UTENTE_SOS
    }

    fun proximasTomasAgrupadas(utenteId: Long): List<MedicamentoUi> {
        val pendentes = medicamentos.filter { it.utenteId == utenteId && !it.tomadoHoje }
        val primeiraHora = pendentes
            .mapNotNull { it.horarios.firstOrNull() }
            .minOrNull() ?: return emptyList()
        return pendentes.filter { it.horarios.contains(primeiraHora) }
    }

    fun guardarMedicamento(
        id: Long?,
        utenteId: Long,
        nome: String,
        dose: String,
        horarios: List<String>,
        stockAtual: Int,
        stockMinimo: Int
    ) {
        if (id == null) {
            val novoId = (medicamentos.maxOfOrNull { it.id } ?: 0L) + 1L
            medicamentos.add(
                MedicamentoUi(
                    id = novoId,
                    utenteId = utenteId,
                    nome = nome,
                    dose = dose,
                    horarios = horarios,
                    stockAtual = stockAtual,
                    stockMinimo = stockMinimo
                )
            )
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
    }

    fun guardarConsulta(
        id: Long?,
        utenteId: Long,
        especialidade: String,
        data: String,
        hora: String,
        local: String
    ) {
        if (id == null) {
            val novoId = (consultas.maxOfOrNull { it.id } ?: 0L) + 1L
            consultas.add(
                ConsultaUi(
                    id = novoId,
                    utenteId = utenteId,
                    especialidade = especialidade,
                    data = data,
                    dataCurta = extrairDataCurta(data),
                    hora = hora,
                    local = local,
                    isProxima = true
                )
            )
        } else {
            val idx = consultas.indexOfFirst { it.id == id }
            if (idx >= 0) {
                consultas[idx] = consultas[idx].copy(
                    especialidade = especialidade,
                    data = data,
                    dataCurta = extrairDataCurta(data),
                    hora = hora,
                    local = local
                )
            }
        }
    }

    fun registarTensao(utenteId: Long, maxima: Int, minima: Int) {
        val novoId = (registosTensao.maxOfOrNull { it.id } ?: 0L) + 1L
        val agora = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT"))
            .format(Date())
        registosTensao.add(
            0,
            RegistoTensaoUi(
                id = novoId,
                utenteId = utenteId,
                dataHora = agora,
                maxima = maxima,
                minima = minima
            )
        )
    }

    when (currentRoute) {
        AppRoute.SELECAO_PERFIL -> {
            SelecaoPerfilScreen(
                onSelecionarUtente = {
                    isFluxoAutonomo = false
                    currentRoute = AppRoute.PIN_UTENTE
                },
                onSelecionarAutonomo = {
                    isFluxoAutonomo = true
                    currentRoute = AppRoute.AUTH_LOGIN
                },
                onSelecionarCuidador = {
                    isFluxoAutonomo = false
                    currentRoute = AppRoute.AUTH_LOGIN
                }
            )
        }

        AppRoute.PIN_UTENTE -> {
            PinUtenteScreen(
                codigoEsperado = definicoesCuidador.codigoCuidador,
                onVoltar = { currentRoute = AppRoute.SELECAO_PERFIL },
                onPinValido = { currentRoute = AppRoute.UTENTE_HOME }
            )
        }

        AppRoute.AUTH_LOGIN -> {
            CuidadorLoginScreen(
                isAutonomo = isFluxoAutonomo,
                onVoltar = { currentRoute = AppRoute.SELECAO_PERFIL },
                onLoginSucesso = {
                    currentRoute = if (isFluxoAutonomo) AppRoute.AUTONOMO_HOME else AppRoute.CUIDADOR_MAIN
                },
                onIrParaRegisto = { currentRoute = AppRoute.AUTH_REGISTO }
            )
        }

        AppRoute.AUTH_REGISTO -> {
            CuidadorRegistoScreen(
                isAutonomo = isFluxoAutonomo,
                onVoltar = { currentRoute = AppRoute.AUTH_LOGIN },
                onAvancarParaConfirmacaoSms = { nome, telefone, telefoneSos ->
                    telefonePendenteSms = telefone
                    if (isFluxoAutonomo) {
                        perfilAutonomo = perfilAutonomo.copy(
                            nome = nome,
                            telefone = telefone,
                            telefoneSos = telefoneSos.ifBlank { perfilAutonomo.telefoneSos }
                        )
                    } else {
                        definicoesCuidador = definicoesCuidador.copy(
                            nomeCuidador = nome,
                            telefoneCuidador = telefone
                        )
                    }
                    currentRoute = AppRoute.AUTH_CONFIRMACAO_SMS
                }
            )
        }

        AppRoute.AUTH_CONFIRMACAO_SMS -> {
            ConfirmacaoSmsScreen(
                telefone = telefonePendenteSms,
                onVoltar = { currentRoute = AppRoute.AUTH_REGISTO },
                onConfirmado = {
                    currentRoute = if (isFluxoAutonomo) AppRoute.AUTONOMO_HOME else AppRoute.CUIDADOR_MAIN
                }
            )
        }

        // ==================== FLUXO UTENTE DEPENDENTE (Pontos 3 a 6) ====================
        AppRoute.UTENTE_HOME -> {
            val nomeUtente = utentes.firstOrNull()?.nome ?: "Utente"
            UtenteHomeScreen(
                nomeUtente = nomeUtente,
                proximasTomas = proximasTomasAgrupadas(utentePrincipalId),
                proximaConsulta = consultas.firstOrNull { it.utenteId == utentePrincipalId && it.isProxima },
                onMarcarTomasComoTomadas = { lista ->
                    lista.forEach { med ->
                        val idx = medicamentos.indexOfFirst { it.id == med.id }
                        if (idx >= 0) {
                            medicamentos[idx] = medicamentos[idx].copy(
                                tomadoHoje = true,
                                stockAtual = (medicamentos[idx].stockAtual - 1).coerceAtLeast(0)
                            )
                        }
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
                medicamentos = medicamentos.filter { it.utenteId == utentePrincipalId },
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
                onAcionarSos = { abrirSos(AppRoute.UTENTE_MEDICAMENTOS) },
                podeGerir = false
            )
        }

        AppRoute.UTENTE_TENSAO -> {
            UtenteTensaoScreen(
                onVoltar = { currentRoute = AppRoute.UTENTE_HOME },
                onGuardarTensao = { maxima, minima ->
                    registarTensao(utentePrincipalId, maxima, minima)
                    currentRoute = AppRoute.UTENTE_HOME
                },
                onAcionarSos = { abrirSos(AppRoute.UTENTE_TENSAO) },
                mostrarSosBar = true
            )
        }

        AppRoute.UTENTE_SOS -> {
            val telefoneDestino = if (isFluxoAutonomo) {
                perfilAutonomo.telefoneSos.ifBlank { "112" }
            } else {
                definicoesCuidador.telefoneCuidador
            }
            UtenteSosScreen(
                telefoneSos = telefoneDestino,
                onCancelarEstouBem = { currentRoute = previousSosOrigin },
                onEnviarAgora = {
                    val novoId = (alertas.maxOfOrNull { it.id } ?: 0L) + 1L
                    val horaAgora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val quem = if (isFluxoAutonomo) perfilAutonomo.nome else (utentes.firstOrNull()?.nome ?: "Utente")
                    alertas.add(
                        0,
                        AlertaUi(
                            id = novoId,
                            utenteId = utentePrincipalId,
                            tipo = TipoAlerta.SOS,
                            titulo = "Alerta SOS acionado!",
                            descricao = "$quem pediu ajuda de emergência.",
                            hora = "Hoje, $horaAgora"
                        )
                    )
                }
            )
        }

        // ==================== FLUXO UTENTE AUTÓNOMO (Pontos 10 a 12) ====================
        AppRoute.AUTONOMO_HOME -> {
            UtenteHomeScreen(
                nomeUtente = perfilAutonomo.nome,
                proximasTomas = proximasTomasAgrupadas(utentePrincipalId),
                proximaConsulta = consultas.firstOrNull { it.utenteId == utentePrincipalId && it.isProxima },
                onMarcarTomasComoTomadas = { lista ->
                    lista.forEach { med ->
                        val idx = medicamentos.indexOfFirst { it.id == med.id }
                        if (idx >= 0) {
                            medicamentos[idx] = medicamentos[idx].copy(
                                tomadoHoje = true,
                                stockAtual = (medicamentos[idx].stockAtual - 1).coerceAtLeast(0)
                            )
                        }
                    }
                },
                onAbrirMedicamentos = { currentRoute = AppRoute.AUTONOMO_MEDICAMENTOS },
                onAbrirTensao = { currentRoute = AppRoute.AUTONOMO_TENSAO_HISTORICO },
                onAcionarSos = { abrirSos(AppRoute.AUTONOMO_HOME) },
                onSairModoUtente = { currentRoute = AppRoute.SELECAO_PERFIL },
                isAutonomo = true,
                onAbrirConsultas = { currentRoute = AppRoute.AUTONOMO_CONSULTAS }
            )
        }

        AppRoute.AUTONOMO_MEDICAMENTOS -> {
            UtenteMedicamentosScreen(
                medicamentos = medicamentos.filter { it.utenteId == utentePrincipalId },
                onVoltar = { currentRoute = AppRoute.AUTONOMO_HOME },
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
                onAcionarSos = { abrirSos(AppRoute.AUTONOMO_MEDICAMENTOS) },
                podeGerir = true,
                onVerMedicamento = { med ->
                    autonomoMedVerId = med.id
                    currentRoute = AppRoute.AUTONOMO_VER_MEDICAMENTO
                },
                onAdicionarMedicamento = {
                    autonomoMedEditar = null
                    currentRoute = AppRoute.AUTONOMO_EDIT_MEDICAMENTO
                }
            )
        }

        AppRoute.AUTONOMO_VER_MEDICAMENTO -> {
            val med = medicamentos.firstOrNull { it.id == autonomoMedVerId }
            if (med == null) {
                currentRoute = AppRoute.AUTONOMO_MEDICAMENTOS
            } else {
                CuidadorVerMedicamentoScreen(
                    medicamento = med,
                    onVoltar = { currentRoute = AppRoute.AUTONOMO_MEDICAMENTOS },
                    onTirarFoto = {},
                    onEditar = {
                        autonomoMedEditar = med
                        currentRoute = AppRoute.AUTONOMO_EDIT_MEDICAMENTO
                    },
                    onApagar = {
                        medicamentos.removeAll { it.id == med.id }
                        currentRoute = AppRoute.AUTONOMO_MEDICAMENTOS
                    }
                )
            }
        }

        AppRoute.AUTONOMO_EDIT_MEDICAMENTO -> {
            CuidadorEditMedicamentoScreen(
                medicamentoExistente = autonomoMedEditar,
                onVoltar = {
                    currentRoute = if (autonomoMedEditar != null) {
                        AppRoute.AUTONOMO_VER_MEDICAMENTO
                    } else {
                        AppRoute.AUTONOMO_MEDICAMENTOS
                    }
                },
                onTirarFoto = {},
                onGuardar = { id, nome, dose, horarios, stockAtual, stockMinimo ->
                    guardarMedicamento(id, utentePrincipalId, nome, dose, horarios, stockAtual, stockMinimo)
                    currentRoute = AppRoute.AUTONOMO_MEDICAMENTOS
                }
            )
        }

        AppRoute.AUTONOMO_TENSAO_HISTORICO -> {
            AutonomoTensaoHistoricoScreen(
                registos = registosTensao.filter { it.utenteId == utentePrincipalId },
                onVoltar = { currentRoute = AppRoute.AUTONOMO_HOME },
                onAdicionarTensao = { currentRoute = AppRoute.AUTONOMO_TENSAO_NOVA },
                onAcionarSos = { abrirSos(AppRoute.AUTONOMO_TENSAO_HISTORICO) }
            )
        }

        AppRoute.AUTONOMO_TENSAO_NOVA -> {
            UtenteTensaoScreen(
                onVoltar = { currentRoute = AppRoute.AUTONOMO_TENSAO_HISTORICO },
                onGuardarTensao = { maxima, minima ->
                    registarTensao(utentePrincipalId, maxima, minima)
                    currentRoute = AppRoute.AUTONOMO_TENSAO_HISTORICO
                },
                onAcionarSos = { abrirSos(AppRoute.AUTONOMO_TENSAO_NOVA) },
                mostrarSosBar = true
            )
        }

        AppRoute.AUTONOMO_CONSULTAS -> {
            AutonomoConsultasScreen(
                consultas = consultas.filter { it.utenteId == utentePrincipalId },
                onVoltar = { currentRoute = AppRoute.AUTONOMO_HOME },
                onAdicionarConsulta = {
                    autonomoConsultaEditar = null
                    currentRoute = AppRoute.AUTONOMO_CONSULTA_FORM
                },
                onEditarConsulta = { consulta ->
                    autonomoConsultaEditar = consulta
                    currentRoute = AppRoute.AUTONOMO_CONSULTA_FORM
                },
                onApagarConsulta = { consulta ->
                    consultas.removeAll { it.id == consulta.id }
                },
                onAcionarSos = { abrirSos(AppRoute.AUTONOMO_CONSULTAS) }
            )
        }

        AppRoute.AUTONOMO_CONSULTA_FORM -> {
            ConsultaFormScreen(
                consultaExistente = autonomoConsultaEditar,
                onVoltar = { currentRoute = AppRoute.AUTONOMO_CONSULTAS },
                onGuardar = { id, especialidade, data, hora, local ->
                    guardarConsulta(id, utentePrincipalId, especialidade, data, hora, local)
                    currentRoute = AppRoute.AUTONOMO_CONSULTAS
                }
            )
        }

        // ==================== FLUXO CUIDADOR MULTI-UTENTE (Pontos 13 a 18) ====================
        AppRoute.CUIDADOR_MAIN -> {
            CuidadorMainScaffold(
                definicoes = definicoesCuidador,
                utentes = utentes,
                medicamentos = medicamentos,
                consultas = consultas,
                registosTensao = registosTensao,
                alertas = alertas,
                onCopiarCodigo = ::copiarCodigoParaClipboard,
                onGuardarUtente = { id, nome, idade, morada, telefone ->
                    if (id == null) {
                        val novoId = (utentes.maxOfOrNull { it.id } ?: 0L) + 1L
                        utentes.add(
                            UtenteUi(
                                id = novoId,
                                nome = nome,
                                idade = idade,
                                morada = morada,
                                telefone = telefone
                            )
                        )
                    } else {
                        val idx = utentes.indexOfFirst { it.id == id }
                        if (idx >= 0) {
                            utentes[idx] = utentes[idx].copy(
                                nome = nome,
                                idade = idade,
                                morada = morada,
                                telefone = telefone
                            )
                        }
                    }
                },
                onApagarUtente = { utente ->
                    utentes.removeAll { it.id == utente.id }
                    medicamentos.removeAll { it.utenteId == utente.id }
                    consultas.removeAll { it.utenteId == utente.id }
                    registosTensao.removeAll { it.utenteId == utente.id }
                    alertas.removeAll { it.utenteId == utente.id }
                },
                onGuardarMedicamento = ::guardarMedicamento,
                onApagarMedicamento = { med -> medicamentos.removeAll { it.id == med.id } },
                onTirarFoto = {},
                onGuardarConsulta = ::guardarConsulta,
                onApagarConsulta = { consulta -> consultas.removeAll { it.id == consulta.id } },
                onAdicionarTensao = ::registarTensao,
                onPartilharTensao = ::partilharTexto,
                onGuardarDefinicoes = { quedas ->
                    definicoesCuidador = definicoesCuidador.copy(detecaoQuedasAtiva = quedas)
                },
                onTerminarSessao = { currentRoute = AppRoute.SELECAO_PERFIL }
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
