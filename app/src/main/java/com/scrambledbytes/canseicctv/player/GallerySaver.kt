package com.scrambledbytes.canseicctv.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream

object GallerySaver {

    data class SaveResult(val saved: Boolean, val location: String)

    fun saveSnapshot(context: Context, bitmap: Bitmap, baseName: String): SaveResult {
        val fileName = "$baseName.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Cansei CCTV")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull()
            if (uri != null) {
                val ok = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    } ?: false
                }.getOrDefault(false)
                if (ok) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    runCatching { resolver.update(uri, values, null, null) }
                    return SaveResult(true, "Pictures/Cansei CCTV")
                }
                runCatching { resolver.delete(uri, null, null) }
            }
        }
        // Fallback (and pre-Android 10 path): app-specific pictures folder needs no permission.
        return runCatching {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Cansei CCTV")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            SaveResult(true, "app storage/Pictures/Cansei CCTV")
        }.getOrDefault(SaveResult(false, ""))
    }
}
