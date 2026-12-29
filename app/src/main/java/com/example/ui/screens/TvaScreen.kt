package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.AccountingEngine
import com.example.data.accounting.TvaLineCandidate
import com.example.data.accounting.round2
import com.example.data.local.TVA_DECL_RATES
import com.example.data.local.TvaSessionEntity
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiCard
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

private enum class TvaDetailTab(val label: String) {
    DEDUCTIBLE("Déductible"),
    COLLECTEE("Collectée"),
    SYNTHESE("Synthèse")
}

@Composable
fun TvaScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    modifier: Modifier = Modifier
) {
    var activeSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<TvaSessionEntity?>(null) }

    val activeSession = remember(state.tvaSessions, activeSessionId) {
        state.tvaSessions.find { it.id == activeSessionId }
    }

    if (activeSession != null) {
        BackHandler { activeSessionId = null }
        TvaSessionDetailView(
            session = activeSession,
            state = state,
            viewModel = viewModel,
            onBack = { activeSessionId = null },
            onDelete = { sessionToDelete = activeSession },
            modifier = modifier
        )
    } else {
        val sortedSessions = remember(state.tvaSessions) {
            state.tvaSessions.sortedByDescending { it.periodEndMillis }
        }
        val unpaidTotal = remember(sortedSessions) {
            round2(sortedSessions.filter { it.status == "valide" && !it.paid }.sumOf { it.netDue })
        }

        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "TVA",
                        subtitle = "Déclarations sur les encaissements et achats rapprochés",
                        action = {
                            Button(
                                onClick = { showNewDialog = true },
                                modifier = Modifier.testTag("tva_new_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Nouvelle")
                            }
                        }
                    )
                }

                if (unpaidTotal > 0.005) {
                    item {
                        KpiCard(
                            label = "TVA déclarée restant à payer",
                            value = Formatters.formatEuro(unpaidTotal),
                            accentColor = StatusPending,
                            icon = Icons.Default.Paid
                        )
                    }
                }

                if (sortedSessions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucune déclaration de TVA",
                            message = "Créez une déclaration pour calculer automatiquement la TVA collectée (encaissements) et déductible (achats rapprochés).",
                            actionLabel = "Nouvelle déclaration",
                            actionTag = "tva_empty_new_button",
                            showIllustration = false,
                            onAction = { showNewDialog = true }
                        )
                    }
                } else {
                    items(sortedSessions, key = { it.id }) { session ->
                        val isValid = session.status == "valide"
                        val totals = remember(session, state.invoices, state.purchases) {
                            if (isValid) null
                            else AccountingEngine.computeTva(
                                invoices = state.invoices,
                                purchases = state.purchases,
                                periodEndMillis = session.periodEndMillis,
                                otherDeductible = session.otherDeductibleVat,
                                prevCredit = session.prevCreditReport,
                                refundRequested = session.refundRequested
                            )
                        }
                        val colVat = if (isValid) session.collectedVat else (totals?.totalCollectedVat ?: 0.0)
                        val dedVat = if (isValid) (session.deductiblePurchasesVat + session.otherDeductibleVat + session.prevCreditReport) else (totals?.totalDeductible ?: 0.0)
                        val netDue = if (isValid) session.netDue else (totals?.netDue ?: 0.0)

                        CardSurface(modifier = Modifier.testTag("tva_session_card_${session.id}")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Période au ${Formatters.formatDate(session.periodEndMillis)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            text = if (isValid) "Validée" else "En cours",
                                            background = if (isValid) StatusPaidBg else StatusPendingBg,
                                            foreground = if (isValid) StatusPaid else StatusPending
                                        )
                                        if (isValid && netDue > 0.005) {
                                            StatusPill(
                                                text = if (session.paid) "Payée" else "Non payée",
                                                background = if (session.paid) StatusPaidBg else StatusOverdueBg,
                                                foreground = if (session.paid) StatusPaid else StatusOverdue
                                            )
                                        }
                                    }
                                }
                                Row {
                                    if (!isValid) {
                                        IconButton(
                                            onClick = { sessionToDelete = session },
                                            modifier = Modifier.testTag("tva_delete_${session.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Supprimer le brouillon",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = { activeSessionId = session.id },
                                        modifier = Modifier.testTag("tva_open_${session.id}")
                                    ) {
                                        Text(if (isValid) "Consulter" else "Préparer")
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricCol("Collectée", Formatters.formatEuro(colVat))
                                MetricCol("Déductible", Formatters.formatEuro(dedVat))
                                MetricCol(
                                    label = "À payer",
                                    value = Formatters.formatEuro(netDue),
                                    emphasize = true
                                )
                            }

                            if (isValid && netDue > 0.005) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Déclaration payée à la DGFiP",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = session.paid,
                                        onCheckedChange = { viewModel.setTvaSessionPaid(session, it) },
                                        modifier = Modifier.testTag("tva_paid_switch_${session.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showNewDialog) {
        var periodEnd by remember { mutableStateOf(Formatters.endOfMonthMillis(Formatters.currentYear(), Formatters.currentMonth1Based())) }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Nouvelle déclaration de TVA") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Seront reprises les ventes encaissées et les achats rapprochés en banque jusqu'à la date de fin de période.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DatePickerField(
                        label = "Fin de période",
                        dateMillis = periodEnd,
                        onDateSelected = { periodEnd = it },
                        testTag = "tva_new_period_date"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createTvaSession(periodEnd) { id ->
                            activeSessionId = id
                        }
                        showNewDialog = false
                    },
                    modifier = Modifier.testTag("tva_create_confirm_button")
                ) {
                    Text("Créer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Annuler") }
            }
        )
    }

    sessionToDelete?.let { sess ->
        ConfirmDialog(
            title = "Supprimer la déclaration ?",
            message = "La préparation au ${Formatters.formatDate(sess.periodEndMillis)} sera supprimée.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteTvaSession(sess)
                if (activeSessionId == sess.id) activeSessionId = null
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )
    }
}

@Composable
private fun TvaSessionDetailView(
    session: TvaSessionEntity,
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by rememberSaveable { mutableStateOf(TvaDetailTab.SYNTHESE) }
    var showValidateConfirm by remember { mutableStateOf(false) }
    val isValid = session.status == "valide"

    var otherDedInput by remember(session.id, session.otherDeductibleVat) {
        mutableStateOf(if (session.otherDeductibleVat > 0.0) Formatters.formatPlainDecimal(session.otherDeductibleVat) else "")
    }
    var prevCreditInput by remember(session.id, session.prevCreditReport) {
        mutableStateOf(if (session.prevCreditReport > 0.0) Formatters.formatPlainDecimal(session.prevCreditReport) else "")
    }
    var refundInput by remember(session.id, session.refundRequested) {
        mutableStateOf(if (session.refundRequested > 0.0) Formatters.formatPlainDecimal(session.refundRequested) else "")
    }

    val computed = remember(
        session.periodEndMillis,
        session.otherDeductibleVat,
        session.prevCreditReport,
        session.refundRequested,
        state.invoices,
        state.purchases
    ) {
        AccountingEngine.computeTva(
            invoices = state.invoices,
            purchases = state.purchases,
            periodEndMillis = session.periodEndMillis,
            otherDeductible = session.otherDeductibleVat,
            prevCredit = session.prevCreditReport,
            refundRequested = session.refundRequested
        )
    }

    val deductibleCandidates = remember(computed.candidates) {
        computed.candidates.filter { it.kind.equals("P", ignoreCase = true) }
    }
    val collectedCandidates = remember(computed.candidates) {
        computed.candidates.filter { !it.kind.equals("P", ignoreCase = true) }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("tva_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TVA au ${Formatters.formatDate(session.periodEndMillis)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = if (isValid) "Validée" else "En cours",
                        background = if (isValid) StatusPaidBg else StatusPendingBg,
                        foreground = if (isValid) StatusPaid else StatusPending
                    )
                }
                if (!isValid) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            FilterChipRow(
                items = TvaDetailTab.entries,
                selected = tab,
                label = { t ->
                    when (t) {
                        TvaDetailTab.DEDUCTIBLE -> "${t.label} (${deductibleCandidates.size})"
                        TvaDetailTab.COLLECTEE -> "${t.label} (${collectedCandidates.size})"
                        TvaDetailTab.SYNTHESE -> t.label
                    }
                },
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                tagPrefix = "tva_detail_tab"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    TvaDetailTab.DEDUCTIBLE -> {
                        if (deductibleCandidates.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Aucune TVA déductible",
                                    message = "Seuls les achats rapprochés en banque avec TVA > 0 apparaissent ici.",
                                    showIllustration = false
                                )
                            }
                        } else {
                            items(deductibleCandidates, key = { it.key }) { item ->
                                TvaCandidateRow(item = item, isDeductible = true)
                            }
                        }
                    }

                    TvaDetailTab.COLLECTEE -> {
                        if (collectedCandidates.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Aucune TVA collectée",
                                    message = "Seuls les règlements clients encaissés sur cette période sont repris ici.",
                                    showIllustration = false
                                )
                            }
                        } else {
                            items(collectedCandidates, key = { it.key }) { item ->
                                TvaCandidateRow(item = item, isDeductible = false)
                            }
                        }
                    }

                    TvaDetailTab.SYNTHESE -> {
                        item {
                            CardSurface {
                                Text(
                                    text = "TVA brute collectée",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                TVA_DECL_RATES.forEach { rate ->
                                    val pair = computed.byRate[rate] ?: (0.0 to 0.0)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Taux ${Formatters.formatVatRate(rate)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "HT ${Formatters.formatEuro(pair.first)}",
                                            style = MonoAmountStyle.copy(
                                                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.padding(end = 12.dp)
                                        )
                                        Text(
                                            text = Formatters.formatEuro(pair.second),
                                            style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                AmountSummaryRow(
                                    label = "Total TVA collectée",
                                    value = if (isValid) session.collectedVat else computed.totalCollectedVat,
                                    bold = true
                                )
                            }
                        }

                        item {
                            CardSurface {
                                Text(
                                    text = "TVA déductible",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                AmountSummaryRow(
                                    label = "Autres biens et services (achats)",
                                    value = if (isValid) session.deductiblePurchasesVat else computed.totalDeductiblePurchases
                                )
                                Spacer(Modifier.height(8.dp))
                                if (!isValid) {
                                    OutlinedTextField(
                                        value = otherDedInput,
                                        onValueChange = { otherDedInput = it },
                                        label = { Text("Autre TVA à déduire (€)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = prevCreditInput,
                                        onValueChange = { prevCreditInput = it },
                                        label = { Text("Report crédit précédent (€)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = refundInput,
                                        onValueChange = { refundInput = it },
                                        label = { Text("Remboursement demandé (€)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.updateTvaDraft(
                                                    session = session,
                                                    otherDeductible = Formatters.parseDoubleInput(otherDedInput),
                                                    prevCredit = Formatters.parseDoubleInput(prevCreditInput),
                                                    refund = Formatters.parseDoubleInput(refundInput)
                                                )
                                            },
                                            modifier = Modifier.testTag("tva_save_draft_button")
                                        ) {
                                            Text("Mettre à jour")
                                        }
                                    }
                                } else {
                                    AmountSummaryRow("Autre TVA déductible", session.otherDeductibleVat)
                                    AmountSummaryRow("Report crédit précédent", session.prevCreditReport)
                                    AmountSummaryRow("Remboursement demandé", session.refundRequested)
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                AmountSummaryRow(
                                    label = "Total TVA déductible",
                                    value = if (isValid) (session.deductiblePurchasesVat + session.otherDeductibleVat + session.prevCreditReport) else computed.totalDeductible,
                                    bold = true
                                )
                            }
                        }

                        item {
                            val netDue = if (isValid) session.netDue else computed.netDue
                            val carry = if (isValid) session.creditCarryForward else computed.carryForward
                            CardSurface {
                                AmountSummaryRow(
                                    label = "Taxe nette à payer",
                                    value = netDue,
                                    bold = true,
                                    accent = if (netDue > 0) StatusOverdue else StatusPaid
                                )
                                if (carry > 0.005) {
                                    Spacer(Modifier.height(4.dp))
                                    AmountSummaryRow(
                                        label = "Crédit de TVA à reporter",
                                        value = carry,
                                        bold = true,
                                        accent = StatusPaid
                                    )
                                }
                                if (!isValid) {
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = { showValidateConfirm = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tva_validate_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Valider la déclaration")
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Déclaration figée et comptabilisée au journal OD.",
                                        style = MaterialTheme.typography.bodySmall,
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
    }

    if (showValidateConfirm) {
        ConfirmDialog(
            title = "Valider la déclaration TVA ?",
            message = "La déclaration au ${Formatters.formatDate(session.periodEndMillis)} sera figée (net à payer : ${Formatters.formatEuro(computed.netDue)}) et les écritures seront générées au journal.",
            confirmLabel = "Valider",
            onConfirm = {
                viewModel.validateTvaSession(session)
                showValidateConfirm = false
            },
            onDismiss = { showValidateConfirm = false }
        )
    }
}

@Composable
private fun TvaCandidateRow(
    item: TvaLineCandidate,
    isDeductible: Boolean
) {
    CardSurface(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.docRef} • ${item.tiers}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${Formatters.formatDate(item.dateMillis)} • TVA ${Formatters.formatVatRate(item.rate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatEuro(item.vatAmount),
                    style = MonoAmountStyle.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isDeductible) StatusPaid else MaterialTheme.colorScheme.primary
                    )
                )
                Text(
                    text = "HT ${Formatters.formatEuro(item.baseHt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricCol(
    label: String,
    value: String,
    emphasize: Boolean = false
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoAmountStyle.copy(
                fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
                color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        )
    }
}

@Composable
private fun AmountSummaryRow(
    label: String,
    value: Double,
    bold: Boolean = false,
    accent: androidx.compose.ui.graphics.Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = Formatters.formatEuro(value),
            style = MonoAmountStyle.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = accent ?: MaterialTheme.colorScheme.onSurface
            )
        )
    }
}
