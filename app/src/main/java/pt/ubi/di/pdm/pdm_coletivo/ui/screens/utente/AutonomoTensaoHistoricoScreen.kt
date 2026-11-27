package pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.EstadoTensao
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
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
 * Ponto 11 de wireframes.pdf — Histórico de Tensão Arterial para Utentes Autónomos.
 * Mostra os 4 estados ("Baixa", "Normal", "Elevada", "Alta"), FAB "+" para novo registo
 * e barra permanente SOS Emergência.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutonomoTensaoHistoricoScreen(
    registos: List<RegistoTensaoUi>,
    onVoltar: () -> Unit,
    onAdicionarTensao: () -> Unit,
    onAcionarSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Histórico de Tensão",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdicionarTensao,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Adicionar medição de tensão"
                )
            }
        },
        bottomBar = { SosEmergenciaBottomBar(onAcionarSos = onAcionarSos) }
    ) { innerPadding ->
        if (registos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ainda não existem registos de tensão arterial.\nToque em + para adicionar o primeiro.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 16.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(registos, key = { it.id }) { registo ->
                    AutonomoTensaoCard(registo = registo)
                }
            }
        }
    }
}

@Composable
private fun AutonomoTensaoCard(registo: RegistoTensaoUi) {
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
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = registo.dataHora,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${registo.maxima} / ${registo.minima}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "mmHg",
                        fontSize = 14.sp,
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg
                    )
                }
            }
        }
    }
}

@Preview(name = "Autónomo - Histórico de Tensão", showSystemUi = true)
@Composable
private fun AutonomoTensaoHistoricoPreview() {
    MoniMedTheme {
        AutonomoTensaoHistoricoScreen(
            registos = MockData.registosTensaoIniciais.filter { it.utenteId == 1L },
            onVoltar = {},
            onAdicionarTensao = {},
            onAcionarSos = {}
        )
    }
}
