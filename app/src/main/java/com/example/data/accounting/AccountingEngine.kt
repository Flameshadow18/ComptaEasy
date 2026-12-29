package com.example.data.accounting

import com.example.data.local.BILAN_ACTIF_ROWS
import com.example.data.local.BILAN_PASSIF_ROWS
import com.example.data.local.BankLineEntity
import com.example.data.local.CR_ROWS
import com.example.data.local.InvoiceFull
import com.example.data.local.JournalEntryEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.resolvePcgName
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToLong

fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

fun yearOf(millis: Long): Int = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)

data class AccountSummaryRow(
    val code: String,
    val label: String,
    val classChar: Char,
    val report: Double,
    val debit: Double,
    val credit: Double,
    val solde: Double,
    val soldeDebiteur: Double,
    val soldeCrediteur: Double,
    val isCustom: Boolean,
)

data class JournalGroup(
    val entryNumber: Int,
    val journalCode: String,
    val dateMillis: Long,
    val pieceRef: String,
    val lines: List<JournalEntryEntity>,
    val totalDebit: Double,
    val totalCredit: Double,
) {
    val isBalanced: Boolean get() = abs(totalDebit - totalCredit) < 0.01
}

data class GrandLivreAccount(
    val code: String,
    val label: String,
    val opening: Double,
    val rows: List<Pair<JournalEntryEntity, Double>>, // entry + running balance
    val totalDebit: Double,
    val totalCredit: Double,
    val closing: Double,
)

data class CompteResultatRow(
    val id: String,
    val label: String,
    val amountN: Double,
    val amountN1: Double,
    val isHeader: Boolean,
    val isTotal: Boolean,
    val strong: Boolean,
)

data class BilanLineResult(
    val kind: String,
    val label: String,
    val brut: Double = 0.0,
    val amort: Double = 0.0,
    val netN: Double = 0.0,
    val netN1: Double = 0.0,
)

data class BilanReport(
    val actifRows: List<BilanLineResult>,
    val passifRows: List<BilanLineResult>,
    val totalActif: Double,
    val totalPassif: Double,
    val netResult: Double,
) {
    val ecart: Double get() = round2(totalActif - totalPassif)
    val isBalanced: Boolean get() = abs(ecart) < 0.01
}

data class TvaLineCandidate(
    val key: String,
    val kind: String, // "S" collectée, "P" déductible
    val dateMillis: Long,
    val docRef: String,
    val description: String,
    val tiers: String,
    val rate: Double,
    val baseHt: Double,
    val vatAmount: Double,
)

data class TvaComputedTotals(
    val byRate: Map<Double, Pair<Double, Double>>, // rate -> (baseHt, vat)
    val totalBaseHt: Double,
    val totalCollectedVat: Double,
    val totalDeductiblePurchases: Double,
    val totalDeductible: Double,
    val netDue: Double,
    val credit: Double,
    val carryForward: Double,
    val candidates: List<TvaLineCandidate>,
)

data class MatchProposal(
    val bankLine: BankLineEntity,
    val kind: String, // "INVOICE" or "PURCHASE"
    val targetId: Long,
    val targetRef: String,
    val targetLabel: String,
    val targetAmount: Double,
    val reason: String,
    val score: Int,
)

object AccountingEngine {

    fun computeProfitLoss(
        entries: List<JournalEntryEntity>,
        year: Int,
    ): Pair<Double, Double> {
        var produits = 0.0
        var charges = 0.0
        entries.filter { yearOf(it.dateMillis) == year }.forEach { e ->
            val sol = e.debit - e.credit
            when (e.accountCode.firstOrNull()) {
                '7' -> produits -= sol
                '6' -> charges += sol
            }
        }
        return round2(produits) to round2(charges)
    }

    fun groupJournal(entries: List<JournalEntryEntity>, year: Int, journalFilter: String? = null): List<JournalGroup> {
        val filtered = entries.filter {
            yearOf(it.dateMillis) == year && (journalFilter.isNullOrBlank() || it.journalCode == journalFilter)
        }
        return filtered
            .groupBy { if (it.entryNumber > 0) "E${it.entryNumber}" else "U${it.id}" }
            .values
            .map { lines ->
                val sorted = lines.sortedBy { it.id }
                val first = sorted.first()
                JournalGroup(
                    entryNumber = first.entryNumber,
                    journalCode = first.journalCode,
                    dateMillis = first.dateMillis,
                    pieceRef = first.pieceRef,
                    lines = sorted,
                    totalDebit = round2(sorted.sumOf { it.debit }),
                    totalCredit = round2(sorted.sumOf { it.credit }),
                )
            }
            .sortedWith(compareBy({ if (it.journalCode == "AN") 0 else 1 }, { it.dateMillis }, { it.entryNumber }))
    }

    private fun balanceDataForYear(entries: List<JournalEntryEntity>, year: Int): Triple<Map<String, Pair<Double, Double>>, Double, Double> {
        val hasAn = entries.any { yearOf(it.dateMillis) == year && it.journalCode == "AN" }
        val startYear = if (hasAn) year else 1900
        val acc = mutableMapOf<String, Pair<Double, Double>>()
        var carry = 0.0
        var result = 0.0

        entries.forEach { e ->
            val ey = yearOf(e.dateMillis)
            if (ey > year || ey < startYear) return@forEach
            val c = e.accountCode.firstOrNull() ?: return@forEach
            if (c == '6' || c == '7') {
                val net = e.credit - e.debit
                if (ey == year) result += net else carry += net
            } else {
                val cur = acc[e.accountCode] ?: (0.0 to 0.0)
                acc[e.accountCode] = (cur.first + e.debit) to (cur.second + e.credit)
            }
        }
        return Triple(acc, if (hasAn) 0.0 else round2(carry), round2(result))
    }

    fun buildBalance(
        entries: List<JournalEntryEntity>,
        year: Int,
        bankName: String,
        customAccounts: Map<String, String>,
    ): List<AccountSummaryRow> {
        val mov = mutableMapOf<String, Pair<Double, Double>>()
        entries.filter { yearOf(it.dateMillis) == year }.forEach { e ->
            val cur = mov[e.accountCode] ?: (0.0 to 0.0)
            mov[e.accountCode] = (cur.first + e.debit) to (cur.second + e.credit)
        }
        val (bsAcc, _, _) = balanceDataForYear(entries, year)
        val allCodes = (mov.keys + bsAcc.keys + customAccounts.keys).toSortedSet()

        return allCodes.mapNotNull { code ->
            val (d, c) = mov[code] ?: (0.0 to 0.0)
            val cl = code.firstOrNull() ?: ' '
            val (bd, bc) = bsAcc[code] ?: (0.0 to 0.0)
            val solde = if (cl == '6' || cl == '7') round2(d - c) else round2(bd - bc)
            val rep = if (cl == '6' || cl == '7') 0.0 else round2(solde - (d - c))
            if (d == 0.0 && c == 0.0 && abs(solde) < 0.005 && !customAccounts.containsKey(code)) {
                null
            } else {
                AccountSummaryRow(
                    code = code,
                    label = resolvePcgName(code, bankName, customAccounts),
                    classChar = cl,
                    report = rep,
                    debit = round2(d),
                    credit = round2(c),
                    solde = solde,
                    soldeDebiteur = if (solde > 0.004) solde else 0.0,
                    soldeCrediteur = if (solde < -0.004) -solde else 0.0,
                    isCustom = customAccounts.containsKey(code),
                )
            }
        }
    }

    fun buildGrandLivre(
        entries: List<JournalEntryEntity>,
        year: Int,
        bankName: String,
        customAccounts: Map<String, String>,
        query: String = "",
    ): List<GrandLivreAccount> {
        val q = query.trim().lowercase()
        val byAccount = entries.groupBy { it.accountCode }.toSortedMap()
        val out = mutableListOf<GrandLivreAccount>()
        val hasAn = entries.any { yearOf(it.dateMillis) == year && it.journalCode == "AN" }
        val baseYear = if (hasAn) year else 1900

        byAccount.forEach { (code, list) ->
            val label = resolvePcgName(code, bankName, customAccounts)
            if (q.isNotEmpty() && !code.lowercase().contains(q) && !label.lowercase().contains(q)) {
                return@forEach
            }
            val isBS = code.firstOrNull()?.let { it != '6' && it != '7' } ?: false
            val opening = if (isBS) {
                round2(list.filter { yearOf(it.dateMillis) in baseYear until year }.sumOf { it.debit - it.credit })
            } else {
                0.0
            }
            val yearLines = list.filter { yearOf(it.dateMillis) == year }.sortedWith(compareBy({ it.dateMillis }, { it.entryNumber }, { it.id }))
            if (yearLines.isEmpty() && abs(opening) < 0.005) return@forEach

            var run = opening
            val rows = yearLines.map { e ->
                run = round2(run + e.debit - e.credit)
                e to run
            }
            out.add(
                GrandLivreAccount(
                    code = code,
                    label = label,
                    opening = opening,
                    rows = rows,
                    totalDebit = round2(yearLines.sumOf { it.debit }),
                    totalCredit = round2(yearLines.sumOf { it.credit }),
                    closing = run,
                ),
            )
        }
        return out
    }

    private fun computeCrValues(entries: List<JournalEntryEntity>, year: Int): Map<String, Double> {
        val vals = mutableMapOf<String, Double>()
        CR_ROWS.filter { it.id.isNotEmpty() }.forEach { vals[it.id] = 0.0 }
        val rules = CR_ROWS.filter { it.prefixes.isNotEmpty() }

        entries.filter { yearOf(it.dateMillis) == year }.forEach { e ->
            val ch = e.accountCode.firstOrNull() ?: return@forEach
            if (ch != '6' && ch != '7') return@forEach
            val side = if (ch == '7') "P" else "C"
            val matched = rules
                .filter { it.side == side }
                .flatMap { r -> r.prefixes.map { p -> r to p } }
                .filter { (_, p) -> e.accountCode.startsWith(p) }
                .maxByOrNull { (_, p) -> p.length }
                ?.first
                ?: rules.first { it.id == if (ch == '7') "autres_prod" else "autres_chg" }
            val delta = if (side == "P") e.credit - e.debit else e.debit - e.credit
            vals[matched.id] = (vals[matched.id] ?: 0.0) + delta
        }

        fun v(k: String) = vals[k] ?: 0.0
        vals["ca"] = v("ventes_march") + v("prod_biens") + v("prod_serv")
        vals["prod_expl"] = v("ca") + v("prod_stock") + v("prod_immo") + v("subv") + v("reprises") + v("autres_prod")
        vals["chg_expl"] = v("ach_march") + v("var_march") + v("ach_mat") + v("var_mat") + v("autres_ach") +
            v("impots") + v("salaires") + v("soc") + v("dot_amort") + v("dot_prov_immo") +
            v("dot_prov_circ") + v("dot_prov_risq") + v("autres_chg")
        vals["res_expl"] = v("prod_expl") - v("chg_expl")
        vals["res_fin"] = v("prod_fin") - v("chg_fin")
        vals["res_exc"] = v("prod_exc") - v("chg_exc")
        vals["tot_prod"] = v("prod_expl") + v("prod_fin") + v("prod_exc")
        vals["tot_chg"] = v("chg_expl") + v("chg_fin") + v("chg_exc") + v("is")
        vals["resultat"] = v("tot_prod") - v("tot_chg")
        return vals.mapValues { round2(it.value) }
    }

    fun buildCompteResultat(entries: List<JournalEntryEntity>, year: Int): List<CompteResultatRow> {
        val cur = computeCrValues(entries, year)
        val prev = computeCrValues(entries, year - 1)
        return CR_ROWS.map { r ->
            CompteResultatRow(
                id = r.id,
                label = r.label,
                amountN = if (r.id.isNotEmpty()) cur[r.id] ?: 0.0 else 0.0,
                amountN1 = if (r.id.isNotEmpty()) prev[r.id] ?: 0.0 else 0.0,
                isHeader = r.isHeader,
                isTotal = r.isTotal,
                strong = r.strong,
            )
        }
    }

    private fun computeSingleBilan(entries: List<JournalEntryEntity>, year: Int): Triple<Map<String, Double>, Map<String, Double>, Triple<Map<String, Double>, Double, Double>> {
        val (acc, carry, result) = balanceDataForYear(entries, year)
        val aGross = mutableMapOf<String, Double>()
        val amort = mutableMapOf<String, Double>()
        val passif = mutableMapOf<String, Double>()

        fun longestMatch(rules: List<com.example.data.local.BilanRowDef>, code: String): String? =
            rules.filter { it.kind == "R" && it.prefixes.isNotEmpty() }
                .flatMap { r -> r.prefixes.map { p -> r.id to p } }
                .filter { (_, p) -> code.startsWith(p) }
                .maxByOrNull { (_, p) -> p.length }
                ?.first

        acc.forEach { (code, pair) ->
            val bal = round2(pair.first - pair.second)
            if (abs(bal) < 0.005) return@forEach
            val ch = code.firstOrNull() ?: return@forEach
            val assetCode = when {
                code.startsWith("28") || code.startsWith("29") -> "2" + code.substring(2)
                code.startsWith("39") -> "3" + code.substring(2)
                code.startsWith("491") -> "411" + code.substring(3)
                code.startsWith("49") -> "467"
                code.startsWith("59") -> "50"
                else -> null
            }
            if (assetCode != null) {
                val id = longestMatch(BILAN_ACTIF_ROWS, assetCode)
                    ?: if (code.startsWith("2") || code.startsWith("3")) "cor_autres" else "cr_autres"
                amort[id] = (amort[id] ?: 0.0) - bal
                return@forEach
            }
            when (ch) {
                '1' -> {
                    val id = longestMatch(BILAN_PASSIF_ROWS, code) ?: "p_cap"
                    passif[id] = (passif[id] ?: 0.0) - bal
                }
                '2', '3' -> {
                    val id = longestMatch(BILAN_ACTIF_ROWS, code) ?: "cor_autres"
                    aGross[id] = (aGross[id] ?: 0.0) + bal
                }
                '4', '5' -> {
                    if (code.startsWith("487")) {
                        passif["p_autres"] = (passif["p_autres"] ?: 0.0) - bal
                    } else if (code.startsWith("486")) {
                        aGross["reg_cca"] = (aGross["reg_cca"] ?: 0.0) + bal
                    } else if (bal > 0) {
                        val id = longestMatch(BILAN_ACTIF_ROWS, code) ?: if (ch == '5') "div_dispo" else "cr_autres"
                        aGross[id] = (aGross[id] ?: 0.0) + bal
                    } else {
                        val id = longestMatch(BILAN_PASSIF_ROWS, code) ?: if (ch == '5') "p_bq" else "p_autres"
                        passif[id] = (passif[id] ?: 0.0) - bal
                    }
                }
            }
        }
        passif["p_report"] = (passif["p_report"] ?: 0.0) + carry
        passif["p_resultat"] = result
        val net = mutableMapOf<String, Double>()
        (aGross.keys + amort.keys).forEach { k -> net[k] = round2((aGross[k] ?: 0.0) - (amort[k] ?: 0.0)) }
        return Triple(aGross, amort, Triple(passif, carry, result))
    }

    fun buildBilan(entries: List<JournalEntryEntity>, year: Int): BilanReport {
        val (gN, amN, pPackN) = computeSingleBilan(entries, year)
        val (gN1, amN1, pPackN1) = computeSingleBilan(entries, year - 1)
        val pN = pPackN.first
        val pN1 = pPackN1.first

        fun netOf(g: Map<String, Double>, am: Map<String, Double>, id: String) = round2((g[id] ?: 0.0) - (am[id] ?: 0.0))

        val actifResults = BILAN_ACTIF_ROWS.map { row ->
            when (row.kind) {
                "H" -> BilanLineResult("H", row.label)
                "R" -> BilanLineResult(
                    kind = "R",
                    label = row.label,
                    brut = round2(gN[row.id] ?: 0.0),
                    amort = round2(amN[row.id] ?: 0.0),
                    netN = netOf(gN, amN, row.id),
                    netN1 = netOf(gN1, amN1, row.id),
                )
                else -> {
                    val ids = BILAN_ACTIF_ROWS.filter { it.kind == "R" && it.group in row.sumGroups }.map { it.id }
                    BilanLineResult(
                        kind = row.kind,
                        label = row.label,
                        brut = round2(ids.sumOf { gN[it] ?: 0.0 }),
                        amort = round2(ids.sumOf { amN[it] ?: 0.0 }),
                        netN = round2(ids.sumOf { netOf(gN, amN, it) }),
                        netN1 = round2(ids.sumOf { netOf(gN1, amN1, it) }),
                    )
                }
            }
        }
        val passifResults = BILAN_PASSIF_ROWS.map { row ->
            when (row.kind) {
                "H" -> BilanLineResult("H", row.label)
                "R" -> BilanLineResult(
                    kind = "R",
                    label = row.label,
                    netN = round2(pN[row.id] ?: 0.0),
                    netN1 = round2(pN1[row.id] ?: 0.0),
                )
                else -> {
                    val ids = BILAN_PASSIF_ROWS.filter { it.kind == "R" && it.group in row.sumGroups }.map { it.id }
                    BilanLineResult(
                        kind = row.kind,
                        label = row.label,
                        netN = round2(ids.sumOf { pN[it] ?: 0.0 }),
                        netN1 = round2(ids.sumOf { pN1[it] ?: 0.0 }),
                    )
                }
            }
        }

        val totalA = actifResults.lastOrNull { it.kind == "G" }?.netN ?: 0.0
        val totalP = passifResults.lastOrNull { it.kind == "G" }?.netN ?: 0.0
        return BilanReport(actifResults, passifResults, totalA, totalP, pPackN.third)
    }

    /** Calcul TVA sur les encaissements (ventes payées + achats rapprochés) */
    fun computeTva(
        invoices: List<InvoiceFull>,
        purchases: List<PurchaseEntity>,
        periodEndMillis: Long,
        otherDeductible: Double = 0.0,
        prevCredit: Double = 0.0,
        refundRequested: Double = 0.0,
    ): TvaComputedTotals {
        val candidates = mutableListOf<TvaLineCandidate>()

        // Ventes encaissées (TVA collectée proportionnelle aux paiements reçus)
        invoices.filter { !it.invoice.cancelled && !it.invoice.vatExempt && it.invoice.totalTtc > 0.0 }.forEach { invFull ->
            val inv = invFull.invoice
            val byRate = mutableMapOf<Double, Pair<Double, Double>>()
            invFull.lines.filter { !it.isText && it.vatRate > 0.0 }.forEach { l ->
                val ht = l.lineTotalHt
                val vat = ht * l.vatRate / 100.0
                val cur = byRate[l.vatRate] ?: (0.0 to 0.0)
                byRate[l.vatRate] = (cur.first + ht) to (cur.second + vat)
            }
            invFull.activePayments.filter { it.dateMillis <= periodEndMillis }.forEach { p ->
                val share = (p.amount / inv.totalTtc).coerceIn(0.0, 1.0)
                byRate.forEach { (rate, pair) ->
                    candidates.add(
                        TvaLineCandidate(
                            key = "S:${inv.id}:${p.id}:$rate",
                            kind = "S",
                            dateMillis = p.dateMillis,
                            docRef = inv.number,
                            description = "Règlement ${inv.number} (${p.mode})",
                            tiers = inv.clientName,
                            rate = rate,
                            baseHt = round2(pair.first * share),
                            vatAmount = round2(pair.second * share),
                        ),
                    )
                }
            }
        }

        // Achats rapprochés en banque (TVA déductible)
        purchases.filter { !it.cancelled && it.reconciled && it.vatAmount > 0.004 }.forEach { p ->
            val effDate = p.reconciledDateMillis ?: p.dateMillis
            if (effDate <= periodEndMillis) {
                candidates.add(
                    TvaLineCandidate(
                        key = "P:${p.id}",
                        kind = "P",
                        dateMillis = effDate,
                        docRef = p.refPiece.ifBlank { "ACH-${p.id}" },
                        description = p.label.ifBlank { "Achat ${p.accountCode}" },
                        tiers = p.supplier,
                        rate = p.vatRate,
                        baseHt = round2(p.amountHt),
                        vatAmount = round2(p.vatAmount),
                    ),
                )
            }
        }

        val byRateMap = mutableMapOf<Double, Pair<Double, Double>>()
        candidates.filter { it.kind == "S" }.forEach { c ->
            val cur = byRateMap[c.rate] ?: (0.0 to 0.0)
            byRateMap[c.rate] = round2(cur.first + c.baseHt) to round2(cur.second + c.vatAmount)
        }
        val totalBaseHt = round2(candidates.filter { it.kind == "S" }.sumOf { it.baseHt })
        val totalCol = round2(candidates.filter { it.kind == "S" }.sumOf { it.vatAmount })
        val totalDedP = round2(candidates.filter { it.kind == "P" }.sumOf { it.vatAmount })
        val totalDed = round2(totalDedP + otherDeductible + prevCredit)
        val diff = round2(totalCol - totalDed)
        val due = diff.coerceAtLeast(0.0)
        val credit = (-diff).coerceAtLeast(0.0)
        val carry = round2((credit - refundRequested.coerceAtLeast(0.0)).coerceAtLeast(0.0))

        return TvaComputedTotals(
            byRate = byRateMap,
            totalBaseHt = totalBaseHt,
            totalCollectedVat = totalCol,
            totalDeductiblePurchases = totalDedP,
            totalDeductible = totalDed,
            netDue = due,
            credit = credit,
            carryForward = carry,
            candidates = candidates.sortedByDescending { it.dateMillis },
        )
    }

    /** Propositions automatiques de rapprochement bancaire (montant + n° facture + nom tiers) */
    fun computeBankMatchProposals(
        bankLines: List<BankLineEntity>,
        invoices: List<InvoiceFull>,
        purchases: List<PurchaseEntity>,
    ): List<MatchProposal> {
        val openBank = bankLines.filter { !it.reconciled && it.pendingEntryId == null }
        val openInvoices = invoices.filter { !it.invoice.cancelled && it.invoice.remainingDue > 0.005 }
        val openPurchases = purchases.filter { !it.cancelled && !it.reconciled }

        val candidates = mutableListOf<MatchProposal>()
        openBank.forEach { line ->
            val labUpper = line.label.uppercase()
            val labDigits = line.label.filter { it.isDigit() }
            if (line.amount > 0.0) {
                openInvoices.forEach { invFull ->
                    val inv = invFull.invoice
                    if (abs(inv.remainingDue - line.amount) < 0.02) {
                        val invDigits = inv.number.filter { it.isDigit() }
                        val citesNum = (invDigits.length >= 4 && labDigits.contains(invDigits)) ||
                            labUpper.contains(inv.number.uppercase())
                        val citesName = inv.clientName.split(" ", "-").any { w -> w.length >= 4 && labUpper.contains(w.uppercase()) }
                        val days = abs((line.dateMillis - inv.dateMillis) / 86_400_000L)
                        val score = (if (citesNum) 100 else 0) + (if (citesName) 40 else 0) - days.toInt().coerceAtMost(30)
                        val reason = when {
                            citesNum -> "N° facture cité"
                            citesName -> "Nom client reconnu"
                            else -> "Montant identique"
                        }
                        candidates.add(
                            MatchProposal(
                                bankLine = line,
                                kind = "INVOICE",
                                targetId = inv.id,
                                targetRef = inv.number,
                                targetLabel = "${inv.clientName} • ${inv.number}",
                                targetAmount = inv.remainingDue,
                                reason = reason,
                                score = score,
                            ),
                        )
                    }
                }
            } else if (line.amount < 0.0) {
                val absAmt = abs(line.amount)
                openPurchases.forEach { p ->
                    if (abs(p.totalTtc - absAmt) < 0.02) {
                        val citesName = p.supplier.split(" ", "-").any { w -> w.length >= 4 && labUpper.contains(w.uppercase()) }
                        val days = abs((line.dateMillis - p.dateMillis) / 86_400_000L)
                        val score = (if (citesName) 50 else 0) - days.toInt().coerceAtMost(30)
                        candidates.add(
                            MatchProposal(
                                bankLine = line,
                                kind = "PURCHASE",
                                targetId = p.id,
                                targetRef = p.refPiece.ifBlank { "ACH-${p.id}" },
                                targetLabel = "${p.supplier} • ${p.label.ifBlank { p.accountCode }}",
                                targetAmount = -p.totalTtc,
                                reason = if (citesName) "Fournisseur reconnu" else "Montant identique",
                                score = score,
                            ),
                        )
                    }
                }
            }
        }

        // Greedy 1-to-1 best match assignment
        val usedLines = mutableSetOf<Long>()
        val usedTargets = mutableSetOf<String>()
        return candidates.sortedByDescending { it.score }.filter { prop ->
            val tKey = "${prop.kind}:${prop.targetId}"
            if (prop.bankLine.id in usedLines || tKey in usedTargets) false
            else {
                usedLines.add(prop.bankLine.id)
                usedTargets.add(tKey)
                true
            }
        }
    }
}
