package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.accounting.round2
import com.example.data.local.CLEANING_PRESETS
import com.example.data.local.OPERATION_NATURES
import com.example.data.local.RecurringFreq
import com.example.data.local.SalesDocEntity
import com.example.data.local.SalesDocLineEntity
import com.example.data.local.SalesDocType
import com.example.data.local.SalesDocWithLines
import com.example.data.local.VAT_RATES
import com.example.data.local.frVatFromSiretOrSiren
import com.example.data.local.validateLegalVat
import com.example.ui.components.CardSurface
import com.example.ui.components.DatePickerField
import com.example.ui.components.FilterChipRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.Formatters

private data class DraftLineItem(
    val isText: Boolean = false,
    val articleId: Long? = null,
    val description: String = "",
    val qty: String = "1",
    val unit: String = "forfait",
    val unitPriceHt: String = "",
    val discountPct: String = "0",
    val vatRate: Double = 20.0
) {
    fun lineHt(showDiscount: Boolean): Double {
        if (isText) return 0.0
        val q = Formatters.parseDoubleInput(qty).coerceAtLeast(0.0)
        val p = Formatters.parseDoubleInput(unitPriceHt).coerceAtLeast(0.0)
        val d = if (showDiscount) Formatters.parseDoubleInput(discountPct).coerceIn(0.0, 100.0) else 0.0
        return round2(q * p * (1.0 - d / 100.0))
    }

    fun lineVat(showDiscount: Boolean): Double {
        if (isText) return 0.0
        return round2(lineHt(showDiscount) * vatRate / 100.0)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesDocEditorScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    docType: SalesDocType,
    directInvoice: Boolean = false,
    existing: SalesDocWithLines? = null,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDone() }

    val activeClients = remember(state.contacts) {
        state.contacts.filter { it.type == "CLIENT" && (it.active || it.id == existing?.doc?.contactId) }
            .sortedBy { it.name.lowercase() }
    }
    val initialClientId = existing?.doc?.contactId ?: activeClients.firstOrNull()?.id ?: 0L
    val initialClient = activeClients.firstOrNull { it.id == initialClientId }

    var selectedClientId by remember { mutableStateOf(initialClientId) }
    var clientMenuOpen by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(existing?.doc?.title ?: "") }
    var number by remember { mutableStateOf(existing?.doc?.number ?: "") }
    var dateMillis by remember { mutableStateOf(existing?.doc?.dateMillis ?: Formatters.startOfTodayMillis()) }
    var secondaryDateMillis by remember {
        mutableStateOf(
            existing?.doc?.secondaryDateMillis ?: Formatters.addDaysMillis(
                dateMillis,
                initialClient?.paymentDelay ?: state.profile.paymentTermsDays
            )
        )
    }
    var clientSiren by remember { mutableStateOf(existing?.doc?.clientSiren ?: initialClient?.siren.orEmpty()) }
    var clientVat by remember { mutableStateOf(existing?.doc?.clientVat ?: initialClient?.vat.orEmpty()) }
    var nature by remember { mutableStateOf(existing?.doc?.operationNature ?: OPERATION_NATURES.first()) }
    var notes by remember { mutableStateOf(existing?.doc?.notes ?: "") }
    var showDiscount by remember {
        mutableStateOf(existing?.sortedLines?.any { it.discountPct > 0.0 } == true)
    }
    var isRecurring by remember { mutableStateOf(false) }
    var recurringFreq by remember { mutableStateOf(RecurringFreq.MENSUELLE) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val defaultVat = if (state.profile.vatExempt) 0.0 else state.profile.defaultVatRate
    val lines = remember {
        mutableStateListOf<DraftLineItem>().apply {
            if (existing != null && existing.sortedLines.isNotEmpty()) {
                existing.sortedLines.forEach { l ->
                    add(
                        DraftLineItem(
                            isText = l.isText,
                            articleId = l.articleId,
                            description = l.description,
                            qty = Formatters.formatPlainDecimal(l.quantity),
                            unit = l.unit.ifBlank { "forfait" },
                            unitPriceHt = if (l.unitPriceHt > 0) Formatters.formatPlainDecimal(l.unitPriceHt) else "",
                            discountPct = Formatters.formatPlainDecimal(l.discountPct),
                            vatRate = l.vatRate
                        )
                    )
                }
            } else {
                add(DraftLineItem(description = "PRESTATION DE NETTOYAGE", qty = "1", vatRate = defaultVat))
            }
        }
    }

    val totalHt = round2(lines.sumOf { it.lineHt(showDiscount) })
    val totalVat = round2(lines.sumOf { it.lineVat(showDiscount) })
    val totalTtc = round2(totalHt + totalVat)

    val saveLabel = when {
        directInvoice -> "Comptabiliser"
        else -> "Enregistrer"
    }

    val currentClient = activeClients.firstOrNull { it.id == selectedClientId }

    fun submit() {
        val client = currentClient
        if (selectedClientId == 0L || client == null) {
            errorMsg = "Créez et sélectionnez d'abord un client dans Contacts."
            return
        }
        val pricedLines = lines.filter { !it.isText && Formatters.parseDoubleInput(it.qty) > 0 && Formatters.parseDoubleInput(it.unitPriceHt) > 0 }
        if (pricedLines.isEmpty()) {
            errorMsg = "Ajoutez au moins une ligne chiffrée (quantité et prix HT > 0)."
            return
        }
        if (lines.any { it.description.trim().isEmpty() }) {
            errorMsg = "Chaque ligne doit avoir une désignation."
            return
        }
        val cleanSiren = clientSiren.replace("\\s".toRegex(), "").take(9)
        if (cleanSiren.isNotEmpty() && !cleanSiren.matches("^\\d{9}$".toRegex())) {
            errorMsg = "Le SIREN client doit comporter 9 chiffres."
            return
        }
        val cleanVat = clientVat.replace("\\s".toRegex(), "").uppercase()
        val vatErr = validateLegalVat(cleanVat, cleanSiren)
        if (vatErr != null) {
            errorMsg = vatErr
            return
        }

        val docLines = lines.mapIndexed { idx, l ->
            SalesDocLineEntity(
                docId = existing?.doc?.id ?: 0L,
                sortOrder = idx,
                isText = l.isText,
                articleId = l.articleId,
                description = l.description.trim(),
                quantity = if (l.isText) 0.0 else Formatters.parseDoubleInput(l.qty),
                unit = l.unit.trim().ifBlank { "forfait" },
                unitPriceHt = if (l.isText) 0.0 else Formatters.parseDoubleInput(l.unitPriceHt),
                discountPct = if (l.isText || !showDiscount) 0.0 else Formatters.parseDoubleInput(l.discountPct).coerceIn(0.0, 100.0),
                vatRate = if (l.isText) 0.0 else l.vatRate
            )
        }

        if (directInvoice) {
            viewModel.createDirectInvoice(
                contact = client.copy(siren = cleanSiren, vat = cleanVat),
                title = title.trim(),
                dateMillis = dateMillis,
                dueDateMillis = secondaryDateMillis.coerceAtLeast(dateMillis),
                operationNature = nature,
                notes = notes.trim(),
                lines = docLines,
                createRecurringFreq = if (isRecurring) recurringFreq else null,
                onDone = onDone
            )
        } else {
            val status = existing?.doc?.status ?: when (docType) {
                SalesDocType.BL -> "a_livrer"
                SalesDocType.FACTURE_BROUILLON -> "brouillon"
                else -> "en_cours"
            }
            val docEntity = SalesDocEntity(
                id = existing?.doc?.id ?: 0L,
                type = docType.name,
                number = number.trim(),
                status = status,
                dateMillis = dateMillis,
                secondaryDateMillis = secondaryDateMillis,
                contactId = selectedClientId,
                clientName = client.name,
                clientAddress = client.fullAddress,
                title = title.trim(),
                notes = notes.trim(),
                clientSiren = cleanSiren,
                clientVat = cleanVat,
                operationNature = nature,
                subtotalHt = totalHt,
                vatAmount = totalVat,
                totalTtc = totalTtc,
                sourceDocId = existing?.doc?.sourceDocId,
                recurringId = existing?.doc?.recurringId,
                linkedInvoiceNumber = existing?.doc?.linkedInvoiceNumber.orEmpty()
            )
            viewModel.saveSalesDoc(
                doc = docEntity,
                lines = docLines,
                onDone = onDone
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            directInvoice -> "Nouvelle facture"
                            existing != null -> "${docType.label} ${existing.doc.number}"
                            else -> "Nouveau ${docType.label.lowercase()}"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { submit() },
                        modifier = Modifier.testTag("sales_doc_save_btn")
                    ) {
                        Text(saveLabel, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .widthIn(max = 800.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            errorMsg?.let { msg ->
                StatusPill(text = msg, background = StatusOverdueBg, foreground = StatusOverdue, modifier = Modifier.fillMaxWidth())
            }

            CardSurface(modifier = Modifier.fillMaxWidth()) {
                Text("Client & En-tête", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.foundation.layout.Box {
                    OutlinedTextField(
                        value = currentClient?.name ?: "— Choisir un client —",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Client *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { clientMenuOpen = true }
                            .testTag("sales_doc_client_picker")
                    )
                    DropdownMenu(
                        expanded = clientMenuOpen,
                        onDismissRequest = { clientMenuOpen = false }
                    ) {
                        activeClients.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    selectedClientId = c.id
                                    clientSiren = c.siren
                                    clientVat = c.vat
                                    secondaryDateMillis = Formatters.addDaysMillis(dateMillis, c.paymentDelay)
                                    clientMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Objet / Titre (facultatif)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (!directInvoice && docType != SalesDocType.FACTURE_BROUILLON) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it },
                        label = { Text("Numéro (auto si vide)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        label = "Date",
                        dateMillis = dateMillis,
                        onDateSelected = { dateMillis = it },
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        label = when {
                            directInvoice || docType == SalesDocType.FACTURE_BROUILLON -> "Échéance"
                            docType == SalesDocType.DEVIS -> "Validité"
                            else -> "Livraison"
                        },
                        dateMillis = secondaryDateMillis,
                        onDateSelected = { secondaryDateMillis = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CardSurface(modifier = Modifier.fillMaxWidth()) {
                Text("Mentions légales client", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = clientSiren,
                        onValueChange = { clientSiren = it },
                        label = { Text("SIREN client") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = clientVat,
                        onValueChange = { clientVat = it },
                        label = { Text("TVA client") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true
                    )
                    IconButton(onClick = {
                        val v = frVatFromSiretOrSiren(clientSiren)
                        if (v.isNotBlank()) clientVat = v
                    }) {
                        Icon(Icons.Outlined.Calculate, contentDescription = "Calculer TVA client")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FilterChipRow(
                    items = OPERATION_NATURES,
                    selected = nature,
                    label = { it },
                    onSelect = { nature = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lignes (${lines.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remise %", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(checked = showDiscount, onCheckedChange = { showDiscount = it })
                }
            }

            lines.forEachIndexed { idx, line ->
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (line.isText) {
                            StatusPill(
                                text = "Désignation des tâches (texte seul)",
                                background = StatusPendingBg,
                                foreground = StatusPending
                            )
                        } else {
                            Text("Ligne #${idx + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val tmp = lines[idx - 1]
                                        lines[idx - 1] = lines[idx]
                                        lines[idx] = tmp
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Monter la ligne")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < lines.lastIndex) {
                                        val tmp = lines[idx + 1]
                                        lines[idx + 1] = lines[idx]
                                        lines[idx] = tmp
                                    }
                                },
                                enabled = idx < lines.lastIndex
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descendre la ligne")
                            }
                            IconButton(
                                onClick = { if (lines.size > 1) lines.removeAt(idx) },
                                enabled = lines.size > 1
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Supprimer la ligne", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = line.description,
                        onValueChange = { lines[idx] = line.copy(description = it) },
                        label = { Text(if (line.isText) "Texte descriptif" else "Désignation *") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = if (line.isText) 3 else 1
                    )
                    if (!line.isText) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = line.qty,
                                onValueChange = { lines[idx] = line.copy(qty = it) },
                                label = { Text("Qté") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = line.unitPriceHt,
                                onValueChange = { lines[idx] = line.copy(unitPriceHt = it) },
                                label = { Text("PU HT (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.4f),
                                singleLine = true
                            )
                            if (showDiscount) {
                                OutlinedTextField(
                                    value = line.discountPct,
                                    onValueChange = { lines[idx] = line.copy(discountPct = it) },
                                    label = { Text("Rem.%") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChipRow(
                                items = VAT_RATES,
                                selected = line.vatRate,
                                label = { Formatters.formatVatRate(it) },
                                onSelect = { lines[idx] = line.copy(vatRate = it) },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatEuro(line.lineHt(showDiscount)),
                                style = MonoAmountStyle
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { lines.add(DraftLineItem(vatRate = defaultVat)) },
                    modifier = Modifier.testTag("sales_doc_add_line_btn")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ligne")
                }
                OutlinedButton(
                    onClick = { lines.add(DraftLineItem(isText = true)) },
                    modifier = Modifier.testTag("sales_doc_add_text_btn")
                ) {
                    Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Texte seul")
                }
            }

            if (CLEANING_PRESETS.isNotEmpty()) {
                FilterChipRow(
                    items = CLEANING_PRESETS.take(6),
                    selected = "",
                    label = { "+ ${it.take(22)}" },
                    onSelect = { preset ->
                        lines.add(DraftLineItem(description = preset, qty = "1", vatRate = defaultVat))
                    }
                )
            }

            if (directInvoice || docType == SalesDocType.FACTURE_BROUILLON) {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rendre récurrente", fontWeight = FontWeight.SemiBold)
                        Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                    }
                    if (isRecurring) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FilterChipRow(
                            items = RecurringFreq.entries,
                            selected = recurringFreq,
                            label = { it.label },
                            onSelect = { recurringFreq = it }
                        )
                    }
                }
            }

            if (!directInvoice) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes imprimées sur le document") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }

            CardSurface(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total HT", style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.formatEuro(totalHt), style = MonoAmountStyle)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total TVA", style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.formatEuro(totalVat), style = MonoAmountStyle)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total TTC", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        Formatters.formatEuro(totalTtc),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = { submit() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sales_doc_submit_btn")
            ) {
                Text(saveLabel)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
