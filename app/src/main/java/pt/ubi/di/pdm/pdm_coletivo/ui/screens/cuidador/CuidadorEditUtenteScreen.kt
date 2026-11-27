package pt.ubi.di.pdm.pdm_coletivo.ui.screens.cuidador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ubi.di.pdm.pdm_coletivo.ui.model.MockData
import pt.ubi.di.pdm.pdm_coletivo.ui.model.UtenteUi
import pt.ubi.di.pdm.pdm_coletivo.ui.theme.MoniMedTheme

/**
 * Ponto 15 de wireframes.pdf — Ecrã secundário (sem Bottom Bar) para adicionar ou
 * ver/editar um utente a cargo do cuidador (foto, nome, idade, morada e telefone).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuidadorEditUtenteScreen(
    utenteExistente: UtenteUi?,
    onVoltar: () -> Unit,
    onTirarFoto: () -> Unit,
    onGuardar: (id: Long?, nome: String, idade: Int, morada: String, telefone: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEdicao = utenteExistente != null

    var nome by remember(utenteExistente) { mutableStateOf(utenteExistente?.nome.orEmpty()) }
    var idadeText by remember(utenteExistente) {
        mutableStateOf(utenteExistente?.idade?.toString().orEmpty())
    }
    var morada by remember(utenteExistente) { mutableStateOf(utenteExistente?.morada.orEmpty()) }
    var telefone by remember(utenteExistente) { mutableStateOf(utenteExistente?.telefone.orEmpty()) }
    var erro by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEdicao) "Detalhes / Editar Utente" else "Novo Utente",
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
            // Secção de Foto do Utente
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Foto do utente",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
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
            }

            OutlinedTextField(
                value = nome,
                onValueChange = {
                    nome = it
                    erro = null
                },
                label = { Text("Nome utente") },
                placeholder = { Text("Ex.: Sr. António Silva") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = idadeText,
                onValueChange = { input ->
                    idadeText = input.filter { it.isDigit() }.take(3)
                    erro = null
                },
                label = { Text("Idade") },
                placeholder = { Text("Ex.: 78") },
                leadingIcon = { Icon(Icons.Default.Cake, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = morada,
                onValueChange = {
                    morada = it
                    erro = null
                },
                label = { Text("Morada") },
                placeholder = { Text("Ex.: Rua da Estrela, 14, Covilhã") },
                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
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
                placeholder = { Text("+351 961 234 567") },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val idade = idadeText.toIntOrNull()
                    when {
                        nome.isBlank() -> erro = "Indique o nome do utente."
                        idade == null || idade <= 0 -> erro = "Indique uma idade válida."
                        morada.isBlank() -> erro = "Indique a morada."
                        telefone.isBlank() -> erro = "Indique o número de telefone."
                        else -> onGuardar(
                            utenteExistente?.id,
                            nome.trim(),
                            idade,
                            morada.trim(),
                            telefone.trim()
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
}

@Preview(name = "Novo Utente", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun NovoUtentePreview() {
    MoniMedTheme {
        CuidadorEditUtenteScreen(
            utenteExistente = null,
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}

@Preview(name = "Editar Utente", showSystemUi = true, device = Devices.PIXEL_7)
@Composable
private fun EditarUtentePreview() {
    MoniMedTheme {
        CuidadorEditUtenteScreen(
            utenteExistente = MockData.utentesIniciais.first(),
            onVoltar = {},
            onTirarFoto = {},
            onGuardar = { _, _, _, _, _ -> }
        )
    }
}
