package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CompanyProfileEntity
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.formatDateTime
import java.io.File

@Composable
fun SettingsScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onPickLogo: () -> Unit = {},
    onExportBackupJson: () -> Unit = {},
    onImportBackupJson: () -> Unit = {},
    onExportWebApp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val p = state.profile
    var companyName by remember(p) { mutableStateOf(p.companyName) }
    var legalStatus by remember(p) { mutableStateOf(p.legalStatus) }
    var siret by remember(p) { mutableStateOf(p.siret) }
    var rcs by remember(p) { mutableStateOf(p.rcs) }
    var vatNumber by remember(p) { mutableStateOf(p.vatNumber) }
    var address by remember(p) { mutableStateOf(p.address) }
    var postalCity by remember(p) { mutableStateOf(p.postalCity) }
    var phone by remember(p) { mutableStateOf(p.phone) }
    var email by remember(p) { mutableStateOf(p.email) }
    var bankName by remember(p) { mutableStateOf(p.bankName) }
    var bankAccountCode by remember(p) { mutableStateOf(p.bankAccountCode) }
    var iban by remember(p) { mutableStateOf(p.iban) }
    var bic by remember(p) { mutableStateOf(p.bic) }
    var vatExempt by remember(p) { mutableStateOf(p.vatExempt) }
    var paymentTermsText by remember(p) { mutableStateOf(p.paymentTermsDays.toString()) }
    var invoiceFooter by remember(p) { mutableStateOf(p.invoiceFooter) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Paramètres",
                    subtitle = "Identité de l'entreprise, logo, sauvegarde et confidentialité"
                )
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Identité & Logo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val logoFile = remember(p.logoUri) {
                                p.logoUri.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                            }
                            if (logoFile != null) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = "Logo de l'entreprise",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Image,
                                            contentDescription = "Aucun logo",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = onPickLogo,
                                modifier = Modifier.testTag("settings_pick_logo_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Choisir un logo")
                            }
                        }
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it },
                            label = { Text("Raison sociale") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_company_name_input")
                        )
                        OutlinedTextField(
                            value = legalStatus,
                            onValueChange = { legalStatus = it },
                            label = { Text("Forme juridique") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                                    .testTag("settings_siret_input")
                            )
                            OutlinedTextField(
                                value = rcs,
                                onValueChange = { rcs = it },
                                label = { Text("RCS") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = vatNumber,
                            onValueChange = { vatNumber = it },
                            label = { Text("N° TVA intracommunautaire") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_vat_input")
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Adresse") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = postalCity,
                            onValueChange = { postalCity = it },
                            label = { Text("Code postal & Ville") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("E-mail") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Banque & Facturation",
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
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = bankAccountCode,
                                onValueChange = { bankAccountCode = it },
                                label = { Text("Compte PCG") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = iban,
                            onValueChange = { iban = it },
                            label = { Text("IBAN") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = paymentTermsText,
                                onValueChange = { paymentTermsText = it },
                                label = { Text("Délai (jours)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Franchise en base de TVA (art. 293 B)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = vatExempt,
                                onCheckedChange = { vatExempt = it },
                                modifier = Modifier.testTag("settings_vat_exempt_switch")
                            )
                        }
                        OutlinedTextField(
                            value = invoiceFooter,
                            onValueChange = { invoiceFooter = it },
                            label = { Text("Mentions légales de facturation") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val trimmedName = companyName.trim()
                                viewModel.saveProfile(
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
                                        defaultVatRate = p.defaultVatRate,
                                        paymentTermsDays = paymentTermsText.toIntOrNull()?.coerceIn(0, 365) ?: 30,
                                        invoiceFooter = invoiceFooter.trim(),
                                        logoUri = p.logoUri,
                                        lastBackupMillis = p.lastBackupMillis
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_save_profile_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enregistrer les coordonnées")
                        }
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Sauvegarde & restauration (JSON v2)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Exportez ou importez l'intégralité de vos données (paramètres, contacts, ventes, factures, achats, journal, banque, TVA et exercices) au format JSON compatible ComptaEasy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (p.lastBackupMillis > 0L) {
                            Surface(
                                color = StatusPaidBg,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Dernière sauvegarde : ${formatDateTime(p.lastBackupMillis)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = StatusPaid,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExportBackupJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_json_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Exporter JSON")
                            }
                            OutlinedButton(
                                onClick = onImportBackupJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_import_json_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Importer JSON")
                            }
                        }
                        OutlinedButton(
                            onClick = onExportWebApp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_export_web_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Exporter la version web (.html)")
                        }
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                stringResource(R.string.privacy_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            stringResource(R.string.privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Réinitialisation vierge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "Efface toutes les données locales (contacts, factures, achats, journal, relevés, TVA). Pensez à exporter une sauvegarde JSON avant.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_reset_blank_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Réinitialiser à zéro")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Tout effacer ?",
            message = "Toutes les écritures, factures, contacts et déclarations seront définitivement supprimés de cet appareil.",
            confirmLabel = "Tout réinitialiser",
            isDestructive = true,
            onConfirm = {
                viewModel.resetBlank()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}
