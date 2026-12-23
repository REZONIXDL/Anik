package com.app.anik

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlin.math.max

/** عدد لاتین را به رقم فارسی تبدیل می‌کند (برای نمایش درصد و اندازه‌ها در UI فارسی). */
fun Int.toFaDigits(): String = toString().map { c ->
    if (c in '0'..'9') ('۰' + (c - '0')) else c
}.joinToString("")

fun Float.toFaPercent(): String = (this * 100).toInt().coerceIn(0, 100).toFaDigits()

object BitmapUtils {
    fun decode(ctx: Context, uri: Uri): Bitmap? = open(ctx) { ctx.contentResolver.openInputStream(uri) }

    fun decodeAsset(ctx: Context, path: String, maxSide: Int = 2400): Bitmap? = open(ctx, maxSide) { ctx.assets.open(path) }

    private fun open(ctx: Context, maxSide: Int = 2400, stream: () -> java.io.InputStream?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        stream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val bmp = stream()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val orientation = try {
            stream()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) { ExifInterface.ORIENTATION_NORMAL }
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            // ۵ و ۷: چرخش + آینه (عکس‌های آیفون/بعضی گوشی‌ها) — بدون این‌ها عکس کج می‌افتاد
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bmp
        }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (rotated !== bmp) bmp.recycle()
        return rotated
    }
}

object Share {
    // ذخیره در گالری (v3.9.1 — فرمت انتخابی: PNG یا JPG؛ با JPG کیفیت ۹۲
    // و پسوند .jpg؛ فرمت JPG فقط وقتی استفاده می‌شود که شفافیت خاموش باشد
    // — خود ViewModel با effectiveFormat این را تضمین می‌کند).
    fun saveToGallery(ctx: Context, bitmap: Bitmap, format: String = "PNG"): String {
        val jpg = format == "JPG"
        val name = "Anik_Product_${System.currentTimeMillis()}." + if (jpg) "jpg" else "png"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (jpg) "image/jpeg" else "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Anik")
            // IS_PENDING: تا نوشتن کامل نشود، گالری فایل نیمه‌کاره را نشان نمی‌دهد
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("save failed")
        try {
            val out = ctx.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("save failed")
            out.use {
                bitmap.compress(
                    if (jpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG,
                    if (jpg) 92 else 100, it
                )
            }
        } catch (e: Throwable) {
            runCatching { ctx.contentResolver.delete(uri, null, null) }
            throw e
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        ctx.contentResolver.update(uri, values, null, null)
        return name
    }

    fun copy(ctx: Context, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Anik", text))
    }
}
