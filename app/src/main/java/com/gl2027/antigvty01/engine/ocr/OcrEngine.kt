package com.gl2027.antigvty01.engine.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.gl2027.antigvty01.data.model.DocLanguage
import com.gl2027.antigvty01.engine.image.ImageStudioEngine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class OcrResult(
    val fullText: String,
    val pageCount: Int,
    val language: DocLanguage,
    val lines: List<String>
)

object OcrEngine {

    suspend fun recognizeUri(
        context: Context,
        uri: Uri,
        language: DocLanguage,
        onProgress: (String) -> Unit = {}
    ): OcrResult = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

        if (isPdf) {
            recognizePdf(context, uri, language, onProgress)
        } else {
            onProgress("Loading image…")
            val bitmap = ImageStudioEngine.loadOrientedBitmap(context, uri, maxDim = 2400)
                ?: throw IllegalStateException("Could not open selected image.")
            try {
                onProgress("Running ${if (language == DocLanguage.MARATHI) "Marathi" else "English"} OCR…")
                val lines = recognizeBitmapLines(bitmap, language)
                OcrResult(
                    fullText = lines.joinToString("\n"),
                    pageCount = 1,
                    language = language,
                    lines = lines
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    private suspend fun recognizePdf(
        context: Context,
        uri: Uri,
        language: DocLanguage,
        onProgress: (String) -> Unit
    ): OcrResult {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Could not open PDF file.")
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(25)
                val allLines = mutableListOf<String>()
                for (i in 0 until count) {
                    onProgress("Scanning PDF page ${i + 1} / $count…")
                    renderer.openPage(i).use { page ->
                        val scale = (2000f / maxOf(page.width, page.height)).coerceIn(1.5f, 3.0f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        try {
                            val pageLines = recognizeBitmapLines(bmp, language)
                            if (count > 1) {
                                allLines.add("--- Page ${i + 1} ---")
                            }
                            allLines.addAll(pageLines)
                            if (i < count - 1) allLines.add("")
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
                return OcrResult(
                    fullText = allLines.joinToString("\n").trim(),
                    pageCount = count,
                    language = language,
                    lines = allLines
                )
            }
        }
    }

    private suspend fun recognizeBitmapLines(bitmap: Bitmap, language: DocLanguage): List<String> {
        val recognizer = when (language) {
            DocLanguage.ENGLISH -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            DocLanguage.MARATHI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result: Text = recognizer.process(image).await()
            reconstructReadingOrder(result)
        } finally {
            recognizer.close()
        }
    }

    /**
     * Groups ML Kit text lines by vertical row bands and orders left-to-right within each band
     * so forms, notary affidavits, and agreements preserve clean visual layout.
     */
    private fun reconstructReadingOrder(visionText: Text): List<String> {
        data class PositionedLine(val text: String, val top: Int, val left: Int, val height: Int)

        val collected = mutableListOf<PositionedLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val txt = line.text.trim()
                if (txt.isNotEmpty()) {
                    collected.add(PositionedLine(txt, box.top, box.left, box.height().coerceAtLeast(12)))
                }
            }
        }
        if (collected.isEmpty()) return visionText.text.lines().filter { it.isNotBlank() }

        val sorted = collected.sortedBy { it.top }
        val rows = mutableListOf<MutableList<PositionedLine>>()
        for (item in sorted) {
            val lastRow = rows.lastOrNull()
            if (lastRow == null) {
                rows.add(mutableListOf(item))
            } else {
                val avgTop = lastRow.map { it.top }.average()
                val avgH = lastRow.map { it.height }.average()
                if (abs(item.top - avgTop) <= avgH * 0.65) {
                    lastRow.add(item)
                } else {
                    rows.add(mutableListOf(item))
                }
            }
        }

        val output = mutableListOf<String>()
        var prevBottom = -1
        for (row in rows) {
            val orderedRow = row.sortedBy { it.left }
            val currentTop = orderedRow.minOf { it.top }
            val avgH = orderedRow.map { it.height }.average().toInt().coerceAtLeast(12)
            if (prevBottom > 0 && (currentTop - prevBottom) > avgH * 1.35) {
                output.add("") // Preserve paragraph gap
            }
            output.add(orderedRow.joinToString("   ") { it.text })
            prevBottom = orderedRow.maxOf { it.top + it.height }
        }
        return output
    }

    /**
     * Converts any scanned/OCR'd legal form, bond, or affidavit text into a reusable
     * BLANK EDITABLE TEMPLATE by replacing filled values (names after labels, dates,
     * phone numbers, Aadhaar/PAN IDs, ₹ amounts) with editable Word blank lines.
     */
    fun convertToBlankTemplate(rawText: String, language: DocLanguage): String {
        val labelPattern = Regex(
            pattern = """^(\s*(?:Name|Full\s*Name|Mr\.?|Mrs\.?|Shri|Smt\.?|S/o|D/o|W/o|Son\s*of|Daughter\s*of|Wife\s*of|Age|Aged|Occupation|Address|Residing\s*at|R/o|Date|Dated|Place|Mobile|Phone|Mob\.?|Tel\.?|Email|PAN|Aadhaar|UID|ID\s*No\.?|Bond\s*No\.?|Stamp\s*No\.?|Serial\s*No\.?|Amount|Rs\.?|INR|Fee|Sum|Witness|Deponent|Executant|Signature|Date\s*of\s*Birth|DOB|नाव|पूर्ण\s*नाव|श्री|सौ|वय|व्यवसाय|पत्ता|राहणार|रा\.|दिनांक|ता\.|तारीख|ठिकाण|मोबाईल|फोन|आधार\s*क्र\.?|पॅन\s*क्र\.?|बॉण्ड\s*क्र\.?|मुद्रांक\s*क्र\.?|रक्कम|रुपये|साक्षीदार|शपथकर्ता|सही|हस्ताक्षर|जन्मतारीख)\s*[:\-–=]\s*)(.+)$""",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        val dateRegex = Regex("""\b\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}\b""")
        val aadhaarRegex = Regex("""\b\d{4}\s?\d{4}\s?\d{4}\b""")
        val panRegex = Regex("""\b[A-Z]{5}\d{4}[A-Z]\b""")
        val phoneRegex = Regex("""(?:\+91[\s-]?)?\b[6-9]\d{9}\b""")
        val amountRegex = Regex("""(Rs\.?|INR|₹|रुपये|रु\.?)\s*\d[\d,]*(?:\.\d{1,2})?(/-)?""", RegexOption.IGNORE_CASE)
        val inlineColonBlank = Regex("""([:\-–=])\s+([^\n_]{3,35})""")

        val outLines = rawText.lines().map { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@map ""
            if (trimmed.startsWith("---") && trimmed.endsWith("---")) return@map trimmed

            var processed = line
            val labelMatch = labelPattern.find(processed)
            if (labelMatch != null) {
                val prefix = labelMatch.groupValues[1]
                val blankLen = if (prefix.contains("Address", true) || prefix.contains("पत्ता")) 42 else 26
                processed = prefix + "_".repeat(blankLen)
            } else {
                processed = amountRegex.replace(processed) { mr -> "${mr.groupValues[1]} _________${mr.groupValues[2]}" }
                processed = aadhaarRegex.replace(processed, "____ ____ ____")
                processed = panRegex.replace(processed, "__________")
                processed = phoneRegex.replace(processed, "______________")
                processed = dateRegex.replace(processed, "___/___/______")

                // Only convert short key:value pairs inside form-like lines
                if (processed.contains(":") && processed.length < 95 && !processed.contains("http")) {
                    processed = inlineColonBlank.replace(processed) { mr ->
                        val valPart = mr.groupValues[2].trim()
                        if (valPart.length <= 28 && !valPart.endsWith(".")) {
                            "${mr.groupValues[1]} ____________________"
                        } else mr.value
                    }
                }
            }
            processed
        }.toMutableList()

        // Ensure reusable footer signature placeholder if missing
        val joined = outLines.joinToString("\n").lowercase()
        val hasSign = joined.contains("signature") || joined.contains("sign") || joined.contains("सही") || joined.contains("हस्ताक्षर")
        if (!hasSign && outLines.size >= 3) {
            outLines.add("")
            if (language == DocLanguage.MARATHI) {
                outLines.add("दिनांक: ___/___/______        ठिकाण: __________________")
                outLines.add("")
                outLines.add("सही / हस्ताक्षर: ________________________")
            } else {
                outLines.add("Date: ___/___/______        Place: __________________")
                outLines.add("")
                outLines.add("Signature / Deponent: ________________________")
            }
        }
        return outLines.joinToString("\n")
    }
}
