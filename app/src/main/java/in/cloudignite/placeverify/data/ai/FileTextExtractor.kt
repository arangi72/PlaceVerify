package `in`.cloudignite.placeverify.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

object FileTextExtractor {
    const val MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
    const val MAX_TEXT_LENGTH = 20_000
    private const val MAX_IMAGE_DIMENSION = 1600

    /**
     * Decodes, fixes EXIF orientation, downscales so longest side <= 1600px,
     * and compresses to JPEG (quality 85) to return a clean Bitmap for Gemini inline data.
     */
    fun loadAndDownscaleBitmap(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) {
            throw IllegalArgumentException("Could not decode image dimensions.")
        }

        var sampleSize = 1
        while (max(srcWidth / sampleSize, srcHeight / sampleSize) > MAX_IMAGE_DIMENSION * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalArgumentException("Unable to read image file.")

        val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
            try {
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } catch (_: Exception) {
                0f
            }
        } ?: 0f

        val longestSide = max(rawBitmap.width, rawBitmap.height)
        val scale = if (longestSide > MAX_IMAGE_DIMENSION) {
            MAX_IMAGE_DIMENSION.toFloat() / longestSide.toFloat()
        } else {
            1f
        }

        val transformedBitmap = if (rotationDegrees != 0f || scale < 1f) {
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rotationDegrees != 0f) postRotate(rotationDegrees)
            }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        } else {
            rawBitmap
        }

        // Compress to JPEG quality 85 and decode back to ensure compact payload
        val jpegOut = ByteArrayOutputStream()
        transformedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, jpegOut)
        val jpegBytes = jpegOut.toByteArray()
        return BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) ?: transformedBitmap
    }

    fun readPdfBytes(context: Context, uri: Uri): ByteArray {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Unable to read PDF file.")
        if (bytes.isEmpty()) {
            throw IllegalArgumentException("Selected PDF file is empty.")
        }
        if (bytes.size > MAX_FILE_SIZE_BYTES) {
            throw IllegalArgumentException("PDF exceeds the 10 MB size limit.")
        }
        return bytes
    }

    /**
     * Extracts plain text from a .docx archive by reading word/document.xml using ZipInputStream and XmlPullParser.
     */
    fun extractDocxText(context: Context, uri: Uri): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { rawStream ->
            ZipInputStream(rawStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val parser = Xml.newPullParser()
                        parser.setInput(zip, "UTF-8")
                        var eventType = parser.eventType
                        while (eventType != XmlPullParser.END_DOCUMENT) {
                            when (eventType) {
                                XmlPullParser.START_TAG -> {
                                    if (parser.name == "t") {
                                        val text = parser.nextText()
                                        if (!text.isNullOrEmpty()) {
                                            sb.append(text)
                                        }
                                    } else if (parser.name == "tab") {
                                        sb.append("\t")
                                    } else if (parser.name == "br") {
                                        sb.append("\n")
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    if (parser.name == "p" || parser.name == "tr") {
                                        sb.append("\n")
                                    }
                                }
                            }
                            if (sb.length >= MAX_TEXT_LENGTH) break
                            eventType = parser.next()
                        }
                        break
                    }
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalArgumentException("Unable to open DOCX document.")

        val extracted = sb.toString().trim().take(MAX_TEXT_LENGTH)
        if (extracted.isBlank()) {
            throw IllegalArgumentException("No readable text found inside the DOCX file.")
        }
        return extracted
    }

    fun readPlainText(context: Context, uri: Uri): String {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        }?.trim()?.take(MAX_TEXT_LENGTH)
            ?: throw IllegalArgumentException("Unable to read text file.")

        if (text.isBlank()) {
            throw IllegalArgumentException("The selected text file is empty.")
        }
        return text
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            "${kb.roundToInt().coerceAtLeast(1)} KB"
        } else {
            String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
        }
    }
}
