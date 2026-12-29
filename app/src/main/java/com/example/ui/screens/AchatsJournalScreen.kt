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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.round2
import com.example.data.local.ManualJournalDraftRow
import com.example.data.local.NO_VAT_ACCOUNTS
import com.example.data.local.PAYMENT_MODES
import com.example.data.local.PCG_CLASS6_ACCOUNTS
import com.example.data.local.PendingEntryEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.VAT_RATES
import com.example.data.local.resolvePcgName
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusSent
import com.example.ui.theme.StatusSentBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.formatDate
import com.example.util.formatEuro
import com.example.util.formatVatRate
import com.example.util.parseDoubleInput
import com.example.util.startOfTodayMillis
import kotlin.math.abs

private enum class AchatsTab(val label: String) {
    SAISIE("Saisie & journal"),
    PENDING("À valider"),
    VALIDATED("Validées")
}

private val JOURNAL_CODES = listOf(
    "OD" to "OD - Opérations Diverses",
    "VE" to "VE - Journal des Ventes",
    "AC" to "AC - Journal des Achats",
    "BQ" to "BQ - Journal de Banque",
    "AN" to "AN - À Nouveaux"
)

@Composable
fun AchatsJournalScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onExportPurchasesCsv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableStateOf(AchatsTab.SAISIE) }
    var search by remember { mutableStateOf("") }
    var cancelTarget by remember { mutableStateOf<PurchaseEntity?>(null) }

    val pendingList = remember(state.pendingEntries) {
        state.pendingEntries.filter { it.status == "pending_validation" }.sortedByDescending { it.dateMillis }
    }
    val validatedPending = remember(state.pendingEntries) {
        state.pendingEntries.filter { it.status == "validated" }.sortedByDescending { it.dateMillis }
    }
    val activePurchases by remember(state.purchases, search) {
        derivedStateOf {
            val q = search.trim().lowercase()
            state.purchases.filter { !it.cancelled }.filter { p ->
                q.isBlank() ||
                    p.supplier.lowercase().contains(q) ||
                    p.label.lowercase().contains(q) ||
                    p.accountCode.contains(q)
            }.sortedByDescending { it.dateMillis }
        }
    }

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
                    title = "Achats & Journal",
                    subtitle = "75 comptes PCG classe 6 et saisie en partie double",
                    action = {
                        OutlinedButton(
                            onClick = onExportPurchasesCsv,
                            modifier = Modifier.testTag("achats_export_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Exporter CSV", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }
                )
            }

            item {
                FilterChipRow(
                    items = AchatsTab.entries,
                    selected = tab,
                    label = { t ->
                        when (t) {
                            AchatsTab.SAISIE -> t.label
                            AchatsTab.PENDING -> "À valider (${pendingList.size})"
                            AchatsTab.VALIDATED -> "Validées (${validatedPending.size})"
                        }
                    },
                    onSelect = { tab = it },
                    tagPrefix = "achats_tab"
                )
            }

            when (tab) {
                AchatsTab.SAISIE -> {
                    item {
                        QuickPurchaseCard(
                            state = state,
                            viewModel = viewModel
                        )
                    }

                    item {
                        ManualJournalCard(
                            state = state,
                            viewModel = viewModel
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Historique des achats",
                            subtitle = "${activePurchases.size} dépense(s) enregistrée(s)"
                        )
                    }

                    item {
                        SearchField(
                            query = search,
                            onQueryChange = { search = it },
                            placeholder = "Fournisseur, libellé, compte…",
                            testTag = "achats_search_field"
                        )
                    }

                    if (activePurchases.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun achat enregistré",
                                message = "Utilisez la saisie assistée ci-dessus pour ajouter une dépense fournisseur.",
                                showIllustration = false
                            )
                        }
                    } else {
                        items(activePurchases, key = { it.id }) { p ->
                            PurchaseCardItem(
                                purchase = p,
                                customMap = state.customAccountMap,
                                bankName = state.profile.bankName,
                                onCancel = { cancelTarget = p }
                            )
                        }
                    }
                }

                AchatsTab.PENDING -> {
                    if (pendingList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune écriture en attente",
                                message = "Les écritures générées depuis Banque › Génération apparaîtront ici avant d'être comptabilisées."
                            )
                        }
                    } else {
                        items(pendingList, key = { it.id }) { entry ->
                            PendingEntryCard(
                                entry = entry,
                                customMap = state.customAccountMap,
                                bankName = state.profile.bankName,
                                onValidate = { viewModel.validatePendingEntry(entry) },
                                onReject = { viewModel.rejectPendingEntry(entry) }
                            )
                        }
                    }
                }

                AchatsTab.VALIDATED -> {
                    if (validatedPending.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune écriture validée depuis la banque",
                                message = "Les écritures bancaires validées seront listées ici.",
                                showIllustration = false
                            )
                        }
                    } else {
                        items(validatedPending, key = { it.id }) { entry ->
                            CardSurface(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                entry.accountCode,
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            StatusPill(
                                                text = "Validée",
                                                background = StatusPaidBg,
                                                foreground = StatusPaid
                                            )
                                        }
                                        Text(
                                            entry.supplier.ifBlank { entry.label },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${formatDate(entry.dateMillis)} • ${entry.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            formatEuro(entry.amountTtc),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        if (entry.vatAmount > 0.004) {
                                            Text(
                                                "TVA ${formatEuro(entry.vatAmount)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                color = StatusPaid
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    cancelTarget?.let { p ->
        ConfirmDialog(
            title = "Annuler l'achat chez ${p.supplier} ?",
            message = "Une écriture inverse de ${formatEuro(p.totalTtc)} sera passée au journal (contre-passation).",
            confirmLabel = "Annuler l'achat",
            isDestructive = true,
            onConfirm = {
                viewModel.cancelPurchase(p)
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickPurchaseCard(
    state: ComptaUiState,
    viewModel: ComptaViewModel
) {
    var dateMillis by remember { mutableStateOf(startOfTodayMillis()) }
    var supplier by remember { mutableStateOf("") }
    var accountCode by remember { mutableStateOf("606300") }
    var accountExpanded by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var refPiece by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf(PAYMENT_MODES.first()) }
    var modeExpanded by remember { mutableStateOf(false) }
    var amountHtText by remember { mutableStateOf("") }
    var vatRate by remember { mutableStateOf(20.0) }
    var vatExpanded by remember { mutableStateOf(false) }

    val noVat = accountCode in NO_VAT_ACCOUNTS || accountCode.startsWith("66") || accountCode.startsWith("67") || accountCode.startsWith("68") || accountCode.startsWith("69")
    val effectiveVatRate = if (noVat) 0.0 else vatRate
    val ht = parseDoubleInput(amountHtText) ?: 0.0
    val vatAmt = round2(ht * effectiveVatRate / 100.0)
    val ttc = round2(ht + vatAmt)

    val suppliers = remember(state.contacts) {
        state.contacts.filter { it.type == "Fournisseur" }.map { it.name }.sorted()
    }
    var supplierExpanded by remember { mutableStateOf(false) }

    CardSurface(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Saisie assistée d'achat (75 comptes PCG)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            DatePickerField(
                label = "Date de l'achat",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it },
                testTag = "purchase_date_field"
            )

            ExposedDropdownMenuBox(
                expanded = supplierExpanded && suppliers.isNotEmpty(),
                onExpandedChange = { if (suppliers.isNotEmpty()) supplierExpanded = it }
            ) {
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Fournisseur") },
                    placeholder = { Text("Nom du fournisseur") },
                    singleLine = true,
                    trailingIcon = if (suppliers.isNotEmpty()) {
                        { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierExpanded) }
                    } else null,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryEditable)
                        .fillMaxWidth()
                        .testTag("purchase_supplier_input")
                )
                ExposedDropdownMenu(
                    expanded = supplierExpanded && suppliers.isNotEmpty(),
                    onDismissRequest = { supplierExpanded = false }
                ) {
                    suppliers.filter { supplier.isBlank() || it.contains(supplier, ignoreCase = true) }
                        .take(15)
                        .forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    supplier = name
                                    supplierExpanded = false
                                }
                            )
                        }
                }
            }

            ExposedDropdownMenuBox(
                expanded = accountExpanded,
                onExpandedChange = { accountExpanded = it }
            ) {
                val selectedLabel = PCG_CLASS6_ACCOUNTS.firstOrNull { it.code == accountCode }
                    ?.let { "${it.code} - ${it.label}" } ?: accountCode
                OutlinedTextField(
                    value = selectedLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Compte PCG (classe 6)") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("purchase_account_field")
                )
                ExposedDropdownMenu(
                    expanded = accountExpanded,
                    onDismissRequest = { accountExpanded = false }
                ) {
                    PCG_CLASS6_ACCOUNTS.forEach { (code, name, _) ->
                        DropdownMenuItem(
                            text = { Text("$code - $name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                accountCode = code
                                if (code in NO_VAT_ACCOUNTS) vatRate = 0.0
                                accountExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amountHtText,
                    onValueChange = { amountHtText = it },
                    label = { Text("Montant HT (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("purchase_ht_input")
                )
                ExposedDropdownMenuBox(
                    expanded = vatExpanded && !noVat,
                    onExpandedChange = { if (!noVat) vatExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = formatVatRate(effectiveVatRate),
                        onValueChange = {},
                        readOnly = true,
                        enabled = !noVat,
                        label = { Text("Taux TVA") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vatExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("purchase_vat_field")
                    )
                    ExposedDropdownMenu(
                        expanded = vatExpanded && !noVat,
                        onDismissRequest = { vatExpanded = false }
                    ) {
                        VAT_RATES.forEach { r ->
                            DropdownMenuItem(
                                text = { Text(formatVatRate(r)) },
                                onClick = {
                                    vatRate = r
                                    vatExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = modeExpanded,
                    onExpandedChange = { modeExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = paymentMode,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Règlement") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("purchase_mode_field")
                    )
                    ExposedDropdownMenu(
                        expanded = modeExpanded,
                        onDismissRequest = { modeExpanded = false }
                    ) {
                        PAYMENT_MODES.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m) },
                                onClick = {
                                    paymentMode = m
                                    modeExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = refPiece,
                    onValueChange = { refPiece = it },
                    label = { Text("N° pièce") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("purchase_ref_input")
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Libellé de l'achat") },
                placeholder = { Text("Produits d'entretien, carburant…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_label_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "TVA déd. : ${formatEuro(vatAmt)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = StatusPaid
                    )
                    Text(
                        "Total TTC : ${formatEuro(ttc)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.savePurchase(
                        dateMillis = dateMillis,
                        supplier = supplier,
                        accountCode = accountCode,
                        label = label,
                        refPiece = refPiece,
                        paymentMode = paymentMode,
                        amountHt = ht,
                        vatRate = effectiveVatRate
                    ) {
                        supplier = ""
                        label = ""
                        refPiece = ""
                        amountHtText = ""
                    }
                },
                enabled = ht > 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_save_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Enregistrer & injecter au journal")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualJournalCard(
    state: ComptaUiState,
    viewModel: ComptaViewModel
) {
    var journalCode by remember { mutableStateOf("OD") }
    var codeExpanded by remember { mutableStateOf(false) }
    var dateMillis by remember { mutableStateOf(startOfTodayMillis()) }
    var pieceRef by remember { mutableStateOf("") }
    var nextRowId by remember { mutableLongStateOf(3L) }
    var rows by remember {
        mutableStateOf(
            listOf(
                ManualJournalDraftRow(id = 1L),
                ManualJournalDraftRow(id = 2L)
            )
        )
    }

    val totalDebit = round2(rows.sumOf { parseDoubleInput(it.debit) ?: 0.0 })
    val totalCredit = round2(rows.sumOf { parseDoubleInput(it.credit) ?: 0.0 })
    val isBalanced = totalDebit > 0.005 && abs(totalDebit - totalCredit) < 0.01

    CardSurface(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Saisie manuelle au journal (partie double)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = codeExpanded,
                    onExpandedChange = { codeExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    val currentLabel = JOURNAL_CODES.firstOrNull { it.first == journalCode }?.second ?: journalCode
                    OutlinedTextField(
                        value = currentLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Journal") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = codeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("journal_code_field")
                    )
                    ExposedDropdownMenu(
                        expanded = codeExpanded,
                        onDismissRequest = { codeExpanded = false }
                    ) {
                        JOURNAL_CODES.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    journalCode = code
                                    codeExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            DatePickerField(
                label = "Date d'opération",
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it },
                testTag = "journal_date_field"
            )

            OutlinedTextField(
                value = pieceRef,
                onValueChange = { pieceRef = it },
                label = { Text("Libellé général / pièce") },
                placeholder = { Text("OD paie, régularisation…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_piece_input")
            )

            rows.forEachIndexed { index, row ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Ligne ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rows.size > 2) {
                                IconButton(
                                    onClick = { rows = rows.filterNot { it.id == row.id } },
                                    modifier = Modifier.testTag("journal_remove_row_${row.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Supprimer la ligne",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = row.accountCode,
                                onValueChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(accountCode = v) else it }
                                },
                                label = { Text("Compte PCG") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("journal_row_account_${row.id}")
                            )
                            OutlinedTextField(
                                value = row.label,
                                onValueChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(label = v) else it }
                                },
                                label = { Text("Libellé") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("journal_row_label_${row.id}")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = row.debit,
                                onValueChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(debit = v) else it }
                                },
                                label = { Text("Débit (€)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("journal_row_debit_${row.id}")
                            )
                            OutlinedTextField(
                                value = row.credit,
                                onValueChange = { v ->
                                    rows = rows.map { if (it.id == row.id) it.copy(credit = v) else it }
                                },
                                label = { Text("Crédit (€)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("journal_row_credit_${row.id}")
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    rows = rows + ManualJournalDraftRow(id = nextRowId++)
                },
                modifier = Modifier.testTag("journal_add_row_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ajouter une ligne")
            }

            Surface(
                color = if (isBalanced) StatusPaidBg else if (totalDebit == 0.0 && totalCredit == 0.0) MaterialTheme.colorScheme.surfaceVariant else StatusOverdueBg,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isBalanced) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isBalanced) StatusPaid else StatusPending,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isBalanced) "Équilibrée" else "Écart ${formatEuro(abs(totalDebit - totalCredit))}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isBalanced) StatusPaid else StatusPending
                        )
                    }
                    Text(
                        text = "D ${formatEuro(totalDebit)} / C ${formatEuro(totalCredit)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        pieceRef = ""
                        rows = listOf(
                            ManualJournalDraftRow(id = nextRowId++),
                            ManualJournalDraftRow(id = nextRowId++)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("journal_reset_button")
                ) {
                    Text("Effacer")
                }
                Button(
                    onClick = {
                        viewModel.saveManualJournal(journalCode, dateMillis, pieceRef, rows) {
                            pieceRef = ""
                            rows = listOf(
                                ManualJournalDraftRow(id = nextRowId++),
                                ManualJournalDraftRow(id = nextRowId++)
                            )
                        }
                    },
                    enabled = isBalanced,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("journal_save_button")
                ) {
                    Text("Comptabiliser")
                }
            }
        }
    }
}

@Composable
private fun PurchaseCardItem(
    purchase: PurchaseEntity,
    customMap: Map<String, String>,
    bankName: String,
    onCancel: () -> Unit
) {
    CardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("purchase_card_${purchase.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            purchase.accountCode,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (purchase.reconciled) {
                            StatusPill("Rapproché", StatusPaidBg, StatusPaid)
                        } else {
                            StatusPill("À rapprocher", StatusPendingBg, StatusPending)
                        }
                    }
                    Text(
                        purchase.supplier,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        purchase.label.ifBlank { resolvePcgName(purchase.accountCode, bankName, customMap) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatEuro(purchase.totalTtc),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        "HT ${formatEuro(purchase.amountHt)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${formatDate(purchase.dateMillis)} • ${purchase.paymentMode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!purchase.reconciled && !purchase.fromBankAuto) {
                    TextButton(
                        onClick = onCancel,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("purchase_cancel_${purchase.id}")
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Annuler")
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingEntryCard(
    entry: PendingEntryEntity,
    customMap: Map<String, String>,
    bankName: String,
    onValidate: () -> Unit,
    onReject: () -> Unit
) {
    val confBg = when (entry.confidence) {
        "high" -> StatusPaidBg
        "medium" -> StatusSentBg
        else -> StatusPendingBg
    }
    val confFg = when (entry.confidence) {
        "high" -> StatusPaid
        "medium" -> StatusSent
        else -> StatusPending
    }
    val confLabel = when (entry.confidence) {
        "high" -> "Reconnu"
        "medium" -> "Probable"
        else -> "À vérifier"
    }

    CardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_card_${entry.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(confLabel, confBg, confFg)
                        Text(
                            entry.accountCode,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        entry.supplier.ifBlank { entry.label },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        resolvePcgName(entry.accountCode, bankName, customMap),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Relevé ${formatDate(entry.bankDateMillis)} : ${entry.bankLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.note.isNotBlank()) {
                        Text(
                            entry.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusPending
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatEuro(entry.amountTtc),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (entry.vatAmount > 0.004) {
                        Text(
                            "TVA ${formatEuro(entry.vatAmount)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = StatusPaid
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pending_reject_${entry.id}")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rejeter")
                }
                Button(
                    onClick = onValidate,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("pending_validate_${entry.id}")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Valider")
                }
            }
        }
    }
}
