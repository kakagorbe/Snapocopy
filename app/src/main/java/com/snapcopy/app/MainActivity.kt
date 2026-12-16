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
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.snapcopy.app.ui.theme.SnapCopyTheme

/**
 * فاز اول: اسکلت برنامه و مجوزها.
 * سه دسترسی اصلی لازم است؛ دسترسی باتری اختیاری است و جلوی ادامه را نمی‌گیرد.
 * نام برنامه بیرون از برنامه SnapCopy است و داخل برنامه فارسی: اسنپ‌کپی.
 */
class MainActivity : ComponentActivity() {

    // با هر بار برگشتن به برنامه زیاد می‌شود تا وضعیت مجوزها دوباره خوانده شود.
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SnapCopyTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        SnapCopyApp(resumeTick)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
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
private fun SnapCopyApp(resumeTick: Int) {
    val context = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    // خواندن این مقدار باعث می‌شود وضعیت مجوزها بعد از هر درخواست یا برگشت به برنامه تازه شود.
    val tick = resumeTick + localTick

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
    val grantedCount = essentialItems.count { it.granted }
    val dark = isSystemInDarkTheme()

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
            )
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            HeaderCard(grantedCount = grantedCount, totalCount = essentialItems.size)

            SectionTitle("دسترسی‌های اصلی")
            PermissionGroup(essentialItems)

            SectionTitle("اختیاری")
            PermissionGroup(listOf(optionalItem))

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "بدون دسترسی اختیاری هم برنامه کار می‌کند؛ فقط ممکن است سیستم گاهی آن را در پس‌زمینه ببندد.",
                fontSize = 12.5.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
            )

            if (essentialGranted) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Text(
                        text = "دسترسی‌های اصلی آماده است؛ فاز اول کامل شد.",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Text(
                        text = "با فعال کردن این سه دسترسی، اسنپ‌کپی آمادهٔ شکار و مرتب کردن اسکرین‌شات‌های شما می‌شود.",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .then(
                        if (essentialGranted) {
                            Modifier
                                .shadow(
                                    elevation = 8.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    spotColor = Color(0xFF0891B2)
                                )
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF0E7490), Color(0xFF06B6D4))
                                    ),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    Toast.makeText(
                                        context,
                                        "دسترسی‌های اصلی آماده است",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        } else {
                            Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ادامه",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (essentialGranted) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    }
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
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun PermissionGroup(items: List<PermissionItem>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                    )
                }
                PermissionRow(item)
            }
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem) {
    val isBattery = item.kind == PermissionKind.BATTERY
    val dark = isSystemInDarkTheme()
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
                fontWeight = FontWeight.Bold
            )
            Text(
                text = item.description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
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
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:" + context.packageName)
    )
    context.startActivity(intent)
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:" + context.packageName)
    )
    context.startActivity(intent)
}
