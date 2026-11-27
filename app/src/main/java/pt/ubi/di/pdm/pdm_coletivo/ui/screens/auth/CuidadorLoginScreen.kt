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
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Ponto 7 de wireframes.pdf — Login por Número de Telefone + Código SMS
 * (partilhado pelos perfis Utente Autónomo e Cuidador).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuidadorLoginScreen(
    isAutonomo: Boolean = false,
    onVoltar: () -> Unit,
    onEnviarCodigo: (telefone: String) -> Unit = {},
    onLoginSucesso: () -> Unit,
    onIrParaRegisto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var telefone by remember { mutableStateOf("") }
    var codigoSms by remember { mutableStateOf("") }
    var codigoEnviado by remember { mutableStateOf(false) }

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
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Login",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (isAutonomo) {
                    "Aceda à sua conta de utente autónomo"
                } else {
                    "Aceda ao painel de gestão do cuidador"
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = telefone,
                onValueChange = { telefone = it },
                label = { Text("Número de telefone") },
                placeholder = { Text("+351 912 345 678") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = codigoSms,
                onValueChange = { input -> codigoSms = input.filter { it.isDigit() }.take(6) },
                label = { Text("Código recebido por SMS") },
                placeholder = { Text("Ex.: 123456") },
                leadingIcon = { Icon(Icons.Default.Sms, contentDescription = null) },
                supportingText = {
                    if (codigoEnviado) {
                        Text(
                            text = "Código enviado por SMS. Insira-o para entrar.",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            FilledTonalButton(
                onClick = {
                    codigoEnviado = true
                    onEnviarCodigo(telefone.trim())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (codigoEnviado) "Reenviar código" else "Enviar código",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onLoginSucesso,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isAutonomo) 60.dp else 52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Entrar",
                    fontSize = if (isAutonomo) 19.sp else 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(onClick = onIrParaRegisto) {
                Text("Ainda não tem conta? Registe-se")
            }
        }
    }
}

@Preview(name = "Login (Telefone + SMS)", showSystemUi = true)
@Composable
private fun CuidadorLoginPreview() {
    MoniMedTheme {
        CuidadorLoginScreen(onVoltar = {}, onLoginSucesso = {}, onIrParaRegisto = {})
    }
}
