package com.gl2027.antigvty01.engine.docx

import android.content.Context
import com.gl2027.antigvty01.data.model.DocLanguage
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class WordPagePreset(val label: String, val widthTwips: Int, val heightTwips: Int, val defaultTopInches: Float) {
    A4_NORMAL("A4 Normal", 11906, 16838, 0.85f),
    BOND_STAMP("Bond / Stamp", 11906, 16838, 2.8f),
    LEGAL_NORMAL("Legal", 12240, 20160, 0.85f),
    LEGAL_BOND("Legal Bond", 12240, 20160, 3.2f)
}

/**
 * Zero-dependency OOXML (.docx) generator producing real Microsoft Word / Google Docs / WPS files
 * with proper UTF-8 Devanagari (Marathi) & English font mappings, stamp-paper top margins, and tables.
 */
object DocxGenerator {

    fun generateDocumentDocx(
        context: Context,
        title: String,
        bodyText: String,
        language: DocLanguage,
        preset: WordPagePreset = WordPagePreset.A4_NORMAL,
        customTopMarginInches: Float? = null,
        isBlankTemplate: Boolean = false
    ): File {
        val dir = File(context.filesDir, "documents").apply { mkdirs() }
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(38).ifBlank { "GL2027_Doc" }
        val prefix = if (isBlankTemplate) "Template_" else "Doc_"
        val outFile = File(dir, "${prefix}${safeName}_${System.currentTimeMillis()}.docx")

        val topInches = customTopMarginInches ?: preset.defaultTopInches
        val topTwips = (topInches * 1440).toInt().coerceIn(720, 7200)
        val sideTwips = 1080 // 0.75 inch
        val bottomTwips = 1080

        val fontName = if (language == DocLanguage.MARATHI) "Noto Sans Devanagari" else "Calibri"
        val bodyXml = buildString {
            // Optional title header (skip when printing on pre-printed stamp if user wants clean space, or keep subtle)
            if (title.isNotBlank() && !isBlankTemplate) {
                append(paragraphXml(title, fontName, sizeHalfPts = 30, bold = true, align = "center", spaceAfter = 180))
            } else if (isBlankTemplate && title.isNotBlank()) {
                append(paragraphXml(title, fontName, sizeHalfPts = 28, bold = true, align = "center", spaceAfter = 160))
            }

            for (rawLine in bodyText.lines()) {
                val line = rawLine.trimEnd()
                if (line.isBlank()) {
                    append(paragraphXml("", fontName, sizeHalfPts = 22, spaceAfter = 100))
                } else {
                    val isSectionHeading = line.startsWith("---") ||
                        (line.length in 3..58 && line == line.uppercase(Locale.getDefault()) && line.any { it.isLetter() })
                    append(
                        paragraphXml(
                            text = line,
                            font = fontName,
                            sizeHalfPts = if (isSectionHeading) 24 else 22,
                            bold = isSectionHeading,
                            align = if (line.startsWith("---")) "center" else "left",
                            spaceAfter = if (isSectionHeading) 120 else 80
                        )
                    )
                }
            }
            append(sectPrXml(preset.widthTwips, preset.heightTwips, topTwips, bottomTwips, sideTwips))
        }

        writeDocxZip(outFile, bodyXml, fontName)
        return outFile
    }

    fun generateKhataReportDocx(
        context: Context,
        shopName: String,
        periodLabel: String,
        entries: List<LedgerEntryEntity>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "GL2027_Register_${System.currentTimeMillis()}.docx")
        val font = "Calibri"
        val dateFmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

        val totalCollected = entries.filter { it.category == "INCOME" }.sumOf { it.amountPaid }
        val totalPending = entries.filter { it.category == "INCOME" }.sumOf { it.balance }
        val totalExpense = entries.filter { it.category == "EXPENSE" }.sumOf { it.amountTotal }
        val cashTotal = entries.filter { it.category == "INCOME" && it.paymentMode == "CASH" }.sumOf { it.amountPaid }
        val upiTotal = entries.filter { it.category == "INCOME" && (it.paymentMode == "UPI" || it.paymentMode == "ONLINE") }.sumOf { it.amountPaid }

        val bodyXml = buildString {
            append(paragraphXml(shopName, font, sizeHalfPts = 32, bold = true, align = "center", spaceAfter = 60, color = "0F2942"))
            append(paragraphXml("Daily Register / Khata Report • $periodLabel", font, sizeHalfPts = 22, bold = false, align = "center", spaceAfter = 180, color = "475569"))
            append(paragraphXml("Summary: Collected Rs. ${totalCollected.toInt()} (Cash: Rs. ${cashTotal.toInt()} | UPI: Rs. ${upiTotal.toInt()})  |  Pending: Rs. ${totalPending.toInt()}  |  Expense: Rs. ${totalExpense.toInt()}", font, sizeHalfPts = 20, bold = true, align = "left", spaceAfter = 180, color = "0E7C66"))

            // Build OOXML Table
            append("""<w:tbl><w:tblPr><w:tblW w:w="9746" w:type="dxa"/><w:tblBorders>""")
            listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { side ->
                append("""<w:$side w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>""")
            }
            append("""</w:tblBorders></w:tblPr>""")
            append(tableRowXml(listOf("Date/Time", "Customer", "Service", "Mode", "Total (₹)", "Paid (₹)"), isHeader = true, font = font))
            for (e in entries) {
                append(
                    tableRowXml(
                        cells = listOf(
                            dateFmt.format(Date(e.timestamp)),
                            e.customerName,
                            e.serviceName,
                            if (e.category == "EXPENSE") "EXPENSE" else e.paymentMode,
                            e.amountTotal.toInt().toString(),
                            if (e.category == "EXPENSE") "-${e.amountTotal.toInt()}" else e.amountPaid.toInt().toString()
                        ),
                        isHeader = false,
                        font = font
                    )
                )
            }
            append("</w:tbl>")
            append(paragraphXml("", font, spaceAfter = 140))
            append(paragraphXml("Generated by GL 2027 Antigvty0.1 on ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())}", font, sizeHalfPts = 18, align = "right", color = "64748B"))
            append(sectPrXml(11906, 16838, 900, 900, 980))
        }

        writeDocxZip(outFile, bodyXml, font)
        return outFile
    }

    private fun writeDocxZip(outFile: File, bodyInnerXml: String, defaultFont: String) {
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="${escapeXml(defaultFont)}" w:hAnsi="${escapeXml(defaultFont)}" w:cs="Noto Sans Devanagari" w:eastAsia="${escapeXml(defaultFont)}"/>
        <w:sz w:val="22"/>
        <w:szCs w:val="22"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr><w:spacing w:after="100" w:line="276" w:lineRule="auto"/></w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
  </w:style>
</w:styles>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyInnerXml
  </w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            addEntry(zip, "[Content_Types].xml", contentTypes)
            addEntry(zip, "_rels/.rels", rels)
            addEntry(zip, "word/_rels/document.xml.rels", docRels)
            addEntry(zip, "word/styles.xml", stylesXml)
            addEntry(zip, "word/document.xml", documentXml)
        }
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun paragraphXml(
        text: String,
        font: String,
        sizeHalfPts: Int = 22,
        bold: Boolean = false,
        align: String = "left",
        spaceAfter: Int = 80,
        color: String? = null
    ): String {
        val escFont = escapeXml(font)
        val escText = escapeXml(text)
        val boldTag = if (bold) "<w:b/><w:bCs/>" else ""
        val colorTag = if (color != null) """<w:color w:val="$color"/>""" else ""
        return """<w:p><w:pPr><w:jc w:val="$align"/><w:spacing w:after="$spaceAfter" w:line="276" w:lineRule="auto"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="$escFont" w:hAnsi="$escFont" w:cs="Noto Sans Devanagari"/>$boldTag$colorTag<w:sz w:val="$sizeHalfPts"/><w:szCs w:val="$sizeHalfPts"/></w:rPr><w:t xml:space="preserve">$escText</w:t></w:r></w:p>"""
    }

    private fun tableRowXml(cells: List<String>, isHeader: Boolean, font: String): String {
        val widths = listOf(1550, 1950, 2600, 1150, 1250, 1246)
        val bg = if (isHeader) """<w:shd w:val="clear" w:color="auto" w:fill="0F2942"/>""" else ""
        val txtColor = if (isHeader) "FFFFFF" else "1E293B"
        val boldTag = if (isHeader) "<w:b/><w:bCs/>" else ""
        return buildString {
            append("<w:tr>")
            cells.forEachIndexed { idx, value ->
                val w = widths.getOrElse(idx) { 1500 }
                append("""<w:tc><w:tcPr><w:tcW w:w="$w" w:type="dxa"/>$bg<w:tcMar><w:top w:w="70" w:type="dxa"/><w:left w:w="90" w:type="dxa"/><w:bottom w:w="70" w:type="dxa"/><w:right w:w="90" w:type="dxa"/></w:tcMar></w:tcPr>""")
                append("""<w:p><w:pPr><w:spacing w:after="0"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="$font" w:hAnsi="$font" w:cs="Noto Sans Devanagari"/>$boldTag<w:color w:val="$txtColor"/><w:sz w:val="18"/><w:szCs w:val="18"/></w:rPr><w:t xml:space="preserve">${escapeXml(value)}</w:t></w:r></w:p>""")
                append("</w:tc>")
            }
            append("</w:tr>")
        }
    }

    private fun sectPrXml(w: Int, h: Int, top: Int, bottom: Int, side: Int): String =
        """<w:sectPr><w:pgSz w:w="$w" w:h="$h"/><w:pgMar w:top="$top" w:right="$side" w:bottom="$bottom" w:left="$side" w:header="720" w:footer="720"/></w:sectPr>"""

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
