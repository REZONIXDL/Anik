package com.app.anik

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * افزایش کیفیت با هوش مصنوعی (v3.9.2 — جدید): Real-ESRGAN general-x4v3
 * با قدرت نویزگیری ۰٫۵ (dn0.5) — همان مدلی که در بازبینی دسامبر ۲۰۲۶ هنوز
 * در بررسی‌های ۲۰۲۶ توصیه می‌شود؛ مدل‌های جدیدترِ جامعه (4x UltraSharp V2،
 * ‏4x ClearReality V1، PurePhoto SPAN) لایسنس/کیفیت تاییدشده ندارند و
 * عوض نشدند. BEN3 هم رد شد: چک‌پوینت ۴۶۴ مگابایتی و DINOv3 با لایسنس
 * سفارشی — برای دانلود درون‌برنامه‌ای مناسب نیست.
 *
 * چرا این مدل، و چرا فقط دانلودی:
 *  - شبکه کوچک SRVGGNetCompact (۱٫۲ میلیون پارامتر)؛ فایل فقط ۵ مگابایت
 *    است و لایسنس BSD-3-Clause دارد — تجاری آزاد.
 *  - ورودی RGB ‏۰..۱ با ابعاد دلخواه (dynamic H/W)، خروجی ۴ برابر؛ قرارداد
 *    با اجرای واقعی onnxruntime روی عکس کفش تایید شد (ورودی `input`،
 *    خروجی `output`).
 *  - هرگز داخل APK نمی‌آید (حجم اپ ثابت می‌ماند)؛ دانلود از داخل اپ با
 *    همان الگوی BiRefNet/ORMBG: اول ریلیز گیت‌هاب خود پروژه، بعد میرور
 *    Hugging Face؛ اندازه و SHA-256 کامل تایید می‌شوند.
 *
 * استنتاج کاشی‌ای (TILED) — اجباری، نه اختیاری:
 *  - اجرای یک‌تکه روی ۸۰۰×۵۳۳ در سندباکس ۱۰٫۸ ثانیه و پیک ۵۵۱ مگابایت بود؛
 *    روی گوشی همان تصویر می‌تواند OOM بدهد.
 *  - پس تصویر به کاشی‌های ۲۵۶×۲۵۶ با هم‌پوشانی ۱۶ پیکسل تقسیم می‌شود
 *    (گام ۲۴۰) و فقط ناحیه مرکزی هر کاشی (بدون هم‌پوشانی) به خروجی می‌رود؛
 *    در سندباکس روی همان عکس: ۱۲ کاشی، ۲۱٫۱ ثانیه، پیک ۲۷۰ مگابایت، خروجی
 *    دقیقاً ۴ برابر (۳۲۰۰×۲۱۳۲) و بدون درز.
 *  - اگر تصویر از یک کاشی کوچک‌تر باشد، همان یک تکه اجرا می‌شود (حافظه‌اش
 *    ناچیز است).
 *
 * خروجی `upscaleRgb` فقط RGB است (۴ برابر)؛ آلفا را صدا‌زننده جدا نگه
 * می‌دارد و با همان نسبت نمونه‌برداری می‌کند — مدل روی RGB آموزش دیده و
 * آلفا را نمی‌فهمد؛ اگر آلفا داخل ورودی می‌رفت، لبه شفاف خراب می‌شد.
 * روی رشته IO/Default صدا بزن؛ هیچ‌وقت روی رشته اصلی صدا نزن.
 */
object RealEsrganEnhancer {

    const val MODEL_FILE = "realesr-general-x4v3-dn05.onnx"
    const val MODEL_SIZE = 4863218L
    const val MODEL_SHA256 = "90827fb6107cf242a7c6f27009a987a3d2524fbbe5a0373b4248258bfbdf0747"
    val MODEL_URLS = listOf(
        "https://github.com/REZONIXDL/Anik/releases/download/models-v3.5.0/realesr-general-x4v3-dn05.onnx",
        // میرور Hugging Face — فایل «realesr-general-x4v3 dn0.5.onnx» در
        // مخزن Tbs4y/Real-ESRGAN؛ اندازه ۴٬۸۶۳٬۲۱۸ و همین SHA-256 در صفحه
        // مخزن تایید شده‌اند (فاصله در نام فایل با %20 کد شده است).
        "https://huggingface.co/Tbs4y/Real-ESRGAN/resolve/main/realesr-general-x4v3%20dn0.5.onnx"
    )
    private const val TILE = 256
    private const val OVERLAP = 16
    private const val SCALE = 4

    @Volatile private var appContext: Context? = null
    @Volatile private var session: OrtSession? = null
    @Volatile private var inputName: String? = null
    @Volatile private var failed = false
    private val lock = Any()
    private var env: OrtEnvironment? = null

    fun init(context: Context) { appContext = context.applicationContext }

    /** خطای قبلی را پاک کن تا لود دوباره امتحان شود (مثلاً بعد از دانلود دوباره). */
    fun reset() {
        synchronized(lock) {
            failed = false
            try { session?.close() } catch (_: Throwable) { }
            session = null; inputName = null
        }
    }

    private fun ensureLoaded(): OrtSession? {
        session?.let { return it }
        if (failed) return null
        synchronized(lock) {
            session?.let { return it }
            if (failed) return null
            val ctx = appContext ?: return null
            return try {
                val file = prepareModelFile(ctx) ?: run { failed = true; return null }
                val e = OrtEnvironment.getEnvironment().also { env = it }
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(4)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                val s = e.createSession(file.absolutePath, opts)
                val name = s.inputNames.first()
                val shape = (s.inputInfo[name]?.info as? ai.onnxruntime.TensorInfo)?.shape
                val outShape = (s.outputInfo.values.firstOrNull()?.info as? ai.onnxruntime.TensorInfo)?.shape
                val inOk = shape != null && shape.size == 4 && shape[1] == 3L
                val outOk = outShape != null && outShape.size == 4 && outShape[1] == 3L
                if (!inOk || !outOk) {
                    s.close(); failed = true; null
                } else {
                    inputName = name; session = s; s
                }
            } catch (_: Throwable) {
                failed = true; null
            }
        }
    }

    private fun modelFile(ctx: Context) =
        File(File(ctx.filesDir, "models").apply { if (!exists()) mkdirs() }, MODEL_FILE)

    /** فایل فقط وقتی قبول است که اندازه و SHA-256 دقیقاً درست باشد. */
    private fun prepareModelFile(ctx: Context): File? =
        modelFile(ctx).takeIf { it.exists() && it.length() == MODEL_SIZE && ModelDownloader.sha256(it) == MODEL_SHA256 }

    fun isInstalled(ctx: Context): Boolean = prepareModelFile(ctx.applicationContext) != null

    /** دانلود + تایید SHA-256 (با ادامه دانلود و لغو). روی رشته IO صدا بزن. */
    fun download(ctx: Context, onProgress: (Float) -> Unit, isCancelled: () -> Boolean): Boolean {
        val c = ctx.applicationContext
        val ok = ModelDownloader.download(MODEL_URLS, modelFile(c), MODEL_SIZE, MODEL_SHA256, onProgress, isCancelled)
        if (ok) reset()
        return ok
    }

    fun remove(ctx: Context) {
        close(); modelFile(ctx.applicationContext).delete(); File(ctx.filesDir, "models/$MODEL_FILE.part").delete(); failed = false
    }

    /** مبدا کاشی‌ها در یک بُعد: گام stride، آخرین کاشی به لبه چسبیده است. */
    internal fun tileOrigins(n: Int, tile: Int, stride: Int): List<Int> {
        if (n <= tile) return listOf(0)
        val out = ArrayList<Int>()
        var o = 0
        while (o <= n - tile) { out.add(o); o += stride }
        if (out.last() != n - tile) out.add(n - tile)
        return out
    }

    /**
     * بزرگ‌نمایی ۴ برابر RGB با استنتاج کاشی‌ای.
     * @param rgb پیکسل‌های RGB (بیت آلفا نادیده گرفته می‌شود).
     * @return پیکسل‌های ARGB (آلفا ۰xFF) با اندازه 4w در 4h، یا null اگر نشد.
     */
    fun upscaleRgb(rgb: IntArray, w: Int, h: Int): IntArray? {
        if (w <= 0 || h <= 0 || rgb.size != w * h) return null
        return try {
            synchronized(lock) {
                val s = ensureLoaded() ?: return null
                val e = env ?: return null
                val name = inputName ?: return null
                val ow = w * SCALE; val oh = h * SCALE
                val out = IntArray(ow * oh)
                val tileW = min(TILE, w); val tileH = min(TILE, h)
                val xs = tileOrigins(w, tileW, tileW - OVERLAP)
                val ys = tileOrigins(h, tileH, tileH - OVERLAP)
                val half = OVERLAP / 2
                for (oy in ys) for (ox in xs) {
                    val tile = runTile(s, e, name, rgb, w, ox, oy, tileW, tileH) ?: return null
                    // فقط ناحیه مرکزی کاشی (بدون هم‌پوشانی) به خروجی می‌رود؛
                    // در لبه تصویر، لبه کاشی همان لبه تصویر است.
                    val cx0 = if (ox == 0) 0 else half
                    val cy0 = if (oy == 0) 0 else half
                    val cx1 = if (ox + tileW >= w) tileW else tileW - half
                    val cy1 = if (oy + tileH >= h) tileH else tileH - half
                    for (ty in cy0 until cy1) {
                        val srcRow = ty * SCALE
                        val dstRow = (oy + ty) * SCALE
                        for (tx in cx0 until cx1) {
                            val srcBase = srcRow * tileW * SCALE + tx * SCALE
                            val dstBase = dstRow * ow + (ox + tx) * SCALE
                            for (dy in 0 until SCALE) {
                                val sOff = srcBase + dy * tileW * SCALE
                                val dOff = dstBase + dy * ow
                                for (dx in 0 until SCALE) out[dOff + dx] = tile[sOff + dx]
                            }
                        }
                    }
                }
                out
            }
        } catch (_: Throwable) { null }
    }

    /** اجرای یک کاشی: ورودی NCHW ‏float32 ‏۰..۱، خروجی ARGB ‏(tileW*4 × tileH*4). */
    private fun runTile(
        s: OrtSession, e: OrtEnvironment, name: String,
        rgb: IntArray, w: Int, ox: Int, oy: Int, tileW: Int, tileH: Int
    ): IntArray? {
        val n = tileW * tileH
        val bb = ByteBuffer.allocateDirect(n * 3 * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        val plane = FloatArray(n)
        for (c in 0 until 3) {
            val shift = 16 - 8 * c
            for (ty in 0 until tileH) {
                val srcRow = (oy + ty) * w + ox
                for (tx in 0 until tileW) {
                    plane[ty * tileW + tx] = ((rgb[srcRow + tx] shr shift) and 0xFF) / 255f
                }
            }
            fb.put(plane)
        }
        fb.rewind()
        return try {
            OnnxTensor.createTensor(e, fb, longArrayOf(1, 3, tileH.toLong(), tileW.toLong())).use { t ->
                s.run(mapOf(name to t)).use { res ->
                    val out = res[0] as OnnxTensor
                    val floats = FloatArray(n * SCALE * SCALE * 3)
                    out.floatBuffer.get(floats)
                    val ow = tileW * SCALE
                    val oh = tileH * SCALE
                    val px = IntArray(ow * oh)
                    val planeSize = ow * oh
                    for (i in 0 until planeSize) {
                        val r = (floats[i] * 255f).toInt().coerceIn(0, 255)
                        val g = (floats[planeSize + i] * 255f).toInt().coerceIn(0, 255)
                        val b = (floats[planeSize * 2 + i] * 255f).toInt().coerceIn(0, 255)
                        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    px
                }
            }
        } catch (_: Throwable) { null }
    }

    fun close() {
        synchronized(lock) { try { session?.close() } catch (_: Throwable) {}; session = null }
    }
}
