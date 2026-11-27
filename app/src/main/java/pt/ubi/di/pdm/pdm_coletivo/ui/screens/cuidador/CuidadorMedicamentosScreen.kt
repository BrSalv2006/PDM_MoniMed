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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.components.ScreenHeader
import pt.ubi.di.pdm.pdm_coletivo.ui.components.UtenteDropdownSelector
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarning
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkText

/**
 * Ponto 16 de wireframes.pdf — Medicamentos no Modo Cuidador com seletor de utente,
 * botões Editar/Apagar (mediante confirmação) e FAB "+".
 */
@Composable
fun CuidadorMedicamentosScreen(
    utentes: List<UtenteUi>,
    utenteSelecionado: UtenteUi?,
    onUtenteSelecionado: (UtenteUi) -> Unit,
    medicamentos: List<MedicamentoUi>,
    onVerMedicamento: (MedicamentoUi) -> Unit,
    onAdicionarMedicamento: () -> Unit,
    onEditarMedicamento: (MedicamentoUi) -> Unit,
    onApagarMedicamento: (MedicamentoUi) -> Unit,
    modifier: Modifier = Modifier
) {
    var medParaApagar by remember { mutableStateOf<MedicamentoUi?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Medicamentos",
                subtitle = "${medicamentos.size} medicamento(s) no plano",
                actions = {
                    UtenteDropdownSelector(
                        utentes = utentes,
                        utenteSelecionado = utenteSelecionado,
                        onUtenteSelecionado = onUtenteSelecionado
                    )
                }
            )

            if (medicamentos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ainda não existem medicamentos registados para este utente.\nToque em + para adicionar o primeiro.",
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
                    items(medicamentos, key = { it.id }) { medicamento ->
                        MedicamentoCuidadorCard(
                            medicamento = medicamento,
                            onClick = { onVerMedicamento(medicamento) },
                            onEditar = { onEditarMedicamento(medicamento) },
                            onApagar = { medParaApagar = medicamento }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAdicionarMedicamento,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Adicionar medicamento"
            )
        }
    }

    if (medParaApagar != null) {
        val alvo = medParaApagar!!
        AlertDialog(
            onDismissRequest = { medParaApagar = null },
            title = { Text("Apagar medicamento?") },
            text = {
                Text("Tem a certeza que pretende apagar ${alvo.nome} (${alvo.dose})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApagarMedicamento(alvo)
                        medParaApagar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Apagar")
                }
            },
            dismissButton = {
                TextButton(onClick = { medParaApagar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MedicamentoCuidadorCard(
    medicamento: MedicamentoUi,
    onClick: () -> Unit,
    onEditar: () -> Unit,
    onApagar: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val stockBg = if (medicamento.isStockBaixo) {
        if (isDark) StatusWarningDarkBg else StatusWarningBg
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val stockFg = if (medicamento.isStockBaixo) {
        if (isDark) StatusWarningDarkText else StatusWarning
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Medication,
                        contentDescription = "Foto da embalagem",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${medicamento.nome} ${medicamento.dose}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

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
                            text = medicamento.horariosFormatados.ifBlank { "Sem horário" },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = stockBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (medicamento.isStockBaixo) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Stock baixo",
                                    tint = stockFg,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (medicamento.isStockBaixo) {
                                    "Stock: ${medicamento.stockAtual} un. (Baixo)"
                                } else {
                                    "Stock: ${medicamento.stockAtual} un."
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = stockFg
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEditar) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar")
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = onApagar) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Apagar",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Preview(name = "Cuidador - Medicação", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorMedicamentosScreenPreview() {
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
