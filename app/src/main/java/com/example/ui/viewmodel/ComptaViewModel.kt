package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.accounting.AccountingEngine
import com.example.data.accounting.round2
import com.example.data.accounting.yearOf
import com.example.data.local.ArticleEntity
import com.example.data.local.BackupSnapshot
import com.example.data.local.BankLineEntity
import com.example.data.local.BankStatementEntity
import com.example.data.local.ClosedYearEntity
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.ComptaRepository
import com.example.data.local.ContactEntity
import com.example.data.local.CustomAccountEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceFull
import com.example.data.local.InvoicePaymentEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.ManualJournalDraftRow
import com.example.data.local.PendingEntryEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.RecurringFreq
import com.example.data.local.RecurringInvoiceEntity
import com.example.data.local.SalesDocEntity
import com.example.data.local.SalesDocLineEntity
import com.example.data.local.SalesDocType
import com.example.data.local.SalesDocWithLines
import com.example.data.local.TvaSessionEntity
import com.example.util.ExportManager
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MonthlyInvoiceSeries(
    val ht: List<Double>,
    val tva: List<Double>,
    val ttc: List<Double>,
    val paid: List<Double>,
    val due: List<Double>
)

data class ComptaUiState(
    val profile: CompanyProfileEntity = CompanyProfileEntity(),
    val contacts: List<ContactEntity> = emptyList(),
    val articles: List<ArticleEntity> = emptyList(),
    val salesDocs: List<SalesDocWithLines> = emptyList(),
    val recurring: List<RecurringInvoiceEntity> = emptyList(),
    val invoices: List<InvoiceFull> = emptyList(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val journal: List<JournalEntryEntity> = emptyList(),
    val bankStatements: List<BankStatementEntity> = emptyList(),
    val bankLines: List<BankLineEntity> = emptyList(),
    val pendingEntries: List<PendingEntryEntity> = emptyList(),
    val tvaSessions: List<TvaSessionEntity> = emptyList(),
    val closedYears: List<ClosedYearEntity> = emptyList(),
    val customAccounts: List<CustomAccountEntity> = emptyList(),
    val selectedYear: Int = Formatters.currentYear(),
    val isLoaded: Boolean = false
) {
    val activeInvoices: List<InvoiceFull>
        get() = invoices.filter { !it.invoice.cancelled }

    val cancelledInvoices: List<InvoiceFull>
        get() = invoices.filter { it.invoice.cancelled }

    val overdueInvoices: List<InvoiceFull>
        get() = activeInvoices.filter {
            !it.invoice.isSettled && Formatters.daysDelayFrom(it.invoice.dueDateMillis) > 0
        }

    val isYearClosed: Boolean
        get() = closedYears.any { it.year == selectedYear }

    val caEncaisse: Double
        get() = round2(activeInvoices.sumOf { it.invoice.amountPaid })

    val achatsDecaisses: Double
        get() = round2(purchases.filter { !it.cancelled }.sumOf { it.totalTtc })

    private val plPair: Pair<Double, Double>
        get() = AccountingEngine.computeProfitLoss(journal, selectedYear)

    val produitsHt: Double
        get() = plPair.first

    val chargesHt: Double
        get() = plPair.second

    val resultatNet: Double
        get() = round2(produitsHt - chargesHt)

    val creancesRestantDu: Double
        get() = round2(activeInvoices.sumOf { it.invoice.remainingDue.coerceAtLeast(0.0) })

    val unreconciledBankCount: Int
        get() = bankLines.count { !it.reconciled && !it.ignoredDuplicate }

    val pendingCount: Int
        get() = pendingEntries.count { it.status == "pending_validation" }

    val customAccountMap: Map<String, String>
        get() = customAccounts.associate { it.code to it.label }

    fun contactName(contactId: Long): String {
        return contacts.firstOrNull { it.id == contactId }?.name ?: "Contact #$contactId"
    }

    fun invoiceMonthlySeries(year: Int): MonthlyInvoiceSeries {
        val ht = DoubleArray(12)
        val tva = DoubleArray(12)
        val ttc = DoubleArray(12)
        val paid = DoubleArray(12)
        val due = DoubleArray(12)

        activeInvoices.forEach { full ->
            val inv = full.invoice
            if (yearOf(inv.dateMillis) == year) {
                val m = Formatters.monthIndexOf(inv.dateMillis).coerceIn(0, 11)
                ht[m] += inv.subtotalHt
                tva[m] += inv.vatAmount
                ttc[m] += inv.totalTtc
                due[m] += inv.remainingDue.coerceAtLeast(0.0)
            }
            var countedPaid = 0.0
            full.activePayments.forEach { p ->
                countedPaid += p.amount
                if (yearOf(p.dateMillis) == year) {
                    val pm = Formatters.monthIndexOf(p.dateMillis).coerceIn(0, 11)
                    paid[pm] += p.amount
                }
            }
            val legacy = round2(inv.amountPaid - countedPaid)
            if (legacy > 0.005 && yearOf(inv.dateMillis) == year) {
                val m = Formatters.monthIndexOf(inv.dateMillis).coerceIn(0, 11)
                paid[m] += legacy
            }
        }
        return MonthlyInvoiceSeries(
            ht = ht.map(::round2),
            tva = tva.map(::round2),
            ttc = ttc.map(::round2),
            paid = paid.map(::round2),
            due = due.map(::round2)
        )
    }

    fun monthlyExpenses(year: Int): List<Double> {
        val totals = DoubleArray(12)
        purchases.filter { !it.cancelled && yearOf(it.dateMillis) == year }.forEach { p ->
            val m = Formatters.monthIndexOf(p.dateMillis).coerceIn(0, 11)
            totals[m] += p.totalTtc
        }
        return totals.map(::round2)
    }
}

private data class PartA(
    val profile: CompanyProfileEntity,
    val contacts: List<ContactEntity>,
    val articles: List<ArticleEntity>,
    val salesDocs: List<SalesDocWithLines>,
    val recurring: List<RecurringInvoiceEntity>
)

private data class PartB(
    val invoices: List<InvoiceFull>,
    val purchases: List<PurchaseEntity>,
    val journal: List<JournalEntryEntity>,
    val bankStatements: List<BankStatementEntity>,
    val bankLines: List<BankLineEntity>
)

private data class PartC(
    val pendingEntries: List<PendingEntryEntity>,
    val tvaSessions: List<TvaSessionEntity>,
    val closedYears: List<ClosedYearEntity>,
    val customAccounts: List<CustomAccountEntity>,
    val selectedYear: Int
)

class ComptaViewModel(
    private val repo: ComptaRepository
) : ViewModel() {

    private val _selectedYear = MutableStateFlow(Formatters.currentYear())
    private val _isLoaded = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val partA = combine(
        repo.profile,
        repo.contacts,
        repo.articles,
        repo.salesDocs,
        repo.recurring
    ) { profile, contacts, articles, docs, rec ->
        PartA(profile ?: CompanyProfileEntity(), contacts, articles, docs, rec)
    }

    private val partB = combine(
        repo.invoices,
        repo.purchases,
        repo.journal,
        repo.bankStatements,
        repo.bankLines
    ) { invoices, purchases, journal, stmts, lines ->
        PartB(invoices, purchases, journal, stmts, lines)
    }

    private val partC = combine(
        repo.pendingEntries,
        repo.tvaSessions,
        repo.closedYears,
        repo.customAccounts,
        _selectedYear
    ) { pending, tva, closed, custom, year ->
        PartC(pending, tva, closed, custom, year)
    }

    val uiState: StateFlow<ComptaUiState> = combine(partA, partB, partC, _isLoaded) { a, b, c, loaded ->
        ComptaUiState(
            profile = a.profile,
            contacts = a.contacts,
            articles = a.articles,
            salesDocs = a.salesDocs,
            recurring = a.recurring,
            invoices = b.invoices,
            purchases = b.purchases,
            journal = b.journal,
            bankStatements = b.bankStatements,
            bankLines = b.bankLines,
            pendingEntries = c.pendingEntries,
            tvaSessions = c.tvaSessions,
            closedYears = c.closedYears,
            customAccounts = c.customAccounts,
            selectedYear = c.selectedYear,
            isLoaded = loaded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ComptaUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureDefaults()
            _isLoaded.value = true
            val generated = repo.runRecurringDue()
            if (generated > 0) {
                emit("$generated facture(s) récurrente(s) générée(s) en brouillon")
            }
        }
    }

    fun emit(msg: String) {
        _messages.tryEmit(msg)
    }

    fun setSelectedYear(year: Int) {
        _selectedYear.value = year
    }

    // region Contacts
    fun saveContact(contact: ContactEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveContact(contact)
                .onSuccess {
                    emit(if (contact.id == 0L) "Contact créé" else "Contact mis à jour")
                    onDone()
                }
                .onFailure { emit(it.message ?: "Erreur lors de l'enregistrement du contact") }
        }
    }

    fun deleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repo.deleteContact(contact)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Suppression impossible") }
        }
    }
    // endregion

    // region Articles
    fun saveArticle(article: ArticleEntity) {
        viewModelScope.launch {
            repo.saveArticle(article)
                .onSuccess { emit(if (article.id == 0L) "Article créé" else "Article mis à jour") }
                .onFailure { emit(it.message ?: "Erreur lors de l'enregistrement de l'article") }
        }
    }

    fun toggleArticle(article: ArticleEntity) {
        viewModelScope.launch {
            repo.toggleArticle(article)
            emit(if (article.active) "Article désactivé" else "Article activé")
        }
    }

    fun deleteArticle(article: ArticleEntity) {
        viewModelScope.launch {
            repo.deleteArticle(article)
            emit("Article supprimé")
        }
    }
    // endregion

    // region Documents de vente
    fun saveSalesDoc(
        doc: SalesDocEntity,
        lines: List<SalesDocLineEntity>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.saveSalesDoc(doc, lines)
                .onSuccess {
                    emit("Document enregistré")
                    onDone()
                }
                .onFailure { emit(it.message ?: "Erreur lors de l'enregistrement du document") }
        }
    }

    fun deleteSalesDoc(docId: Long) {
        val dw = uiState.value.salesDocs.firstOrNull { it.doc.id == docId } ?: return
        viewModelScope.launch {
            repo.deleteSalesDoc(dw)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Suppression impossible") }
        }
    }

    fun setSalesDocStatus(docId: Long, status: String) {
        val doc = uiState.value.salesDocs.firstOrNull { it.doc.id == docId }?.doc ?: return
        viewModelScope.launch {
            repo.setSalesDocStatus(doc, status)
            emit("Statut mis à jour")
        }
    }

    fun convertSalesDoc(docId: Long, targetType: SalesDocType) {
        val dw = uiState.value.salesDocs.firstOrNull { it.doc.id == docId } ?: return
        viewModelScope.launch {
            repo.convertSalesDoc(dw, targetType)
                .onSuccess { emit("${targetType.label} créé") }
                .onFailure { emit(it.message ?: "Conversion impossible") }
        }
    }

    fun comptabiliserSalesDoc(docId: Long) {
        val dw = uiState.value.salesDocs.firstOrNull { it.doc.id == docId } ?: return
        viewModelScope.launch {
            repo.comptabiliserSalesDoc(dw)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Comptabilisation impossible") }
        }
    }

    fun createDirectInvoice(
        contact: ContactEntity,
        title: String,
        dateMillis: Long,
        dueDateMillis: Long,
        operationNature: String,
        notes: String,
        lines: List<SalesDocLineEntity>,
        createRecurringFreq: RecurringFreq? = null,
        recurringEndMillis: Long? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.createDirectInvoice(
                contact = contact,
                title = title,
                dateMillis = dateMillis,
                dueDateMillis = dueDateMillis,
                operationNature = operationNature,
                notes = notes,
                lines = lines,
                createRecurringFreq = createRecurringFreq,
                recurringEndMillis = recurringEndMillis
            )
                .onSuccess {
                    emit(it)
                    onDone()
                }
                .onFailure { emit(it.message ?: "Création impossible") }
        }
    }

    fun runRecurringNow() {
        viewModelScope.launch {
            val n = repo.runRecurringDue()
            emit(
                if (n > 0) "$n facture(s) récurrente(s) générée(s)"
                else "Aucune récurrence arrivée à échéance"
            )
        }
    }

    fun toggleRecurring(recId: Long, active: Boolean) {
        val rec = uiState.value.recurring.firstOrNull { it.id == recId } ?: return
        if (rec.active == active) return
        viewModelScope.launch {
            repo.toggleRecurring(rec)
            emit(if (active) "Récurrence réactivée" else "Récurrence suspendue")
        }
    }

    fun deleteRecurring(recId: Long) {
        val rec = uiState.value.recurring.firstOrNull { it.id == recId } ?: return
        viewModelScope.launch {
            repo.deleteRecurring(rec)
            emit("Récurrence supprimée")
        }
    }

    fun makeRecurringFromInvoice(invFull: InvoiceFull, freq: RecurringFreq = RecurringFreq.MENSUELLE) {
        viewModelScope.launch {
            repo.makeRecurringFromInvoice(invFull, freq)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Impossible de créer la récurrence") }
        }
    }
    // endregion

    // region Factures comptabilisées & Relances
    fun toggleInvoiceSent(invoice: InvoiceEntity) {
        viewModelScope.launch {
            repo.toggleInvoiceSent(invoice)
            emit(
                if (!invoice.sent) "Facture ${invoice.number} marquée envoyée"
                else "Facture ${invoice.number} marquée non envoyée"
            )
        }
    }

    fun logReminderSent(invoice: InvoiceEntity) {
        viewModelScope.launch {
            repo.logReminderSent(invoice)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Erreur lors de l'enregistrement de la relance") }
        }
    }

    fun registerPayment(
        invoice: InvoiceEntity,
        dateMillis: Long,
        amount: Double,
        mode: String,
        reference: String,
        bankCode: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.registerInvoicePayment(invoice, dateMillis, amount, mode, reference, bankCode, null)
                .onSuccess {
                    emit(it)
                    onDone()
                }
                .onFailure { emit(it.message ?: "Erreur lors du règlement") }
        }
    }

    fun cancelPayment(invoice: InvoiceEntity, payment: InvoicePaymentEntity) {
        viewModelScope.launch {
            repo.cancelInvoicePayment(invoice, payment)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Annulation impossible") }
        }
    }

    fun cancelInvoice(invFull: InvoiceFull) {
        viewModelScope.launch {
            repo.cancelInvoice(invFull)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Annulation impossible") }
        }
    }
    // endregion

    // region Achats & Journal
    fun savePurchase(
        dateMillis: Long,
        supplier: String,
        accountCode: String,
        label: String,
        refPiece: String,
        paymentMode: String,
        amountHt: Double,
        vatRate: Double,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.savePurchase(dateMillis, supplier, accountCode, label, refPiece, paymentMode, amountHt, vatRate)
                .onSuccess {
                    emit(it)
                    onDone()
                }
                .onFailure { emit(it.message ?: "Enregistrement impossible") }
        }
    }

    fun cancelPurchase(purchase: PurchaseEntity) {
        viewModelScope.launch {
            repo.cancelPurchase(purchase)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Annulation impossible") }
        }
    }

    fun saveManualJournal(
        journalCode: String,
        dateMillis: Long,
        pieceRef: String,
        rows: List<ManualJournalDraftRow>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.saveManualJournalEntry(journalCode, dateMillis, pieceRef, rows)
                .onSuccess {
                    emit(it)
                    onDone()
                }
                .onFailure { emit(it.message ?: "Écriture invalide") }
        }
    }
    // endregion

    // region Banque
    fun importBankCsv(fileName: String, rawText: String) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) { ExportManager.parseBankCsv(rawText) }
            if (parsed.lines.isEmpty()) {
                emit("Aucune opération valide détectée dans le fichier CSV")
                return@launch
            }
            repo.importBankCsvLines(
                fileName = fileName,
                lines = parsed.lines,
                openingBalance = parsed.openingBalance,
                closingBalance = parsed.closingBalance,
                iban = uiState.value.profile.iban
            )
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Import CSV impossible") }
        }
    }

    fun deleteBankStatement(stmt: BankStatementEntity) {
        viewModelScope.launch {
            repo.deleteBankStatement(stmt)
            emit("Relevé supprimé")
        }
    }

    fun reconcileProposal(bankLine: BankLineEntity, kind: String, targetId: Long) {
        viewModelScope.launch {
            repo.reconcileProposal(bankLine, kind, targetId)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Rapprochement impossible") }
        }
    }

    fun sendBankLineToPending(
        bankLine: BankLineEntity,
        accountCode: String,
        vatRate: Double,
        supplier: String,
        confidence: String,
        note: String
    ) {
        viewModelScope.launch {
            repo.sendBankLineToPending(bankLine, accountCode, vatRate, supplier, confidence, note)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Envoi impossible") }
        }
    }

    fun validatePendingEntry(entry: PendingEntryEntity) {
        viewModelScope.launch {
            repo.validatePendingEntry(entry)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Validation impossible") }
        }
    }

    fun rejectPendingEntry(entry: PendingEntryEntity) {
        viewModelScope.launch {
            repo.rejectPendingEntry(entry)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Rejet impossible") }
        }
    }
    // endregion

    // region TVA
    fun createTvaSession(periodEndMillis: Long, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            repo.createTvaSession(periodEndMillis)
                .onSuccess {
                    emit("Déclaration de TVA créée")
                    onCreated(it)
                }
                .onFailure { emit(it.message ?: "Création impossible") }
        }
    }

    fun updateTvaDraft(
        session: TvaSessionEntity,
        otherDeductible: Double,
        prevCredit: Double,
        refund: Double
    ) {
        viewModelScope.launch {
            repo.updateTvaDraft(session, otherDeductible, prevCredit, refund)
        }
    }

    fun validateTvaSession(session: TvaSessionEntity) {
        viewModelScope.launch {
            repo.validateTvaSession(session)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Validation impossible") }
        }
    }

    fun setTvaSessionPaid(session: TvaSessionEntity, paid: Boolean) {
        viewModelScope.launch {
            repo.setTvaSessionPaid(session, paid)
            emit(if (paid) "Déclaration marquée payée" else "Déclaration marquée non payée")
        }
    }

    fun deleteTvaSession(session: TvaSessionEntity) {
        viewModelScope.launch {
            repo.deleteTvaSession(session)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Suppression impossible") }
        }
    }
    // endregion

    // region États
    fun closeFiscalYear(year: Int) {
        viewModelScope.launch {
            repo.closeFiscalYear(year)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Clôture impossible") }
        }
    }

    fun saveCustomAccount(code: String, label: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveCustomAccount(code, label)
                .onSuccess {
                    emit(it)
                    onDone()
                }
                .onFailure { emit(it.message ?: "Compte invalide") }
        }
    }

    fun deleteCustomAccount(account: CustomAccountEntity) {
        viewModelScope.launch {
            repo.deleteCustomAccount(account)
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Suppression impossible") }
        }
    }
    // endregion

    // region Paramètres & Sauvegarde
    fun saveProfile(profile: CompanyProfileEntity) {
        viewModelScope.launch {
            repo.saveProfile(profile)
            emit("Coordonnées enregistrées")
        }
    }

    fun resetBlank() {
        viewModelScope.launch {
            repo.resetBlank()
                .onSuccess { emit(it) }
                .onFailure { emit(it.message ?: "Réinitialisation impossible") }
        }
    }

    suspend fun buildBackupJson(): String {
        val snap: BackupSnapshot = repo.exportSnapshot()
        repo.updateBackupTimestamp(System.currentTimeMillis())
        return withContext(Dispatchers.Default) { ExportManager.buildBackupJson(snap) }
    }

    fun restoreBackupJson(rawJson: String) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) { ExportManager.parseBackupJson(rawJson) }
            parsed.onSuccess { snap ->
                repo.restoreSnapshot(snap)
                    .onSuccess { emit(it) }
                    .onFailure { emit(it.message ?: "Restauration impossible") }
            }.onFailure {
                emit(it.message ?: "Fichier de sauvegarde invalide")
            }
        }
    }
    // endregion

    // region Exports & PDF
    fun shareSalesDocPdf(context: Context, docWithLines: SalesDocWithLines) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    ExportManager.generateSalesDocPdf(context, uiState.value.profile, docWithLines)
                }
                ExportManager.sharePdfFile(
                    context,
                    file,
                    "${docWithLines.doc.docTypeEnum.label} ${docWithLines.doc.number}"
                )
            } catch (e: Exception) {
                emit(e.message ?: "Génération PDF impossible")
            }
        }
    }

    fun shareInvoicePdf(context: Context, invFull: InvoiceFull) {
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    ExportManager.generateInvoicePdf(context, uiState.value.profile, invFull)
                }
                ExportManager.sharePdfFile(context, file, "Facture ${invFull.invoice.number}")
            } catch (e: Exception) {
                emit(e.message ?: "Génération PDF impossible")
            }
        }
    }

    fun buildFecExport(year: Int): Pair<ByteArray, String> {
        val state = uiState.value
        val (bytes, _) = ExportManager.buildFecBytes(
            profile = state.profile,
            entries = state.journal,
            customAccounts = state.customAccountMap,
            year = year
        )
        return bytes to ExportManager.fecFileName(state.profile, year)
    }

    fun buildInvoicesCsv(): ByteArray = ExportManager.buildInvoicesCsv(uiState.value.activeInvoices)

    fun buildContactsCsv(): ByteArray = ExportManager.buildContactsCsv(uiState.value.contacts)

    fun buildPurchasesCsv(): ByteArray = ExportManager.buildPurchasesCsv(uiState.value.purchases)

    fun buildJournalCsv(): ByteArray {
        val s = uiState.value
        return ExportManager.buildJournalCsv(s.journal, s.customAccountMap, s.profile.bankName)
    }

    fun buildBalanceCsv(year: Int): ByteArray {
        val s = uiState.value
        val rows = AccountingEngine.buildBalance(s.journal, year, s.profile.bankName, s.customAccountMap)
        return ExportManager.buildBalanceCsv(rows)
    }
    // endregion

    class Factory(private val repo: ComptaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ComptaViewModel(repo) as T
        }
    }
}
