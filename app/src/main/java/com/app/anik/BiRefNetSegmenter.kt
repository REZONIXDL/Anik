package com.app.anik

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp

/**
 * موتور پیش‌فرض جداسازی (v3.9): BiRefNet-Lite — جانشین Silueta.
 *
 * چرا BiRefNet-Lite به‌جای Silueta:
 *  - یک نسل جدیدتر از U²-Net است (ستون فقرات Swin-Tiny)؛ لبه‌ها واضح‌تر و
 *    تمیزترند — مستندات rembg می‌گویند خروجی u2net/silueta «لبه‌های سفت و
 *    بلوکی» دارد.
 *  - ورودی ۵۱۲×۵۱۲ ثابت (برای جلوگیری از OOM موبایل) و خروجی logits با
 *    sigmoid — قرارداد مستند و تست‌شده با onnxruntime روی عکس واقعی کفش.
 *  - لایسنس MIT برای وزن‌ها (مخزن vikasghodke/bg-remover-512 و upstream
 *    ZhengPeng7/BiRefNet_lite) — تجاری آزاد.
 *
 * دو نکته مهم (در CHANGES-v3.9.0-fa.md هم آمده):
 *  - اندازه واقعی فایل ۱۶۳ مگابایت است، نه ~۵۰ مگابایتی که README مخزن
 *    ادعا می‌کند (تاییدشده با دانلود و SHA-256)؛ دانلود پیش‌فرض حالا
 *    تقریباً هم‌اندازه ORMBG است.
 *  - داده آموزشی شامل DIS5K با شرایط تحقیقاتی غیرتجاری است، هرچند
 *    وزن‌ها MIT هستند — پیش از انتشار عمومی بررسی شود.
 *  - تست حافظه روی گوشی هنوز انجام نشده: در سندباکس (۶ گیگ رم) پیک
 *    حافظه هنگام TTA حدود ۳٫۳ گیگ بود؛ روی گوشی رضا باید تست شود.
 *
 * مدل داخل APK نیست؛ کاربر یک بار از داخل اپ دانلودش می‌کند و بعد
 * کاملاً آفلاین است. دانلود اول از ریلیز گیت‌هاب خود پروژه است (در
 * ایران در دسترس)، بعد Hugging Face. تا وقتی دانلود نشده، U2NetP
 * داخل APK جایگزین است.
 *
 * قرارداد مدل (تاییدشده با اجرای واقعی onnxruntime):
 *  - ورودی: float32 ‏[1,3,512,512] ‏NCHW ‏RGB؛ ‏/255 بعد (x-mean)/std با
 *    میانگین/انحراف ImageNet (نام ورودی: input_image).
 *  - خروجی: float32 ‏[1,1,512,512] ‏logits خام (نام خروجی: output_image)؛
 *    با sigmoid به آلفا تبدیل می‌شود (خروجی کالیبره نیست — بدون sigmoid
 *    ماسک صفر می‌شود؛ تست شده).
 *  - خروجی sigmoid مستقیم به آلفا تبدیل می‌شود (بدون min-max — کشش
 *    min-max یک پیکسل نویزی را به کل ماسک سرایت می‌داد).
 */
object BiRefNetSegmenter {

    const val MODEL_FILE = "birefnet-lite.onnx"
    const val MODEL_SIZE = 170857462L
    const val MODEL_SHA256 = "321034bcba89431615c1cdd840dfe79a21e9eb83a0f17c4e48d1ebea283fda28"
    val MODEL_URLS = listOf(
        "https://github.com/REZONIXDL/Anik/releases/download/models-v3.5.0/birefnet-lite.onnx",
        "https://huggingface.co/vikasghodke/bg-remover-512/resolve/main/onnx/model_quantized.onnx"
    )
    private const val SIZE = 512

    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    @Volatile private var appContext: Context? = null
    @Volatile private var session: OrtSession? = null
    @Volatile private var inputName: String? = null
    @Volatile private var failed = false
    private val lock = Any()
    private var env: OrtEnvironment? = null

    fun init(context: Context) { appContext = context.applicationContext }

    fun available(): Boolean = ensureLoaded() != null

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
                val inOk = shape != null && shape.size == 4 && shape[1] == 3L && shape[2] == 512L && shape[3] == 512L
                val outOk = outShape != null && outShape.size == 4 && outShape[1] == 1L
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

    /** خروجی: آلفای ۰..۲۵۵ هم‌اندازه مربع کاری، یا null. (v3.5: میانگین‌گیری آینه‌ای TTA) */
    fun segment(sq: Bitmap): IntArray? {
        if (sq.isRecycled || sq.width <= 0 || sq.height <= 0) return null
        val a = segmentOnce(sq) ?: return null
        val w = sq.width; val h = sq.height
        val m = android.graphics.Matrix().apply { preScale(-1f, 1f) }
        val flipped = try { Bitmap.createBitmap(sq, 0, 0, w, h, m, true) } catch (_: Throwable) { return a }
        val b = try { segmentOnce(flipped) } catch (_: Throwable) { null }
            finally { try { if (flipped !== sq) flipped.recycle() } catch (_: Throwable) { } }
            ?: return a
        return IntArray(w * h) { i ->
            val y = i / w; val x = i % w
            (a[i] + b[y * w + (w - 1 - x)]) / 2
        }
    }

    private fun segmentOnce(sq: Bitmap): IntArray? {
        if (sq.isRecycled) return null
        val w = sq.width; val h = sq.height
        if (w <= 0 || h <= 0) return null
        return try {
            // v3.5: نشست (session) و نام ورودی هم داخل همین قفل خوانده می‌شوند؛
            // قبلاً بیرون از قفل گرفته می‌شدند و remove/reset می‌توانست وسط اجرا
            // نشست را ببندد یا inputName را null کند (کرش هنگام عوض کردن مدل).
            synchronized(lock) {
                val s = ensureLoaded() ?: return null
                val e = env ?: return null
                val name = inputName ?: return null
                val small = Bitmap.createScaledBitmap(sq, SIZE, SIZE, true)
                val px = IntArray(SIZE * SIZE)
                small.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
                if (small !== sq) small.recycle()
                val n = SIZE * SIZE
                val bb = ByteBuffer.allocateDirect(n * 3 * 4).order(ByteOrder.nativeOrder())
                val fb = bb.asFloatBuffer()
                val plane = FloatArray(n)
                for (c in 0 until 3) {
                    val shift = 16 - 8 * c
                    for (i in 0 until n) {
                        val v = ((px[i] shr shift) and 0xFF) / 255f
                        plane[i] = (v - MEAN[c]) / STD[c]
                    }
                    fb.put(plane)
                }
                fb.rewind()
                OnnxTensor.createTensor(e, fb, longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())).use { t ->
                    s.run(mapOf(name to t)).use { res ->
                        val out = res[0] as OnnxTensor
                        val floats = FloatArray(n)
                        out.floatBuffer.get(floats)
                        postprocess(floats, w, h)
                    }
                }
            }
        } catch (_: Throwable) { null }
    }

    /** سیگموید پایدار روی logits خام؛ بعد مستقیم به آلفا، بدون min-max. */
    private fun sigmoid(x: Float): Float =
        if (x >= 0f) (1f / (1f + exp(-x.toDouble()).toFloat()))
        else (exp(x.toDouble()).toFloat() / (1f + exp(x.toDouble()).toFloat()))

    /** خروجی sigmoid مستقیم به آلفا؛ بدون min-max (خروجی کالیبره است). */
    private fun postprocess(floats: FloatArray, w: Int, h: Int): IntArray? {
        val gray = IntArray(SIZE * SIZE)
        for (i in floats.indices) {
            val v = (sigmoid(floats[i]) * 255f).toInt().coerceIn(0, 255)
            gray[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val m = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        m.setPixels(gray, 0, SIZE, 0, 0, SIZE, SIZE)
        val big = Bitmap.createScaledBitmap(m, w, h, true)
        if (big !== m) m.recycle()
        val p = IntArray(w * h)
        big.getPixels(p, 0, w, 0, 0, w, h)
        big.recycle()
        val alpha = IntArray(w * h) { (p[it] shr 16) and 0xFF }
        var fg = 0
        for (a in alpha) if (a > 127) fg++
        val frac = fg.toFloat() / alpha.size
        if (frac < 0.01f || frac > 0.98f) return null
        return alpha
    }

    fun close() {
        synchronized(lock) { try { session?.close() } catch (_: Throwable) {}; session = null }
    }
}
