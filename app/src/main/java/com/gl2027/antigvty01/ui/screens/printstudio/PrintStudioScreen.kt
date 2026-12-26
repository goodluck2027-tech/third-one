package com.gl2027.antigvty01.ui.screens.printstudio

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gl2027.antigvty01.data.model.EntryCategory
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.engine.image.ImageStudioEngine
import com.gl2027.antigvty01.engine.image.PageLayoutPreset
import com.gl2027.antigvty01.engine.image.PagePaperSize
import com.gl2027.antigvty01.engine.image.PhotoFilter
import com.gl2027.antigvty01.engine.image.PrintPhotoItem
import com.gl2027.antigvty01.engine.image.QuadCorners
import com.gl2027.antigvty01.engine.pdf.PdfExportEngine
import com.gl2027.antigvty01.engine.share.ShareHelper
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot

@Composable
fun PrintStudioScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val state by vm.printState.collectAsStateWithLifecycle()
    var cameraFile by remember { mutableStateOf<File?>(null) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) vm.addPrintPhotos(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && cameraFile != null) {
            vm.addPrintPhotos(listOf(ShareHelper.getUriForFile(context, cameraFile!!)))
        }
    }

    // Generate live WYSIWYG preview bitmap whenever items or layout change
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var activePreviewIdx by remember { mutableIntStateOf(0) }
    var isRenderingPreview by remember { mutableStateOf(false) }

    LaunchedEffect(
        state.items,
        state.paperSize,
        state.layoutPreset,
        state.marginPx,
        state.spacingPx,
        state.drawCutBorder,
        state.grayscaleAll
    ) {
        if (state.items.isEmpty()) {
            previewPages = emptyList()
            activePreviewIdx = 0
            return@LaunchedEffect
        }
        isRenderingPreview = true
        val pages = withContext(Dispatchers.IO) {
            ImageStudioEngine.composePages(
                context = context,
                items = state.items,
                paperSize = state.paperSize,
                layout = state.layoutPreset,
                marginPx = state.marginPx.toInt(),
                spacingPx = state.spacingPx.toInt(),
                drawCutBorder = state.drawCutBorder,
                grayscaleAll = state.grayscaleAll,
                previewScale = 0.48f
            )
        }
        previewPages = pages
        if (activePreviewIdx >= pages.size) activePreviewIdx = 0
        isRenderingPreview = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GLColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("WhatsApp Print Studio", style = MaterialTheme.typography.headlineSmall, color = GLColors.Navy)
                    Text("Auto-fix crooked/blurry photos, crop, enhance & arrange on 1 page", style = MaterialTheme.typography.bodyMedium)
                }
                if (state.items.isNotEmpty()) {
                    TextButton(onClick = { vm.clearAllPrintPhotos() }) {
                        Text("Clear", color = GLColors.BrickRed, fontSize = 12.5.sp)
                    }
                }
            }
        }

        // Add Photos Strip
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { multiPicker.launch("image/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Photos", fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        val f = ShareHelper.createCameraImageFile(context)
                        cameraFile = f
                        cameraLauncher.launch(ShareHelper.getUriForFile(context, f))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GLColors.Emerald),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera", fontSize = 13.sp)
                }
            }
        }

        if (state.items.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, GLColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GLColors.Emerald, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Tip: Share straight from WhatsApp!", fontWeight = FontWeight.Bold, color = GLColors.Navy, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Select 1 or more customer photos in WhatsApp → Share → GL 2027 Antigvty0.1. They open right here ready to straighten, clean up, and arrange on 1 A4 sheet!",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            // Live Page Preview Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFCBD5E1)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val ratio = state.paperSize.widthPx.toFloat() / state.paperSize.heightPx.toFloat()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White)
                                .border(1.dp, Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewPages.getOrNull(activePreviewIdx)
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page Preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isRenderingPreview) {
                                CircularProgressIndicator(color = GLColors.Navy, modifier = Modifier.size(28.dp))
                            }
                        }

                        if (previewPages.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                IconButton(
                                    onClick = { if (activePreviewIdx > 0) activePreviewIdx-- },
                                    enabled = activePreviewIdx > 0
                                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Prev") }
                                Text("Page ${activePreviewIdx + 1} / ${previewPages.size}", fontWeight = FontWeight.Bold, color = GLColors.Navy)
                                IconButton(
                                    onClick = { if (activePreviewIdx < previewPages.lastIndex) activePreviewIdx++ },
                                    enabled = activePreviewIdx < previewPages.lastIndex
                                ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next") }
                            }
                        }
                    }
                }
            }

            // Photos Queue Strip (Tap to Crop / Enhance / Deskew / Upscale!)
            item {
                Text("Tap a photo to Crop / Deskew / Clean / Upscale (${state.items.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = GLColors.Navy)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(state.items, key = { _, it -> it.id }) { idx, item ->
                        PhotoQueueThumbnail(
                            index = idx,
                            item = item,
                            canMoveLeft = idx > 0,
                            canMoveRight = idx < state.items.lastIndex,
                            onEdit = { vm.openPhotoEditor(item.id) },
                            onMoveLeft = { vm.movePrintPhoto(item.id, -1) },
                            onMoveRight = { vm.movePrintPhoto(item.id, 1) },
                            onDuplicate = { vm.duplicatePrintPhoto(item.id) },
                            onDelete = { vm.removePrintPhoto(item.id) }
                        )
                    }
                }
            }

            // Page Arrangement Controls
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, GLColors.Border)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Paper Size & Layout", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GLColors.Navy)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PagePaperSize.entries.forEach { ps ->
                                FilterChip(
                                    selected = state.paperSize == ps,
                                    onClick = { vm.updatePrintSettings(paperSize = ps) },
                                    label = { Text(ps.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            PageLayoutPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.layoutPreset == preset,
                                    onClick = { vm.updatePrintSettings(layoutPreset = preset) },
                                    label = { Text(preset.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Margin", fontSize = 12.sp, modifier = Modifier.width(62.dp))
                            Slider(
                                value = state.marginPx,
                                onValueChange = { vm.updatePrintSettings(marginPx = it) },
                                valueRange = 10f..140f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${state.marginPx.toInt()}", fontSize = 11.5.sp, modifier = Modifier.width(30.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Gap", fontSize = 12.sp, modifier = Modifier.width(62.dp))
                            Slider(
                                value = state.spacingPx,
                                onValueChange = { vm.updatePrintSettings(spacingPx = it) },
                                valueRange = 0f..120f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${state.spacingPx.toInt()}", fontSize = 11.5.sp, modifier = Modifier.width(30.dp))
                        }

                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Cut Border", fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Switch(checked = state.drawCutBorder, onCheckedChange = { vm.updatePrintSettings(drawCutBorder = it) })
                            Spacer(Modifier.width(12.dp))
                            Text("All B&W", fontSize = 13.sp)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = state.grayscaleAll, onCheckedChange = { vm.updatePrintSettings(grayscaleAll = it) })
                        }
                    }
                }
            }

            // Export, Print & Share Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { vm.exportPrintPdf { file, _ -> PdfExportEngine.printPdfFile(context, file, "GL2027 Print") } },
                            enabled = !state.isExporting,
                            colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print Now")
                        }
                        Button(
                            onClick = { vm.exportPrintPdf { file, mime -> ShareHelper.shareFile(context, file, mime, "Print-Ready PDF", preferWhatsApp = true) } },
                            enabled = !state.isExporting,
                            colors = ButtonDefaults.buttonColors(containerColor = GLColors.WhatsApp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("WhatsApp PDF")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { vm.exportPrintPdf { file, mime -> ShareHelper.shareFile(context, file, mime, "Print-Ready PDF", preferWhatsApp = false) } },
                            enabled = !state.isExporting,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Share PDF", fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.exportPrintJpg { file, mime -> ShareHelper.shareFile(context, file, mime, "Arranged Print Page", preferWhatsApp = false) } },
                            enabled = !state.isExporting,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Export JPG", fontSize = 12.5.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            vm.addManualLedgerEntry(
                                customerName = "Walk-in Print Customer",
                                phone = "",
                                serviceName = "Clean Photo Print (${previewPages.size.coerceAtLeast(1)} pg)",
                                category = EntryCategory.INCOME,
                                amountTotal = (previewPages.size.coerceAtLeast(1) * 20).toDouble(),
                                amountPaid = (previewPages.size.coerceAtLeast(1) * 20).toDouble(),
                                paymentMode = PaymentMode.CASH,
                                note = "${state.layoutPreset.label} • ${state.paperSize.label}"
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("+ Log Print Fee (₹${previewPages.size.coerceAtLeast(1) * 20}) to Today's Khata")
                    }
                }
            }
        }
    }

    // Individual Photo Crop / Perspective Deskew / Filter / Upscale Editor Dialog
    val editingItem = state.items.find { it.id == state.editingItemId }
    if (editingItem != null) {
        PhotoEditorDialog(
            initialItem = editingItem,
            onDismiss = { vm.openPhotoEditor(null) },
            onApply = { updated ->
                vm.updatePhotoItem(updated)
                vm.openPhotoEditor(null)
            }
        )
    }
}

@Composable
private fun PhotoQueueThumbnail(
    index: Int,
    item: PrintPhotoItem,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onEdit: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var thumb by remember(item.uri, item.rotationDeg, item.filter) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item) {
        thumb = withContext(Dispatchers.IO) { ImageStudioEngine.processPhoto(context, item, maxDim = 240) }
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GLColors.Border),
        modifier = Modifier.width(126.dp)
    ) {
        Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF1F5F9))
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb!!.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Surface(
                    color = GLColors.Navy.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                ) {
                    Text("#${index + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
                Surface(
                    color = GLColors.Emerald.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Edit / Crop", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onMoveLeft, enabled = canMoveLeft, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move Left", modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = GLColors.Navy, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = GLColors.BrickRed, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = onMoveRight, enabled = canMoveRight, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move Right", modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun PhotoEditorDialog(
    initialItem: PrintPhotoItem,
    onDismiss: () -> Unit,
    onApply: (PrintPhotoItem) -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(initialItem) }
    var cropMode by remember { mutableStateOf(false) }

    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        draft.rotationDeg,
        draft.flipHorizontal,
        draft.filter,
        draft.brightness,
        draft.contrast,
        draft.sharpness,
        draft.upscaleBoost,
        draft.corners,
        cropMode
    ) {
        val renderItem = if (cropMode) draft.copy(corners = QuadCorners()) else draft
        previewBmp = withContext(Dispatchers.IO) {
            ImageStudioEngine.processPhoto(context, renderItem, maxDim = 900)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B1927)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text(
                        if (cropMode) "Drag 4 Corners to Straighten" else "Enhance & Fix Photo",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onApply(draft) },
                        colors = ButtonDefaults.buttonColors(containerColor = GLColors.Emerald),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Apply")
                    }
                }

                // Canvas / Preview Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBmp
                    if (bmp != null) {
                        if (cropMode) {
                            CornerCropOverlay(
                                bitmap = bmp,
                                corners = draft.corners,
                                onCornersChange = { draft = draft.copy(corners = it) }
                            )
                        } else {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Edit preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                // Bottom Control Panel
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Tool actions row
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = cropMode,
                                onClick = { cropMode = !cropMode },
                                leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(if (cropMode) "Done Crop" else "4-Corner Crop") }
                            )
                            IconButton(onClick = { draft = draft.copy(rotationDeg = (draft.rotationDeg + 90) % 360) }) {
                                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90°", tint = GLColors.Navy)
                            }
                            IconButton(onClick = { draft = draft.copy(flipHorizontal = !draft.flipHorizontal) }) {
                                Icon(Icons.Rounded.Flip, contentDescription = "Flip", tint = GLColors.Navy)
                            }
                            if (!draft.corners.isFullImage()) {
                                TextButton(onClick = { draft = draft.copy(corners = QuadCorners()) }) {
                                    Text("Reset Crop", fontSize = 11.5.sp, color = GLColors.BrickRed)
                                }
                            }
                        }

                        // Enhancement Filters
                        Text("1-Tap Print Filter", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = GLColors.TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            PhotoFilter.entries.forEach { pf ->
                                FilterChip(
                                    selected = draft.filter == pf,
                                    onClick = { draft = draft.copy(filter = pf) },
                                    label = { Text(pf.label, fontSize = 12.sp) }
                                )
                            }
                        }

                        // Upscale 2x Boost Toggle
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Upscale & Sharpen Boost (2×)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Recommended for small or blurry WhatsApp photos", fontSize = 11.sp, color = GLColors.TextMuted)
                            }
                            Switch(checked = draft.upscaleBoost, onCheckedChange = { draft = draft.copy(upscaleBoost = it) })
                        }

                        // Sliders
                        SliderRow("Brightness", draft.brightness, -50f..50f) { draft = draft.copy(brightness = it) }
                        SliderRow("Contrast", draft.contrast, 0.7f..1.8f) { draft = draft.copy(contrast = it) }
                        SliderRow("Sharpness", draft.sharpness, 0f..1.0f) { draft = draft.copy(sharpness = it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 12.sp, modifier = Modifier.width(74.dp), color = GLColors.TextSecondary)
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CornerCropOverlay(
    bitmap: Bitmap,
    corners: QuadCorners,
    onCornersChange: (QuadCorners) -> Unit
) {
    val imgRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        val boxRatio = boxW / boxH
        val targetModifier = if (imgRatio > boxRatio) {
            Modifier.fillMaxWidth().aspectRatio(imgRatio)
        } else {
            Modifier.fillMaxSize().aspectRatio(imgRatio, matchHeightConstraintsFirst = true)
        }

        Box(modifier = targetModifier) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Crop Target",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            val density = LocalDensity.current
            var activeCorner by remember { mutableIntStateOf(-1) }
            val currentCorners = remember { mutableStateOf(corners) }
            currentCorners.value = corners

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val c = currentCorners.value
                                val pts = listOf(
                                    Offset(c.tlX * size.width, c.tlY * size.height),
                                    Offset(c.trX * size.width, c.trY * size.height),
                                    Offset(c.brX * size.width, c.brY * size.height),
                                    Offset(c.blX * size.width, c.blY * size.height)
                                )
                                val touchSlop = with(density) { 48.dp.toPx() }
                                val closest = pts.withIndex().minByOrNull { hypot(it.value.x - offset.x, it.value.y - offset.y) }
                                activeCorner = if (closest != null && hypot(closest.value.x - offset.x, closest.value.y - offset.y) <= touchSlop) {
                                    closest.index
                                } else -1
                            },
                            onDragEnd = { activeCorner = -1 },
                            onDragCancel = { activeCorner = -1 },
                            onDrag = { change, _ ->
                                if (activeCorner >= 0) {
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    val c = currentCorners.value
                                    val updated = when (activeCorner) {
                                        0 -> c.copy(tlX = nx, tlY = ny)
                                        1 -> c.copy(trX = nx, trY = ny)
                                        2 -> c.copy(brX = nx, brY = ny)
                                        else -> c.copy(blX = nx, blY = ny)
                                    }
                                    onCornersChange(updated)
                                }
                            }
                        )
                    }
            ) {
                val tl = Offset(corners.tlX * size.width, corners.tlY * size.height)
                val tr = Offset(corners.trX * size.width, corners.trY * size.height)
                val br = Offset(corners.brX * size.width, corners.brY * size.height)
                val bl = Offset(corners.blX * size.width, corners.blY * size.height)

                val poly = Path().apply {
                    moveTo(tl.x, tl.y)
                    lineTo(tr.x, tr.y)
                    lineTo(br.x, br.y)
                    lineTo(bl.x, bl.y)
                    close()
                }
                drawPath(poly, Color(0xFF10B981).copy(alpha = 0.16f))
                drawPath(poly, Color(0xFF10B981), style = Stroke(width = 3.dp.toPx()))

                listOf(tl, tr, br, bl).forEach { pt ->
                    drawCircle(color = Color.White, radius = 12.dp.toPx(), center = pt)
                    drawCircle(color = Color(0xFF0E7C66), radius = 12.dp.toPx(), center = pt, style = Stroke(width = 3.dp.toPx()))
                }
            }
        }
    }
}
