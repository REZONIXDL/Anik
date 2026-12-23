package com.app.anik

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.CookieHandler
import java.net.CookieManager
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ───────── پالت رنگ (v3.9.1: بازطراحی «استودیو» — تیترها توکن جداگانه
// `title` دارند تا هیچ‌وقت با رنگ بدنه قاطی نشوند؛ در تم روشن جوهر تیره و در
// تم تیره سفید روشن‌اند. فیروزه‌ای فقط روی دکمه انتخاب عکس، نقطه لوگو، کلمه
// «حرفه‌ای» تیتر و خط زیر تیتر است؛ بقیه خنثی است.
// حالت انتخاب‌شده: پرکننده روشن (selFill) با متن جوهر (onSel) — در تم تیره
// سفیدِ مات روی کارت تیره، در تم روشن جوهر روی کارت سفید. کنتراست همه
// جفت‌های متنی ≥ 4.5:1 حفظ شده (selFill/onSel در هر دو تم ~15:1 است).
class Pal(
    val dark: Boolean,
    val page: Color, val headerBorder: Color, val text: Color, val title: Color, val dim: Color,
    val dimmer: Color, val label: Color, val card: Color, val cardSolid: Color,
    val cardBorder: Color, val input: Color, val inputBorder: Color,
    val selRow: Color, val segBg: Color, val segOff: Color, val dropBg: Color,
    val dropBorder: Color, val resultBg: Color, val chipBg: Color,
    val accent: Color, val success: Color, val link: Color,
    val danger: Color, val warning: Color,
    val accentText: Color, val accentDark: Color,
    val codeBg: Color, val codeText: Color, val codeSuccess: Color, val codeLink: Color,
    val dangerFill: Color, val onSuccess: Color, val onDanger: Color,
    val selFill: Color, val onSel: Color, val focusBorder: Color, val logoInner: Color
)

private val DarkPal = Pal(
    dark = true,
    page = Color(0xFF0E0F11), headerBorder = Color(0xFF232428),
    text = Color(0xFFF2F2EC), title = Color(0xFFFFFFFF), dim = Color(0xFFA9A9A3), dimmer = Color(0xFF84847E),
    label = Color(0xFFD5D5CE), card = Color(0xFF17181C), cardSolid = Color(0xFF17181C),
    cardBorder = Color(0xFF26272C), input = Color(0xFF17181C), inputBorder = Color(0xFF2E2F35),
    selRow = Color(0xFF1B1C20), segBg = Color(0xFF101114), segOff = Color(0xFFA9A9A3),
    dropBg = Color(0xFF17181C), dropBorder = Color(0xFF2E2F35),
    resultBg = Color(0xFF17181C), chipBg = Color(0xFF101114),
    accent = Color(0xFF0E7569), success = Color(0xFF4ADE80), link = Color(0xFF7FB3F5),
    danger = Color(0xFFF87171), warning = Color(0xFFFBBF24),
    accentText = Color(0xFF34D3BE), accentDark = Color(0xFF0A5C51),
    codeBg = Color(0xFF0F172A), codeText = Color(0xFFE2E8F0), codeSuccess = Color(0xFF4ADE80),
    codeLink = Color(0xFF7FB3F5), dangerFill = Color(0xFFDC2626),
    onSuccess = Color(0xFF022C22), onDanger = Color(0xFF3F0D0D),
    selFill = Color(0xFFEDEDE6), onSel = Color(0xFF101012),
    focusBorder = Color(0xFF4A4B52), logoInner = Color(0xFF8A8A84)
)

private val LightPal = Pal(
    dark = false,
    page = Color(0xFFF4F4F0), headerBorder = Color(0xFFE2E2DC),
    text = Color(0xFF101012), title = Color(0xFF101012), dim = Color(0xFF5C5C58), dimmer = Color(0xFF6E6E6A),
    label = Color(0xFF33332F), card = Color(0xFFFFFFFF), cardSolid = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE2E2DC), input = Color(0xFFFFFFFF), inputBorder = Color(0xFFD5D5CE),
    selRow = Color(0xFFEDEDE6), segBg = Color(0xFFF0F0EA), segOff = Color(0xFF5C5C58),
    dropBg = Color(0xFFFFFFFF), dropBorder = Color(0xFFD5D5CE),
    resultBg = Color(0xFFFFFFFF), chipBg = Color(0xFFF0F0EA),
    accent = Color(0xFF0B6B5C), success = Color(0xFF146C33), link = Color(0xFF1D4ED8),
    danger = Color(0xFFB91C1C), warning = Color(0xFF92400E),
    accentText = Color(0xFF0B6B5C), accentDark = Color(0xFF085048),
    codeBg = Color(0xFF0F172A), codeText = Color(0xFFE2E8F0), codeSuccess = Color(0xFF4ADE80),
    codeLink = Color(0xFF93C5FD), dangerFill = Color(0xFFB91C1C),
    onSuccess = Color(0xFFFFFFFF), onDanger = Color(0xFFFFFFFF),
    selFill = Color(0xFF101012), onSel = Color(0xFFFFFFFF),
    focusBorder = Color(0xFF6B7280), logoInner = Color(0xFF8A8A84)
)
private val LocalPal = compositionLocalOf { DarkPal }

// ───────── توکن‌های طراحی (v3.9): فشرده و مینیمال — صفحه اصلی باید در یک
// صفحه ۸۴۴dp جا شود و اسکرول بی‌خود نداشته باشد؛ پس شعاع‌ها و فاصله‌ها
// کوچک‌تر شدند (کارت ۱۶، فاصله بخش‌ها ۱۰، دکمه ساخت ۵۲). هیچ عدد
// شعاع/فاصله‌ای نباید جای دیگری در فایل هاردکد شود.
private object AnikUi {
    val cardRadius = 16.dp
    val innerRadius = 14.dp
    val controlRadius = 12.dp
    val chipRadius = 10.dp
    val buttonRadius = 14.dp
    val cardPadding = 12.dp
    val sectionGap = 10.dp
    val innerGap = 10.dp
    val buttonHeight = 52.dp
    val smallButtonHeight = 52.dp
}
private val EXTENDED_PALETTE = listOf("#0E7569", "#2563EB", "#DC2626", "#059669", "#D97706", "#DB2777", "#0891B2", "#1E293B")

private fun hexColor(h: String): Color = try { Color(android.graphics.Color.parseColor(h)) } catch (_: Exception) { Color.Gray }

// ───────── حاشیه خط‌چین (v3.7 — ناحیه انتخاب عکس، مثل «میز برش» استودیو) ─────────
private fun Modifier.dashedBorder(color: Color, width: Dp, radius: Dp, dash: Dp = 8.dp, gap: Dp = 6.dp): Modifier = this.drawBehind {
    val stroke = Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()), 0f))
    drawRoundRect(color = color, style = stroke, cornerRadius = CornerRadius(radius.toPx()))
}

// ───────── فونت (v3.8: ایرانیان سنس — تک‌وزن Regular؛ فونت فقط با وزن
// Normal معرفی می‌شود تا اندروید برای Bold/ExtraBold ضخیم‌سازی خودکار
// (fake bold) انجام دهد. اگر همان فایل با وزن Bold هم معرفی می‌شد،
// اندروید فکر می‌کرد فونت واقعاً ضخیم است و تیترها اصلاً ضخیم نمی‌شدند
// (بررسی‌شده در بایت‌کد Compose 1.7.2: synthesizeTypeface فقط وقتی
// فعال می‌شود که وزن فونتِ انتخاب‌شده از وزن درخواستی کمتر باشد).
// حرف لاتین با فونت Inter همراه اپ رندر می‌شود (LocalLatin)؛ مجوز هر دو
// فونت در assets/fonts/FONT-NOTE.txt. اگر فایلی نباشد فونت پیش‌فرض.
fun loadFontFamily(ctx: Context): FontFamily {
    val files = runCatching { ctx.assets.list("fonts")?.filter { (it.endsWith(".ttf", true) || it.endsWith(".otf", true)) && !it.startsWith("Inter", true) } }
        .getOrNull().orEmpty()
    if (files.isEmpty()) return FontFamily.Default
    fun weightOf(n: String) = when {
        n.contains("extrabold", true) -> FontWeight.ExtraBold
        n.contains("semibold", true) -> FontWeight.SemiBold
        n.contains("bold", true) -> FontWeight.Bold
        n.contains("medium", true) -> FontWeight.Medium
        n.contains("light", true) -> FontWeight.Light
        else -> FontWeight.Normal
    }
    // تک‌فایل: فقط Normal معرفی می‌شود (دلیل بالا)؛ چندفایل: وزن از نام فایل.
    val fonts = if (files.size == 1) listOf(Font("fonts/${files[0]}", ctx.assets, FontWeight.Normal))
    else files.map { Font("fonts/$it", ctx.assets, weightOf(it)) }
    return FontFamily(fonts)
}

// فونت لاتین (Inter — OFL): فقط برای متن‌های انگلیسی؛ وزن‌ها واقعی‌اند
// (Regular/SemiBold/Bold) و نیازی به fake bold ندارند.
fun loadLatinFamily(ctx: Context): FontFamily {
    val files = runCatching { ctx.assets.list("fonts")?.filter { it.startsWith("Inter", true) && (it.endsWith(".ttf", true) || it.endsWith(".otf", true)) } }
        .getOrNull().orEmpty()
    if (files.isEmpty()) return FontFamily.Default
    fun weightOf(n: String) = when {
        n.contains("extrabold", true) -> FontWeight.ExtraBold
        n.contains("semibold", true) -> FontWeight.SemiBold
        n.contains("bold", true) -> FontWeight.Bold
        n.contains("medium", true) -> FontWeight.Medium
        else -> FontWeight.Normal
    }
    return FontFamily(files.map { Font("fonts/$it", ctx.assets, weightOf(it)) })
}

private val LocalLatin = compositionLocalOf<FontFamily> { FontFamily.Default }

// متن مخلوط فارسی/لاتین: توکن‌های لاتین (نام موتور/مدل، PNG ،U2-Net، ×، AI)
// با فونت Inter و بقیه متن با فونت پیش‌فرض (ایرانیان سنس) رندر می‌شوند.
private val LATIN_TOKEN = Regex("[A-Za-z0-9×]+(?:[\\-.][A-Za-z0-9×]+)*")
fun mixedText(text: String, latin: FontFamily): AnnotatedString {
    val b = AnnotatedString.Builder()
    var idx = 0
    for (m in LATIN_TOKEN.findAll(text)) {
        if (m.range.first > idx) b.append(text.substring(idx, m.range.first))
        b.withStyle(SpanStyle(fontFamily = latin)) { append(m.value) }
        idx = m.range.last + 1
    }
    if (idx < text.length) b.append(text.substring(idx))
    return b.toAnnotatedString()
}

private fun Typography.withFont(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f), headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f), bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f)
)

class Sample(val label: String, val file: String, val website: String)

// ───────── پیش‌تنظیم‌های اندازه خروجی (عرض × ارتفاع) ─────────
internal val SIZE_PRESETS = listOf(1000 to 1000, 1080 to 1350, 1080 to 1920)
internal val SIZE_LABELS = listOf("مربع ۱۰۰۰", "عمودی ۱۰۸۰×۱۳۵۰", "استوری ۱۰۸۰×۱۹۲۰")

data class BatchItem(
    val name: String,
    val result: ProcessedResult? = null,
    val link: String? = null,
    val host: String = "",
    val busy: Boolean = false,
    val error: String? = null
)
private val SAMPLE_DEFS = listOf(
    Triple("sneakers", "کفش ورزشی", "https://rezonixshop.mynameusrnr.workers.dev/#shop"),
    Triple("headphones", "هدفون بی‌سیم", "https://technolife.ir/headphone"),
    Triple("perfume", "شیشه ادکلن لوکس", "https://shafapharmacy.com/perfume"),
    Triple("smartwatch", "ساعت هوشمند", "https://mobit.ir/smartwatch")
)
private fun loadSamples(ctx: Context): List<Sample> {
    val files = runCatching { ctx.assets.list("samples")?.toList() }.getOrNull().orEmpty()
    return SAMPLE_DEFS.mapNotNull { (prefix, label, site) ->
        files.firstOrNull { it.startsWith(prefix, true) }?.let { Sample(label, "samples/$it", site) }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (CookieHandler.getDefault() == null) CookieHandler.setDefault(CookieManager())
        // موتور AI آفلاین: فقط Context برنامه را نگه می‌دارد؛
        // لود مدل در اولین پردازش عکس و روی رشته پس‌زمینه انجام می‌شود.
        AiSegmenter.init(applicationContext)
        val family = loadFontFamily(this)
        val latin = loadLatinFamily(this)
        setContent {
            // تم از ViewModel خوانده می‌شود تا با چرخش گوشی و باز شدن دوباره اپ حفظ شود
            val vm: AnikViewModel = viewModel()
            val pal = if (vm.darkTheme) DarkPal else LightPal
            val scheme = if (vm.darkTheme) darkColorScheme(primary = pal.accent, background = pal.page, surface = pal.page)
            else lightColorScheme(primary = pal.accent, background = pal.page, surface = pal.page)
            val view = LocalView.current
            SideEffect {
                val w = (view.context as Activity).window
                w.statusBarColor = pal.page.toArgb(); w.navigationBarColor = pal.page.toArgb()
                WindowCompat.getInsetsController(w, view).apply {
                    isAppearanceLightStatusBars = !vm.darkTheme; isAppearanceLightNavigationBars = !vm.darkTheme
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalPal provides pal, LocalLatin provides latin) {
                MaterialTheme(colorScheme = scheme, typography = Typography().withFont(family)) {
                    Surface(Modifier.fillMaxSize(), color = pal.page) {
                        AnikScreen()
                    }
                }
            }
        }
    }
}

@Composable
fun AnikScreen() {
    val P = LocalPal.current
    val Latin = LocalLatin.current
    val ctx = LocalContext.current
    val vm: AnikViewModel = viewModel()
    val scope = rememberCoroutineScope()
    val samples = remember { loadSamples(ctx) }

    // بیشتر/کمتر (v3.9): تنظیمات ثانویه (لینک، خروجی، سایه، اندازه، شفافیت)
    // پشت دکمه «بیشتر» پنهان‌اند تا خانه همیشه خلوت بماند؛ بسته به‌صورت پیش‌فرض.
    var showMore by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) { runCatching { BitmapUtils.decode(ctx, uri) }.getOrNull() }
            vm.applyImage(bmp, uri.lastPathSegment?.substringAfterLast('/') ?: "تصویر محصول")
        }
    }

    // پردازش دسته‌ای: تا ۶ عکس، هرکدام با همان تنظیمات فعلی
    val batchPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        vm.startBatch(uris)
    }

    LaunchedEffect(vm.toastMsg) { if (vm.toastMsg != null) { delay(3500); vm.toastMsg = null } }

    LaunchedEffect(vm.websiteUrl) { vm.detectWebsite(vm.websiteUrl) }

    // رندر مجدد زنده با تغییر سایه/حالت/رنگ/اندازه/شفافیت/تم (جداسازی دوباره انجام نمی‌شود)
    LaunchedEffect(vm.shadow, vm.mode, vm.brandColor, vm.transparent, vm.sizePreset, vm.siteTheme) {
        vm.refreshRender()
    }

    // پیش‌نمایش «قبل» هم‌تراز با خروجی — همان جایگذاری رندر، نه کشش مربع
    val srcPreview = remember(vm.prepared, vm.sizePreset, vm.shadow) {
        val pr = vm.prepared ?: return@remember null
        val (w, h) = SIZE_PRESETS[vm.sizePreset]
        ImageProcessor.buildBeforePreview(pr, w, h, vm.shadow)
    }
    DisposableEffect(srcPreview) {
        onDispose { try { if (srcPreview != null && !srcPreview.isRecycled) srcPreview.recycle() } catch (_: Throwable) { } }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // ───── هدر ─────
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LogoBox()
                    Column {
                        Text("آنیک", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = P.title)
                        Text("استودیو ساخت عکس محصول", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = P.dim)
                    }
                }
                // تغییر تم (تیره/روشن) — انتخاب ذخیره می‌شود
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(P.cardSolid)
                        .border(1.dp, P.cardBorder, CircleShape)
                        .clickable { vm.updateDarkTheme(!vm.darkTheme) },
                    contentAlignment = Alignment.Center
                ) {
                    // آیکون تم (پولیش v3.9.1 — برداری، نه ایموجی): در تم تیره
                    // ماه و در تم روشن خورشید (وضعیت فعلی)؛ دقیقاً مثل پیش‌نمایش.
                    Canvas(Modifier.size(18.dp)) {
                        val c = center
                        if (vm.darkTheme) {
                            // هلال ماه: دایره + دایره هم‌رنگ پس‌زمینه دکمه
                            drawCircle(color = P.dim, radius = 7.dp.toPx(), center = c)
                            drawCircle(color = P.cardSolid, radius = 6.dp.toPx(), center = c + Offset(3.dp.toPx(), -2.dp.toPx()))
                        } else {
                            // خورشید: دایره + ۸ پرتو
                            drawCircle(color = P.dim, radius = 5.dp.toPx(), center = c)
                            for (k in 0 until 8) {
                                val a = (k * 45f) * (PI.toFloat() / 180f)
                                val r1 = 8.dp.toPx(); val r2 = 11.5.dp.toPx()
                                drawLine(
                                    color = P.dim,
                                    start = c + Offset(cos(a) * r1, sin(a) * r1),
                                    end = c + Offset(cos(a) * r2, sin(a) * r2),
                                    strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = P.headerBorder)

            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(AnikUi.sectionGap)) {

                // ───── هیرو (v3.9.1 — بازطراحی «استودیو»: تیتر بزرگ‌تر ۲۶sp با
                // وزن Bold (نه ExtraBold — ضخیم‌سازی مصنوعی روی ایرانیان سنس
                // در اندازه بزرگ روی گوشی بد دیده می‌شد)، کلمه «حرفه‌ای»
                // فیروزه‌ای، نشان با نقطه فیروزه‌ای و یک خط فیروزه‌ای کوتاه
                // زیر تیتر؛ همه متن با توکن title/label خواناست) ─────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(P.selRow)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(P.accent))
                        Text(
                            "استودیو هوش مصنوعی آفلاین", color = P.dim,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        buildAnnotatedString {
                            append("عکس محصول، ")
                            withStyle(SpanStyle(color = P.accentText)) { append("حرفه‌ای") }
                        },
                        fontSize = 26.sp, fontWeight = FontWeight.Bold, color = P.title,
                        letterSpacing = (-0.5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "پس‌زمینه را جدا کن — بدون اینترنت، بدون خروج عکس از گوشی",
                        fontSize = 12.sp, fontWeight = FontWeight.Medium, color = P.dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    // خط فیروزه‌ای کوتاه — امضای بصری هیرو
                    Box(
                        Modifier.width(40.dp).height(3.dp)
                            .clip(RoundedCornerShape(50)).background(P.accent)
                            .align(Alignment.End)
                    )
                }

                // ───── ۱. انتخاب عکس (v3.9 — ردیف افقی ۷۶dp: دایره + متن‌ها + دکمه
                // فراخوان فیروزه‌ای؛ فیروزه‌ای فقط همین‌جاست) ─────
                Column {
                    val sb = vm.srcBitmap
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .then(
                                if (sb != null) Modifier.border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.cardRadius))
                                else Modifier.dashedBorder(P.focusBorder, 2.dp, AnikUi.cardRadius)
                            )
                            .clickable { picker.launch("image/*") }.padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sb != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Image(sb.asImageBitmap(), null,
                                    Modifier.size(64.dp).clip(RoundedCornerShape(AnikUi.chipRadius)).border(1.dp, P.dropBorder, RoundedCornerShape(AnikUi.chipRadius)).background(Color.White),
                                    contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f)) {
                                    Text("✅ عکس انتخاب شد", color = P.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(mixedText(vm.imageName.ifBlank { "تصویر محصول" }, Latin), color = P.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("برای تغییر عکس کلیک کنید", color = P.link, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(44.dp).clip(CircleShape).background(P.selRow), contentAlignment = Alignment.Center) { Text("⬆", color = P.text, fontSize = 22.sp) }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("انتخاب عکس محصول", color = P.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("از گالری گوشی انتخاب کنید", color = P.dimmer, fontSize = 11.sp)
                                }
                                // دکمه فراخوان: باکس بیرونی خودش کلیک‌پذیر است؛ این فقط ظاهر دکمه است
                                Box(
                                    Modifier.width(112.dp).height(32.dp).clip(RoundedCornerShape(50)).background(P.accent),
                                    contentAlignment = Alignment.Center
                                ) { Text("انتخاب از گالری", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                        }
                    }
                    if (samples.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("نمونه‌های تست سریع (بدون پس‌زمینه اضافه):", color = P.dim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            samples.forEach { s ->
                                val thumb by produceState<Bitmap?>(null, s.file) { value = withContext(Dispatchers.IO) { BitmapUtils.decodeAsset(ctx, s.file, 200) } }
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(AnikUi.innerRadius))
                                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.innerRadius))
                                        .clickable {
                                            scope.launch {
                                                val bmp = withContext(Dispatchers.IO) { BitmapUtils.decodeAsset(ctx, s.file) }
                                                vm.applyImage(bmp, s.label)
                                                if (vm.websiteUrl.isBlank()) vm.websiteUrl = s.website
                                            }
                                        }.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(AnikUi.chipRadius)).background(Color.White)) {
                                        thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit) }
                                    }
                                    Text(s.label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = P.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // ───── موتور جداسازی (v3.9 — یک ردیف ۵ قرص کوچک + یک خط توضیح؛
                // بدون کارت — قرص‌ها مستقیم روی صفحه‌اند) ─────
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("موتور جداسازی")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "خودکار" to EnginePref.AUTO, "BiRefNet" to EnginePref.BIREFNET,
                            "ORMBG" to EnginePref.ORMBG, "U2NetP" to EnginePref.U2NETP,
                            "کلاسیک" to EnginePref.CLASSIC
                        ).forEach { (label, pref) ->
                            val sel = vm.enginePref == pref
                            Box(
                                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(AnikUi.chipRadius))
                                    .background(if (sel) P.selFill else P.card)
                                    .border(1.dp, if (sel) P.selFill else P.cardBorder, RoundedCornerShape(AnikUi.chipRadius))
                                    .clickable { vm.setEngine(pref) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mixedText(label, Latin), color = if (sel) P.onSel else P.segOff, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Text(
                        mixedText(
                            when (vm.enginePref) {
                                EnginePref.AUTO -> "بهترین مدل نصب‌شده به‌طور خودکار انتخاب می‌شود."
                                EnginePref.BIREFNET -> if (vm.birefnetInstalled) "BiRefNet فعال است؛ لبه‌ها با میانگین‌گیری آینه‌ای پایدارتر شده‌اند." else "BiRefNet نصب نیست؛ پایین همین صفحه دانلودش کن."
                                EnginePref.ORMBG -> if (vm.ormbgInstalled) "ORMBG فعال است؛ بهترین کیفیت جداسازی." else "ORMBG نصب نیست؛ پایین همین صفحه دانلودش کن."
                                EnginePref.U2NETP -> "مدل سبک داخل برنامه؛ همیشه آفلاین در دسترس است."
                                EnginePref.CLASSIC -> "بدون هوش مصنوعی؛ فقط موتور کلاسیک."
                            }, Latin
                        ),
                        color = P.dim, fontSize = 10.sp
                    )
                }

                // ───── دکمه ساخت (v3.9.1 — بلندتر و گردتر؛ وقتی فعال است
                // پرکننده روشن با متن جوهر، نه گرادیان فیروزه‌ای) ─────
                val canBuild = vm.srcBitmap != null && !vm.processing
                Box(
                    Modifier.fillMaxWidth().height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (canBuild) P.selFill else P.cardSolid)
                        .clickable(enabled = canBuild, onClickLabel = "ساخت عکس محصول") { vm.build() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (vm.processing) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = P.onSel, strokeWidth = 2.dp)
                            Text("در حال پردازش و ساخت سایه استودیویی...", color = P.onSel, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("✨ ساخت عکس محصول", color = if (canBuild) P.onSel else P.dimmer, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }

                // ───── بیشتر / کمتر (v3.9.1 — خط‌چین با متن وسط؛ به‌جای
                // دکمه قاب‌دار، سبک‌تر و شیک‌تر است) ─────
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clickable { showMore = !showMore },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(Modifier.weight(1f), color = P.cardBorder)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (showMore) "کمتر" else "بیشتر", color = P.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (showMore) "⌃" else "⌄", color = P.dim, fontSize = 13.sp)
                    }
                    HorizontalDivider(Modifier.weight(1f), color = P.cardBorder)
                }

                // ───── تنظیمات ثانویه (v3.9 — فقط وقتی «بیشتر» باز است؛ حالت باز
                // ممکن است اسکرول بخورد، چون روی تقاضاست) ─────
                if (showMore) {
                    // لینک سایت (اختیاری — برای تشخیص خودکار رنگ و تم برند)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("لینک سایت (اختیاری - برای تشخیص خودکار رنگ و تم برند)", color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = vm.websiteUrl, onValueChange = { vm.websiteUrl = it },
                                placeholder = { Text("https://rezonixshop.mynameusrnr.workers.dev/#shop", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = P.dimmer, maxLines = 1) },
                                textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = P.text, textAlign = TextAlign.Left),
                                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(AnikUi.innerRadius),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = P.input, unfocusedContainerColor = P.input,
                                    focusedBorderColor = P.focusBorder, unfocusedBorderColor = P.inputBorder
                                )
                            )
                        }
                        if (vm.websiteUrl.isNotBlank()) {
                            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (vm.detecting) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = P.link)
                                Text(vm.detectNote.ifBlank { "رنگ برند:" }, color = if (vm.detecting) P.link else P.label, fontSize = 11.sp, modifier = Modifier.weight(1f, false))
                                if (!vm.detecting) Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(vm.brandColor)).border(1.dp, Color(0x33FFFFFF), CircleShape))
                            }
                            vm.siteTheme?.let { th ->
                                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("اصلی" to th.primary, "فرعی" to th.secondary, "تاکید" to th.accent).forEach { (label, sc) ->
                                        Row(
                                            Modifier.clip(RoundedCornerShape(6.dp)).background(P.page)
                                                .border(1.dp, P.inputBorder, RoundedCornerShape(6.dp)).clickable { vm.setBrand(sc) }
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(Modifier.size(10.dp).clip(CircleShape).background(hexColor(sc)))
                                            Text("$label $sc", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = P.label)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // حالت خروجی + سایه استودیویی (v3.9.1 نهایی — کارت‌های گزینه تصویری
                    // به‌جای ردیف‌های قطعه‌ای که رضا «یه‌جوریه» می‌دید: هر گزینه پیش‌نمایش
                    // تصویری خودش را دارد — «ساده» کاغذ سفید، «برند» گرادیان برند؛
                    // سایه‌ها هم خودِ سایه را نشان می‌دهند. انتخاب‌شده: قاب فیروزه‌ای + تیک.
                    // رفتار و تنظیمات ذخیره‌شده دقیقاً همان قبلی است — فقط ظاهر عوض شده)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("خروجی", color = P.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OptionCard("ساده", vm.mode == BgMode.SIMPLE, { vm.mode = BgMode.SIMPLE }, Modifier.weight(1f)) { ModePreviewSimple() }
                            OptionCard("برند", vm.mode == BgMode.BRAND, { vm.mode = BgMode.BRAND }, Modifier.weight(1f)) { ModePreviewBrand() }
                        }
                        Text("سایه", color = P.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OptionCard("تماسی", vm.shadow == ShadowStyle.CONTACT, { vm.shadow = ShadowStyle.CONTACT }, Modifier.weight(1f)) { ShadowPreview(ShadowStyle.CONTACT) }
                            OptionCard("معلق", vm.shadow == ShadowStyle.FLOATING, { vm.shadow = ShadowStyle.FLOATING }, Modifier.weight(1f)) { ShadowPreview(ShadowStyle.FLOATING) }
                            OptionCard("آینه‌ای", vm.shadow == ShadowStyle.REFLECTION, { vm.shadow = ShadowStyle.REFLECTION }, Modifier.weight(1f)) { ShadowPreview(ShadowStyle.REFLECTION) }
                        }
                        if (vm.mode == BgMode.BRAND) {
                            HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(mixedText("کد رنگ دلخواه (HEX):", Latin), color = P.label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    OutlinedTextField(
                                        value = vm.hexText,
                                        onValueChange = {
                                            if (it.length <= 7) {
                                                vm.hexText = it.uppercase()
                                                if (Regex("^#?[0-9A-Fa-f]{6}$").matches(it.trim()))
                                                    vm.brandColor = it.trim().uppercase().let { v -> if (v.startsWith("#")) v else "#$v" }
                                            }
                                        },
                                        singleLine = true, modifier = Modifier.width(118.dp),
                                        textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = P.text, textAlign = TextAlign.Center),
                                        shape = RoundedCornerShape(AnikUi.controlRadius),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = P.page,
                                            unfocusedContainerColor = P.page,
                                            focusedBorderColor = P.focusBorder, unfocusedBorderColor = P.inputBorder
                                        )
                                    )
                                }
                            }
                            Box(Modifier.padding(horizontal = 6.dp)) { SwatchRow(EXTENDED_PALETTE, vm.brandColor, 24) { vm.setBrand(it) } }
                            if (vm.siteColors.isNotEmpty()) {
                                Column(Modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("رنگ‌های استخراج‌شده از سایت شما:", color = P.dim, fontSize = 10.sp)
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        vm.siteColors.forEach { sc ->
                                            Row(
                                                Modifier.clip(RoundedCornerShape(6.dp)).background(P.page)
                                                    .border(1.dp, P.inputBorder, RoundedCornerShape(6.dp)).clickable { vm.setBrand(sc) }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(Modifier.size(10.dp).clip(CircleShape).background(hexColor(sc)))
                                                Text(sc, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = P.label)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // اندازه خروجی + پس‌زمینه شفاف
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("اندازه خروجی")
                        SegRow(
                            label = null,
                            options = SIZE_LABELS,
                            selectedIdx = vm.sizePreset,
                            fontSize = 10.sp
                        ) { idx -> vm.sizePreset = idx }
                        HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(mixedText("پس‌زمینه شفاف (PNG)", Latin), color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = vm.transparent, onCheckedChange = { vm.transparent = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = P.onSel, checkedTrackColor = P.selFill, uncheckedThumbColor = P.dim, uncheckedTrackColor = P.inputBorder)
                            )
                        }
                    }

                    // ذخیره‌سازی (v3.9.1 — جدید: فرمت خروجی + ذخیره خودکار در
                    // گالری؛ هر دو پشت «بیشتر» تا خانه خلوت بماند)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("ذخیره‌سازی")
                        SegRow(
                            label = "فرمت",
                            options = listOf("PNG", "JPG"),
                            selectedIdx = if (vm.format == "JPG") 1 else 0,
                            fontSize = 12.sp
                        ) { idx -> vm.setFormat(if (idx == 0) "PNG" else "JPG") }
                        if (vm.transparent) {
                            Text("با پس‌زمینه شفاف، خروجی همیشه PNG ذخیره می‌شود.", color = P.dim, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
                        } else if (vm.format == "JPG") {
                            Text("JPG حجم فایل را خیلی کمتر می‌کند؛ برای اشتراک‌گذاری در فروشگاه مناسب‌تر است.", color = P.dim, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                        HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("ذخیره خودکار در گالری", color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("بعد از هر ساخت، عکس در گالری ذخیره شود", color = P.dim, fontSize = 10.sp)
                            }
                            Switch(
                                checked = vm.autoSave, onCheckedChange = { vm.setAutoSave(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = P.onSel, checkedTrackColor = P.selFill, uncheckedThumbColor = P.dim, uncheckedTrackColor = P.inputBorder)
                            )
                        }
                    }

                    // کیفیت خروجی (v3.9.2 — جدید: افزایش کیفیت موقع ذخیره؛
                    // فقط سوژه تقویت می‌شود، پس‌زمینه دست نمی‌خورد. اگر مدل
                    // Real-ESRGAN نصب باشد با هوش مصنوعی، وگرنه کلاسیک.
                    // خاموش به‌صورت پیش‌فرض؛ شدت و بزرگ‌نمایی ذخیره می‌شوند)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(P.card)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("کیفیت خروجی")
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("افزایش کیفیت", color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("بدون تغییر تصویر — فقط وضوح و جزئیات بیشتر", color = P.dim, fontSize = 10.sp)
                            }
                            Switch(
                                checked = vm.enhanceEnabled, onCheckedChange = { vm.setEnhanceEnabled(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = P.onSel, checkedTrackColor = P.selFill, uncheckedThumbColor = P.dim, uncheckedTrackColor = P.inputBorder)
                            )
                        }
                        HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f))
                        Text("شدت", color = P.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                        SegRow(
                            label = null,
                            options = listOf("کم", "متوسط", "زیاد"),
                            selectedIdx = when (vm.enhanceStrength) { "low" -> 0; "high" -> 2; else -> 1 },
                            fontSize = 12.sp
                        ) { idx -> vm.setEnhanceStrength(listOf("low", "medium", "high")[idx]) }
                        Text("بزرگ‌نمایی", color = P.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                        SegRow(
                            label = null,
                            options = listOf("۱×", "۲×"),
                            selectedIdx = vm.enhanceUpscale - 1,
                            fontSize = 12.sp
                        ) { idx -> vm.setEnhanceUpscale(idx + 1) }
                        Text(
                            "مدل هوش مصنوعی (Real-ESRGAN) را از «دانلود مدل‌ها» نصب کن",
                            color = P.dim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                // ───── دانلود مدل‌ها (v3.9 — گرید دو ستونه حذف شد؛ دو قرص کوچک
                // کنار هم در پایین صفحه؛ نصب/دانلود/لغو/حذف همان منطق قبلی است) ─────
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("دانلود مدل‌ها", color = P.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DownloadPill(
                            name = "BiRefNet-Lite", sizeText = "۱۶۳ مگ",
                            installed = vm.birefnetInstalled, busy = vm.birefnetBusy, progress = vm.birefnetProgress,
                            onAction = { if (vm.birefnetInstalled) vm.removeBirefnet() else vm.downloadBirefnet() },
                            onCancel = { vm.cancelBirefnetDownload() },
                            modifier = Modifier.weight(1f)
                        )
                        DownloadPill(
                            name = "ORMBG", sizeText = "۱۷۶ مگ",
                            installed = vm.ormbgInstalled, busy = vm.ormbgBusy, progress = vm.ormbgProgress,
                            onAction = { if (vm.ormbgInstalled) vm.removeOrmbg() else vm.downloadOrmbg() },
                            onCancel = { vm.cancelOrmbgDownload() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // v3.9.2: قرص دانلود Real-ESRGAN (۵ مگ — هوش مصنوعی) — فقط
                    // وقتی «بیشتر» باز است؛ خانه بسته ۵۹۹dp می‌ماند.
                    if (showMore) {
                        DownloadPill(
                            name = "Real-ESRGAN", sizeText = "۵ مگ — هوش مصنوعی",
                            installed = vm.realesrInstalled, busy = vm.realesrBusy, progress = vm.realesrProgress,
                            onAction = { if (vm.realesrInstalled) vm.removeRealesr() else vm.downloadRealesr() },
                            onCancel = { vm.cancelRealesrDownload() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "بدون دانلود، مدل سبک داخل برنامه استفاده می‌شود.",
                        color = P.dim, fontSize = 10.sp
                    )
                }

                // ───── ۷. نتیجه ─────
                vm.result?.let { res ->
                    val (pw, ph) = SIZE_PRESETS[vm.sizePreset]
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.resultBg)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(mixedText("🖼 خروجی آماده ($pw × $ph px)", Latin), color = P.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.compare) P.selFill else P.cardSolid)
                                        .border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
                                        .clickable { vm.compare = !vm.compare; if (vm.compare) vm.refineMode = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("👁 مقایسه", fontSize = 11.sp, color = if (vm.compare) P.onSel else P.label) }
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.refineMode) P.selFill else P.cardSolid)
                                        .border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
                                        .clickable { vm.refineMode = !vm.refineMode; if (vm.refineMode) vm.compare = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("✏️ اصلاح", fontSize = 11.sp, color = if (vm.refineMode) P.onSel else P.label) }
                            }
                        }
                        if (vm.refineMode) {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("روی قسمتی که اشتباه جدا شده بزن:", color = P.dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.refineFg) P.success else P.cardSolid)
                                        .clickable { vm.refineFg = true }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("محصول", fontSize = 11.sp, color = if (vm.refineFg) P.onSuccess else P.label, fontWeight = FontWeight.Bold) }
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (!vm.refineFg) P.danger else P.cardSolid)
                                        .clickable { vm.refineFg = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("پس‌زمینه", fontSize = 11.sp, color = if (!vm.refineFg) P.onDanger else P.label, fontWeight = FontWeight.Bold) }
                            }
                        }
                        if (vm.recentView != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("در حال نمایش یکی از خروجی‌های اخیر", color = P.warning, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Text("بازگشت به خروجی فعلی", color = P.link, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { vm.recentView = null })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        BoxWithConstraints(
                            Modifier.fillMaxWidth().aspectRatio(pw.toFloat() / ph)
                                .clip(RoundedCornerShape(AnikUi.innerRadius)).border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.innerRadius))
                                .background(P.page)
                        ) {
                            val previewWpx = with(LocalDensity.current) { maxWidth.toPx() }
                            val previewWidthDp = maxWidth.value
                            val shown = vm.recentView ?: res.bitmap
                            if (vm.recentView == null && vm.compare && srcPreview != null) {
                                // مقایسه قبل/بعد (v3.5 — بازطراحی کامل؛ جزئیات در CompareOverlay)
                                CompareOverlay(
                                    before = srcPreview, after = shown,
                                    pos = vm.comparePos, onPosChange = { vm.comparePos = it },
                                    previewWpx = previewWpx
                                )
                            } else {
                                Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                            if (vm.recentView == null && vm.refineMode) {
                                Box(Modifier.fillMaxSize().pointerInput(vm.prepared, vm.result, vm.refineFg) {
                                    detectTapGestures { off -> vm.refineAt(off, previewWpx, previewWidthDp) }
                                })
                                if (vm.refining) {
                                    Box(Modifier.fillMaxSize().background(P.page.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 3.dp)
                                    }
                                }
                            }
                            Text(
                                "$pw × $ph · ${vm.effectiveFormat} · ${res.engine}" + if (vm.transparent) " · شفاف" else "",
                                color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xBF000000)).padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                            if (res.mode == BgMode.BRAND && res.brandColor != null && vm.recentView == null && !vm.compare) {
                                Row(
                                    Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(P.codeBg).padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(hexColor(res.brandColor)))
                                    Text(res.brandColor, color = P.codeText, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        res.note?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(mixedText("⚠️ $it", Latin), color = P.warning, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { vm.saveResult() },
                                enabled = !vm.saving,
                                modifier = Modifier.weight(1f).height(AnikUi.smallButtonHeight), shape = RoundedCornerShape(AnikUi.controlRadius),
                                colors = ButtonDefaults.buttonColors(containerColor = P.selFill, contentColor = P.onSel)
                            ) {
                                if (vm.saving) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = P.onSel)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (vm.enhanceEnabled) "در حال افزایش کیفیت و ذخیره..." else "در حال ذخیره...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                } else Text("💾 دانلود ${vm.effectiveFormat}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { vm.getLink() }, enabled = !vm.linkBusy,
                                modifier = Modifier.weight(1f).height(AnikUi.smallButtonHeight), shape = RoundedCornerShape(AnikUi.controlRadius),
                                border = androidx.compose.foundation.BorderStroke(1.dp, P.inputBorder),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = P.cardSolid, contentColor = P.label)
                            ) {
                                if (vm.linkBusy) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = P.text)
                                    Spacer(Modifier.width(6.dp)); Text("در حال آپلود...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                } else Text("🔗 دریافت لینک", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        vm.linkUrl?.let { url ->
                            Spacer(Modifier.height(12.dp))
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius)).background(P.codeBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(mixedText("لینک مستقیم تصویر ($vm.linkHost) — برای تگ <img> سایت:", Latin), color = P.codeText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(url, color = P.codeSuccess, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(P.codeBg).padding(horizontal = 10.dp, vertical = 8.dp))
                                    }
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(P.cardSolid).clickable { Share.copy(ctx, url); vm.toast("لینک کپی شد!") }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text("کپی آدرس", fontSize = 10.sp, color = P.label, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Text(
                                    "</> کپی تگ آماده <img loading=\"lazy\"> برای سرعت سایت", color = P.codeLink, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.clickable {
                                        Share.copy(ctx, "<img src=\"$url\" alt=\"${vm.imageName.ifBlank { "Product" }}\" width=\"1000\" height=\"1000\" loading=\"lazy\" decoding=\"async\" />")
                                        vm.toast("کد تگ <img> بهینه‌شده برای سرعت سایت کپی شد!")
                                    }
                                )
                            }
                        }
                        vm.linkError?.let { err ->
                            Spacer(Modifier.height(12.dp))
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius)).background(P.danger.copy(alpha = 0.2f)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("آپلود انجام نشد. جزئیات خطا:", color = P.danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                SelectionContainer { Text(err, color = P.label, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                                Text("عکس همچنان با «دانلود» ذخیره می‌شود.", color = P.dim, fontSize = 10.sp)
                            }
                        }
                    }
                }

                // ───── ۸. پردازش دسته‌ای ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AnikUi.innerGap)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("پردازش دسته‌ای", color = P.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("تا ۶ عکس با همان تنظیمات فعلی", color = P.dim, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (vm.batchBusy) {
                                Button(
                                    onClick = { vm.cancelBatch() },
                                    shape = RoundedCornerShape(AnikUi.chipRadius), modifier = Modifier.height(40.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = P.dangerFill, contentColor = Color.White)
                                ) { Text("لغو", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            }
                            Button(
                                onClick = { batchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !vm.batchBusy,
                                shape = RoundedCornerShape(AnikUi.chipRadius), modifier = Modifier.height(40.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = P.selFill, contentColor = P.onSel)
                            ) { Text(if (vm.batchBusy) "در حال پردازش..." else "انتخاب چند عکس", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    vm.batchItems.forEachIndexed { idx, item ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius)).background(P.page).border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.innerRadius)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(52.dp).clip(RoundedCornerShape(AnikUi.chipRadius)).background(Color.White), contentAlignment = Alignment.Center) {
                                    item.result?.let { Image(it.bitmap.asImageBitmap(), null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit) }
                                        ?: Text(if (item.error != null) "⚠️" else "⏳", fontSize = 16.sp)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, color = P.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        item.error ?: if (item.result != null) "آماده · ${item.result.engine}" else "در حال پردازش...",
                                        color = if (item.error != null) P.danger else P.dim, fontSize = 11.sp, maxLines = 2
                                    )
                                }
                                if (item.result != null) {
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(P.cardSolid).clickable { vm.batchSave(idx) }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text("💾", fontSize = 14.sp)
                                    }
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(P.cardSolid).clickable { vm.batchLink(idx) }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        if (item.busy) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = P.success)
                                        else Text("🔗", fontSize = 14.sp)
                                    }
                                }
                            }
                            item.link?.let { url ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(url, color = P.success, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(P.chipBg).padding(horizontal = 10.dp, vertical = 6.dp))
                                    }
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(P.cardSolid).clickable { Share.copy(ctx, url); vm.toast("لینک کپی شد!") }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text("کپی", fontSize = 10.sp, color = P.label, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }

                // ───── خروجی‌های اخیر ─────
                if (vm.recents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("خروجی‌های اخیر:", color = P.dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vm.recents.forEach { bmp ->
                                Image(
                                    bmp.asImageBitmap(), null,
                                    Modifier.size(80.dp).clip(RoundedCornerShape(AnikUi.innerRadius)).border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.innerRadius))
                                        .background(Color.White)
                                        .clickable { vm.recentView = bmp },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        // ───── Toast ─────
        vm.toastMsg?.let { m ->
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(50)).background(P.page.copy(alpha = 0.95f)).border(1.dp, P.cardSolid, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(P.success.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Text("✓", color = P.success, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Text(m, color = P.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f, false))
            }
        }
    }
}

@Composable
private fun LogoBox() {
    val P = LocalPal.current
    // لوگو (v3.9.1 نهایی — مونوگرام A؛ حرف A بزرگ + خط عرضی فیروزه‌ای؛
    // همان نشانه آیکون لانچر است، فقط بدون واژه‌نمای ANIK — تیتر «آنیک»
    // کنارش هست. ساق‌ها هم‌رنگ تیتر (در هر دو تم خوانا)، خط عرضی فیروزه‌ای.
    Canvas(Modifier.size(36.dp)) {
        val u = size.width / 36f // px per dp
        val stroke = 2.7.dp.toPx()
        val cross = 2.1.dp.toPx()
        // دو ساق A: راس (۱۸، ۹٫۷)، پاها (۱۲٫۱، ۲۷) و (۲۳٫۹، ۲۷)
        drawLine(P.title, Offset(12.1f * u, 27f * u), Offset(18f * u, 9.7f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(P.title, Offset(23.9f * u, 27f * u), Offset(18f * u, 9.7f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        // خط عرضی فیروزه‌ای: (۱۴٫۵، ۲۱٫۲) تا (۲۱٫۵، ۲۱٫۲)
        drawLine(P.accentText, Offset(14.5f * u, 21.2f * u), Offset(21.5f * u, 21.2f * u), strokeWidth = cross, cap = StrokeCap.Round)
    }
}

// کارت گزینه تصویری (v3.9.1 نهایی — «خروجی» و «سایه»): هر گزینه یک صحنه
// کوچک از خودش را نشان می‌دهد؛ ناحیه پیش‌نمایش در هر دو تم «کاغذ استودیو»
// روشن است تا سایه‌ها خوانا باشند. انتخاب‌شده: قاب فیروزه‌ای ۲dp + تیک
// سفید روی دایره فیروزه‌ای (بالا-انتها)؛ بقیه خنثی. رفتار همان قبلی است.
@Composable
private fun OptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable BoxScope.() -> Unit
) {
    val P = LocalPal.current
    Column(
        modifier
            .clip(RoundedCornerShape(AnikUi.innerRadius))
            .background(P.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) P.accent else P.cardBorder, RoundedCornerShape(AnikUi.innerRadius))
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(56.dp)
                .clip(RoundedCornerShape(8.dp)).background(StudioPaper),
            contentAlignment = Alignment.Center
        ) {
            preview()
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(18.dp)
                        .clip(CircleShape).background(P.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(label, color = if (selected) P.title else P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// کاغذ استودیو: سطح روشن پیش‌نمایش گزینه‌ها — در هر دو تم ثابت است تا
// سایه و محصول تیره روی آن خوانا باشد (مثل کاغذ عکس).
private val StudioPaper = Color(0xFFEFEFE9)
private val StudioInk = Color(0xFF101012)

// پیش‌نمایش «ساده»: کاغذ سفید با یک مربع کوچک محصول تیره روی آن
@Composable
private fun ModePreviewSimple() {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)
            .border(1.dp, Color(0xFFD5D5CE), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF3A3A3A)))
    }
}

// پیش‌نمایش «برند»: گرادیان برند با مربع سفید محصول روی آن
@Composable
private fun ModePreviewBrand() {
    val P = LocalPal.current
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(P.accent, P.accentDark))),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
    }
}

// پیش‌نمایش سایه‌ها: مربع محصول جوهر + خودِ سایه روی کاغذ استودیو
@Composable
private fun ShadowPreview(style: ShadowStyle) {
    Box(Modifier.size(48.dp, 44.dp), contentAlignment = Alignment.Center) {
        when (style) {
            ShadowStyle.CONTACT -> {
                // تماسی: سایه کوتاه و تیره دقیقاً زیر مربع
                Box(Modifier.size(30.dp, 5.dp).offset(y = 15.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)))
                Box(Modifier.size(28.dp).offset(y = -2.dp).clip(RoundedCornerShape(5.dp)).background(StudioInk))
            }
            ShadowStyle.FLOATING -> {
                // معلق: مربع بالاتر، سایه بزرگ‌تر و محوتر پایین‌تر
                Box(Modifier.size(38.dp, 7.dp).offset(y = 16.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.22f)))
                Box(Modifier.size(28.dp).offset(y = -8.dp).clip(RoundedCornerShape(5.dp)).background(StudioInk))
            }
            ShadowStyle.REFLECTION -> {
                // آینه‌ای: مربع بالا + بازتاب وارونه و محو پایین
                Box(Modifier.size(24.dp).offset(y = -10.dp).clip(RoundedCornerShape(4.dp)).background(StudioInk))
                Box(
                    Modifier.size(24.dp).offset(y = 10.dp)
                        .graphicsLayer { scaleY = -1f; alpha = 0.25f }
                        .clip(RoundedCornerShape(4.dp)).background(StudioInk)
                )
            }
        }
    }
}

// ردیف قطعه‌ای (v3.9 — یک نوار خنثی با گزینه‌ها؛ گزینه انتخاب‌شده پرکننده
// روشن با متن جوهر است. برچسب داخلی («خروجی»/«سایه») با فاصله از لبه کارت
// قرار می‌گیرد تا بریده نشود — در رندر پیش‌نمایش اول برچسب‌ها تنگ بودند).
// برای اندازه خروجی هم همین ردیف با label=null استفاده می‌شود.
@Composable
private fun SegRow(
    label: String?,
    options: List<String>,
    selectedIdx: Int,
    fontSize: TextUnit,
    onSelect: (Int) -> Unit
) {
    val P = LocalPal.current
    val Latin = LocalLatin.current
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(AnikUi.chipRadius))
            .background(P.segBg)
            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.chipRadius)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (label != null) {
            Text(
                label, color = P.dim, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.width(48.dp).padding(start = 8.dp),
                maxLines = 1
            )
        }
        options.forEachIndexed { idx, opt ->
            val sel = idx == selectedIdx
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                    .background(if (sel) P.selFill else Color.Transparent)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    mixedText(opt, Latin),
                    color = if (sel) P.onSel else P.segOff,
                    fontSize = fontSize, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// قرص دانلود مدل (v3.9.1 — بلندتر ۵۲dp تا خط دوم (اندازه/وضعیت) کامل
// دیده شود؛ در v3.9 قرص ۳۸dp بود و خط دوم از لبه پایین بریده می‌شد.
// نام با توکن title، اندازه ۱۰sp)
@Composable
private fun DownloadPill(
    name: String, sizeText: String,
    installed: Boolean, busy: Boolean, progress: Float,
    onAction: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier
) {
    val P = LocalPal.current
    val Latin = LocalLatin.current
    Box(
        modifier.height(52.dp).clip(RoundedCornerShape(AnikUi.chipRadius))
            .background(P.card)
            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.chipRadius))
            .clickable(enabled = !busy) { onAction() },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(mixedText(name, Latin), color = P.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (busy) "${(progress * 100).toInt().toFaDigits()}٪"
                    else if (installed) "نصب شده" else sizeText,
                    color = if (installed && !busy) P.success else P.dim,
                    fontSize = 10.sp, maxLines = 1
                )
            }
            if (busy) {
                Text("✕", color = P.danger, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onCancel() })
            } else if (installed) {
                Text("✓", color = P.success, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("↓", color = P.dim, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SwatchRow(colors: List<String>, selected: String, size: Int, onPick: (String) -> Unit) {
    val P = LocalPal.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { c ->
            val isSel = selected.equals(c, true)
            Box(
                Modifier.size(size.dp).clip(CircleShape).background(hexColor(c))
                    .border(if (isSel) 2.dp else 1.dp, if (isSel) P.text else P.inputBorder, CircleShape)
                    .clickable { onPick(c) }
            )
        }
    }
}

/**
 * مقایسه قبل/بعد (v3.5 — بازطراحی کامل):
 * - هر دو عکس با همان اندازه و همان ContentScale.Fit رسم می‌شوند → هم‌ترازی
 *   دقیق در هر نسبت تصویر و بعد از چرخش گوشی.
 * - جعبه LTR است؛ در نسخه قبل برش «قبل» از راست (شروع RTL) و خط جداکننده
 *   از چپ حساب می‌شد و با هم نمی‌خواندند (علت نامرتبی مقایسه).
 * - کشیدن روی کل پیش‌نمایش کار می‌کند؛ دستگیره ناحیه لمسی ۴۴dp دارد.
 * - چیپ «قبل»/«بعد» و درصد نمایان «بعد» همیشه دیده می‌شوند.
 */
@Composable
private fun CompareOverlay(
    before: Bitmap, after: Bitmap,
    pos: Float, onPosChange: (Float) -> Unit, previewWpx: Float
) {
    val posState = rememberUpdatedState(pos)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        onPosChange((posState.value + dragAmount / previewWpx).coerceIn(0.05f, 0.95f))
                    }
                }
        ) {
            // بعد — کامل
            Image(after.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            // قبل — بریده‌شده از چپ، با همان جایگذاری «بعد»
            Box(Modifier.fillMaxHeight().fillMaxWidth(pos).clipToBounds()) {
                Image(before.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            // خط جداکننده
            Box(
                Modifier.fillMaxHeight().width(2.dp)
                    .offset { IntOffset((pos * previewWpx).roundToInt(), 0) }
                    .background(Color.White)
            )
            // دستگیره (ناحیه لمسی ۴۴dp)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier.offset { IntOffset((pos * previewWpx).roundToInt() - with(density) { 22.dp.toPx() }.roundToInt(), 0) }
                        .size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.95f))
                            .border(2.dp, Color(0xFF0F172A), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text("↔", color = Color(0xFF0F172A), fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                }
            }
            // چیپ‌ها
            Text(
                "قبل", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color(0xBF000000)).padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Text(
                "بعد", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color(0xBF000000)).padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Text(
                "بعد ${((1f - pos) * 100).toInt().toFaDigits()}٪", color = Color.White, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color(0xBF000000)).padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

// عنوان بخش (v3.9.1): توکن title + وزن Bold (نه ExtraBold — ضخیم‌سازی
// مصنوعی روی ایرانیان سنس در اندازه بزرگ روی گوشی بد دیده می‌شد).
@Composable
private fun SectionTitle(text: String) {
    val P = LocalPal.current
    Text(
        text, color = P.title, fontSize = 15.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}
