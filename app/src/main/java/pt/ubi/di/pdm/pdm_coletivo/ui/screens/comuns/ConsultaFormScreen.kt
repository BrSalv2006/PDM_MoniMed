package pt.ubi.di.pdm.pdm_coletivo.ui.screens.comuns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.ConsultaUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pontos 12 e 17 de wireframes.pdf — Ecrã completo de Nova Consulta / Editar Consulta
 * (partilhado entre Utente Autónomo e Cuidador, sem Bottom Bar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsultaFormScreen(
    consultaExistente: ConsultaUi?,
    onVoltar: () -> Unit,
    onGuardar: (id: Long?, especialidade: String, data: String, hora: String, local: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEdicao = consultaExistente != null

    var especialidade by remember(consultaExistente) {
        mutableStateOf(consultaExistente?.especialidade.orEmpty())
    }
    var data by remember(consultaExistente) {
        mutableStateOf(consultaExistente?.data.orEmpty())
    }
    var hora by remember(consultaExistente) {
        mutableStateOf(consultaExistente?.hora ?: "10:00")
    }
    var local by remember(consultaExistente) {
        mutableStateOf(consultaExistente?.local.orEmpty())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEdicao) "Editar Consulta" else "Nova Consulta",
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
                    containerColor = MaterialTheme.colorScheme.surface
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
            OutlinedTextField(
                value = especialidade,
                onValueChange = {
                    especialidade = it
                    erro = null
                },
                label = { Text("Especialidade") },
                placeholder = { Text("Ex.: Cardiologia") },
                leadingIcon = { Icon(Icons.Default.MedicalServices, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Data com botão para abrir DatePicker
            OutlinedTextField(
                value = data,
                onValueChange = {
                    data = it
                    erro = null
                },
                label = { Text("Data") },
                placeholder = { Text("DD/MM/AAAA") },
                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Escolher data",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Horário com botão para abrir TimePicker
            OutlinedTextField(
                value = hora,
                onValueChange = {
                    hora = it
                    erro = null
                },
                label = { Text("Horário") },
                placeholder = { Text("Ex.: 10:30") },
                leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showTimePicker = true }) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = "Escolher horário",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedButton(
                onClick = { showTimePicker = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AccessTime, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Selecionar hora no relógio ($hora)")
            }

            OutlinedTextField(
                value = local,
                onValueChange = {
                    local = it
                    erro = null
                },
                label = { Text("Local") },
                placeholder = { Text("Ex.: Centro Hospitalar Cova da Beira") },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (erro != null) {
                Text(
                    text = erro!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    when {
                        especialidade.isBlank() -> erro = "Indique a especialidade."
                        data.isBlank() -> erro = "Indique a data da consulta."
                        hora.isBlank() -> erro = "Indique o horário da consulta."
                        local.isBlank() -> erro = "Indique o local da consulta."
                        else -> onGuardar(
                            consultaExistente?.id,
                            especialidade.trim(),
                            data.trim(),
                            hora.trim(),
                            local.trim()
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            data = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val partes = hora.split(":")
        val timePickerState = rememberTimePickerState(
            initialHour = partes.getOrNull(0)?.toIntOrNull() ?: 10,
            initialMinute = partes.getOrNull(1)?.toIntOrNull() ?: 0,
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
                        hora = String.format(
                            Locale.getDefault(),
                            "%02d:%02d",
                            timePickerState.hour,
                            timePickerState.minute
                        )
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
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

@Preview(name = "Nova Consulta", showSystemUi = true)
@Composable
private fun NovaConsultaPreview() {
    MoniMedTheme {
        ConsultaFormScreen(
            consultaExistente = null,
            onVoltar = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "Editar Consulta", showSystemUi = true)
@Composable
private fun EditarConsultaPreview() {
    MoniMedTheme {
        ConsultaFormScreen(
            consultaExistente = MockData.consultasIniciais.first(),
            onVoltar = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}
