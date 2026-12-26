package com.gl2027.antigvty01.engine.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.DocLanguage
import java.io.File
import java.net.URLEncoder

object ShareHelper {

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareFile(context: Context, file: File, mimeType: String, caption: String = "", preferWhatsApp: Boolean = false) {
        val uri = getUriForFile(context, file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (preferWhatsApp) {
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val waIntent = Intent(baseIntent).apply { setPackage(pkg) }
                if (waIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(waIntent)
                    return
                }
            }
            Toast.makeText(context, "WhatsApp not found, opening Share options…", Toast.LENGTH_SHORT).show()
        }
        context.startActivity(Intent.createChooser(baseIntent, "Share ${file.name}"))
    }

    fun shareText(context: Context, text: String, title: String = "Share Text", preferWhatsApp: Boolean = false) {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        if (preferWhatsApp) {
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val waIntent = Intent(baseIntent).apply { setPackage(pkg) }
                if (waIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(waIntent)
                    return
                }
            }
            Toast.makeText(context, "WhatsApp not found, opening Share options…", Toast.LENGTH_SHORT).show()
        }
        context.startActivity(Intent.createChooser(baseIntent, title))
    }

    fun openFile(context: Context, file: File, mimeType: String) {
        val uri = getUriForFile(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Open with"))
        } catch (_: Exception) {
            Toast.makeText(context, "No viewer app found. Sharing file instead.", Toast.LENGTH_SHORT).show()
            shareFile(context, file, mimeType)
        }
    }

    fun sendWhatsAppDueReminder(
        context: Context,
        due: BondDueEntity,
        shopName: String,
        language: DocLanguage
    ) {
        val amount = due.balance.toInt()
        val msg = if (language == DocLanguage.MARATHI) {
            "नमस्कार ${due.customerName},\nतुमच्या *${due.bondType}* चे *₹$amount* पेमेंट बाकी आहे.\nकृपया आज सोयीनुसार जमा करावे.\nधन्यवाद!\n— $shopName"
        } else {
            "Namaskar ${due.customerName},\nGentle reminder: *₹$amount* is pending for your *${due.bondType}*.\nKindly clear the payment today.\nThank you!\n— $shopName"
        }
        sendWhatsAppToPhone(context, due.phone, msg)
    }

    fun sendWhatsAppToPhone(context: Context, rawPhone: String, message: String) {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length >= 10) {
            val intl = if (digits.length == 10) "91$digits" else digits
            val encoded = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$intl&text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // fallback below
            }
        }
        shareText(context, message, "Send WhatsApp Reminder", preferWhatsApp = true)
    }

    fun dialPhone(context: Context, phone: String) {
        val digits = phone.filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) return
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    }

    fun createCameraImageFile(context: Context): File {
        val dir = File(context.filesDir, "camera").apply { mkdirs() }
        return File(dir, "CAP_${System.currentTimeMillis()}.jpg")
    }
}
