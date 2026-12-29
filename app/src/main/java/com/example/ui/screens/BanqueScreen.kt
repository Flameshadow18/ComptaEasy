package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.AccountingEngine
import com.example.data.accounting.MatchProposal
import com.example.data.accounting.round2
import com.example.data.local.BankLineEntity
import com.example.data.local.BankStatementEntity
import com.example.data.local.BankSuggestion
import com.example.data.local.ContactType
import com.example.data.local.NO_VAT_ACCOUNTS
import com.example.data.local.PCG_BASE
import com.example.data.local.PCG_CLASS6_ACCOUNTS
import com.example.data.local.TVA_RATES_FULL
import com.example.data.local.genTypeFor
import com.example.data.local.isSupplierAccount
import com.example.data.local.resolvePcgName
import com.example.data.local.suggestFromBankLabel
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiCard
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoAmountStyle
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
import com.example.util.Formatters
import kotlin.math.abs

private enum class BankTab(val label: String) {
    RELEVES("Relevés"),
    COMPTA("Compta"),
    RAPPROCHEMENT("Rapprochement"),
    GENERATION("Génération"),
    BANQUES("Banques"),
    IMPORT("Import CSV")
}

@Composable
fun BanqueScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onImportCsv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(BankTab.RELEVES) }
    var stmtToDelete by remember { mutableStateOf<BankStatementEntity?>(null) }

    val proposals = remember(state.bankLines, state.invoices, state.purchases) {
        AccountingEngine.computeBankMatchProposals(
            bankLines = state.bankLines,
            invoices = state.invoices,
            purchases = state.purchases
        )
    }

    val genCandidates = remember(state.bankLines) {
        state.bankLines.filter { !it.reconciled && it.pendingEntryId == null && !it.ignoredDuplicate }
            .sortedByDescending { it.dateMillis }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Banque",
                    subtitle = "Relevés, trésorerie, rapprochement et génération d'écritures",
                    action = {
                        Button(
                            onClick = onImportCsv,
                            modifier = Modifier.testTag("bank_header_import_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import CSV")
                        }
                    }
                )

                FilterChipRow(
                    items = BankTab.entries,
                    selected = selectedTab,
                    label = { tab ->
                        when (tab) {
                            BankTab.RAPPROCHEMENT -> if (proposals.isNotEmpty()) "${tab.label} (${proposals.size})" else tab.label
                            BankTab.GENERATION -> if (genCandidates.isNotEmpty()) "${tab.label} (${genCandidates.size})" else tab.label
                            else -> tab.label
                        }
                    },
                    onSelect = { selectedTab = it },
                    tagPrefix = "bank_tab"
                )
            }

            when (selectedTab) {
                BankTab.RELEVES -> RelevesTab(
                    state = state,
                    onImportCsv = onImportCsv,
                    onDeleteStatement = { stmtToDelete = it }
                )

                BankTab.COMPTA -> ComptaBankTab(state = state)

                BankTab.RAPPROCHEMENT -> RapprochementTab(
                    state = state,
                    proposals = proposals,
                    onReconcile = { line, kind, targetId ->
                        viewModel.reconcileProposal(line, kind, targetId)
                    },
                    onGoToImport = { selectedTab = BankTab.IMPORT }
                )

                BankTab.GENERATION -> GenerationTab(
                    state = state,
                    candidates = genCandidates,
                    proposals = proposals,
                    onReconcile = { line, kind, targetId ->
                        viewModel.reconcileProposal(line, kind, targetId)
                    },
                    onSendPending = { line, accountCode, vatRate, supplier, confidence, note ->
                        viewModel.sendBankLineToPending(
                            bankLine = line,
                            accountCode = accountCode,
                            vatRate = vatRate,
                            supplier = supplier,
                            confidence = confidence,
                            note = note
                        )
                    },
                    onGoToImport = { selectedTab = BankTab.IMPORT }
                )

                BankTab.BANQUES -> BanquesTab(state = state)

                BankTab.IMPORT -> ImportBankCsvTab(
                    onImportCsv = onImportCsv,
                    statementsCount = state.bankStatements.size,
                    linesCount = state.bankLines.size
                )
            }
        }
    }

    stmtToDelete?.let { stmt ->
        ConfirmDialog(
            title = "Supprimer ce relevé ?",
            message = "Le relevé « ${stmt.description.ifBlank { stmt.fileName }} » et ses lignes non rapprochées seront supprimés.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteBankStatement(stmt)
                stmtToDelete = null
            },
            onDismiss = { stmtToDelete = null }
        )
    }
}

@Composable
private fun RelevesTab(
    state: ComptaUiState,
    onImportCsv: () -> Unit,
    onDeleteStatement: (BankStatementEntity) -> Unit
) {
    val totalIn = remember(state.bankLines) {
        round2(state.bankLines.filter { it.amount > 0 }.sumOf { it.amount })
    }
    val totalOut = remember(state.bankLines) {
        round2(state.bankLines.filter { it.amount < 0 }.sumOf { abs(it.amount) })
    }
    val sortedStatements = remember(state.bankStatements) {
        state.bankStatements.sortedByDescending { it.endDateMillis }
    }
    val sortedLines = remember(state.bankLines) {
        state.bankLines.sortedByDescending { it.dateMillis }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = "Entrées",
                    value = Formatters.formatEuro(totalIn),
                    accentColor = StatusPaid,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "Sorties",
                    value = Formatters.formatEuro(totalOut),
                    accentColor = StatusOverdue,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "À rapprocher",
                    value = state.unreconciledBankCount.toString(),
                    accentColor = if (state.unreconciledBankCount > 0) StatusPending else StatusPaid,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (sortedStatements.isEmpty() && sortedLines.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucun relevé bancaire",
                    message = "Importez un export CSV de votre banque (ex. Qonto) pour rapprocher vos paiements et pré-saisir vos charges.",
                    actionLabel = "Importer un relevé CSV",
                    actionTag = "bank_empty_import_button",
                    onAction = onImportCsv
                )
            }
        } else {
            if (sortedStatements.isNotEmpty()) {
                item {
                    Text(
                        text = "Relevés enregistrés (${sortedStatements.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(sortedStatements, key = { "stmt_${it.id}" }) { stmt ->
                    val stmtLines = remember(state.bankLines, stmt.id) {
                        state.bankLines.filter { it.statementId == stmt.id }
                    }
                    val ecart = remember(stmt, stmtLines) {
                        round2(stmt.openingBalance + stmtLines.sumOf { it.amount } - stmt.closingBalance)
                    }
                    val isBalanced = abs(ecart) < 0.005

                    CardSurface {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stmt.description.ifBlank { stmt.fileName },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Fin de période : ${Formatters.formatDate(stmt.endDateMillis)} • ${stmtLines.size} ligne(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteStatement(stmt) },
                                modifier = Modifier.testTag("delete_statement_${stmt.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Supprimer le relevé",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Solde initial",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = Formatters.formatEuro(stmt.openingBalance),
                                    style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Solde final",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = Formatters.formatEuro(stmt.closingBalance),
                                    style = MonoAmountStyle.copy(
                                        fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        StatusPill(
                            text = if (isBalanced) "Soldes OK" else "Écart ${Formatters.formatEuro(ecart)}",
                            background = if (isBalanced) StatusPaidBg else StatusOverdueBg,
                            foreground = if (isBalanced) StatusPaid else StatusOverdue
                        )
                    }
                }
            }

            if (sortedLines.isNotEmpty()) {
                item {
                    Text(
                        text = "Opérations (${sortedLines.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(sortedLines, key = { "line_${it.id}" }) { line ->
                    val statusLabel = when {
                        line.reconciled -> "Rapproché"
                        line.pendingEntryId != null -> "En validation"
                        else -> "À rapprocher"
                    }
                    val statusBg = when {
                        line.reconciled -> StatusPaidBg
                        line.pendingEntryId != null -> StatusSentBg
                        else -> StatusPendingBg
                    }
                    val statusFg = when {
                        line.reconciled -> StatusPaid
                        line.pendingEntryId != null -> StatusSent
                        else -> StatusPending
                    }

                    CardSurface(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append(Formatters.formatDate(line.dateMillis))
                                        if (line.matchedRef.isNotBlank()) {
                                            append(" • ")
                                            append(line.matchedRef)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatSignedEuro(line.amount),
                                    style = MonoAmountStyle.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (line.amount >= 0) StatusPaid else StatusOverdue
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                StatusPill(
                                    text = statusLabel,
                                    background = statusBg,
                                    foreground = statusFg
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ComptaBankTab(state: ComptaUiState) {
    val bankCode = state.profile.bankAccountCode.ifBlank { "512100" }
    val treasuryEntries = remember(state.journal, bankCode) {
        val sorted = state.journal
            .filter { it.accountCode == bankCode || it.accountCode == "531000" }
            .sortedWith(compareBy({ it.dateMillis }, { it.id }))
        var running = 0.0
        sorted.map { entry ->
            running = round2(running + entry.debit - entry.credit)
            entry to running
        }.reversed()
    }
    val finalBalance = treasuryEntries.firstOrNull()?.second ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            KpiCard(
                label = "Solde comptable ($bankCode / 531000)",
                value = Formatters.formatEuro(finalBalance),
                subtitle = "${treasuryEntries.size} écriture(s) de trésorerie",
                accentColor = if (finalBalance >= 0) StatusPaid else StatusOverdue,
                icon = Icons.Default.AccountBalance
            )
        }

        if (treasuryEntries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune écriture de trésorerie",
                    message = "Les règlements de factures, dépenses rapprochées et écritures sur les comptes $bankCode ou 531000 apparaîtront ici.",
                    showIllustration = false
                )
            }
        } else {
            items(treasuryEntries, key = { it.first.id }) { (entry, running) ->
                CardSurface(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.accountCode,
                                    style = MonoAmountStyle.copy(
                                        fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = Formatters.formatDate(entry.dateMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            val delta = entry.debit - entry.credit
                            Text(
                                text = Formatters.formatSignedEuro(delta),
                                style = MonoAmountStyle.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (delta >= 0) StatusPaid else StatusOverdue
                                )
                            )
                            Text(
                                text = "Solde : ${Formatters.formatEuro(running)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun RapprochementTab(
    state: ComptaUiState,
    proposals: List<MatchProposal>,
    onReconcile: (BankLineEntity, String, Long) -> Unit,
    onGoToImport: () -> Unit
) {
    var skippedLineIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedCompta by remember { mutableStateOf<Triple<String, Long, Double>?>(null) } // kind, id, signedAmount
    var selectedBankLine by remember { mutableStateOf<BankLineEntity?>(null) }

    val activeProposals = remember(proposals, skippedLineIds) {
        proposals.filter { it.bankLine.id !in skippedLineIds }
    }

    val openInvoices = remember(state.invoices) {
        state.activeInvoices.filter { it.invoice.remainingDue > 0.005 }
    }
    val openPurchases = remember(state.purchases) {
        state.purchases.filter { !it.cancelled && !it.reconciled }
    }
    val unreconciledLines = remember(state.bankLines) {
        state.bankLines.filter { !it.reconciled && !it.ignoredDuplicate }
            .sortedByDescending { it.dateMillis }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeProposals.isNotEmpty()) {
            item {
                val top = activeProposals.first()
                CardSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Proposition (${activeProposals.size} restante${if (activeProposals.size > 1) "s" else ""})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(
                            text = top.reason,
                            background = StatusPaidBg,
                            foreground = StatusPaid
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Relevé : ${Formatters.formatDate(top.bankLine.dateMillis)} • ${top.bankLine.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${if (top.kind == "INVOICE") "Facture" else "Achat"} : ${top.targetRef} • ${top.targetLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatSignedEuro(top.bankLine.amount),
                            style = MonoAmountStyle.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (top.bankLine.amount >= 0) StatusPaid else StatusOverdue
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { skippedLineIds = skippedLineIds + top.bankLine.id },
                                modifier = Modifier.testTag("skip_proposal_button")
                            ) {
                                Text("Passer")
                            }
                            Button(
                                onClick = {
                                    onReconcile(top.bankLine, top.kind, top.targetId)
                                },
                                modifier = Modifier.testTag("confirm_top_proposal_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Rapprocher")
                            }
                        }
                    }
                }
            }
        } else if (skippedLineIds.isNotEmpty()) {
            item {
                TextButton(onClick = { skippedLineIds = emptySet() }) {
                    Text("Revoir les ${skippedLineIds.size} proposition(s) passée(s)")
                }
            }
        }

        // Zone centrale d'action manuelle
        if (selectedCompta != null || selectedBankLine != null) {
            item {
                val cAmt = selectedCompta?.third ?: 0.0
                val bAmt = selectedBankLine?.amount ?: 0.0
                val matched = selectedCompta != null && selectedBankLine != null && abs(cAmt - bAmt) < 0.05

                CardSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rapprochement manuel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    append("Compta : ${selectedCompta?.let { Formatters.formatSignedEuro(it.third) } ?: "—"}")
                                    append(" • Relevé : ${selectedBankLine?.let { Formatters.formatSignedEuro(it.amount) } ?: "—"}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (matched) StatusPaid else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                selectedCompta = null
                                selectedBankLine = null
                            }) {
                                Text("Effacer")
                            }
                            Button(
                                onClick = {
                                    val c = selectedCompta
                                    val b = selectedBankLine
                                    if (c != null && b != null) {
                                        onReconcile(b, c.first, c.second)
                                        selectedCompta = null
                                        selectedBankLine = null
                                    }
                                },
                                enabled = matched,
                                modifier = Modifier.testTag("manual_reconcile_button")
                            ) {
                                Text("Rapprocher")
                            }
                        }
                    }
                }
            }
        }

        // Zone 1 : Côté comptabilité
        item {
            Text(
                text = "Côté comptabilité (${openInvoices.size + openPurchases.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (openInvoices.isEmpty() && openPurchases.isEmpty()) {
            item {
                CardSurface {
                    Text(
                        text = "Aucune facture client impayée ni achat à rapprocher.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(openInvoices, key = { "inv_${it.invoice.id}" }) { inv ->
                val isSelected = selectedCompta?.first == "INVOICE" && selectedCompta?.second == inv.invoice.id
                Surface(
                    onClick = {
                        selectedCompta = if (isSelected) null else Triple("INVOICE", inv.invoice.id, inv.invoice.remainingDue)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reconcile_inv_${inv.invoice.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${inv.invoice.number} • ${inv.invoice.clientName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Facture du ${Formatters.formatDate(inv.invoice.dateMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatSignedEuro(inv.invoice.remainingDue),
                            style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold, color = StatusPaid)
                        )
                    }
                }
            }

            items(openPurchases, key = { "pur_${it.id}" }) { p ->
                val isSelected = selectedCompta?.first == "PURCHASE" && selectedCompta?.second == p.id
                Surface(
                    onClick = {
                        selectedCompta = if (isSelected) null else Triple("PURCHASE", p.id, -p.totalTtc)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reconcile_purchase_${p.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${p.supplier} • ${p.accountCode}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatDate(p.dateMillis)}${if (p.label.isNotBlank()) " • ${p.label}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = Formatters.formatSignedEuro(-p.totalTtc),
                            style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold, color = StatusOverdue)
                        )
                    }
                }
            }
        }

        // Zone 2 : Côté relevé
        item {
            Text(
                text = "Côté relevé bancaire (${unreconciledLines.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (unreconciledLines.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune ligne de relevé en attente",
                    message = "Toutes vos opérations bancaires sont rapprochées ou aucun relevé n'a encore été importé.",
                    actionLabel = "Importer un CSV",
                    showIllustration = false,
                    onAction = onGoToImport
                )
            }
        } else {
            items(unreconciledLines, key = { "bline_${it.id}" }) { line ->
                val isSelected = selectedBankLine?.id == line.id
                Surface(
                    onClick = {
                        selectedBankLine = if (isSelected) null else line
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reconcile_bank_${line.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = line.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatDate(line.dateMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatSignedEuro(line.amount),
                            style = MonoAmountStyle.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (line.amount >= 0) StatusPaid else StatusOverdue
                            )
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun GenerationTab(
    state: ComptaUiState,
    candidates: List<BankLineEntity>,
    proposals: List<MatchProposal>,
    onReconcile: (BankLineEntity, String, Long) -> Unit,
    onSendPending: (BankLineEntity, String, Double, String, String, String) -> Unit,
    onGoToImport: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var editingLine by remember { mutableStateOf<Pair<BankLineEntity, BankSuggestion>?>(null) }

    val knownSuppliers = remember(state.contacts) {
        state.contacts.filter { it.typeEnum == ContactType.FOURNISSEUR }.map { it.name }
    }
    val proposalByLine = remember(proposals) {
        proposals.associateBy { it.bankLine.id }
    }

    val filtered = remember(candidates, query) {
        val q = Formatters.normalizeAscii(query)
        candidates.filter { q.isBlank() || Formatters.normalizeAscii(it.label).contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CardSurface(contentPadding = PaddingValues(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Les écritures générées sont envoyées dans Achats & Journal › À valider. Rien n'est comptabilisé tant que vous n'avez pas validé.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Filtrer les libellés bancaires...",
                testTag = "bank_gen_search"
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune opération à qualifier",
                    message = "Importez un relevé CSV pour générer automatiquement vos propositions d'écritures.",
                    actionLabel = "Importer un CSV",
                    showIllustration = false,
                    onAction = onGoToImport
                )
            }
        } else {
            items(filtered, key = { it.id }) { line ->
                val sug = remember(line, knownSuppliers) {
                    suggestFromBankLabel(line.label, line.amount, knownSuppliers)
                }
                val prop = proposalByLine[line.id]
                val fiveDaysMs = 5L * 86_400_000L
                val possibleDup = remember(line, state.purchases, state.pendingEntries) {
                    val amt = abs(line.amount)
                    state.purchases.any {
                        !it.cancelled && abs(it.totalTtc - amt) < 0.01 && abs(it.dateMillis - line.dateMillis) <= fiveDaysMs
                    } || state.pendingEntries.any {
                        abs(it.amountTtc - amt) < 0.01 && abs(it.bankDateMillis - line.dateMillis) <= fiveDaysMs
                    }
                }

                CardSurface(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = line.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatDate(line.dateMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatSignedEuro(line.amount),
                            style = MonoAmountStyle.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (line.amount >= 0) StatusPaid else StatusOverdue
                            )
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    when {
                        prop != null -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = "Rapprochable : ${prop.targetRef}",
                                    background = StatusPaidBg,
                                    foreground = StatusPaid
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Pièce déjà saisie (${prop.targetLabel}). Rapprochez-la pour éviter un doublon.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = { onReconcile(line, prop.kind, prop.targetId) },
                                    modifier = Modifier.testTag("gen_reconcile_${line.id}")
                                ) {
                                    Text("Rapprocher")
                                }
                            }
                        }

                        sug == null -> {
                            StatusPill(
                                text = "Encaissement client",
                                background = StatusDraftBg,
                                foreground = StatusDraft
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "À rapprocher manuellement d'une facture client dans l'onglet Rapprochement.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        else -> {
                            val effectiveVat = if (!isSupplierAccount(sug.account) || sug.account in NO_VAT_ACCOUNTS) 0.0 else sug.vatRate
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = sug.typeLabel,
                                    background = StatusSentBg,
                                    foreground = StatusSent
                                )
                                StatusPill(
                                    text = when (sug.confidence) {
                                        "high" -> "Reconnu"
                                        "medium" -> "Probable"
                                        else -> "À vérifier"
                                    },
                                    background = when (sug.confidence) {
                                        "high" -> StatusPaidBg
                                        "medium" -> StatusSentBg
                                        else -> StatusPendingBg
                                    },
                                    foreground = when (sug.confidence) {
                                        "high" -> StatusPaid
                                        "medium" -> StatusSent
                                        else -> StatusPending
                                    }
                                )
                                if (possibleDup) {
                                    StatusPill(
                                        text = "Doublon possible",
                                        background = StatusOverdueBg,
                                        foreground = StatusOverdue
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${sug.account} • ${resolvePcgName(sug.account, state.profile.bankName, state.customAccountMap)} • TVA ${Formatters.formatVatRate(effectiveVat)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            if (sug.note.isNotBlank()) {
                                Text(
                                    text = sug.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { editingLine = line to sug },
                                    modifier = Modifier.testTag("gen_edit_${line.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ajuster")
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onSendPending(
                                            line,
                                            sug.account,
                                            effectiveVat,
                                            sug.supplierGuess,
                                            sug.confidence,
                                            sug.note
                                        )
                                    },
                                    modifier = Modifier.testTag("gen_send_${line.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Générer et envoyer")
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    editingLine?.let { (line, sug) ->
        BankGenerationEditDialog(
            line = line,
            initialSuggestion = sug,
            customAccounts = state.customAccountMap,
            bankName = state.profile.bankName,
            onDismiss = { editingLine = null },
            onConfirm = { acc, vat, supplier ->
                val safeVat = if (!isSupplierAccount(acc) || acc in NO_VAT_ACCOUNTS) 0.0 else vat
                onSendPending(line, acc, safeVat, supplier, sug.confidence, sug.note)
                editingLine = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankGenerationEditDialog(
    line: BankLineEntity,
    initialSuggestion: BankSuggestion,
    customAccounts: Map<String, String>,
    bankName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String) -> Unit
) {
    var accountCode by remember { mutableStateOf(initialSuggestion.account) }
    var supplier by remember { mutableStateOf(initialSuggestion.supplierGuess) }
    var vatRate by remember {
        mutableStateOf(
            if (!isSupplierAccount(initialSuggestion.account) || initialSuggestion.account in NO_VAT_ACCOUNTS) 0.0
            else initialSuggestion.vatRate
        )
    }
    var accountMenuOpen by remember { mutableStateOf(false) }

    val accountChoices = remember(customAccounts) {
        val class6 = PCG_CLASS6_ACCOUNTS.map { it.code to it.label }
        val extras = listOf("445510", "445830", "471000", "431000", "645200", "108000")
            .map { it to (PCG_BASE[it] ?: it) }
        val custom = customAccounts.entries.map { it.key to it.value }
        (class6 + extras + custom).distinctBy { it.first }.sortedBy { it.first }
    }

    val vatDisabled = !isSupplierAccount(accountCode) || accountCode in NO_VAT_ACCOUNTS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Qualifier l'écriture") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${Formatters.formatDate(line.dateMillis)} • ${Formatters.formatSignedEuro(line.amount)}\n${line.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Fournisseur / Tiers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = accountMenuOpen,
                    onExpandedChange = { accountMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = "$accountCode - ${resolvePcgName(accountCode, bankName, customAccounts)}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Compte PCG") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuOpen) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = accountMenuOpen,
                        onDismissRequest = { accountMenuOpen = false }
                    ) {
                        accountChoices.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text("$code - $label", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    accountCode = code
                                    if (!isSupplierAccount(code) || code in NO_VAT_ACCOUNTS) {
                                        vatRate = 0.0
                                    }
                                    accountMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = if (vatDisabled) "TVA non applicable pour ce compte (0 %)" else "Taux de TVA déductible",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TVA_RATES_FULL.forEach { r ->
                        val selected = abs(vatRate - r) < 0.01
                        androidx.compose.material3.FilterChip(
                            selected = selected,
                            enabled = !vatDisabled,
                            onClick = { vatRate = r },
                            label = { Text(Formatters.formatVatRate(r)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(accountCode, if (vatDisabled) 0.0 else vatRate, supplier.trim()) },
                modifier = Modifier.testTag("gen_dialog_confirm_button")
            ) {
                Text("Envoyer à valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun BanquesTab(state: ComptaUiState) {
    val bankCode = state.profile.bankAccountCode.ifBlank { "512100" }
    val bankBalance = remember(state.journal, bankCode) {
        round2(state.journal.filter { it.accountCode == bankCode }.sumOf { it.debit - it.credit })
    }
    val cashBalance = remember(state.journal) {
        round2(state.journal.filter { it.accountCode == "531000" }.sumOf { it.debit - it.credit })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CardSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.profile.bankName.ifBlank { "Banque" }} ($bankCode)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Coordonnées modifiables dans Paramètres",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                InfoRow("IBAN", state.profile.iban.ifBlank { "Non renseigné" })
                InfoRow("BIC", state.profile.bic.ifBlank { "Non renseigné" })
                InfoRow("Solde comptable", Formatters.formatEuro(bankBalance))
                InfoRow("À rapprocher", "${state.unreconciledBankCount} ligne(s)")
            }
        }

        item {
            CardSurface {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Caisse (531000)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Règlements en espèces",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Formatters.formatEuro(cashBalance),
                        style = MonoAmountStyle.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportBankCsvTab(
    onImportCsv: () -> Unit,
    statementsCount: Int,
    linesCount: Int
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CardSurface {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Importer un relevé bancaire CSV",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Sélectionnez un fichier CSV exporté depuis votre banque (Qonto ou autre). Les colonnes Date, Libellé et Montant (ou Débit / Crédit) sont détectées automatiquement, sans quitter votre appareil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onImportCsv,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_import_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Choisir un fichier CSV")
                    }
                    Text(
                        text = "Actuellement : $statementsCount relevé(s) • $linesCount ligne(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            CardSurface {
                Text(
                    text = "Formats reconnus",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• Séparateurs : point-virgule (;), virgule (,) ou tabulation\n• Dates : JJ/MM/AAAA, JJ-MM-AAAA ou AAAA-MM-JJ\n• Montants : colonne unique signée ou colonnes Débit / Crédit\n• Anti-doublon automatique à l'import",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MonoAmountStyle.copy(
                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
