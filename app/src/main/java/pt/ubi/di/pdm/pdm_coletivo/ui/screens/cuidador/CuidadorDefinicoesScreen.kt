package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import pt.ubi.di.pdm.pdm_coletivo.ui.model.DefinicoesUtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

@Composable
fun CuidadorDefinicoesScreen(
    definicoes: DefinicoesUtenteUi,
    onCopiarCodigo: () -> Unit,
    onGuardarAlteracoes: (nomeUtente: String, telefoneSos: String, detecaoQuedas: Boolean) -> Unit,
    onTerminarSessao: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nomeUtente by remember(definicoes) { mutableStateOf(definicoes.nomeUtente) }
    var telefoneSos by remember(definicoes) { mutableStateOf(definicoes.telefoneSos) }
    var detecaoQuedas by remember(definicoes) { mutableStateOf(definicoes.detecaoQuedasAtiva) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenHeader(
            title = "Definições",
            subtitle = "Configuração do utente e segurança"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cartão "Código do Utente"
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Código do Utente",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = definicoes.codigoFormatado,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    FilledTonalIconButton(onClick = onCopiarCodigo) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar código do utente"
                        )
                    }
                }
            }

            // Campos editáveis
            OutlinedTextField(
                value = nomeUtente,
                onValueChange = { nomeUtente = it },
                label = { Text("Nome do Utente") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Person, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = telefoneSos,
                onValueChange = { telefoneSos = it },
                label = { Text("Telefone de Emergência (SOS)") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Phone, contentDescription = null)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Opção com Switch: Deteção de Quedas
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deteção de Quedas",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Dispara alerta SOS automático após 30 segundos em caso de queda",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = detecaoQuedas,
                        onCheckedChange = { detecaoQuedas = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Botão principal "Guardar Alterações"
            Button(
                onClick = {
                    onGuardarAlteracoes(
                        nomeUtente.trim(),
                        telefoneSos.trim(),
                        detecaoQuedas
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Guardar Alterações",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Botão secundário/destrutivo "Terminar Sessão"
            OutlinedButton(
                onClick = onTerminarSessao,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Terminar Sessão",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Preview(name = "Cuidador - Definições", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun CuidadorDefinicoesScreenPreview() {
    MoniMedTheme {
        Scaffold(
            bottomBar = { CuidadorBottomNavigationBar(CuidadorTab.DEFINICOES, {}) }
        ) { innerPadding ->
            CuidadorDefinicoesScreen(
                definicoes = MockData.definicoesIniciais,
                onCopiarCodigo = {},
                onGuardarAlteracoes = { _, _, _ -> },
                onTerminarSessao = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
