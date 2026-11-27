package pt.ubi.di.pdm.pdm_coletivo.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Ponto 8 de wireframes.pdf — Registo diferenciado para Utente Autónomo e Cuidador.
 * - Cuidador: Nome + Número de telefone + Registar.
 * - Utente Autónomo: Nome utente + Número de telefone + Contacto SOS (Facultativo) + botão Registar maior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuidadorRegistoScreen(
    isAutonomo: Boolean = false,
    onVoltar: () -> Unit,
    onAvancarParaConfirmacaoSms: (nome: String, telefone: String, telefoneSos: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var nome by remember { mutableStateOf("") }
    var telefone by remember { mutableStateOf("") }
    var telefoneSos by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Voltar") },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Registo",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (isAutonomo) {
                    "Crie a sua conta de utente autónomo"
                } else {
                    "Crie a sua conta de cuidador"
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = nome,
                onValueChange = {
                    nome = it
                    erro = null
                },
                label = { Text(if (isAutonomo) "Nome do utente" else "Nome") },
                placeholder = { Text(if (isAutonomo) "Ex.: Sr. Manuel Costa" else "Ex.: Júlia Santos") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = telefone,
                onValueChange = {
                    telefone = it
                    erro = null
                },
                label = { Text("Número de telefone") },
                placeholder = { Text("+351 912 345 678") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (isAutonomo) {
                OutlinedTextField(
                    value = telefoneSos,
                    onValueChange = { telefoneSos = it },
                    label = { Text("Contacto de emergência (SOS)") },
                    placeholder = { Text("+351 912 345 678") },
                    supportingText = { Text("Facultativo") },
                    leadingIcon = { Icon(Icons.Default.Emergency, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (erro != null) {
                Text(
                    text = erro!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    when {
                        nome.isBlank() -> erro = "Indique o seu nome."
                        telefone.isBlank() -> erro = "Indique o número de telefone."
                        else -> onAvancarParaConfirmacaoSms(
                            nome.trim(),
                            telefone.trim(),
                            telefoneSos.trim()
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isAutonomo) 64.dp else 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    text = "Registar",
                    fontSize = if (isAutonomo) 20.sp else 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(name = "Registo - Cuidador", showSystemUi = true)
@Composable
private fun CuidadorRegistoPreview() {
    MoniMedTheme {
        CuidadorRegistoScreen(
            isAutonomo = false,
            onVoltar = {},
            onAvancarParaConfirmacaoSms = { _, _, _ -> }
        )
    }
}

@Preview(name = "Registo - Utente Autónomo", showSystemUi = true)
@Composable
private fun AutonomoRegistoPreview() {
    MoniMedTheme {
        CuidadorRegistoScreen(
            isAutonomo = true,
            onVoltar = {},
            onAvancarParaConfirmacaoSms = { _, _, _ -> }
        )
    }
}
