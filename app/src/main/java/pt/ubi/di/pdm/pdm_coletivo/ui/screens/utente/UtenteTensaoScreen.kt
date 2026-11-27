package pt.ubi.di.pdm.pdm_coletivo.ui.screens.utente

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Pontos 5, 11 e 18 de wireframes.pdf — Ecrã unificado de Registo de Tensão Arterial.
 * Reutilizado no Utente Dependente, Utente Autónomo (com barra SOS) e Cuidador (sem barra SOS).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UtenteTensaoScreen(
    onVoltar: () -> Unit,
    onGuardarTensao: (maxima: Int, minima: Int) -> Unit,
    onAcionarSos: () -> Unit = {},
    mostrarSosBar: Boolean = true,
    modifier: Modifier = Modifier
) {
    var maximaText by remember { mutableStateOf("") }
    var minimaText by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "TENSÃO",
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
        bottomBar = {
            if (mostrarSosBar) {
                SosEmergenciaBottomBar(onAcionarSos = onAcionarSos)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "MÁXIMA (Sistólica)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedTextField(
                value = maximaText,
                onValueChange = { input ->
                    maximaText = input.filter { it.isDigit() }.take(3)
                    erro = null
                },
                placeholder = { Text("Ex.: 120", fontSize = 22.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Text(
                text = "MÍNIMA (Diastólica)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedTextField(
                value = minimaText,
                onValueChange = { input ->
                    minimaText = input.filter { it.isDigit() }.take(3)
                    erro = null
                },
                placeholder = { Text("Ex.: 80", fontSize = 22.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            if (erro != null) {
                Text(
                    text = erro!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val max = maximaText.toIntOrNull()
                    val min = minimaText.toIntOrNull()
                    when {
                        max == null || min == null || max <= 0 || min <= 0 -> {
                            erro = "Introduza valores válidos para a máxima e mínima."
                        }
                        min >= max -> {
                            erro = "A mínima deve ser inferior à máxima."
                        }
                        else -> onGuardarTensao(max, min)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "GUARDAR",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Preview(name = "Utente - Registo de Tensão", showSystemUi = true)
@Composable
private fun UtenteTensaoPreview() {
    MoniMedTheme {
        UtenteTensaoScreen(
            onVoltar = {},
            onGuardarTensao = { _, _ -> },
            onAcionarSos = {}
        )
    }
}
