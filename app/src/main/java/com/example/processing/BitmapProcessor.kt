package com.example.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BitmapProcessor {

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1400): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDim) {
                        val ratio = maxDim.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                while (longest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }?.let { decoded ->
                    scaleDownIfNeeded(decoded, maxDim)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    fun applyAdjustments(
        source: Bitmap,
        adjustments: EditAdjustments,
        maxOutputDim: Int = 1400
    ): Bitmap {
        val cropped = cropToPreset(source, adjustments.cropPreset)
        val scaled = scaleDownIfNeeded(cropped, maxOutputDim)

        val output = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val cm = buildColorMatrix(adjustments)
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(scaled, 0f, 0f, paint)

        return if (adjustments.sharpness > 0.05f) {
            applyFastSharpen(output, adjustments.sharpness)
        } else {
            output
        }
    }

    private fun cropToPreset(source: Bitmap, preset: CropPreset): Bitmap {
        val targetRatio = preset.aspectRatio ?: return source
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 1 || srcH <= 1) return source
        val currentRatio = srcW.toFloat() / srcH.toFloat()

        val (cropW, cropH) = if (currentRatio > targetRatio) {
            val newW = (srcH * targetRatio).roundToInt().coerceIn(1, srcW)
            newW to srcH
        } else {
            val newH = (srcW / targetRatio).roundToInt().coerceIn(1, srcH)
            srcW to newH
        }

        val left = ((srcW - cropW) / 2f).roundToInt().coerceIn(0, srcW - cropW)
        // Bias vertical crop slightly upward for portrait presets so heads are preserved
        val verticalBias = if (preset == CropPreset.NID_CARD) 0.5f else 0.30f
        val top = ((srcH - cropH) * verticalBias).roundToInt().coerceIn(0, srcH - cropH)

        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    private fun buildColorMatrix(adj: EditAdjustments): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satMatrix = ColorMatrix()
        satMatrix.setSaturation(adj.saturation)
        result.postConcat(satMatrix)

        // 2. Contrast + Brightness + Warmth
        val c = adj.contrast
        val t = (1f - c) * 128f + adj.brightness * 255f
        val rScale = c * (1f + adj.warmth * 0.25f)
        val gScale = c
        val bScale = c * (1f - adj.warmth * 0.25f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                rScale, 0f, 0f, 0f, t,
                0f, gScale, 0f, 0f, t,
                0f, 0f, bScale, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)
        return result
    }

    private fun applyFastSharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 3 || h < 3) return src
        val strength = amount.coerceIn(0f, 1f) * 0.55f
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = pixels[idx]
                val top = pixels[idx - w]
                val bottom = pixels[idx + w]
                val left = pixels[idx - 1]
                val right = pixels[idx + 1]

                val cR = (c shr 16) and 0xFF
                val cG = (c shr 8) and 0xFF
                val cB = c and 0xFF

                val avgR = (((top shr 16) and 0xFF) + ((bottom shr 16) and 0xFF) +
                    ((left shr 16) and 0xFF) + ((right shr 16) and 0xFF)) shr 2
                val avgG = (((top shr 8) and 0xFF) + ((bottom shr 8) and 0xFF) +
                    ((left shr 8) and 0xFF) + ((right shr 8) and 0xFF)) shr 2
                val avgB = ((top and 0xFF) + (bottom and 0xFF) +
                    (left and 0xFF) + (right and 0xFF)) shr 2

                val nR = (cR + ((cR - avgR) * strength)).roundToInt().coerceIn(0, 255)
                val nG = (cG + ((cG - avgG) * strength)).roundToInt().coerceIn(0, 255)
                val nB = (cB + ((cB - avgB) * strength)).roundToInt().coerceIn(0, 255)
                out[idx] = (c and 0xFF000000.toInt()) or (nR shl 16) or (nG shl 8) or nB
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    fun composeA4Sheet(
        photos: List<Bitmap>,
        mode: A4LayoutMode,
        copiesPerPhoto: Int,
        showCutGuides: Boolean,
        highRes: Boolean = false
    ): Bitmap {
        // A4 ratio 210mm x 297mm -> preview 1240x1754, print 2480x3508 (300 DPI)
        val sheetW = if (highRes) 2480 else 1240
        val sheetH = if (highRes) 3508 else 1754
        val pxPerMm = sheetW / 210f

        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)

        if (photos.isEmpty()) return sheet

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = max(1f, pxPerMm * 0.25f)
        }
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = max(1f, pxPerMm * 0.22f)
            pathEffect = DashPathEffect(floatArrayOf(pxPerMm * 1.5f, pxPerMm * 1.2f), 0f)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (mode) {
            A4LayoutMode.PASSPORT_GRID, A4LayoutMode.STAMP_GRID -> {
                val cellWMm = if (mode == A4LayoutMode.PASSPORT_GRID) 35f else 20f
                val cellHMm = if (mode == A4LayoutMode.PASSPORT_GRID) 45f else 25f
                val gapMm = 3.5f
                val marginMm = 10f

                val cellW = cellWMm * pxPerMm
                val cellH = cellHMm * pxPerMm
                val gap = gapMm * pxPerMm
                val margin = marginMm * pxPerMm

                val cols = ((sheetW - 2 * margin + gap) / (cellW + gap)).toInt().coerceAtLeast(1)
                val maxRows = ((sheetH - 2 * margin + gap) / (cellH + gap)).toInt().coerceAtLeast(1)
                val maxSlots = cols * maxRows

                val expanded = buildList {
                    for (photo in photos) {
                        repeat(copiesPerPhoto.coerceIn(1, 30)) {
                            if (size < maxSlots) add(photo)
                        }
                    }
                }

                val usedWidth = cols * cellW + (cols - 1) * gap
                val startX = (sheetW - usedWidth) / 2f
                val startY = margin

                expanded.forEachIndexed { index, bmp ->
                    val r = index / cols
                    val c = index % cols
                    val left = startX + c * (cellW + gap)
                    val top = startY + r * (cellH + gap)
                    val dest = RectF(left, top, left + cellW, top + cellH)
                    drawCenterCropped(canvas, bmp, dest, bitmapPaint)
                    canvas.drawRect(dest, borderPaint)
                    if (showCutGuides) {
                        val inset = pxPerMm * 0.8f
                        canvas.drawRect(
                            left - inset,
                            top - inset,
                            left + cellW + inset,
                            top + cellH + inset,
                            guidePaint
                        )
                    }
                }
            }

            A4LayoutMode.NID_FRONT_BACK -> {
                // Standard NID size 85.6mm x 54mm (scaled slightly up 1.15x for comfortable studio print clarity)
                val cardWMm = 92f
                val cardHMm = 58f
                val cardW = cardWMm * pxPerMm
                val cardH = cardHMm * pxPerMm
                val startX = (sheetW - cardW) / 2f
                val firstTop = 28f * pxPerMm
                val spacing = 16f * pxPerMm

                val slots = listOfNotNull(
                    photos.getOrNull(0),
                    photos.getOrNull(1) ?: photos.getOrNull(0)
                )

                slots.forEachIndexed { idx, bmp ->
                    val top = firstTop + idx * (cardH + spacing)
                    val dest = RectF(startX, top, startX + cardW, top + cardH)
                    drawCenterCropped(canvas, bmp, dest, bitmapPaint)
                    canvas.drawRect(dest, borderPaint)
                    if (showCutGuides) {
                        val pad = pxPerMm * 1.5f
                        canvas.drawRect(
                            startX - pad,
                            top - pad,
                            startX + cardW + pad,
                            top + cardH + pad,
                            guidePaint
                        )
                    }
                }
            }
        }

        return sheet
    }

    private fun drawCenterCropped(canvas: Canvas, src: Bitmap, dest: RectF, paint: Paint) {
        val destRatio = dest.width() / dest.height()
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val srcRect = if (srcRatio > destRatio) {
            val cropW = (src.height * destRatio).roundToInt().coerceIn(1, src.width)
            val left = (src.width - cropW) / 2
            Rect(left, 0, left + cropW, src.height)
        } else {
            val cropH = (src.width / destRatio).roundToInt().coerceIn(1, src.height)
            val top = ((src.height - cropH) * 0.3f).roundToInt().coerceIn(0, src.height - cropH)
            Rect(0, top, src.width, top + cropH)
        }
        canvas.drawBitmap(src, srcRect, dest, paint)
    }

    fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "StudioSync"
    ): Result<String> {
        return try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val fileName = "${prefix}_$timestamp.jpg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/StudioSync"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Failed to create MediaStore entry."))
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                } ?: return Result.failure(IllegalStateException("Failed to open gallery output stream."))

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "StudioSync"
                )
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
            }
            Result.success(fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun printA4Bitmap(context: Context, a4Bitmap: Bitmap, jobName: String = "StudioSync A4 Sheet") {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                val pdf = PdfDocument()
                try {
                    // A4 in 72dpi PostScript points: 595 x 842
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                    val page = pdf.startPage(pageInfo)
                    val destRect = RectF(0f, 0f, pageInfo.pageWidth.toFloat(), pageInfo.pageHeight.toFloat())
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    page.canvas.drawBitmap(a4Bitmap, null, destRect, paint)
                    pdf.finishPage(page)

                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                        return
                    }
                    destination?.fileDescriptor?.let { fd ->
                        FileOutputStream(fd).use { out ->
                            pdf.writeTo(out)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                } finally {
                    pdf.close()
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
