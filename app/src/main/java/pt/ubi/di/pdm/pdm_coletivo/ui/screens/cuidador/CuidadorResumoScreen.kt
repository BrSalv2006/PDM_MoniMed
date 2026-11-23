package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.components.ScreenHeader
import pt.ubi.di.pdm.pdm_coletivo.ui.model.AlertaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.TipoAlerta
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRed
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.SosRedDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccess
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarning
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkText

data class CuidadorResumoUiState(
    val nomeUtente: String,
    val codigoUtenteFormatado: String,
    val tomasConcluidasHoje: Int,
    val totalTomasHoje: Int,
    val medicamentosStockBaixo: Int,
    val proximaConsulta: ConsultaUi?,
    val ultimaTensao: RegistoTensaoUi?,
    val alertas: List<AlertaUi>
)

@Composable
fun CuidadorResumoScreen(
    state: CuidadorResumoUiState,
    onCopiarCodigo: () -> Unit,
    onNavigateToMedicacao: () -> Unit,
    onNavigateToConsultas: () -> Unit,
    onNavigateToTensao: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenHeader(
            title = "MoniMed",
            subtitle = "Painel do Cuidador"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Banner de Boas-vindas + Código de Ligação do Utente
            item {
                CodigoLigacaoBanner(
                    nomeUtente = state.nomeUtente,
                    codigoFormatado = state.codigoUtenteFormatado,
                    onCopiarCodigo = onCopiarCodigo
                )
            }

            // Secção Resumo Rápido (Grelha 2x2 clicável)
            item {
                Text(
                    text = "Resumo Rápido",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ResumoQuickCard(
                        titulo = "Tomas de Hoje",
                        valor = "${state.tomasConcluidasHoje} / ${state.totalTomasHoje}",
                        legenda = "Tomadas hoje",
                        icon = Icons.Default.Medication,
                        destaqueAlerta = false,
                        onClick = onNavigateToMedicacao,
                        modifier = Modifier.weight(1f)
                    )
                    ResumoQuickCard(
                        titulo = "Stock Baixo",
                        valor = "${state.medicamentosStockBaixo}",
                        legenda = "Por repor",
                        icon = Icons.Default.Inventory2,
                        destaqueAlerta = state.medicamentosStockBaixo > 0,
                        onClick = onNavigateToMedicacao,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ResumoQuickCard(
                        titulo = "Próxima Consulta",
                        valor = state.proximaConsulta?.dataCurta ?: "—",
                        legenda = state.proximaConsulta?.especialidade ?: "Sem marcações",
                        icon = Icons.Default.CalendarMonth,
                        destaqueAlerta = false,
                        onClick = onNavigateToConsultas,
                        modifier = Modifier.weight(1f)
                    )
                    ResumoQuickCard(
                        titulo = "Última Tensão",
                        valor = state.ultimaTensao?.let { "${it.maxima} / ${it.minima}" } ?: "—",
                        legenda = "mmHg",
                        icon = Icons.Default.Favorite,
                        destaqueAlerta = false,
                        onClick = onNavigateToTensao,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Secção Alertas
            item {
                Text(
                    text = "Alertas",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (state.alertas.isEmpty()) {
                item {
                    EmptyAlertasCard()
                }
            } else {
                items(state.alertas, key = { it.id }) { alerta ->
                    AlertaCard(alerta = alerta)
                }
            }
        }
    }
}

@Composable
private fun CodigoLigacaoBanner(
    nomeUtente: String,
    codigoFormatado: String,
    onCopiarCodigo: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Bem-vindo! A acompanhar $nomeUtente",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Utilize este código de 6 dígitos para associar o telemóvel do idoso a esta conta.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Código de Ligação do Utente",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = codigoFormatado,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onCopiarCodigo,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar código do utente"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumoQuickCard(
    titulo: String,
    valor: String,
    legenda: String,
    icon: ImageVector,
    destaqueAlerta: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val accentColor = if (destaqueAlerta) {
        if (isDark) StatusWarningDarkText else StatusWarning
    } else {
        MaterialTheme.colorScheme.primary
    }
    val iconBgColor = if (destaqueAlerta) {
        if (isDark) StatusWarningDarkBg else StatusWarningBg
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(iconBgColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = titulo,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = titulo,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = valor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (destaqueAlerta) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = legenda,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AlertaCard(alerta: AlertaUi) {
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
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = alerta.titulo,
                tint = iconColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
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
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = alerta.descricao,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun EmptyAlertasCard() {
    val isDark = isSystemInDarkTheme()
    val bgColor: Color = if (isDark) StatusSuccessDarkBg else StatusSuccessBg
    val fgColor: Color = if (isDark) StatusSuccessDarkText else StatusSuccess

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "Sem alertas pendentes. Tudo em ordem.",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = fgColor
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CuidadorResumoScreenPreview() {
    MoniMedTheme {
        CuidadorResumoScreen(
            state = CuidadorResumoUiState(
                nomeUtente = MockData.definicoesIniciais.nomeUtente,
                codigoUtenteFormatado = MockData.definicoesIniciais.codigoFormatado,
                tomasConcluidasHoje = 2,
                totalTomasHoje = 4,
                medicamentosStockBaixo = 1,
                proximaConsulta = MockData.consultasIniciais.first(),
                ultimaTensao = MockData.registosTensaoIniciais.first(),
                alertas = MockData.alertasIniciais
            ),
            onCopiarCodigo = {},
            onNavigateToMedicacao = {},
            onNavigateToConsultas = {},
            onNavigateToTensao = {}
        )
    }
}
