package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MedicamentoUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CuidadorEditMedicamentoScreen(
    medicamentoExistente: MedicamentoUi?,
    onVoltar: () -> Unit,
    onTirarFoto: () -> Unit,
    onGuardar: (
        id: Long?,
        nome: String,
        dose: String,
        horarios: List<String>,
        stockAtual: Int,
        stockMinimo: Int
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEdicao = medicamentoExistente != null

    var nome by remember(medicamentoExistente) { mutableStateOf(medicamentoExistente?.nome.orEmpty()) }
    var dose by remember(medicamentoExistente) { mutableStateOf(medicamentoExistente?.dose.orEmpty()) }
    var stockAtualText by remember(medicamentoExistente) {
        mutableStateOf(medicamentoExistente?.stockAtual?.toString().orEmpty())
    }
    var stockMinimoText by remember(medicamentoExistente) {
        mutableStateOf(medicamentoExistente?.stockMinimo?.toString() ?: "5")
    }
    val horarios = remember(medicamentoExistente) {
        mutableStateListOf<String>().apply {
            addAll(medicamentoExistente?.horarios ?: listOf("08:00"))
        }
    }
    var showTimePicker by remember { mutableStateOf(false) }
    var erroValidacao by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEdicao) "Editar Medicamento" else "Novo Medicamento",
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Secção de Foto da Embalagem
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Medication,
                            contentDescription = "Pré-visualização da embalagem",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (medicamentoExistente?.fotoUri != null) {
                                "Foto associada"
                            } else {
                                "Sem fotografia"
                            },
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
                    Text("Tirar Foto")
                }
            }

            // Campos do Formulário
            OutlinedTextField(
                value = nome,
                onValueChange = {
                    nome = it
                    erroValidacao = null
                },
                label = { Text("Nome do medicamento") },
                placeholder = { Text("Ex.: Ben-u-ron") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = dose,
                onValueChange = {
                    dose = it
                    erroValidacao = null
                },
                label = { Text("Dose") },
                placeholder = { Text("Ex.: 1 comprimido / 500mg") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Horário(s) com chips + TimePicker
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Horário(s) da toma",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    horarios.forEach { hora ->
                        InputChip(
                            selected = true,
                            onClick = { horarios.remove(hora) },
                            label = { Text(hora, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remover horário",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar hora")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = stockAtualText,
                    onValueChange = { input ->
                        stockAtualText = input.filter { it.isDigit() }
                        erroValidacao = null
                    },
                    label = { Text("Stock atual") },
                    placeholder = { Text("Ex.: 20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = stockMinimoText,
                    onValueChange = { input ->
                        stockMinimoText = input.filter { it.isDigit() }
                        erroValidacao = null
                    },
                    label = { Text("Stock mínimo") },
                    placeholder = { Text("Ex.: 5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (erroValidacao != null) {
                Text(
                    text = erroValidacao!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Botão principal largo "Guardar"
            Button(
                onClick = {
                    val nomeLimpo = nome.trim()
                    val doseLimpa = dose.trim()
                    val stockAtual = stockAtualText.toIntOrNull()
                    val stockMinimo = stockMinimoText.toIntOrNull() ?: 5

                    when {
                        nomeLimpo.isEmpty() -> erroValidacao = "Indique o nome do medicamento."
                        doseLimpa.isEmpty() -> erroValidacao = "Indique a dose do medicamento."
                        horarios.isEmpty() -> erroValidacao = "Adicione pelo menos um horário."
                        stockAtual == null -> erroValidacao = "Indique o stock atual."
                        else -> onGuardar(
                            medicamentoExistente?.id,
                            nomeLimpo,
                            doseLimpa,
                            horarios.sorted(),
                            stockAtual,
                            stockMinimo
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Guardar",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = 9,
            initialMinute = 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Selecionar horário") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val horaFormatada = String.format(
                            Locale.getDefault(),
                            "%02d:%02d",
                            timePickerState.hour,
                            timePickerState.minute
                        )
                        if (!horarios.contains(horaFormatada)) {
                            horarios.add(horaFormatada)
                        }
                        showTimePicker = false
                    }
                ) {
                    Text("Adicionar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CuidadorEditMedicamentoNovoPreview() {
    MoniMedTheme {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = null,
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _, _ -> }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CuidadorEditMedicamentoEditarPreview() {
    MoniMedTheme {
        CuidadorEditMedicamentoScreen(
            medicamentoExistente = MockData.medicamentosIniciais.first(),
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _, _ -> }
        )
    }
}
