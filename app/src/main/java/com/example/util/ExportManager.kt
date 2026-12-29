package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.accounting.AccountSummaryRow
import com.example.data.accounting.round2
import com.example.data.accounting.yearOf
import com.example.data.local.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer

data class ParsedBankCsv(
    val lines: List<Triple<Long, String, Double>>,
    val detectedDelimiter: Char,
    val headerRowIndex: Int,
    val openingBalance: Double? = null,
    val closingBalance: Double? = null
)

object ExportManager {

    private val PDF_NAVY = Color.rgb(44, 58, 122)       // #2C3A7A
    private val PDF_GREY_HEAD = Color.rgb(212, 212, 212) // #D4D4D4
    private val PDF_BORDER = Color.rgb(185, 195, 230)    // #B9C3E6
    private val PDF_DARK = Color.rgb(17, 24, 39)
    private val PDF_MUTED = Color.rgb(100, 116, 139)
    private val PDF_LIGHT_BG = Color.rgb(241, 241, 241)

    // region A4 PDF Generation (Je Pilote / paperDoc layout)
    fun generateInvoicePdf(
        context: Context,
        profile: CompanyProfileEntity,
        invoiceFull: InvoiceFull
    ): File {
        val inv = invoiceFull.invoice
        val docLines = invoiceFull.sortedLines.map {
            PdfLine(
                isText = it.isText,
                description = it.description,
                qty = it.quantity,
                unit = it.unit,
                unitPriceHt = it.unitPriceHt,
                discountPct = it.discountPct,
                vatRate = it.vatRate
            )
        }
        val title = if (inv.cancelled) "FACTURE ANNULÉE N°" else "FACTURE N°"
        val fileName = listOf("Facture", Formatters.sanitizeFileName(inv.number), Formatters.sanitizeFileName(inv.clientName))
            .filter { it.isNotBlank() }.joinToString("_") + ".pdf"
        return renderPaperDocPdf(
            context = context,
            fileName = fileName,
            profile = profile,
            navyHeader = true,
            isBl = false,
            title = title,
            number = inv.number,
            dateText = Formatters.formatDate(inv.dateMillis),
            clientName = inv.clientName,
            clientAddress = inv.clientAddress,
            clientSiren = inv.clientSiren,
            clientVat = inv.clientVat,
            operationNature = inv.operationNature,
            linkedText = if (inv.linkedDevisNumber.isNotBlank()) "Facture liée au Devis n° ${inv.linkedDevisNumber}" else "",
            objet = inv.title,
            lines = docLines,
            vatExempt = inv.vatExempt,
            dateLabel = "Date d'échéance",
            dateValue = Formatters.formatDate(inv.dueDateMillis),
            payMode = "Virement",
            showBank = true,
            totalDue = if (inv.cancelled) 0.0 else inv.remainingDue,
            notes = inv.notes,
            showSignature = false,
            legalText = profile.invoiceFooter
        )
    }

    fun generateSalesDocPdf(
        context: Context,
        profile: CompanyProfileEntity,
        docWithLines: SalesDocWithLines
    ): File {
        val d = docWithLines.doc
        val type = d.docTypeEnum
        val isInvoice = type == SalesDocType.FACTURE_BROUILLON
        val isBl = type == SalesDocType.BL
        val title = when (type) {
            SalesDocType.DEVIS -> "DEVIS"
            SalesDocType.COMMANDE -> "BON DE COMMANDE"
            SalesDocType.BL -> "BON DE LIVRAISON"
            SalesDocType.FACTURE_BROUILLON -> "FACTURE (BROUILLON)"
        }
        val dateLabel = when (type) {
            SalesDocType.DEVIS -> "Date de validité"
            SalesDocType.COMMANDE -> "Livraison souhaitée"
            SalesDocType.BL -> "Livré le"
            SalesDocType.FACTURE_BROUILLON -> "Date d'échéance"
        }
        val fileName = listOf(
            type.name.lowercase(),
            Formatters.sanitizeFileName(d.number.ifBlank { "brouillon" }),
            Formatters.sanitizeFileName(d.clientName)
        ).filter { it.isNotBlank() }.joinToString("_") + ".pdf"

        return renderPaperDocPdf(
            context = context,
            fileName = fileName,
            profile = profile,
            navyHeader = isInvoice || isBl,
            isBl = isBl,
            title = title,
            number = d.number,
            dateText = Formatters.formatDate(d.dateMillis),
            clientName = d.clientName,
            clientAddress = d.clientAddress,
            clientSiren = d.clientSiren,
            clientVat = d.clientVat,
            operationNature = d.operationNature,
            linkedText = "",
            objet = d.title,
            lines = docWithLines.sortedLines.map {
                PdfLine(
                    isText = it.isText,
                    description = it.description,
                    qty = it.quantity,
                    unit = it.unit,
                    unitPriceHt = it.unitPriceHt,
                    discountPct = it.discountPct,
                    vatRate = it.vatRate
                )
            },
            vatExempt = profile.vatExempt,
            dateLabel = dateLabel,
            dateValue = d.secondaryDateMillis?.takeIf { it > 0L }?.let { Formatters.formatDate(it) }.orEmpty(),
            payMode = if (isBl) "" else "Virement",
            showBank = !isBl,
            totalDue = if (isInvoice) d.totalTtc else null,
            notes = d.notes,
            showSignature = type == SalesDocType.DEVIS || isBl,
            legalText = if (isInvoice) profile.invoiceFooter else ""
        )
    }

    private data class PdfLine(
        val isText: Boolean,
        val description: String,
        val qty: Double,
        val unit: String,
        val unitPriceHt: Double,
        val discountPct: Double,
        val vatRate: Double
    ) {
        val lineHt: Double
            get() = if (isText) 0.0 else round2(qty * unitPriceHt * (1.0 - discountPct.coerceIn(0.0, 100.0) / 100.0))
    }

    private fun renderPaperDocPdf(
        context: Context,
        fileName: String,
        profile: CompanyProfileEntity,
        navyHeader: Boolean,
        isBl: Boolean,
        title: String,
        number: String,
        dateText: String,
        clientName: String,
        clientAddress: String,
        clientSiren: String,
        clientVat: String,
        operationNature: String,
        linkedText: String,
        objet: String,
        lines: List<PdfLine>,
        vatExempt: Boolean,
        dateLabel: String,
        dateValue: String,
        payMode: String,
        showBank: Boolean,
        totalDue: Double?,
        notes: String,
        showSignature: Boolean,
        legalText: String
    ): File {
        val pageW = 595
        val pageH = 842
        val m = 34f
        val contentW = pageW - m * 2

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val bold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PDF_DARK; textSize = 10f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val regular = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PDF_DARK; textSize = 9.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PDF_MUTED; textSize = 7.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (navyHeader) Color.WHITE else PDF_DARK
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PDF_BORDER; style = Paint.Style.STROKE; strokeWidth = 0.8f
        }
        val darkBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 120, 120); style = Paint.Style.STROKE; strokeWidth = 0.8f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        var y = m + 8f
        // Top row: Company name left, doc title right
        c.drawText(profile.companyName, m, y + 4f, bold.apply { textSize = 11f })
        val rightTitle = "$title $number".trim()
        val rtW = bold.measureText(rightTitle)
        c.drawText(rightTitle, pageW - m - rtW, y + 4f, bold)
        bold.textSize = 10f
        regular.textSize = 9f
        val dateStr = "Date : $dateText"
        c.drawText(dateStr, pageW - m - regular.measureText(dateStr), y + 18f, regular)

        // Company info block
        y += 24f
        c.drawText("Siret : ${profile.siret}", m, y, bold.apply { textSize = 8.5f })
        y += 12f
        val addrLines = (profile.address + "\n" + profile.postalCity).lines().filter { it.isNotBlank() }
        addrLines.forEach {
            c.drawText(it, m, y, regular.apply { textSize = 8.5f })
            y += 11f
        }
        if (profile.phone.isNotBlank()) {
            c.drawText("Portable : ${profile.phone}", m, y, regular)
            y += 11f
        }
        if (profile.email.isNotBlank()) {
            c.drawText(profile.email, m, y, regular)
            y += 11f
        }

        // Client box right
        val boxW = contentW * 0.46f
        val boxX = pageW - m - boxW
        val boxTop = m + 36f
        val clientTextLines = buildList {
            add(clientName)
            clientAddress.lines().filter { it.isNotBlank() }.forEach { add(it) }
            if (clientSiren.isNotBlank()) add("SIREN : ${formatSiren(clientSiren)}")
            if (clientVat.isNotBlank()) add("N° TVA intracom. : $clientVat")
        }
        val boxH = (16f + clientTextLines.size * 11.5f).coerceAtLeast(68f)
        fillPaint.color = Color.WHITE
        c.drawRect(boxX, boxTop, boxX + boxW, boxTop + boxH, fillPaint)
        c.drawRect(boxX, boxTop, boxX + boxW, boxTop + boxH, darkBoxPaint)
        var cy = boxTop + 14f
        clientTextLines.forEachIndexed { idx, line ->
            val p = if (idx == 0) bold.apply { textSize = 9f } else regular.apply { textSize = 8.5f }
            c.drawText(line.take(46), boxX + 8f, cy, p)
            cy += 11.5f
        }

        y = maxOf(y, boxTop + boxH) + 18f
        if (linkedText.isNotBlank()) {
            c.drawText(linkedText, m, y, regular.apply { textSize = 8.5f })
            y += 13f
        }
        if (objet.isNotBlank()) {
            c.drawText("Objet : $objet", m, y, bold.apply { textSize = 9f })
            y += 13f
        }
        if (!isBl && operationNature.isNotBlank()) {
            c.drawText("Nature de l'opération : $operationNature", m, y, regular.apply { textSize = 8.2f })
            y += 12f
        }

        y += 6f
        // Table columns
        val hasDisc = !isBl && lines.any { !it.isText && it.discountPct > 0.0 }
        val colQty = if (isBl) 50f else 42f
        val colPu = if (isBl) 60f else 66f
        val colDisc = if (hasDisc) 44f else 0f
        val colHt = if (isBl) 0f else 68f
        val colVat = if (isBl) 0f else 48f
        val colDesc = contentW - colQty - colPu - colDisc - colHt - colVat

        // Header bar
        val headH = 22f
        fillPaint.color = if (navyHeader) PDF_NAVY else PDF_GREY_HEAD
        c.drawRect(m, y, m + contentW, y + headH, fillPaint)
        c.drawRect(m, y, m + contentW, y + headH, borderPaint)
        var hx = m + 6f
        c.drawText("Désignation", hx, y + 14.5f, headText)
        hx = m + colDesc
        fun drawRightHead(text: String, width: Float) {
            val w = headText.measureText(text)
            c.drawText(text, hx + width - w - 5f, y + 14.5f, headText)
            hx += width
        }
        drawRightHead("Qté", colQty)
        if (isBl) {
            drawRightHead("Unité", colPu)
        } else {
            drawRightHead("PU HT", colPu)
            if (hasDisc) drawRightHead("Rem.", colDisc)
            drawRightHead("Mont. HT", colHt)
            drawRightHead("TVA", colVat)
        }
        y += headH

        val vatGroups = sortedMapOf<Double, Pair<Double, Double>>() // rate -> (ht, vat)
        if (!vatExempt) {
            lines.filter { !it.isText }.forEach { l ->
                val prev = vatGroups[l.vatRate] ?: (0.0 to 0.0)
                vatGroups[l.vatRate] = (prev.first + l.lineHt) to (prev.second + l.lineHt * l.vatRate / 100.0)
            }
        }
        val ratesOrder = vatGroups.keys.sortedDescending()

        val tableTop = y
        val maxBodyY = pageH - 210f
        regular.textSize = 8.4f
        lines.forEach { l ->
            if (y > maxBodyY) return@forEach
            val descW = if (l.isText) (contentW - 12f).toInt() else (colDesc - 10f).toInt()
            val cleanDesc = l.description.replace("**", "")
            val sl = StaticLayout.Builder.obtain(cleanDesc, 0, cleanDesc.length, regular, descW.coerceAtLeast(40))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1.5f, 1.0f)
                .build()
            val rowH = (sl.height + 12f).coerceAtLeast(22f)
            if (y + rowH > maxBodyY) return@forEach

            c.save()
            c.translate(m + 6f, y + 6f)
            sl.draw(c)
            c.restore()

            if (!l.isText) {
                var rx = m + colDesc
                fun drawRight(text: String, width: Float) {
                    c.drawLine(rx, y, rx, y + rowH, borderPaint)
                    val tw = regular.measureText(text)
                    c.drawText(text, rx + width - tw - 5f, y + 14f, regular)
                    rx += width
                }
                drawRight(Formatters.formatQty(l.qty), colQty)
                if (isBl) {
                    drawRight(l.unit, colPu)
                } else {
                    drawRight(Formatters.formatEuro(l.unitPriceHt), colPu)
                    if (hasDisc) drawRight(if (l.discountPct > 0) "${Formatters.formatVatRate(l.discountPct)}%" else "", colDisc)
                    drawRight(Formatters.formatEuro(l.lineHt), colHt)
                    val idx = ratesOrder.indexOf(l.vatRate) + 1
                    val vatLbl = if (vatExempt) "Exo." else "${Formatters.formatVatRate(l.vatRate)}%" + if (idx > 0) " ($idx)" else ""
                    drawRight(vatLbl, colVat)
                }
            }
            y += rowH
            c.drawLine(m, y, m + contentW, y, borderPaint)
        }
        c.drawLine(m, tableTop, m, y, borderPaint)
        c.drawLine(m + contentW, tableTop, m + contentW, y, borderPaint)

        y += 18f
        val totalHt = round2(lines.sumOf { it.lineHt })
        val totalVat = if (vatExempt) 0.0 else round2(lines.sumOf { it.lineHt * it.vatRate / 100.0 })
        val totalTtc = round2(totalHt + totalVat)

        if (!isBl) {
            // VAT summary left
            if (vatGroups.isNotEmpty() && !vatExempt) {
                val vtW = 240f
                val vtCols = floatArrayOf(22f, 44f, 92f, 82f)
                fillPaint.color = if (navyHeader) PDF_NAVY else PDF_GREY_HEAD
                c.drawRect(m, y, m + vtW, y + 17f, fillPaint)
                c.drawRect(m, y, m + vtW, y + 17f, darkBoxPaint)
                var vx = m
                listOf("", "%", "Montant HT", "TVA").forEachIndexed { idx, h ->
                    val tw = headText.measureText(h)
                    c.drawText(h, vx + vtCols[idx] - tw - 4f, y + 12f, headText.apply { textSize = 8f })
                    vx += vtCols[idx]
                }
                var vy = y + 17f
                ratesOrder.forEachIndexed { i, r ->
                    val pair = vatGroups[r] ?: (0.0 to 0.0)
                    c.drawRect(m, vy, m + vtW, vy + 15f, darkBoxPaint)
                    var cx = m
                    listOf("(${i + 1})", Formatters.formatVatRate(r), Formatters.formatEuro(pair.first), Formatters.formatEuro(pair.second)).forEachIndexed { idx, t ->
                        val tw = regular.measureText(t)
                        c.drawText(t, cx + vtCols[idx] - tw - 4f, vy + 11f, regular.apply { textSize = 8f })
                        cx += vtCols[idx]
                    }
                    vy += 15f
                }
                if (dateValue.isNotBlank()) {
                    c.drawText("$dateLabel : $dateValue", m, vy + 14f, regular)
                    vy += 14f
                }
                if (payMode.isNotBlank()) {
                    c.drawText("Mode de règlement : $payMode", m, vy + 13f, regular)
                }
            } else {
                if (dateValue.isNotBlank()) c.drawText("$dateLabel : $dateValue", m, y + 12f, regular)
                if (vatExempt) c.drawText("TVA non applicable, art. 293 B du CGI", m, y + 25f, small)
            }

            // Totals right
            val totW = 195f
            val totX = pageW - m - totW
            var ty = y
            fun drawTotalRow(lbl: String, amt: String, highlight: Boolean = false) {
                if (highlight) {
                    fillPaint.color = PDF_LIGHT_BG
                    c.drawRect(totX, ty, totX + totW, ty + 18f, fillPaint)
                }
                c.drawRect(totX, ty, totX + totW, ty + 18f, darkBoxPaint)
                val p = if (highlight) bold.apply { textSize = 9f } else regular.apply { textSize = 8.8f }
                c.drawText(lbl, totX + 8f, ty + 12.5f, p)
                c.drawText(amt, totX + totW - p.measureText(amt) - 8f, ty + 12.5f, p)
                ty += 18f
            }
            drawTotalRow("Total HT", Formatters.formatEuro(totalHt))
            drawTotalRow("Total TVA", Formatters.formatEuro(totalVat))
            drawTotalRow("Total TTC", Formatters.formatEuro(totalTtc), highlight = totalDue == null)
            if (totalDue != null) {
                drawTotalRow("Total dû", Formatters.formatEuro(totalDue), highlight = true)
            }
            y = maxOf(ty + 14f, y + 72f)
        } else {
            if (dateValue.isNotBlank()) {
                c.drawText("$dateLabel : $dateValue", m, y + 12f, regular)
                y += 24f
            }
        }

        // Bank box
        if (showBank && (profile.iban.isNotBlank() || profile.bankName.isNotBlank())) {
            val bw = 250f
            val bh = 54f
            c.drawRect(m, y, m + bw, y + bh, darkBoxPaint)
            c.drawText("Coordonnées bancaires :", m + 8f, y + 13f, bold.apply { textSize = 8.2f })
            c.drawText(profile.bankName, m + 8f, y + 25f, regular.apply { textSize = 8f })
            c.drawText("IBAN : ${profile.iban}", m + 8f, y + 36f, regular)
            c.drawText("BIC : ${profile.bic}", m + 8f, y + 47f, regular)
            y += bh + 12f
        }

        if (notes.isNotBlank()) {
            val sl = StaticLayout.Builder.obtain(notes, 0, notes.length, regular.apply { textSize = 8f }, contentW.toInt()).build()
            c.save(); c.translate(m, y); sl.draw(c); c.restore()
            y += sl.height + 10f
        }

        if (showSignature) {
            val sigH = 62f
            c.drawRect(m, y, m + contentW, y + sigH, darkBoxPaint)
            val sigLabel = if (isBl) "Reçu par (nom, date et signature) :" else "Signature, précédée de la date et de la mention \"bon pour accord\""
            c.drawText(sigLabel, m + 8f, y + 14f, regular.apply { textSize = 8.2f })
            y += sigH + 10f
        }

        if (legalText.isNotBlank() && y < pageH - 80f) {
            val sl = StaticLayout.Builder.obtain(legalText, 0, legalText.length, small, contentW.toInt()).build()
            c.save(); c.translate(m, y); sl.draw(c); c.restore()
        }

        // Footer
        val footerY = pageH - 42f
        c.drawLine(m, footerY, pageW - m, footerY, Paint().apply { color = PDF_DARK; strokeWidth = 0.7f })
        val f1 = "${profile.legalStatus} ${profile.companyName} ${profile.rcs}".trim()
        val f2 = "TVA intracommunautaire : ${profile.vatNumber}"
        c.drawText(f1, (pageW - small.measureText(f1)) / 2f, footerY + 12f, small)
        c.drawText(f2, (pageW - small.measureText(f2)) / 2f, footerY + 22f, small)
        c.drawText("Page 1/1", pageW - m - small.measureText("Page 1/1"), footerY + 22f, small)

        pdf.finishPage(page)
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun sharePdfFile(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Partager le PDF"))
    }
    // endregion

    // region FEC DGFiP Export (ISO-8859-15)
    fun fecFileName(profile: CompanyProfileEntity, year: Int): String {
        val siren = profile.siret.filter { it.isDigit() }.take(9).ifBlank { "000000000" }
        return "${siren}FEC${year}1231.txt"
    }

    fun buildFecBytes(
        profile: CompanyProfileEntity,
        entries: List<JournalEntryEntity>,
        customAccounts: Map<String, String>,
        year: Int
    ): Pair<ByteArray, String> {
        val yearEntries = entries
            .filter { yearOf(it.dateMillis) == year && (it.debit > 0.0 || it.credit > 0.0) }
            .sortedWith(
                compareBy<JournalEntryEntity> { if (it.journalCode == "AN") 0 else 1 }
                    .thenBy { it.entryNumber }
                    .thenBy { it.dateMillis }
                    .thenBy { it.id }
            )
        val header = listOf(
            "JournalCode", "JournalLib", "EcritureNum", "EcritureDate",
            "CompteNum", "CompteLib", "CompAuxNum", "CompAuxLib",
            "PieceRef", "PieceDate", "EcritureLib", "Debit", "Credit",
            "EcritureLet", "DateLet", "ValidDate", "Montantdevise", "Idevise"
        ).joinToString("\t")

        val rows = mutableListOf(header)
        var td = 0.0
        var tc = 0.0
        fun clean(v: String) = v.replace(Regex("[\\t\\r\\n]+"), " ").trim()

        yearEntries.forEach { e ->
            val jc = e.journalCode.ifBlank { "OD" }
            val jLib = FEC_JOURNAL_LABELS[jc] ?: "Opérations diverses"
            val d8 = Formatters.formatFecDate(e.dateMillis)
            val vd8 = Formatters.formatFecDate(if (e.validDateMillis > 0L) e.validDateMillis else e.dateMillis)
            val lib = clean(e.label.replace(Regex("^\\[(AC|BQ|OD|VE|AN)]\\s*"), ""))
            val acctLib = resolvePcgName(e.accountCode, profile.bankName, customAccounts)
            rows.add(
                listOf(
                    jc,
                    jLib,
                    e.entryNumber.toString().ifBlank { "1" },
                    d8,
                    e.accountCode,
                    acctLib,
                    "",
                    "",
                    e.pieceRef.ifBlank { "E${e.entryNumber}" },
                    d8,
                    lib,
                    Formatters.formatEuroDot(e.debit),
                    Formatters.formatEuroDot(e.credit),
                    "",
                    "",
                    vd8,
                    "",
                    ""
                ).joinToString("\t") { clean(it) }
            )
            td += e.debit
            tc += e.credit
        }
        val content = rows.joinToString("\r\n") + "\r\n"
        val bytes = encodeIso885915(content)
        val status = if (kotlin.math.abs(td - tc) < 0.01) {
            "FEC $year : ${yearEntries.size} ligne(s), équilibré (${Formatters.formatEuro(td)})"
        } else {
            "FEC $year : ${yearEntries.size} ligne(s), écart ${Formatters.formatEuro(td - tc)}"
        }
        return bytes to status
    }

    private fun encodeIso885915(str: String): ByteArray {
        val special = mapOf(
            '€' to 0xA4, 'Š' to 0xA6, 'š' to 0xA8, 'Ž' to 0xB4,
            'ž' to 0xB8, 'Œ' to 0xBC, 'œ' to 0xBD, 'Ÿ' to 0xBE,
            '’' to 0x27, '‘' to 0x27, '“' to 0x22, '”' to 0x22,
            '–' to 0x2D, '—' to 0x2D, '…' to 0x2E, '\u00A0' to 0x20, '\u202F' to 0x20
        )
        val excludedLatin1 = setOf(0xA4, 0xA6, 0xA8, 0xB4, 0xB8, 0xBC, 0xBD, 0xBE)
        val out = ByteArrayOutputStream(str.length)
        for (ch in str) {
            val sp = special[ch]
            if (sp != null) {
                out.write(sp)
            } else if (ch.code < 256 && ch.code !in excludedLatin1) {
                out.write(ch.code)
            } else {
                val base = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
                    .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                if (base.length == 1 && base[0].code < 128) out.write(base[0].code)
                else out.write('?'.code)
            }
        }
        return out.toByteArray()
    }
    // endregion

    // region CSV Exports (UTF-8 BOM)
    private fun csvEscape(v: String): String {
        val s = v.replace("\"", "\"\"")
        return if (s.contains(';') || s.contains('"') || s.contains('\n')) "\"$s\"" else s
    }

    private fun withBom(csv: String): ByteArray = "\uFEFF$csv".toByteArray(Charsets.UTF_8)

    fun buildInvoicesCsv(invoices: List<InvoiceFull>): ByteArray {
        val sb = StringBuilder("Facture;Date;Echeance;Client;Montant_HT;Montant_TVA;Montant_TTC;Regle;Restant_Du;Statut_Envoi;Annulee\r\n")
        invoices.forEach { full ->
            val i = full.invoice
            sb.append(
                listOf(
                    csvEscape(i.number),
                    Formatters.formatDate(i.dateMillis),
                    Formatters.formatDate(i.dueDateMillis),
                    csvEscape(i.clientName),
                    Formatters.formatPlainDecimal(i.subtotalHt),
                    Formatters.formatPlainDecimal(i.vatAmount),
                    Formatters.formatPlainDecimal(i.totalTtc),
                    Formatters.formatPlainDecimal(i.amountPaid),
                    Formatters.formatPlainDecimal(i.remainingDue),
                    if (i.sent) "Envoyé" else "Non envoyé",
                    if (i.cancelled) "Oui" else "Non"
                ).joinToString(";")
            ).append("\r\n")
        }
        return withBom(sb.toString())
    }

    fun buildContactsCsv(contacts: List<ContactEntity>): ByteArray {
        val sb = StringBuilder("Code;Type;Statut;Nom;Adresse;CodePostal;Ville;Pays;Telephone;Portable;Email;SIREN;SIRET;TVA;Actif\r\n")
        contacts.forEach { c ->
            sb.append(
                listOf(
                    c.code, c.typeEnum.label, c.kindEnum.label, c.name, c.street, c.zip, c.city, c.country,
                    c.phone, c.mobile, c.email, c.siren, c.siret, c.vat, if (c.active) "Oui" else "Non"
                ).joinToString(";") { csvEscape(it) }
            ).append("\r\n")
        }
        return withBom(sb.toString())
    }

    fun buildPurchasesCsv(purchases: List<PurchaseEntity>): ByteArray {
        val sb = StringBuilder("Date;Fournisseur;Compte;Libelle;Reference;Reglement;HT;TVA;TTC;Rapproche\r\n")
        purchases.forEach { p ->
            sb.append(
                listOf(
                    Formatters.formatDate(p.dateMillis),
                    csvEscape(p.supplier),
                    p.accountCode,
                    csvEscape(p.label),
                    csvEscape(p.refPiece),
                    csvEscape(p.paymentMode),
                    Formatters.formatPlainDecimal(p.amountHt),
                    Formatters.formatPlainDecimal(p.vatAmount),
                    Formatters.formatPlainDecimal(p.totalTtc),
                    if (p.reconciled) "Oui" else "Non"
                ).joinToString(";")
            ).append("\r\n")
        }
        return withBom(sb.toString())
    }

    fun buildJournalCsv(entries: List<JournalEntryEntity>, customAccounts: Map<String, String>, bankName: String): ByteArray {
        val sb = StringBuilder("Journal;Numero;Date;Piece;Compte;Intitule;Libelle;Debit;Credit\r\n")
        entries.forEach { e ->
            sb.append(
                listOf(
                    e.journalCode,
                    e.entryNumber.toString(),
                    Formatters.formatDate(e.dateMillis),
                    csvEscape(e.pieceRef),
                    e.accountCode,
                    csvEscape(resolvePcgName(e.accountCode, bankName, customAccounts)),
                    csvEscape(e.label),
                    Formatters.formatPlainDecimal(e.debit),
                    Formatters.formatPlainDecimal(e.credit)
                ).joinToString(";")
            ).append("\r\n")
        }
        return withBom(sb.toString())
    }

    fun buildBalanceCsv(rows: List<AccountSummaryRow>): ByteArray {
        val sb = StringBuilder("Compte;Intitule;Report;Debit;Credit;SoldeDebiteur;SoldeCrediteur\r\n")
        rows.forEach { r ->
            sb.append(
                listOf(
                    r.code,
                    csvEscape(r.label),
                    Formatters.formatPlainDecimal(r.report),
                    Formatters.formatPlainDecimal(r.debit),
                    Formatters.formatPlainDecimal(r.credit),
                    Formatters.formatPlainDecimal(r.soldeDebiteur),
                    Formatters.formatPlainDecimal(r.soldeCrediteur)
                ).joinToString(";")
            ).append("\r\n")
        }
        return withBom(sb.toString())
    }
    // endregion

    // region Bank CSV Parser
    fun parseBankCsv(rawText: String): ParsedBankCsv {
        val nonEmpty = rawText.lines().map { it.trimEnd('\r') }.filter { it.isNotBlank() }
        if (nonEmpty.isEmpty()) return ParsedBankCsv(emptyList(), ';', 0)

        val delimiters = listOf(';', '\t', ',')
        val delim = delimiters.maxByOrNull { d ->
            nonEmpty.take(15).sumOf { line -> line.count { it == d } }
        } ?: ';'

        fun splitRow(line: String): List<String> {
            val out = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            cur.append('"'); i++
                        } else inQuotes = !inQuotes
                    }
                    ch == delim && !inQuotes -> {
                        out.add(cur.toString().trim()); cur.clear()
                    }
                    else -> cur.append(ch)
                }
                i++
            }
            out.add(cur.toString().trim())
            return out
        }

        val rows = nonEmpty.map { splitRow(it) }
        val keywords = listOf("date", "libelle", "designation", "intitule", "description", "montant", "debit", "credit", "operation", "tiers", "valeur")
        var bestIdx = 0
        var bestScore = -100
        val searchLimit = minOf(15, rows.size)
        for (i in 0 until searchLimit) {
            var score = 0
            var hasDate = false
            var hasAmt = false
            rows[i].forEach { cell ->
                val norm = Formatters.normalizeAscii(cell)
                if (norm.isNotEmpty()) score++
                if (norm.length > 35) score -= 2
                if (keywords.any { norm.contains(it) }) score += 3
                if (norm.startsWith("date")) hasDate = true
                if (Regex("montant|debit|credit|amount").containsMatchIn(norm)) hasAmt = true
            }
            if (hasDate && hasAmt) score += 10
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }

        val headers = rows[bestIdx].map { Formatters.normalizeAscii(it) }
        val dateIdx = headers.indexOfFirst { it == "date" || it == "date d'operation" || it == "date operation" }
            .takeIf { it >= 0 } ?: headers.indexOfFirst { it.startsWith("date") && !it.contains("valeur") }
            .takeIf { it >= 0 } ?: headers.indexOfFirst { it.contains("date") }
            .takeIf { it >= 0 } ?: 0

        val labelIdx = headers.indexOfFirst { Regex("libelle|designation|intitule|label|description").containsMatchIn(it) }
            .takeIf { it >= 0 } ?: headers.indexOfFirst { Regex("operation|tiers|nature|desc").containsMatchIn(it) && !it.startsWith("date") }
            .takeIf { it >= 0 } ?: 1

        val amtIdx = headers.indexOfFirst { Regex("montant|amount").containsMatchIn(it) }
        val debIdx = headers.indexOfFirst { it.contains("debit") }
        val credIdx = headers.indexOfFirst { it.contains("credit") }

        val parsed = mutableListOf<Triple<Long, String, Double>>()
        for (i in (bestIdx + 1) until rows.size) {
            val r = rows[i]
            if (r.size <= dateIdx || r.size <= labelIdx) continue
            val d = Formatters.parseFrenchDate(r[dateIdx]) ?: continue
            val lbl = r[labelIdx].replace(Regex("\\s+"), " ").trim()
            if (lbl.isEmpty()) continue
            val amt = when {
                amtIdx in r.indices -> Formatters.parseUniversalNumber(r[amtIdx])
                debIdx in r.indices || credIdx in r.indices -> {
                    val deb = if (debIdx in r.indices) kotlin.math.abs(Formatters.parseUniversalNumber(r[debIdx])) else 0.0
                    val cred = if (credIdx in r.indices) kotlin.math.abs(Formatters.parseUniversalNumber(r[credIdx])) else 0.0
                    round2(cred - deb)
                }
                else -> 0.0
            }
            if (kotlin.math.abs(amt) < 0.005) continue
            parsed.add(Triple(d, lbl, round2(amt)))
        }
        return ParsedBankCsv(parsed, delim, bestIdx)
    }
    // endregion

    // region Full JSON Backup / Restore (compatible with ComptaEasy HTML v2 schema)
    fun buildBackupJson(snapshot: BackupSnapshot): String {
        val data = JSONObject()
        val p = snapshot.profile
        data.put(
            "company",
            JSONObject().apply {
                put("name", p.companyName)
                put("legalStatus", p.legalStatus)
                put("address", (p.address + "\n" + p.postalCity).trim())
                put("street", p.address)
                put("postalCity", p.postalCity)
                put("siret", p.siret)
                put("rcs", p.rcs)
                put("vatNumber", p.vatNumber)
                put("phone", p.phone)
                put("email", p.email)
                put("bankName", p.bankName)
                put("bankAccount", p.bankAccountCode)
                put("iban", p.iban)
                put("bic", p.bic)
                put("vatExempt", p.vatExempt)
                put("defaultVatRate", p.defaultVatRate)
                put("paymentTermsDays", p.paymentTermsDays)
                put("legalText", p.invoiceFooter)
            }
        )

        val contactsArr = JSONArray()
        snapshot.contacts.forEach { c ->
            contactsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("type", if (c.typeEnum == ContactType.FOURNISSEUR) "Fournisseur" else "Client")
                    put("kind", if (c.kindEnum == ContactKind.PARTICULIER) "Particulier" else "Société")
                    put("code", c.code)
                    put("name", c.name)
                    put("lastName", c.lastName)
                    put("firstName", c.firstName)
                    put("street", c.street)
                    put("street2", c.street2)
                    put("zip", c.zip)
                    put("city", c.city)
                    put("country", c.country)
                    put("shipOn", c.shipOn)
                    put("shipAddress", c.shipAddress)
                    put("phone", c.phone)
                    put("mobile", c.mobile)
                    put("fax", c.fax)
                    put("email", c.email)
                    put("website", c.website)
                    put("siren", c.siren)
                    put("siret", c.siret)
                    put("vat", c.vat)
                    put("active", c.active)
                    put("accountCode", c.accountCode)
                    put("paymentDelay", c.paymentDelay)
                    put("paymentMode", c.paymentMode)
                    put("contactPerson", c.contactPerson)
                    put("notes", c.notes)
                }
            )
        }
        data.put("contacts", contactsArr)

        val activeInvs = JSONArray()
        val cancelledInvs = JSONArray()
        snapshot.invoices.forEach { full ->
            val i = full.invoice
            val o = JSONObject().apply {
                put("id", i.id)
                put("number", i.number)
                put("title", i.title)
                put("date", Formatters.formatDate(i.dateMillis))
                put("dueDate", Formatters.formatDate(i.dueDateMillis))
                put("contactId", i.contactId)
                put("clientName", i.clientName)
                put("clientAddress", i.clientAddress)
                put("clientEmail", i.clientEmail)
                put("clientSiren", i.clientSiren)
                put("clientVat", i.clientVat)
                put("nature", i.operationNature)
                put("sent", i.sent)
                put("vatExempt", i.vatExempt)
                put("subtotalHt", i.subtotalHt)
                put("vatAmount", i.vatAmount)
                put("totalTtc", i.totalTtc)
                put("amountPaid", i.amountPaid)
                put("linkedDevis", i.linkedDevisNumber)
                put("notes", i.notes)
                put("reminders", JSONArray().apply {
                    i.reminderDates.forEach { d -> put(JSONObject().put("date", d)) }
                })
                if (i.cancelled && i.cancelledDateMillis != null) {
                    put("cancelledDate", Formatters.formatDate(i.cancelledDateMillis))
                }
                put("items", JSONArray().apply {
                    full.sortedLines.forEach { l ->
                        put(JSONObject().apply {
                            put("isText", l.isText)
                            put("description", l.description)
                            put("qty", l.quantity)
                            put("unit", l.unit)
                            put("unitPriceHT", l.unitPriceHt)
                            put("discount", l.discountPct)
                            put("vatRate", l.vatRate)
                        })
                    }
                })
                put("payments", JSONArray().apply {
                    full.activePayments.forEach { pay ->
                        put(JSONObject().apply {
                            put("id", pay.id)
                            put("date", Formatters.formatDate(pay.dateMillis))
                            put("amount", pay.amount)
                            put("mode", pay.mode)
                            put("reference", pay.reference)
                            put("bankCode", pay.bankAccountCode)
                        })
                    }
                })
            }
            if (i.cancelled) cancelledInvs.put(o) else activeInvs.put(o)
        }
        data.put("invoices", activeInvs)
        data.put("cancelledInvoices", cancelledInvs)

        val purchasesArr = JSONArray()
        val cancelledPurchasesArr = JSONArray()
        snapshot.purchases.forEach { pur ->
            val o = JSONObject().apply {
                put("id", pur.id)
                put("date", Formatters.formatDate(pur.dateMillis))
                put("supplier", pur.supplier)
                put("account", pur.accountCode)
                put("label", pur.label)
                put("ref", pur.refPiece)
                put("paymentMode", pur.paymentMode)
                put("amountHT", pur.amountHt)
                put("vatRate", pur.vatRate)
                put("vatAmount", pur.vatAmount)
                put("totalTTC", pur.totalTtc)
                put("reconciled", pur.reconciled)
                if (pur.reconciledDateMillis != null) put("reconciledDate", Formatters.formatDate(pur.reconciledDateMillis))
                put("auto", pur.fromBankAuto)
            }
            if (pur.cancelled) cancelledPurchasesArr.put(o) else purchasesArr.put(o)
        }
        data.put("purchases", purchasesArr)
        data.put("cancelledPurchases", cancelledPurchasesArr)

        val journalArr = JSONArray()
        snapshot.journal.forEach { j ->
            journalArr.put(
                JSONObject().apply {
                    put("ecr", j.entryNumber)
                    put("jc", j.journalCode)
                    put("date", Formatters.formatDate(j.dateMillis))
                    put("piece", j.pieceRef)
                    put("account", j.accountCode)
                    put("label", j.label)
                    put("debit", j.debit)
                    put("credit", j.credit)
                    put("vdate", Formatters.formatDate(j.validDateMillis))
                    if (j.generatedKey.isNotBlank()) put("gen", j.generatedKey)
                }
            )
        }
        data.put("journal", journalArr)

        val salesObj = JSONObject()
        salesObj.put("articles", JSONArray().apply {
            snapshot.articles.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("code", a.code); put("label", a.label)
                    put("desc", a.description); put("unit", a.unit); put("priceHT", a.priceHt)
                    put("vatRate", a.vatRate); put("account", a.accountCode); put("active", a.active)
                })
            }
        })
        salesObj.put("docs", JSONArray().apply {
            snapshot.salesDocs.forEach { dwl ->
                val d = dwl.doc
                put(JSONObject().apply {
                    put("id", d.id)
                    put("type", when (d.docTypeEnum) {
                        SalesDocType.DEVIS -> "devis"
                        SalesDocType.COMMANDE -> "commande"
                        SalesDocType.BL -> "bl"
                        SalesDocType.FACTURE_BROUILLON -> "facture"
                    })
                    put("number", d.number)
                    put("date", Formatters.formatDate(d.dateMillis))
                    put("date2", d.secondaryDateMillis?.takeIf { it > 0L }?.let { Formatters.formatDate(it) }.orEmpty())
                    put("contactId", d.contactId)
                    put("clientName", d.clientName)
                    put("clientAddress", d.clientAddress)
                    put("clientSiren", d.clientSiren)
                    put("clientVat", d.clientVat)
                    put("nature", d.operationNature)
                    put("title", d.title)
                    put("status", d.status)
                    put("notes", d.notes)
                    put("invoiceNumber", d.linkedInvoiceNumber)
                    put("items", JSONArray().apply {
                        dwl.sortedLines.forEach { l ->
                            put(JSONObject().apply {
                                put("isText", l.isText); put("description", l.description)
                                put("qty", l.quantity); put("unit", l.unit); put("unitPriceHT", l.unitPriceHt)
                                put("discount", l.discountPct); put("vatRate", l.vatRate)
                            })
                        }
                    })
                })
            }
        })
        salesObj.put("recurring", JSONArray().apply {
            snapshot.recurring.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("contactId", r.contactId); put("clientName", r.clientName)
                    put("title", r.title); put("frequency", r.frequency.lowercase())
                    put("nextDate", Formatters.formatDate(r.nextDateMillis))
                    put("endDate", r.endDateMillis?.let { Formatters.formatDate(it) }.orEmpty())
                    put("lastGenerated", r.lastGeneratedMillis?.let { Formatters.formatDate(it) }.orEmpty())
                    put("sourceNumber", r.sourceNumber); put("active", r.active)
                    put("cancelled", r.cancelled); put("linesJson", r.linesJson); put("totalTtc", r.totalTtc)
                })
            }
        })
        data.put("sales", salesObj)

        val stmtArr = JSONArray()
        snapshot.bankStatements.forEach { s ->
            stmtArr.put(JSONObject().apply {
                put("id", s.id); put("file", s.fileName); put("desc", s.description)
                put("dateFin", Formatters.formatDate(s.endDateMillis))
                put("soldeDebut", s.openingBalance); put("soldeFin", s.closingBalance); put("iban", s.iban)
            })
        }
        data.put("bankStatements", stmtArr)
        data.put("qontoExtractedLines", JSONArray().apply {
            snapshot.bankLines.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("stmt", l.statementId)
                    put("date", Formatters.formatDate(l.dateMillis))
                    put("label", l.label); put("amount", l.amount)
                    put("reconciled", l.reconciled); put("matchedRef", l.matchedRef)
                })
            }
        })

        data.put("tva", JSONObject().apply {
            put("sessions", JSONArray().apply {
                snapshot.tvaSessions.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id); put("periodEnd", Formatters.formatDate(s.periodEndMillis))
                        put("status", s.status); put("paid", s.paid)
                        put("collectedBase", s.collectedBase); put("collectedVat", s.collectedVat)
                        put("deductiblePurchasesVat", s.deductiblePurchasesVat)
                        put("autre", s.otherDeductibleVat); put("report", s.prevCreditReport)
                        put("refund", s.refundRequested); put("netDue", s.netDue)
                        put("creditCarryForward", s.creditCarryForward)
                        put("validatedOn", s.validatedOnMillis?.let { Formatters.formatDate(it) }.orEmpty())
                        put("linesJson", s.linesSnapshotJson)
                    })
                }
            })
        })

        val closedObj = JSONObject()
        snapshot.closedYears.forEach { cy -> closedObj.put(cy.year.toString(), true) }
        val customObj = JSONObject()
        snapshot.customAccounts.forEach { ca -> customObj.put(ca.code, ca.label) }
        data.put("etats", JSONObject().apply {
            put("closed", closedObj)
            put("custom", customObj)
        })

        val root = JSONObject().apply {
            put("format", "comptaeasy-backup")
            put("version", 2)
            put("exportedAt", Formatters.formatDateTime(System.currentTimeMillis()))
            put("data", data)
        }
        return root.toString(2)
    }

    fun parseBackupJson(raw: String): Result<BackupSnapshot> {
        return try {
            val root = JSONObject(raw)
            val data = if (root.optString("format") == "comptaeasy-backup" && root.has("data")) {
                root.getJSONObject("data")
            } else {
                return Result.failure(IllegalArgumentException("Ce fichier n'est pas une sauvegarde ComptaEasy valide."))
            }

            val comp = data.optJSONObject("company")
            val rawAddr = comp?.optString("address", "") ?: ""
            val addrLines = rawAddr.lines()
            val profile = CompanyProfileEntity(
                id = 1,
                companyName = comp?.optString("name", "JACQUET NETTOYAGE - HALY JACQUET").orEmpty().ifBlank { "JACQUET NETTOYAGE - HALY JACQUET" },
                legalStatus = comp?.optString("legalStatus", "Entreprise individuelle").orEmpty().ifBlank { "Entreprise individuelle" },
                siret = comp?.optString("siret", "41936722200041").orEmpty(),
                rcs = comp?.optString("rcs", "RCS TOULOUSE 419 367 222").orEmpty(),
                vatNumber = comp?.optString("vatNumber", "FR38419367222").orEmpty(),
                address = comp?.optString("street").takeIf { !it.isNullOrBlank() } ?: addrLines.dropLast(1).joinToString("\n").ifBlank { rawAddr },
                postalCity = comp?.optString("postalCity").takeIf { !it.isNullOrBlank() } ?: addrLines.lastOrNull().orEmpty(),
                phone = comp?.optString("phone", "").orEmpty(),
                email = comp?.optString("email", "").orEmpty(),
                bankName = comp?.optString("bankName", "QONTO").orEmpty(),
                bankAccountCode = comp?.optString("bankAccount", "512100").orEmpty().ifBlank { "512100" },
                iban = comp?.optString("iban", "").orEmpty(),
                bic = comp?.optString("bic", "").orEmpty(),
                vatExempt = comp?.optBoolean("vatExempt", false) ?: false,
                defaultVatRate = comp?.optDouble("defaultVatRate", 20.0) ?: 20.0,
                paymentTermsDays = comp?.optInt("paymentTermsDays", 30) ?: 30,
                invoiceFooter = comp?.optString("legalText", CompanyProfileEntity().invoiceFooter).orEmpty()
            )

            val contacts = mutableListOf<ContactEntity>()
            data.optJSONArray("contacts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val type = if (o.optString("type").equals("Fournisseur", true)) ContactType.FOURNISSEUR.name else ContactType.CLIENT.name
                    val kind = if (o.optString("kind").equals("Particulier", true)) ContactKind.PARTICULIER.name else ContactKind.SOCIETE.name
                    contacts.add(
                        ContactEntity(
                            id = o.optLong("id", (i + 1).toLong()),
                            type = type,
                            kind = kind,
                            code = o.optString("code", ""),
                            name = o.optString("name", ""),
                            lastName = o.optString("lastName", ""),
                            firstName = o.optString("firstName", ""),
                            street = o.optString("street", ""),
                            street2 = o.optString("street2", ""),
                            zip = o.optString("zip", ""),
                            city = o.optString("city", ""),
                            country = o.optString("country", "France"),
                            shipOn = o.optBoolean("shipOn", false),
                            shipAddress = o.optString("shipAddress", ""),
                            phone = o.optString("phone", ""),
                            mobile = o.optString("mobile", ""),
                            fax = o.optString("fax", ""),
                            email = o.optString("email", ""),
                            website = o.optString("website", ""),
                            siren = o.optString("siren", ""),
                            siret = o.optString("siret", ""),
                            vat = o.optString("vat", ""),
                            active = o.optBoolean("active", true),
                            accountCode = o.optString("accountCode", if (type == ContactType.FOURNISSEUR.name) "401000" else "411000"),
                            paymentDelay = o.optInt("paymentDelay", 30),
                            paymentMode = o.optString("paymentMode", "Virement"),
                            contactPerson = o.optString("contactPerson", ""),
                            notes = o.optString("notes", "")
                        )
                    )
                }
            }
            val contactMap = contacts.associateBy { it.id }

            fun parseInvoicesArray(arr: JSONArray?, isCancelled: Boolean): List<InvoiceFull> {
                if (arr == null) return emptyList()
                val out = mutableListOf<InvoiceFull>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val dateMs = Formatters.parseFrenchDate(o.optString("date")) ?: Formatters.startOfTodayMillis()
                    val dueMs = Formatters.parseFrenchDate(o.optString("dueDate")) ?: dateMs
                    val cid = o.optLong("contactId", 0L)
                    val c = contactMap[cid]
                    val lines = mutableListOf<InvoiceLineEntity>()
                    o.optJSONArray("items")?.let { lArr ->
                        for (j in 0 until lArr.length()) {
                            val lo = lArr.getJSONObject(j)
                            lines.add(
                                InvoiceLineEntity(
                                    sortOrder = j,
                                    isText = lo.optBoolean("isText", false),
                                    description = lo.optString("description", lo.optString("desc", "")),
                                    quantity = lo.optDouble("qty", 1.0),
                                    unit = lo.optString("unit", "forfait"),
                                    unitPriceHt = lo.optDouble("unitPriceHT", 0.0),
                                    discountPct = lo.optDouble("discount", 0.0),
                                    vatRate = lo.optDouble("vatRate", 20.0)
                                )
                            )
                        }
                    }
                    val vatExempt = o.optBoolean("vatExempt", profile.vatExempt)
                    val calcHt = round2(lines.sumOf { it.lineTotalHt })
                    val calcVat = if (vatExempt) 0.0 else round2(lines.sumOf { it.lineTotalHt * it.vatRate / 100.0 })
                    val payments = mutableListOf<InvoicePaymentEntity>()
                    o.optJSONArray("payments")?.let { pArr ->
                        for (j in 0 until pArr.length()) {
                            val po = pArr.getJSONObject(j)
                            payments.add(
                                InvoicePaymentEntity(
                                    invoiceId = 0L,
                                    dateMillis = Formatters.parseFrenchDate(po.optString("date")) ?: dateMs,
                                    amount = po.optDouble("amount", 0.0),
                                    mode = po.optString("mode", "Virement"),
                                    reference = po.optString("reference", ""),
                                    bankAccountCode = po.optString("bankCode", profile.bankAccountCode)
                                )
                            )
                        }
                    }
                    val remDates = mutableListOf<String>()
                    o.optJSONArray("reminders")?.let { rArr ->
                        for (j in 0 until rArr.length()) {
                            val d = rArr.optJSONObject(j)?.optString("date").orEmpty()
                            if (d.isNotBlank()) remDates.add(d)
                        }
                    }
                    val inv = InvoiceEntity(
                        id = o.optLong("id", 0L),
                        number = o.optString("number", ""),
                        title = o.optString("title", ""),
                        dateMillis = dateMs,
                        dueDateMillis = dueMs,
                        contactId = cid,
                        clientName = o.optString("clientName").ifBlank { c?.name ?: "Client" },
                        clientAddress = o.optString("clientAddress").ifBlank { c?.fullAddress.orEmpty() },
                        clientEmail = o.optString("clientEmail").ifBlank { c?.email.orEmpty() },
                        clientSiren = o.optString("clientSiren").ifBlank { c?.siren.orEmpty() },
                        clientVat = o.optString("clientVat").ifBlank { c?.vat.orEmpty() },
                        operationNature = o.optString("nature", OPERATION_NATURES.first()),
                        sent = o.optBoolean("sent", false),
                        vatExempt = vatExempt,
                        subtotalHt = o.optDouble("subtotalHt", calcHt).let { if (it > 0) it else calcHt },
                        vatAmount = o.optDouble("vatAmount", calcVat),
                        totalTtc = o.optDouble("totalTtc", round2(calcHt + calcVat)).let { if (it > 0) it else round2(calcHt + calcVat) },
                        amountPaid = o.optDouble("amountPaid", payments.sumOf { it.amount }),
                        cancelled = isCancelled,
                        cancelledDateMillis = if (isCancelled) Formatters.parseFrenchDate(o.optString("cancelledDate")) else null,
                        linkedDevisNumber = o.optString("linkedDevis", ""),
                        remindersLog = remDates.joinToString("|"),
                        notes = o.optString("notes", "")
                    )
                    out.add(InvoiceFull(inv, lines, payments))
                }
                return out
            }

            val invoices = parseInvoicesArray(data.optJSONArray("invoices"), false) +
                parseInvoicesArray(data.optJSONArray("cancelledInvoices"), true)

            fun parsePurchasesArray(arr: JSONArray?, isCancelled: Boolean): List<PurchaseEntity> {
                if (arr == null) return emptyList()
                val out = mutableListOf<PurchaseEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ht = o.optDouble("amountHT", 0.0)
                    val vat = o.optDouble("vatAmount", 0.0)
                    val ttc = o.optDouble("totalTTC", round2(ht + vat))
                    val rate = if (o.has("vatRate")) o.optDouble("vatRate", 20.0) else if (ht > 0) round2(vat / ht * 100.0) else 0.0
                    out.add(
                        PurchaseEntity(
                            dateMillis = Formatters.parseFrenchDate(o.optString("date")) ?: Formatters.startOfTodayMillis(),
                            supplier = o.optString("supplier", "Fournisseur"),
                            accountCode = o.optString("account", "606300"),
                            label = o.optString("label", ""),
                            refPiece = o.optString("ref", ""),
                            paymentMode = o.optString("paymentMode", "Carte bancaire"),
                            amountHt = ht,
                            vatRate = rate,
                            vatAmount = vat,
                            totalTtc = ttc,
                            reconciled = o.optBoolean("reconciled", false),
                            reconciledDateMillis = Formatters.parseFrenchDate(o.optString("reconciledDate")),
                            cancelled = isCancelled,
                            fromBankAuto = o.optBoolean("auto", false)
                        )
                    )
                }
                return out
            }

            val purchases = parsePurchasesArray(data.optJSONArray("purchases"), false) +
                parsePurchasesArray(data.optJSONArray("cancelledPurchases"), true)

            val journal = mutableListOf<JournalEntryEntity>()
            data.optJSONArray("journal")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val d = Formatters.parseFrenchDate(o.optString("date")) ?: continue
                    journal.add(
                        JournalEntryEntity(
                            entryNumber = o.optInt("ecr", 0),
                            journalCode = o.optString("jc", "OD"),
                            dateMillis = d,
                            pieceRef = o.optString("piece", ""),
                            accountCode = o.optString("account", ""),
                            label = o.optString("label", ""),
                            debit = o.optDouble("debit", 0.0),
                            credit = o.optDouble("credit", 0.0),
                            validDateMillis = Formatters.parseFrenchDate(o.optString("vdate")) ?: d,
                            generatedKey = o.optString("gen", "")
                        )
                    )
                }
            }

            val articles = mutableListOf<ArticleEntity>()
            val salesDocs = mutableListOf<SalesDocWithLines>()
            val recurring = mutableListOf<RecurringInvoiceEntity>()
            data.optJSONObject("sales")?.let { s ->
                s.optJSONArray("articles")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        articles.add(
                            ArticleEntity(
                                code = o.optString("code", ""),
                                label = o.optString("label", ""),
                                description = o.optString("desc", ""),
                                unit = o.optString("unit", "forfait"),
                                priceHt = o.optDouble("priceHT", 0.0),
                                vatRate = o.optDouble("vatRate", 20.0),
                                accountCode = o.optString("account", "706000"),
                                active = o.optBoolean("active", true)
                            )
                        )
                    }
                }
                s.optJSONArray("docs")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val t = when (o.optString("type")) {
                            "devis" -> SalesDocType.DEVIS
                            "commande" -> SalesDocType.COMMANDE
                            "bl" -> SalesDocType.BL
                            else -> SalesDocType.FACTURE_BROUILLON
                        }
                        val lines = mutableListOf<SalesDocLineEntity>()
                        o.optJSONArray("items")?.let { lArr ->
                            for (j in 0 until lArr.length()) {
                                val lo = lArr.getJSONObject(j)
                                lines.add(
                                    SalesDocLineEntity(
                                        sortOrder = j,
                                        isText = lo.optBoolean("isText", false),
                                        description = lo.optString("description", lo.optString("desc", "")),
                                        quantity = lo.optDouble("qty", 1.0),
                                        unit = lo.optString("unit", "forfait"),
                                        unitPriceHt = lo.optDouble("unitPriceHT", 0.0),
                                        discountPct = lo.optDouble("discount", 0.0),
                                        vatRate = lo.optDouble("vatRate", 20.0)
                                    )
                                )
                            }
                        }
                        val ht = round2(lines.sumOf { it.lineTotalHt })
                        val vat = round2(lines.sumOf { it.lineTotalHt * it.vatRate / 100.0 })
                        val cid = o.optLong("contactId", 0L)
                        salesDocs.add(
                            SalesDocWithLines(
                                SalesDocEntity(
                                    type = t.name,
                                    number = o.optString("number", ""),
                                    dateMillis = Formatters.parseFrenchDate(o.optString("date")) ?: Formatters.startOfTodayMillis(),
                                    secondaryDateMillis = Formatters.parseFrenchDate(o.optString("date2")) ?: 0L,
                                    contactId = cid,
                                    clientName = o.optString("clientName").ifBlank { contactMap[cid]?.name ?: "Client" },
                                    clientAddress = o.optString("clientAddress").ifBlank { contactMap[cid]?.fullAddress.orEmpty() },
                                    clientSiren = o.optString("clientSiren", ""),
                                    clientVat = o.optString("clientVat", ""),
                                    operationNature = o.optString("nature", OPERATION_NATURES.first()),
                                    title = o.optString("title", ""),
                                    status = o.optString("status", "en_cours"),
                                    notes = o.optString("notes", ""),
                                    linkedInvoiceNumber = o.optString("invoiceNumber", ""),
                                    subtotalHt = ht,
                                    vatAmount = vat,
                                    totalTtc = round2(ht + vat)
                                ),
                                lines
                            )
                        )
                    }
                }
                s.optJSONArray("recurring")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val freq = when (o.optString("frequency").lowercase()) {
                            "trimestrielle" -> RecurringFreq.TRIMESTRIELLE
                            "semestrielle" -> RecurringFreq.SEMESTRIELLE
                            "annuelle" -> RecurringFreq.ANNUELLE
                            else -> RecurringFreq.MENSUELLE
                        }
                        recurring.add(
                            RecurringInvoiceEntity(
                                contactId = o.optLong("contactId", 0L),
                                clientName = o.optString("clientName", ""),
                                title = o.optString("title", ""),
                                frequency = freq.name,
                                nextDateMillis = Formatters.parseFrenchDate(o.optString("nextDate")) ?: Formatters.startOfTodayMillis(),
                                endDateMillis = Formatters.parseFrenchDate(o.optString("endDate")),
                                lastGeneratedMillis = Formatters.parseFrenchDate(o.optString("lastGenerated")),
                                sourceNumber = o.optString("sourceNumber", ""),
                                active = o.optBoolean("active", true),
                                cancelled = o.optBoolean("cancelled", false),
                                linesJson = o.optString("linesJson", o.optJSONArray("items")?.toString() ?: "[]"),
                                totalTtc = o.optDouble("totalTtc", 0.0)
                            )
                        )
                    }
                }
            }

            val stmts = mutableListOf<BankStatementEntity>()
            data.optJSONArray("bankStatements")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    stmts.add(
                        BankStatementEntity(
                            id = o.optLong("id", (i + 1).toLong()),
                            fileName = o.optString("file", "import"),
                            description = o.optString("desc", ""),
                            endDateMillis = Formatters.parseFrenchDate(o.optString("dateFin")) ?: Formatters.startOfTodayMillis(),
                            openingBalance = o.optDouble("soldeDebut", 0.0),
                            closingBalance = o.optDouble("soldeFin", 0.0),
                            iban = o.optString("iban", "")
                        )
                    )
                }
            }
            val bankLines = mutableListOf<BankLineEntity>()
            data.optJSONArray("qontoExtractedLines")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    bankLines.add(
                        BankLineEntity(
                            statementId = o.optLong("stmt", stmts.firstOrNull()?.id ?: 0L),
                            dateMillis = Formatters.parseFrenchDate(o.optString("date")) ?: Formatters.startOfTodayMillis(),
                            label = o.optString("label", ""),
                            amount = o.optDouble("amount", 0.0),
                            reconciled = o.optBoolean("reconciled", false),
                            matchedRef = o.optString("matchedRef", "")
                        )
                    )
                }
            }

            val tvaSessions = mutableListOf<TvaSessionEntity>()
            data.optJSONObject("tva")?.optJSONArray("sessions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    tvaSessions.add(
                        TvaSessionEntity(
                            periodEndMillis = Formatters.parseFrenchDate(o.optString("periodEnd")) ?: Formatters.startOfTodayMillis(),
                            status = o.optString("status", "en_cours"),
                            paid = o.optBoolean("paid", false),
                            collectedBase = o.optDouble("collectedBase", 0.0),
                            collectedVat = o.optDouble("collectedVat", 0.0),
                            deductiblePurchasesVat = o.optDouble("deductiblePurchasesVat", 0.0),
                            otherDeductibleVat = o.optDouble("autre", 0.0),
                            prevCreditReport = o.optDouble("report", 0.0),
                            refundRequested = o.optDouble("refund", 0.0),
                            netDue = o.optDouble("netDue", 0.0),
                            creditCarryForward = o.optDouble("creditCarryForward", 0.0),
                            validatedOnMillis = Formatters.parseFrenchDate(o.optString("validatedOn")),
                            linesSnapshotJson = o.optString("linesJson", o.optJSONArray("lines")?.toString() ?: "[]")
                        )
                    )
                }
            }

            val closedYears = mutableListOf<ClosedYearEntity>()
            val customAccounts = mutableListOf<CustomAccountEntity>()
            data.optJSONObject("etats")?.let { e ->
                e.optJSONObject("closed")?.let { cl ->
                    cl.keys().forEach { k ->
                        val y = k.toIntOrNull()
                        if (y != null && cl.optBoolean(k, false)) {
                            closedYears.add(ClosedYearEntity(y, Formatters.startOfTodayMillis(), 0.0))
                        }
                    }
                }
                e.optJSONObject("custom")?.let { cu ->
                    cu.keys().forEach { k ->
                        customAccounts.add(CustomAccountEntity(k, cu.optString(k)))
                    }
                }
            }

            Result.success(
                BackupSnapshot(
                    profile = profile,
                    contacts = contacts,
                    articles = articles,
                    salesDocs = salesDocs,
                    recurring = recurring,
                    invoices = invoices,
                    purchases = purchases,
                    journal = journal,
                    bankStatements = stmts,
                    bankLines = bankLines,
                    pendingEntries = emptyList(),
                    tvaSessions = tvaSessions,
                    closedYears = closedYears,
                    customAccounts = customAccounts
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Impossible de lire le fichier de sauvegarde : ${e.message}"))
        }
    }
    // endregion
}
