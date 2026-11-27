package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Ponto 17 de wireframes.pdf — Consultas Médicas no Modo Cuidador com seletor de utente,
 * clique no cartão para editar, FAB "+" para nova consulta (ConsultaFormScreen) e
 * confirmação ao apagar.
 */
@Composable
fun CuidadorConsultasScreen(
    utentes: List<UtenteUi>,
    utenteSelecionado: UtenteUi?,
    onUtenteSelecionado: (UtenteUi) -> Unit,
    consultas: List<ConsultaUi>,
    onAdicionarConsulta: () -> Unit,
    onEditarConsulta: (ConsultaUi) -> Unit,
    onApagarConsulta: (ConsultaUi) -> Unit,
    modifier: Modifier = Modifier
) {
    var consultaParaApagar by remember { mutableStateOf<ConsultaUi?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Consultas Médicas",
                subtitle = "${consultas.size} consulta(s) agendada(s)",
                actions = {
                    UtenteDropdownSelector(
                        utentes = utentes,
                        utenteSelecionado = utenteSelecionado,
                        onUtenteSelecionado = onUtenteSelecionado
                    )
                }
            )

            if (consultas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sem consultas agendadas para este utente.\nToque em + para marcar uma consulta.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(consultas, key = { it.id }) { consulta ->
                        ConsultaCard(
                            consulta = consulta,
                            onClick = { onEditarConsulta(consulta) },
                            onApagar = { consultaParaApagar = consulta }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAdicionarConsulta,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Adicionar consulta"
            )
        }
    }

    if (consultaParaApagar != null) {
        val alvo = consultaParaApagar!!
        AlertDialog(
            onDismissRequest = { consultaParaApagar = null },
            title = { Text("Apagar consulta?") },
            text = {
                Text("Tem a certeza que pretende apagar a consulta de ${alvo.especialidade} (${alvo.data})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApagarConsulta(alvo)
                        consultaParaApagar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Apagar")
                }
            },
            dismissButton = {
                TextButton(onClick = { consultaParaApagar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ConsultaCard(
    consulta: ConsultaUi,
    onClick: () -> Unit,
    onApagar: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(62.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val partes = consulta.dataCurta.split(" ")
                    Text(
                        text = partes.getOrElse(0) { consulta.dataCurta },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (partes.size > 1) {
                        Text(
                            text = partes[1].uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = consulta.especialidade,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = consulta.data,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = consulta.hora,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = consulta.local,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onApagar) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Apagar consulta",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Preview(name = "Cuidador - Consultas", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorConsultasScreenPreview() {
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
