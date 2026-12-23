package com.app.anik

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * نگه‌دارنده وضعیت آنیک (v3.5).
 *
 * چرا ViewModel: در v3.3 همه وضعیت‌ها `remember` داخل Composable بودند و با
 * چرخش گوشی (یا مرگ و زندگی دوباره Activity) عکس انتخاب‌شده، نتیجه و بچ
 * کاملاً پاک می‌شد. ViewModel از تغییر پیکربندی جان سالم به در می‌برد؛ پس
 * بیت‌مپ‌ها و نتیجه‌ها اینجا می‌مانند و فقط تنظیمات ساده (رشته/عدد/بولین)
 * در Composable با rememberSaveable نگه داشته می‌شوند.
 *
 * قانون طلایی بیت‌مپ‌ها (v3.5 — رفع کرش عوض کردن عکس و مدل):
 *  - هیچ بیت‌مپی که هنوز روی صفحه دیده می‌شود یا یک Job در حال پردازش
 *    دارد، بازیافت نمی‌شود. `cancel()` روی Job فقط درخواست لغو است؛
 *    پردازش همگام (prepare/render) تا تمام شدن حلقه‌اش ادامه می‌دهد.
 *  - پس: اول Jobها لغو می‌شوند، وضعیت فوراً عوض می‌شود (عکس جدید دیده
 *    می‌شود)، و بیت‌مپ‌های قدیمی فقط بعد از `join()` روی Jobهای لغوشده
 *    بازیافت می‌شوند (`recycleAfterJobs`).
 *  - خروجی‌های اخیر کپی کوچک‌شده نگه می‌دارند، نه همان شیء بیت‌مپ نتیجه؛
 *    قبلاً نتیجه و recents یک شیء بودند و بازیافت نتیجه، تصویر نوار
 *    «اخیر» را هم بازیافت می‌کرد → کرش موقع رسم (Canvas: recycled bitmap).
 */
class AnikViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context get() = getApplication<Application>().applicationContext
    private val prefs by lazy { ctx.getSharedPreferences("anik_prefs", Context.MODE_PRIVATE) }

    // ───── انتخاب موتور و تم (v3.5؛ ذخیره می‌شوند) ─────
    // v3.9: موتور ذخیره‌شده SILUETA (از نسخه‌های قبل) به BIREFNET منتقل می‌شود؛
    // valueOf برای نام قدیمی خطا می‌داد و موتور بی‌سروصدا به AUTO برمی‌گشت.
    var enginePref by mutableStateOf(
        when (val stored = prefs.getString("engine_pref", "AUTO")) {
            "SILUETA" -> {
                prefs.edit().putString("engine_pref", EnginePref.BIREFNET.name).apply()
                EnginePref.BIREFNET
            }
            else -> runCatching { EnginePref.valueOf(stored ?: "AUTO") }.getOrDefault(EnginePref.AUTO)
        }
    )
        private set
    var darkTheme by mutableStateOf(prefs.getBoolean("dark_theme", true))
        private set

    fun updateDarkTheme(dark: Boolean) {
        darkTheme = dark
        prefs.edit().putBoolean("dark_theme", dark).apply()
    }

    /** عوض کردن موتور: پردازش جاری لغو، نتیجه قدیمی پاک، و اگر عکس هست با موتور جدید ساخته می‌شود. */
    fun setEngine(pref: EnginePref) {
        if (pref == enginePref) return
        enginePref = pref
        prefs.edit().putString("engine_pref", pref.name).apply()
        val oldBuild = buildJob
        buildJob?.cancel(); renderJob?.cancel(); refineJob?.cancel()
        resetResult()
        if (srcBitmap == null) return
        when (pref) {
            EnginePref.BIREFNET -> if (!BiRefNetSegmenter.isInstalled(ctx)) {
                toast("مدل BiRefNet نصب نیست؛ اول از همین صفحه دانلودش کن"); return
            }
            EnginePref.ORMBG -> if (!OrmbgSegmenter.isInstalled(ctx)) {
                toast("مدل ORMBG نصب نیست؛ اول از همین صفحه دانلودش کن"); return
            }
            else -> {}
        }
        // اول صبر می‌کنیم پردازش قبلی کاملاً تمام شود (پرچم processing خاموش شود)، بعد با موتور جدید می‌سازیم.
        viewModelScope.launch {
            try { oldBuild?.join() } catch (_: Throwable) { }
            build()
        }
    }

    // ───── وضعیت عکس و نتیجه (بیت‌مپ‌ها — فقط اینجا) ─────
    var srcBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var prepared by mutableStateOf<Prepared?>(null)
        private set
    var result by mutableStateOf<ProcessedResult?>(null)
        private set
    var recentView by mutableStateOf<Bitmap?>(null)
    var recents by mutableStateOf(listOf<Bitmap>())
        private set
    var batchItems by mutableStateOf(listOf<BatchItem>())
        private set
    var batchBusy by mutableStateOf(false)
        private set

    // ───── تنظیمات (Composable هم می‌خواند/می‌نویسد) ─────
    var imageName by mutableStateOf("")
    var websiteUrl by mutableStateOf("")
    var mode by mutableStateOf(BgMode.SIMPLE)
    var shadow by mutableStateOf(ShadowStyle.CONTACT)
    var brandColor by mutableStateOf("#0E7569")
    var hexText by mutableStateOf("#0E7569")
    var siteColors by mutableStateOf(listOf<String>())
    var siteTheme by mutableStateOf<ThemeEngine.SiteTheme?>(null)
    var detecting by mutableStateOf(false)
    var detectNote by mutableStateOf("")
    var processing by mutableStateOf(false)
        private set
    var linkUrl by mutableStateOf<String?>(null)
    var linkHost by mutableStateOf("")
    var linkBusy by mutableStateOf(false)
        private set
    var linkError by mutableStateOf<String?>(null)
    var toastMsg by mutableStateOf<String?>(null)
    var transparent by mutableStateOf(false)
    var sizePreset by mutableStateOf(0)
    // ───── ذخیره‌سازی (v3.9.1 — جدید؛ ذخیره می‌شوند) ─────
    // فرمت خروجی: PNG (پیش‌فرض) یا JPG (حجم کمتر برای اشتراک‌گذاری).
    // با پس‌زمینه شفاف، خروجی همیشه PNG است (JPG شفافیت ندارد).
    private var _format by mutableStateOf(prefs.getString("output_format", "PNG") ?: "PNG")
    val format: String get() = _format
    private var _autoSave by mutableStateOf(prefs.getBoolean("auto_save", false))
    val autoSave: Boolean get() = _autoSave
    val effectiveFormat: String get() = if (transparent) "PNG" else format

    fun setFormat(f: String) {
        _format = if (f == "JPG") "JPG" else "PNG"
        prefs.edit().putString("output_format", _format).apply()
    }

    fun setAutoSave(v: Boolean) {
        _autoSave = v
        prefs.edit().putBoolean("auto_save", v).apply()
    }

    // ───── افزایش کیفیت خروجی (v3.9.2 — جدید؛ ذخیره می‌شوند) ─────
    // روشن/خاموش (پیش‌فرض خاموش)، شدت (low/medium/high — پیش‌فرض medium)،
    // بزرگ‌نمایی (۱ یا ۲ — پیش‌فرض ۱). فقط موقع ذخیره اعمال می‌شوند، نه روی
    // پیش‌نمایش؛ پس نتیجه روی صفحه همان است که دیده می‌شود و فایل ذخیره‌شده
    // نسخه تقویت‌شده آن است.
    private var _enhanceEnabled by mutableStateOf(prefs.getBoolean("enhance_enabled", false))
    val enhanceEnabled: Boolean get() = _enhanceEnabled
    private var _enhanceStrength by mutableStateOf(
        (prefs.getString("enhance_strength", "medium") ?: "medium")
            .takeIf { it == "low" || it == "medium" || it == "high" } ?: "medium"
    )
    val enhanceStrength: String get() = _enhanceStrength
    private var _enhanceUpscale by mutableStateOf(prefs.getInt("enhance_upscale", 1).let { if (it == 2) 2 else 1 })
    val enhanceUpscale: Int get() = _enhanceUpscale

    fun setEnhanceEnabled(v: Boolean) {
        _enhanceEnabled = v
        prefs.edit().putBoolean("enhance_enabled", v).apply()
    }

    fun setEnhanceStrength(s: String) {
        _enhanceStrength = if (s == "low" || s == "high") s else "medium"
        prefs.edit().putString("enhance_strength", _enhanceStrength).apply()
    }

    fun setEnhanceUpscale(u: Int) {
        _enhanceUpscale = if (u == 2) 2 else 1
        prefs.edit().putInt("enhance_upscale", _enhanceUpscale).apply()
    }

    fun compressFormat(): Bitmap.CompressFormat =
        if (effectiveFormat == "JPG") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG

    fun compressQuality(): Int = if (effectiveFormat == "JPG") 92 else 100
    var compare by mutableStateOf(false)
    var comparePos by mutableStateOf(0.5f)
    var refineMode by mutableStateOf(false)
    var refineFg by mutableStateOf(true)
    var refining by mutableStateOf(false)
        private set

    // ───── مدل‌های دانلودی ─────
    var birefnetInstalled by mutableStateOf(BiRefNetSegmenter.isInstalled(app.applicationContext))
        private set
    var birefnetBusy by mutableStateOf(false)
        private set
    var birefnetProgress by mutableStateOf(0f)
        private set
    var ormbgInstalled by mutableStateOf(OrmbgSegmenter.isInstalled(app.applicationContext))
        private set
    var ormbgBusy by mutableStateOf(false)
        private set
    var ormbgProgress by mutableStateOf(0f)
        private set
    // ───── مدل افزایش کیفیت (v3.9.2 — Real-ESRGAN، دانلودی، فقط ۵ مگ) ─────
    var realesrInstalled by mutableStateOf(RealEsrganEnhancer.isInstalled(app.applicationContext))
        private set
    var realesrBusy by mutableStateOf(false)
        private set
    var realesrProgress by mutableStateOf(0f)
        private set
    // ذخیره در جریان است (v3.9.2): افزایش کیفیت — مخصوصاً مسیر هوش مصنوعی —
    // چند ثانیه طول می‌کشد؛ دکمه دانلود تا تمام شدن قفل است تا دو بار ذخیره نشود.
    var saving by mutableStateOf(false)
        private set

    private var buildJob: Job? = null
    private var renderJob: Job? = null
    private var refineJob: Job? = null
    private var batchJob: Job? = null
    private var birefnetJob: Job? = null
    private var ormbgJob: Job? = null
    private var realesrJob: Job? = null
    @Volatile private var cancelBirefnet = false
    @Volatile private var cancelOrmbg = false
    @Volatile private var cancelRealesr = false
    @Volatile private var cancelBatch = false

    fun toast(m: String) { toastMsg = m }

    fun setBrand(c: String) {
        val v = c.trim().uppercase().let { if (it.startsWith("#")) it else "#$it" }
        brandColor = v; hexText = v
    }

    private fun recycleQuietly(bmp: Bitmap?) {
        try { if (bmp != null && !bmp.isRecycled) bmp.recycle() } catch (_: Throwable) { }
    }

    /**
     * بازیافت امن: بیت‌مپ‌ها فقط بعد از تمام شدن Jobهایی که ممکن است
     * هنوز دارند آن‌ها را می‌خوانند بازیافت می‌شوند. اگر تا ۲۰ ثانیه تمام
     * نشدند، بازیافت انجام نمی‌شود (نشت کوچک حافظه بهتر از کرش است).
     */
    private fun recycleAfterJobs(vararg bmps: Bitmap?) {
        val list = bmps.filterNotNull()
        if (list.isEmpty()) return
        val jobs = listOfNotNull(buildJob, renderJob, refineJob).filter { it.isActive }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    for (j in jobs) {
                        try { kotlinx.coroutines.withTimeoutOrNull(20_000) { j.join() } } catch (_: Throwable) { }
                    }
                }
            } catch (_: Throwable) { }
            list.forEach { recycleQuietly(it) }
        }
    }

    /** نتیجه و آماده‌سازی فعلی را پاک کن (بیت‌مپ‌ها بعد از تمام شدن Jobها بازیافت می‌شوند). */
    fun resetResult() {
        val oldPrepared = prepared
        val oldResult = result
        prepared = null
        result = null
        linkUrl = null; linkError = null; recentView = null; compare = false; refineMode = false
        recycleAfterJobs(oldPrepared?.subject?.bmp, oldPrepared?.sq, oldResult?.bitmap)
    }

    fun applyImage(bmp: Bitmap?, name: String) {
        if (bmp == null) { toast("خواندن عکس ناموفق بود"); return }
        if (bmp.isRecycled) { toast("خواندن عکس ناموفق بود"); return }
        // v3.5: اول Jobها لغو می‌شوند؛ بیت‌مپ قدیمی فقط بعد از join بازیافت
        // می‌شود — قبلاً همین‌جا recycle می‌شد در حالی که build() هنوز داشت
        // همان بیت‌مپ را در prepare() می‌خواند → کرش عوض کردن عکس.
        val oldSrc = srcBitmap
        val oldPrepared = prepared
        val oldResult = result
        buildJob?.cancel(); renderJob?.cancel(); refineJob?.cancel()
        srcBitmap = bmp; imageName = name
        prepared = null; result = null
        linkUrl = null; linkError = null; recentView = null; compare = false; refineMode = false
        recycleAfterJobs(oldSrc, oldPrepared?.subject?.bmp, oldPrepared?.sq, oldResult?.bitmap)
    }

    /** خروجی‌های اخیر فقط کپی کوچک نگه می‌دارند، نه همان شیء نتیجه. */
    fun pushRecent(bmp: Bitmap) {
        if (bmp.isRecycled) return
        val thumb = try {
            val s = 512f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)
            if (s >= 1f) bmp.copy(Bitmap.Config.ARGB_8888, false)
            else Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true)
        } catch (_: Throwable) { null } ?: return
        val evicted = recents.drop(3)
        if (recentView != null && evicted.any { it === recentView }) recentView = null
        evicted.forEach { recycleQuietly(it) }
        recents = (listOf(thumb) + recents).take(4)
    }

    suspend fun renderCurrent(pr: Prepared): ProcessedResult? = withContext(Dispatchers.Default) {
        val (w, h) = SIZE_PRESETS[sizePreset]
        runCatching {
            ImageProcessor.render(pr, mode, shadow, if (mode == BgMode.BRAND && !transparent) brandColor else null, w, h, transparent,
                brandGradient = if (mode == BgMode.BRAND && !transparent) siteTheme?.gradient else null)
        }.getOrNull()
    }

    // ───── افزایش کیفیت موقع ذخیره (v3.9.2) ─────
    // فقط سوژه (پیش‌زمینه) تقویت می‌شود و دوباره با همان تنظیمات رندر
    // می‌شود؛ پس‌زمینه (ساده/برند/سایه) دست نمی‌خورد. اگر افزایش کیفیت
    // خاموش باشد، همان نتیجه فعلی برمی‌گردد — بدون هیچ هزینه‌ای.
    // اگر هر مرحله‌ای خطا بدهد، همان نتیجه تقویت‌نشده ذخیره می‌شود؛ ذخیره
    // هیچ‌وقت به‌خاطر افزایش کیفیت ناموفق نمی‌شود.
    suspend fun enhancedResultBitmap(): Bitmap? = withContext(Dispatchers.Default) {
        val r = result ?: return@withContext null
        if (!enhanceEnabled) return@withContext r.bitmap
        val pr = prepared ?: return@withContext r.bitmap
        if (pr.subject.bmp.isRecycled || pr.sq.isRecycled) return@withContext r.bitmap
        runCatching { buildEnhancedBitmap(pr) }.getOrNull() ?: r.bitmap
    }

    private fun buildEnhancedBitmap(pr: Prepared): Bitmap? {
        val subj = pr.subject.bmp
        val scale = enhanceUpscale // ۱ یا ۲
        val enhancedSubject: Bitmap = if (RealEsrganEnhancer.isInstalled(ctx)) {
            enhanceSubjectAi(subj, scale)
        } else {
            enhanceSubjectClassic(subj, scale)
        } ?: return null
        // bottoms/ox/oy در مختصات پیکسل سوژه‌اند؛ با بزرگ‌نمایی ۲× دو برابر
        // می‌شوند، وگرنه سایه تماسی روی ستون اشتباه می‌افتد (و با bottoms
        // کوتاه‌تر از عرض جدید، اندیس بیرون از آرایه می‌رفت).
        val s = scale
        val newBottoms = if (s == 1) pr.subject.bottoms
        else IntArray(pr.subject.bottoms.size * 2) { i -> pr.subject.bottoms[i / 2] * 2 }
        val newSubject = Subject(
            enhancedSubject, newBottoms,
            pr.subject.maxBottom * s, pr.subject.ox * s, pr.subject.oy * s
        )
        val newPr = Prepared(newSubject, pr.engine, pr.note, pr.sq, pr.alpha)
        val (w, h) = SIZE_PRESETS[sizePreset]
        val out = ImageProcessor.render(
            newPr, mode, shadow,
            if (mode == BgMode.BRAND && !transparent) brandColor else null,
            w * s, h * s, transparent,
            brandGradient = if (mode == BgMode.BRAND && !transparent) siteTheme?.gradient else null
        )
        // سوژه تقویت‌شده فقط همین‌جا لازم بود؛ رندر کپی خودش را دارد.
        recycleQuietly(enhancedSubject)
        return out.bitmap
    }

    /** مسیر کلاسیک (همیشه در دسترس): نویزگیری + unsharp + کنتراست، خالص Kotlin. */
    private fun enhanceSubjectClassic(subj: Bitmap, scale: Int): Bitmap? {
        val w = subj.width; val h = subj.height
        if (w <= 0 || h <= 0) return null
        val px = IntArray(w * h)
        subj.getPixels(px, 0, w, 0, 0, w, h)
        val out = QualityEnhancer.enhancePixels(px, w, h, enhanceStrength, scale)
        val bmp = Bitmap.createBitmap(w * scale, h * scale, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w * scale, 0, 0, w * scale, h * scale)
        return bmp
    }

    /**
     * مسیر هوش مصنوعی (فقط وقتی مدل Real-ESRGAN نصب است): سوژه ۴ برابر
     * می‌شود، بعد به اندازه هدف (۱× یا ۲×) کوچک می‌شود؛ آلفا جداگانه با همان
     * نسبت نمونه‌برداری می‌شود و دوباره چسبانده می‌شود.
     */
    private fun enhanceSubjectAi(subj: Bitmap, scale: Int): Bitmap? {
        val w = subj.width; val h = subj.height
        if (w <= 0 || h <= 0) return null
        val px = IntArray(w * h)
        subj.getPixels(px, 0, w, 0, 0, w, h)
        val rgb = IntArray(w * h) { px[it] and 0x00FFFFFF }
        val alpha = IntArray(w * h) { (px[it] ushr 24) and 0xFF }
        val srgb = RealEsrganEnhancer.upscaleRgb(rgb, w, h) ?: return null
        val tw = w * scale; val th = h * scale
        val rgbBmp = Bitmap.createBitmap(w * 4, h * 4, Bitmap.Config.ARGB_8888)
        rgbBmp.setPixels(srgb, 0, w * 4, 0, 0, w * 4, h * 4)
        val rgbTarget = Bitmap.createScaledBitmap(rgbBmp, tw, th, true)
        recycleQuietly(rgbBmp)
        // آلفا: با همان نسبت نمونه‌برداری می‌شود (دوخطی) تا لبه نرم بماند.
        val aBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        aBmp.setPixels(IntArray(w * h) { (alpha[it] shl 24) or 0x00FFFFFF }, 0, w, 0, 0, w, h)
        val aTarget = if (scale == 1) aBmp else Bitmap.createScaledBitmap(aBmp, tw, th, true)
        if (aTarget !== aBmp) recycleQuietly(aBmp)
        val rgbPx = IntArray(tw * th)
        rgbTarget.getPixels(rgbPx, 0, tw, 0, 0, tw, th)
        recycleQuietly(rgbTarget)
        val aPx = IntArray(tw * th)
        aTarget.getPixels(aPx, 0, tw, 0, 0, tw, th)
        recycleQuietly(aTarget)
        val out = IntArray(tw * th) { (((aPx[it] ushr 24) and 0xFF) shl 24) or (rgbPx[it] and 0x00FFFFFF) }
        val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, tw, 0, 0, tw, th)
        return bmp
    }

    /** ذخیره نتیجه با دکمه دانلود (v3.9.2: با افزایش کیفیت اگر روشن است). */
    fun saveResult() {
        val r = result ?: return
        if (saving) return
        viewModelScope.launch {
            saving = true
            try {
                val bmp = enhancedResultBitmap() ?: r.bitmap
                if (bmp.isRecycled) { toast("ذخیره ناموفق بود"); return@launch }
                val fmt = effectiveFormat
                val name = withContext(Dispatchers.IO) { Share.saveToGallery(ctx, bmp, fmt) }
                // بیت‌مپ تقویت‌شده تازه ساخته شده و هیچ‌جا نگه داشته نمی‌شود؛
                // بعد از ذخیره بازیافت می‌شود (نتیجه اصلی دست نمی‌خورد).
                if (bmp !== r.bitmap) recycleQuietly(bmp)
                toast("عکس با موفقیت ذخیره شد: $name")
            } catch (e: CancellationException) { throw e }
            catch (_: Throwable) { toast("ذخیره عکس ناموفق بود") }
            finally { saving = false }
        }
    }

    /** ساخت عکس محصول — اگر وسط پردازش عکس عوض شود، نتیجه عکس قدیمی نشان داده نمی‌شود. */
    fun build() {
        val s = srcBitmap ?: return
        if (s.isRecycled) return
        if (processing) return
        when (enginePref) {
            EnginePref.BIREFNET -> if (!BiRefNetSegmenter.isInstalled(ctx)) {
                toast("مدل BiRefNet نصب نیست؛ اول از همین صفحه دانلودش کن"); return
            }
            EnginePref.ORMBG -> if (!OrmbgSegmenter.isInstalled(ctx)) {
                toast("مدل ORMBG نصب نیست؛ اول از همین صفحه دانلودش کن"); return
            }
            else -> {}
        }
        buildJob?.cancel()
        buildJob = viewModelScope.launch {
            processing = true
            try {
                val pr = withContext(Dispatchers.Default) {
                    val cur = prepared
                    if (cur != null && !cur.sq.isRecycled && !cur.subject.bmp.isRecycled) cur
                    else ImageProcessor.prepare(s, enginePref)
                }
                if (s !== srcBitmap || s.isRecycled) return@launch // عکس عوض شده؛ نتیجه قدیمی را نشان نده
                prepared = pr // اگر prepared از قبل بود، pr همان شیء است؛ چیزی برای بازیافت نیست
                val r = renderCurrent(pr)
                if (r != null && s === srcBitmap && !s.isRecycled) {
                    val old = result
                    result = r; linkUrl = null; linkError = null; recentView = null
                    pushRecent(r.bitmap)
                    // ذخیره خودکار (v3.9.1؛ v3.9.2: با افزایش کیفیت اگر روشن است):
                    // اگر روشن است، نتیجه در گالری ذخیره می‌شود؛ خطا بی‌سروصدا
                    // رد می‌شود (کاربر دکمه دانلود را دارد).
                    if (autoSave) {
                        viewModelScope.launch {
                            val bmp = enhancedResultBitmap()
                            if (bmp != null) {
                                runCatching {
                                    val fmt = effectiveFormat
                                    withContext(Dispatchers.IO) { Share.saveToGallery(ctx, bmp, fmt) }
                                        .also { if (bmp !== result?.bitmap) recycleQuietly(bmp) }
                                }.onSuccess { name -> toast("در گالری ذخیره شد: $name") }
                            }
                        }
                    }
                    // نتیجه دیگر با recents مشترک نیست (کپی نگه داشته می‌شود)؛ بازیافت امن است.
                    recycleQuietly(old?.bitmap)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Throwable) {
                toast("خطایی در پردازش عکس رخ داد. لطفاً دوباره امتحان کنید.")
            } finally { processing = false }
        }
    }

    /** رندر مجدد زنده با تغییر سایه/حالت/رنگ/اندازه/شفافیت/تم (جداسازی دوباره انجام نمی‌شود). */
    private var renderGen = 0
    fun refreshRender() {
        val pr = prepared ?: return
        if (pr.sq.isRecycled || pr.subject.bmp.isRecycled) return
        if (result == null || processing) return
        val gen = ++renderGen
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val r = renderCurrent(pr)
            if (gen != renderGen) return@launch // تنظیمات دوباره عوض شده؛ رندر تازه‌تر در راه است
            if (r != null) {
                val old = result
                result = r; linkUrl = null; linkError = null; recentView = null
                recycleQuietly(old?.bitmap)
            }
        }
    }

    /** تشخیص تم سایت — لغو شدن (عوض شدن URL) را قورت نمی‌دهد و اسپینر را گیر نمی‌اندازد. */
    suspend fun detectWebsite(url: String) {
        if (url.isBlank()) { detectNote = ""; siteColors = emptyList(); siteTheme = null; detecting = false; return }
        delay(600)
        detecting = true; detectNote = "در حال استخراج پالت و تم سایت..."
        try {
            val d = ColorDetector.detect(url)
            if (d.all.isNotEmpty()) siteColors = d.all
            if (d.found) {
                setBrand(d.color)
                siteTheme = ThemeEngine.build(d)
                detectNote = "تم سایت شناسایی شد (${d.color}) · ${siteTheme?.note} · ${d.source}"
            } else { siteTheme = null; detectNote = "رنگ برند سایت شناسایی نشد؛ لطفاً رنگ را دستی انتخاب کنید" }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            siteTheme = null; detectNote = "اتصال به سایت ممکن نشد؛ رنگ را دستی انتخاب کنید"
        } finally {
            detecting = false
        }
    }

    /** لمس روی پیش‌نمایش در حالت اصلاح: مختصات لمس را به مربع کاری ۸۰۰×۸۰۰ می‌برد. */
    fun refineAt(off: Offset, previewWpx: Float, previewWidthDp: Float) {
        val pr = prepared ?: return
        if (pr.sq.isRecycled || pr.subject.bmp.isRecycled) return
        val res = result ?: return
        if (res.bitmap.isRecycled) return
        if (refining || recentView != null) return
        val (bw, bh) = SIZE_PRESETS[sizePreset]
        val previewHpx = previewWpx * bh / bw
        val bx = off.x / previewWpx * bw
        val by = off.y / previewHpx * bh
        val rect = res.subjectRect
        if (bx < rect.left || bx > rect.right || by < rect.top || by > rect.bottom) {
            toast("روی خود محصول بزنید")
            return
        }
        val localX = (bx - rect.left) / rect.width() * pr.subject.bmp.width
        val localY = (by - rect.top) / rect.height() * pr.subject.bmp.height
        val wx = pr.subject.ox + localX
        val wy = pr.subject.oy + localY
        val radius = 800f * 26f / previewWidthDp.coerceAtLeast(1f)
        val srcAtStart = srcBitmap
        refineJob?.cancel()
        refineJob = viewModelScope.launch {
            refining = true
            try {
                val np = withContext(Dispatchers.Default) { ImageProcessor.refineTouch(pr, wx, wy, radius, refineFg) }
                // اگر وسط اصلاح عکس عوض شده باشد، نتیجه اصلاح قدیمی را نشان نده
                if (prepared !== pr || srcBitmap !== srcAtStart) return@launch
                val oldPr = prepared
                prepared = np
                val r = renderCurrent(np)
                if (r != null) {
                    val old = result
                    result = r
                    recycleQuietly(old?.bitmap)
                }
                // sq بین Prepared قدیم و جدید مشترک است؛ فقط سوژه قدیمی بازیافت می‌شود
                recycleQuietly(oldPr?.subject?.bmp)
            } catch (e: CancellationException) { throw e }
            catch (_: Throwable) {
                toast("اصلاح لمسی ناموفق بود")
            } finally { refining = false }
        }
    }

    fun getLink() {
        val r = result ?: return
        if (r.bitmap.isRecycled) return
        if (linkBusy) return
        linkUrl?.let { Share.copy(ctx, it); toast("لینک مستقیم تصویر کپی شد!"); return }
        viewModelScope.launch {
            linkBusy = true; linkError = null
            try {
                val fmt = effectiveFormat
                val bytes = withContext(Dispatchers.Default) {
                    ByteArrayOutputStream().also { r.bitmap.compress(compressFormat(), compressQuality(), it) }.toByteArray()
                }
                val ext = if (fmt == "JPG") "jpg" else "png"
                val up = withContext(Dispatchers.IO) { ImageHosts.upload(bytes, "anik_${System.currentTimeMillis()}.$ext") }
                if (result === r) {
                    linkUrl = up.url; linkHost = up.host
                    Share.copy(ctx, up.url); toast("لینک مستقیم تصویر کپی شد!")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Throwable) {
                linkError = e.message ?: "خطای ناشناخته"
                toast("آپلود روی هاست تصویر ناموفق بود")
            } finally { linkBusy = false }
        }
    }

    fun batchLink(idx: Int) {
        val item = batchItems.getOrNull(idx) ?: return
        val r = item.result ?: return
        if (item.busy) return
        item.link?.let { Share.copy(ctx, it); toast("لینک کپی شد!"); return }
        viewModelScope.launch {
            batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = true, error = null) else it }
            try {
                val fmt = effectiveFormat
                val bytes = withContext(Dispatchers.Default) {
                    ByteArrayOutputStream().also { r.bitmap.compress(compressFormat(), compressQuality(), it) }.toByteArray()
                }
                val ext = if (fmt == "JPG") "jpg" else "png"
                val up = withContext(Dispatchers.IO) { ImageHosts.upload(bytes, "anik_batch_${System.currentTimeMillis()}.$ext") }
                batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, link = up.url, host = up.host) else it }
                Share.copy(ctx, up.url); toast("لینک کپی شد!")
            } catch (e: CancellationException) { throw e }
            catch (e: Throwable) {
                batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, error = e.message ?: "خطای ناشناخته") else it }
            }
        }
    }

    fun batchSave(idx: Int) {
        val r = batchItems.getOrNull(idx)?.result ?: return
        if (r.bitmap.isRecycled) { toast("ذخیره ناموفق بود"); return }
        runCatching { Share.saveToGallery(ctx, r.bitmap, effectiveFormat) }
            .onSuccess { toast("ذخیره شد: $it") }
            .onFailure { toast("ذخیره ناموفق بود") }
    }

    /** پردازش دسته‌ای: تا ۶ عکس، هرکدام با همان تنظیمات فعلی — با پیشرفت هر عکس و دکمه لغو. */
    fun startBatch(uris: List<android.net.Uri>) {
        if (uris.isEmpty() || batchBusy) return
        cancelBatch = false
        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            batchBusy = true
            batchItems = uris.mapIndexed { idx, _ -> BatchItem("عکس ${idx + 1}") }
            uris.forEachIndexed { idx, uri ->
                if (cancelBatch) return@forEachIndexed
                batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = true) else it }
                try {
                    val bmp = withContext(Dispatchers.IO) { runCatching { BitmapUtils.decode(ctx, uri) }.getOrNull() }
                    if (bmp == null) {
                        batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, error = "خواندن عکس ناموفق بود") else it }
                    } else {
                        val pr = withContext(Dispatchers.Default) { ImageProcessor.prepare(bmp, enginePref) }
                        recycleQuietly(bmp)
                        if (cancelBatch) return@forEachIndexed
                        val r = renderCurrent(pr)
                        if (r != null) {
                            batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, result = r) else it }
                            pushRecent(r.bitmap)
                        } else {
                            batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, error = "پردازش ناموفق بود") else it }
                        }
                        recycleQuietly(pr.subject.bmp); recycleQuietly(pr.sq)
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Throwable) {
                    batchItems = batchItems.mapIndexed { i, it -> if (i == idx) it.copy(busy = false, error = "خطا: ${e.message ?: "ناشناخته"}") else it }
                }
            }
            batchBusy = false
            toast(if (cancelBatch) "پردازش دسته‌ای لغو شد" else "پردازش دسته‌ای تمام شد")
        }
    }

    fun cancelBatch() {
        cancelBatch = true
        batchJob?.cancel()
    }

    // ───── مدل‌های دانلودی ─────

    fun downloadBirefnet() {
        if (birefnetBusy) return
        cancelBirefnet = false
        birefnetJob?.cancel()
        birefnetJob = viewModelScope.launch {
            birefnetBusy = true; birefnetProgress = 0f
            val ok = withContext(Dispatchers.IO) {
                BiRefNetSegmenter.download(ctx, { birefnetProgress = it }, { cancelBirefnet })
            }
            birefnetBusy = false; birefnetInstalled = ok || BiRefNetSegmenter.isInstalled(ctx)
            toast(
                if (ok) "مدل BiRefNet فعال شد — حالا جداسازی دقیق‌تر است"
                else if (cancelBirefnet) "دانلود لغو شد؛ می‌توانید بعداً ادامه دهید"
                else "دانلود ناموفق بود؛ اینترنت را بررسی کنید"
            )
        }
    }

    fun cancelBirefnetDownload() { cancelBirefnet = true }

    fun removeBirefnet() {
        cancelBirefnet = true
        birefnetJob?.cancel()
        // v3.5: حذف مدل روی رشته IO انجام می‌شود؛ close() روی قفل استنتاج
        // صبر می‌کند و اگر روی رشته اصلی صدا زده شود، موقع پردازش ANR می‌داد.
        viewModelScope.launch(Dispatchers.IO) {
            BiRefNetSegmenter.remove(ctx)
            withContext(Dispatchers.Main) {
                birefnetInstalled = false
                if (enginePref == EnginePref.BIREFNET) setEngine(EnginePref.AUTO)
                toast("مدل BiRefNet حذف شد")
            }
        }
    }

    fun downloadOrmbg() {
        if (ormbgBusy) return
        cancelOrmbg = false
        ormbgJob?.cancel()
        ormbgJob = viewModelScope.launch {
            ormbgBusy = true; ormbgProgress = 0f
            val ok = withContext(Dispatchers.IO) {
                OrmbgSegmenter.download(ctx, { ormbgProgress = it }, { cancelOrmbg })
            }
            ormbgBusy = false; ormbgInstalled = ok || OrmbgSegmenter.isInstalled(ctx)
            toast(
                if (ok) "مدل ORMBG فعال شد — بهترین کیفیت جداسازی"
                else if (cancelOrmbg) "دانلود لغو شد؛ می‌توانید بعداً ادامه دهید"
                else "دانلود ناموفق بود؛ اینترنت را بررسی کنید"
            )
        }
    }

    fun cancelOrmbgDownload() { cancelOrmbg = true }

    fun removeOrmbg() {
        cancelOrmbg = true
        ormbgJob?.cancel()
        // v3.5: مثل removeBirefnet — حذف روی رشته IO تا وسط استنتاج ANR ندهد.
        viewModelScope.launch(Dispatchers.IO) {
            OrmbgSegmenter.remove(ctx)
            withContext(Dispatchers.Main) {
                ormbgInstalled = false
                if (enginePref == EnginePref.ORMBG) setEngine(EnginePref.AUTO)
                toast("مدل ORMBG حذف شد")
            }
        }
    }

    // ───── مدل افزایش کیفیت (v3.9.2 — Real-ESRGAN، فقط ۵ مگ) ─────

    fun downloadRealesr() {
        if (realesrBusy) return
        cancelRealesr = false
        realesrJob?.cancel()
        realesrJob = viewModelScope.launch {
            realesrBusy = true; realesrProgress = 0f
            val ok = withContext(Dispatchers.IO) {
                RealEsrganEnhancer.download(ctx, { realesrProgress = it }, { cancelRealesr })
            }
            realesrBusy = false; realesrInstalled = ok || RealEsrganEnhancer.isInstalled(ctx)
            toast(
                if (ok) "مدل Real-ESRGAN فعال شد — افزایش کیفیت حالا با هوش مصنوعی است"
                else if (cancelRealesr) "دانلود لغو شد؛ می‌توانید بعداً ادامه دهید"
                else "دانلود ناموفق بود؛ اینترنت را بررسی کنید"
            )
        }
    }

    fun cancelRealesrDownload() { cancelRealesr = true }

    fun removeRealesr() {
        cancelRealesr = true
        realesrJob?.cancel()
        // حذف روی رشته IO تا وسط استنتاج ANR ندهد؛ بعد از حذف، افزایش کیفیت
        // به مسیر کلاسیک برمی‌گردد (نه خطا، نه کرش).
        viewModelScope.launch(Dispatchers.IO) {
            RealEsrganEnhancer.remove(ctx)
            withContext(Dispatchers.Main) {
                realesrInstalled = false
                toast("مدل Real-ESRGAN حذف شد؛ افزایش کیفیت کلاسیک می‌شود")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        // v3.5: فقط Jobها لغو و موتورها بسته می‌شوند؛ بازیافت بیت‌مپ‌ها اینجا
        // انجام نمی‌شود چون Jobهای در حال پردازش هنوز ممکن است آن‌ها را
        // بخوانند. حافظه native بیت‌مپ‌ها با GC آزاد می‌شود.
        buildJob?.cancel(); renderJob?.cancel(); refineJob?.cancel()
        batchJob?.cancel(); birefnetJob?.cancel(); ormbgJob?.cancel(); realesrJob?.cancel()
        AiSegmenter.close()
        RealEsrganEnhancer.close()
    }
}
