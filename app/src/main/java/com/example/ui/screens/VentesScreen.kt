package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.round2
import com.example.data.accounting.yearOf
import com.example.data.local.ArticleEntity
import com.example.data.local.RecurringInvoiceEntity
import com.example.data.local.SERVICE_UNITS
import com.example.data.local.SalesDocType
import com.example.data.local.SalesDocWithLines
import com.example.data.local.VAT_RATES
import com.example.ui.components.CardSurface
import com.example.ui.components.ChartSeries
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.MonthlyAreaChart
import com.example.ui.components.SearchField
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

enum class VentesSubView(val label: String) {
    SYNTHESE("Synthèse"),
    DEVIS("Devis"),
    COMMANDES("Commandes"),
    BL("BL"),
    BROUILLONS("Brouillons"),
    RECURRENTES("Récurrentes"),
    ANNULEES("Annulées"),
    ARTICLES("Articles")
}

private enum class SyntheseMetric(val label: String) {
    TTC("TTC & Encaissements"),
    HT("HT & TVA"),
    DUE("Reste dû")
}

@Composable
fun VentesScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onCreateDoc: (SalesDocType) -> Unit,
    onEditDoc: (SalesDocWithLines) -> Unit,
    onOpenFactures: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subView by remember { mutableStateOf(VentesSubView.SYNTHESE) }
    var devisStatusFilter by remember { mutableStateOf("tous") }
    var search by remember { mutableStateOf("") }
    var metric by remember { mutableStateOf(SyntheseMetric.TTC) }
    var editingArticle by remember { mutableStateOf<ArticleEntity?>(null) }
    var showArticleDialog by remember { mutableStateOf(false) }
    var deleteDocTarget by remember { mutableStateOf<SalesDocWithLines?>(null) }
    var deleteRecTarget by remember { mutableStateOf<RecurringInvoiceEntity?>(null) }
    var deleteArtTarget by remember { mutableStateOf<ArticleEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            when (subView) {
                VentesSubView.ARTICLES -> FloatingActionButton(
                    onClick = {
                        editingArticle = null
                        showArticleDialog = true
                    },
                    modifier = Modifier.testTag("ventes_add_article_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Nouvel article")
                }
                VentesSubView.ANNULEES, VentesSubView.RECURRENTES -> Unit
                else -> FloatingActionButton(
                    onClick = {
                        val type = when (subView) {
                            VentesSubView.DEVIS -> SalesDocType.DEVIS
                            VentesSubView.COMMANDES -> SalesDocType.COMMANDE
                            VentesSubView.BL -> SalesDocType.BL
                            else -> SalesDocType.FACTURE_BROUILLON
                        }
                        onCreateDoc(type)
                    },
                    modifier = Modifier.testTag("ventes_add_doc_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Nouveau document")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Ventes",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Devis, commandes, bons de livraison, brouillons & articles",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VentesSubView.entries.forEach { tab ->
                        FilterChip(
                            selected = subView == tab,
                            onClick = { subView = tab },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("ventes_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                when (subView) {
                    VentesSubView.SYNTHESE -> {
                        val year = state.selectedYear
                        val monthly = remember(state.invoices, year) { state.invoiceMonthlySeries(year) }
                        val topClients = remember(state.invoices, state.contacts, year) {
                            state.activeInvoices
                                .filter { yearOf(it.invoice.dateMillis) == year }
                                .groupBy { state.contactName(it.invoice.contactId) }
                                .map { (k, v) -> k to round2(v.sumOf { it.invoice.totalTtc }) }
                                .sortedByDescending { it.second }
                                .take(5)
                        }
                        val topArticles = remember(state.invoices, year) {
                            state.activeInvoices
                                .filter { yearOf(it.invoice.dateMillis) == year }
                                .flatMap { it.sortedLines }
                                .filter { !it.isText && it.description.isNotBlank() }
                                .groupBy { it.description.lineSequence().first().take(48) }
                                .map { (k, v) -> k to round2(v.sumOf { it.lineTotalHt }) }
                                .sortedByDescending { it.second }
                                .take(5)
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                CardSurface(modifier = Modifier.fillMaxWidth()) {
                                    FilterChipRow(
                                        items = SyntheseMetric.entries,
                                        selected = metric,
                                        label = { it.label },
                                        onSelect = { metric = it }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val (bigVal, subText, series) = when (metric) {
                                        SyntheseMetric.TTC -> Triple(
                                            monthly.ttc.sum(),
                                            "Encaissé : ${Formatters.formatEuro(monthly.paid.sum())} • Reste dû : ${Formatters.formatEuro(monthly.due.sum())}",
                                            listOf(
                                                ChartSeries("Ventes TTC", monthly.ttc, MaterialTheme.colorScheme.primary),
                                                ChartSeries("Encaissements", monthly.paid, MaterialTheme.colorScheme.secondary)
                                            )
                                        )
                                        SyntheseMetric.HT -> Triple(
                                            monthly.ht.sum(),
                                            "TVA collectée : ${Formatters.formatEuro(monthly.tva.sum())}",
                                            listOf(
                                                ChartSeries("Ventes HT", monthly.ht, MaterialTheme.colorScheme.primary),
                                                ChartSeries("TVA", monthly.tva, MaterialTheme.colorScheme.secondary)
                                            )
                                        )
                                        SyntheseMetric.DUE -> Triple(
                                            monthly.due.sum(),
                                            "Factures en attente de règlement ($year)",
                                            listOf(
                                                ChartSeries("Reste dû", monthly.due, MaterialTheme.colorScheme.tertiary)
                                            )
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatEuro(bigVal),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = subText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    MonthlyAreaChart(
                                        series = series,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(onClick = onOpenFactures) {
                                        Text("Voir les factures comptabilisées")
                                    }
                                }
                            }

                            item {
                                CardSurface(modifier = Modifier.fillMaxWidth()) {
                                    Text("Création rapide", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(onClick = { onCreateDoc(SalesDocType.DEVIS) }) { Text("+ Devis") }
                                        OutlinedButton(onClick = { onCreateDoc(SalesDocType.COMMANDE) }) { Text("+ Commande") }
                                        OutlinedButton(onClick = { onCreateDoc(SalesDocType.BL) }) { Text("+ Bon livraison") }
                                        OutlinedButton(onClick = { onCreateDoc(SalesDocType.FACTURE_BROUILLON) }) { Text("+ Facture") }
                                    }
                                }
                            }

                            item {
                                TopBarListCard("Meilleurs clients (TTC)", topClients, MaterialTheme.colorScheme.primary)
                            }
                            item {
                                TopBarListCard("Meilleurs articles (HT)", topArticles, MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }

                    VentesSubView.DEVIS, VentesSubView.COMMANDES, VentesSubView.BL, VentesSubView.BROUILLONS -> {
                        val docType = when (subView) {
                            VentesSubView.DEVIS -> SalesDocType.DEVIS
                            VentesSubView.COMMANDES -> SalesDocType.COMMANDE
                            VentesSubView.BL -> SalesDocType.BL
                            else -> SalesDocType.FACTURE_BROUILLON
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchField(
                                query = search,
                                onQueryChange = { search = it },
                                placeholder = "Rechercher numéro, client, titre..."
                            )
                            if (docType == SalesDocType.DEVIS) {
                                FilterChipRow(
                                    items = listOf("tous" to "Tous", "en_cours" to "En cours", "accepte" to "Acceptés", "refuse" to "Refusés", "facture" to "Facturés"),
                                    selected = listOf("tous" to "Tous", "en_cours" to "En cours", "accepte" to "Acceptés", "refuse" to "Refusés", "facture" to "Facturés").first { it.first == devisStatusFilter },
                                    label = { it.second },
                                    onSelect = { devisStatusFilter = it.first }
                                )
                            }
                        }
                        val q = Formatters.normalizeAscii(search)
                        val docs = remember(state.salesDocs, docType, devisStatusFilter, q) {
                            state.salesDocs.filter { dw ->
                                dw.doc.docTypeEnum == docType &&
                                    (docType != SalesDocType.DEVIS || devisStatusFilter == "tous" || dw.doc.status == devisStatusFilter) &&
                                    (q.isBlank() || Formatters.normalizeAscii("${dw.doc.number} ${dw.doc.title} ${state.contactName(dw.doc.contactId)}").contains(q))
                            }.sortedByDescending { it.doc.dateMillis }
                        }
                        if (docs.isEmpty()) {
                            EmptyStateCard(
                                title = "Aucun ${docType.label.lowercase()}",
                                message = "Créez un document pour commencer la chaîne Devis → Commande → BL → Facture.",
                                actionLabel = "Créer ${docType.label}",
                                onAction = { onCreateDoc(docType) },
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(docs, key = { it.doc.id }) { dw ->
                                    SalesDocCard(
                                        docWithLines = dw,
                                        clientName = state.contactName(dw.doc.contactId),
                                        onEdit = { onEditDoc(dw) },
                                        onPdf = { viewModel.shareSalesDocPdf(context, dw) },
                                        onStatusChange = { st -> viewModel.setSalesDocStatus(dw.doc.id, st) },
                                        onConvert = { target -> viewModel.convertSalesDoc(dw.doc.id, target) },
                                        onComptabiliser = { viewModel.comptabiliserSalesDoc(dw.doc.id) },
                                        onDelete = { deleteDocTarget = dw }
                                    )
                                }
                            }
                        }
                    }

                    VentesSubView.RECURRENTES -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.runRecurringNow() },
                                modifier = Modifier.testTag("ventes_run_recurring_btn")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Générer les échéances dues")
                            }
                        }
                        if (state.recurring.isEmpty()) {
                            EmptyStateCard(
                                title = "Aucune facture récurrente",
                                message = "Créez une facture récurrente depuis l'éditeur de facture ou depuis le menu d'une facture comptabilisée.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.recurring, key = { it.id }) { rec ->
                                    CardSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    state.contactName(rec.contactId),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    rec.title.ifBlank { "Facture récurrente" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    "${rec.freqEnum.label} • Prochaine : ${Formatters.formatDate(rec.nextDateMillis)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            StatusPill(
                                                text = if (rec.active) "Active" else "Suspendue",
                                                background = if (rec.active) StatusPaidBg else StatusDraftBg,
                                                foreground = if (rec.active) StatusPaid else StatusDraft
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = { viewModel.toggleRecurring(rec.id, !rec.active) }) {
                                                Icon(Icons.Outlined.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (rec.active) "Suspendre" else "Réactiver")
                                            }
                                            IconButton(onClick = { deleteRecTarget = rec }) {
                                                Icon(
                                                    Icons.Outlined.Delete,
                                                    contentDescription = "Supprimer récurrence",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VentesSubView.ANNULEES -> {
                        val cancelled = state.cancelledInvoices
                        if (cancelled.isEmpty()) {
                            EmptyStateCard(
                                title = "Aucune facture annulée",
                                message = "Les numéros annulés restent réservés et des écritures inverses sont passées au journal.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(cancelled, key = { it.invoice.id }) { invFull ->
                                    val inv = invFull.invoice
                                    CardSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(inv.number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(state.contactName(inv.contactId), style = MaterialTheme.typography.bodySmall)
                                                Text(
                                                    "Émise ${Formatters.formatDate(inv.dateMillis)} • Annulée ${inv.cancelledDateMillis?.let { Formatters.formatDate(it) } ?: ""}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    Formatters.formatEuro(inv.totalTtc),
                                                    style = MonoAmountStyle.copy(textDecoration = TextDecoration.LineThrough),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                StatusPill(text = "Annulée", background = StatusOverdueBg, foreground = StatusOverdue)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = { viewModel.shareInvoicePdf(context, invFull) }) {
                                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("PDF")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VentesSubView.ARTICLES -> {
                        val q = Formatters.normalizeAscii(search)
                        val arts = remember(state.articles, q) {
                            state.articles.filter {
                                q.isBlank() || Formatters.normalizeAscii("${it.code} ${it.label} ${it.description}").contains(q)
                            }.sortedBy { it.label.lowercase() }
                        }
                        SearchField(
                            query = search,
                            onQueryChange = { search = it },
                            placeholder = "Rechercher un article...",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        if (arts.isEmpty()) {
                            EmptyStateCard(
                                title = "Catalogue articles vide",
                                message = "Créez vos prestations types pour préremplir rapidement vos devis et factures.",
                                actionLabel = "Nouvel article",
                                onAction = {
                                    editingArticle = null
                                    showArticleDialog = true
                                },
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(arts, key = { it.id }) { art ->
                                    CardSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                editingArticle = art
                                                showArticleDialog = true
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    listOf(art.code, art.label).filter { it.isNotBlank() }.joinToString(" • "),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "${art.unit} • TVA ${Formatters.formatVatRate(art.vatRate)} • Compte ${art.accountCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(Formatters.formatEuro(art.priceHt), style = MonoAmountStyle)
                                                Text("HT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = { deleteArtTarget = art }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Supprimer article", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showArticleDialog) {
        ArticleEditorDialog(
            initial = editingArticle ?: ArticleEntity(
                code = "",
                label = "",
                description = "",
                unit = "forfait",
                priceHt = 0.0,
                vatRate = state.profile.defaultVatRate,
                accountCode = "706000",
                active = true
            ),
            onDismiss = { showArticleDialog = false },
            onSave = {
                viewModel.saveArticle(it)
                showArticleDialog = false
            }
        )
    }

    deleteDocTarget?.let { target ->
        ConfirmDialog(
            title = "Supprimer le document",
            message = "Supprimer ${target.doc.number.ifBlank { "ce brouillon" }} ?",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteSalesDoc(target.doc.id)
                deleteDocTarget = null
            },
            onDismiss = { deleteDocTarget = null }
        )
    }

    deleteRecTarget?.let { rec ->
        ConfirmDialog(
            title = "Supprimer la récurrence",
            message = "Supprimer cette règle de facturation récurrente ? Les brouillons déjà créés seront conservés.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteRecurring(rec.id)
                deleteRecTarget = null
            },
            onDismiss = { deleteRecTarget = null }
        )
    }

    deleteArtTarget?.let { art ->
        ConfirmDialog(
            title = "Supprimer l'article",
            message = "Supprimer « ${art.label} » du catalogue ?",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteArticle(art)
                deleteArtTarget = null
            },
            onDismiss = { deleteArtTarget = null }
        )
    }
}

@Composable
private fun TopBarListCard(
    title: String,
    items: List<Pair<String, Double>>,
    barColor: androidx.compose.ui.graphics.Color
) {
    CardSurface(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        if (items.isEmpty()) {
            Text(
                "Aucune donnée sur cette année.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val max = items.maxOf { it.second }.coerceAtLeast(1.0)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { (label, value) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatEuroCompact(value),
                                style = MonoAmountStyle
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (value / max).toFloat().coerceIn(0f, 1f) },
                            color = barColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesDocCard(
    docWithLines: SalesDocWithLines,
    clientName: String,
    onEdit: () -> Unit,
    onPdf: () -> Unit,
    onStatusChange: (String) -> Unit,
    onConvert: (SalesDocType) -> Unit,
    onComptabiliser: () -> Unit,
    onDelete: () -> Unit
) {
    val d = docWithLines.doc
    var menuExpanded by remember { mutableStateOf(false) }
    val (stLabel, stColor, stBg) = when (d.status) {
        "accepte" -> Triple("Accepté", StatusPaid, StatusPaidBg)
        "refuse" -> Triple("Refusé", StatusOverdue, StatusOverdueBg)
        "facture", "facturee" -> Triple("Facturé", StatusSent, StatusSentBg)
        "livree", "livre" -> Triple("Livré", StatusPaid, StatusPaidBg)
        "a_livrer" -> Triple("À livrer", StatusPending, StatusPendingBg)
        "brouillon" -> Triple("Brouillon", StatusDraft, StatusDraftBg)
        else -> Triple("En cours", StatusSent, StatusSentBg)
    }
    CardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("sales_doc_card_${d.id}")
    ) {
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
                        text = d.number.ifBlank { "Brouillon" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(text = stLabel, background = stBg, foreground = stColor)
                }
                Text(
                    text = clientName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (d.title.isNotBlank()) {
                    Text(
                        text = d.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = Formatters.formatDate(d.dateMillis) +
                        (if (d.linkedInvoiceNumber.isNotBlank()) " → ${d.linkedInvoiceNumber}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formatters.formatEuro(d.totalTtc), style = MonoAmountStyle)
                Text(
                    "HT ${Formatters.formatEuroCompact(d.subtotalHt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Actions")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Modifier") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Partager PDF") },
                        leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                        onClick = { menuExpanded = false; onPdf() }
                    )
                    when (d.docTypeEnum) {
                        SalesDocType.DEVIS -> {
                            if (d.status == "en_cours") {
                                DropdownMenuItem(
                                    text = { Text("Marquer accepté") },
                                    leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                                    onClick = { menuExpanded = false; onStatusChange("accepte") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Marquer refusé") },
                                    onClick = { menuExpanded = false; onStatusChange("refuse") }
                                )
                            }
                            if (d.status == "accepte") {
                                DropdownMenuItem(
                                    text = { Text("Transformer en commande") },
                                    onClick = { menuExpanded = false; onConvert(SalesDocType.COMMANDE) }
                                )
                            }
                            if (d.status == "en_cours" || d.status == "accepte") {
                                DropdownMenuItem(
                                    text = { Text("Créer un brouillon de facture") },
                                    onClick = { menuExpanded = false; onConvert(SalesDocType.FACTURE_BROUILLON) }
                                )
                            }
                        }
                        SalesDocType.COMMANDE -> {
                            if (d.status == "en_cours") {
                                DropdownMenuItem(
                                    text = { Text("Créer un bon de livraison") },
                                    onClick = { menuExpanded = false; onConvert(SalesDocType.BL) }
                                )
                            }
                            if (d.status != "facturee") {
                                DropdownMenuItem(
                                    text = { Text("Facturer") },
                                    onClick = { menuExpanded = false; onConvert(SalesDocType.FACTURE_BROUILLON) }
                                )
                            }
                        }
                        SalesDocType.BL -> {
                            if (d.status == "a_livrer") {
                                DropdownMenuItem(
                                    text = { Text("Marquer comme livré") },
                                    onClick = { menuExpanded = false; onStatusChange("livre") }
                                )
                            }
                            if (d.status != "facture") {
                                DropdownMenuItem(
                                    text = { Text("Facturer") },
                                    onClick = { menuExpanded = false; onConvert(SalesDocType.FACTURE_BROUILLON) }
                                )
                            }
                        }
                        SalesDocType.FACTURE_BROUILLON -> {
                            DropdownMenuItem(
                                text = { Text("Comptabiliser la facture", fontWeight = FontWeight.Bold) },
                                leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                                onClick = { menuExpanded = false; onComptabiliser() }
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleEditorDialog(
    initial: ArticleEntity,
    onDismiss: () -> Unit,
    onSave: (ArticleEntity) -> Unit
) {
    var code by remember { mutableStateOf(initial.code) }
    var label by remember { mutableStateOf(initial.label) }
    var desc by remember { mutableStateOf(initial.description) }
    var unit by remember { mutableStateOf(initial.unit.ifBlank { "forfait" }) }
    var price by remember { mutableStateOf(if (initial.priceHt > 0) Formatters.formatPlainDecimal(initial.priceHt) else "") }
    var vatRate by remember { mutableStateOf(initial.vatRate) }
    var account by remember { mutableStateOf(initial.accountCode.ifBlank { "706000" }) }
    var active by remember { mutableStateOf(initial.active) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nouvel article" else "Modifier l'article") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Code") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unité") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                FilterChipRow(
                    items = SERVICE_UNITS,
                    selected = unit,
                    label = { it },
                    onSelect = { unit = it }
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Désignation *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Prix HT (€)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = account,
                        onValueChange = { account = it },
                        label = { Text("Compte") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                FilterChipRow(
                    items = VAT_RATES,
                    selected = vatRate,
                    label = { Formatters.formatVatRate(it) },
                    onSelect = { vatRate = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Actif")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (label.trim().isNotEmpty()) {
                        onSave(
                            initial.copy(
                                code = code.trim(),
                                label = label.trim(),
                                description = desc.trim(),
                                unit = unit.trim().ifBlank { "forfait" },
                                priceHt = Formatters.parseDoubleInput(price).coerceAtLeast(0.0),
                                vatRate = vatRate,
                                accountCode = account.trim().ifBlank { "706000" },
                                active = active
                            )
                        )
                    }
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
