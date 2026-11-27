package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccess
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusSuccessDarkText
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarning
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkBg
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.StatusWarningDarkText

/**
 * Pontos 10 e 16 de wireframes.pdf — Ecrã de Detalhes do Medicamento (sem Bottom Bar),
 * partilhado entre Utente Autónomo e Cuidador. Inclui botão "Tirar foto", estado
 * "tomado hoje?", horários, controlo de stock e ações Editar / Apagar (com confirmação).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CuidadorVerMedicamentoScreen(
    medicamento: MedicamentoUi,
    onVoltar: () -> Unit,
    onTirarFoto: () -> Unit = {},
    onEditar: () -> Unit,
    onApagar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmarApagar by remember { mutableStateOf(false) }

    val isDark = isSystemInDarkTheme()
    val tomadoBg = if (medicamento.tomadoHoje) {
        if (isDark) StatusSuccessDarkBg else StatusSuccessBg
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val tomadoFg = if (medicamento.tomadoHoje) {
        if (isDark) StatusSuccessDarkText else StatusSuccess
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    val stockBg = if (medicamento.isStockBaixo) {
        if (isDark) StatusWarningDarkBg else StatusWarningBg
    } else {
        MaterialTheme.colorScheme.surface
    }
    val stockAccent = if (medicamento.isStockBaixo) {
        if (isDark) StatusWarningDarkText else StatusWarning
    } else {
        MaterialTheme.colorScheme.primary
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detalhes do Medicamento",
                        fontWeight = FontWeight.Bold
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
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Medication,
                            contentDescription = "Fotografia da embalagem",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (medicamento.fotoUri != null) "Foto da embalagem" else "Sem fotografia",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onTirarFoto,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tirar foto")
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = medicamento.nome,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = medicamento.dose,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tomadoBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (medicamento.tomadoHoje) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = tomadoFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (medicamento.tomadoHoje) "Tomado hoje" else "Toma pendente hoje",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tomadoFg
                        )
                    }
                }
            }

            // Cartão de Horários
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Horário de toma",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        medicamento.horarios.forEach { hora ->
                            AssistChip(
                                onClick = {},
                                label = { Text(text = hora, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Cartão de Controlo de Stock
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = stockBg),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (medicamento.isStockBaixo) Icons.Default.Warning else Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = stockAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Controlo de stock",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (medicamento.isStockBaixo) stockAccent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Stock atual",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${medicamento.stockAtual} unidades",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (medicamento.isStockBaixo) stockAccent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Stock mínimo",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${medicamento.stockMinimo} unidades",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (medicamento.isStockBaixo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Stock abaixo do limite mínimo. Recomendado repor na farmácia.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = stockAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onEditar,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Editar medicamento",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { showConfirmarApagar = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Apagar medicamento",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showConfirmarApagar) {
        AlertDialog(
            onDismissRequest = { showConfirmarApagar = false },
            title = { Text("Apagar medicamento?") },
            text = {
                Text("Tem a certeza que pretende apagar ${medicamento.nome} (${medicamento.dose})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmarApagar = false
                        onApagar()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Apagar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmarApagar = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Preview(name = "Ver Medicamento", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorVerMedicamentoPreview() {
    MoniMedTheme {
        CuidadorVerMedicamentoScreen(
            medicamento = MockData.medicamentosIniciais[1],
            onVoltar = {},
            onEditar = {},
            onApagar = {}
        )
    }
}
