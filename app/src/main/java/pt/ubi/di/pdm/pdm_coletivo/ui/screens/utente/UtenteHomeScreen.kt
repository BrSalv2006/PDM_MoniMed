package pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Pontos 3 e 10 de wireframes.pdf — Página Principal do Utente (dependente e autónomo).
 * - Agrupa vários medicamentos à mesma hora com um único botão "TOMEI".
 * - Cartão "PRÓXIMA CONSULTA" só aparece quando a data se aproxima (proximaConsulta != null && isProxima).
 * - No modo Autónomo (isAutonomo = true), inclui o botão "Consultas".
 */
@Composable
fun UtenteHomeScreen(
    nomeUtente: String,
    proximasTomas: List<MedicamentoUi>,
    proximaConsulta: ConsultaUi?,
    onMarcarTomasComoTomadas: (List<MedicamentoUi>) -> Unit,
    onAbrirMedicamentos: () -> Unit,
    onAbrirTensao: () -> Unit,
    onAcionarSos: () -> Unit,
    onSairModoUtente: () -> Unit,
    isAutonomo: Boolean = false,
    onAbrirConsultas: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { SosEmergenciaBottomBar(onAcionarSos = onAcionarSos) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bem-vindo,",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = nomeUtente,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onSairModoUtente) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Terminar sessão",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Cartão Próxima Toma (suporta 1 ou vários medicamentos à mesma hora)
            Column {
                Text(
                    text = if (proximasTomas.size > 1) "Próximas tomas" else "Próxima toma",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (proximasTomas.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            proximasTomas.forEachIndexed { index, med ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(70.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Medication,
                                            contentDescription = "Embalagem",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = med.nome,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = med.dose,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Horário: ${med.horariosFormatados}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (index < proximasTomas.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    )
                                }
                            }

                            Button(
                                onClick = { onMarcarTomasComoTomadas(proximasTomas) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (proximasTomas.size > 1) "TOMEI TODOS" else "TOMEI",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Text(
                            text = "Todas as tomas de hoje foram concluídas!",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            // Botões grandes de navegação
            Button(
                onClick = onAbrirMedicamentos,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Medication,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Medicamentos",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onAbrirTensao,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Tensão",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Botão Consultas exclusivo do Utente Autónomo (Ponto 10)
            if (isAutonomo) {
                Button(
                    onClick = onAbrirConsultas,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Consultas",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Cartão Próxima Consulta — apenas aparece quando há consulta próxima (Ponto 3)
            if (proximaConsulta != null && proximaConsulta.isProxima) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "PRÓXIMA CONSULTA",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${proximaConsulta.especialidade} — ${proximaConsulta.dataCurta} às ${proximaConsulta.hora}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Utente Dependente - Home", showSystemUi = true)
@Composable
private fun UtenteHomePreview() {
    MoniMedTheme {
        UtenteHomeScreen(
            nomeUtente = MockData.utentesIniciais.first().nome,
            proximasTomas = MockData.medicamentosIniciais.filter { it.utenteId == 1L && !it.tomadoHoje }.take(2),
            proximaConsulta = MockData.consultasIniciais.first(),
            onMarcarTomasComoTomadas = {},
            onAbrirMedicamentos = {},
            onAbrirTensao = {},
            onAcionarSos = {},
            onSairModoUtente = {}
        )
    }
}

@Preview(name = "Utente Autónomo - Home", showSystemUi = true)
@Composable
private fun AutonomoHomePreview() {
    MoniMedTheme {
        UtenteHomeScreen(
            nomeUtente = MockData.perfilAutonomoInicial.nome,
            proximasTomas = MockData.medicamentosIniciais.filter { it.utenteId == 1L && !it.tomadoHoje }.take(1),
            proximaConsulta = MockData.consultasIniciais.first(),
            onMarcarTomasComoTomadas = {},
            onAbrirMedicamentos = {},
            onAbrirTensao = {},
            onAcionarSos = {},
            onSairModoUtente = {},
            isAutonomo = true,
            onAbrirConsultas = {}
        )
    }
}
