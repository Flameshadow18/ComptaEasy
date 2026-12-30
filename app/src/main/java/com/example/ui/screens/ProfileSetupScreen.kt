package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyProfileEntity
import com.example.ui.components.CardSurface

@Composable
fun ProfileSetupScreen(
    initialProfile: CompanyProfileEntity,
    onCreateProfile: (CompanyProfileEntity) -> Unit,
    onSkipSetup: () -> Unit,
    onImportBackupJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    var companyName by remember { mutableStateOf(initialProfile.companyName) }
    var legalStatus by remember { mutableStateOf(initialProfile.legalStatus) }
    var siret by remember { mutableStateOf(initialProfile.siret) }
    var rcs by remember { mutableStateOf(initialProfile.rcs) }
    var vatNumber by remember { mutableStateOf(initialProfile.vatNumber) }
    var address by remember { mutableStateOf(initialProfile.address) }
    var postalCity by remember { mutableStateOf(initialProfile.postalCity) }
    var phone by remember { mutableStateOf(initialProfile.phone) }
    var email by remember { mutableStateOf(initialProfile.email) }
    var bankName by remember { mutableStateOf(initialProfile.bankName) }
    var bankAccountCode by remember { mutableStateOf(initialProfile.bankAccountCode.ifBlank { "512100" }) }
    var iban by remember { mutableStateOf(initialProfile.iban) }
    var bic by remember { mutableStateOf(initialProfile.bic) }
    var vatExempt by remember { mutableStateOf(initialProfile.vatExempt) }
    var paymentTermsText by remember { mutableStateOf(initialProfile.paymentTermsDays.toString()) }
    var invoiceFooter by remember { mutableStateOf(initialProfile.invoiceFooter) }
    var nameError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("onboarding_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Business,
                                            contentDescription = "ComptaEasy",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bienvenue sur ComptaEasy",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = "Accédez immédiatement ou configurez votre entreprise.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "100 % local sur votre appareil • Aucun compte requis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }

                            Button(
                                onClick = onSkipSetup,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("onboarding_skip_profile_button")
                            ) {
                                Text(
                                    text = "Continuer sans créer de compte",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = onImportBackupJson,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("onboarding_import_json_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Importer une sauvegarde JSON existante")
                            }
                        }
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Ou créez votre profil maintenant (facultatif)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vous pourrez également renseigner ou modifier ces coordonnées plus tard dans Paramètres.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = {
                                companyName = it
                                if (nameError != null && it.isNotBlank()) nameError = null
                            },
                            label = { Text("Raison sociale / Nom de l'entreprise") },
                            placeholder = { Text("Ex. Atelier Martin, Cabinet Dupont...") },
                            isError = nameError != null,
                            supportingText = nameError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_company_name_input")
                        )
                        OutlinedTextField(
                            value = legalStatus,
                            onValueChange = { legalStatus = it },
                            label = { Text("Forme juridique (facultatif)") },
                            placeholder = { Text("Ex. Micro-entreprise, EI, SASU, EURL...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_legal_status_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = siret,
                                onValueChange = { siret = it },
                                label = { Text("SIRET") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_siret_input")
                            )
                            OutlinedTextField(
                                value = rcs,
                                onValueChange = { rcs = it },
                                label = { Text("RCS") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_rcs_input")
                            )
                        }
                        OutlinedTextField(
                            value = vatNumber,
                            onValueChange = { vatNumber = it },
                            label = { Text("N° TVA intracommunautaire") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_vat_input")
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Adresse") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_address_input")
                        )
                        OutlinedTextField(
                            value = postalCity,
                            onValueChange = { postalCity = it },
                            label = { Text("Code postal & Ville") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_postal_city_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Téléphone") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_phone_input")
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("E-mail") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_email_input")
                            )
                        }
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Banque & facturation (facultatif)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = bankName,
                                onValueChange = { bankName = it },
                                label = { Text("Banque") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_bank_name_input")
                            )
                            OutlinedTextField(
                                value = bankAccountCode,
                                onValueChange = { bankAccountCode = it },
                                label = { Text("Compte PCG") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(124.dp)
                                    .testTag("onboarding_bank_account_input")
                            )
                        }
                        OutlinedTextField(
                            value = iban,
                            onValueChange = { iban = it },
                            label = { Text("IBAN") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_iban_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = bic,
                                onValueChange = { bic = it },
                                label = { Text("BIC") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_bic_input")
                            )
                            OutlinedTextField(
                                value = paymentTermsText,
                                onValueChange = { paymentTermsText = it },
                                label = { Text("Délai (jours)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(124.dp)
                                    .testTag("onboarding_payment_terms_input")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Franchise en base de TVA",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "TVA non applicable, art. 293 B du CGI",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = vatExempt,
                                onCheckedChange = { vatExempt = it },
                                modifier = Modifier.testTag("onboarding_vat_exempt_switch")
                            )
                        }
                        OutlinedTextField(
                            value = invoiceFooter,
                            onValueChange = { invoiceFooter = it },
                            label = { Text("Mentions légales de facturation") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_footer_input")
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val trimmedName = companyName.trim()
                        if (trimmedName.isEmpty()) {
                            nameError = "Saisissez un nom ou cliquez sur « Continuer sans créer de compte »."
                            return@Button
                        }
                        onCreateProfile(
                            CompanyProfileEntity(
                                id = 1,
                                companyName = trimmedName,
                                legalStatus = legalStatus.trim(),
                                siret = siret.trim(),
                                rcs = rcs.trim(),
                                vatNumber = vatNumber.trim(),
                                address = address.trim(),
                                postalCity = postalCity.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                bankName = bankName.trim(),
                                bankAccountCode = bankAccountCode.trim().ifBlank { "512100" },
                                iban = iban.trim(),
                                bic = bic.trim(),
                                vatExempt = vatExempt,
                                defaultVatRate = initialProfile.defaultVatRate,
                                paymentTermsDays = paymentTermsText.toIntOrNull()?.coerceIn(0, 365) ?: 30,
                                invoiceFooter = invoiceFooter.trim(),
                                logoUri = initialProfile.logoUri,
                                lastBackupMillis = initialProfile.lastBackupMillis
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_save_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Enregistrer mon profil et commencer")
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onSkipSetup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_skip_bottom_button")
                ) {
                    Text("Passer cette étape et entrer sans compte")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
