package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.model.AlertaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.EstadoTensao
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.TipoAlerta
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRed
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusLow
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusLowBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusLowDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusLowDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccess
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarning
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkText

data class CuidadorResumoUiState(
    val nomeCuidador: String,
    val totalUtentes: Int,
    val codigoCuidadorFormatado: String,
    val tomasConcluidasHoje: Int,
    val totalTomasHoje: Int,
    val proximaToma: MedicamentoUi?,
    val medicamentosStockBaixo: Int,
    val proximaConsulta: ConsultaUi?,
    val ultimaTensao: RegistoTensaoUi?,
    val ultimasTensoes: List<RegistoTensaoUi> = emptyList(),
    val alertas: List<AlertaUi>
)

/**
 * Ponto 13 de wireframes.pdf — Página Principal do Cuidador:
 * Cabeçalho com MoniMed, avatar e nome do cuidador, "Acompanhamento de X pessoas",
 * PIN copiável e botão de Definições (⚙️), seguido dos cartões de resumo clínico.
 */
@Composable
fun CuidadorResumoScreen(
    state: CuidadorResumoUiState,
    onCopiarCodigo: () -> Unit,
    onAbrirDefinicoes: () -> Unit,
    onNavigateToUtentes: () -> Unit,
    onNavigateToMedicacao: () -> Unit,
    onNavigateToConsultas: () -> Unit,
    onNavigateToTensao: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Cabeçalho clínico do cuidador com Definições no topo direito e PIN copiável
        item {
            CuidadorHeroHeader(
                nomeCuidador = state.nomeCuidador,
                totalUtentes = state.totalUtentes,
                codigoFormatado = state.codigoCuidadorFormatado,
                onCopiarCodigo = onCopiarCodigo,
                onAbrirDefinicoes = onAbrirDefinicoes,
                onClickUtentes = onNavigateToUtentes
            )
        }

        // 2. Cartão principal: Plano de Medicação com Anel de Progresso
        item {
            AdesaoMedicacaoCard(
                concluidas = state.tomasConcluidasHoje,
                total = state.totalTomasHoje,
                proximaToma = state.proximaToma,
                medicamentosStockBaixo = state.medicamentosStockBaixo,
                onClick = onNavigateToMedicacao,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // 3. Secção Alertas
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Alertas",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.alertas.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "${state.alertas.size} pendente(s)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (state.alertas.isEmpty()) {
            item {
                EmptyAlertasCard(modifier = Modifier.padding(horizontal = 20.dp))
            }
        } else {
            items(state.alertas, key = { it.id }) { alerta ->
                AlertaActionCard(
                    alerta = alerta,
                    onClick = {
                        if (alerta.tipo == TipoAlerta.STOCK_BAIXO || alerta.tipo == TipoAlerta.TOMA_ATRASO) {
                            onNavigateToMedicacao()
                        }
                    },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // 4. Secção Tensão Arterial e Agenda
        item {
            Text(
                text = "Tensão Arterial e Agenda",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item {
            TensaoMonitorCard(
                ultimaTensao = state.ultimaTensao,
                ultimasTensoes = state.ultimasTensoes,
                onClick = onNavigateToTensao,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item {
            ProximaConsultaTicketCard(
                consulta = state.proximaConsulta,
                onClick = onNavigateToConsultas,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun CuidadorHeroHeader(
    nomeCuidador: String,
    totalUtentes: Int,
    codigoFormatado: String,
    onCopiarCodigo: () -> Unit,
    onAbrirDefinicoes: () -> Unit,
    onClickUtentes: () -> Unit
) {
    val iniciais = nomeCuidador
        .split(" ")
        .filter { it.isNotBlank() && !it.endsWith(".") }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "CU" }

    val acompanhamentoTexto = if (totalUtentes == 1) {
        "Acompanhamento de 1 pessoa"
    } else {
        "Acompanhamento de $totalUtentes pessoas"
    }

    Surface(
        shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 12.dp, end = 12.dp, bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MoniMed",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )

                IconButton(onClick = onAbrirDefinicoes) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Definições",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = iniciais,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nomeCuidador,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        onClick = onClickUtentes,
                        color = Color.Transparent
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF81E6A6), CircleShape)
                            )
                            Text(
                                text = acompanhamentoTexto,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        onClick = onCopiarCodigo,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "PIN $codigoFormatado",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copiar PIN do cuidador",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdesaoMedicacaoCard(
    concluidas: Int,
    total: Int,
    proximaToma: MedicamentoUi?,
    medicamentosStockBaixo: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progresso = if (total > 0) (concluidas.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 1f
    val percentagem = (progresso * 100).toInt()
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.primaryContainer
    val isDark = isSystemInDarkTheme()

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(82.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 9.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progresso,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$percentagem%",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$concluidas/$total",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plano de medicação",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (proximaToma != null) {
                            "Próxima: ${proximaToma.nome} às ${proximaToma.horarios.firstOrNull() ?: "—"}"
                        } else {
                            "Todas as tomas de hoje concluídas"
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (medicamentosStockBaixo > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDark) StatusWarningDarkBg else StatusWarningBg
                            ) {
                                Text(
                                    text = "$medicamentosStockBaixo por repor",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) StatusWarningDarkText else StatusWarning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Gerir medicação",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TensaoMonitorCard(
    ultimaTensao: RegistoTensaoUi?,
    ultimasTensoes: List<RegistoTensaoUi>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val estado = ultimaTensao?.estado ?: EstadoTensao.NORMAL
    val (badgeBg, badgeFg) = when (estado) {
        EstadoTensao.BAIXA -> Pair(
            if (isDark) StatusLowDarkBg else StatusLowBg,
            if (isDark) StatusLowDarkText else StatusLow
        )
        EstadoTensao.NORMAL -> Pair(
            if (isDark) StatusSuccessDarkBg else StatusSuccessBg,
            if (isDark) StatusSuccessDarkText else StatusSuccess
        )
        EstadoTensao.ELEVADA -> Pair(
            if (isDark) StatusWarningDarkBg else StatusWarningBg,
            if (isDark) StatusWarningDarkText else StatusWarning
        )
        EstadoTensao.ALTA -> Pair(
            if (isDark) SosRedDarkBg else SosRedBg,
            if (isDark) SosRedDarkText else SosRed
        )
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Tensão Arterial",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ultimaTensao?.dataHora ?: "Sem medições",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (ultimaTensao != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = estado.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = ultimaTensao?.let { "${it.maxima} / ${it.minima}" } ?: "—",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "mmHg",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }

                if (ultimasTensoes.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(34.dp)
                    ) {
                        ultimasTensoes.take(5).reversed().forEach { reg ->
                            val frac = ((reg.maxima - 70).coerceIn(12, 90) / 90f)
                            val barColor = when (reg.estado) {
                                EstadoTensao.BAIXA -> if (isDark) StatusLowDarkText else StatusLow
                                EstadoTensao.NORMAL -> MaterialTheme.colorScheme.primary
                                EstadoTensao.ELEVADA -> if (isDark) StatusWarningDarkText else StatusWarning
                                EstadoTensao.ALTA -> if (isDark) SosRedDarkText else SosRed
                            }
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height((34f * frac).dp.coerceAtLeast(8.dp))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProximaConsultaTicketCard(
    consulta: ConsultaUi?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Próxima Consulta",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (consulta != null) {
                        Text(
                            text = "${consulta.especialidade} · ${consulta.dataCurta}, ${consulta.hora}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = consulta.local,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "Sem consultas agendadas",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Ver consultas",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AlertaActionCard(
    alerta: AlertaUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val (bgColor, iconColor, icon) = when (alerta.tipo) {
        TipoAlerta.SOS -> Triple(
            if (isDark) SosRedDarkBg else SosRedBg,
            if (isDark) SosRedDarkText else SosRed,
            Icons.Default.NotificationsActive
        )
        TipoAlerta.STOCK_BAIXO -> Triple(
            if (isDark) StatusWarningDarkBg else StatusWarningBg,
            if (isDark) StatusWarningDarkText else StatusWarning,
            Icons.Default.Warning
        )
        TipoAlerta.TOMA_ATRASO -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Default.Schedule
        )
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = alerta.titulo,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = alerta.titulo,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = iconColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = alerta.hora,
                        fontSize = 11.sp,
                        color = iconColor.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = alerta.descricao,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun EmptyAlertasCard(modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val bgColor: Color = if (isDark) StatusSuccessDarkBg else StatusSuccessBg
    val fgColor: Color = if (isDark) StatusSuccessDarkText else StatusSuccess

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "Sem alertas pendentes. Tudo em ordem.",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = fgColor
            )
        }
    }
}

@Preview(name = "Cuidador - Home", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorResumoScreenPreview() {
    MoniMedTheme {
        Scaffold(
            bottomBar = {
                CuidadorBottomNavigationBar(
                    currentTab = CuidadorTab.HOME,
                    onTabSelected = {}
                )
            }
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
