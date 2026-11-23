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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorBottomNavigationBar
import pt.ubi.di.pdm.pdm_coletivo.ui.components.CuidadorTab
import pt.ubi.di.pdm.pdm_coletivo.ui.components.ScreenHeader
import pt.ubi.di.pdm.pdm_coletivo.ui.model.EstadoTensao
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.RegistoTensaoUi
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CuidadorTensaoScreen(
    registos: List<RegistoTensaoUi>,
    onAdicionarTensao: (maxima: Int, minima: Int, dataHora: String) -> Unit,
    onPartilharHistorico: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNovaTensaoDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Histórico de Tensão",
                subtitle = "${registos.size} medição(ões) registada(s)",
                actions = {
                    FilledTonalButton(
                        onClick = {
                            onPartilharHistorico(formatarResumoTensaoParaPartilha(registos))
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Partilhar histórico",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Partilhar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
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
                        text = "Ainda não existem registos de tensão arterial.\nToque em + para adicionar o primeiro.",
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
            onClick = { showNovaTensaoDialog = true },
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

    if (showNovaTensaoDialog) {
        NovaTensaoDialog(
            onDismiss = { showNovaTensaoDialog = false },
            onGuardar = { maxima, minima, dataHora ->
                onAdicionarTensao(maxima, minima, dataHora)
                showNovaTensaoDialog = false
            }
        )
    }
}

@Composable
private fun RegistoTensaoCard(registo: RegistoTensaoUi) {
    val isDark = isSystemInDarkTheme()
    val (badgeBg, badgeFg) = when (registo.estado) {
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

@Composable
private fun NovaTensaoDialog(
    onDismiss: () -> Unit,
    onGuardar: (maxima: Int, minima: Int, dataHora: String) -> Unit
) {
    val dataHoraAtual = remember {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT")).format(Date())
    }
    var maximaText by remember { mutableStateOf("") }
    var minimaText by remember { mutableStateOf("") }
    var dataHora by remember { mutableStateOf(dataHoraAtual) }
    var erro by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Novo Registo de Tensão",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = maximaText,
                        onValueChange = { input ->
                            maximaText = input.filter { it.isDigit() }.take(3)
                            erro = null
                        },
                        label = { Text("Máxima") },
                        placeholder = { Text("120") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = minimaText,
                        onValueChange = { input ->
                            minimaText = input.filter { it.isDigit() }.take(3)
                            erro = null
                        },
                        label = { Text("Mínima") },
                        placeholder = { Text("80") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                OutlinedTextField(
                    value = dataHora,
                    onValueChange = {
                        dataHora = it
                        erro = null
                    },
                    label = { Text("Data e Hora") },
                    placeholder = { Text("Ex.: 20 Nov 2026, 09:30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                if (erro != null) {
                    Text(
                        text = erro!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val max = maximaText.toIntOrNull()
                    val min = minimaText.toIntOrNull()
                    when {
                        max == null || max <= 0 -> erro = "Indique um valor válido para a máxima."
                        min == null || min <= 0 -> erro = "Indique um valor válido para a mínima."
                        min >= max -> erro = "A mínima deve ser inferior à máxima."
                        dataHora.isBlank() -> erro = "Indique a data e hora da medição."
                        else -> onGuardar(max, min, dataHora.trim())
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

fun formatarResumoTensaoParaPartilha(registos: List<RegistoTensaoUi>): String {
    if (registos.isEmpty()) return "Sem registos de tensão arterial disponíveis."
    return buildString {
        appendLine("Histórico de Tensão Arterial - MoniMed")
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
                registos = MockData.registosTensaoIniciais,
                onAdicionarTensao = { _, _, _ -> },
                onPartilharHistorico = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
