package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// ---- Enums & Shared Constants ----

enum class ContactType(val label: String) {
    CLIENT("Client"),
    FOURNISSEUR("Fournisseur"),
}

enum class ContactKind(val label: String) {
    SOCIETE("Société"),
    PARTICULIER("Particulier"),
}

enum class SalesDocType(val label: String, val prefix: String) {
    DEVIS("Devis", "D"),
    COMMANDE("Bon de commande", "BC"),
    BL("Bon de livraison", "BL"),
    FACTURE_BROUILLON("Facture en cours", ""),
}

enum class RecurringFreq(val label: String, val months: Int) {
    MENSUELLE("Mensuelle", 1),
    TRIMESTRIELLE("Trimestrielle", 3),
    SEMESTRIELLE("Semestrielle", 6),
    ANNUELLE("Annuelle", 12),
}

val PAYMENT_MODES = listOf("Virement", "Chèque", "Carte bancaire", "Prélèvement", "Espèces")
val SERVICE_UNITS = listOf("forfait", "heure", "mois", "m²", "intervention", "unité")
val VAT_RATES = listOf(20.0, 10.0, 5.5, 2.1, 0.0)

val CLEANING_PRESETS = listOf(
    "PRESTATION DE NETTOYAGE",
    "Entretien courant de bureaux",
    "Nettoyage des vitres et encadrements",
    "Remise en état après travaux",
    "Entretien des parties communes (copropriété)",
    "Nettoyage fin de bail / état des lieux",
    "Désinfection et sanitaires",
    "Shampouinage moquette / tapis",
    "Décapage et cirage des sols",
)

// ---- Room Entities ----

@Entity(tableName = "company_profile")
data class CompanyProfileEntity(
    @PrimaryKey val id: Int = 1,
    val companyName: String = "JACQUET NETTOYAGE - HALY JACQUET",
    val legalStatus: String = "Entreprise individuelle",
    val siret: String = "41936722200041",
    val rcs: String = "RCS TOULOUSE 419 367 222",
    val vatNumber: String = "FR38419367222",
    val address: String = "5 RUE DE BELMONT\nBAT C10 appat 104",
    val postalCity: String = "31270 CUGNAUX - FRANCE",
    val phone: String = "06-85-79-26-51",
    val email: String = "jacquet.nettoyage@gmail.com",
    val bankName: String = "QONTO",
    val bankAccountCode: String = "512100",
    val iban: String = "FR7616958000013609830906116",
    val bic: String = "QNTOFRP1XXX",
    val vatExempt: Boolean = false,
    val defaultVatRate: Double = 20.0,
    val paymentTermsDays: Int = 30,
    val invoiceFooter: String = "Pas d'escompte pour paiement anticipé. Passée la date d'échéance, tout paiement différé entraîne l'application d'une pénalité de 3 fois le taux d'intérêt légal (loi 2008-776 du 04/08/2008) ainsi qu'une indemnité forfaitaire pour frais de recouvrement de 40 euros (Décret 2012-1115 du 02/10/2012).",
    val logoUri: String = "",
    val lastBackupMillis: Long = 0L,
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String = ContactType.CLIENT.name,
    val kind: String = ContactKind.SOCIETE.name,
    val code: String = "",
    val name: String,
    val lastName: String = "",
    val firstName: String = "",
    val street: String = "",
    val street2: String = "",
    val zip: String = "",
    val city: String = "",
    val country: String = "France",
    val shipOn: Boolean = false,
    val shipAddress: String = "",
    val phone: String = "",
    val mobile: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val siren: String = "",
    val siret: String = "",
    val vat: String = "",
    val active: Boolean = true,
    val accountCode: String = "411000",
    val paymentDelay: Int = 30,
    val paymentMode: String = "Virement",
    val contactPerson: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val typeEnum: ContactType
        get() = ContactType.entries.firstOrNull { it.name == type } ?: ContactType.CLIENT

    val kindEnum: ContactKind
        get() = ContactKind.entries.firstOrNull { it.name == kind } ?: ContactKind.SOCIETE

    val fullAddress: String
        get() = listOf(
            street.takeIf { it.isNotBlank() },
            street2.takeIf { it.isNotBlank() },
            listOf(zip, city, country).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
        ).filterNotNull().joinToString("\n")
}

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val code: String = "",
    val label: String,
    val description: String = "",
    val unit: String = "forfait",
    val priceHt: Double = 0.0,
    val vatRate: Double = 20.0,
    val accountCode: String = "706000",
    val active: Boolean = true,
)

@Entity(tableName = "sales_docs")
data class SalesDocEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String = SalesDocType.DEVIS.name,
    val number: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val secondaryDateMillis: Long? = null, // validUntil / deliveryDate / dueDate
    val contactId: Long = 0L,
    val clientName: String,
    val clientAddress: String = "",
    val clientSiren: String = "",
    val clientVat: String = "",
    val operationNature: String = "Prestation de services",
    val title: String = "",
    val status: String = "en_cours", // en_cours, accepte, refuse, facture, livree, a_livrer, livre, brouillon
    val notes: String = "",
    val linkedInvoiceNumber: String = "",
    val sourceDocId: Long? = null,
    val recurringId: Long? = null,
    val subtotalHt: Double = 0.0,
    val vatAmount: Double = 0.0,
    val totalTtc: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val docTypeEnum: SalesDocType
        get() = SalesDocType.entries.firstOrNull { it.name == type } ?: SalesDocType.DEVIS
}

@Entity(
    tableName = "sales_doc_lines",
    foreignKeys = [
        ForeignKey(
            entity = SalesDocEntity::class,
            parentColumns = ["id"],
            childColumns = ["docId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("docId")],
)
data class SalesDocLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val docId: Long = 0L,
    val sortOrder: Int = 0,
    val isText: Boolean = false,
    val articleId: Long? = null,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "forfait",
    val unitPriceHt: Double = 0.0,
    val discountPct: Double = 0.0,
    val vatRate: Double = 20.0,
) {
    val lineTotalHt: Double
        get() = if (isText) 0.0 else quantity * unitPriceHt * (1.0 - discountPct.coerceIn(0.0, 100.0) / 100.0)
}

data class SalesDocWithLines(
    @Embedded val doc: SalesDocEntity,
    @Relation(parentColumn = "id", entityColumn = "docId")
    val lines: List<SalesDocLineEntity>,
) {
    val sortedLines: List<SalesDocLineEntity>
        get() = lines.sortedBy { it.sortOrder }
}

@Entity(tableName = "recurring_invoices")
data class RecurringInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contactId: Long,
    val clientName: String,
    val title: String = "",
    val frequency: String = RecurringFreq.MENSUELLE.name,
    val nextDateMillis: Long,
    val endDateMillis: Long? = null,
    val lastGeneratedMillis: Long? = null,
    val sourceNumber: String = "",
    val active: Boolean = true,
    val cancelled: Boolean = false,
    val linesJson: String = "[]",
    val totalTtc: Double = 0.0,
) {
    val freqEnum: RecurringFreq
        get() = RecurringFreq.entries.firstOrNull { it.name == frequency } ?: RecurringFreq.MENSUELLE
}

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val number: String, // F-YYYYMM-NNN
    val title: String = "",
    val dateMillis: Long,
    val dueDateMillis: Long,
    val contactId: Long = 0L,
    val clientName: String,
    val clientAddress: String = "",
    val clientEmail: String = "",
    val clientSiren: String = "",
    val clientVat: String = "",
    val operationNature: String = "Prestation de services",
    val sent: Boolean = false,
    val vatExempt: Boolean = false,
    val subtotalHt: Double = 0.0,
    val vatAmount: Double = 0.0,
    val totalTtc: Double = 0.0,
    val amountPaid: Double = 0.0,
    val cancelled: Boolean = false,
    val cancelledDateMillis: Long? = null,
    val linkedDevisNumber: String = "",
    val recurringId: Long? = null,
    val remindersLog: String = "", // comma-separated dates dd/MM/yyyy
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val remainingDue: Double
        get() = if (cancelled) 0.0 else (totalTtc - amountPaid).coerceAtLeast(0.0)

    val isSettled: Boolean
        get() = !cancelled && remainingDue <= 0.005

    val reminderDates: List<String>
        get() = remindersLog.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "invoice_lines",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("invoiceId")],
)
data class InvoiceLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceId: Long = 0L,
    val sortOrder: Int = 0,
    val isText: Boolean = false,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "forfait",
    val unitPriceHt: Double = 0.0,
    val discountPct: Double = 0.0,
    val vatRate: Double = 20.0,
) {
    val lineTotalHt: Double
        get() = if (isText) 0.0 else quantity * unitPriceHt * (1.0 - discountPct.coerceIn(0.0, 100.0) / 100.0)
}

@Entity(
    tableName = "invoice_payments",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("invoiceId")],
)
data class InvoicePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceId: Long,
    val dateMillis: Long,
    val amount: Double,
    val mode: String = "Virement",
    val reference: String = "",
    val bankAccountCode: String = "512100",
    val bankLineId: Long? = null,
    val cancelled: Boolean = false,
)

data class InvoiceFull(
    @Embedded val invoice: InvoiceEntity,
    @Relation(parentColumn = "id", entityColumn = "invoiceId")
    val lines: List<InvoiceLineEntity>,
    @Relation(parentColumn = "id", entityColumn = "invoiceId")
    val payments: List<InvoicePaymentEntity>,
) {
    val sortedLines: List<InvoiceLineEntity>
        get() = lines.sortedBy { it.sortOrder }

    val activePayments: List<InvoicePaymentEntity>
        get() = payments.filter { !it.cancelled }.sortedByDescending { it.dateMillis }
}

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateMillis: Long,
    val supplier: String,
    val accountCode: String = "606300",
    val label: String = "",
    val refPiece: String = "",
    val paymentMode: String = "Carte bancaire",
    val amountHt: Double = 0.0,
    val vatRate: Double = 20.0,
    val vatAmount: Double = 0.0,
    val totalTtc: Double = 0.0,
    val reconciled: Boolean = false,
    val reconciledDateMillis: Long? = null,
    val bankLineId: Long? = null,
    val cancelled: Boolean = false,
    val fromBankAuto: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryNumber: Int = 0, // EcritureNum séquentiel
    val journalCode: String = "OD", // VE, AC, BQ, OD, AN
    val dateMillis: Long,
    val pieceRef: String = "",
    val accountCode: String,
    val label: String,
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val validDateMillis: Long = System.currentTimeMillis(),
    val generatedKey: String = "", // ex. "AN2027" ou "REVERSAL:12"
)

@Entity(tableName = "bank_statements")
data class BankStatementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String = "",
    val description: String = "",
    val endDateMillis: Long,
    val openingBalance: Double = 0.0,
    val closingBalance: Double = 0.0,
    val iban: String = "",
    val importedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "bank_lines")
data class BankLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val statementId: Long? = null,
    val dateMillis: Long,
    val label: String,
    val amount: Double, // > 0 credit / reçu, < 0 debit / dépensé
    val reconciled: Boolean = false,
    val matchedRef: String = "",
    val pendingEntryId: Long? = null,
    val ignoredDuplicate: Boolean = false,
)

@Entity(tableName = "pending_entries")
data class PendingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bankLineId: Long? = null,
    val bankDateMillis: Long,
    val bankLabel: String,
    val bankAmount: Double,
    val dateMillis: Long,
    val label: String,
    val supplier: String = "",
    val accountCode: String = "606300",
    val vatRate: Double = 20.0,
    val amountHt: Double = 0.0,
    val vatAmount: Double = 0.0,
    val amountTtc: Double = 0.0,
    val confidence: String = "medium",
    val note: String = "",
    val status: String = "pending_validation", // pending_validation, validated
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tva_sessions")
data class TvaSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodEndMillis: Long,
    val status: String = "en_cours", // en_cours, valide
    val paid: Boolean = false,
    val collectedBase: Double = 0.0,
    val collectedVat: Double = 0.0,
    val deductiblePurchasesVat: Double = 0.0,
    val otherDeductibleVat: Double = 0.0,
    val prevCreditReport: Double = 0.0,
    val refundRequested: Double = 0.0,
    val netDue: Double = 0.0,
    val creditCarryForward: Double = 0.0,
    val validatedOnMillis: Long? = null,
    val linesSnapshotJson: String = "[]",
)

@Entity(tableName = "closed_years")
data class ClosedYearEntity(
    @PrimaryKey val year: Int,
    val closedOnMillis: Long = System.currentTimeMillis(),
    val netResult: Double = 0.0,
)

@Entity(tableName = "custom_accounts")
data class CustomAccountEntity(
    @PrimaryKey val code: String,
    val label: String,
)
