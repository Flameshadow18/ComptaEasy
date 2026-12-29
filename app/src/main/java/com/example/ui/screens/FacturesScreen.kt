package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.round2
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceFull
import com.example.data.local.InvoicePaymentEntity
import com.example.data.local.PAYMENT_MODES
import com.example.data.local.RecurringFreq
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiCard
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDraft
import com.example.ui.theme.StatusDraftBg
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
import com.example.util.daysDelayFrom
import com.example.util.formatDate
import com.example.util.formatEuro
import com.example.util.formatPlainDecimal
import com.example.util.parseDoubleInput
import com.example.util.startOfTodayMillis
import kotlin.math.abs

private enum class InvoiceSendFilter(val label: String) {
    ALL("Toutes"),
    SENT("Envoyées"),
    UNSENT("Non envoyées")
}

@Composable
fun FacturesScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    initialClientFilterId: Long? = null,
    onClearClientFilter: () -> Unit = {},
    onNewInvoice: () -> Unit = {},
    onExportCsv: () -> Unit = {},
    onNavigateRelances: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(InvoiceSendFilter.ALL) }
    var search by remember { mutableStateOf("") }
    var clientFilterId by remember(initialClientFilterId) { mutableStateOf(initialClientFilterId) }

    var paymentTarget by remember { mutableStateOf<InvoiceFull?>(null) }
    var historyTarget by remember { mutableStateOf<InvoiceFull?>(null) }
    var cancelTarget by remember { mutableStateOf<InvoiceFull?>(null) }

    val allActive = state.activeInvoices
    val sentCount = remember(allActive) { allActive.count { it.invoice.sent } }
    val unsentCount = allActive.size - sentCount

    val filteredInvoices by remember(allActive, filter, search, clientFilterId) {
        derivedStateOf {
            val q = search.trim().lowercase()
            allActive.filter { full ->
                val inv = full.invoice
                val matchClient = clientFilterId == null || inv.contactId == clientFilterId
                val matchSent = when (filter) {
                    InvoiceSendFilter.ALL -> true
                    InvoiceSendFilter.SENT -> inv.sent
                    InvoiceSendFilter.UNSENT -> !inv.sent
                }
                val matchQuery = q.isBlank() ||
                    inv.number.lowercase().contains(q) ||
                    inv.clientName.lowercase().contains(q) ||
                    inv.title.lowercase().contains(q)
                matchClient && matchSent && matchQuery
            }.sortedByDescending { it.invoice.dateMillis }
        }
    }

    val totalTtc = remember(filteredInvoices) { round2(filteredInvoices.sumOf { it.invoice.totalTtc }) }
    val totalDue = remember(filteredInvoices) { round2(filteredInvoices.sumOf { it.invoice.remainingDue }) }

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
                    title = "Factures comptabilisées",
                    subtitle = "Suivi des règlements, envois et annulations",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onExportCsv,
                                modifier = Modifier.testTag("factures_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "Exporter CSV", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CSV")
                            }
                            Button(
                                onClick = onNewInvoice,
                                modifier = Modifier.testTag("factures_new_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Nouveau")
                            }
                        }
                    }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        label = "Total TTC filtré",
                        value = formatEuro(totalTtc),
                        subtitle = "${filteredInvoices.size} facture(s)",
                        icon = Icons.Default.ReceiptLong,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Reste à encaisser",
                        value = formatEuro(totalDue),
                        subtitle = if (state.overdueInvoices.isNotEmpty()) "${state.overdueInvoices.size} en retard" else "Aucun retard",
                        accentColor = if (totalDue > 0.005) StatusPending else StatusPaid,
                        icon = Icons.Default.Payments,
                        onClick = if (state.overdueInvoices.isNotEmpty()) onNavigateRelances else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (clientFilterId != null) {
                item {
                    val cname = state.contactName(clientFilterId ?: 0L)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Filtre client : $cname",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    clientFilterId = null
                                    onClearClientFilter()
                                },
                                modifier = Modifier.testTag("factures_clear_client_filter")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Retirer le filtre client",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                SearchField(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "N° facture, client, titre…",
                    testTag = "factures_search_field"
                )
            }

            item {
                FilterChipRow(
                    items = InvoiceSendFilter.entries,
                    selected = filter,
                    label = { f ->
                        when (f) {
                            InvoiceSendFilter.ALL -> "Toutes (${allActive.size})"
                            InvoiceSendFilter.SENT -> "Envoyées ($sentCount)"
                            InvoiceSendFilter.UNSENT -> "Non envoyées ($unsentCount)"
                        }
                    },
                    onSelect = { filter = it },
                    tagPrefix = "factures_filter"
                )
            }

            if (filteredInvoices.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Aucune facture comptabilisée",
                        message = if (allActive.isEmpty()) {
                            "Créez votre première facture ou comptabilisez un brouillon depuis Ventes."
                        } else {
                            "Aucune facture ne correspond aux filtres sélectionnés."
                        },
                        actionLabel = if (allActive.isEmpty()) "Créer une facture" else null,
                        actionTag = "factures_empty_create_button",
                        onAction = if (allActive.isEmpty()) onNewInvoice else null
                    )
                }
            } else {
                items(filteredInvoices, key = { it.invoice.id }) { full ->
                    InvoiceCardItem(
                        full = full,
                        onOpenPayment = { paymentTarget = full },
                        onOpenHistory = { historyTarget = full },
                        onToggleSent = { viewModel.toggleInvoiceSent(full.invoice) },
                        onSharePdf = { viewModel.shareInvoicePdf(context, full) },
                        onEmail = {
                            val inv = full.invoice
                            val companyShort = state.profile.companyName.split(" - ").firstOrNull()?.trim().orEmpty()
                                .ifBlank { state.profile.companyName }
                            val subject = "Facture N° ${inv.number} - $companyShort"
                            val body = "Bonjour Madame, Monsieur,\n\n" +
                                "Veuillez trouver ci-joint notre facture N° ${inv.number} d'un montant de ${formatEuro(inv.totalTtc)} TTC, " +
                                "à régler avant le ${formatDate(inv.dueDateMillis)}.\n\n" +
                                "En vous en souhaitant bonne réception.\n\n" +
                                "Cordialement,\n${state.profile.companyName}"
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:${Uri.encode(inv.clientEmail.trim())}")
                                putExtra(Intent.EXTRA_SUBJECT, subject)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { viewModel.emit("Aucune application e-mail disponible.") }
                        },
                        onMakeRecurring = {
                            viewModel.makeRecurringFromInvoice(full, RecurringFreq.MENSUELLE)
                        },
                        onRelance = onNavigateRelances,
                        onCancel = { cancelTarget = full }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    paymentTarget?.let { target ->
        PaymentModalDialog(
            invFull = target,
            allInvoices = state.invoices,
            defaultBankCode = state.profile.bankAccountCode.ifBlank { "512000" },
            defaultBankName = state.profile.bankName.ifBlank { "Banque" },
            onDismiss = { paymentTarget = null },
            onSave = { dateMillis, amount, mode, reference, bankCode ->
                viewModel.registerPayment(
                    invoice = target.invoice,
                    dateMillis = dateMillis,
                    amount = amount,
                    mode = mode,
                    reference = reference,
                    bankCode = bankCode
                ) { paymentTarget = null }
            }
        )
    }

    historyTarget?.let { target ->
        val freshTarget = state.invoices.find { it.invoice.id == target.invoice.id } ?: target
        PaymentHistoryDialog(
            invFull = freshTarget,
            onDismiss = { historyTarget = null },
            onCancelPayment = { pay -> viewModel.cancelPayment(freshTarget.invoice, pay) }
        )
    }

    cancelTarget?.let { target ->
        ConfirmDialog(
            title = "Annuler la facture ${target.invoice.number} ?",
            message = "Des écritures inverses seront passées au journal et le numéro ${target.invoice.number} restera réservé. Cette action est irréversible.",
            confirmLabel = "Annuler la facture",
            isDestructive = true,
            onConfirm = {
                viewModel.cancelInvoice(target)
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

@Composable
private fun InvoiceCardItem(
    full: InvoiceFull,
    onOpenPayment: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleSent: () -> Unit,
    onSharePdf: () -> Unit,
    onEmail: () -> Unit,
    onMakeRecurring: () -> Unit,
    onRelance: () -> Unit,
    onCancel: () -> Unit
) {
    val inv = full.invoice
    val settled = inv.isSettled
    val delay = if (settled) 0 else daysDelayFrom(inv.dueDateMillis)
    var menuExpanded by remember { mutableStateOf(false) }

    CardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invoice_card_${inv.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = inv.number,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            text = if (inv.sent) "Envoyée" else "Non envoyée",
                            background = if (inv.sent) StatusSentBg else StatusDraftBg,
                            foreground = if (inv.sent) StatusSent else StatusDraft
                        )
                    }
                    Text(
                        text = inv.clientName.ifBlank { "Client inconnu" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (inv.title.isNotBlank()) {
                        Text(
                            text = inv.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("invoice_menu_${inv.id}")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Actions facture")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (!settled) {
                            DropdownMenuItem(
                                text = { Text("Saisir un règlement") },
                                leadingIcon = { Icon(Icons.Default.Payments, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenPayment()
                                }
                            )
                        }
                        if (full.activePayments.isNotEmpty() || inv.amountPaid > 0.005) {
                            DropdownMenuItem(
                                text = { Text("Règlements (${full.activePayments.size})") },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenHistory()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Partager le PDF") },
                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSharePdf()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Envoyer par e-mail") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEmail()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (inv.sent) "Marquer non envoyée" else "Marquer envoyée") },
                            leadingIcon = {
                                Icon(
                                    if (inv.sent) Icons.AutoMirrored.Filled.Send else Icons.Default.MarkEmailRead,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleSent()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rendre récurrente (mensuelle)") },
                            leadingIcon = { Icon(Icons.Default.Autorenew, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMakeRecurring()
                            }
                        )
                        if (!settled && delay > 0) {
                            DropdownMenuItem(
                                text = { Text("Relancer le client") },
                                leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRelance()
                                }
                            )
                        }
                        if (inv.amountPaid < 0.005) {
                            DropdownMenuItem(
                                text = { Text("Annuler la facture", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Cancel,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCancel()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Émise : ${formatDate(inv.dateMillis)}  •  Échéance : ${formatDate(inv.dueDateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        settled -> StatusPill(
                            text = "Réglée",
                            background = StatusPaidBg,
                            foreground = StatusPaid
                        )
                        delay > 0 -> StatusPill(
                            text = "Retard $delay j",
                            background = StatusOverdueBg,
                            foreground = StatusOverdue
                        )
                        else -> StatusPill(
                            text = "À échoir (${-delay} j)",
                            background = StatusPendingBg,
                            foreground = StatusPending
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatEuro(inv.totalTtc),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (settled) {
                            "Payé : ${formatEuro(inv.amountPaid)}"
                        } else {
                            "Dû : ${formatEuro(inv.remainingDue)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (settled) StatusPaid else StatusPending
                    )
                }
            }

            if (!settled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSharePdf,
                        modifier = Modifier.testTag("invoice_pdf_btn_${inv.id}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = onOpenPayment,
                        modifier = Modifier.testTag("invoice_pay_btn_${inv.id}")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Régler")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentModalDialog(
    invFull: InvoiceFull,
    allInvoices: List<InvoiceFull>,
    defaultBankCode: String,
    defaultBankName: String,
    onDismiss: () -> Unit,
    onSave: (Long, Double, String, String, String) -> Unit
) {
    val inv = invFull.invoice
    var dateMillis by remember { mutableStateOf(startOfTodayMillis()) }
    var amountText by remember { mutableStateOf(formatPlainDecimal(inv.remainingDue)) }
    var mode by remember { mutableStateOf(PAYMENT_MODES.first()) }
    var modeExpanded by remember { mutableStateOf(false) }
    var bankCode by remember { mutableStateOf(defaultBankCode) }
    var bankExpanded by remember { mutableStateOf(false) }
    var reference by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val banks = remember(defaultBankCode, defaultBankName) {
        listOf(
            defaultBankCode to "$defaultBankName ($defaultBankCode)",
            "531000" to "Caisse (531000)"
        )
    }

    val parsedAmount = parseDoubleInput(amountText) ?: 0.0
    val duplicateWarnings = remember(parsedAmount, dateMillis, allInvoices, inv.id) {
        if (parsedAmount <= 0.005) emptyList()
        else {
            val threeDaysMs = 3L * 86_400_000L
            allInvoices.filter { it.invoice.id != inv.id }.flatMap { other ->
                other.activePayments.filter { p ->
                    abs(p.amount - parsedAmount) < 0.01 && abs(p.dateMillis - dateMillis) <= threeDaysMs
                }.map { p -> "${other.invoice.number} (${formatEuro(p.amount)} le ${formatDate(p.dateMillis)})" }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Règlement • ${inv.number}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${inv.clientName} — Restant dû : ${formatEuro(inv.remainingDue)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DatePickerField(
                    label = "Date de règlement",
                    dateMillis = dateMillis,
                    onDateSelected = { dateMillis = it },
                    testTag = "payment_date_field"
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Montant TTC (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                ExposedDropdownMenuBox(
                    expanded = modeExpanded,
                    onExpandedChange = { modeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = mode,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Mode de règlement") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("payment_mode_field")
                    )
                    ExposedDropdownMenu(
                        expanded = modeExpanded,
                        onDismissRequest = { modeExpanded = false }
                    ) {
                        PAYMENT_MODES.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m) },
                                onClick = {
                                    mode = m
                                    bankCode = if (m == "Espèces") "531000" else defaultBankCode
                                    modeExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = bankExpanded,
                    onExpandedChange = { bankExpanded = it }
                ) {
                    val bankLabel = banks.firstOrNull { it.first == bankCode }?.second ?: bankCode
                    OutlinedTextField(
                        value = bankLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Compte de trésorerie") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bankExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("payment_bank_field")
                    )
                    ExposedDropdownMenu(
                        expanded = bankExpanded,
                        onDismissRequest = { bankExpanded = false }
                    ) {
                        banks.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    bankCode = code
                                    bankExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Référence (optionnel)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_ref_input")
                )

                if (duplicateWarnings.isNotEmpty()) {
                    Surface(
                        color = StatusPendingBg,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = StatusPending,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Doublon possible (±3 j) : ${duplicateWarnings.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusPending
                            )
                        }
                    }
                }

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = round2(parseDoubleInput(amountText) ?: 0.0)
                    when {
                        amt <= 0.0 -> errorMsg = "Montant invalide."
                        amt > inv.remainingDue + 0.005 -> errorMsg = "Le montant dépasse le restant dû (${formatEuro(inv.remainingDue)})."
                        else -> onSave(dateMillis, amt, mode, reference.trim(), bankCode)
                    }
                },
                modifier = Modifier.testTag("payment_confirm_button")
            ) {
                Text("Valider")
            }
        }
    )
}

@Composable
private fun PaymentHistoryDialog(
    invFull: InvoiceFull,
    onDismiss: () -> Unit,
    onCancelPayment: (InvoicePaymentEntity) -> Unit
) {
    val inv = invFull.invoice
    var confirmReverse by remember { mutableStateOf<InvoicePaymentEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Règlements • ${inv.number}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val active = invFull.activePayments
                val accounted = round2(active.sumOf { it.amount })
                val legacy = round2(inv.amountPaid - accounted)

                if (active.isEmpty() && legacy < 0.005) {
                    Text(
                        "Aucun règlement enregistré.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    active.forEach { p ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${formatDate(p.dateMillis)} • ${p.mode}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        listOfNotNull(
                                            p.reference.takeIf { it.isNotBlank() },
                                            "Compte ${p.bankAccountCode}"
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatEuro(p.amount),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
                                    )
                                    TextButton(
                                        onClick = { confirmReverse = p },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Annuler")
                                    }
                                }
                            }
                        }
                    }
                    if (legacy > 0.005) {
                        Text(
                            "Règlement antérieur sans détail : ${formatEuro(legacy)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    "Annuler un règlement passe une écriture inverse au journal (rien n'est effacé).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )

    confirmReverse?.let { pay ->
        ConfirmDialog(
            title = "Annuler ce règlement ?",
            message = "Une écriture inverse de ${formatEuro(pay.amount)} (${formatDate(pay.dateMillis)}) sera enregistrée au journal.",
            confirmLabel = "Contre-passer",
            isDestructive = true,
            onConfirm = {
                onCancelPayment(pay)
                confirmReverse = null
            },
            onDismiss = { confirmReverse = null }
        )
    }
}
