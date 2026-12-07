package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageEncodingUtil {

  suspend fun copyPickerImageToLocalFile(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
      try {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val outFile = File(dir, "attach_${UUID.randomUUID()}.jpg")
        val bitmap = decodeScaledBitmap(context, uri, 1280) ?: return@withContext null
        outFile.outputStream().use { stream ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, 86, stream)
        }
        bitmap.recycle()
        outFile.absolutePath
      } catch (_: Exception) {
        null
      }
    }

  suspend fun encodeLocalFileToDataUrl(path: String): String? =
    withContext(Dispatchers.IO) {
      try {
        val file = File(path)
        if (!file.exists()) return@withContext null
        val bitmap = BitmapFactory.decodeFile(path) ?: return@withContext null
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        bitmap.recycle()
        val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$encoded"
      } catch (_: Exception) {
        null
      }
    }

  private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, boundsOpts)
    }
    val width = boundsOpts.outWidth
    val height = boundsOpts.outHeight
    if (width <= 0 || height <= 0) return null

    var sampleSize = 1
    while (width / sampleSize > maxDim * 2 || height / sampleSize > maxDim * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded =
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return null

    val largest = maxOf(decoded.width, decoded.height)
    if (largest <= maxDim) return decoded
    val scale = maxDim.toFloat() / largest.toFloat()
    val scaledW = (decoded.width * scale).toInt().coerceAtLeast(1)
    val scaledH = (decoded.height * scale).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
    if (scaled != decoded) decoded.recycle()
    return scaled
  }
}
