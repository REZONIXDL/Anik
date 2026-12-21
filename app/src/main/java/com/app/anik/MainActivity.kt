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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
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
import kotlin.math.roundToInt

// ───────── پالت رنگ (v3.6: الهام از اسکرین‌شات آویرا — تیره گرم مینیمال + طلایی) ─────────
// کنتراست با اسکریپت WCAG بررسی شده (2026-12-21)؛ همه جفت‌های متنی ≥ 4.5:1:
// تیره: متن/صفحه 17.15، کم‌رنگ/صفحه 7.89، کم‌رنگ‌تر/صفحه 5.43، سفید/روی اکسنت 5.45؛
// روشن: متن/صفحه 16.11، کم‌رنگ/صفحه 6.27، کم‌رنگ‌تر/صفحه 4.78، سفید/روی اکسنت 6.29،
// موفقیت/صفحه 4.60. اکسنت طلایی تیره است تا متن سفید روی آن خوانا بماند.
class Pal(
    val dark: Boolean,
    val page: Color, val headerBorder: Color, val text: Color, val dim: Color,
    val dimmer: Color, val label: Color, val card: Color, val cardSolid: Color,
    val cardBorder: Color, val input: Color, val inputBorder: Color,
    val selRow: Color, val segBg: Color, val segOff: Color, val dropBg: Color,
    val dropBorder: Color, val resultBg: Color, val chipBg: Color,
    val accent: Color, val success: Color, val link: Color,
    val danger: Color, val warning: Color
)

private val DarkPal = Pal(
    dark = true,
    page = Color(0xFF111110), headerBorder = Color(0xFF262622),
    text = Color(0xFFF5F4EE), dim = Color(0xFFA9A89D), dimmer = Color(0xFF8B8A7E),
    label = Color(0xFFD9D8CE), card = Color(0xFF1D1D1A), cardSolid = Color(0xFF1D1D1A),
    cardBorder = Color(0xFF2E2E29), input = Color(0xFF1D1D1A), inputBorder = Color(0xFF3A3A34),
    selRow = Color(0xFF2A2517), segBg = Color(0xFF141412), segOff = Color(0xFFA9A89D),
    dropBg = Color(0xFF1D1D1A), dropBorder = Color(0xFF3A3A34),
    resultBg = Color(0xFF171713), chipBg = Color(0xFF0B0B0A),
    accent = Color(0xFF7A6830), success = Color(0xFF4ADE80), link = Color(0xFF7FB3F5),
    danger = Color(0xFFF87171), warning = Color(0xFFFBBF24)
)

private val LightPal = Pal(
    dark = false,
    page = Color(0xFFF7F5EF), headerBorder = Color(0xFFE5E2D8),
    text = Color(0xFF1A1917), dim = Color(0xFF5C5B52), dimmer = Color(0xFF6E6D63),
    label = Color(0xFF3A3933), card = Color(0xFFFFFFFF), cardSolid = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE5E2D8), input = Color(0xFFFFFFFF), inputBorder = Color(0xFFD8D4C6),
    selRow = Color(0xFFF0EAD6), segBg = Color(0xFFEFEDE5), segOff = Color(0xFF5C5B52),
    dropBg = Color(0xFFFFFFFF), dropBorder = Color(0xFFD8D4C6),
    resultBg = Color(0xFFFFFFFF), chipBg = Color(0xFFEFEDE5),
    accent = Color(0xFF6E5F2C), success = Color(0xFF15803D), link = Color(0xFF1D4ED8),
    danger = Color(0xFFB91C1C), warning = Color(0xFF92400E)
)
private val LocalPal = compositionLocalOf { DarkPal }

// ───────── توکن‌های طراحی (v3.6): همه شعاع‌ها و فاصله‌ها فقط از اینجا می‌آیند ─────────
// زبان طراحی اسکرین‌شات آویرا: کارت‌های بزرگ با گوشه‌های گرد، فاصله‌های سخاوتمندانه،
 // یک ستون تکی مرتب؛ هیچ عدد شعاع/فاصله‌ای نباید جای دیگری در فایل هاردکد شود.
private object AnikUi {
    val cardRadius = 24.dp
    val innerRadius = 16.dp
    val controlRadius = 14.dp
    val chipRadius = 12.dp
    val buttonRadius = 18.dp
    val cardPadding = 20.dp
    val sectionGap = 20.dp
    val innerGap = 12.dp
    val buttonHeight = 56.dp
    val smallButtonHeight = 52.dp
}
private val EXTENDED_PALETTE = listOf("#7C3AED", "#2563EB", "#DC2626", "#059669", "#D97706", "#DB2777", "#0891B2", "#1E293B")

private fun hexColor(h: String): Color = try { Color(android.graphics.Color.parseColor(h)) } catch (_: Exception) { Color.Gray }

// ───────── فونت (v3.6: شبنم FD — فارسی، گرد و زیبا؛ SIL OFL، همراه اپ) ─────────
// اگر فایل شبنم در assets/fonts باشد استفاده می‌شود (بدون نیاز به اینترنت/گوگل)؛
// نسخه FD یعنی ارقام فارسی در متن‌ها فارسی رندر می‌شوند. وزن‌ها از روی نام فایل
// خوانده می‌شوند (Light/Regular/Medium/Bold)؛ اگر فایل‌ها نباشند فونت پیش‌فرض.
fun loadFontFamily(ctx: Context): FontFamily {
    val files = runCatching { ctx.assets.list("fonts")?.filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) } }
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
    val fonts = if (files.size == 1)
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)
            .map { Font("fonts/${files[0]}", ctx.assets, it) }
    else files.map { Font("fonts/$it", ctx.assets, weightOf(it)) }
    return FontFamily(fonts)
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
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalPal provides pal) {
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
    val ctx = LocalContext.current
    val vm: AnikViewModel = viewModel()
    val scope = rememberCoroutineScope()
    val samples = remember { loadSamples(ctx) }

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
                        Text("آنیک", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = P.text)
                        Text("استودیو ساخت عکس محصول", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = P.dim)
                    }
                }
                // تغییر تم (تیره/روشن) — انتخاب ذخیره می‌شود
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(P.cardSolid)
                        .border(1.dp, P.cardBorder, CircleShape)
                        .clickable { vm.updateDarkTheme(!vm.darkTheme) },
                    contentAlignment = Alignment.Center
                ) { Text(if (vm.darkTheme) "☀" else "🌙", fontSize = 17.sp) }
            }
            HorizontalDivider(color = P.headerBorder)

            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(AnikUi.sectionGap)) {

                // ───── سربرگ وسط‌چین (v3.6 — مثل اسکرین‌شات مرجع) ─────
                Column(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "عکس محصول، حرفه‌ای و آفلاین", fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold, color = P.text, textAlign = TextAlign.Center
                    )
                    Text(
                        "پس‌زمینه را جدا کن؛ بدون اینترنت، بدون خروج عکس از گوشی",
                        fontSize = 12.sp, fontWeight = FontWeight.Medium, color = P.dim,
                        textAlign = TextAlign.Center
                    )
                }

                // ───── ۱. انتخاب عکس ─────
                Column {
                    val sb = vm.srcBitmap
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 120.dp).clip(RoundedCornerShape(AnikUi.cardRadius))
                            .background(if (sb != null) P.accent.copy(alpha = 0.10f) else P.dropBg)
                            .border(2.dp, if (sb != null) P.accent else P.dropBorder, RoundedCornerShape(AnikUi.cardRadius))
                            .clickable { picker.launch("image/*") }.padding(AnikUi.cardPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sb != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Image(sb.asImageBitmap(), null,
                                    Modifier.size(64.dp).clip(RoundedCornerShape(AnikUi.chipRadius)).border(1.dp, P.dropBorder, RoundedCornerShape(AnikUi.chipRadius)).background(Color.White),
                                    contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f)) {
                                    Text("✅ عکس انتخاب شد", color = P.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(vm.imageName.ifBlank { "تصویر محصول" }, color = P.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("برای تغییر عکس کلیک کنید", color = P.link, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(52.dp).clip(CircleShape).background(P.accent.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { Text("⬆", color = P.accent, fontSize = 22.sp) }
                                Text("انتخاب عکس محصول", color = P.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text("از گالری گوشی انتخاب کنید", color = P.dimmer, fontSize = 12.sp)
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

                // ───── ۲. لینک سایت ─────
                Column {
                    Text("لینک سایت (اختیاری - برای تشخیص خودکار رنگ و تم برند)", color = P.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = vm.websiteUrl, onValueChange = { vm.websiteUrl = it },
                            placeholder = { Text("https://rezonixshop.mynameusrnr.workers.dev/#shop", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = P.dimmer, maxLines = 1) },
                            textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = P.text, textAlign = TextAlign.Left),
                            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(AnikUi.innerRadius),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = P.input, unfocusedContainerColor = P.input,
                                focusedBorderColor = P.accent, unfocusedBorderColor = P.inputBorder
                            )
                        )
                    }
                    if (vm.websiteUrl.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (vm.detecting) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = P.link)
                            Text(vm.detectNote.ifBlank { "رنگ برند:" }, color = if (vm.detecting) P.link else P.label, fontSize = 11.sp, modifier = Modifier.weight(1f, false))
                            if (!vm.detecting) Box(Modifier.size(14.dp).clip(CircleShape).background(hexColor(vm.brandColor)).border(1.dp, Color(0x33FFFFFF), CircleShape))
                        }
                        // تم سایت: سه نقش اصلی/فرعی/تاکید — همان ردیف چیپ‌ها، بدون بخش جدید
                        vm.siteTheme?.let { th ->
                            Spacer(Modifier.height(6.dp))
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

                // ───── ۳. نوع پس‌زمینه ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AnikUi.innerGap)
                ) {
                    SectionTitle("نوع خروجی پس‌زمینه")
                    ModeRow(vm.mode == BgMode.SIMPLE, "حالت ساده (سفید)", "پس‌زمینه سفید خالص استاندارد با سایه استودیویی", Color.White) { vm.mode = BgMode.SIMPLE }
                    ModeRow(vm.mode == BgMode.BRAND, "حالت برند (هماهنگ با تم سایت)", "پس‌زمینه نوری استودیویی با کد رنگ دلخواه یا تم سایت", hexColor(vm.brandColor)) { vm.mode = BgMode.BRAND }

                    if (vm.mode == BgMode.BRAND) {
                        HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کد رنگ دلخواه (HEX):", color = P.label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
                                        focusedBorderColor = P.accent, unfocusedBorderColor = P.inputBorder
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

                // ───── ۴. استایل سایه ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("استایل سایه استودیویی", color = P.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            when (vm.shadow) {
                                ShadowStyle.CONTACT -> "چسبیده به سطح زمین"
                                ShadowStyle.FLOATING -> "شناور با فاصله از سطح"
                                ShadowStyle.REFLECTION -> "انعکاس شیشه‌ای زیر کالا"
                            }, color = P.success, fontSize = 10.sp, fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius)).background(P.segBg)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.innerRadius)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SegButton("تماسی طبیعی", vm.shadow == ShadowStyle.CONTACT, Modifier.weight(1f)) { vm.shadow = ShadowStyle.CONTACT }
                        SegButton("معلق سه‌بعدی", vm.shadow == ShadowStyle.FLOATING, Modifier.weight(1f)) { vm.shadow = ShadowStyle.FLOATING }
                        SegButton("انعکاس آینه‌ای", vm.shadow == ShadowStyle.REFLECTION, Modifier.weight(1f)) { vm.shadow = ShadowStyle.REFLECTION }
                    }
                }

                // ───── انتخاب موتور هوش مصنوعی (v3.5) ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AnikUi.innerGap)
                ) {
                    SectionTitle("موتور جداسازی")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EngineChip("خودکار", vm.enginePref == EnginePref.AUTO, Modifier.weight(1f)) { vm.setEngine(EnginePref.AUTO) }
                        EngineChip("Silueta", vm.enginePref == EnginePref.SILUETA, Modifier.weight(1f)) { vm.setEngine(EnginePref.SILUETA) }
                        EngineChip("ORMBG", vm.enginePref == EnginePref.ORMBG, Modifier.weight(1f)) { vm.setEngine(EnginePref.ORMBG) }
                        EngineChip("U2NetP", vm.enginePref == EnginePref.U2NETP, Modifier.weight(1f)) { vm.setEngine(EnginePref.U2NETP) }
                        EngineChip("کلاسیک", vm.enginePref == EnginePref.CLASSIC, Modifier.weight(1f)) { vm.setEngine(EnginePref.CLASSIC) }
                    }
                    Text(
                        when (vm.enginePref) {
                            EnginePref.AUTO -> "بهترین مدل نصب‌شده به‌طور خودکار انتخاب می‌شود."
                            EnginePref.SILUETA -> if (vm.siluetaInstalled) "Silueta فعال است؛ لبه‌ها با میانگین‌گیری آینه‌ای پایدارتر شده‌اند." else "Silueta نصب نیست؛ پایین همین صفحه دانلودش کن."
                            EnginePref.ORMBG -> if (vm.ormbgInstalled) "ORMBG فعال است؛ بهترین کیفیت جداسازی." else "ORMBG نصب نیست؛ پایین همین صفحه دانلودش کن."
                            EnginePref.U2NETP -> "مدل سبک داخل برنامه؛ همیشه آفلاین در دسترس است."
                            EnginePref.CLASSIC -> "بدون هوش مصنوعی؛ فقط موتور کلاسیک."
                        },
                        color = P.dim, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // ───── مدل هوش مصنوعی (دانلود اختیاری، بعد آفلاین) ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AnikUi.innerGap)
                ) {
                    SectionTitle("مدل هوش مصنوعی")
                    ModelRow(
                        title = "Silueta — پیش‌فرض",
                        sub = if (vm.siluetaInstalled) "فعال است · آفلاین" else "کیفیت نزدیک U²-Net کامل · یک‌بار دانلود ۴۳ مگابایت",
                        installed = vm.siluetaInstalled, busy = vm.siluetaBusy, progress = vm.siluetaProgress,
                        onAction = { if (vm.siluetaInstalled) vm.removeSilueta() else vm.downloadSilueta() },
                        onCancel = { vm.cancelSiluetaDownload() }
                    )
                    HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f))
                    ModelRow(
                        title = "ORMBG — اولترا",
                        sub = if (vm.ormbgInstalled) "فعال است · آفلاین" else "بهترین کیفیت (کلاس IS-Net) · یک‌بار دانلود ۱۷۶ مگابایت",
                        installed = vm.ormbgInstalled, busy = vm.ormbgBusy, progress = vm.ormbgProgress,
                        onAction = { if (vm.ormbgInstalled) vm.removeOrmbg() else vm.downloadOrmbg() },
                        onCancel = { vm.cancelOrmbgDownload() }
                    )
                    Text(
                        "بدون دانلود، مدل سبک داخل برنامه استفاده می‌شود. دانلود از گیت‌هاب است؛ بعد از آن همه‌چیز آفلاین کار می‌کند.",
                        color = P.dim, fontSize = 10.sp
                    )
                }

                // ───── ۵. اندازه خروجی و شفافیت ─────
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.cardRadius)).background(P.card)
                        .border(1.dp, P.cardBorder, RoundedCornerShape(AnikUi.cardRadius)).padding(AnikUi.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(AnikUi.innerGap)
                ) {
                    SectionTitle("اندازه خروجی")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SIZE_LABELS.forEachIndexed { idx, label ->
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(AnikUi.chipRadius))
                                    .background(if (vm.sizePreset == idx) P.accent else P.segBg)
                                    .border(1.dp, if (vm.sizePreset == idx) P.accent else P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
                                    .clickable { vm.sizePreset = idx }.padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(label, color = if (vm.sizePreset == idx) Color.White else P.segOff, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    HorizontalDivider(color = P.inputBorder.copy(alpha = 0.6f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("پس‌زمینه شفاف (PNG)", color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("بدون پس‌زمینه؛ برای چیدن روی هر طرحی", color = P.dim, fontSize = 10.sp)
                        }
                        Switch(
                            checked = vm.transparent, onCheckedChange = { vm.transparent = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = P.accent, uncheckedThumbColor = P.dim, uncheckedTrackColor = P.inputBorder)
                        )
                    }
                }

                // ───── ۶. دکمه ساخت ─────
                val canBuild = vm.srcBitmap != null && !vm.processing
                Button(
                    onClick = { vm.build() }, enabled = canBuild,
                    modifier = Modifier.fillMaxWidth().height(AnikUi.buttonHeight), shape = RoundedCornerShape(AnikUi.buttonRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = P.accent, contentColor = Color.White,
                        disabledContainerColor = P.cardSolid,
                        disabledContentColor = P.dimmer)
                ) {
                    if (vm.processing) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = P.dim, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("در حال پردازش و ساخت سایه استودیویی...", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    } else Text("✨ ساخت عکس محصول", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }

                // ───── ۷. نتیجه ─────
                vm.result?.let { res ->
                    val (pw, ph) = SIZE_PRESETS[vm.sizePreset]
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(P.resultBg)
                            .border(1.dp, P.cardBorder, RoundedCornerShape(28.dp)).padding(AnikUi.cardPadding)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("🖼 خروجی آماده ($pw × $ph px)", color = P.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.compare) P.accent else P.cardSolid)
                                        .border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
                                        .clickable { vm.compare = !vm.compare; if (vm.compare) vm.refineMode = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("👁 مقایسه", fontSize = 11.sp, color = Color.White) }
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.refineMode) P.accent else P.cardSolid)
                                        .border(1.dp, P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
                                        .clickable { vm.refineMode = !vm.refineMode; if (vm.refineMode) vm.compare = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("✏️ اصلاح", fontSize = 11.sp, color = Color.White) }
                            }
                        }
                        if (vm.refineMode) {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("روی قسمتی که اشتباه جدا شده بزن:", color = P.dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (vm.refineFg) P.success else P.cardSolid)
                                        .clickable { vm.refineFg = true }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("محصول", fontSize = 11.sp, color = if (vm.refineFg) Color(0xFF022C22) else P.label, fontWeight = FontWeight.Bold) }
                                Box(
                                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (!vm.refineFg) P.danger else P.cardSolid)
                                        .clickable { vm.refineFg = false }.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text("پس‌زمینه", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold) }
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
                                "$pw × $ph · PNG · ${res.engine}" + if (vm.transparent) " · شفاف" else "",
                                color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xBF000000)).padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                            if (res.mode == BgMode.BRAND && res.brandColor != null && vm.recentView == null && !vm.compare) {
                                Row(
                                    Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xE60F172A)).padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(hexColor(res.brandColor)))
                                    Text(res.brandColor, color = P.text, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        res.note?.let {
                            Spacer(Modifier.height(8.dp))
                            Text("⚠️ $it", color = P.warning, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    runCatching { Share.saveToGallery(ctx, res.bitmap) }
                                        .onSuccess { vm.toast("عکس با موفقیت ذخیره شد: $it") }
                                        .onFailure { vm.toast("ذخیره عکس ناموفق بود") }
                                },
                                modifier = Modifier.weight(1f).height(AnikUi.smallButtonHeight), shape = RoundedCornerShape(AnikUi.controlRadius),
                                colors = ButtonDefaults.buttonColors(containerColor = P.accent, contentColor = Color.White)
                            ) { Text("💾 دانلود", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                            OutlinedButton(
                                onClick = { vm.getLink() }, enabled = !vm.linkBusy,
                                modifier = Modifier.weight(1f).height(AnikUi.smallButtonHeight), shape = RoundedCornerShape(AnikUi.controlRadius),
                                border = androidx.compose.foundation.BorderStroke(1.dp, P.inputBorder),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = P.cardSolid, contentColor = P.success)
                            ) {
                                if (vm.linkBusy) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = P.success)
                                    Spacer(Modifier.width(6.dp)); Text("در حال آپلود...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                } else Text("🔗 دریافت لینک", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        vm.linkUrl?.let { url ->
                            Spacer(Modifier.height(12.dp))
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius)).background(Color(0xE60F172A)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("لینک مستقیم تصویر ($vm.linkHost) — برای تگ <img> سایت:", color = P.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(url, color = P.success, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(P.chipBg).padding(horizontal = 10.dp, vertical = 8.dp))
                                    }
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(P.cardSolid).clickable { Share.copy(ctx, url); vm.toast("لینک کپی شد!") }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text("کپی آدرس", fontSize = 10.sp, color = P.label, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Text(
                                    "</> کپی تگ آماده <img loading=\"lazy\"> برای سرعت سایت", color = P.link, fontSize = 10.sp, fontWeight = FontWeight.Medium,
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
                            Text("پردازش دسته‌ای", color = P.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Text("تا ۶ عکس با همان تنظیمات فعلی", color = P.dim, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (vm.batchBusy) {
                                Button(
                                    onClick = { vm.cancelBatch() },
                                    shape = RoundedCornerShape(AnikUi.chipRadius), modifier = Modifier.height(40.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = P.danger, contentColor = Color.White)
                                ) { Text("لغو", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            }
                            Button(
                                onClick = { batchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !vm.batchBusy,
                                shape = RoundedCornerShape(AnikUi.chipRadius), modifier = Modifier.height(40.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = P.accent, contentColor = Color.White)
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
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(P.accent, Color(0xFF4A3F1C))))
            .border(1.dp, Color(0x337A6830), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun ModeRow(selected: Boolean, title: String, sub: String, dot: Color, onClick: () -> Unit) {
    val P = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AnikUi.innerRadius))
            .background(if (selected) P.selRow else Color.Transparent)
            .border(1.dp, if (selected) P.accent else Color.Transparent, RoundedCornerShape(AnikUi.innerRadius))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RadioButton(
            selected = selected, onClick = onClick, modifier = Modifier.size(20.dp),
            colors = RadioButtonDefaults.colors(selectedColor = P.accent, unselectedColor = P.dim)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = if (selected) P.text else P.label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = P.dim, fontSize = 11.sp)
        }
        Box(Modifier.size(20.dp).clip(CircleShape).background(dot).border(1.dp, Color(0x4D94A3B8), CircleShape))
    }
}

@Composable
private fun SwatchRow(colors: List<String>, selected: String, size: Int, onPick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { c ->
            val isSel = selected.equals(c, true)
            Box(
                Modifier.size(size.dp).clip(CircleShape).background(hexColor(c))
                    .border(if (isSel) 2.dp else 1.dp, if (isSel) Color.White else Color(0x26FFFFFF), CircleShape)
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
private fun ModelRow(
    title: String, sub: String, installed: Boolean, busy: Boolean, progress: Float,
    onAction: () -> Unit, onCancel: () -> Unit
) {
    val P = LocalPal.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = P.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(sub, color = if (installed) P.success else P.dim, fontSize = 10.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (busy) {
                    Box(
                        Modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(P.danger)
                            .clickable { onCancel() }.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) { Text("لغو", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                Box(
                    Modifier.clip(RoundedCornerShape(AnikUi.chipRadius))
                        .background(if (installed) P.selRow else P.accent)
                        .clickable(enabled = !busy) { onAction() }.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        if (busy) "${(progress * 100).toInt().toFaDigits()}٪" else if (installed) "حذف" else "دانلود",
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = P.accent)
    }
}

@Composable
private fun EngineChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val P = LocalPal.current
    Box(
        modifier.clip(RoundedCornerShape(AnikUi.chipRadius))
            .background(if (selected) P.accent else P.segBg)
            .border(1.dp, if (selected) P.accent else P.inputBorder, RoundedCornerShape(AnikUi.chipRadius))
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (selected) Color.White else P.segOff, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
                            .border(2.dp, LocalPal.current.accent, CircleShape),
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

// عنوان بخش (v3.6): درشت و پررنگ، یکدست در همه کارت‌ها — مثل تیترهای اسکرین‌شات مرجع
@Composable
private fun SectionTitle(text: String) {
    val P = LocalPal.current
    Text(text, color = P.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun SegButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val P = LocalPal.current
    Box(
        modifier.clip(RoundedCornerShape(AnikUi.chipRadius)).background(if (selected) P.accent else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (selected) Color.White else P.segOff, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
