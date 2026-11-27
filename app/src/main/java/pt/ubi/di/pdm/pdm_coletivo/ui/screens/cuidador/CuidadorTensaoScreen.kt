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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.components.ScreenHeader
import pt.ubi.di.pdm.pdm_coletivo.ui.components.UtenteDropdownSelector
import pt.ubi.di.pdm.pdm_coletivo.ui.model.EstadoTensao
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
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

/**
 * Ponto 18 de wireframes.pdf — Histórico de Tensão Arterial no Modo Cuidador:
 * Seletor de utente, 4 estados ("Baixa", "Normal", "Elevada", "Alta"), botão Partilhar
 * e FAB "+" que abre o ecrã unificado de registo de tensão (Ponto 5).
 */
@Composable
fun CuidadorTensaoScreen(
    utentes: List<UtenteUi>,
    utenteSelecionado: UtenteUi?,
    onUtenteSelecionado: (UtenteUi) -> Unit,
    registos: List<RegistoTensaoUi>,
    onAbrirNovaTensao: () -> Unit,
    onPartilharHistorico: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Histórico de Tensão",
                subtitle = "${registos.size} medição(ões)",
                actions = {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UtenteDropdownSelector(
                            utentes = utentes,
                            utenteSelecionado = utenteSelecionado,
                            onUtenteSelecionado = onUtenteSelecionado
                        )
                        FilledTonalIconButton(
                            onClick = {
                                onPartilharHistorico(
                                    formatarResumoTensaoParaPartilha(
                                        nomeUtente = utenteSelecionado?.nome.orEmpty(),
                                        registos = registos
                                    )
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Partilhar histórico",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )

            if (registos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ainda não existem registos de tensão arterial para este utente.\nToque em + para adicionar o primeiro.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(registos, key = { it.id }) { registo ->
                        RegistoTensaoCard(registo = registo)
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAbrirNovaTensao,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Adicionar registo de tensão"
            )
        }
    }
}

@Composable
private fun RegistoTensaoCard(registo: RegistoTensaoUi) {
    val isDark = isSystemInDarkTheme()
    val (badgeBg, badgeFg) = when (registo.estado) {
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
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = registo.dataHora,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${registo.maxima} / ${registo.minima}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "mmHg",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = badgeBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(badgeFg, CircleShape)
                    )
                    Text(
                        text = registo.estado.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg
                    )
                }
            }
        }
    }
}

fun formatarResumoTensaoParaPartilha(
    nomeUtente: String = "",
    registos: List<RegistoTensaoUi>
): String {
    if (registos.isEmpty()) return "Sem registos de tensão arterial disponíveis."
    return buildString {
        appendLine("Histórico de Tensão Arterial - MoniMed")
        if (nomeUtente.isNotBlank()) appendLine("Utente: $nomeUtente")
        appendLine("----------------------------------------")
        registos.forEach { reg ->
            appendLine("${reg.dataHora}: ${reg.maxima}/${reg.minima} mmHg (${reg.estado.label})")
        }
    }
}

@Preview(name = "Cuidador - Tensão", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorTensaoScreenPreview() {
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
