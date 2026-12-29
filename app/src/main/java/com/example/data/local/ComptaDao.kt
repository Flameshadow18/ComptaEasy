package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ComptaDao {
    // Company Profile
    @Query("SELECT * FROM company_profile WHERE id = 1")
    fun observeProfile(): Flow<CompanyProfileEntity?>

    @Query("SELECT * FROM company_profile WHERE id = 1")
    suspend fun getProfileOnce(): CompanyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CompanyProfileEntity)

    // Contacts
    @Query("SELECT * FROM contacts ORDER BY name COLLATE NOCASE ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllContactsOnce(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity): Long

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    @Query("DELETE FROM contacts")
    suspend fun clearContacts()

    // Articles
    @Query("SELECT * FROM articles ORDER BY label COLLATE NOCASE ASC")
    fun observeArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles ORDER BY label COLLATE NOCASE ASC")
    suspend fun getAllArticlesOnce(): List<ArticleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArticle(article: ArticleEntity): Long

    @Delete
    suspend fun deleteArticle(article: ArticleEntity)

    @Query("DELETE FROM articles")
    suspend fun clearArticles()

    // Sales Docs (Devis, BC, BL, Factures brouillon)
    @Transaction
    @Query("SELECT * FROM sales_docs ORDER BY dateMillis DESC, id DESC")
    fun observeSalesDocs(): Flow<List<SalesDocWithLines>>

    @Transaction
    @Query("SELECT * FROM sales_docs ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllSalesDocsOnce(): List<SalesDocWithLines>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesDoc(doc: SalesDocEntity): Long

    @Update
    suspend fun updateSalesDoc(doc: SalesDocEntity)

    @Query("DELETE FROM sales_docs WHERE id = :id")
    suspend fun deleteSalesDocById(id: Long)

    @Query("DELETE FROM sales_docs")
    suspend fun clearSalesDocs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesDocLines(lines: List<SalesDocLineEntity>)

    @Query("DELETE FROM sales_doc_lines WHERE docId = :docId")
    suspend fun deleteSalesDocLines(docId: Long)

    @Transaction
    suspend fun saveSalesDocWithLines(doc: SalesDocEntity, lines: List<SalesDocLineEntity>): Long {
        val docId = if (doc.id == 0L) {
            insertSalesDoc(doc)
        } else {
            updateSalesDoc(doc)
            deleteSalesDocLines(doc.id)
            doc.id
        }
        val bound = lines.mapIndexed { idx, l -> l.copy(id = 0L, docId = docId, sortOrder = idx) }
        if (bound.isNotEmpty()) insertSalesDocLines(bound)
        return docId
    }

    // Recurring invoices
    @Query("SELECT * FROM recurring_invoices ORDER BY nextDateMillis ASC")
    fun observeRecurring(): Flow<List<RecurringInvoiceEntity>>

    @Query("SELECT * FROM recurring_invoices ORDER BY nextDateMillis ASC")
    suspend fun getAllRecurringOnce(): List<RecurringInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(rec: RecurringInvoiceEntity): Long

    @Delete
    suspend fun deleteRecurring(rec: RecurringInvoiceEntity)

    @Query("DELETE FROM recurring_invoices")
    suspend fun clearRecurring()

    // Accounted Invoices
    @Transaction
    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, id DESC")
    fun observeInvoices(): Flow<List<InvoiceFull>>

    @Transaction
    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllInvoicesOnce(): List<InvoiceFull>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Update
    suspend fun updateInvoice(invoice: InvoiceEntity)

    @Query("DELETE FROM invoices")
    suspend fun clearInvoices()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceLines(lines: List<InvoiceLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoicePayment(payment: InvoicePaymentEntity): Long

    @Update
    suspend fun updateInvoicePayment(payment: InvoicePaymentEntity)

    @Transaction
    suspend fun saveInvoiceWithLines(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>): Long {
        val invId = insertInvoice(invoice)
        val bound = lines.mapIndexed { idx, l -> l.copy(id = 0L, invoiceId = invId, sortOrder = idx) }
        if (bound.isNotEmpty()) insertInvoiceLines(bound)
        return invId
    }

    // Purchases
    @Query("SELECT * FROM purchases ORDER BY dateMillis DESC, id DESC")
    fun observePurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllPurchasesOnce(): List<PurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: PurchaseEntity): Long

    @Update
    suspend fun updatePurchase(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases")
    suspend fun clearPurchases()

    // Journal (double-entry)
    @Query("SELECT * FROM journal_entries ORDER BY dateMillis DESC, entryNumber DESC, id DESC")
    fun observeJournal(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY dateMillis ASC, entryNumber ASC, id ASC")
    suspend fun getAllJournalAscOnce(): List<JournalEntryEntity>

    @Query("SELECT MAX(entryNumber) FROM journal_entries")
    suspend fun getMaxEntryNumber(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntries(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM journal_entries")
    suspend fun clearJournal()

    // Bank Statements & Lines
    @Query("SELECT * FROM bank_statements ORDER BY endDateMillis DESC, id DESC")
    fun observeBankStatements(): Flow<List<BankStatementEntity>>

    @Query("SELECT * FROM bank_statements ORDER BY endDateMillis DESC, id DESC")
    suspend fun getAllBankStatementsOnce(): List<BankStatementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBankStatement(st: BankStatementEntity): Long

    @Query("DELETE FROM bank_statements WHERE id = :id")
    suspend fun deleteBankStatementById(id: Long)

    @Query("DELETE FROM bank_statements")
    suspend fun clearBankStatements()

    @Query("SELECT * FROM bank_lines ORDER BY dateMillis DESC, id DESC")
    fun observeBankLines(): Flow<List<BankLineEntity>>

    @Query("SELECT * FROM bank_lines ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllBankLinesOnce(): List<BankLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBankLines(lines: List<BankLineEntity>)

    @Update
    suspend fun updateBankLine(line: BankLineEntity)

    @Query("DELETE FROM bank_lines WHERE statementId = :statementId AND reconciled = 0")
    suspend fun deleteUnreconciledLinesForStatement(statementId: Long)

    @Query("DELETE FROM bank_lines")
    suspend fun clearBankLines()

    // Pending entries (from Bank -> Achats & Journal à valider)
    @Query("SELECT * FROM pending_entries ORDER BY dateMillis DESC, id DESC")
    fun observePendingEntries(): Flow<List<PendingEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingEntry(entry: PendingEntryEntity): Long

    @Update
    suspend fun updatePendingEntry(entry: PendingEntryEntity)

    @Delete
    suspend fun deletePendingEntry(entry: PendingEntryEntity)

    @Query("DELETE FROM pending_entries")
    suspend fun clearPendingEntries()

    // TVA Sessions
    @Query("SELECT * FROM tva_sessions ORDER BY periodEndMillis DESC, id DESC")
    fun observeTvaSessions(): Flow<List<TvaSessionEntity>>

    @Query("SELECT * FROM tva_sessions ORDER BY periodEndMillis DESC, id DESC")
    suspend fun getAllTvaSessionsOnce(): List<TvaSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTvaSession(session: TvaSessionEntity): Long

    @Delete
    suspend fun deleteTvaSession(session: TvaSessionEntity)

    @Query("DELETE FROM tva_sessions")
    suspend fun clearTvaSessions()

    // Closed Years
    @Query("SELECT * FROM closed_years ORDER BY year DESC")
    fun observeClosedYears(): Flow<List<ClosedYearEntity>>

    @Query("SELECT * FROM closed_years ORDER BY year DESC")
    suspend fun getAllClosedYearsOnce(): List<ClosedYearEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClosedYear(closedYear: ClosedYearEntity)

    @Query("DELETE FROM closed_years")
    suspend fun clearClosedYears()

    // Custom Accounts
    @Query("SELECT * FROM custom_accounts ORDER BY code ASC")
    fun observeCustomAccounts(): Flow<List<CustomAccountEntity>>

    @Query("SELECT * FROM custom_accounts ORDER BY code ASC")
    suspend fun getAllCustomAccountsOnce(): List<CustomAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomAccount(account: CustomAccountEntity)

    @Delete
    suspend fun deleteCustomAccount(account: CustomAccountEntity)

    @Query("DELETE FROM custom_accounts")
    suspend fun clearCustomAccounts()

    @Transaction
    suspend fun resetAllData(defaultProfile: CompanyProfileEntity) {
        clearPendingEntries()
        clearBankLines()
        clearBankStatements()
        clearTvaSessions()
        clearJournal()
        clearPurchases()
        clearInvoices()
        clearRecurring()
        clearSalesDocs()
        clearArticles()
        clearContacts()
        clearClosedYears()
        clearCustomAccounts()
        upsertProfile(defaultProfile)
    }
}
