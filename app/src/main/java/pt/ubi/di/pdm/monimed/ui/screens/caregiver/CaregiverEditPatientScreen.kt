package pt.ubi.di.pdm.monimed.ui.screens.caregiver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.sync.normalizePortuguesePhone
import pt.ubi.di.pdm.monimed.ui.components.digitsOnlyTransformation
import pt.ubi.di.pdm.monimed.ui.components.moniMedSafeContentInsets
import pt.ubi.di.pdm.monimed.ui.components.moniMedTopBarInsets
import pt.ubi.di.pdm.monimed.ui.model.PreviewFixtures
import pt.ubi.di.pdm.monimed.ui.state.PatientUi
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Caregiver form for adding or editing a dependent patient.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverEditPatientScreen(
    onSave: (name: String, age: Int, address: String, phone: String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    existingPatient: PatientUi? = null
) {
    val isEditing = existingPatient != null

    key(existingPatient?.id) {
        val nameState = rememberTextFieldState(existingPatient?.name.orEmpty())
        val ageState = rememberTextFieldState(
            existingPatient?.age?.takeIf { it > 0 }?.toString().orEmpty()
        )
        val addressState = rememberTextFieldState(existingPatient?.address.orEmpty())
        val phoneState = rememberTextFieldState(existingPatient?.phone.orEmpty())

        val phoneText = phoneState.text.toString()
        val normalizedPhone = normalizePortuguesePhone(phoneText)
        val isPhoneValid = normalizedPhone != null
        val isPhoneInvalid = phoneText.isNotBlank() && !isPhoneValid

        val age = ageState.text.toString().toIntOrNull()
        val canSave = nameState.text.isNotBlank() &&
            age != null &&
            age in 1..130 &&
            addressState.text.isNotBlank() &&
            isPhoneValid

        fun submit() {
            val resolvedAge = age ?: return
            if (!canSave) return
            onSave(
                nameState.text.toString().trim(),
                resolvedAge,
                addressState.text.toString().trim(),
                phoneState.text.toString().trim()
            )
        }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = moniMedSafeContentInsets,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(
                                if (isEditing) R.string.edit_patient_title_edit else R.string.edit_patient_title_new
                            )
                        )
                    },
                    windowInsets = moniMedTopBarInsets,
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    state = nameState,
                    label = { Text(stringResource(R.string.label_full_name)) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    state = ageState,
                    label = { Text(stringResource(R.string.edit_patient_age_label)) },
                    leadingIcon = { Icon(Icons.Default.Cake, contentDescription = null) },
                    inputTransformation = digitsOnlyTransformation(maxLength = 3),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    state = addressState,
                    label = { Text(stringResource(R.string.edit_patient_address_label)) },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    state = phoneState,
                    label = { Text(stringResource(R.string.label_phone)) },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    isError = isPhoneInvalid,
                    supportingText = {
                        if (isPhoneInvalid) {
                            Text(stringResource(R.string.auth_error_invalid_phone_format))
                        } else {
                            Text(stringResource(R.string.phone_pt_hint))
                        }
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { performDefaultAction ->
                        submit()
                        performDefaultAction()
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = ::submit,
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.action_save_changes else R.string.edit_patient_add_button
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverEditPatientScreenPreview() {
    MoniMedTheme {
        CaregiverEditPatientScreen(
            existingPatient = PreviewFixtures.patients.first(),
            onSave = { _, _, _, _ -> },
            onNavigateBack = {}
        )
    }
}
