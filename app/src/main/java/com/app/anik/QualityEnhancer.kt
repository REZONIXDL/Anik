package com.app.anik

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * افزایش کیفیت خروجی — مسیر کلاسیک (v3.9.2، جدید).
 *
 * خالص Kotlin، بدون OpenCV و بدون هیچ وابستگی تازه — OpenCV در v3.4 حذف شد
 * چون کتابخانه‌های native آن با صفحه‌های 16KB سازگار نبودند و به‌تنهایی
 * حدود ۵۰ مگابایت به APK اضافه می‌کردند؛ این مسیر همان قانون را نگه می‌دارد:
 * فقط کد، صفر بایت مدل، صفر وابستگی — حجم APK عوض نمی‌شود.
 *
 * چه می‌کند (همان خط‌لوله‌ای که در پیش‌نمایش روی عکس واقعی کفش تایید شد):
 *  ۱. نویزگیری: تاری گاوسی کوچک که ۳۵٪ با اصل ترکیب می‌شود (لبه‌ها می‌مانند).
 *  ۲. وضوح: ماسک unsharp (شعاع ۲، آستانه ۲) — فقط جایی که واقعاً لبه است.
 *  ۳. کنتراست ملایم + کمی اشباع رنگ.
 *  ۴. اگر بزرگ‌نمایی ۲× باشد: بزرگ‌نمایی Lanczos-3 روی RGBA پیش‌ضرب‌شده
 *     (رنگ زیر پیکسل‌های شفاف به لبه سرایت نمی‌کند)، بعد همان سه مرحله بالا
 *     روی تصویر بزرگ‌شده اعمال نمی‌شوند — ترتیب برعکس است: اول بزرگ‌نمایی،
 *     بعد وضوح؛ چون unsharp روی تصویر بزرگ‌شده لبه‌های واقعی را تیز می‌کند،
 *     نه نویزِ بزرگ‌شده را.
 *
 * فقط روی سوژه (برش پیش‌زمینه) صدا زده می‌شود، نه روی کل بوم خروجی —
 * پس‌زمینه (ساده/برند/سایه) دست نمی‌خورد و نویز پس‌زمینه تقویت نمی‌شود.
 * کانال آلفا در همه مرحله‌ها دست‌نخورده می‌ماند (فقط در بزرگ‌نمایی، خودش
 * هم با همان فیلتر Lanczos نمونه‌برداری می‌شود تا لبه نرم بماند).
 *
 * پارامترهای شدت (همان پیش‌نمایش):
 *  - کم: تاری ۰٫۶، unsharp ‏۶۰٪، کنتراست ۱٫۰۲
 *  - متوسط: تاری ۰٫۸، unsharp ‏۱۰۰٪، کنتراست ۱٫۰۵
 *  - زیاد: تاری ۱٫۰، unsharp ‏۱۵۰٪، کنتراست ۱٫۰۸
 */
object QualityEnhancer {

    private fun params(strength: String): Triple<Float, Int, Float> = when (strength) {
        "low" -> Triple(0.6f, 60, 1.02f)
        "high" -> Triple(1.0f, 150, 1.08f)
        else -> Triple(0.8f, 100, 1.05f) // medium (پیش‌فرض)
    }

    /**
     * @param pixels پیکسل‌های ARGB سوژه (سطر‌به‌سطر).
     * @param upscale ‏۱ یعنی همان اندازه، ۲ یعنی خروجی دو برابر (Lanczos-3).
     * @return پیکسل‌های ARGB تقویت‌شده؛ اندازه خروجی w*upscale در h*upscale.
     */
    fun enhancePixels(pixels: IntArray, w: Int, h: Int, strength: String, upscale: Int): IntArray {
        require(w > 0 && h > 0 && pixels.size == w * h) { "bad pixels" }
        val scale = if (upscale == 2) 2 else 1
        // بزرگ‌نمایی اول (اگر لازم است)، بعد نویزگیری + وضوح + کنتراست.
        val base: IntArray
        val bw: Int
        val bh: Int
        if (scale == 2) {
            val up = lanczosUpscale(pixels, w, h, 2)
            base = up; bw = w * 2; bh = h * 2
        } else {
            base = pixels; bw = w; bh = h
        }
        val (blurR, usPct, contrast) = params(strength)
        val n = bw * bh
        val r = FloatArray(n); val g = FloatArray(n); val b = FloatArray(n)
        val a = IntArray(n)
        for (i in 0 until n) {
            val p = base[i]
            a[i] = (p ushr 24) and 0xFF
            r[i] = ((p shr 16) and 0xFF).toFloat()
            g[i] = ((p shr 8) and 0xFF).toFloat()
            b[i] = (p and 0xFF).toFloat()
        }
        // ۱. نویزگیری: تاری گاوسی که ۳۵٪ با اصل ترکیب می‌شود.
        val br = gaussianBlur(r, bw, bh, blurR)
        val bg = gaussianBlur(g, bw, bh, blurR)
        val bb = gaussianBlur(b, bw, bh, blurR)
        for (i in 0 until n) {
            r[i] = r[i] * 0.65f + br[i] * 0.35f
            g[i] = g[i] * 0.65f + bg[i] * 0.35f
            b[i] = b[i] * 0.65f + bb[i] * 0.35f
        }
        // ۲. وضوح: unsharp با تاری شعاع ۲؛ فقط جایی که اختلاف از آستانه بیشتر است.
        val sr = gaussianBlur(r, bw, bh, 2f)
        val sg = gaussianBlur(g, bw, bh, 2f)
        val sb = gaussianBlur(b, bw, bh, 2f)
        val k = usPct / 100f
        for (i in 0 until n) {
            val dr = r[i] - sr[i]
            if (dr > 2f || dr < -2f) r[i] += dr * k
            val dg = g[i] - sg[i]
            if (dg > 2f || dg < -2f) g[i] += dg * k
            val db = b[i] - sb[i]
            if (db > 2f || db < -2f) b[i] += db * k
        }
        // ۳. کنتراست ملایم + کمی اشباع رنگ.
        val out = IntArray(n)
        for (i in 0 until n) {
            var cr = ((r[i] / 255f - 0.5f) * contrast + 0.5f) * 255f
            var cg = ((g[i] / 255f - 0.5f) * contrast + 0.5f) * 255f
            var cb = ((b[i] / 255f - 0.5f) * contrast + 0.5f) * 255f
            val gray = 0.299f * cr + 0.587f * cg + 0.114f * cb
            cr = gray + (cr - gray) * 1.03f
            cg = gray + (cg - gray) * 1.03f
            cb = gray + (cb - gray) * 1.03f
            out[i] = (a[i] shl 24) or
                (cr.roundToInt().coerceIn(0, 255) shl 16) or
                (cg.roundToInt().coerceIn(0, 255) shl 8) or
                cb.roundToInt().coerceIn(0, 255)
        }
        return out
    }

    /** تاری گاوسی جداشدنی (افقی + عمودی) روی یک کانال؛ لبه‌ها با تکرار پیکسل لبه. */
    internal fun gaussianBlur(src: FloatArray, w: Int, h: Int, sigma: Float): FloatArray {
        if (sigma <= 0f) return src.copyOf()
        val radius = max(1, ceil(3.0 * sigma).toInt())
        val size = radius * 2 + 1
        val kernel = FloatArray(size)
        var sum = 0f
        for (i in -radius..radius) {
            val v = exp(-(i * i).toFloat() / (2f * sigma * sigma))
            kernel[i + radius] = v; sum += v
        }
        for (i in kernel.indices) kernel[i] /= sum
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var acc = 0f
                for (i in -radius..radius) {
                    val xx = (x + i).coerceIn(0, w - 1)
                    acc += src[row + xx] * kernel[i + radius]
                }
                tmp[row + x] = acc
            }
        }
        for (x in 0 until w) {
            for (y in 0 until h) {
                var acc = 0f
                for (i in -radius..radius) {
                    val yy = (y + i).coerceIn(0, h - 1)
                    acc += tmp[yy * w + x] * kernel[i + radius]
                }
                out[y * w + x] = acc
            }
        }
        return out
    }

    /**
     * بزرگ‌نمایی Lanczos-3 (a=3) با ضریب صحیح؛ جداشدنی (افقی + عمودی).
     * روی RGBA پیش‌ضرب‌شده کار می‌کند تا رنگِ زیر ناحیه شفاف به لبه سرایت نکند.
     */
    internal fun lanczosUpscale(pixels: IntArray, w: Int, h: Int, factor: Int): IntArray {
        require(factor >= 2) { "factor must be >= 2" }
        val ow = w * factor; val oh = h * factor
        val n = w * h
        // پیش‌ضرب: RGB را در آلفا ضرب می‌کنیم (۰..۲۵۵)؛ آلفا کانال چهارم است.
        val r = FloatArray(n); val g = FloatArray(n); val b = FloatArray(n); val a = FloatArray(n)
        for (i in 0 until n) {
            val p = pixels[i]
            val av = ((p ushr 24) and 0xFF) / 255f
            a[i] = ((p ushr 24) and 0xFF).toFloat()
            r[i] = ((p shr 16) and 0xFF) * av
            g[i] = ((p shr 8) and 0xFF) * av
            b[i] = (p and 0xFF) * av
        }
        // گذر افقی: w*h -> ow*h
        val hr = FloatArray(ow * h); val hg = FloatArray(ow * h)
        val hb = FloatArray(ow * h); val ha = FloatArray(ow * h)
        for (y in 0 until h) {
            for (ox in 0 until ow) {
                val cx = (ox + 0.5f) / factor - 0.5f
                val x0 = floorInt(cx) - 2
                var wr = 0f; var wg = 0f; var wb = 0f; var wa = 0f; var ws = 0f
                for (t in 0 until 6) {
                    val xx = (x0 + t).coerceIn(0, w - 1)
                    val wt = lanczos(cx - (x0 + t))
                    if (wt == 0f) continue
                    val idx = y * w + xx
                    wr += r[idx] * wt; wg += g[idx] * wt; wb += b[idx] * wt; wa += a[idx] * wt
                    ws += wt
                }
                val o = y * ow + ox
                if (ws != 0f) { hr[o] = wr / ws; hg[o] = wg / ws; hb[o] = wb / ws; ha[o] = wa / ws }
            }
        }
        // گذر عمودی: ow*h -> ow*oh
        val out = IntArray(ow * oh)
        for (oy in 0 until oh) {
            val cy = (oy + 0.5f) / factor - 0.5f
            val y0 = floorInt(cy) - 2
            for (ox in 0 until ow) {
                var wr = 0f; var wg = 0f; var wb = 0f; var wa = 0f; var ws = 0f
                for (t in 0 until 6) {
                    val yy = (y0 + t).coerceIn(0, h - 1)
                    val wt = lanczos(cy - (y0 + t))
                    if (wt == 0f) continue
                    val idx = yy * ow + ox
                    wr += hr[idx] * wt; wg += hg[idx] * wt; wb += hb[idx] * wt; wa += ha[idx] * wt
                    ws += wt
                }
                if (ws == 0f) continue
                val av = (wa / ws).coerceIn(0f, 255f)
                val rr: Int; val gg: Int; val bb: Int
                if (av < 0.5f) { rr = 0; gg = 0; bb = 0 } else {
                    rr = ((wr / ws) * 255f / av).roundToInt().coerceIn(0, 255)
                    gg = ((wg / ws) * 255f / av).roundToInt().coerceIn(0, 255)
                    bb = ((wb / ws) * 255f / av).roundToInt().coerceIn(0, 255)
                }
                out[oy * ow + ox] = (av.roundToInt() shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
        return out
    }

    private fun floorInt(v: Float): Int {
        val i = v.toInt()
        return if (v < 0f && v != i.toFloat()) i - 1 else i
    }

    /** هسته Lanczos با a=3: sinc(x)·sinc(x/3) برای |x|<3، وگرنه صفر. */
    private fun lanczos(x: Float): Float {
        val ax = if (x < 0f) -x else x
        if (ax >= 3f) return 0f
        if (ax < 1e-6f) return 1f
        val pix = PI.toFloat() * x
        return (sin(pix) / pix) * (sin(pix / 3f) / (pix / 3f))
    }

    /** واریانس لاپلاسی (معیار وضوح) روی کانال خاکستری — فقط برای تست سندباکس. */
    fun laplacianVariance(pixels: IntArray, w: Int, h: Int): Double {
        if (w < 3 || h < 3) return 0.0
        val gray = FloatArray(w * h) { i ->
            val p = pixels[i]
            0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        var sum = 0.0; var sumSq = 0.0; var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val lap = -4f * gray[i] + gray[i - 1] + gray[i + 1] + gray[i - w] + gray[i + w]
            sum += lap; sumSq += lap * lap; n++
        }
        val mean = sum / n
        return sumSq / n - mean * mean
    }
}
