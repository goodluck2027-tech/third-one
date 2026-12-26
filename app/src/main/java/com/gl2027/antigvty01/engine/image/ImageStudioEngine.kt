package com.gl2027.antigvty01.engine.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class PhotoFilter(val label: String) {
    ORIGINAL("Original"),
    MAGIC_CLEAN("Magic Clean"),
    DOC_BW("Doc B&W"),
    GRAYSCALE("Grayscale")
}

enum class PagePaperSize(val label: String, val widthPx: Int, val heightPx: Int) {
    A4("A4", 1654, 2339),          // ~200 DPI crisp print & fast mobile memory
    LEGAL("Legal", 1700, 2800),
    PHOTO_4X6("4×6", 1200, 1800)
}

enum class PageLayoutPreset(val label: String, val cols: Int, val rows: Int, val slotsPerPage: Int, val isIdCardPreset: Boolean = false) {
    SINGLE("1 Full", 1, 1, 1),
    ID_FRONT_BACK("ID F+B", 1, 2, 2, isIdCardPreset = true),
    TWO_STACK("2 Vertical", 1, 2, 2),
    TWO_SIDE("2 Side", 2, 1, 2),
    FOUR_GRID("4 Grid", 2, 2, 4),
    SIX_GRID("6 Grid", 2, 3, 6)
}

data class QuadCorners(
    val tlX: Float = 0f, val tlY: Float = 0f,
    val trX: Float = 1f, val trY: Float = 0f,
    val brX: Float = 1f, val brY: Float = 1f,
    val blX: Float = 0f, val blY: Float = 1f
) {
    fun isFullImage(): Boolean =
        tlX <= 0.005f && tlY <= 0.005f &&
            trX >= 0.995f && trY <= 0.005f &&
            brX >= 0.995f && brY >= 0.995f &&
            blX <= 0.005f && blY >= 0.995f
}

data class PrintPhotoItem(
    val id: String,
    val uri: Uri,
    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,
    val filter: PhotoFilter = PhotoFilter.ORIGINAL,
    val brightness: Float = 0f,     // -60..60
    val contrast: Float = 1.0f,     // 0.6..2.0
    val sharpness: Float = 0f,      // 0..1.0
    val upscaleBoost: Boolean = false,
    val corners: QuadCorners = QuadCorners()
)

object ImageStudioEngine {

    fun loadOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 1800): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sample = 1
            val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (longest / sample > maxDim) sample *= 2

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val exifRotation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            if (exifRotation != 0f) {
                val m = Matrix().apply { postRotate(exifRotation) }
                val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                if (rotated !== raw) raw.recycle()
                rotated
            } else raw
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Full processing pipeline for a WhatsApp photo:
     * rotate/flip -> 4-corner perspective warp (deskew) -> optional 2x upscale -> filter/enhance -> unsharp sharpen
     */
    fun processPhoto(context: Context, item: PrintPhotoItem, maxDim: Int = 1600): Bitmap? {
        var bmp = loadOrientedBitmap(context, item.uri, maxDim) ?: return null

        // 1. Rotate & Flip
        if (item.rotationDeg % 360 != 0 || item.flipHorizontal) {
            val m = Matrix().apply {
                if (item.flipHorizontal) postScale(-1f, 1f, bmp.width / 2f, bmp.height / 2f)
                if (item.rotationDeg % 360 != 0) postRotate(item.rotationDeg.toFloat())
            }
            val transformed = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (transformed !== bmp) bmp.recycle()
            bmp = transformed
        }

        // 2. 4-Corner Perspective Crop / Deskew
        if (!item.corners.isFullImage()) {
            val warped = perspectiveWarp(bmp, item.corners)
            if (warped !== bmp) bmp.recycle()
            bmp = warped
        }

        // 3. Optional 2x Upscale Boost for tiny blurry WhatsApp images
        if (item.upscaleBoost && maxOf(bmp.width, bmp.height) < 1500) {
            val scale = (1800f / maxOf(bmp.width, bmp.height)).coerceIn(1.3f, 2.0f)
            val up = Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).roundToInt(),
                (bmp.height * scale).roundToInt(),
                true
            )
            if (up !== bmp) bmp.recycle()
            bmp = up
        }

        // 4. Filter + Brightness / Contrast
        val filtered = applyColorEnhancement(bmp, item.filter, item.brightness, item.contrast)
        if (filtered !== bmp) bmp.recycle()
        bmp = filtered

        // 5. Crisp Unsharp / Sharpen pass (auto light sharpen on Magic Clean & Upscale)
        val effectiveSharpness = when {
            item.sharpness > 0.05f -> item.sharpness
            item.filter == PhotoFilter.MAGIC_CLEAN || item.upscaleBoost -> 0.45f
            else -> 0f
        }
        if (effectiveSharpness > 0.05f) {
            val sharp = applySharpen(bmp, effectiveSharpness)
            if (sharp !== bmp) bmp.recycle()
            bmp = sharp
        }

        return bmp
    }

    private fun perspectiveWarp(src: Bitmap, c: QuadCorners): Bitmap {
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        val srcPts = floatArrayOf(
            c.tlX * w, c.tlY * h,
            c.trX * w, c.trY * h,
            c.brX * w, c.brY * h,
            c.blX * w, c.blY * h
        )
        val topW = hypot((srcPts[2] - srcPts[0]).toDouble(), (srcPts[3] - srcPts[1]).toDouble())
        val botW = hypot((srcPts[4] - srcPts[6]).toDouble(), (srcPts[5] - srcPts[7]).toDouble())
        val leftH = hypot((srcPts[6] - srcPts[0]).toDouble(), (srcPts[7] - srcPts[1]).toDouble())
        val rightH = hypot((srcPts[4] - srcPts[2]).toDouble(), (srcPts[5] - srcPts[3]).toDouble())
        val dstW = maxOf(topW, botW).toInt().coerceIn(64, 2200)
        val dstH = maxOf(leftH, rightH).toInt().coerceIn(64, 2600)

        val dstPts = floatArrayOf(
            0f, 0f,
            dstW.toFloat(), 0f,
            dstW.toFloat(), dstH.toFloat(),
            0f, dstH.toFloat()
        )
        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
        if (!ok) return src

        val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        out.eraseColor(Color.WHITE)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        return out
    }

    private fun applyColorEnhancement(
        src: Bitmap,
        filter: PhotoFilter,
        brightness: Float,
        contrast: Float
    ): Bitmap {
        if (filter == PhotoFilter.ORIGINAL && brightness == 0f && kotlin.math.abs(contrast - 1f) < 0.01f) {
            return src
        }

        if (filter == PhotoFilter.DOC_BW) {
            return applyDocumentBW(src, brightness)
        }

        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val cm = ColorMatrix()
        when (filter) {
            PhotoFilter.GRAYSCALE -> cm.setSaturation(0f)
            PhotoFilter.MAGIC_CLEAN -> {
                cm.setSaturation(1.08f)
                val c = contrast * 1.28f
                val b = brightness + 16f
                val t = (-0.5f * c + 0.5f) * 255f + b
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, t,
                            0f, c, 0f, 0f, t,
                            0f, 0f, c, 0f, t,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            else -> {
                val c = contrast
                val t = (-0.5f * c + 0.5f) * 255f + brightness
                cm.set(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
        }

        if (filter == PhotoFilter.GRAYSCALE && (brightness != 0f || kotlin.math.abs(contrast - 1f) >= 0.01f)) {
            val c = contrast
            val t = (-0.5f * c + 0.5f) * 255f + brightness
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Clean ink-saving document B&W conversion (adaptive-style contrast boost around paper background).
     */
    private fun applyDocumentBW(src: Bitmap, brightnessOffset: Float): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Compute rough average luminance from a grid sample to auto-handle dark WhatsApp photos
        var lumSum = 0L
        var sampleCount = 0
        val step = maxOf(1, (w * h) / 4000)
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            lumSum += ((p shr 16 and 0xFF) * 77 + (p shr 8 and 0xFF) * 150 + (p and 0xFF) * 29) shr 8
            sampleCount++
            i += step
        }
        val avgLum = if (sampleCount > 0) (lumSum / sampleCount).toInt() else 140
        val threshold = (avgLum * 0.88f - brightnessOffset * 0.6f).coerceIn(75f, 205f)

        for (idx in pixels.indices) {
            val p = pixels[idx]
            val lum = ((p shr 16 and 0xFF) * 77 + (p shr 8 and 0xFF) * 150 + (p and 0xFF) * 29) shr 8
            val v = when {
                lum >= threshold + 16 -> 255
                lum <= threshold - 26 -> 18
                else -> (((lum - (threshold - 26)) / 42f) * 237f + 18f).toInt().coerceIn(0, 255)
            }
            pixels[idx] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Lightweight 3x3 unsharp kernel to sharpen blurry text & WhatsApp ID scans.
     */
    private fun applySharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val srcPx = IntArray(w * h)
        val outPx = IntArray(w * h)
        src.getPixels(srcPx, 0, w, 0, 0, w, h)
        val k = (amount * 0.8f).coerceIn(0.1f, 0.9f)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    outPx[idx] = srcPx[idx]
                    continue
                }
                val c = srcPx[idx]
                val up = srcPx[idx - w]
                val dn = srcPx[idx + w]
                val lf = srcPx[idx - 1]
                val rt = srcPx[idx + 1]

                val r = (((c shr 16 and 0xFF) * (1f + 4f * k)) - k * ((up shr 16 and 0xFF) + (dn shr 16 and 0xFF) + (lf shr 16 and 0xFF) + (rt shr 16 and 0xFF))).toInt().coerceIn(0, 255)
                val g = (((c shr 8 and 0xFF) * (1f + 4f * k)) - k * ((up shr 8 and 0xFF) + (dn shr 8 and 0xFF) + (lf shr 8 and 0xFF) + (rt shr 8 and 0xFF))).toInt().coerceIn(0, 255)
                val b = (((c and 0xFF) * (1f + 4f * k)) - k * ((up and 0xFF) + (dn and 0xFF) + (lf and 0xFF) + (rt and 0xFF))).toInt().coerceIn(0, 255)
                outPx[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Composes all photos onto one or more crisp print-ready A4 / Legal / 4x6 pages.
     */
    fun composePages(
        context: Context,
        items: List<PrintPhotoItem>,
        paperSize: PagePaperSize,
        layout: PageLayoutPreset,
        marginPx: Int = 56,
        spacingPx: Int = 34,
        drawCutBorder: Boolean = true,
        grayscaleAll: Boolean = false,
        previewScale: Float = 1.0f
    ): List<Bitmap> {
        if (items.isEmpty()) return emptyList()

        val pageW = (paperSize.widthPx * previewScale).roundToInt().coerceAtLeast(300)
        val pageH = (paperSize.heightPx * previewScale).roundToInt().coerceAtLeast(400)
        val margin = (marginPx * previewScale).roundToInt()
        val spacing = (spacingPx * previewScale).roundToInt()
        val perPage = layout.slotsPerPage
        val chunks = items.chunked(perPage)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = (2f * previewScale).coerceAtLeast(1f)
        }
        val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            if (grayscaleAll) {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            }
        }

        val slotMaxDim = (maxOf(pageW, pageH) / maxOf(layout.cols, 1)).coerceIn(400, 1800)

        return chunks.map { pageItems ->
            val pageBmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
            pageBmp.eraseColor(Color.WHITE)
            val canvas = Canvas(pageBmp)

            val availW = (pageW - margin * 2 - spacing * (layout.cols - 1)).coerceAtLeast(50)
            val availH = (pageH - margin * 2 - spacing * (layout.rows - 1)).coerceAtLeast(50)
            val cellW = availW.toFloat() / layout.cols
            val cellH = availH.toFloat() / layout.rows

            pageItems.forEachIndexed { idx, photoItem ->
                val col = idx % layout.cols
                val row = idx / layout.cols
                val left = margin + col * (cellW + spacing)
                val top = margin + row * (cellH + spacing)

                val targetRect = if (layout.isIdCardPreset) {
                    // Authentic Aadhaar/PAN card proportion (~85.6mm x 54mm -> ratio 1.586) centered nicely!
                    val cardW = (pageW * 0.62f).coerceAtMost(cellW * 0.92f)
                    val cardH = cardW / 1.586f
                    val cl = left + (cellW - cardW) / 2f
                    val ct = top + (cellH - cardH) / 2f
                    RectF(cl, ct, cl + cardW, ct + cardH)
                } else {
                    RectF(left, top, left + cellW, top + cellH)
                }

                val processed = processPhoto(context, photoItem, maxDim = slotMaxDim)
                if (processed != null) {
                    val drawRect = fitCenterRect(processed.width.toFloat(), processed.height.toFloat(), targetRect)
                    canvas.drawBitmap(processed, null, drawRect, imgPaint)
                    if (drawCutBorder) {
                        canvas.drawRect(drawRect, borderPaint)
                    }
                    processed.recycle()
                }
            }
            pageBmp
        }
    }

    private fun fitCenterRect(srcW: Float, srcH: Float, bounds: RectF): RectF {
        val scale = minOf(bounds.width() / srcW, bounds.height() / srcH)
        val dw = srcW * scale
        val dh = srcH * scale
        val left = bounds.left + (bounds.width() - dw) / 2f
        val top = bounds.top + (bounds.height() - dh) / 2f
        return RectF(left, top, left + dw, top + dh)
    }
}
