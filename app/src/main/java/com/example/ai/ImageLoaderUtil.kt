package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

private const val TAG = "ImageLoaderUtil"
private const val MAX_IMAGE_DIM = 1024

data class PreparedImage(
    val bitmap: Bitmap,
    val persistedPath: String
)

object ImageLoaderUtil {

    suspend fun loadAndCacheImage(context: Context, uri: Uri): PreparedImage? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                var sampleSize = 1
                val maxSide = max(bounds.outWidth, bounds.outHeight)
                while (maxSide / sampleSize > MAX_IMAGE_DIM) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val dir = File(context.filesDir, "attachments").apply { mkdirs() }
                val outFile = File(dir, "img_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }

                PreparedImage(bitmap = decoded, persistedPath = outFile.absolutePath)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode picked image", e)
                null
            }
        }

    suspend fun loadBitmapFromPath(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load cached bitmap from $path", e)
            null
        }
    }
}
