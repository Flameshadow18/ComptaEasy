package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.AccountingEngine
import com.example.data.accounting.round2
import com.example.data.accounting.yearOf
import com.example.data.local.CustomAccountEntity
import com.example.data.local.FEC_JOURNAL_LABELS
import com.example.data.local.PCG_BASE
import com.example.data.local.PCG_CLASS6_ACCOUNTS
import com.example.data.local.PCG_CLASS_LABELS
import com.example.data.local.resolvePcgName
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoAmountStyle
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

private enum class EtatsTab(val label: String) {
    COMPTES("Comptes"),
    JOURNAL("Journal"),
    GRAND_LIVRE("Grand livre"),
    BALANCE("Balance"),
    RESULTAT("Compte de résultat"),
    BILAN("Bilan")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EtatsScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onExportFec: (Int) -> Unit = {},
    onExportJournalCsv: () -> Unit = {},
    onExportBalanceCsv: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(EtatsTab.COMPTES) }
    var showCloseYearDialog by remember { mutableStateOf(false) }
    var yearMenuOpen by remember { mutableStateOf(false) }

    val availableYears = remember(state.journal, state.closedYears, state.selectedYear) {
        val years = mutableSetOf(Formatters.currentYear(), state.selectedYear)
        state.journal.forEach { years.add(yearOf(it.dateMillis)) }
        state.closedYears.forEach { years.add(it.year) }
        years.sortedDescending()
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
                    title = "États",
                    subtitle = "Plan de comptes, journal, grand livre, balance, résultat et bilan"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExposedDropdownMenuBox(
                        expanded = yearMenuOpen,
                        onExpandedChange = { yearMenuOpen = it },
                        modifier = Modifier.width(140.dp)
                    ) {
                        OutlinedTextField(
                            value = "Exercice ${state.selectedYear}",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("etats_year_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = yearMenuOpen,
                            onDismissRequest = { yearMenuOpen = false }
                        ) {
                            availableYears.forEach { y ->
                                DropdownMenuItem(
                                    text = { Text("$y") },
                                    onClick = {
                                        viewModel.setSelectedYear(y)
                                        yearMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    if (state.isYearClosed) {
                        StatusPill(
                            text = "Exercice clôturé",
                            background = StatusSentBg,
                            foreground = StatusSent
                        )
                    } else {
                        OutlinedButton(
                            onClick = { showCloseYearDialog = true },
                            modifier = Modifier.testTag("etats_close_year_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Clôturer")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onExportFec(state.selectedYear) },
                        modifier = Modifier.testTag("etats_export_fec_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Export FEC")
                    }
                    OutlinedButton(
                        onClick = onExportJournalCsv,
                        modifier = Modifier.testTag("etats_export_journal_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Journal CSV")
                    }
                    OutlinedButton(
                        onClick = { onExportBalanceCsv(state.selectedYear) },
                        modifier = Modifier.testTag("etats_export_balance_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Balance CSV")
                    }
                }

                FilterChipRow(
                    items = EtatsTab.entries,
                    selected = selectedTab,
                    label = { it.label },
                    onSelect = { selectedTab = it },
                    tagPrefix = "etats_tab"
                )
            }

            when (selectedTab) {
                EtatsTab.COMPTES -> ComptesTab(state = state, viewModel = viewModel)
                EtatsTab.JOURNAL -> JournalEtatsTab(state = state)
                EtatsTab.GRAND_LIVRE -> GrandLivreTab(state = state)
                EtatsTab.BALANCE -> BalanceTab(state = state)
                EtatsTab.RESULTAT -> ResultatTab(state = state)
                EtatsTab.BILAN -> BilanTab(state = state)
            }
        }
    }

    if (showCloseYearDialog) {
        ConfirmDialog(
            title = "Clôturer l'exercice ${state.selectedYear} ?",
            message = "Cette action est définitive : les écritures de l'exercice ${state.selectedYear} seront verrouillées et les à-nouveaux au 01/01/${state.selectedYear + 1} seront générés automatiquement.",
            confirmLabel = "Clôturer définitivement",
            isDestructive = true,
            onConfirm = {
                viewModel.closeFiscalYear(state.selectedYear)
                showCloseYearDialog = false
            },
            onDismiss = { showCloseYearDialog = false }
        )
    }
}

@Composable
private fun ComptesTab(
    state: ComptaUiState,
    viewModel: ComptaViewModel
) {
    var query by rememberSaveable { mutableStateOf("") }
    var classFilter by rememberSaveable { mutableStateOf<Char?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val customMap = state.customAccountMap
    val allAccounts = remember(state.journal, state.profile.bankName, customMap) {
        val codes = linkedSetOf<String>()
        codes.addAll(PCG_BASE.keys)
        codes.addAll(PCG_CLASS6_ACCOUNTS.map { it.code })
        codes.addAll(customMap.keys)
        codes.addAll(state.journal.map { it.accountCode })
        codes.sorted().map { code ->
            Triple(
                code,
                resolvePcgName(code, state.profile.bankName, customMap),
                customMap.containsKey(code)
            )
        }
    }

    val filtered = remember(allAccounts, query, classFilter) {
        val q = Formatters.normalizeAscii(query)
        allAccounts.filter { (code, label, _) ->
            (classFilter == null || code.firstOrNull() == classFilter) &&
                (q.isBlank() || code.contains(q) || Formatters.normalizeAscii(label).contains(q))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Rechercher un compte...",
                    modifier = Modifier.weight(1f),
                    testTag = "etats_accounts_search"
                )
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("etats_add_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Ajouter")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = classFilter == null,
                    onClick = { classFilter = null },
                    label = { Text("Toutes") }
                )
                PCG_CLASS_LABELS.entries.sortedBy { it.key }.forEach { (ch, name) ->
                    FilterChip(
                        selected = classFilter == ch,
                        onClick = { classFilter = if (classFilter == ch) null else ch },
                        label = { Text("$ch · $name") }
                    )
                }
            }
        }

        items(filtered, key = { it.first }) { (code, label, isCustom) ->
            CardSurface(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = code,
                                style = MonoAmountStyle.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (isCustom) {
                                StatusPill(
                                    text = "Perso",
                                    background = StatusSentBg,
                                    foreground = StatusSent
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCustom) {
                        IconButton(
                            onClick = {
                                viewModel.deleteCustomAccount(CustomAccountEntity(code, label))
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Supprimer le compte personnalisé",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog) {
        var newCode by remember { mutableStateOf("") }
        var newLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Nouveau compte PCG") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newCode,
                        onValueChange = { newCode = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Numéro (ex. 606800)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Intitulé du compte") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomAccount(newCode.trim(), newLabel.trim()) {
                            showAddDialog = false
                        }
                    },
                    enabled = newCode.length in 4..8 && newLabel.isNotBlank()
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun JournalEtatsTab(state: ComptaUiState) {
    var journalFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val groups = remember(state.journal, state.selectedYear, journalFilter) {
        AccountingEngine.groupJournal(
            entries = state.journal,
            year = state.selectedYear,
            journalFilter = journalFilter
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = journalFilter == null,
                    onClick = { journalFilter = null },
                    label = { Text("Tous") }
                )
                FEC_JOURNAL_LABELS.forEach { (code, name) ->
                    FilterChip(
                        selected = journalFilter == code,
                        onClick = { journalFilter = if (journalFilter == code) null else code },
                        label = { Text("$code · $name") }
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune écriture en ${state.selectedYear}",
                    message = "Les écritures des ventes, achats, banque et opérations diverses s'affichent ici.",
                    showIllustration = false
                )
            }
        } else {
            items(groups, key = { "${it.journalCode}_${it.entryNumber}_${it.pieceRef}" }) { group ->
                CardSurface(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${group.journalCode} #${group.entryNumber} • ${group.pieceRef}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = Formatters.formatDate(group.dateMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = if (group.isBalanced) "Équilibrée" else "Déséquilibrée",
                            background = if (group.isBalanced) StatusPaidBg else StatusOverdueBg,
                            foreground = if (group.isBalanced) StatusPaid else StatusOverdue
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    group.lines.forEach { line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${line.accountCode} ${line.label}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (line.debit > 0) "D ${Formatters.formatEuro(line.debit)}" else "C ${Formatters.formatEuro(line.credit)}",
                                style = MonoAmountStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    color = if (line.debit > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
                                )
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
private fun GrandLivreTab(state: ComptaUiState) {
    var query by rememberSaveable { mutableStateOf("") }

    val accounts = remember(state.journal, state.selectedYear, state.profile.bankName, state.customAccountMap, query) {
        AccountingEngine.buildGrandLivre(
            entries = state.journal,
            year = state.selectedYear,
            bankName = state.profile.bankName,
            customAccounts = state.customAccountMap,
            query = query
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Filtrer par compte ou libellé...",
                testTag = "etats_gl_search"
            )
        }

        if (accounts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucun mouvement en ${state.selectedYear}",
                    message = "Le grand livre présente le détail chronologique de chaque compte mouvementé.",
                    showIllustration = false
                )
            }
        } else {
            items(accounts, key = { it.code }) { acc ->
                CardSurface(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${acc.code} · ${acc.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Report : ${Formatters.formatEuro(acc.opening)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatEuro(acc.closing),
                            style = MonoAmountStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    acc.rows.forEach { (entry, running) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${Formatters.formatShortDate(entry.dateMillis)} • ${entry.label}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = Formatters.formatEuro(running),
                                style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)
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
private fun BalanceTab(state: ComptaUiState) {
    val rows = remember(state.journal, state.selectedYear, state.profile.bankName, state.customAccountMap) {
        AccountingEngine.buildBalance(
            entries = state.journal,
            year = state.selectedYear,
            bankName = state.profile.bankName,
            customAccounts = state.customAccountMap
        )
    }
    val totalDebit = remember(rows) { round2(rows.sumOf { it.soldeDebiteur }) }
    val totalCredit = remember(rows) { round2(rows.sumOf { it.soldeCrediteur }) }
    val balanced = abs(totalDebit - totalCredit) < 0.01

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (rows.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Balance vide pour ${state.selectedYear}",
                    message = "Comptabilisez une facture ou un achat pour alimenter la balance générale.",
                    showIllustration = false
                )
            }
        } else {
            item {
                CardSurface(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Soldes débiteurs : ${Formatters.formatEuro(totalDebit)}", style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize))
                            Text("Soldes créditeurs : ${Formatters.formatEuro(totalCredit)}", style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize))
                        }
                        StatusPill(
                            text = if (balanced) "Équilibrée" else "Écart ${Formatters.formatEuro(totalDebit - totalCredit)}",
                            background = if (balanced) StatusPaidBg else StatusOverdueBg,
                            foreground = if (balanced) StatusPaid else StatusOverdue
                        )
                    }
                }
            }

            items(rows, key = { it.code }) { row ->
                CardSurface(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.code} · ${row.label}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Mvt D ${Formatters.formatEuro(row.debit)} • C ${Formatters.formatEuro(row.credit)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (row.soldeDebiteur > 0) "D ${Formatters.formatEuro(row.soldeDebiteur)}"
                            else if (row.soldeCrediteur > 0) "C ${Formatters.formatEuro(row.soldeCrediteur)}"
                            else "0,00 €",
                            style = MonoAmountStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ResultatTab(state: ComptaUiState) {
    val rows = remember(state.journal, state.selectedYear) {
        AccountingEngine.buildCompteResultat(state.journal, state.selectedYear)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            CardSurface(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Rubrique",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${state.selectedYear}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(
                        text = "${state.selectedYear - 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                rows.forEach { r ->
                    if (r.isHeader) {
                        Text(
                            text = r.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                    } else {
                        val highlight = r.isTotal || r.strong
                        if (highlight) HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = r.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatEuro(r.amountN),
                                style = MonoAmountStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal
                                ),
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = Formatters.formatEuro(r.amountN1),
                                style = MonoAmountStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
private fun BilanTab(state: ComptaUiState) {
    val report = remember(state.journal, state.selectedYear) {
        AccountingEngine.buildBilan(state.journal, state.selectedYear)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CardSurface(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Total Actif : ${Formatters.formatEuro(report.totalActif)}", style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize))
                        Text("Total Passif : ${Formatters.formatEuro(report.totalPassif)}", style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize))
                    }
                    StatusPill(
                        text = if (report.isBalanced) "Bilan équilibré" else "Écart ${Formatters.formatEuro(report.ecart)}",
                        background = if (report.isBalanced) StatusPaidBg else StatusPendingBg,
                        foreground = if (report.isBalanced) StatusPaid else StatusPending
                    )
                }
            }
        }

        item {
            CardSurface(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "ACTIF au 31/12/${state.selectedYear}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                report.actifRows.forEach { line ->
                    val isHeader = line.kind == "H"
                    val isTotal = line.kind == "T" || line.kind == "G"
                    if (isHeader) {
                        Text(
                            text = line.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    } else {
                        if (isTotal) HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = line.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatEuro(line.netN),
                                style = MonoAmountStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            CardSurface(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "PASSIF au 31/12/${state.selectedYear}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                report.passifRows.forEach { line ->
                    val isHeader = line.kind == "H"
                    val isTotal = line.kind == "T" || line.kind == "G"
                    if (isHeader) {
                        Text(
                            text = line.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    } else {
                        if (isTotal) HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = line.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatEuro(line.netN),
                                style = MonoAmountStyle.copy(
                                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
