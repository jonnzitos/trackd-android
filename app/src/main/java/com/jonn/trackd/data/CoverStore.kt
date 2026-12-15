package com.jonn.trackd.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Covers are stored as 3:4 portrait PNGs with rounded corners (384x512), so the
 * same bitmap looks right in the app, in the widget and in the live preview.
 * All bitmap work is synchronous and must run on the IO thread.
 */
class CoverStore(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val coversDir = File(appContext.filesDir, "covers").apply { mkdirs() }

    fun saveFromUri(itemId: Long, uri: Uri): String? {
        val source = decodeSource(uri, 1024) ?: return null
        val fileName = fileNameFor(itemId)
        return try {
            val cover = renderCover(source, STORED_WIDTH, STORED_HEIGHT)
            val target = File(coversDir, fileName)
            val temp = File(coversDir, "$fileName.tmp")
            FileOutputStream(temp).use { out ->
                if (!cover.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IllegalStateException("PNG")
            }
            cover.recycle()
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            evict(fileName)
            fileName
        } catch (_: Throwable) {
            null
        } finally {
            source.recycle()
        }
    }

    /** Decodes a picked image for the form preview. */
    fun previewFromUri(uri: Uri): Bitmap? {
        val source = decodeSource(uri, 768) ?: return null
        return try {
            renderCover(source, PREVIEW_WIDTH, PREVIEW_HEIGHT)
        } finally {
            source.recycle()
        }
    }

    /** Returns a cover only if it is already in memory. Never touches the disk. */
    fun cachedCover(fileName: String?, width: Int, height: Int): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        return cache.get("$fileName@${width}x$height")
    }

    fun loadCover(fileName: String?, width: Int, height: Int): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        val key = "$fileName@${width}x$height"
        cache.get(key)?.let { return it }
        val file = File(coversDir, fileName)
        if (!file.isFile) return null
        val bitmap = decodeFileScaled(file, width, height) ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    fun placeholder(category: MediaCategory, title: String, width: Int, height: Int): Bitmap {
        val letter = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val key = "ph:${category.name}:$letter:${width}x$height"
        cache.get(key)?.let { return it }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = (0xFF shl 24) or (category.placeholderColor and 0xFFFFFF)
        val radius = width * CORNER_RATIO
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)

        paint.color = 0xFFF8EFEC.toInt()
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = min(width, height) * 0.42f
        val metrics = paint.fontMetrics
        val baseline = height / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(letter, width / 2f, baseline, paint)

        cache.put(key, bitmap)
        return bitmap
    }

    /** Returns the stored cover, or a generated placeholder. Never returns null. */
    fun coverOrPlaceholder(item: MediaItem, width: Int, height: Int): Bitmap {
        return loadCover(item.coverFileName, width, height)
            ?: placeholder(item.category, item.title, width, height)
    }

    fun delete(fileName: String?) {
        if (fileName.isNullOrBlank()) return
        File(coversDir, fileName).delete()
        evict(fileName)
    }

    private fun evict(fileName: String) {
        for (key in cache.snapshot().keys.toList()) {
            if (key.startsWith("$fileName@")) cache.remove(key)
        }
    }

    private fun renderCover(source: Bitmap, outWidth: Int, outHeight: Int): Bitmap {
        val targetRatio = outWidth.toFloat() / outHeight.toFloat()
        val sourceRatio = source.width.toFloat() / source.height.toFloat()
        val src: Rect
        if (sourceRatio > targetRatio) {
            val cropWidth = (source.height * targetRatio).roundToInt().coerceAtLeast(1)
            val left = (source.width - cropWidth) / 2
            src = Rect(left, 0, left + cropWidth, source.height)
        } else {
            val cropHeight = (source.width / targetRatio).roundToInt().coerceAtLeast(1)
            val top = (source.height - cropHeight) / 2
            src = Rect(0, top, source.width, top + cropHeight)
        }

        val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val radius = outWidth * CORNER_RATIO
        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat()), radius, radius, Path.Direction.CW)
        }
        canvas.clipPath(clip)
        canvas.drawBitmap(source, src, Rect(0, 0, outWidth, outHeight), paint)
        return output
    }

    private fun decodeFileScaled(file: File, width: Int, height: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        if (decoded.width == width && decoded.height == height) return decoded
        val scaled = Bitmap.createScaledBitmap(decoded, width, height, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun decodeSource(uri: Uri, maxEdge: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val scale = min(1f, maxEdge.toFloat() / max(width, height).toFloat())
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                decodeLegacy(uri, maxEdge)
            }
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun decodeLegacy(uri: Uri, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = android.graphics.Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
                bitmap = rotated
            }
        }
        return bitmap
    }

    companion object {
        const val STORED_WIDTH = 384
        const val STORED_HEIGHT = 512
        const val PREVIEW_WIDTH = 288
        const val PREVIEW_HEIGHT = 384
        private const val CORNER_RATIO = 0.12f

        fun fileNameFor(itemId: Long): String = "cover_$itemId.png"

        private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
    }
}
