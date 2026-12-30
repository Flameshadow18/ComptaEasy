package com.example.data.local

import com.example.data.accounting.AccountingEngine
import com.example.data.accounting.round2
import com.example.data.accounting.yearOf
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.abs

data class ManualJournalDraftRow(
    val id: Long,
    val accountCode: String = "",
    val label: String = "",
    val debit: String = "",
    val credit: String = ""
)

class ComptaRepository(private val dao: ComptaDao) {

    val profile: Flow<CompanyProfileEntity?> = dao.observeProfile()
    val contacts: Flow<List<ContactEntity>> = dao.observeContacts()
    val articles: Flow<List<ArticleEntity>> = dao.observeArticles()
    val salesDocs: Flow<List<SalesDocWithLines>> = dao.observeSalesDocs()
    val recurring: Flow<List<RecurringInvoiceEntity>> = dao.observeRecurring()
    val invoices: Flow<List<InvoiceFull>> = dao.observeInvoices()
    val purchases: Flow<List<PurchaseEntity>> = dao.observePurchases()
    val journal: Flow<List<JournalEntryEntity>> = dao.observeJournal()
    val bankStatements: Flow<List<BankStatementEntity>> = dao.observeBankStatements()
    val bankLines: Flow<List<BankLineEntity>> = dao.observeBankLines()
    val pendingEntries: Flow<List<PendingEntryEntity>> = dao.observePendingEntries()
    val tvaSessions: Flow<List<TvaSessionEntity>> = dao.observeTvaSessions()
    val closedYears: Flow<List<ClosedYearEntity>> = dao.observeClosedYears()
    val customAccounts: Flow<List<CustomAccountEntity>> = dao.observeCustomAccounts()

    suspend fun ensureDefaults() {
        val existing = dao.getProfileOnce()
        if (existing == null) {
            dao.upsertProfile(CompanyProfileEntity())
        } else if (existing.isLegacyDefaultProfile()) {
            dao.upsertProfile(
                CompanyProfileEntity(
                    id = 1,
                    bankAccountCode = existing.bankAccountCode.ifBlank { "512100" },
                    vatExempt = existing.vatExempt,
                    defaultVatRate = existing.defaultVatRate,
                    paymentTermsDays = existing.paymentTermsDays,
                    invoiceFooter = existing.invoiceFooter,
                    lastBackupMillis = existing.lastBackupMillis
                )
            )
        }
    }

    private fun CompanyProfileEntity.isLegacyDefaultProfile(): Boolean {
        val normalizedName = companyName.trim().uppercase()
        val normalizedSiret = siret.replace(Regex("\\s+"), "")
        val normalizedEmail = email.trim().lowercase()
        return normalizedName == "JACQUET NETTOYAGE - HALY JACQUET" ||
            normalizedSiret == "41936722200041" ||
            normalizedEmail == "jacquet.nettoyage@gmail.com"
    }

    suspend fun getProfileOnce(): CompanyProfileEntity {
        return dao.getProfileOnce() ?: CompanyProfileEntity().also { dao.upsertProfile(it) }
    }

    suspend fun saveProfile(profile: CompanyProfileEntity) {
        dao.upsertProfile(profile.copy(id = 1))
    }

    suspend fun updateBackupTimestamp(timestamp: Long = System.currentTimeMillis()) {
        val current = getProfileOnce()
        dao.upsertProfile(current.copy(lastBackupMillis = timestamp))
    }

    suspend fun resetBlank(): Result<String> {
        dao.resetAllData(CompanyProfileEntity())
        return Result.success("Application réinitialisée à zéro")
    }

    private suspend fun isYearClosed(year: Int): Boolean {
        return dao.getAllClosedYearsOnce().any { it.year == year }
    }

    private suspend fun requireOpenYear(dateMillis: Long): String? {
        val y = yearOf(dateMillis)
        return if (isYearClosed(y)) {
            "L'exercice $y est clôturé définitivement : saisissez une régularisation sur un exercice ouvert."
        } else null
    }

    private suspend fun nextEntryNumber(): Int {
        return (dao.getMaxEntryNumber() ?: 0) + 1
    }

    private suspend fun bankAccountCode(): String {
        return getProfileOnce().bankAccountCode.ifBlank { "512100" }
    }

    // region Contacts
    suspend fun saveContact(contact: ContactEntity): Result<Long> {
        val cleanName = if (contact.kindEnum == ContactKind.PARTICULIER) {
            listOf(contact.lastName.trim(), contact.firstName.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .ifBlank { contact.name.trim() }
        } else {
            contact.name.trim()
        }
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Le nom du contact est obligatoire."))
        }
        val all = dao.getAllContactsOnce()
        val code = contact.code.trim()
        if (code.isNotEmpty() && all.any { it.id != contact.id && it.code.equals(code, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Le code « $code » est déjà utilisé."))
        }
        val siret = contact.siret.replace(Regex("\\s+"), "")
        if (siret.isNotEmpty() && !Regex("^\\d{14}$").matches(siret)) {
            return Result.failure(IllegalArgumentException("Le SIRET doit comporter 14 chiffres."))
        }
        val siren = contact.siren.replace(Regex("\\s+"), "").ifBlank { siret.take(9) }
        if (siren.isNotEmpty() && !Regex("^\\d{9}$").matches(siren)) {
            return Result.failure(IllegalArgumentException("Le SIREN doit comporter 9 chiffres."))
        }
        if (siren.isNotEmpty() && siret.isNotEmpty() && !siret.startsWith(siren)) {
            return Result.failure(IllegalArgumentException("Le SIRET doit commencer par le SIREN."))
        }
        val vat = contact.vat.replace(Regex("\\s+"), "").uppercase()
        validateLegalVat(vat, siren)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val email = contact.email.trim()
        if (email.isNotEmpty() && !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email)) {
            return Result.failure(IllegalArgumentException("Adresse e-mail invalide."))
        }
        val defaultAccount = if (contact.typeEnum == ContactType.FOURNISSEUR) "401000" else "411000"
        val normalized = contact.copy(
            name = cleanName,
            code = code,
            email = email,
            siren = siren,
            siret = siret,
            vat = vat,
            accountCode = contact.accountCode.trim().ifBlank { defaultAccount },
            country = contact.country.trim().ifBlank { "France" }
        )
        val id = dao.upsertContact(normalized)
        return Result.success(id)
    }

    suspend fun contactHasDocuments(contact: ContactEntity): Boolean {
        return if (contact.typeEnum == ContactType.FOURNISSEUR) {
            dao.getAllPurchasesOnce().any { it.supplier.equals(contact.name, ignoreCase = true) }
        } else {
            val invoices = dao.getAllInvoicesOnce()
            val docs = dao.getAllSalesDocsOnce()
            invoices.any { it.invoice.contactId == contact.id } || docs.any { it.doc.contactId == contact.id }
        }
    }

    suspend fun deleteContact(contact: ContactEntity): Result<String> {
        if (contactHasDocuments(contact)) {
            return Result.failure(
                IllegalStateException("Impossible de supprimer « ${contact.name} » : lié à des pièces comptables. Désactivez la fiche à la place.")
            )
        }
        dao.deleteContact(contact)
        return Result.success("Contact supprimé")
    }
    // endregion

    // region Articles
    suspend fun saveArticle(article: ArticleEntity): Result<Long> {
        val label = article.label.trim()
        if (label.isEmpty()) {
            return Result.failure(IllegalArgumentException("La désignation de l'article est obligatoire."))
        }
        val code = article.code.trim()
        if (code.isNotEmpty() && dao.getAllArticlesOnce().any { it.id != article.id && it.code.equals(code, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Le code article « $code » existe déjà."))
        }
        val id = dao.upsertArticle(
            article.copy(
                code = code,
                label = label,
                unit = article.unit.trim().ifBlank { "forfait" },
                accountCode = article.accountCode.trim().ifBlank { "706000" },
                priceHt = round2(article.priceHt.coerceAtLeast(0.0))
            )
        )
        return Result.success(id)
    }

    suspend fun toggleArticle(article: ArticleEntity) {
        dao.upsertArticle(article.copy(active = !article.active))
    }

    suspend fun deleteArticle(article: ArticleEntity) {
        dao.deleteArticle(article)
    }
    // endregion

    // region Ventes (Devis, Commandes, BL, Factures brouillon)
    private fun calcLinesTotals(
        lines: List<SalesDocLineEntity>,
        vatExempt: Boolean = false
    ): Triple<Double, Double, Double> {
        var ht = 0.0
        var vat = 0.0
        lines.filter { !it.isText }.forEach { line ->
            val lHt = line.lineTotalHt
            ht += lHt
            if (!vatExempt) vat += lHt * (line.vatRate / 100.0)
        }
        val rHt = round2(ht)
        val rVat = round2(vat)
        return Triple(rHt, rVat, round2(rHt + rVat))
    }

    private suspend fun nextSalesDocNumber(type: SalesDocType, dateMillis: Long): String {
        if (type == SalesDocType.FACTURE_BROUILLON) return ""
        val ym = Formatters.formatYearMonth(dateMillis)
        val prefix = type.prefix
        val all = dao.getAllSalesDocsOnce().map { it.doc }
        val maxSeq = all
            .filter { it.type == type.name }
            .mapNotNull { it.number.substringAfterLast("-", "").toIntOrNull() }
            .maxOrNull() ?: 0
        return "$prefix-$ym-${maxSeq + 1}"
    }

    suspend fun saveSalesDoc(
        doc: SalesDocEntity,
        lines: List<SalesDocLineEntity>
    ): Result<Long> {
        val pricedLines = lines.filter { !it.isText && it.description.isNotBlank() }
        if (pricedLines.isEmpty()) {
            return Result.failure(IllegalArgumentException("Ajoutez au moins une ligne chiffrée."))
        }
        if (doc.clientName.isBlank()) {
            return Result.failure(IllegalArgumentException("Sélectionnez un client."))
        }
        val profile = getProfileOnce()
        val (ht, vat, ttc) = calcLinesTotals(lines, profile.vatExempt)
        val typeEnum = doc.docTypeEnum
        val number = when {
            typeEnum == SalesDocType.FACTURE_BROUILLON -> ""
            doc.number.isNotBlank() -> doc.number.trim()
            else -> nextSalesDocNumber(typeEnum, doc.dateMillis)
        }
        val cleanDoc = doc.copy(
            number = number,
            subtotalHt = ht,
            vatAmount = vat,
            totalTtc = ttc
        )
        val cleanLines = lines
            .filter { it.description.isNotBlank() }
            .mapIndexed { idx, line -> line.copy(id = 0L, sortOrder = idx) }
        val savedId = dao.saveSalesDocWithLines(cleanDoc, cleanLines)
        return Result.success(savedId)
    }

    suspend fun deleteSalesDoc(docWithLines: SalesDocWithLines): Result<String> {
        val d = docWithLines.doc
        if (d.docTypeEnum == SalesDocType.FACTURE_BROUILLON && d.sourceDocId != null) {
            revertSourceDoc(d.sourceDocId)
        }
        dao.deleteSalesDocById(d.id)
        return Result.success("Document supprimé")
    }

    private suspend fun revertSourceDoc(sourceId: Long) {
        val src = dao.getAllSalesDocsOnce().find { it.doc.id == sourceId }?.doc ?: return
        val newStatus = when (src.docTypeEnum) {
            SalesDocType.DEVIS -> "accepte"
            SalesDocType.COMMANDE -> "en_cours"
            SalesDocType.BL -> "livre"
            else -> src.status
        }
        dao.updateSalesDoc(src.copy(status = newStatus, linkedInvoiceNumber = ""))
    }

    suspend fun setSalesDocStatus(doc: SalesDocEntity, status: String) {
        dao.updateSalesDoc(doc.copy(status = status))
    }

    suspend fun convertSalesDoc(source: SalesDocWithLines, targetType: SalesDocType): Result<Long> {
        val d = source.doc
        val today = Formatters.startOfTodayMillis()
        val contact = dao.getAllContactsOnce().find { it.id == d.contactId }
        val secondary = when (targetType) {
            SalesDocType.BL -> today
            SalesDocType.FACTURE_BROUILLON -> Formatters.addDaysMillis(today, contact?.paymentDelay ?: 30)
            else -> d.secondaryDateMillis
        }
        val status = when (targetType) {
            SalesDocType.DEVIS -> "en_cours"
            SalesDocType.COMMANDE -> "en_cours"
            SalesDocType.BL -> "a_livrer"
            SalesDocType.FACTURE_BROUILLON -> "brouillon"
        }
        val newNumber = nextSalesDocNumber(targetType, today)
        val newDoc = SalesDocEntity(
            type = targetType.name,
            number = newNumber,
            dateMillis = today,
            secondaryDateMillis = secondary,
            contactId = d.contactId,
            clientName = d.clientName,
            clientAddress = d.clientAddress,
            clientSiren = d.clientSiren,
            clientVat = d.clientVat,
            operationNature = d.operationNature,
            title = d.title,
            status = status,
            notes = d.notes,
            sourceDocId = d.id,
            subtotalHt = d.subtotalHt,
            vatAmount = d.vatAmount,
            totalTtc = d.totalTtc
        )
        val newLines = source.sortedLines.mapIndexed { idx, l ->
            l.copy(id = 0L, docId = 0L, sortOrder = idx)
        }
        val newId = dao.saveSalesDocWithLines(newDoc, newLines)

        val updatedSourceStatus = when {
            targetType == SalesDocType.FACTURE_BROUILLON && d.docTypeEnum == SalesDocType.COMMANDE -> "facturee"
            targetType == SalesDocType.FACTURE_BROUILLON -> "facture"
            d.docTypeEnum == SalesDocType.COMMANDE && targetType == SalesDocType.BL -> "livree"
            else -> d.status
        }
        dao.updateSalesDoc(d.copy(status = updatedSourceStatus))
        return Result.success(newId)
    }

    suspend fun previewNextInvoiceNumber(dateMillis: Long): String {
        val all = dao.getAllInvoicesOnce().map { it.invoice }
        val maxSeq = all
            .mapNotNull { it.number.substringAfterLast("-", "").toIntOrNull() }
            .maxOrNull() ?: 0
        val ym = Formatters.formatYearMonth(dateMillis)
        return "F-$ym-${(maxSeq + 1).toString().padStart(3, '0')}"
    }

    private suspend fun checkInvoiceChrono(dateMillis: Long): String? {
        val last = dao.getAllInvoicesOnce()
            .map { it.invoice }
            .filter { !it.cancelled }
            .maxOfOrNull { it.dateMillis }
        return if (last != null && Formatters.startOfDayMillis(dateMillis) < Formatters.startOfDayMillis(last)) {
            "Numérotation chronologique : la date ne peut pas être antérieure à la dernière facture émise (${Formatters.formatDate(last)})."
        } else null
    }

    suspend fun comptabiliserSalesDoc(draft: SalesDocWithLines): Result<String> {
        val d = draft.doc
        if (d.docTypeEnum != SalesDocType.FACTURE_BROUILLON) {
            return Result.failure(IllegalArgumentException("Seule une facture brouillon peut être comptabilisée."))
        }
        val pricedLines = draft.sortedLines.filter { !it.isText }
        if (pricedLines.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cette facture ne contient aucune ligne chiffrée."))
        }
        requireOpenYear(d.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }
        checkInvoiceChrono(d.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        val contact = dao.getAllContactsOnce().find { it.id == d.contactId }
        val profile = getProfileOnce()
        val number = previewNextInvoiceNumber(d.dateMillis)
        val invLines = draft.sortedLines.mapIndexed { idx, l ->
            InvoiceLineEntity(
                sortOrder = idx,
                isText = l.isText,
                description = l.description,
                quantity = l.quantity,
                unit = l.unit,
                unitPriceHt = l.unitPriceHt,
                discountPct = l.discountPct,
                vatRate = l.vatRate
            )
        }
        val linkedDevis = d.sourceDocId?.let { sid ->
            dao.getAllSalesDocsOnce().find { it.doc.id == sid }?.doc?.number
        }.orEmpty()

        val due = d.secondaryDateMillis?.takeIf { it > 0L }
            ?: Formatters.addDaysMillis(d.dateMillis, contact?.paymentDelay ?: profile.paymentTermsDays)

        val invoice = InvoiceEntity(
            number = number,
            title = d.title,
            dateMillis = d.dateMillis,
            dueDateMillis = due,
            contactId = d.contactId,
            clientName = d.clientName,
            clientAddress = d.clientAddress.ifBlank { contact?.fullAddress.orEmpty() },
            clientEmail = contact?.email.orEmpty(),
            clientSiren = d.clientSiren.ifBlank { contact?.siren.orEmpty() },
            clientVat = d.clientVat.ifBlank { contact?.vat.orEmpty() },
            operationNature = d.operationNature,
            sent = false,
            vatExempt = profile.vatExempt,
            subtotalHt = d.subtotalHt,
            vatAmount = d.vatAmount,
            totalTtc = d.totalTtc,
            amountPaid = 0.0,
            linkedDevisNumber = linkedDevis,
            recurringId = d.recurringId,
            notes = d.notes
        )
        dao.saveInvoiceWithLines(invoice, invLines)
        postInvoiceJournal(invoice, invLines, contact?.accountCode.orEmpty())

        if (d.sourceDocId != null) {
            dao.getAllSalesDocsOnce().find { it.doc.id == d.sourceDocId }?.doc?.let { src ->
                dao.updateSalesDoc(src.copy(linkedInvoiceNumber = number))
            }
        }
        dao.deleteSalesDocById(d.id)
        return Result.success("Facture $number comptabilisée (${Formatters.formatEuro(invoice.totalTtc)})")
    }

    suspend fun createDirectInvoice(
        contact: ContactEntity,
        title: String,
        dateMillis: Long,
        dueDateMillis: Long,
        operationNature: String,
        notes: String,
        lines: List<SalesDocLineEntity>,
        createRecurringFreq: RecurringFreq? = null,
        recurringEndMillis: Long? = null
    ): Result<String> {
        val priced = lines.filter { !it.isText && it.description.isNotBlank() && it.quantity > 0 && it.unitPriceHt > 0 }
        if (priced.isEmpty()) {
            return Result.failure(IllegalArgumentException("Saisissez au moins une ligne chiffrée."))
        }
        if (dueDateMillis < dateMillis) {
            return Result.failure(IllegalArgumentException("L'échéance ne peut pas précéder la date de facture."))
        }
        requireOpenYear(dateMillis)?.let { return Result.failure(IllegalStateException(it)) }
        checkInvoiceChrono(dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        val profile = getProfileOnce()
        val (ht, vat, ttc) = calcLinesTotals(lines, profile.vatExempt)
        val number = previewNextInvoiceNumber(dateMillis)
        var recId: Long? = null
        if (createRecurringFreq != null) {
            recId = dao.upsertRecurring(
                RecurringInvoiceEntity(
                    contactId = contact.id,
                    clientName = contact.name,
                    title = title.ifBlank { "Entretien récurrent" },
                    frequency = createRecurringFreq.name,
                    nextDateMillis = Formatters.addMonthsMillis(dateMillis, createRecurringFreq.months),
                    endDateMillis = recurringEndMillis,
                    lastGeneratedMillis = dateMillis,
                    sourceNumber = number,
                    active = true,
                    cancelled = false,
                    linesJson = encodeLinesToJson(lines),
                    totalTtc = ttc
                )
            )
        }
        val invLines = lines.filter { it.description.isNotBlank() }.mapIndexed { idx, l ->
            InvoiceLineEntity(
                sortOrder = idx,
                isText = l.isText,
                description = l.description,
                quantity = l.quantity,
                unit = l.unit,
                unitPriceHt = l.unitPriceHt,
                discountPct = l.discountPct,
                vatRate = l.vatRate
            )
        }
        val invoice = InvoiceEntity(
            number = number,
            title = title.trim(),
            dateMillis = dateMillis,
            dueDateMillis = dueDateMillis,
            contactId = contact.id,
            clientName = contact.name,
            clientAddress = contact.fullAddress,
            clientEmail = contact.email,
            clientSiren = contact.siren,
            clientVat = contact.vat,
            operationNature = operationNature,
            sent = false,
            vatExempt = profile.vatExempt,
            subtotalHt = ht,
            vatAmount = vat,
            totalTtc = ttc,
            amountPaid = 0.0,
            recurringId = recId,
            notes = notes.trim()
        )
        dao.saveInvoiceWithLines(invoice, invLines)
        postInvoiceJournal(invoice, invLines, contact.accountCode)
        return Result.success("Facture $number comptabilisée (${Formatters.formatEuro(ttc)})")
    }

    private suspend fun postInvoiceJournal(
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        clientAccount: String
    ) {
        val ttc = round2(inv.totalTtc)
        val vatByRate = mutableMapOf<Double, Double>()
        if (!inv.vatExempt) {
            lines.filter { !it.isText }.forEach { l ->
                if (l.vatRate > 0.0) {
                    vatByRate[l.vatRate] = (vatByRate[l.vatRate] ?: 0.0) + l.lineTotalHt * (l.vatRate / 100.0)
                }
            }
        }
        val vats = vatByRate.mapValues { round2(it.value) }.filterValues { it > 0.004 }
        val ht = round2(ttc - vats.values.sum())
        val acct = clientAccount.ifBlank { "411000" }
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val entries = mutableListOf<JournalEntryEntity>()
        entries.add(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "VE",
                dateMillis = inv.dateMillis,
                pieceRef = inv.number,
                accountCode = acct,
                label = "Client ${inv.clientName} - Facture ${inv.number}",
                debit = ttc,
                credit = 0.0,
                validDateMillis = now
            )
        )
        entries.add(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "VE",
                dateMillis = inv.dateMillis,
                pieceRef = inv.number,
                accountCode = "706000",
                label = "Prestations - Facture ${inv.number}",
                debit = 0.0,
                credit = ht,
                validDateMillis = now
            )
        )
        vats.forEach { (rate, amt) ->
            entries.add(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "VE",
                    dateMillis = inv.dateMillis,
                    pieceRef = inv.number,
                    accountCode = "445710",
                    label = "TVA Collectée (${Formatters.formatVatRate(rate)}%) - Facture ${inv.number}",
                    debit = 0.0,
                    credit = amt,
                    validDateMillis = now
                )
            )
        }
        dao.insertJournalEntries(entries)
    }
    // endregion

    // region Recurring
    suspend fun runRecurringDue(): Int {
        val today = Formatters.startOfTodayMillis()
        val all = dao.getAllRecurringOnce().filter { it.active && !it.cancelled }
        val contacts = dao.getAllContactsOnce().associateBy { it.id }
        var created = 0
        for (r in all) {
            var next = r.nextDateMillis
            var lastGen = r.lastGeneratedMillis
            var stillActive = true
            var guard = 0
            while (guard < 12 && next <= today) {
                guard++
                val end = r.endDateMillis
                if (end != null && next > end) {
                    stillActive = false
                    break
                }
                val contact = contacts[r.contactId]
                val lines = decodeLinesFromJson(r.linesJson)
                val (ht, vat, ttc) = calcLinesTotals(lines, getProfileOnce().vatExempt)
                val due = Formatters.addDaysMillis(next, contact?.paymentDelay ?: 30)
                val draft = SalesDocEntity(
                    type = SalesDocType.FACTURE_BROUILLON.name,
                    number = "",
                    dateMillis = next,
                    secondaryDateMillis = due,
                    contactId = r.contactId,
                    clientName = contact?.name ?: r.clientName,
                    clientAddress = contact?.fullAddress.orEmpty(),
                    clientSiren = contact?.siren.orEmpty(),
                    clientVat = contact?.vat.orEmpty(),
                    title = r.title,
                    status = "brouillon",
                    recurringId = r.id,
                    subtotalHt = ht,
                    vatAmount = vat,
                    totalTtc = ttc
                )
                dao.saveSalesDocWithLines(draft, lines)
                lastGen = next
                next = Formatters.addMonthsMillis(next, r.freqEnum.months)
                created++
            }
            if (guard > 0 || !stillActive) {
                dao.upsertRecurring(r.copy(nextDateMillis = next, lastGeneratedMillis = lastGen, active = stillActive))
            }
        }
        return created
    }

    suspend fun toggleRecurring(r: RecurringInvoiceEntity) {
        dao.upsertRecurring(r.copy(active = !r.active, cancelled = false))
    }

    suspend fun deleteRecurring(r: RecurringInvoiceEntity) {
        dao.deleteRecurring(r)
    }

    suspend fun makeRecurringFromInvoice(inv: InvoiceFull, freq: RecurringFreq = RecurringFreq.MENSUELLE): Result<String> {
        val next = Formatters.addMonthsMillis(inv.invoice.dateMillis, freq.months)
        val lines = inv.sortedLines.map {
            SalesDocLineEntity(
                isText = it.isText,
                description = it.description,
                quantity = it.quantity,
                unit = it.unit,
                unitPriceHt = it.unitPriceHt,
                discountPct = it.discountPct,
                vatRate = it.vatRate
            )
        }
        val recId = dao.upsertRecurring(
            RecurringInvoiceEntity(
                contactId = inv.invoice.contactId,
                clientName = inv.invoice.clientName,
                title = inv.invoice.title.ifBlank { "Facture ${inv.invoice.number}" },
                frequency = freq.name,
                nextDateMillis = next,
                lastGeneratedMillis = inv.invoice.dateMillis,
                sourceNumber = inv.invoice.number,
                active = true,
                cancelled = false,
                linesJson = encodeLinesToJson(lines),
                totalTtc = inv.invoice.totalTtc
            )
        )
        dao.updateInvoice(inv.invoice.copy(recurringId = recId))
        return Result.success("Récurrence ${freq.label.lowercase()} créée (prochaine le ${Formatters.formatDate(next)})")
    }
    // endregion

    // region Invoices actions
    suspend fun toggleInvoiceSent(invoice: InvoiceEntity) {
        dao.updateInvoice(invoice.copy(sent = !invoice.sent))
    }

    suspend fun logReminderSent(invoice: InvoiceEntity): Result<String> {
        val stamp = Formatters.formatDate(Formatters.startOfTodayMillis())
        val updatedLog = if (invoice.remindersLog.isBlank()) stamp else "${invoice.remindersLog}|$stamp"
        dao.updateInvoice(invoice.copy(remindersLog = updatedLog))
        return Result.success("Relance enregistrée pour ${invoice.number}")
    }

    suspend fun registerInvoicePayment(
        invoice: InvoiceEntity,
        dateMillis: Long,
        amount: Double,
        mode: String,
        reference: String,
        bankCode: String,
        bankLineId: Long? = null
    ): Result<String> {
        val amt = round2(amount)
        if (amt <= 0.0) return Result.failure(IllegalArgumentException("Montant invalide."))
        if (amt > invoice.remainingDue + 0.005) {
            return Result.failure(IllegalArgumentException("Le montant dépasse le restant dû (${Formatters.formatEuro(invoice.remainingDue)})."))
        }
        requireOpenYear(dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        val targetBank = bankCode.ifBlank { if (mode == "Espèces") "531000" else bankAccountCode() }
        val contact = dao.getAllContactsOnce().find { it.id == invoice.contactId }
        val clientAccount = contact?.accountCode?.ifBlank { "411000" } ?: "411000"

        dao.insertInvoicePayment(
            InvoicePaymentEntity(
                invoiceId = invoice.id,
                dateMillis = dateMillis,
                amount = amt,
                mode = mode,
                reference = reference.trim(),
                bankAccountCode = targetBank,
                bankLineId = bankLineId,
                cancelled = false
            )
        )
        val newPaid = round2(invoice.amountPaid + amt)
        dao.updateInvoice(invoice.copy(amountPaid = newPaid))

        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val refSuffix = if (reference.isNotBlank()) " (${reference.trim()})" else ""
        val label = "Règlement ${invoice.number} - ${invoice.clientName}$refSuffix"
        dao.insertJournalEntries(
            listOf(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "BQ",
                    dateMillis = dateMillis,
                    pieceRef = invoice.number,
                    accountCode = targetBank,
                    label = label,
                    debit = amt,
                    credit = 0.0,
                    validDateMillis = now
                ),
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "BQ",
                    dateMillis = dateMillis,
                    pieceRef = invoice.number,
                    accountCode = clientAccount,
                    label = label,
                    debit = 0.0,
                    credit = amt,
                    validDateMillis = now
                )
            )
        )
        return Result.success("Règlement de ${Formatters.formatEuro(amt)} enregistré sur ${invoice.number}")
    }

    suspend fun cancelInvoicePayment(invoice: InvoiceEntity, payment: InvoicePaymentEntity): Result<String> {
        if (isLineDeclaredInTva("S:${invoice.id}:${payment.id}:")) {
            return Result.failure(IllegalStateException("Ce règlement figure dans une déclaration de TVA validée : annulation impossible."))
        }
        requireOpenYear(payment.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        dao.updateInvoicePayment(payment.copy(cancelled = true))
        val newPaid = round2((invoice.amountPaid - payment.amount).coerceAtLeast(0.0))
        dao.updateInvoice(invoice.copy(amountPaid = newPaid))

        val contact = dao.getAllContactsOnce().find { it.id == invoice.contactId }
        val clientAccount = contact?.accountCode?.ifBlank { "411000" } ?: "411000"
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val label = "Annulation règlement ${invoice.number} - ${invoice.clientName}"
        dao.insertJournalEntries(
            listOf(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "BQ",
                    dateMillis = payment.dateMillis,
                    pieceRef = invoice.number,
                    accountCode = payment.bankAccountCode,
                    label = label,
                    debit = 0.0,
                    credit = round2(payment.amount),
                    validDateMillis = now
                ),
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "BQ",
                    dateMillis = payment.dateMillis,
                    pieceRef = invoice.number,
                    accountCode = clientAccount,
                    label = label,
                    debit = round2(payment.amount),
                    credit = 0.0,
                    validDateMillis = now
                )
            )
        )
        return Result.success("Règlement annulé (écriture inverse passée)")
    }

    suspend fun cancelInvoice(invFull: InvoiceFull): Result<String> {
        val inv = invFull.invoice
        if (inv.cancelled) return Result.failure(IllegalStateException("Facture déjà annulée."))
        if (inv.amountPaid > 0.005) {
            return Result.failure(IllegalStateException("Cette facture a des règlements : annulez-les d'abord."))
        }
        val today = Formatters.startOfTodayMillis()
        requireOpenYear(today)?.let { return Result.failure(IllegalStateException(it)) }

        val contact = dao.getAllContactsOnce().find { it.id == inv.contactId }
        val acct = contact?.accountCode?.ifBlank { "411000" } ?: "411000"
        val ttc = round2(inv.totalTtc)
        val vatByRate = mutableMapOf<Double, Double>()
        if (!inv.vatExempt) {
            invFull.sortedLines.filter { !it.isText }.forEach { l ->
                if (l.vatRate > 0.0) {
                    vatByRate[l.vatRate] = (vatByRate[l.vatRate] ?: 0.0) + l.lineTotalHt * (l.vatRate / 100.0)
                }
            }
        }
        val vats = vatByRate.mapValues { round2(it.value) }.filterValues { it > 0.004 }
        val ht = round2(ttc - vats.values.sum())
        val label = "Annulation facture ${inv.number} - ${inv.clientName}"
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val entries = mutableListOf(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "VE",
                dateMillis = today,
                pieceRef = inv.number,
                accountCode = acct,
                label = label,
                debit = 0.0,
                credit = ttc,
                validDateMillis = now
            ),
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "VE",
                dateMillis = today,
                pieceRef = inv.number,
                accountCode = "706000",
                label = label,
                debit = ht,
                credit = 0.0,
                validDateMillis = now
            )
        )
        vats.forEach { (rate, amt) ->
            entries.add(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "VE",
                    dateMillis = today,
                    pieceRef = inv.number,
                    accountCode = "445710",
                    label = "$label (TVA ${Formatters.formatVatRate(rate)}%)",
                    debit = amt,
                    credit = 0.0,
                    validDateMillis = now
                )
            )
        }
        dao.insertJournalEntries(entries)
        dao.updateInvoice(inv.copy(cancelled = true, cancelledDateMillis = today))

        // Unlink any sales docs referencing this invoice number
        dao.getAllSalesDocsOnce().map { it.doc }
            .filter { it.linkedInvoiceNumber == inv.number }
            .forEach { src ->
                val reverted = when (src.docTypeEnum) {
                    SalesDocType.DEVIS -> "accepte"
                    SalesDocType.COMMANDE -> "en_cours"
                    SalesDocType.BL -> "livre"
                    else -> src.status
                }
                dao.updateSalesDoc(src.copy(status = reverted, linkedInvoiceNumber = ""))
            }
        return Result.success("Facture ${inv.number} annulée (numéro réservé)")
    }
    // endregion

    // region Purchases & Manual Journal
    suspend fun savePurchase(
        dateMillis: Long,
        supplier: String,
        accountCode: String,
        label: String,
        refPiece: String,
        paymentMode: String,
        amountHt: Double,
        vatRate: Double
    ): Result<String> {
        if (amountHt <= 0.0) return Result.failure(IllegalArgumentException("Montant HT requis."))
        requireOpenYear(dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        val cleanSupplier = supplier.trim().ifBlank { "Fournisseur divers" }
        val cleanAccount = accountCode.trim().ifBlank { "606300" }
        val effectiveRate = if (cleanAccount in NO_VAT_ACCOUNTS) 0.0 else vatRate
        val ht = round2(amountHt)
        val vat = round2(ht * (effectiveRate / 100.0))
        val ttc = round2(ht + vat)
        val piece = refPiece.trim().ifBlank { "ACH-${System.currentTimeMillis().toString().takeLast(6)}" }

        dao.upsertPurchase(
            PurchaseEntity(
                dateMillis = dateMillis,
                supplier = cleanSupplier,
                accountCode = cleanAccount,
                label = label.trim(),
                refPiece = piece,
                paymentMode = paymentMode,
                amountHt = ht,
                vatRate = effectiveRate,
                vatAmount = vat,
                totalTtc = ttc,
                reconciled = false,
                cancelled = false,
                fromBankAuto = false
            )
        )
        postPurchaseJournal(dateMillis, cleanSupplier, cleanAccount, label.trim(), piece, ht, vat, ttc)
        return Result.success("Dépense de ${Formatters.formatEuro(ttc)} enregistrée")
    }

    private suspend fun postPurchaseJournal(
        dateMillis: Long,
        supplier: String,
        accountCode: String,
        label: String,
        piece: String,
        ht: Double,
        vat: Double,
        ttc: Double
    ) {
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val entries = mutableListOf<JournalEntryEntity>()
        entries.add(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "AC",
                dateMillis = dateMillis,
                pieceRef = piece,
                accountCode = accountCode,
                label = if (label.isNotBlank()) "$label - $supplier" else "Achat - $supplier",
                debit = ht,
                credit = 0.0,
                validDateMillis = now
            )
        )
        if (vat > 0.004) {
            entries.add(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "AC",
                    dateMillis = dateMillis,
                    pieceRef = piece,
                    accountCode = "445660",
                    label = "TVA Déductible - $supplier",
                    debit = vat,
                    credit = 0.0,
                    validDateMillis = now
                )
            )
        }
        entries.add(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "AC",
                dateMillis = dateMillis,
                pieceRef = piece,
                accountCode = "401000",
                label = "Fournisseur $supplier",
                debit = 0.0,
                credit = ttc,
                validDateMillis = now
            )
        )
        dao.insertJournalEntries(entries)
    }

    suspend fun cancelPurchase(purchase: PurchaseEntity): Result<String> {
        if (purchase.cancelled) return Result.failure(IllegalStateException("Achat déjà annulé."))
        if (purchase.fromBankAuto) {
            return Result.failure(IllegalStateException("Dépense issue de la banque : passez une OD de régularisation si besoin."))
        }
        if (purchase.reconciled) {
            return Result.failure(IllegalStateException("Cet achat est déjà rapproché avec la banque : passez une OD de régularisation."))
        }
        if (isLineDeclaredInTva("P:${purchase.id}")) {
            return Result.failure(IllegalStateException("Cet achat figure dans une déclaration de TVA validée."))
        }
        requireOpenYear(purchase.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }

        dao.updatePurchase(purchase.copy(cancelled = true))
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val lab = "Annulation achat ${purchase.supplier}${if (purchase.label.isNotBlank()) " - ${purchase.label}" else ""}"
        val piece = purchase.refPiece.ifBlank { "ACH-${purchase.id}" }
        val entries = mutableListOf(
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "AC",
                dateMillis = purchase.dateMillis,
                pieceRef = piece,
                accountCode = purchase.accountCode,
                label = lab,
                debit = 0.0,
                credit = round2(purchase.amountHt),
                validDateMillis = now
            ),
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = "AC",
                dateMillis = purchase.dateMillis,
                pieceRef = piece,
                accountCode = "401000",
                label = lab,
                debit = round2(purchase.totalTtc),
                credit = 0.0,
                validDateMillis = now
            )
        )
        if (purchase.vatAmount > 0.004) {
            entries.add(
                JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "AC",
                    dateMillis = purchase.dateMillis,
                    pieceRef = piece,
                    accountCode = "445660",
                    label = lab,
                    debit = 0.0,
                    credit = round2(purchase.vatAmount),
                    validDateMillis = now
                )
            )
        }
        dao.insertJournalEntries(entries)
        return Result.success("Achat annulé par contre-passation")
    }

    suspend fun saveManualJournalEntry(
        journalCode: String,
        dateMillis: Long,
        pieceRef: String,
        rows: List<ManualJournalDraftRow>
    ): Result<String> {
        requireOpenYear(dateMillis)?.let { return Result.failure(IllegalStateException(it)) }
        val valid = rows.mapNotNull { r ->
            val acc = r.accountCode.trim()
            val d = Formatters.parseDoubleInput(r.debit)
            val c = Formatters.parseDoubleInput(r.credit)
            if (acc.isNotEmpty() && (d > 0.0 || c > 0.0)) {
                Triple(acc, r.label.trim(), round2(d) to round2(c))
            } else null
        }
        if (valid.size < 2) {
            return Result.failure(IllegalArgumentException("Une écriture nécessite au moins 2 lignes valides."))
        }
        val totD = round2(valid.sumOf { it.third.first })
        val totC = round2(valid.sumOf { it.third.second })
        if (totD <= 0.0 || abs(totD - totC) >= 0.01) {
            return Result.failure(IllegalArgumentException("Écriture déséquilibrée (Débit ≠ Crédit)."))
        }
        val ecr = nextEntryNumber()
        val ref = pieceRef.trim().ifBlank { "E-${ecr.toString().padStart(6, '0')}" }
        val now = System.currentTimeMillis()
        val entries = valid.map { (acc, lbl, dc) ->
            JournalEntryEntity(
                entryNumber = ecr,
                journalCode = journalCode,
                dateMillis = dateMillis,
                pieceRef = ref,
                accountCode = acc,
                label = if (lbl.isNotBlank()) "[$journalCode] $ref - $lbl" else "[$journalCode] $ref",
                debit = dc.first,
                credit = dc.second,
                validDateMillis = now
            )
        }
        dao.insertJournalEntries(entries)
        return Result.success("Écriture n°$ecr comptabilisée")
    }
    // endregion

    // region Banque & Rapprochement
    suspend fun importBankCsvLines(
        fileName: String,
        lines: List<Triple<Long, String, Double>>,
        openingBalance: Double? = null,
        closingBalance: Double? = null,
        iban: String = ""
    ): Result<String> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Aucune ligne bancaire valide trouvée."))
        val existingKeys = dao.getAllBankLinesOnce().map {
            bankDedupKey(it.dateMillis, it.amount, it.label)
        }.toMutableSet()
        val fresh = mutableListOf<Triple<Long, String, Double>>()
        for (l in lines) {
            val k = bankDedupKey(l.first, l.third, l.second)
            if (existingKeys.add(k)) {
                fresh.add(l)
            }
        }
        val endDate = lines.maxOf { it.first }
        val mv = round2(lines.sumOf { it.third })
        val open = openingBalance ?: (closingBalance?.let { round2(it - mv) } ?: 0.0)
        val close = closingBalance ?: round2(open + mv)
        val stmtId = dao.insertBankStatement(
            BankStatementEntity(
                fileName = fileName,
                description = "Relevé ${Formatters.formatDate(endDate)} ($fileName)",
                endDateMillis = endDate,
                openingBalance = open,
                closingBalance = close,
                iban = iban.ifBlank { getProfileOnce().iban }
            )
        )
        val entities = fresh.map { (d, lbl, amt) ->
            BankLineEntity(
                statementId = stmtId,
                dateMillis = d,
                label = lbl,
                amount = round2(amt),
                reconciled = false
            )
        }
        if (entities.isNotEmpty()) dao.insertBankLines(entities)
        val skipped = lines.size - fresh.size
        val msg = "${fresh.size} ligne(s) ajoutée(s)" + if (skipped > 0) " ($skipped doublon(s) ignoré(s))" else ""
        return Result.success(msg)
    }

    private fun bankDedupKey(dateMillis: Long, amount: Double, label: String): String {
        val day = Formatters.formatDate(dateMillis)
        val normLabel = label.uppercase().replace(Regex("\\s+"), " ").trim()
        return "$day|${round2(amount)}|$normLabel"
    }

    suspend fun deleteBankStatement(stmt: BankStatementEntity) {
        dao.deleteUnreconciledLinesForStatement(stmt.id)
        dao.deleteBankStatementById(stmt.id)
    }

    suspend fun reconcileProposal(bankLine: BankLineEntity, kind: String, targetId: Long): Result<String> {
        requireOpenYear(bankLine.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }
        val bCode = bankAccountCode()
        return if (kind == "INVOICE") {
            val invFull = dao.getAllInvoicesOnce().find { it.invoice.id == targetId }
                ?: return Result.failure(IllegalArgumentException("Facture introuvable."))
            val inv = invFull.invoice
            val amt = round2(minOf(inv.remainingDue, abs(bankLine.amount)))
            if (amt <= 0.0) return Result.failure(IllegalArgumentException("Cette facture est déjà soldée."))
            val res = registerInvoicePayment(
                invoice = inv,
                dateMillis = bankLine.dateMillis,
                amount = amt,
                mode = guessPaymentModeFromBankLabel(bankLine.label),
                reference = bankLine.label,
                bankCode = bCode,
                bankLineId = bankLine.id
            )
            if (res.isSuccess) {
                dao.updateBankLine(bankLine.copy(reconciled = true, matchedRef = inv.number))
            }
            res
        } else {
            val p = dao.getAllPurchasesOnce().find { it.id == targetId }
                ?: return Result.failure(IllegalArgumentException("Achat introuvable."))
            if (p.cancelled) {
                return Result.failure(IllegalStateException("Achat annulé : rapprochement impossible."))
            }
            if (p.reconciled) {
                return Result.failure(IllegalStateException("Cet achat est déjà rapproché."))
            }
            dao.updatePurchase(
                p.copy(reconciled = true, reconciledDateMillis = bankLine.dateMillis, bankLineId = bankLine.id)
            )
            val ecr = nextEntryNumber()
            val now = System.currentTimeMillis()
            val lab = "Règlement achat ${p.supplier}${if (p.label.isNotBlank()) " - ${p.label}" else ""}"
            dao.insertJournalEntries(
                listOf(
                    JournalEntryEntity(
                        entryNumber = ecr,
                        journalCode = "BQ",
                        dateMillis = bankLine.dateMillis,
                        pieceRef = p.refPiece.ifBlank { "ACH-${p.id}" },
                        accountCode = "401000",
                        label = lab,
                        debit = round2(p.totalTtc),
                        credit = 0.0,
                        validDateMillis = now
                    ),
                    JournalEntryEntity(
                        entryNumber = ecr,
                        journalCode = "BQ",
                        dateMillis = bankLine.dateMillis,
                        pieceRef = p.refPiece.ifBlank { "ACH-${p.id}" },
                        accountCode = bCode,
                        label = lab,
                        debit = 0.0,
                        credit = round2(p.totalTtc),
                        validDateMillis = now
                    )
                )
            )
            dao.updateBankLine(bankLine.copy(reconciled = true, matchedRef = "ACHAT-${p.supplier}"))
            Result.success("Achat ${p.supplier} rapproché (TVA déductible activée)")
        }
    }

    suspend fun sendBankLineToPending(
        bankLine: BankLineEntity,
        accountCode: String,
        vatRate: Double,
        supplier: String,
        confidence: String,
        note: String
    ): Result<String> {
        val ttc = round2(abs(bankLine.amount))
        val isSupplier = bankLine.amount < 0 && isSupplierAccount(accountCode)
        val effRate = if (isSupplier && accountCode !in NO_VAT_ACCOUNTS) vatRate else 0.0
        val ht = if (effRate > 0.0) round2(ttc / (1.0 + effRate / 100.0)) else ttc
        val vat = if (effRate > 0.0) round2(ttc - ht) else 0.0
        val pid = dao.insertPendingEntry(
            PendingEntryEntity(
                bankLineId = bankLine.id,
                bankDateMillis = bankLine.dateMillis,
                bankLabel = bankLine.label,
                bankAmount = bankLine.amount,
                dateMillis = bankLine.dateMillis,
                label = bankLine.label.take(70),
                supplier = supplier.ifBlank { genTypeFor(accountCode) },
                accountCode = accountCode,
                vatRate = effRate,
                amountHt = ht,
                vatAmount = vat,
                amountTtc = ttc,
                confidence = confidence,
                note = note,
                status = "pending_validation"
            )
        )
        dao.updateBankLine(bankLine.copy(pendingEntryId = pid))
        return Result.success("Envoyée dans Achats & Journal › À valider")
    }

    suspend fun validatePendingEntry(entry: PendingEntryEntity): Result<String> {
        requireOpenYear(entry.dateMillis)?.let { return Result.failure(IllegalStateException(it)) }
        if (!Regex("^\\d{4,8}$").matches(entry.accountCode.trim())) {
            return Result.failure(IllegalArgumentException("Numéro de compte invalide."))
        }
        val ttc = round2(entry.amountTtc)
        if (ttc <= 0.0) return Result.failure(IllegalArgumentException("Montant TTC nul."))

        val bankLine = dao.getAllBankLinesOnce().find { it.id == entry.bankLineId }
        val isOut = entry.bankAmount < 0
        val isPurchase = isOut && isSupplierAccount(entry.accountCode)
        val bCode = bankAccountCode()

        if (isPurchase) {
            val effRate = if (entry.accountCode in NO_VAT_ACCOUNTS) 0.0 else entry.vatRate
            val ht = if (effRate > 0.0) round2(ttc / (1.0 + effRate / 100.0)) else ttc
            val vat = if (effRate > 0.0) round2(ttc - ht) else 0.0
            val piece = "BAN-${entry.id}"
            dao.upsertPurchase(
                PurchaseEntity(
                    dateMillis = entry.dateMillis,
                    supplier = entry.supplier.ifBlank { "Fournisseur divers" },
                    accountCode = entry.accountCode,
                    label = entry.label,
                    refPiece = piece,
                    paymentMode = guessPaymentModeFromBankLabel(entry.bankLabel),
                    amountHt = ht,
                    vatRate = effRate,
                    vatAmount = vat,
                    totalTtc = ttc,
                    reconciled = false,
                    fromBankAuto = true
                )
            )
            postPurchaseJournal(entry.dateMillis, entry.supplier, entry.accountCode, entry.label, piece, ht, vat, ttc)
            dao.updatePendingEntry(entry.copy(status = "validated"))
            if (bankLine != null) {
                dao.updateBankLine(bankLine.copy(pendingEntryId = null))
            }
            return Result.success("Écriture d'achat validée (à rapprocher dans Banque)")
        } else {
            val ecr = nextEntryNumber()
            val now = System.currentTimeMillis()
            val piece = "BQ-${entry.id}"
            val entries = if (isOut) {
                listOf(
                    JournalEntryEntity(
                        entryNumber = ecr, journalCode = "BQ", dateMillis = entry.dateMillis,
                        pieceRef = piece, accountCode = entry.accountCode, label = entry.label,
                        debit = ttc, credit = 0.0, validDateMillis = now
                    ),
                    JournalEntryEntity(
                        entryNumber = ecr, journalCode = "BQ", dateMillis = entry.dateMillis,
                        pieceRef = piece, accountCode = bCode, label = entry.label,
                        debit = 0.0, credit = ttc, validDateMillis = now
                    )
                )
            } else {
                listOf(
                    JournalEntryEntity(
                        entryNumber = ecr, journalCode = "BQ", dateMillis = entry.dateMillis,
                        pieceRef = piece, accountCode = bCode, label = entry.label,
                        debit = ttc, credit = 0.0, validDateMillis = now
                    ),
                    JournalEntryEntity(
                        entryNumber = ecr, journalCode = "BQ", dateMillis = entry.dateMillis,
                        pieceRef = piece, accountCode = entry.accountCode, label = entry.label,
                        debit = 0.0, credit = ttc, validDateMillis = now
                    )
                )
            }
            dao.insertJournalEntries(entries)
            dao.updatePendingEntry(entry.copy(status = "validated"))
            if (bankLine != null) {
                dao.updateBankLine(bankLine.copy(reconciled = true, pendingEntryId = null, matchedRef = "ÉCRITURE"))
            }
            return Result.success("Écriture bancaire validée et rapprochée")
        }
    }

    suspend fun rejectPendingEntry(entry: PendingEntryEntity): Result<String> {
        val bankLine = dao.getAllBankLinesOnce().find { it.id == entry.bankLineId }
        if (bankLine != null) {
            dao.updateBankLine(bankLine.copy(pendingEntryId = null))
        }
        dao.deletePendingEntry(entry)
        return Result.success("Écriture rejetée : ligne bancaire libérée")
    }
    // endregion

    // region TVA
    private suspend fun isLineDeclaredInTva(prefix: String): Boolean {
        return dao.getAllTvaSessionsOnce()
            .filter { it.status == "valide" }
            .any { s ->
                try {
                    val arr = JSONArray(s.linesSnapshotJson)
                    (0 until arr.length()).any { i ->
                        val k = arr.getJSONObject(i).optString("key")
                        k == prefix || (prefix.endsWith(":") && k.startsWith(prefix))
                    }
                } catch (_: Exception) {
                    false
                }
            }
    }

    suspend fun createTvaSession(periodEndMillis: Long): Result<Long> {
        val all = dao.getAllTvaSessionsOnce()
        val endStr = Formatters.formatDate(periodEndMillis)
        if (all.any { Formatters.formatDate(it.periodEndMillis) == endStr }) {
            return Result.failure(IllegalArgumentException("Une déclaration existe déjà au $endStr."))
        }
        val lastValid = all.filter { it.status == "valide" }.maxByOrNull { it.periodEndMillis }
        if (lastValid != null && periodEndMillis <= lastValid.periodEndMillis) {
            return Result.failure(
                IllegalArgumentException("La période doit être postérieure à la dernière déclaration validée (${Formatters.formatDate(lastValid.periodEndMillis)}).")
            )
        }
        val prevCredit = lastValid?.creditCarryForward ?: 0.0
        val id = dao.upsertTvaSession(
            TvaSessionEntity(
                periodEndMillis = periodEndMillis,
                status = "en_cours",
                prevCreditReport = prevCredit
            )
        )
        return Result.success(id)
    }

    suspend fun updateTvaDraft(session: TvaSessionEntity, otherDeductible: Double, prevCredit: Double, refund: Double) {
        if (session.status == "valide") return
        dao.upsertTvaSession(
            session.copy(
                otherDeductibleVat = round2(otherDeductible.coerceAtLeast(0.0)),
                prevCreditReport = round2(prevCredit.coerceAtLeast(0.0)),
                refundRequested = round2(refund.coerceAtLeast(0.0))
            )
        )
    }

    suspend fun validateTvaSession(session: TvaSessionEntity): Result<String> {
        if (session.status == "valide") return Result.failure(IllegalStateException("Déclaration déjà validée."))
        requireOpenYear(session.periodEndMillis)?.let { return Result.failure(IllegalStateException(it)) }
        val earlierDraft = dao.getAllTvaSessionsOnce()
            .any { it.status != "valide" && it.id != session.id && it.periodEndMillis < session.periodEndMillis }
        if (earlierDraft) {
            return Result.failure(IllegalStateException("Validez d'abord la déclaration de la période précédente."))
        }
        val totals = AccountingEngine.computeTva(
            invoices = dao.getAllInvoicesOnce(),
            purchases = dao.getAllPurchasesOnce(),
            periodEndMillis = session.periodEndMillis,
            otherDeductible = session.otherDeductibleVat,
            prevCredit = session.prevCreditReport,
            refundRequested = session.refundRequested
        )
        val snap = JSONArray()
        totals.candidates.forEach { c ->
            snap.put(
                JSONObject().apply {
                    put("key", c.key)
                    put("kind", c.kind)
                    put("dateMillis", c.dateMillis)
                    put("docRef", c.docRef)
                    put("description", c.description)
                    put("tiers", c.tiers)
                    put("rate", c.rate)
                    put("baseHt", c.baseHt)
                    put("vatAmount", c.vatAmount)
                }
            )
        }
        val today = Formatters.startOfTodayMillis()
        dao.upsertTvaSession(
            session.copy(
                status = "valide",
                collectedBase = totals.totalBaseHt,
                collectedVat = totals.totalCollectedVat,
                deductiblePurchasesVat = totals.totalDeductiblePurchases,
                netDue = totals.netDue,
                creditCarryForward = totals.carryForward,
                validatedOnMillis = today,
                linesSnapshotJson = snap.toString()
            )
        )
        // Post OD 445xxx
        val ecr = nextEntryNumber()
        val now = System.currentTimeMillis()
        val periodLabel = "Déclaration de TVA ${Formatters.formatDate(session.periodEndMillis)}"
        val entries = mutableListOf<JournalEntryEntity>()
        fun addIfPos(account: String, debit: Double, credit: Double, suffix: String) {
            if (debit > 0.004 || credit > 0.004) {
                entries.add(
                    JournalEntryEntity(
                        entryNumber = ecr,
                        journalCode = "OD",
                        dateMillis = session.periodEndMillis,
                        pieceRef = "TVA-${Formatters.formatYearMonth(session.periodEndMillis)}",
                        accountCode = account,
                        label = "$periodLabel$suffix",
                        debit = round2(debit),
                        credit = round2(credit),
                        validDateMillis = now
                    )
                )
            }
        }
        addIfPos("445710", totals.totalCollectedVat, 0.0, " - TVA collectée")
        addIfPos("445660", 0.0, totals.totalDeductiblePurchases + session.otherDeductibleVat, " - TVA déductible")
        addIfPos("445670", totals.carryForward, session.prevCreditReport, if (session.prevCreditReport > 0) " - crédit antérieur imputé" else " - crédit à reporter")
        addIfPos("445830", session.refundRequested, 0.0, " - remboursement demandé")
        addIfPos("445510", 0.0, totals.netDue, " - TVA à décaisser")
        if (entries.isNotEmpty()) dao.insertJournalEntries(entries)

        return Result.success("Déclaration au ${Formatters.formatDate(session.periodEndMillis)} validée")
    }

    suspend fun setTvaSessionPaid(session: TvaSessionEntity, paid: Boolean) {
        dao.upsertTvaSession(session.copy(paid = paid))
    }

    suspend fun deleteTvaSession(session: TvaSessionEntity): Result<String> {
        if (session.status == "valide") {
            return Result.failure(IllegalStateException("Une déclaration validée ne peut pas être supprimée."))
        }
        dao.deleteTvaSession(session)
        return Result.success("Déclaration supprimée")
    }
    // endregion

    // region États, Exercices & Comptes personnalisés
    suspend fun closeFiscalYear(year: Int): Result<String> {
        if (isYearClosed(year)) {
            return Result.failure(IllegalStateException("L'exercice $year est déjà clôturé."))
        }
        val entries = dao.getAllJournalAscOnce()
        val bilan = AccountingEngine.buildBilan(entries, year)
        val profile = getProfileOnce()
        val customMap = dao.getAllCustomAccountsOnce().associate { it.code to it.label }
        val nextYear = year + 1
        val genKey = "AN$nextYear"

        if (entries.none { it.generatedKey == genKey }) {
            val endY = Formatters.endOfYearMillis(year)
            val startY = Formatters.startOfYearMillis(year)
            val hasAn = entries.any { yearOf(it.dateMillis) == year && it.journalCode == "AN" }
            val start = if (hasAn) startY else 0L
            val accBalances = mutableMapOf<String, Double>()
            var carry = 0.0
            var result = 0.0
            entries.filter { it.dateMillis in start..endY }.forEach { e ->
                val ch = e.accountCode.firstOrNull()
                if (ch == '6' || ch == '7') {
                    val net = e.credit - e.debit
                    if (yearOf(e.dateMillis) == year) result += net else carry += net
                } else {
                    accBalances[e.accountCode] = (accBalances[e.accountCode] ?: 0.0) + (e.debit - e.credit)
                }
            }
            val totalRes = round2(result + carry)
            if (abs(totalRes) > 0.004) {
                val resAccount = if (totalRes > 0) "110000" else "119000"
                accBalances[resAccount] = round2((accBalances[resAccount] ?: 0.0) - totalRes)
            }
            val anDate = Calendar.getInstance().apply {
                set(nextYear, Calendar.JANUARY, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val ecr = nextEntryNumber()
            val now = System.currentTimeMillis()
            val anLines = accBalances.toSortedMap().mapNotNull { (code, bal) ->
                val b = round2(bal)
                if (abs(b) < 0.005) null
                else JournalEntryEntity(
                    entryNumber = ecr,
                    journalCode = "AN",
                    dateMillis = anDate,
                    pieceRef = "AN-$nextYear",
                    accountCode = code,
                    label = "[AN] À nouveau $nextYear - ${resolvePcgName(code, profile.bankName, customMap)}",
                    debit = if (b > 0) b else 0.0,
                    credit = if (b < 0) -b else 0.0,
                    validDateMillis = now,
                    generatedKey = genKey
                )
            }
            if (anLines.isNotEmpty()) dao.insertJournalEntries(anLines)
        }
        dao.insertClosedYear(
            ClosedYearEntity(
                year = year,
                closedOnMillis = Formatters.startOfTodayMillis(),
                netResult = bilan.netResult
            )
        )
        return Result.success("Exercice $year clôturé • À-nouveaux $nextYear générés")
    }

    suspend fun saveCustomAccount(codeRaw: String, labelRaw: String): Result<String> {
        val code = codeRaw.trim()
        val label = labelRaw.trim()
        if (!Regex("^[1-7]\\d{3,7}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Le numéro doit commencer par 1 à 7 et comporter 4 à 8 chiffres."))
        }
        if (label.isEmpty()) {
            return Result.failure(IllegalArgumentException("L'intitulé est obligatoire."))
        }
        dao.upsertCustomAccount(CustomAccountEntity(code = code, label = label))
        return Result.success("Compte $code enregistré")
    }

    suspend fun deleteCustomAccount(account: CustomAccountEntity): Result<String> {
        val used = dao.getAllJournalAscOnce().any { it.accountCode == account.code }
        if (used) {
            return Result.failure(IllegalStateException("Impossible de supprimer le compte ${account.code} : utilisé dans le journal."))
        }
        dao.deleteCustomAccount(account)
        return Result.success("Compte supprimé")
    }
    // endregion

    // region JSON Serialization helpers for recurring lines & full backup
    fun encodeLinesToJson(lines: List<SalesDocLineEntity>): String {
        val arr = JSONArray()
        lines.forEach { l ->
            arr.put(
                JSONObject().apply {
                    put("isText", l.isText)
                    put("description", l.description)
                    put("qty", l.quantity)
                    put("unit", l.unit)
                    put("unitPriceHT", l.unitPriceHt)
                    put("discount", l.discountPct)
                    put("vatRate", l.vatRate)
                }
            )
        }
        return arr.toString()
    }

    fun decodeLinesFromJson(raw: String): List<SalesDocLineEntity> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                SalesDocLineEntity(
                    sortOrder = idx,
                    isText = o.optBoolean("isText", false),
                    description = o.optString("description", o.optString("desc", "")),
                    quantity = o.optDouble("qty", 1.0),
                    unit = o.optString("unit", "forfait"),
                    unitPriceHt = o.optDouble("unitPriceHT", o.optDouble("priceHT", 0.0)),
                    discountPct = o.optDouble("discount", 0.0),
                    vatRate = o.optDouble("vatRate", 20.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun exportSnapshot(): BackupSnapshot {
        return BackupSnapshot(
            profile = getProfileOnce(),
            contacts = dao.getAllContactsOnce(),
            articles = dao.getAllArticlesOnce(),
            salesDocs = dao.getAllSalesDocsOnce(),
            recurring = dao.getAllRecurringOnce(),
            invoices = dao.getAllInvoicesOnce(),
            purchases = dao.getAllPurchasesOnce(),
            journal = dao.getAllJournalAscOnce(),
            bankStatements = dao.getAllBankStatementsOnce(),
            bankLines = dao.getAllBankLinesOnce(),
            pendingEntries = dao.observePendingEntries().first(),
            tvaSessions = dao.getAllTvaSessionsOnce(),
            closedYears = dao.getAllClosedYearsOnce(),
            customAccounts = dao.getAllCustomAccountsOnce()
        )
    }

    suspend fun restoreSnapshot(snapshot: BackupSnapshot): Result<String> {
        dao.resetAllData(snapshot.profile.copy(id = 1, lastBackupMillis = System.currentTimeMillis()))
        val contactIdMap = mutableMapOf<Long, Long>()
        snapshot.contacts.forEach { c ->
            val newId = dao.upsertContact(c.copy(id = 0L))
            contactIdMap[c.id] = newId
        }
        snapshot.articles.forEach { a -> dao.upsertArticle(a.copy(id = 0L)) }
        snapshot.recurring.forEach { r ->
            val mappedCid = contactIdMap[r.contactId] ?: r.contactId
            dao.upsertRecurring(r.copy(id = 0L, contactId = mappedCid))
        }
        snapshot.salesDocs.forEach { dwl ->
            val mappedCid = contactIdMap[dwl.doc.contactId] ?: dwl.doc.contactId
            val docId = dao.insertSalesDoc(dwl.doc.copy(id = 0L, contactId = mappedCid))
            if (dwl.lines.isNotEmpty()) {
                dao.insertSalesDocLines(dwl.lines.map { it.copy(id = 0L, docId = docId) })
            }
        }
        snapshot.invoices.forEach { invFull ->
            val mappedCid = contactIdMap[invFull.invoice.contactId] ?: invFull.invoice.contactId
            val invId = dao.insertInvoice(invFull.invoice.copy(id = 0L, contactId = mappedCid))
            if (invFull.lines.isNotEmpty()) {
                dao.insertInvoiceLines(invFull.lines.map { it.copy(id = 0L, invoiceId = invId) })
            }
            invFull.payments.forEach { p ->
                dao.insertInvoicePayment(p.copy(id = 0L, invoiceId = invId))
            }
        }
        snapshot.purchases.forEach { p -> dao.upsertPurchase(p.copy(id = 0L)) }
        if (snapshot.journal.isNotEmpty()) {
            dao.insertJournalEntries(snapshot.journal.map { it.copy(id = 0L) })
        }
        val stmtIdMap = mutableMapOf<Long, Long>()
        snapshot.bankStatements.forEach { s ->
            val newId = dao.insertBankStatement(s.copy(id = 0L))
            stmtIdMap[s.id] = newId
        }
        if (snapshot.bankLines.isNotEmpty()) {
            dao.insertBankLines(
                snapshot.bankLines.map { l ->
                    l.copy(id = 0L, statementId = stmtIdMap[l.statementId] ?: l.statementId)
                }
            )
        }
        snapshot.pendingEntries.forEach { p -> dao.insertPendingEntry(p.copy(id = 0L)) }
        snapshot.tvaSessions.forEach { t -> dao.upsertTvaSession(t.copy(id = 0L)) }
        snapshot.closedYears.forEach { cy -> dao.insertClosedYear(cy) }
        snapshot.customAccounts.forEach { ca -> dao.upsertCustomAccount(ca) }

        return Result.success(
            "Sauvegarde restaurée : ${snapshot.contacts.size} contact(s), ${snapshot.invoices.size} facture(s), ${snapshot.journal.size} ligne(s) de journal"
        )
    }
    // endregion
}

data class BackupSnapshot(
    val profile: CompanyProfileEntity,
    val contacts: List<ContactEntity>,
    val articles: List<ArticleEntity>,
    val salesDocs: List<SalesDocWithLines>,
    val recurring: List<RecurringInvoiceEntity>,
    val invoices: List<InvoiceFull>,
    val purchases: List<PurchaseEntity>,
    val journal: List<JournalEntryEntity>,
    val bankStatements: List<BankStatementEntity>,
    val bankLines: List<BankLineEntity>,
    val pendingEntries: List<PendingEntryEntity>,
    val tvaSessions: List<TvaSessionEntity>,
    val closedYears: List<ClosedYearEntity>,
    val customAccounts: List<CustomAccountEntity>
)
