package com.gl2027.antigvty01.ui.screens.doctools

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gl2027.antigvty01.data.model.DocLanguage
import com.gl2027.antigvty01.engine.docx.WordPagePreset
import com.gl2027.antigvty01.engine.share.ShareHelper
import com.gl2027.antigvty01.ui.components.StatusBadge
import com.gl2027.antigvty01.ui.components.formatDateTimeShort
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.DocToolMode
import com.gl2027.antigvty01.viewmodel.MainViewModel
import java.io.File

@Composable
fun DocToolsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val state by vm.docState.collectAsStateWithLifecycle()
    val recentDocs by vm.recentDocuments.collectAsStateWithLifecycle()
    var cameraFile by remember { mutableStateOf<File?>(null) }

    fun getDisplayName(uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: "Selected_File"
        } catch (_: Exception) {
            "Selected_File"
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.insertSourceUri(uri, getDisplayName(uri))
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.insertSourceUri(uri, getDisplayName(uri))
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && cameraFile != null) {
            val uri = ShareHelper.getUriForFile(context, cameraFile!!)
            vm.insertSourceUri(uri, cameraFile!!.name)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GLColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Column {
                Text("Word & OCR Studio", style = MaterialTheme.typography.headlineSmall, color = GLColors.Navy)
                Text("Convert any PDF/Image to Editable Word (.docx), Blank Template, or English/मराठी OCR", style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Mode Segmented Switch
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.mode == DocToolMode.WORD_CONVERTER,
                    onClick = { vm.setDocMode(DocToolMode.WORD_CONVERTER) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Word / Blank Template", fontSize = 12.5.sp)
                }
                SegmentedButton(
                    selected = state.mode == DocToolMode.OCR_ONLY,
                    onClick = { vm.setDocMode(DocToolMode.OCR_ONLY) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Only OCR Text", fontSize = 12.5.sp)
                }
            }
        }

        // Language + Upload Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, GLColors.Border)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("OCR Language:", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        FilterChip(
                            selected = state.language == DocLanguage.ENGLISH,
                            onClick = { vm.setDocLanguage(DocLanguage.ENGLISH) },
                            label = { Text("English") }
                        )
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = state.language == DocLanguage.MARATHI,
                            onClick = { vm.setDocLanguage(DocLanguage.MARATHI) },
                            label = { Text("मराठी (Marathi)") }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Pick PDF", fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = { imagePicker.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = GLColors.Emerald),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Image", fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val f = ShareHelper.createCameraImageFile(context)
                                cameraFile = f
                                cameraLauncher.launch(ShareHelper.getUriForFile(context, f))
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                            modifier = Modifier.weight(0.95f)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Camera", fontSize = 12.5.sp)
                        }
                    }

                    if (state.sourceUri != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Loaded: ${state.sourceLabel} ${if (state.statusText.isNotBlank()) "• ${state.statusText}" else ""}",
                                fontSize = 12.sp,
                                color = GLColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { vm.runOcrOnCurrentSource() }, enabled = !state.isProcessing) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Re-Scan", fontSize = 12.sp)
                            }
                        }
                    }

                    if (state.isProcessing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = GLColors.Emerald)
                        if (state.statusText.isNotBlank()) {
                            Text(state.statusText, fontSize = 12.sp, color = GLColors.Emerald)
                        }
                    }
                }
            }
        }

        // Blank Template & Stamp Paper Margin Controls (Word Converter Mode)
        if (state.mode == DocToolMode.WORD_CONVERTER) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, GLColors.Border)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = GLColors.Amber, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Blank Editable Template Mode", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Auto-replaces names, dates, phone & ₹ with blank ____ lines", fontSize = 11.5.sp, color = GLColors.TextMuted)
                            }
                            Switch(
                                checked = state.isBlankTemplate,
                                onCheckedChange = { vm.toggleBlankTemplate(it) }
                            )
                        }

                        Text("Word Page & Stamp Margin Preset:", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            WordPagePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.pagePreset == preset,
                                    onClick = { vm.setWordPagePreset(preset) },
                                    label = { Text(preset.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        if (state.pagePreset == WordPagePreset.BOND_STAMP || state.pagePreset == WordPagePreset.LEGAL_BOND) {
                            Text(
                                "Stamp Paper Top Margin: ${"%.1f".format(state.customTopMarginInches)} inches (leaves space for ₹100/₹500 stamp)",
                                fontSize = 12.sp,
                                color = GLColors.Navy
                            )
                            Slider(
                                value = state.customTopMarginInches,
                                onValueChange = { vm.setBondTopMargin(it) },
                                valueRange = 1.0f..4.5f
                            )
                        }
                    }
                }
            }
        }

        // Editable Text Result Area
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, GLColors.Border)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.docTitle,
                            onValueChange = { vm.setDocTitle(it) },
                            label = { Text("Document Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { ShareHelper.copyToClipboard(context, "GL2027 Text", state.editableText) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = GLColors.Navy)
                        }
                    }

                    val wordCount = remember(state.editableText) {
                        state.editableText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "$wordCount words • ${state.editableText.length} chars",
                            fontSize = 11.5.sp,
                            color = GLColors.TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.mode == DocToolMode.WORD_CONVERTER) {
                            TextButton(
                                onClick = { vm.setEditableText(state.editableText + " __________________") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("+ Insert Blank ____", fontSize = 12.sp, color = GLColors.Navy)
                            }
                            TextButton(
                                onClick = { vm.applyBlankTemplateToCurrentText() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Auto-Blank", fontSize = 12.sp, color = GLColors.Amber)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.editableText,
                        onValueChange = { vm.setEditableText(it) },
                        placeholder = {
                            Text(
                                if (state.mode == DocToolMode.WORD_CONVERTER)
                                    "Pick a PDF or Image above, or paste/type your affidavit/bond text here to convert into an editable Word (.docx) file…"
                                else "Pick a PDF or Image above to extract clean English or मराठी text…"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )

                    // Export & Share Action Buttons
                    if (state.mode == DocToolMode.WORD_CONVERTER) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.exportWordDocx { file, mime -> ShareHelper.openFile(context, file, mime) } },
                                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save & Open .docx", fontSize = 12.5.sp)
                            }
                            Button(
                                onClick = { vm.exportWordDocx { file, mime -> ShareHelper.shareFile(context, file, mime, state.docTitle, preferWhatsApp = true) } },
                                colors = ButtonDefaults.buttonColors(containerColor = GLColors.WhatsApp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("WhatsApp .docx", fontSize = 12.5.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.exportWordDocx { file, mime -> ShareHelper.shareFile(context, file, mime, state.docTitle, preferWhatsApp = false) } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Word File (Web / Email / Drive / Other)")
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { ShareHelper.shareText(context, state.editableText, "Share OCR Text", preferWhatsApp = true) },
                                colors = ButtonDefaults.buttonColors(containerColor = GLColors.WhatsApp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("WhatsApp Text", fontSize = 12.5.sp)
                            }
                            Button(
                                onClick = { vm.exportOcrTxt { file, mime -> ShareHelper.shareFile(context, file, mime, state.docTitle) } },
                                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save .txt", fontSize = 12.5.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.exportWordDocx { file, mime -> ShareHelper.shareFile(context, file, mime, state.docTitle) } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Also Export OCR as Word (.docx)")
                        }
                    }
                }
            }
        }

        // Recent Documents History
        if (recentDocs.isNotEmpty()) {
            item {
                Text("Recent Saved Files", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            }
            items(recentDocs.take(8), key = { it.id }) { doc ->
                val file = File(doc.filePath)
                if (file.exists()) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GLColors.Border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(
                                        text = when (doc.outputType) {
                                            "WORD_TEMPLATE" -> "TEMPLATE"
                                            "WORD_EDITABLE" -> "WORD"
                                            "PRINT_PDF" -> "PRINT PDF"
                                            else -> "OCR"
                                        },
                                        bg = GLColors.BlueSoft,
                                        fg = GLColors.Navy
                                    )
                                    Text(formatDateTimeShort(doc.createdAt), fontSize = 11.sp, color = GLColors.TextMuted)
                                }
                            }
                            IconButton(onClick = { ShareHelper.openFile(context, file, doc.mimeType) }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open", tint = GLColors.Navy, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { ShareHelper.shareFile(context, file, doc.mimeType, doc.title, preferWhatsApp = true) }) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp", tint = GLColors.WhatsApp, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
