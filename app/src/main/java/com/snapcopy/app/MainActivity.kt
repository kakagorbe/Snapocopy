package com.snapcopy.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.snapcopy.app.debug.DebugLog
import com.snapcopy.app.ui.theme.Estedad
import com.snapcopy.app.service.ScreenshotService
import com.snapcopy.app.ui.theme.SnapCopyTheme
import kotlinx.coroutines.launch

/**
 * فاز اول: اسکلت برنامه و مجوزها.
 * سه دسترسی اصلی لازم است؛ دسترسی باتری اختیاری است و جلوی ادامه را نمی‌گیرد.
 * نام برنامه بیرون از برنامه SnapCopy است و داخل برنامه فارسی: اسنپ‌کپی.
 */
class MainActivity : ComponentActivity() {

    // با هر بار برگشتن به برنامه زیاد می‌شود تا وضعیت مجوزها دوباره خوانده شود.
    private var resumeTick by mutableIntStateOf(0)

    // برگشت به برنامه یا گرفتن فوکوس، لیست رکوردها را دوباره از دیتابیس می‌خواند.
    private var recordsRefreshTick by mutableIntStateOf(0)

    // جستجو از منوی لبه مستقیم روی کادر جستجو می‌نشیند.
    private var searchRequestTick by mutableIntStateOf(0)

    // قفل برنامه: با هر بار بیرون رفتن از برنامه دوباره قفل می‌شود.
    // وضعیت اینجاست، نه داخل ترکیب، تا ترتیب رویدادهای چرخهٔ حیات
    // (مثل برگشتن از قفل گوشی) آن را اشتباهی دوباره قفل نکند.
    private var appUnlocked by mutableStateOf(false)

    @Volatile
    private var activityResumed = false

    @Volatile
    private var overlayReturnWatching = false

    // وقتی کاربر در تنظیمات دسترسی نمایش روی برنامه‌هاست، همین‌جا منتظر
    // روشن‌شدن دسترسی می‌مانیم تا خودش به برنامه برگردد و لازم نباشد
    // چند بار دکمهٔ برگشت بزند. اگر بدون روشن‌کردن برگردد، پایش تمام می‌شود.
    fun watchOverlayPermissionAndReturn() {
        if (overlayReturnWatching) return
        overlayReturnWatching = true
        Thread {
            val deadline = System.currentTimeMillis() + 120_000
            while (
                overlayReturnWatching &&
                System.currentTimeMillis() < deadline
            ) {
                if (!activityResumed && Settings.canDrawOverlays(this)) {
                    overlayReturnWatching = false
                    val back = Intent(this, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    startActivity(back)
                    break
                }
                try {
                    Thread.sleep(500)
                } catch (_: InterruptedException) {
                    break
                }
            }
            overlayReturnWatching = false
        }.apply {
            isDaemon = true
            start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleSearchIntent(intent)
        setContent {
            SnapCopyTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        SnapCopyApp(
                            resumeTick, recordsRefreshTick, searchRequestTick,
                            appUnlocked
                        ) { appUnlocked = true }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSearchIntent(intent)
    }

    private fun handleSearchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SEARCH, false) == true) {
            searchRequestTick++
            intent.removeExtra(EXTRA_OPEN_SEARCH)
        }
    }

    override fun onResume() {
        super.onResume()
        activityResumed = true
        // برگشت دستی یا خودکار؛ دیگر نیازی به پایش دسترسی نیست.
        overlayReturnWatching = false
        resumeTick++
        recordsRefreshTick++
    }

    override fun onPause() {
        activityResumed = false
        super.onPause()
    }

    override fun onStop() {
        // برنامه از دید کاربر بیرون رفت؛ قفل پرو دوباره بسته می‌شود.
        // هنگام باز کردن با قفل گوشی هم این صدا زده می‌شود، ولی آن لحظه
        // هنوز قفل است و نتیجهٔ موفق بعد از آن بازش می‌کند.
        appUnlocked = false
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) recordsRefreshTick++
    }

    companion object {
        const val EXTRA_OPEN_SEARCH = "com.snapcopy.app.OPEN_SEARCH"
    }
}

private enum class PermissionKind { GALLERY, OVERLAY, NOTIFICATIONS, BATTERY }

private data class PermissionItem(
    val kind: PermissionKind,
    val title: String,
    val description: String,
    val granted: Boolean,
    val onRequest: () -> Unit
)

@Composable
private fun SnapCopyApp(
    resumeTick: Int,
    recordsRefreshTick: Int,
    searchRequestTick: Int,
    appUnlocked: Boolean,
    onAppUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    // خواندن این مقدار باعث می‌شود وضعیت مجوزها بعد از هر درخواست یا برگشت به برنامه تازه شود.
    val tick = resumeTick + localTick

    val prefs = remember {
        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
    }
    var onboardingDone by remember {
        mutableStateOf(prefs.getBoolean("onboarding_done", false))
    }
    var watchdogDismissed by remember { mutableStateOf(false) }
    var watcherEnabled by remember {
        mutableStateOf(prefs.getBoolean("watcher_enabled", true))
    }
    var watcherPaused by remember {
        mutableStateOf(prefs.getBoolean("watcher_paused", false))
    }
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0) {
            watchdogDismissed = false
            watcherEnabled = prefs.getBoolean("watcher_enabled", true)
            watcherPaused = prefs.getBoolean("watcher_paused", false)
        }
    }
    // توقف موقت از منوی لبه همان لحظه کنار سوییچ برنامه هم دیده می‌شود؛
    // خاموش و روشن اصلی همچنان فقط با سوییچ داخل برنامه است.
    DisposableEffect(prefs) {
        val listener =
            android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                when (key) {
                    "watcher_enabled" ->
                        watcherEnabled = prefs.getBoolean("watcher_enabled", true)
                    "watcher_paused" ->
                        watcherPaused = prefs.getBoolean("watcher_paused", false)
                }
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // شکار ممکن است چند لحظه بعد از ورود به برنامه در دیتابیس ثبت شود؛
    // با خبر تغییر دیتابیس، لیست همان لحظه دوباره خوانده می‌شود.
    var dbChangeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val listener: () -> Unit = { dbChangeTick++ }
        com.snapcopy.app.data.RecordsDb.addChangeListener(listener)
        onDispose {
            com.snapcopy.app.data.RecordsDb.removeChangeListener(listener)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        localTick++
    }

    val essentialItems = remember(tick) {
        listOf(
            PermissionItem(
                kind = PermissionKind.GALLERY,
                title = "گالری",
                description = "خواندن اسکرین‌شات‌ها",
                granted = hasGalleryPermission(context),
                onRequest = { permissionLauncher.launch(galleryPermissionName()) }
            ),
            PermissionItem(
                kind = PermissionKind.OVERLAY,
                title = "نمایش روی سایر برنامه‌ها",
                description = "منوی شناور لبهٔ صفحه",
                granted = Settings.canDrawOverlays(context),
                onRequest = { openOverlaySettings(context) }
            ),
            PermissionItem(
                kind = PermissionKind.NOTIFICATIONS,
                title = "اعلان‌ها",
                description = "نوتیفیکیشن سریع و یادآور",
                granted = hasNotificationPermission(context),
                onRequest = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        )
    }

    val optionalItem = remember(tick) {
        PermissionItem(
            kind = PermissionKind.BATTERY,
            title = "اجرای بدون محدودیت باتری",
            description = "برای آماده ماندن همیشگی برنامه",
            granted = isIgnoringBatteryOptimizations(context),
            onRequest = { openBatterySettings(context) }
        )
    }

    val essentialGranted = essentialItems.all { it.granted }
    val missingItems = essentialItems.filter { !it.granted }
    val dark = isSystemInDarkTheme()

    // نگهبان اسکرین‌شات وقتی دسترسی‌های اصلی آماده و سویچش روشن است کار می‌کند.
    // ورود به برنامه «روشن کردن» نیست؛ سرویسِ از قبل درحال اجرا آماده‌بودنش را
    // دوباره ثبت نمی‌کند، پس پاک‌کردنش هنگام ورود نگهبان سالم را خراب می‌کند.
    // فقط در گذار واقعی به روشن (تاگل کاربر یا کامل‌شدن دسترسی) و قبل از شروع
    // سرویس پاک می‌شود تا آماده‌بودنِ مانده از قبل «روشنه» دروغ نگوید.
    var watcherWasActive by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(onboardingDone, essentialGranted, watcherEnabled) {
        // تا راه‌اندازی اولیه تمام نشده، نگهبان و دکمهٔ لبه شروع نمی‌شوند.
        val active = onboardingDone && essentialGranted && watcherEnabled
        if (active) {
            if (watcherWasActive == false) {
                prefs.edit().putBoolean("watcher_ready", false).apply()
            }
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenshotService::class.java)
            )
        } else {
            context.stopService(Intent(context, ScreenshotService::class.java))
        }
        watcherWasActive = active
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (dark) {
                        listOf(Color(0xFF0B1220), Color(0xFF0E1B2E))
                    } else {
                        listOf(Color(0xFFF0FDFA), Color(0xFFF8FAFC))
                    }
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
      Box(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxSize()
      ) {
        if (!onboardingDone) {
            OnboardingScreen(
                essentialItems = essentialItems,
                optionalItem = optionalItem,
                onFinish = {
                    prefs.edit().putBoolean("onboarding_done", true).apply()
                    onboardingDone = true
                }
            )
        } else {
            val records = remember(tick, recordsRefreshTick, dbChangeTick) {
                val db = com.snapcopy.app.data.RecordsDb(context)
                if (!prefs.getBoolean("db_migrated", false)) {
                    parseRecords(prefs.getString("records", "[]")).forEach { old ->
                        db.insert(
                            com.snapcopy.app.data.RecordsDb.Record(
                                old.kind, old.value, old.display, old.detail,
                                old.category, old.time, "", ""
                            )
                        )
                    }
                    prefs.edit().putBoolean("db_migrated", true).apply()
                }
                db.all().map { record ->
                    CatchRecord(
                        record.kind, record.value, record.display, record.detail,
                        record.category, record.time, record.imageUri, record.sourceApp,
                        record.name, record.note, record.tags, record.vault, record.reminder, record.autoDelete
                    )
                }
            }
            val appLocked = prefs.getBoolean("app_lock", false) &&
                com.snapcopy.app.pro.ProState.isPro(context) && !appUnlocked
            if (appLocked) {
                com.snapcopy.app.pro.AppLockScreen { onAppUnlocked() }
            } else HomeScreen(
                watcherActive = essentialGranted && watcherEnabled,
                watcherEnabled = watcherEnabled,
                watcherPaused = watcherPaused,
                essentialGranted = essentialGranted,
                records = records,
                searchRequestTick = searchRequestTick,
                onToggleWatcher = { enabled ->
                    watcherEnabled = enabled
                    watcherPaused = false
                    prefs.edit()
                        .putBoolean("watcher_enabled", enabled)
                        .putBoolean("watcher_paused", false)
                        .apply()
                },
                onWatcherPermissionMissing = { watchdogDismissed = false }
            )
            // روی صفحهٔ قفل هیچ دیالوگی نمی‌نشیند.
            if (!appLocked && missingItems.isNotEmpty() && !watchdogDismissed) {
                WatchdogDialog(
                    missingItems = missingItems,
                    onDismiss = { watchdogDismissed = true }
                )
            }
        }
      }
    }
}

private data class OnboardingPageData(
    val title: String,
    val description: String,
    val points: List<String>
)

private val onboardingPages = listOf(
    OnboardingPageData(
        title = "اسکرین‌شات بگیر،\nبقیه‌اش با اسنپ‌کپی",
        description = "دیگر لازم نیست میان هزاران عکس گالری دنبال رسید و شماره کارت بگردی. " +
            "هر اسکرین‌شاتی که می‌گیری، همان لحظه خوانده، فهمیده و در دستهٔ خودش مرتب می‌شود.",
        points = listOf(
            "رسید بانکی با مبلغ، بانک و تاریخ",
            "شماره کارت و شبا آمادهٔ کپی",
            "کد رهگیری خرید و مرسولهٔ پستی",
            "چت‌ها به تفکیک شخص و گروه"
        )
    ),
    OnboardingPageData(
        title = "کپی هوشمند\nبا یک لمس",
        description = "شماره کارت، شبا، موبایل، لینک و کد رهگیری از روی عکس خوانده می‌شود " +
            "و در منوی لبهٔ صفحه آماده است؛ حتی وسط برنامهٔ بانک، بدون تایپ کردن و بدون اشتباه کپی‌اش کن.",
        points = listOf(
            "منوی شناور همیشه در دسترس، بدون باز کردن برنامه",
            "کپی مرتب: شماره + نام بانک + صاحب حساب",
            "تماس و پیام مستقیم از روی اسکرین‌شات پروفایل",
            "حذف خودکار اسکرین‌شات موقت بعد از یک ساعت"
        )
    ),
    OnboardingPageData(
        title = "هر وقت خواستی\nپیداش کن",
        description = "با اسم شخص، مبلغ، نام بانک یا تکه‌ای از شماره جستجو کن و اسکرین‌شاتت را " +
            "در چند ثانیه پیدا کن. همه‌چیز روی گوشی خودت پردازش می‌شود؛ بدون اینترنت و بدون سرور.",
        points = listOf(
            "کاملاً آفلاین؛ هیچ عکسی جایی ارسال نمی‌شود",
            "جستجوی هم‌زمان در همهٔ دسته‌ها",
            "مرتب‌سازی خودکار بر اساس برنامهٔ مبدأ",
            "گالری هوشمند و خط زمانی اسکرین‌شات‌ها"
        )
    )
)

@Composable
private fun OnboardingScreen(
    essentialItems: List<PermissionItem>,
    optionalItem: PermissionItem,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()
    val progress by animateFloatAsState(
        targetValue = (pagerState.currentPage + 1) / 4f,
        animationSpec = tween(durationMillis = 350),
        label = "onboardingProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (dark) {
                        listOf(Color(0xFF0B1220), Color(0xFF0C1524))
                    } else {
                        listOf(Color(0xFFF8FAFC), Color.White)
                    }
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مرحله " + toFaDigits((pagerState.currentPage + 1).toString()) + " از ۴",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                )
                if (pagerState.currentPage < 3) {
                    Text(
                        text = "رد کردن",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(3) } }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(7.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF0891B2),
                                    Color(0xFF22D3EE),
                                    Color(0xFFFACC15)
                                )
                            ),
                            RoundedCornerShape(50)
                        )
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            if (page < 3) {
                OnboardingIntroPage(data = onboardingPages[page], page = page)
            } else {
                OnboardingPermissionsPage(
                    essentialItems = essentialItems,
                    optionalItem = optionalItem
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (pagerState.currentPage < 3) {
                Spacer(modifier = Modifier.width(8.dp))
                GradientButton(text = "ادامه") {
                    scope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
                GradientButton(text = "شروع استفاده") { onFinish() }
            }
        }
    }
}

@Composable
private fun OnboardingIntroPage(data: OnboardingPageData, page: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier.size(148.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerRadius = size.minDimension / 2f - 2.dp.toPx()
                drawCircle(
                    color = Color(0xFF67E8F9).copy(alpha = 0.16f),
                    radius = outerRadius,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF67E8F9).copy(alpha = 0.4f),
                    radius = outerRadius - 14.dp.toPx(),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(8.dp.toPx(), 7.dp.toPx())
                        )
                    )
                )
            }
            val iconShape = if (page == 1) RoundedCornerShape(50) else RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer { rotationZ = if (page == 1) 0f else -4f }
                    .shadow(
                        elevation = 16.dp,
                        shape = iconShape,
                        spotColor = Color(0xFF0891B2)
                    )
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF12263F), Color(0xFF0B1220))
                        ),
                        iconShape
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color(0xFF67E8F9).copy(alpha = 0.6f),
                        shape = iconShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                OnboardingArt(page)
            }
            Text(
                text = "✦",
                fontSize = 15.sp,
                color = Color(0xFF67E8F9),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 16.dp)
            )
            Text(
                text = "✦",
                fontSize = 13.sp,
                color = Color(0xFFFACC15),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 16.dp, start = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = data.title,
            fontSize = 23.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = data.description,
            fontSize = 14.sp,
            lineHeight = 26.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
        )
        Spacer(modifier = Modifier.height(18.dp))
        val pointColors = listOf(
            Color(0xFF4ADE80),
            Color(0xFF22D3EE),
            Color(0xFFC084FC),
            Color(0xFFFBBF24)
        )
        data.points.forEachIndexed { index, point ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.surface,
                        RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFF67E8F9).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(pointColors[index % pointColors.size], RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = point,
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        PageDots(current = page)
    }
}

@Composable
private fun OnboardingPermissionsPage(
    essentialItems: List<PermissionItem>,
    optionalItem: PermissionItem
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(148.dp)
                .align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerRadius = size.minDimension / 2f - 2.dp.toPx()
                drawCircle(
                    color = Color(0xFF67E8F9).copy(alpha = 0.16f),
                    radius = outerRadius,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF67E8F9).copy(alpha = 0.42f),
                    radius = outerRadius - 16.dp.toPx(),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(8.dp.toPx(), 7.dp.toPx())
                        )
                    )
                )
            }
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer { rotationZ = -4f }
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(28.dp),
                        spotColor = Color(0xFF0891B2)
                    )
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF12263F), Color(0xFF0B1220))
                        ),
                        RoundedCornerShape(28.dp)
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color(0xFF67E8F9).copy(alpha = 0.62f),
                        shape = RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(46.dp)) {
                    val check = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.54f)
                        lineTo(size.width * 0.42f, size.height * 0.78f)
                        lineTo(size.width * 0.84f, size.height * 0.24f)
                    }
                    drawPath(
                        path = check,
                        color = Color(0xFFCFFAFE),
                        style = Stroke(
                            width = 6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
            Text(
                text = "✦",
                fontSize = 15.sp,
                color = Color(0xFF67E8F9),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 18.dp)
            )
            Text(
                text = "✦",
                fontSize = 13.sp,
                color = Color(0xFFFACC15),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 16.dp, start = 12.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "فقط یک قدم مانده",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "این سه دسترسی را فعال کن تا اسنپ‌کپی اسکرین‌شات‌ها را خودکار شکار و مرتب کند. " +
                "دسترسی باتری اختیاری است و بعداً هم می‌توانی فعالش کنی.",
            fontSize = 14.sp,
            lineHeight = 26.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth()
        )

        SectionTitle("دسترسی‌های اصلی")
        PermissionGroup(essentialItems, accent = Color(0xFF67E8F9))

        SectionTitle("اختیاری")
        PermissionGroup(listOf(optionalItem), accent = Color(0xFFFBBF24))

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(24.dp)
                )
                .border(
                    width = 1.dp,
                    color = Color(0xFF67E8F9).copy(alpha = 0.34f),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "همه‌چیز روی گوشی خودت می‌ماند؛ اسنپ‌کپی هیچ عکسی را جایی ارسال نمی‌کند.",
                fontSize = 12.5.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            PageDots(current = 3)
        }
    }
}

@Composable
private fun PageDots(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(if (index == current) 26.dp else 7.dp)
                    .background(
                        brush = if (index == current) {
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0891B2), Color(0xFF22D3EE))
                            )
                        } else {
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
                                )
                            )
                        },
                        shape = RoundedCornerShape(50)
                    )
            )
        }
    }
}

@Composable
private fun GradientButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(50),
                spotColor = Color(0xFF0891B2)
            )
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF0891B2), Color(0xFF22D3EE))
                ),
                RoundedCornerShape(50)
            )
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 38.dp, vertical = 14.dp)
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun OnboardingArt(page: Int) {
    Canvas(modifier = Modifier.size(72.dp)) {
        val s = size.width / 108f
        when (page) {
            0 -> {
                val bracket = Stroke(width = 6f * s, cap = StrokeCap.Round)
                drawPath(
                    Path().apply {
                        moveTo(22f * s, 38f * s)
                        lineTo(22f * s, 28f * s)
                        quadraticBezierTo(22f * s, 22f * s, 28f * s, 22f * s)
                        lineTo(38f * s, 22f * s)
                    },
                    Color(0xFF67E8F9), style = bracket
                )
                drawPath(
                    Path().apply {
                        moveTo(70f * s, 22f * s)
                        lineTo(80f * s, 22f * s)
                        quadraticBezierTo(86f * s, 22f * s, 86f * s, 28f * s)
                        lineTo(86f * s, 38f * s)
                    },
                    Color(0xFF67E8F9), style = bracket
                )
                drawPath(
                    Path().apply {
                        moveTo(86f * s, 70f * s)
                        lineTo(86f * s, 80f * s)
                        quadraticBezierTo(86f * s, 86f * s, 80f * s, 86f * s)
                        lineTo(70f * s, 86f * s)
                    },
                    Color(0xFF67E8F9), style = bracket
                )
                drawPath(
                    Path().apply {
                        moveTo(38f * s, 86f * s)
                        lineTo(28f * s, 86f * s)
                        quadraticBezierTo(22f * s, 86f * s, 22f * s, 80f * s)
                        lineTo(22f * s, 70f * s)
                    },
                    Color(0xFF67E8F9), style = bracket
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(36f * s, 38f * s),
                    size = Size(36f * s, 32f * s),
                    cornerRadius = CornerRadius(6f * s, 6f * s)
                )
                drawLine(
                    Color(0xFF0E7490),
                    Offset(43f * s, 49f * s), Offset(65f * s, 49f * s),
                    strokeWidth = 5f * s, cap = StrokeCap.Round
                )
                drawLine(
                    Color(0xFF0E7490),
                    Offset(43f * s, 58f * s), Offset(57f * s, 58f * s),
                    strokeWidth = 5f * s, cap = StrokeCap.Round
                )
                drawCircle(Color(0xFFD9A441), 11f * s, Offset(74f * s, 74f * s))
                drawPath(
                    Path().apply {
                        moveTo(69f * s, 74.5f * s)
                        lineTo(72.4f * s, 77.9f * s)
                        lineTo(78.6f * s, 71.5f * s)
                    },
                    Color(0xFF0B1220),
                    style = Stroke(
                        width = 3.4f * s,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
            1 -> {
                val u = size.width / 24f
                drawRoundRect(
                    color = Color(0xFF22D3EE),
                    topLeft = Offset(3f * u, 5f * u),
                    size = Size(18f * u, 14f * u),
                    cornerRadius = CornerRadius(3f * u, 3f * u)
                )
                drawRoundRect(
                    color = Color(0xFF083344),
                    topLeft = Offset(6f * u, 8.6f * u),
                    size = Size(7f * u, 2f * u),
                    cornerRadius = CornerRadius(1f * u, 1f * u)
                )
                drawLine(
                    Color(0xFF083344),
                    Offset(6f * u, 14.5f * u), Offset(10.5f * u, 14.5f * u),
                    strokeWidth = 1.7f * u, cap = StrokeCap.Round
                )
                drawLine(
                    Color(0xFF083344),
                    Offset(13f * u, 14.5f * u), Offset(18f * u, 14.5f * u),
                    strokeWidth = 1.7f * u, cap = StrokeCap.Round
                )
                drawCircle(Color(0xFFD9A441), 3.4f * u, Offset(18.6f * u, 17.6f * u))
                drawPath(
                    Path().apply {
                        moveTo(17.2f * u, 17.7f * u)
                        lineTo(18.2f * u, 18.7f * u)
                        lineTo(20.1f * u, 16.7f * u)
                    },
                    Color(0xFF0B1220),
                    style = Stroke(
                        width = 1.3f * u,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
            else -> {
                val u = size.width / 24f
                drawCircle(
                    color = Color(0xFF22D3EE),
                    radius = 6.5f * u,
                    center = Offset(10.5f * u, 10.5f * u),
                    style = Stroke(width = 2.4f * u)
                )
                drawLine(
                    Color(0xFFD9A441),
                    Offset(15.4f * u, 15.4f * u), Offset(21f * u, 21f * u),
                    strokeWidth = 2.8f * u, cap = StrokeCap.Round
                )
                drawLine(
                    Color(0xFF67E8F9),
                    Offset(7.6f * u, 10.5f * u), Offset(13.4f * u, 10.5f * u),
                    strokeWidth = 1.8f * u, cap = StrokeCap.Round
                )
                drawLine(
                    Color(0xFF67E8F9),
                    Offset(10.5f * u, 7.6f * u), Offset(10.5f * u, 13.4f * u),
                    strokeWidth = 1.8f * u, cap = StrokeCap.Round
                )
            }
        }
    }
}

private data class CatchRecord(
    val kind: String,
    val value: String,
    val display: String,
    val detail: String,
    val category: String,
    val time: Long,
    val imageUri: String = "",
    val sourceApp: String = "",
    val name: String = "",
    val note: String = "",
    val tags: String = "",
    val vault: Boolean = false,
    val reminder: Long = 0L,
    val autoDelete: Long = 0L
)

private fun parseRecords(json: String?): List<CatchRecord> {
    return try {
        val array = org.json.JSONArray(json ?: "[]")
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            CatchRecord(
                kind = item.optString("kind"),
                value = item.optString("value"),
                display = item.optString("display"),
                detail = item.optString("detail"),
                category = item.optString("category"),
                time = item.optLong("time")
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

// حالت‌های نگهبان برای متن کنار سوییچ؛ گذارها هم وضعیت جدا دارند.
private enum class WatcherPhase { OFF, TURNING_ON, ON, TURNING_OFF, INCOMPLETE }

// سوییچ نگهبان: روشن شدن از راست به چپ رنگ می‌گیرد و خاموش شدن برعکس،
// از چپ به راست رنگش را از دست می‌دهد. صد فقط وقتی نگهبان واقعاً آماده شده.
@Composable
private fun WatcherSwitch(
    enabled: Boolean,
    essentialGranted: Boolean,
    onToggle: (Boolean) -> Unit,
    onState: (Int, WatcherPhase) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    // اگر نگهبان از قبل آماده است، ورود به برنامه یا چرخش صفحه انیمیشن
    // روشن‌شدن را تکرار نمی‌کند؛ درصد از همان اول صد است.
    // انیمیشن فقط وقتی می‌ماند که کاربر واقعاً سویچ را تاگل کند.
    var percent by remember {
        mutableIntStateOf(
            if (enabled && essentialGranted &&
                context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                    .getBoolean("watcher_ready", false)
            ) 100 else 0
        )
    }
    var phase by remember {
        mutableStateOf(
            when {
                !essentialGranted -> WatcherPhase.INCOMPLETE
                enabled && percent >= 100 -> WatcherPhase.ON
                enabled -> WatcherPhase.TURNING_ON
                else -> WatcherPhase.OFF
            }
        )
    }
    LaunchedEffect(enabled, essentialGranted) {
        when {
            !essentialGranted -> {
                phase = WatcherPhase.INCOMPLETE
                while (percent > 0) {
                    kotlinx.coroutines.delay(30L)
                    percent = (percent - 4).coerceAtLeast(0)
                }
            }
            enabled -> {
                val prefs = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                if (percent >= 100 && prefs.getBoolean("watcher_ready", false)) {
                    // از قبل روشن بوده؛ نه انیمیشن، نه انتظار.
                    phase = WatcherPhase.ON
                } else {
                    phase = WatcherPhase.TURNING_ON
                    // صدِ مانده بدون آماده‌بودن واقعی دروغ است؛
                    // از نود منتظر آماده‌شدن سرویس می‌مانیم.
                    if (percent >= 100) percent = 90
                    val deadline = System.currentTimeMillis() + 5000L
                    while (percent < 100) {
                        kotlinx.coroutines.delay(45L)
                        val readyNow = prefs.getBoolean("watcher_ready", false)
                        if (readyNow || percent < 90) {
                            percent = (percent + 3).coerceAtMost(100)
                        } else if (System.currentTimeMillis() >= deadline) {
                            break
                        }
                    }
                    if (percent < 100 && prefs.getBoolean("watcher_ready", false)) {
                        percent = 100
                    }
                    if (percent >= 100) {
                        phase = WatcherPhase.ON
                    } else {
                        // سرویس در پنج ثانیه نیامد؛ روی نود و «درحال روشن شدن»
                        // گیر نمی‌کنیم و خطای دسترسی نشان داده می‌شود.
                        // اگر سرویس دیرتر آمد، خودکار به روشن برمی‌گردیم
                        // و کاربر لازم نیست دوباره تاگل کند.
                        phase = WatcherPhase.INCOMPLETE
                        while (percent > 0) {
                            kotlinx.coroutines.delay(30L)
                            percent = (percent - 4).coerceAtLeast(0)
                        }
                        while (!prefs.getBoolean("watcher_ready", false)) {
                            kotlinx.coroutines.delay(500L)
                        }
                        phase = WatcherPhase.TURNING_ON
                        while (percent < 100) {
                            kotlinx.coroutines.delay(45L)
                            percent = (percent + 3).coerceAtMost(100)
                        }
                        phase = WatcherPhase.ON
                    }
                }
            }
            else -> {
                if (percent > 0) {
                    phase = WatcherPhase.TURNING_OFF
                    while (percent > 0) {
                        kotlinx.coroutines.delay(45L)
                        percent = (percent - 3).coerceAtLeast(0)
                    }
                }
                phase = WatcherPhase.OFF
            }
        }
    }
    LaunchedEffect(percent, phase) { onState(percent, phase) }
    val ready = phase == WatcherPhase.ON
    val active = percent > 0
    Box(
        modifier = Modifier
            .requiredWidth(52.dp)
            .height(30.dp)
            .shadow(
                elevation = if (active) 10.dp else 0.dp,
                shape = RoundedCornerShape(99.dp),
                ambientColor = Color(0xFF22C55E),
                spotColor = Color(0xFF22C55E)
            )
            .background(Color(0xFF1E293B), RoundedCornerShape(99.dp))
            .border(
                width = 1.5.dp,
                color = when {
                    ready || phase == WatcherPhase.TURNING_ON -> Color(0xFF4ADE80)
                    phase == WatcherPhase.INCOMPLETE -> Color(0xFFFBBF24)
                    active -> Color(0xFF4ADE80)
                    else -> Color(0xFF475569)
                },
                shape = RoundedCornerShape(99.dp)
            )
            .clip(RoundedCornerShape(99.dp))
            .clickable { onToggle(!enabled) }
    ) {
        if (active) {
            // در چیدمان راست‌به‌چپ، پر شدن از سمت راست شروع می‌شود.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(percent / 100f)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0891B2),
                                Color(0xFF22D3EE),
                                Color(0xFF22C55E)
                            )
                        ),
                        RoundedCornerShape(99.dp)
                    )
            )
        }
        // گوی سوییچ همراه درصد حرکت می‌کند: خاموش سمت راست، روشن سمت چپ.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .absoluteOffset(x = (-22f * percent / 100f).dp)
                .padding(horizontal = 3.dp)
                .size(24.dp)
                .shadow(6.dp, RoundedCornerShape(99.dp))
                .background(
                    if (active) Color.White else Color(0xFF94A3B8),
                    RoundedCornerShape(99.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (enabled && essentialGranted) "✓" else "×",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled && essentialGranted) {
                    Color(0xFF16A34A)
                } else {
                    Color(0xFF0B1220)
                }
            )
        }
    }
}

private fun toFaDigits(text: String): String {
    val digits = "۰۱۲۳۴۵۶۷۸۹"
    return text.map { ch ->
        if (ch.isDigit()) digits[ch - '0'] else ch
    }.joinToString("")
}

@Composable
private fun HomeScreen(
    watcherActive: Boolean,
    watcherEnabled: Boolean,
    watcherPaused: Boolean,
    essentialGranted: Boolean,
    records: List<CatchRecord>,
    searchRequestTick: Int,
    onToggleWatcher: (Boolean) -> Unit,
    onWatcherPermissionMissing: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("همه") }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchRequestTick) {
        if (searchRequestTick > 0) {
            selectedCategory = "همه"
            try {
                searchFocusRequester.requestFocus()
            } catch (e: Exception) {
                // اگر کادر جستجو هنوز آماده نباشد، کاربر خودش رویش می‌زند.
            }
        }
    }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        kotlinx.coroutines.delay(250L)
        debouncedQuery = searchQuery
    }
    var localRecords by remember(records) { mutableStateOf(records) }
    var editing by remember { mutableStateOf<CatchRecord?>(null) }
    var deleting by remember { mutableStateOf<CatchRecord?>(null) }
    val digitQuery = debouncedQuery.map { char ->
        when (char) {
            in '۰'..'۹' -> '0' + (char - '۰')
            in '٠'..'٩' -> '0' + (char - '٠')
            else -> char
        }
    }.joinToString("").replace(" ", "")
    val visibleRecords = localRecords.filter { record ->
        !record.vault &&
            (selectedCategory == "همه" || record.category == selectedCategory) &&
            (debouncedQuery.isBlank() ||
                record.kind.contains(debouncedQuery) ||
                record.detail.contains(debouncedQuery) ||
                record.display.replace(" ", "").contains(digitQuery) ||
                record.value.contains(digitQuery) ||
                record.sourceApp.contains(debouncedQuery) ||
                record.name.contains(debouncedQuery) ||
                record.tags.contains(debouncedQuery) ||
                record.note.contains(debouncedQuery))
    }
    val context = LocalContext.current
    var drawerOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var proOpen by remember { mutableStateOf(false) }
    // هر قابلیت پرو در جای درست خودش دیده می‌شود؛ اگر پرو فعال نباشد
    // قفل است و ضربه رویش صفحهٔ معرفی و فعال‌سازی پرو را باز می‌کند.
    // محو اطلاعات استثناست: روزی ۲ بار رایگان است.
    var proActive by remember {
        mutableStateOf(com.snapcopy.app.pro.ProState.isPro(context))
    }
    var proFeatureOpen by remember { mutableStateOf<String?>(null) }
    var proFocusValue by remember { mutableStateOf<String?>(null) }
    var proImageUri by remember { mutableStateOf<String?>(null) }
    fun openProFeature(
        featureId: String,
        record: CatchRecord? = null
    ) {
        proActive = com.snapcopy.app.pro.ProState.isPro(context)
        if (proActive || featureId == "redact") {
            proFocusValue = record?.value
            proImageUri = record?.imageUri?.ifBlank { null }
            proFeatureOpen = featureId
        } else {
            proOpen = true
        }
    }
    BackHandler(enabled = drawerOpen) { drawerOpen = false }
    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = proOpen) { proOpen = false }
    BackHandler(enabled = proFeatureOpen != null) { proFeatureOpen = null }
    deleting?.let { record ->
        Dialog(
            onDismissRequest = { deleting = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { deleting = null }
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
                        .shadow(28.dp, RoundedCornerShape(26.dp), ambientColor = Color(0xFFF87171), spotColor = Color(0xFFF87171))
                        .background(
                            Brush.linearGradient(listOf(Color(0xF712263F), Color(0xF70B1220))),
                            RoundedCornerShape(26.dp)
                        )
                        .border(1.dp, Color(0x8CF87171), RoundedCornerShape(26.dp))
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color(0x80F87171),
                                radius = size.minDimension / 2f,
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(6f, 6f)
                                    )
                                )
                            )
                        }
                        Box(
                            modifier = Modifier.size(48.dp)
                                .shadow(14.dp, RoundedCornerShape(99.dp), ambientColor = Color(0xFFF87171), spotColor = Color(0xFFF87171))
                                .background(Color(0x24F87171), RoundedCornerShape(99.dp))
                                .border(1.5.dp, Color(0x99F87171), RoundedCornerShape(99.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            TrashLineIcon(Color(0xFFFCA5A5))
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "می‌خوای حذفش کنی؟",
                        fontFamily = Estedad,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = "این رکورد از لیست پاک می‌شه",
                        fontFamily = Estedad,
                        fontSize = 13.sp,
                        color = Color(0xFFA8BDD3)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .shadow(14.dp, RoundedCornerShape(99.dp), ambientColor = Color(0xFFDC2626), spotColor = Color(0xFFDC2626))
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFFDC2626), Color(0xFFF87171))),
                                    RoundedCornerShape(99.dp)
                                )
                                .clickable {
                                    // اگر این تنها رکوردِ آن اسکرین‌شات است،
                                    // حذف زمان‌بندی‌شدهٔ عکسش هم لغو می‌شود.
                                    if (record.imageUri.isNotBlank() &&
                                        localRecords.count {
                                            it.imageUri == record.imageUri
                                        } <= 1
                                    ) {
                                        com.snapcopy.app.pro.ProEngine
                                            .cancelRecordAutoDelete(
                                                context, record.imageUri
                                            )
                                    }
                                    com.snapcopy.app.data.RecordsDb(context).delete(record.value)
                                    localRecords = localRecords.filter { it.value != record.value }
                                    deleting = null
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "حذف کردن",
                                fontFamily = Estedad,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f)
                                .border(1.dp, Color(0x6694A3B8), RoundedCornerShape(99.dp))
                                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { deleting = null }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "انصراف",
                                fontFamily = Estedad,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }
    }
    editing?.let { record ->
        var nameText by remember(record.value) { mutableStateOf(record.name) }
        var noteText by remember(record.value) { mutableStateOf(record.note) }
        var tagsText by remember(record.value) { mutableStateOf(record.tags) }
        Dialog(
            onDismissRequest = { editing = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { editing = null }
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 24.dp)
                    .padding(bottom = 28.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
                        .heightIn(max = 600.dp)
                        .shadow(28.dp, RoundedCornerShape(32.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                        .background(
                            Brush.linearGradient(listOf(Color(0xF712263F), Color(0xF70B1220))),
                            RoundedCornerShape(32.dp)
                        )
                        .border(1.dp, Color(0x7367E8F9), RoundedCornerShape(32.dp))
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 16.dp)
                ) {
                    Box(
                        modifier = Modifier.width(54.dp).height(5.dp)
                            .align(Alignment.CenterHorizontally)
                            .background(Color(0xFF334155), RoundedCornerShape(99.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(Color(0xFF12263F), RoundedCornerShape(24.dp))
                            .border(1.dp, Color(0x6667E8F9), RoundedCornerShape(24.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val thumbnail = remember(record.imageUri) {
                            if (record.imageUri.isEmpty() || android.os.Build.VERSION.SDK_INT < 29) {
                                null
                            } else {
                                try {
                                    context.contentResolver.loadThumbnail(
                                        Uri.parse(record.imageUri),
                                        android.util.Size(140, 180),
                                        null
                                    )
                                } catch (e: Exception) {
                                    null
                                }
                            }
                        }
                        if (thumbnail != null) {
                            Image(
                                bitmap = thumbnail.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(58.dp).height(76.dp)
                                    .graphicsLayer { rotationZ = -3f }
                                    .shadow(12.dp, RoundedCornerShape(16.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF164E63), RoundedCornerShape(16.dp))
                                    .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(16.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier.width(58.dp).height(76.dp)
                                    .graphicsLayer { rotationZ = -3f }
                                    .background(
                                        Brush.linearGradient(listOf(Color(0xFF155E75), Color(0xFF0B1220))),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "▣", fontSize = 28.sp, color = Color(0xFF67E8F9))
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.category,
                                fontFamily = Estedad, fontSize = 21.sp,
                                fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1
                            )
                            Text(
                                text = record.display,
                                fontFamily = Estedad, fontSize = 15.sp,
                                color = Color(0xFFA8BDD3), maxLines = 1
                            )
                            if (record.detail.isNotBlank()) {
                                Text(
                                    text = record.detail,
                                    fontFamily = Estedad, fontSize = 13.sp,
                                    color = Color(0xFF67E8F9), maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(Color(0xFF12263F), RoundedCornerShape(24.dp))
                            .border(1.dp, Color(0x4067E8F9), RoundedCornerShape(24.dp))
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "عنوان", fontFamily = Estedad, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9)
                        )
                        BasicTextField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            singleLine = true,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4ADE80)),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 14.sp, fontFamily = Estedad,
                                fontWeight = FontWeight.Bold, color = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .padding(top = 9.dp)
                                .background(Color(0x1422D3EE), RoundedCornerShape(18.dp))
                                .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 13.dp)
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "یادداشت", fontFamily = Estedad, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9)
                        )
                        BasicTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            singleLine = true,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4ADE80)),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 14.sp, fontFamily = Estedad,
                                fontWeight = FontWeight.Bold, color = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                                .padding(top = 9.dp)
                                .background(Color(0xFF0B1220), RoundedCornerShape(18.dp))
                                .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 13.dp)
                        )
                        if (!proActive) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Color(0xFF0B1220), RoundedCornerShape(18.dp))
                                    .border(1.dp, Color(0x66FACC15), RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        editing = null
                                        openProFeature("tags", record)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                            ) {
                                Text(
                                    text = "🔒 برچسب‌ها · قابلیت پرو",
                                    fontFamily = Estedad, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold, color = Color(0xFFFACC15)
                                )
                            }
                        }
                        if (proActive) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "برچسب‌ها ◆", fontFamily = Estedad, fontSize = 13.sp,
                                fontWeight = FontWeight.Bold, color = Color(0xFFFACC15)
                            )
                            BasicTextField(
                                value = tagsText,
                                onValueChange = { tagsText = it },
                                singleLine = true,
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4ADE80)),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 14.sp, fontFamily = Estedad,
                                    fontWeight = FontWeight.Bold, color = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                                    .padding(top = 9.dp)
                                    .background(Color(0xFF0B1220), RoundedCornerShape(18.dp))
                                    .border(1.dp, Color(0x66FACC15), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .shadow(14.dp, RoundedCornerShape(99.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFF0891B2), Color(0xFF22D3EE))),
                                    RoundedCornerShape(99.dp)
                                )
                                .clickable {
                                    val editDb = com.snapcopy.app.data.RecordsDb(context)
                                    editDb.updateNameNote(record.value, nameText.trim(), noteText.trim())
                                    if (proActive) {
                                        editDb.updateTags(record.value, tagsText.trim())
                                    }
                                    localRecords = localRecords.map {
                                        if (it.value == record.value) {
                                            it.copy(
                                                name = nameText.trim(), note = noteText.trim(),
                                                tags = tagsText.trim()
                                            )
                                        } else it
                                    }
                                    editing = null
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ذخیره", fontFamily = Estedad,
                                fontWeight = FontWeight.Bold, color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f)
                                .border(1.dp, Color(0x6694A3B8), RoundedCornerShape(99.dp))
                                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { editing = null }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "انصراف", fontFamily = Estedad, color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val burgerProgress by animateFloatAsState(
                targetValue = if (drawerOpen) 1f else 0f,
                animationSpec = tween(300),
                label = "burger"
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFF111C2E), RoundedCornerShape(99.dp))
                    .border(1.5.dp, Color(0x8067E8F9), RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .clickable { drawerOpen = !drawerOpen },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.4.dp)
                            .graphicsLayer {
                                rotationZ = 45f * burgerProgress
                                translationY = 6.4.dp.toPx() * burgerProgress
                            }
                            .background(Color(0xFF67E8F9), RoundedCornerShape(99.dp))
                    )
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.4.dp)
                            .graphicsLayer {
                                alpha = 1f - burgerProgress
                                scaleX = 1f - burgerProgress
                            }
                            .background(Color(0xFF67E8F9), RoundedCornerShape(99.dp))
                    )
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.4.dp)
                            .graphicsLayer {
                                rotationZ = -45f * burgerProgress
                                translationY = -6.4.dp.toPx() * burgerProgress
                            }
                            .background(Color(0xFF67E8F9), RoundedCornerShape(99.dp))
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFF0B1220), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                LogoIcon()
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "اسنپ‌کپی",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "حافظهٔ بصری شما",
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                var watcherPercent by remember {
                    mutableIntStateOf(
                        if (essentialGranted && watcherEnabled &&
                            context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                                .getBoolean("watcher_ready", false)
                        ) 100 else 0
                    )
                }
                var watcherPhase by remember {
                    mutableStateOf(
                        when {
                            !essentialGranted -> WatcherPhase.INCOMPLETE
                            watcherEnabled && watcherPercent >= 100 -> WatcherPhase.ON
                            watcherEnabled -> WatcherPhase.TURNING_ON
                            else -> WatcherPhase.OFF
                        }
                    )
                }
                val fill = watcherPercent / 100f
                val fillColor = Color(0xFF22C55E)
                val baseColor = Color(0xFF64748B)
                // روشن شدن: رنگ از راست به چپ پر می‌شود.
                // خاموش شدن: با کم شدن درصد، رنگ از چپ به راست از دست می‌رود.
                val watcherBrush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to baseColor,
                        (1f - fill).coerceIn(0f, 1f) to baseColor,
                        (1f - fill).coerceIn(0f, 1f) to fillColor,
                        1f to fillColor
                    )
                )
                // عرض قاب بر اساس متن وضعیت است: «روشنه/خاموشه» جمع‌وجورتر و
                // «درحال روشن/خاموش شدن» پهن‌تر؛ تغییر عرض نرم انیمیشن دارد.
                Column(
                    modifier = Modifier
                        .widthIn(min = 64.dp, max = 96.dp)
                        .animateContentSize(
                            animationSpec = tween(380)
                        )
                        .background(
                            Brush.linearGradient(
                                colors = if (watcherPercent > 0) {
                                    listOf(
                                        Color(0xFF4ADE80).copy(alpha = 0.20f),
                                        Color(0xFF0B1220).copy(alpha = 0.10f)
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF94A3B8).copy(alpha = 0.14f),
                                        Color(0xFF94A3B8).copy(alpha = 0.06f)
                                    )
                                }
                            ),
                            RoundedCornerShape(18.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = when {
                                watcherPercent > 0 -> Color(0xFF4ADE80).copy(alpha = 0.55f)
                                !essentialGranted -> Color(0xFFFBBF24).copy(alpha = 0.55f)
                                else -> Color(0xFF94A3B8).copy(alpha = 0.40f)
                            },
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "نگهبان",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        style = androidx.compose.ui.text.TextStyle(brush = watcherBrush)
                    )
                    val watcherStatusText = when {
                        !essentialGranted -> "دسترسی ناقصه"
                        watcherPhase == WatcherPhase.INCOMPLETE -> "دسترسی ناقصه"
                        watcherEnabled && watcherPaused -> "● متوقفه"
                        watcherPhase == WatcherPhase.TURNING_ON -> "● درحال روشن شدن"
                        watcherPhase == WatcherPhase.ON -> "● روشنه"
                        watcherPhase == WatcherPhase.TURNING_OFF -> "● درحال خاموش شدن"
                        else -> "○ خاموشه"
                    }
                    AnimatedContent(
                        targetState = watcherStatusText,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(240)) togetherWith
                                fadeOut(animationSpec = tween(160))
                        },
                        label = "watcherStatus"
                    ) { statusText ->
                        Text(
                            text = statusText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (!essentialGranted ||
                                    (watcherEnabled && watcherPaused)
                                ) {
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFFF59E0B), Color(0xFFF59E0B))
                                    )
                                } else {
                                    watcherBrush
                                }
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                WatcherSwitch(
                    enabled = watcherEnabled,
                    essentialGranted = essentialGranted,
                    onToggle = { want ->
                        if (!essentialGranted) {
                            // دسترسی ناقص است؛ سوییچ تاگل نمی‌شود، اعلان داده
                            // می‌شود و کادر دسترسی‌ها هم دوباره نشان داده می‌شود.
                            Toast.makeText(context, "اول دسترسی‌های اصلی رو بده", Toast.LENGTH_LONG).show()
                            onWatcherPermissionMissing()
                        } else {
                            onToggleWatcher(want)
                        }
                    },
                    onState = { percent, phase ->
                        watcherPercent = percent
                        watcherPhase = phase
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(15.dp)
                )
                .border(
                    width = 1.5.dp,
                    color = Color(0xFF67E8F9).copy(alpha = 0.5f),
                    shape = RoundedCornerShape(15.dp)
                )
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val c = Color(0xFF0891B2)
                drawCircle(c, radius = size.width * 0.32f,
                    center = Offset(size.width * 0.42f, size.height * 0.42f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                drawLine(c, Offset(size.width * 0.65f, size.height * 0.65f),
                    Offset(size.width * 0.88f, size.height * 0.88f),
                    strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            Spacer(modifier = Modifier.width(9.dp))
            BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.5.sp,
                    fontFamily = Estedad,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4ADE80)),
                modifier = Modifier.weight(1f).focusRequester(searchFocusRequester),
                decorationBox = { inner ->
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "جستجو: نام، مبلغ، شماره کارت…",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                    inner()
                }
            )
            if (searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { searchQuery = "" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "✕", fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        // قابلیت‌های پرو صفحهٔ اصلی؛ قفل‌دار دیده می‌شوند و با پرو فعال
        // همان‌جا باز می‌شوند، بدون رفتن به صفحهٔ اشتراک پرو.
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "search" to "⌕ جستجوی پیشرفته",
                "folders" to "🗂️ پوشه هوشمند",
                "onthisday" to "🗓️ خاطره امروز",
                "stats" to "📊 آمار خرج‌ها",
                "monthly" to "📈 گزارش ماهانه"
            ).forEach { (featureId, label) ->
                ProPlaceChip(label, proActive) { openProFeature(featureId) }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        // Compact category tiles (approved design): full-width همه, then 3 columns.
        val tileCategories = listOf(
            Triple("رسید", Color(0xFF4ADE80), "رسید بانکی"),
            Triple("کارت", Color(0xFF67E8F9), "شماره کارت"),
            Triple("چت", Color(0xFFC084FC), "چت‌ها"),
            Triple("رهگیری", Color(0xFFFBBF24), "کد رهگیری"),
            Triple("موبایل", Color(0xFF93C5FD), "شماره موبایل"),
            Triple("متفرقه", Color(0xFFCBD5E1), "متفرقه")
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF0891B2), Color(0xFF164E63))
                    ),
                    RoundedCornerShape(16.dp)
                )
                .then(
                    if (selectedCategory == "همه") {
                        Modifier.border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(16.dp))
                    } else Modifier
                )
                .clip(RoundedCornerShape(16.dp))
                .clickable { selectedCategory = "همه" }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "همه",
                    fontFamily = Estedad,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    // رکوردهای خزانه در شمارش صفحهٔ اصلی هم دیده نمی‌شوند.
                    text = "${localRecords.count { !it.vault }.toPersian()} مورد",
                    fontFamily = Estedad,
                    fontSize = 12.sp,
                    color = Color(0xFFCFFAFE)
                )
            }
        }
        Spacer(modifier = Modifier.height(9.dp))
        tileCategories.chunked(3).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowTiles.forEach { (label, accent, category) ->
                    val count = localRecords.count { !it.vault && it.category == category }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF12263F), RoundedCornerShape(16.dp))
                            .then(
                                if (selectedCategory == category) {
                                    Modifier.border(1.5.dp, accent, RoundedCornerShape(16.dp))
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(accent.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(99.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            CategoryLineIcon(category, accent)
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = label,
                            fontFamily = Estedad,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1
                        )
                        Text(
                            text = "${count.toPersian()} مورد",
                            fontFamily = Estedad,
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(9.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "آخرین شکارها",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            ProPlaceChip("📄 Excel و PDF", proActive) {
                openProFeature("export")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (visibleRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Box(
                        modifier = Modifier.size(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cyan = Color(0xFF67E8F9)
                            drawCircle(
                                color = cyan.copy(alpha = 0.22f),
                                radius = size.minDimension / 2f - 1f,
                                center = center,
                                style = Stroke(width = 1.5f)
                            )
                            // Dashed middle ring
                            for (i in 0 until 36) {
                                if (i % 2 == 0) {
                                    drawArc(
                                        color = cyan.copy(alpha = 0.5f),
                                        startAngle = i * 10f,
                                        sweepAngle = 6f,
                                        useCenter = false,
                                        topLeft = Offset(size.width * 0.115f, size.height * 0.115f),
                                        size = Size(size.width * 0.77f, size.height * 0.77f),
                                        style = Stroke(width = 1.5f, cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "✦",
                            fontSize = 15.sp,
                            color = Color(0xFF67E8F9),
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 18.dp)
                        )
                        Text(
                            text = "✦",
                            fontSize = 13.sp,
                            color = Color(0xFFFACC15),
                            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 14.dp, start = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .graphicsLayer { rotationZ = -4f }
                                .shadow(18.dp, RoundedCornerShape(28.dp), clip = false)
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF155E75), Color(0xFF0B1220))
                                    )
                                )
                                .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(28.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(44.dp)) {
                                val s = size.minDimension / 40f
                                val stroke = Stroke(
                                    width = 2.4f * s,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                                val light = Color(0xFFCFFAFE)
                                // Screenshot frame brackets
                                drawLine(light, Offset(4f * s, 12f * s), Offset(4f * s, 6f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(4f * s, 4f * s), Offset(12f * s, 4f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(28f * s, 4f * s), Offset(36f * s, 4f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(36f * s, 4f * s), Offset(36f * s, 12f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(36f * s, 28f * s), Offset(36f * s, 36f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(36f * s, 36f * s), Offset(28f * s, 36f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(12f * s, 36f * s), Offset(4f * s, 36f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(4f * s, 36f * s), Offset(4f * s, 28f * s), stroke.width, StrokeCap.Round)
                                // Check mark
                                drawLine(light, Offset(14f * s, 20f * s), Offset(18f * s, 24f * s), stroke.width, StrokeCap.Round)
                                drawLine(light, Offset(18f * s, 24f * s), Offset(27f * s, 14f * s), stroke.width, StrokeCap.Round)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = if (records.none { !it.vault }) {
                            "منتظر اولین شکارم"
                        } else {
                            "هنوز چیزی اینجا نیست"
                        },
                        fontFamily = Estedad,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (records.none { !it.vault }) {
                            "یه اسکرین‌شات بگیر\nبقیه‌ش با من"
                        } else {
                            "تو این دسته هنوز چیزی ثبت نشده"
                        },
                        fontFamily = Estedad,
                        fontSize = 13.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
                    )
                    if (records.none { !it.vault }) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "رسید" to Color(0xFF86EFAC),
                                "کارت" to Color(0xFF67E8F9),
                                "چت" to Color(0xFFD8B4FE),
                                "رهگیری" to Color(0xFFFCD34D)
                            ).forEach { (label, chipColor) ->
                                Text(
                                    text = label,
                                    fontFamily = Estedad,
                                    fontSize = 12.sp,
                                    color = chipColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xFF12263F))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                visibleRecords.forEach { record ->
                    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value != androidx.compose.material3.SwipeToDismissBoxValue.Settled) {
                                deleting = record
                            }
                            false
                        }
                    )
                    androidx.compose.material3.SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFB91C1C), Color(0xFF7F1D1D))
                                        )
                                    ),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TrashLineIcon(Color(0xFFFEE2E2))
                                    Text(
                                        text = "حذف",
                                        fontFamily = Estedad,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEE2E2)
                                    )
                                }
                            }
                        }
                    ) {
                    RecordRow(
                        record,
                        proActive = proActive,
                        onEdit = { editing = record },
                        onProAction = { featureId -> openProFeature(featureId, record) }
                    ) {
                        val clipboard = context.getSystemService(
                            Context.CLIPBOARD_SERVICE
                        ) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText(
                                record.kind,
                                when (record.kind) {
                                    "رسید بانکی" -> record.display
                                    "چت" -> if (record.detail.isNotEmpty()) {
                                        record.detail + "\n" + record.display
                                    } else {
                                        record.display
                                    }
                                    else -> record.value
                                }
                            )
                        )
                        Toast.makeText(
                            context,
                            "${record.kind} کپی شد",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

    }

    }
    if (drawerOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { drawerOpen = false }
                .statusBarsPadding()
                .padding(top = 72.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
            contentAlignment = Alignment.TopStart
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 340.dp)
                    .heightIn(max = 560.dp)
                    .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                    .background(
                        Brush.linearGradient(listOf(Color(0xF212263F), Color(0xF20B1220))),
                        RoundedCornerShape(24.dp)
                    )
                    .border(1.dp, Color(0x8067E8F9), RoundedCornerShape(24.dp))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "منوی اسنپ‌کپی", fontFamily = Estedad, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(text = "✦", fontSize = 14.sp, color = Color(0xFF67E8F9))
                }
                DrawerItem("gear", "تنظیمات", "گزارش زنده و امکانات") {
                    drawerOpen = false
                    settingsOpen = true
                }
                DrawerItem("book", "راهنما", "چطور اسکرین‌شات‌ها شکار می‌شن") {
                    drawerOpen = false
                    Toast.makeText(context, "راهنما به‌زودی می‌آید", Toast.LENGTH_SHORT).show()
                }
                DrawerItem("diamond", "اشتراک پرو", "امکانات کامل اسنپ‌کپی", highlighted = true) {
                    drawerOpen = false
                    proOpen = true
                }
                DrawerItem("info", "درباره", "نسخه و معرفی برنامه") {
                    drawerOpen = false
                    Toast.makeText(context, "اسنپ‌کپی، نسخه آزمایشی", Toast.LENGTH_SHORT).show()
                }
                TextButton(
                    onClick = { drawerOpen = false },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)
                ) {
                    Text(text = "بستن", fontFamily = Estedad, color = Color(0xFF94A3B8))
                }
            }
        }
    }

    if (proOpen) {
        // صفحهٔ پرو روی صفحهٔ اصلی می‌نشیند؛ لمس‌هایش نباید به دکمه‌ها و
        // رکوردهای زیر آن برسند.
        Box(
            modifier = Modifier.fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { }
        ) {
        com.snapcopy.app.pro.ProScreen(
            records = localRecords.map { record ->
                com.snapcopy.app.data.RecordsDb.Record(
                    record.kind, record.value, record.display, record.detail,
                    record.category, record.time, record.imageUri, record.sourceApp,
                    record.name, record.note, record.tags, record.vault, record.reminder, record.autoDelete
                )
            },
            onClose = {
                proOpen = false
                proActive = com.snapcopy.app.pro.ProState.isPro(context)
            },
            onChanged = {
                localRecords = com.snapcopy.app.data.RecordsDb(context).all().map { record ->
                    CatchRecord(
                        record.kind, record.value, record.display, record.detail,
                        record.category, record.time, record.imageUri, record.sourceApp,
                        record.name, record.note, record.tags, record.vault, record.reminder, record.autoDelete
                    )
                }
            },
            onApplyFilter = { query, category ->
                searchQuery = query
                selectedCategory = category
                proOpen = false
            }
        )
        }
    }

    proFeatureOpen?.let { featureId ->
        // پنل قابلیت در جای درست خودش باز می‌شود و لمسش به زیر آن نمی‌رسد.
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { proFeatureOpen = null }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
                    .heightIn(max = 720.dp)
                    .shadow(28.dp, RoundedCornerShape(28.dp),
                        ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                    .background(
                        Brush.linearGradient(listOf(Color(0xF712263F), Color(0xF70B1220))),
                        RoundedCornerShape(28.dp)
                    )
                    .border(1.dp, Color(0x7367E8F9), RoundedCornerShape(28.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                com.snapcopy.app.pro.ProFeaturePanel(
                    featureId = featureId,
                    records = localRecords.map { record ->
                        com.snapcopy.app.data.RecordsDb.Record(
                            record.kind, record.value, record.display, record.detail,
                            record.category, record.time, record.imageUri,
                            record.sourceApp, record.name, record.note, record.tags,
                            record.vault, record.reminder, record.autoDelete
                        )
                    },
                    pro = proActive,
                    focusValue = proFocusValue,
                    initialImageUri = proImageUri,
                    onChanged = {
                        localRecords = com.snapcopy.app.data.RecordsDb(context).all()
                            .map { record ->
                                CatchRecord(
                                    record.kind, record.value, record.display,
                                    record.detail, record.category, record.time,
                                    record.imageUri, record.sourceApp, record.name,
                                    record.note, record.tags, record.vault,
                                    record.reminder, record.autoDelete
                                )
                            }
                    },
                    onApplyFilter = { query, category ->
                        searchQuery = query
                        selectedCategory = category
                        proFeatureOpen = null
                    }
                )
                if (!proActive) {
                    TextButton(
                        onClick = {
                            proFeatureOpen = null
                            proOpen = true
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .padding(top = 10.dp)
                    ) {
                        Text(
                            text = "◆ فعال کردن پرو برای نامحدود",
                            fontFamily = Estedad, fontWeight = FontWeight.Bold,
                            color = Color(0xFFFACC15)
                        )
                    }
                }
                TextButton(
                    onClick = { proFeatureOpen = null },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp)
                ) {
                    Text(text = "بستن", fontFamily = Estedad, color = Color(0xFF94A3B8))
                }
            }
        }
    }

    if (settingsOpen) {
        var settingsRecording by remember { mutableStateOf(DebugLog.isRecording(context)) }
        var autoDeleteExpanded by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { settingsOpen = false }.statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 72.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp).heightIn(max = 700.dp)
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color(0xFF22D3EE), spotColor = Color(0xFF22D3EE))
                    .background(Brush.linearGradient(listOf(Color(0xF212263F), Color(0xF20B1220))), RoundedCornerShape(28.dp))
                    .border(1.dp, Color(0x8067E8F9), RoundedCornerShape(28.dp))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }.verticalScroll(rememberScrollState()).padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "تنظیمات", fontFamily = Estedad, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(text = "گزارش زنده و امکانات برنامه", fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFF94A3B8))
                    }
                    Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color(0xFF67E8F9).copy(alpha = 0.55f),
                                radius = size.minDimension / 2f - 2.dp.toPx(),
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(7.dp.toPx(), 6.dp.toPx())
                                    )
                                )
                            )
                        }
                        MenuLineIcon("gear", Color(0xFF67E8F9))
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(Color(0xFF12263F), RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0x4067E8F9), RoundedCornerShape(22.dp)).padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "● گزارش زنده", fontFamily = Estedad, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = "برای تست و عیب‌یابی برنامه", fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8))
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .border(1.5.dp, if (settingsRecording) Color(0xFFF87171) else Color(0xFF22D3EE), RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                if (settingsRecording) {
                                    val saved = DebugLog.stopAndSave(context)
                                    settingsRecording = false
                                    Toast.makeText(context, if (saved != null) "گزارش ذخیره شد: $saved" else "ذخیره گزارش نشد", Toast.LENGTH_LONG).show()
                                } else {
                                    DebugLog.start(context)
                                    settingsRecording = true
                                    Toast.makeText(context, "ثبت گزارش شروع شد؛ اسکرین‌شات بگیر و دوباره بزن تا ذخیره شود", Toast.LENGTH_LONG).show()
                                }
                            }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = if (settingsRecording) "در حال ثبت… ذخیره کن" else "شروع گزارش", fontFamily = Estedad, fontWeight = FontWeight.Bold, color = if (settingsRecording) Color(0xFFFCA5A5) else Color(0xFF67E8F9))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(Color(0xFF12263F), RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0x4067E8F9), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "امکانات پرو ◆", fontFamily = Estedad, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFFFACC15)
                    )
                    listOf(
                        "lock" to "🔒 قفل برنامه",
                        "autodelete" to "🧹 حذف خودکار",
                        "backup" to "💾 پشتیبان‌گیری"
                    ).forEach { (featureId, label) ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Color(0x1422D3EE), RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0x4067E8F9), RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (featureId == "autodelete") {
                                            // حذف خودکار کشویی است: زیر همین ردیف
                                            // در تنظیمات باز و بسته می‌شود، نه پاپ‌آپ.
                                            proActive =
                                                com.snapcopy.app.pro.ProState.isPro(context)
                                            if (proActive) {
                                                autoDeleteExpanded = !autoDeleteExpanded
                                            } else {
                                                settingsOpen = false
                                                proOpen = true
                                            }
                                        } else {
                                            settingsOpen = false
                                            openProFeature(featureId)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label, fontFamily = Estedad, fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold, color = Color.White
                                )
                                Text(
                                    text = when {
                                        !proActive -> "🔒"
                                        featureId == "autodelete" && autoDeleteExpanded -> "⌃ ◆"
                                        featureId == "autodelete" -> "⌄ ◆"
                                        else -> "◆"
                                    },
                                    fontSize = 14.sp,
                                    color = if (proActive) Color(0xFFFACC15)
                                    else Color(0xFF94A3B8)
                                )
                            }
                            if (featureId == "autodelete") {
                                AnimatedVisibility(
                                    visible = autoDeleteExpanded,
                                    enter = expandVertically(tween(300)) + fadeIn(tween(300)),
                                    exit = shrinkVertically(tween(250)) + fadeOut(tween(200))
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth()
                                            .padding(top = 8.dp)
                                    ) {
                                        com.snapcopy.app.pro.AutoDeleteDrawer(
                                            onClose = { autoDeleteExpanded = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "اسنپ‌کپی · حافظه بصری شما",
                    fontFamily = Estedad,
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
                )
                TextButton(onClick = { settingsOpen = false }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) {
                    Text(text = "بستن", fontFamily = Estedad, color = Color(0xFF94A3B8))
                }
            }
        }
    }
}

}


@Composable
private fun ProPlaceChip(label: String, proActive: Boolean, onClick: () -> Unit) {
    Text(
        text = label + if (proActive) " ◆" else " 🔒",
        fontFamily = Estedad, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
        color = if (proActive) Color(0xFFFACC15) else Color(0xFFCBD5E1),
        maxLines = 1,
        modifier = Modifier
            .background(Color(0xFF12263F), RoundedCornerShape(99.dp))
            .border(
                1.dp,
                if (proActive) Color(0x66FACC15) else Color(0x4067E8F9),
                RoundedCornerShape(99.dp)
            )
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun DrawerItem(
    icon: String,
    title: String,
    description: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .background(
                if (highlighted) Brush.horizontalGradient(listOf(Color(0xB30891B2), Color(0x5922D3EE)))
                else Brush.horizontalGradient(listOf(Color(0x1722D3EE), Color(0x1722D3EE))),
                shape
            )
            .border(
                if (highlighted) 1.5.dp else 1.dp,
                if (highlighted) Color(0xFF22D3EE) else Color(0x2E67E8F9),
                shape
            )
            .clip(shape)
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(
                    if (highlighted) Color(0x4022D3EE) else Color(0xFF164E63),
                    RoundedCornerShape(99.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            MenuLineIcon(
                icon,
                when {
                    icon == "diamond" -> Color(0xFFFACC15)
                    highlighted -> Color(0xFFA5F3FC)
                    else -> Color(0xFF67E8F9)
                }
            )
        }
        Spacer(modifier = Modifier.width(11.dp))
        Column {
            Text(
                text = title,
                fontFamily = Estedad,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = description,
                fontFamily = Estedad,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun TrashLineIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w * 0.14f, h * 0.24f), Offset(w * 0.86f, h * 0.24f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.24f), Offset(w * 0.42f, h * 0.12f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.58f, h * 0.12f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.12f), Offset(w * 0.58f, h * 0.12f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.32f)
            lineTo(w * 0.30f, h * 0.86f)
            quadraticTo(w * 0.31f, h * 0.92f, w * 0.38f, h * 0.92f)
            lineTo(w * 0.62f, h * 0.92f)
            quadraticTo(w * 0.69f, h * 0.92f, w * 0.70f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.32f)
        }
        drawPath(body, color, style = stroke)
        drawLine(color, Offset(w * 0.43f, h * 0.46f), Offset(w * 0.45f, h * 0.76f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.57f, h * 0.46f), Offset(w * 0.55f, h * 0.76f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
private fun CategoryLineIcon(category: String, color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        when (category) {
            "رسید بانکی" -> {
                val path = Path().apply {
                    moveTo(w * 0.24f, h * 0.10f)
                    lineTo(w * 0.76f, h * 0.10f)
                    lineTo(w * 0.76f, h * 0.90f)
                    lineTo(w * 0.64f, h * 0.80f)
                    lineTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.36f, h * 0.80f)
                    lineTo(w * 0.24f, h * 0.90f)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(w * 0.38f, h * 0.34f), Offset(w * 0.62f, h * 0.34f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.38f, h * 0.52f), Offset(w * 0.62f, h * 0.52f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            "شماره کارت" -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.08f, h * 0.22f),
                    size = Size(w * 0.84f, h * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.08f, h * 0.40f), Offset(w * 0.92f, h * 0.40f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.20f, h * 0.62f), Offset(w * 0.46f, h * 0.62f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            "چت‌ها" -> {
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.14f)
                    lineTo(w * 0.84f, h * 0.14f)
                    quadraticTo(w * 0.92f, h * 0.14f, w * 0.92f, h * 0.24f)
                    lineTo(w * 0.92f, h * 0.62f)
                    quadraticTo(w * 0.92f, h * 0.72f, w * 0.82f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.72f)
                    lineTo(w * 0.24f, h * 0.90f)
                    lineTo(w * 0.24f, h * 0.72f)
                    lineTo(w * 0.16f, h * 0.72f)
                    quadraticTo(w * 0.08f, h * 0.72f, w * 0.08f, h * 0.62f)
                    lineTo(w * 0.08f, h * 0.24f)
                    quadraticTo(w * 0.08f, h * 0.14f, w * 0.16f, h * 0.14f)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawCircle(color, radius = 1.05.dp.toPx(), center = Offset(w * 0.34f, h * 0.43f))
                drawCircle(color, radius = 1.05.dp.toPx(), center = Offset(w * 0.50f, h * 0.43f))
                drawCircle(color, radius = 1.05.dp.toPx(), center = Offset(w * 0.66f, h * 0.43f))
            }
            "شماره موبایل" -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.28f, h * 0.08f),
                    size = Size(w * 0.44f, h * 0.84f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.42f, h * 0.82f), Offset(w * 0.58f, h * 0.82f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            "متفرقه" -> {
                drawCircle(color, radius = 1.4.dp.toPx(), center = Offset(w * 0.28f, h * 0.28f))
                drawCircle(color, radius = 1.4.dp.toPx(), center = Offset(w * 0.72f, h * 0.28f))
                drawCircle(color, radius = 1.4.dp.toPx(), center = Offset(w * 0.28f, h * 0.72f))
                drawCircle(color, radius = 1.4.dp.toPx(), center = Offset(w * 0.72f, h * 0.72f))
            }
            else -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    lineTo(w * 0.86f, h * 0.28f)
                    lineTo(w * 0.86f, h * 0.70f)
                    lineTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.14f, h * 0.70f)
                    lineTo(w * 0.14f, h * 0.28f)
                    close()
                    moveTo(w * 0.14f, h * 0.28f)
                    lineTo(w * 0.50f, h * 0.46f)
                    lineTo(w * 0.86f, h * 0.28f)
                    moveTo(w * 0.50f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.90f)
                }
                drawPath(path, color, style = stroke)
            }
        }
    }
}

@Composable
private fun MenuLineIcon(kind: String, color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        when (kind) {
            "gear" -> {
                drawCircle(color, radius = w * 0.16f, center = center, style = stroke)
                for (i in 0 until 8) {
                    val angle = i * Math.PI / 4
                    val inner = w * 0.30f
                    val outer = w * 0.44f
                    drawLine(
                        color,
                        Offset(center.x + (inner * kotlin.math.cos(angle)).toFloat(), center.y + (inner * kotlin.math.sin(angle)).toFloat()),
                        Offset(center.x + (outer * kotlin.math.cos(angle)).toFloat(), center.y + (outer * kotlin.math.sin(angle)).toFloat()),
                        strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round
                    )
                }
            }
            "book" -> {
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.82f)
                    lineTo(w * 0.22f, h * 0.22f)
                    quadraticTo(w * 0.22f, h * 0.12f, w * 0.34f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.82f)
                    lineTo(w * 0.34f, h * 0.82f)
                    quadraticTo(w * 0.22f, h * 0.82f, w * 0.22f, h * 0.70f)
                    moveTo(w * 0.22f, h * 0.82f)
                    quadraticTo(w * 0.22f, h * 0.92f, w * 0.34f, h * 0.92f)
                    lineTo(w * 0.84f, h * 0.92f)
                    lineTo(w * 0.84f, h * 0.82f)
                }
                drawPath(path, color, style = stroke)
            }
            "diamond" -> {
                val path = Path().apply {
                    moveTo(w * 0.30f, h * 0.14f)
                    lineTo(w * 0.70f, h * 0.14f)
                    lineTo(w * 0.92f, h * 0.40f)
                    lineTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.08f, h * 0.40f)
                    close()
                    moveTo(w * 0.08f, h * 0.40f)
                    lineTo(w * 0.92f, h * 0.40f)
                    moveTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.36f, h * 0.40f)
                    lineTo(w * 0.44f, h * 0.14f)
                    moveTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.64f, h * 0.40f)
                    lineTo(w * 0.56f, h * 0.14f)
                }
                drawPath(path, color, style = stroke)
            }
            else -> {
                drawCircle(color, radius = w * 0.42f, center = center, style = stroke)
                drawLine(color, Offset(center.x, h * 0.44f), Offset(center.x, h * 0.68f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color, radius = 1.2.dp.toPx(), center = Offset(center.x, h * 0.30f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordRow(
    record: CatchRecord,
    proActive: Boolean = false,
    onEdit: () -> Unit = {},
    onProAction: (String) -> Unit = {},
    onCopy: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF12263F)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rowContext = androidx.compose.ui.platform.LocalContext.current
            val thumbnail = remember(record.imageUri) {
                if (record.imageUri.isEmpty()) {
                    null
                } else {
                    try {
                        if (android.os.Build.VERSION.SDK_INT < 29) {
                            null
                        } else rowContext.contentResolver.loadThumbnail(
                            Uri.parse(record.imageUri),
                            android.util.Size(120, 160),
                            null
                        )
                    } catch (e: Exception) {
                        null
                    }
                }
            }
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(52.dp)
                        .height(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF164E63), RoundedCornerShape(12.dp))
                        .clickable { onProAction("redact") }
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(64.dp)
                        .background(
                            when (record.kind) {
                                "شماره موبایل" -> Color(0xFF052E16)
                                "شماره شبا" -> Color(0xFF451A03)
                                else -> Color(0xFF164E63)
                            },
                            RoundedCornerShape(13.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionIcon(
                        when (record.kind) {
                            "شماره موبایل" -> PermissionKind.NOTIFICATIONS
                            "شماره شبا" -> PermissionKind.BATTERY
                            else -> PermissionKind.OVERLAY
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(
                                if (record.detail.isNotEmpty() && (record.kind == "شماره کارت" || record.kind == "شماره شبا" || record.kind == "چت")) {
                                    "${record.kind} · ${record.detail}"
                                } else {
                                    record.kind
                                }
                            )
                            if (record.name.isNotEmpty()) append(" · " + record.name)
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRecordTime(record.time),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                Text(
                    text = record.display,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    style = androidx.compose.ui.text.TextStyle(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                    ),
                    color = Color.White
                )
                val meta = listOf(
                    record.note,
                    if (record.tags.isNotEmpty()) "🏷️ " + record.tags else "",
                    record.sourceApp
                ).filter { it.isNotEmpty() }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        maxLines = 1,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Color(0x1F67E8F9), RoundedCornerShape(50))
                    .border(1.dp, Color(0x8067E8F9), RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .clickable { onEdit() },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✎", fontSize = 15.sp, color = Color(0xFF67E8F9))
            }
            Spacer(modifier = Modifier.width(7.dp))
            Box(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0E7490), Color(0xFF06B6D4))
                        ),
                        RoundedCornerShape(50)
                    )
                    .clip(RoundedCornerShape(50))
                    .clickable { onCopy() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "کپی",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        // قابلیت‌های پرو روی خود رکورد؛ قفل‌دار دیده می‌شوند و با پرو فعال
        // همان‌جا برای همین رکورد باز می‌شوند. محو عکس روزی ۲ بار رایگان است.
        Row(
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf(
                "vault" to "🔐 خزانه",
                "reminder" to "◷ یادآور",
                "tags" to "🏷️ برچسب",
                "share" to "✦ اشتراک تمیز",
                "contact" to "👤 کپی مخاطب"
            ).forEach { (featureId, label) ->
                ProPlaceChip(label, proActive) { onProAction(featureId) }
            }
            // حذف انتخابی همین اسکرین‌شات از گالری؛ رکوردش در برنامه می‌ماند.
            if (record.imageUri.isNotBlank()) {
                ProPlaceChip("🧹 حذف از گالری", proActive) {
                    onProAction("autodelete")
                }
            }
            if (record.imageUri.isNotBlank()) {
                Text(
                    text = "🫥 محو عکس" + if (proActive) " ◆" else " · رایگان",
                    fontFamily = Estedad, fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9),
                    maxLines = 1,
                    modifier = Modifier
                        .background(Color(0xFF0B1220), RoundedCornerShape(99.dp))
                        .border(1.dp, Color(0x4067E8F9), RoundedCornerShape(99.dp))
                        .clip(RoundedCornerShape(99.dp))
                        .clickable { onProAction("redact") }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        }
    }
}

private fun formatRecordTime(time: Long): String {
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = time }
    val clock = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(time)
        .map { char -> if (char.isDigit()) '۰' + (char - '0') else char }
        .joinToString("")
    val sameDay = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
        now.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)
    val yesterday = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -1)
    }
    val isYesterday = yesterday.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
        yesterday.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> "امروز $clock"
        isYesterday -> "دیروز $clock"
        else -> clock
    }
}

@Composable
private fun WatchdogDialog(
    missingItems: List<PermissionItem>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() }
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = Color(0x33FBBF24),
                        spotColor = Color(0x33FBBF24)
                    )
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF12263F), Color(0xFF0B1220))
                        ),
                        RoundedCornerShape(28.dp)
                    )
                    .border(1.dp, Color(0x8CFBBF24), RoundedCornerShape(28.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(62.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color(0x8CFBBF24),
                                radius = size.minDimension / 2f - 1.dp.toPx(),
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect
                                        .dashPathEffect(floatArrayOf(6f, 6f))
                                )
                            )
                        }
                        Box(
                            modifier = Modifier.size(42.dp)
                                .graphicsLayer { rotationZ = -4f }
                                .shadow(
                                    elevation = 14.dp,
                                    shape = RoundedCornerShape(17.dp),
                                    ambientColor = Color(0xFFFBBF24),
                                    spotColor = Color(0xFFFBBF24)
                                )
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF3A2A08), Color(0xFF0B1220))
                                    ),
                                    RoundedCornerShape(17.dp)
                                )
                                .border(1.5.dp, Color(0xFFFBBF24), RoundedCornerShape(17.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(26.dp)) {
                                val u = size.width / 24f
                                drawPath(
                                    Path().apply {
                                        moveTo(12f * u, 3f * u)
                                        lineTo(1.8f * u, 20.5f * u)
                                        lineTo(22.2f * u, 20.5f * u)
                                        close()
                                    },
                                    Color(0xFFFBBF24)
                                )
                                drawRoundRect(
                                    color = Color(0xFF451A03),
                                    topLeft = Offset(11f * u, 9.5f * u),
                                    size = Size(2f * u, 6f * u),
                                    cornerRadius = CornerRadius(1f * u, 1f * u)
                                )
                                drawCircle(
                                    Color(0xFF451A03),
                                    1.3f * u,
                                    Offset(12f * u, 18f * u)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (missingItems.size == 1) {
                            "یک دسترسی خاموش شده"
                        } else {
                            "چند دسترسی خاموش شده"
                        },
                        fontFamily = Estedad,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "برای اینکه اسنپ‌کپی اسکرین‌شات‌های جدید را شکار و مرتب کند، " +
                        "دسترسی‌های زیر را دوباره فعال کن:",
                    fontFamily = Estedad,
                    fontSize = 13.sp,
                    lineHeight = 22.sp,
                    color = Color(0xFFA8BDD3)
                )
                Spacer(modifier = Modifier.height(16.dp))
                PermissionGroup(
                    missingItems,
                    accent = Color(0xFF67E8F9),
                    onDark = true
                )
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(99.dp))
                        .border(1.dp, Color(0x6694A3B8), RoundedCornerShape(99.dp))
                        .clickable { onDismiss() }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "بعداً",
                        fontFamily = Estedad,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderCard(grantedCount: Int, totalCount: Int) {
    val progress = if (totalCount == 0) 0f else grantedCount.toFloat() / totalCount.toFloat()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF155E75), Color(0xFF0E7490), Color(0xFF0891B2))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(18.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = Color(0xFF0B1220),
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    LogoIcon()
                }
                Column {
                    Text(
                        text = "اسنپ‌کپی",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "مرتب‌ساز هوشمند اسکرین‌شات‌ها",
                        fontSize = 12.5.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "دسترسی‌های اصلی",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Text(
                    text = "${grantedCount.toPersian()} از ${totalCount.toPersian()} فعال شده",
                    fontSize = 12.5.sp,
                    color = Color.White.copy(alpha = 0.82f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(
                        Color.White.copy(alpha = 0.25f),
                        RoundedCornerShape(50)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .background(Color(0xFFFBBF24), RoundedCornerShape(50))
                )
            }
        }
    }
}

private fun Int.toPersian(): String {
    val digits = listOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return toString().map { ch ->
        if (ch.isDigit()) digits[ch.digitToInt()] else ch
    }.joinToString("")
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun PermissionGroup(
    items: List<PermissionItem>,
    accent: Color? = null,
    onDark: Boolean = false
) {
    val groupShape = RoundedCornerShape(
        when {
            onDark -> 21.dp
            accent != null -> 26.dp
            else -> 18.dp
        }
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (accent != null) {
                    Modifier.border(
                        width = 1.dp,
                        color = accent.copy(alpha = if (onDark) 0.45f else 0.42f),
                        shape = groupShape
                    )
                } else {
                    Modifier
                }
            ),
        shape = groupShape,
        colors = CardDefaults.cardColors(
            containerColor = if (onDark) {
                Color(0xFF101E33)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (accent != null) 6.dp else 1.dp
        )
    ) {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = if (onDark) {
                            Color.White.copy(alpha = 0.07f)
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                        }
                    )
                }
                PermissionRow(item, onDark)
            }
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem, onDark: Boolean = false) {
    val isBattery = item.kind == PermissionKind.BATTERY
    val dark = onDark || isSystemInDarkTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = when {
                        item.granted && dark -> Color(0xFF052E16)
                        item.granted -> Color(0xFFDCFCE7)
                        isBattery && dark -> Color(0xFF451A03)
                        isBattery -> Color(0xFFFFFBEB)
                        dark -> Color(0xFF164E63)
                        else -> Color(0xFFECFEFF)
                    },
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            PermissionIcon(item.kind)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (onDark) Color.White else Color.Unspecified
            )
            Text(
                text = item.description,
                fontSize = 12.sp,
                color = if (onDark) {
                    Color(0xFF94A3B8)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                }
            )
        }
        if (item.granted) {
            Box(
                modifier = Modifier
                    .background(
                        if (dark) Color(0xFF052E16) else Color(0xFFDCFCE7),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "فعال است",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(50),
                        spotColor = Color(0xFF0891B2)
                    )
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0E7490), Color(0xFF06B6D4))
                        ),
                        RoundedCornerShape(50)
                    )
                    .clip(RoundedCornerShape(50))
                    .clickable { item.onRequest() }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "فعال کردن",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun LogoIcon() {
    Canvas(modifier = Modifier.size(30.dp)) {
        val s = size.width / 24f
        val cyan = Color(0xFF67E8F9)
        val teal = Color(0xFF0E7490)
        val bracketStroke = Stroke(width = 1.7f * s, cap = StrokeCap.Round)
        // قاب اسکرین‌شات
        val brackets = Path().apply {
            moveTo(4f * s, 8.5f * s)
            lineTo(4f * s, 5.5f * s)
            quadraticBezierTo(4f * s, 4f * s, 5.5f * s, 4f * s)
            lineTo(8.5f * s, 4f * s)
            moveTo(15.5f * s, 4f * s)
            lineTo(18.5f * s, 4f * s)
            quadraticBezierTo(20f * s, 4f * s, 20f * s, 5.5f * s)
            lineTo(20f * s, 8.5f * s)
            moveTo(20f * s, 15.5f * s)
            lineTo(20f * s, 18.5f * s)
            quadraticBezierTo(20f * s, 20f * s, 18.5f * s, 20f * s)
            lineTo(15.5f * s, 20f * s)
            moveTo(8.5f * s, 20f * s)
            lineTo(5.5f * s, 20f * s)
            quadraticBezierTo(4f * s, 20f * s, 4f * s, 18.5f * s)
            lineTo(4f * s, 15.5f * s)
        }
        drawPath(brackets, cyan, style = bracketStroke)
        // کارت وسط قاب
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(8f * s, 8.5f * s),
            size = Size(8f * s, 7.5f * s),
            cornerRadius = CornerRadius(1.3f * s, 1.3f * s)
        )
        drawLine(teal, Offset(9.5f * s, 11f * s), Offset(14.5f * s, 11f * s), 1.1f * s, StrokeCap.Round)
        drawLine(teal, Offset(9.5f * s, 13.5f * s), Offset(13f * s, 13.5f * s), 1.1f * s, StrokeCap.Round)
        // نشان تیک طلایی
        drawCircle(Color(0xFFD9A441), 2.4f * s, Offset(16.5f * s, 16.5f * s))
        val check = Path().apply {
            moveTo(15.4f * s, 16.6f * s)
            lineTo(16.2f * s, 17.4f * s)
            lineTo(17.8f * s, 15.7f * s)
        }
        drawPath(
            check,
            Color(0xFF0B1220),
            style = Stroke(width = 0.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun PermissionIcon(kind: PermissionKind) {
    val dark = isSystemInDarkTheme()
    Canvas(modifier = Modifier.size(23.dp)) {
        val s = size.width / 24f
        when (kind) {
            PermissionKind.GALLERY -> {
                drawRoundRect(
                    color = if (dark) Color(0xFF14532D) else Color(0xFFBBF7D0),
                    topLeft = Offset(2.5f * s, 4.5f * s),
                    size = Size(19f * s, 15f * s),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawCircle(Color(0xFFFBBF24), 1.9f * s, Offset(8.2f * s, 9.2f * s))
                val mountain = Path().apply {
                    moveTo(4f * s, 17.5f * s)
                    lineTo(8.8f * s, 12.7f * s)
                    lineTo(12f * s, 15.9f * s)
                    lineTo(15f * s, 12.9f * s)
                    lineTo(20f * s, 17.5f * s)
                    lineTo(20f * s, 18f * s)
                    quadraticBezierTo(20f * s, 19.5f * s, 18.5f * s, 19.5f * s)
                    lineTo(5.5f * s, 19.5f * s)
                    quadraticBezierTo(4f * s, 19.5f * s, 4f * s, 18f * s)
                    close()
                }
                drawPath(
                    mountain,
                    if (dark) Color(0xFF4ADE80) else Color(0xFF16A34A)
                )
            }
            PermissionKind.OVERLAY -> {
                drawRoundRect(
                    color = Color(0xFF155E75),
                    topLeft = Offset(3f * s, 3f * s),
                    size = Size(13f * s, 13f * s),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFF22D3EE),
                    topLeft = Offset(8f * s, 8f * s),
                    size = Size(13f * s, 13f * s),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawRoundRect(
                    color = Color(0xFF083344),
                    topLeft = Offset(11f * s, 11f * s),
                    size = Size(7f * s, 2f * s),
                    cornerRadius = CornerRadius(1f * s, 1f * s)
                )
                drawRoundRect(
                    color = Color(0xFF083344).copy(alpha = 0.65f),
                    topLeft = Offset(11f * s, 14.6f * s),
                    size = Size(4.6f * s, 2f * s),
                    cornerRadius = CornerRadius(1f * s, 1f * s)
                )
            }
            PermissionKind.NOTIFICATIONS -> {
                val bell = Path().apply {
                    moveTo(12f * s, 3f * s)
                    cubicTo(
                        8.7f * s, 3f * s, 6f * s, 5.7f * s, 6f * s, 9f * s
                    )
                    lineTo(6f * s, 13.2f * s)
                    cubicTo(
                        6f * s, 14.2f * s, 5.6f * s, 15.2f * s, 4.9f * s, 15.9f * s
                    )
                    lineTo(4f * s, 16.8f * s)
                    lineTo(4f * s, 18f * s)
                    lineTo(20f * s, 18f * s)
                    lineTo(20f * s, 16.8f * s)
                    lineTo(19.1f * s, 15.9f * s)
                    cubicTo(
                        18.4f * s, 15.2f * s, 18f * s, 14.2f * s, 18f * s, 13.2f * s
                    )
                    lineTo(18f * s, 9f * s)
                    cubicTo(
                        18f * s, 5.7f * s, 15.3f * s, 3f * s, 12f * s, 3f * s
                    )
                    close()
                }
                drawPath(
                    bell,
                    if (dark) Color(0xFF22D3EE) else Color(0xFF0891B2)
                )
                drawCircle(Color(0xFFFBBF24), 1.9f * s, Offset(12f * s, 20.4f * s))
            }
            PermissionKind.BATTERY -> {
                drawRoundRect(
                    color = if (dark) Color(0xFF78350F) else Color(0xFFFDE68A),
                    topLeft = Offset(2f * s, 7.5f * s),
                    size = Size(17.5f * s, 9f * s),
                    cornerRadius = CornerRadius(2.6f * s, 2.6f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFBBF24),
                    topLeft = Offset(4f * s, 9.5f * s),
                    size = Size(9f * s, 5f * s),
                    cornerRadius = CornerRadius(1.4f * s, 1.4f * s)
                )
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(20.6f * s, 10.2f * s),
                    size = Size(2.2f * s, 3.6f * s),
                    cornerRadius = CornerRadius(1.1f * s, 1.1f * s)
                )
                val bolt = Path().apply {
                    moveTo(13.6f * s, 9.2f * s)
                    lineTo(11.1f * s, 12.6f * s)
                    lineTo(13.1f * s, 12.6f * s)
                    lineTo(11.9f * s, 15.2f * s)
                    lineTo(15.3f * s, 11.4f * s)
                    lineTo(13.2f * s, 11.4f * s)
                    close()
                }
                drawPath(bolt, Color(0xFFFFF7ED))
            }
        }
    }
}


private fun galleryPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasGalleryPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        galleryPermissionName()
    ) == PackageManager.PERMISSION_GRANTED

private fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(PowerManager::class.java)
    return powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
}

private fun openOverlaySettings(context: Context) {
    // مستقیم صفحهٔ همین برنامه باز می‌شود، نه لیست همهٔ برنامه‌ها.
    (context as? MainActivity)?.watchOverlayPermissionAndReturn()
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:" + context.packageName)
    )
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // بعضی گوشی‌ها صفحهٔ مخصوص برنامه را ندارند؛ آن‌وقت لیست کلی باز می‌شود.
        try {
            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        } catch (_: Exception) {
        }
    }
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:" + context.packageName)
    )
    context.startActivity(intent)
}
