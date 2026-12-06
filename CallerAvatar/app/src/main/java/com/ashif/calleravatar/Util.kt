package com.ashif.calleravatar

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object Util {

    fun dp(c: Context, v: Float): Float = v * c.resources.displayMetrics.density

    fun photoFile(c: Context, name: String): File = File(c.filesDir, name)

    fun loadPhoto(c: Context, name: String?): Bitmap? {
        if (name.isNullOrEmpty()) return null
        val f = photoFile(c, name)
        if (!f.exists()) return null
        return try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var scale = 1
            val big = maxOf(bounds.outWidth, bounds.outHeight)
            while (big / scale > 900) scale *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = scale
            BitmapFactory.decodeFile(f.absolutePath, o)
        } catch (e: Exception) {
            null
        }
    }

    fun importPhoto(c: Context, cr: ContentResolver, uri: Uri, id: String): String? {
        return try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var scale = 1
            val big = maxOf(bounds.outWidth, bounds.outHeight)
            while (big / scale > 1200) scale *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = scale
            val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                ?: return null
            val name = "face_" + id + ".jpg"
            FileOutputStream(photoFile(c, name)).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            name
        } catch (e: Exception) {
            null
        }
    }

    fun importFullPhoto(c: Context, cr: ContentResolver, uri: Uri, id: String): String? {
        return try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var scale = 1
            val big = maxOf(bounds.outWidth, bounds.outHeight)
            while (big / scale > 1100) scale *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = scale
            o.inPreferredConfig = Bitmap.Config.ARGB_8888
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                ?: return null
            val cut = AutoRig.cutout(raw)
            val name = "body_" + id + ".png"
            FileOutputStream(photoFile(c, name)).use { out ->
                cut.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            name
        } catch (e: Exception) {
            null
        }
    }

    fun initials(name: String?): String {
        val n = name?.trim() ?: ""
        if (n.isEmpty()) return "?"
        val parts = n.split(" ").filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            (parts[0].take(1) + parts[1].take(1)).uppercase()
        } else {
            parts[0].take(2).uppercase()
        }
    }
}
