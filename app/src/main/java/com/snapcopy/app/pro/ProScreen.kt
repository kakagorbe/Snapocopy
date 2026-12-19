package com.snapcopy.app.pro

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.snapcopy.app.data.RecordsDb
import com.snapcopy.app.ui.theme.Estedad
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

private data class ProFeature(
    val id: String,
    val icon: String,
    val title: String,
    val subtitle: String,
    val location: String
)

// ظاهر تأییدشده: جمع‌وجور، آیکون ترکیبی خطی و ایموجی، زیرمتن برای هر قابلیت.
private val proFeatures = listOf(
    ProFeature("vault", "🔐", "خزانه امن", "قفل و رمزنگاری", "روی هر رکورد"),
    ProFeature("export", "📄", "Excel و PDF", "خروجی مرتب", "بالای لیست"),
    ProFeature("redact", "🫥", "محو اطلاعات", "حریم خصوصی", "روی عکس رکورد"),
    ProFeature("reminder", "◷", "یادآور", "سر وقت", "روی هر رکورد"),
    ProFeature("tags", "🏷️", "یادداشت و برچسب", "مرتب و سریع", "روی هر رکورد"),
    ProFeature("search", "⌕", "جستجوی پیشرفته", "همه‌چیز", "صفحه اصلی"),
    ProFeature("folders", "🗂️", "پوشه هوشمند", "خودکار", "صفحه اصلی"),
    ProFeature("stats", "📊", "آمار خرج‌ها", "گزارش روشن", "صفحه اصلی"),
    ProFeature("backup", "💾", "پشتیبان‌گیری", "امن و کامل", "تنظیمات"),
    ProFeature("autodelete", "🧹", "حذف خودکار", "گالری تمیز", "روی رکورد و تنظیمات"),
    ProFeature("share", "✦", "اشتراک تمیز", "بدون اضافه", "روی هر رکورد"),
    ProFeature("contact", "👤", "کپی مخاطب", "سریع", "روی هر رکورد"),
    ProFeature("onthisday", "🗓️", "خاطره امروز", "یادآوری", "صفحه اصلی"),
    ProFeature("lock", "🔒", "قفل برنامه", "اثر انگشت", "تنظیمات"),
    ProFeature("monthly", "📈", "گزارش ماهانه", "خلاصه کامل", "صفحه اصلی")
)

@Composable
private fun ProButton(text: String, primary: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .then(
                if (primary) Modifier.background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFF22C55E))
                    ),
                    RoundedCornerShape(99.dp)
                ) else Modifier.border(1.dp, Color(0xFF475569), RoundedCornerShape(99.dp))
            )
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text, fontFamily = Estedad, fontSize = 14.sp,
            fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProField(
    value: String,
    hint: String,
    numeric: Boolean = false,
    password: Boolean = false,
    onChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                password -> KeyboardType.NumberPassword
                numeric -> KeyboardType.Number
                else -> KeyboardType.Text
            }
        ),
        visualTransformation = if (password) PasswordVisualTransformation()
        else VisualTransformation.None,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4ADE80)),
        textStyle = TextStyle(
            fontSize = 14.sp, fontFamily = Estedad,
            fontWeight = FontWeight.Bold, color = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF0B1220), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(text = hint, fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFF94A3B8))
            }
            inner()
        }
    )
}

@Composable
private fun ProChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text, fontFamily = Estedad, fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else Color(0xFFCBD5E1),
        modifier = Modifier
            .background(
                if (selected) Color(0xFF0891B2) else Color(0x1F94A3B8),
                RoundedCornerShape(99.dp)
            )
            .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun PanelTitle(text: String) {
    Text(
        text = text, fontFamily = Estedad, fontSize = 16.sp,
        fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9)
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun RecordLine(record: RecordsDb.Record) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            text = record.kind +
                if (record.detail.isNotBlank()) " · " + record.detail else "",
            fontFamily = Estedad, fontSize = 13.sp,
            fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = record.display, fontFamily = Estedad, fontSize = 12.5.sp,
            color = Color(0xFFCBD5E1), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

private fun toast(context: Context, text: String) {
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}

private fun latinDigits(text: String): String = text.map { ch ->
    when (ch) {
        in '۰'..'۹' -> '0' + (ch - '۰')
        in '٠'..'٩' -> '0' + (ch - '٠')
        else -> ch
    }
}.joinToString("")

@Composable
private fun ProPlanTile(
    modifier: Modifier,
    name: String,
    per: String,
    price: String,
    pricePer: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "rotatingLightEdge")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotatingLightAngle"
    )
    Box(modifier = modifier.padding(top = if (badge != null) 10.dp else 0.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = 132.dp)
                .shadow(
                    if (selected) 16.dp else 6.dp, RoundedCornerShape(22.dp),
                    ambientColor = Color(0xFFF5C518), spotColor = Color(0xFFF5C518)
                )
                .background(
                    if (selected) Brush.verticalGradient(
                        listOf(Color(0xFF2A2A2E), Color(0xFF101013), Color(0xFF05070C))
                    ) else Brush.verticalGradient(
                        listOf(Color(0xFF17171B), Color(0xFF0B0B0E))
                    ),
                    RoundedCornerShape(22.dp)
                )
                .drawBehind {
                    val stroke = if (selected) 2.2.dp.toPx() else 1.4.dp.toPx()
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0x00F5C518), Color(0xFFF5C518),
                                Color(0xFFFFF3C4), Color(0x00F5C518),
                                Color(0x66B8860B), Color(0x00F5C518)
                            ),
                            center = center
                        ),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                        style = Stroke(
                            width = stroke,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(110.dp.toPx(), 520.dp.toPx()),
                                phase = -(angle / 360f) * 630.dp.toPx()
                            )
                        )
                    )
                    drawRoundRect(
                        color = if (selected) Color(0x66F5C518) else Color(0x3355534A),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                        style = Stroke(width = stroke)
                    )
                }
                .clip(RoundedCornerShape(22.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = name, fontFamily = Estedad, fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFFF7D154) else Color(0xFFEAF2FB),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = price, fontFamily = Estedad, fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFFF7D154) else Color.White,
                textAlign = TextAlign.Center, maxLines = 1
            )
            Text(
                text = pricePer, fontFamily = Estedad, fontSize = 11.5.sp,
                color = Color(0xFFCBBD93), textAlign = TextAlign.Center, maxLines = 1
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = per, fontFamily = Estedad, fontSize = 11.sp,
                color = Color(0xFFA9C2DA), textAlign = TextAlign.Center
            )
        }
        if (badge != null) {
            Text(
                text = badge, fontFamily = Estedad, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFF231A00),
                modifier = Modifier.align(Alignment.TopCenter)
                    .offset(y = (-10).dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFB8860B), Color(0xFFF6D365))
                        ),
                        RoundedCornerShape(99.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

private data class ProChipInfo(
    val label: String,
    val icon: String,
    val title: String,
    val description: String,
    val usage: String
)

/**
 * کادر قابلیت‌ها، دقیقاً نمونهٔ «پنل لیست دو ستونه» سایت بر اساس نمونهٔ ۴
 * طلایی لوکس: پنل یکپارچه با سربرگ طلایی و ردیف‌های دو ستونه با تیک ◆.
 */
@Composable
private fun ProFeatureListPanel(
    chips: List<ProChipInfo>,
    proActive: Boolean,
    onClick: (ProChipInfo) -> Unit
) {
    val names = listOf(
        "گاوصندوق", "خروجی Excel و PDF", "محو نامحدود", "یادآور",
        "آمار خرج", "گزارش ماهانه", "پوشه‌ی هوشمند", "پشتیبان‌گیری",
        "قفل برنامه", "یادداشت و برچسب", "جستجوی پیشرفته", "حذف خودکار",
        "اشتراک تمیز", "کپی مخاطب", "خاطره امروز"
    )
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xB8101014))
            .border(1.5.dp, Color(0x80F5C518), RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0x38F5C518), Color(0x0DF5C518))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "◆ قابلیت‌های پرو", fontFamily = Estedad,
                fontSize = 14.5.sp, fontWeight = FontWeight.Bold,
                color = Color(0xFFF7D154)
            )
            Text(
                text = if (proActive) "۱۵ از ۱۵ فعال" else "۰ از ۱۵ فعال",
                fontFamily = Estedad, fontSize = 12.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFFCBBD93)
            )
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(1.dp)
                .background(Color(0x59F5C518))
        )
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            chips.chunked(2).forEachIndexed { rowIndex, pair ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    pair.forEachIndexed { colIndex, chip ->
                        Row(
                            modifier = Modifier.weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onClick(chip) }
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "◆", fontFamily = Estedad,
                                fontSize = 12.sp, color = Color(0xFFF5C518)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = names.getOrElse(rowIndex * 2 + colIndex) {
                                    chip.title
                                },
                                fontFamily = Estedad, fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF5EFE0),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().height(1.dp)
                        .background(Color(0x21F5C518))
                )
            }
        }
    }
}

/**
 * کارت وضعیت اشتراک، دقیقاً نمونهٔ ۱۰ سایت «کارت فلزی مشکی»:
 * گرادیان ۱۴۰ درجهٔ #3A3A3F به #101013 (۵۵٪) به #2A2A2E، متن #F5E7C1،
 * حاشیهٔ #55534A، چیپ طلایی ۴۴×۳۲ با گرادیان #F6D365 به #B8860B و قاب
 * داخلی تیره، قرص وضعیت طلایی، نوار طلایی و دکمهٔ طلایی با متن #231A00.
 * اندازه‌ها عین سایت‌اند: پدینگ ۲۰، گوشه ۲۲، فاصله‌ها ۱۲، حداقل ارتفاع ۲۴۸.
 */
@Composable
private fun ProMetalStatusCard(
    lifetime: Boolean,
    expiresAt: Long,
    startedAt: Long,
    expired: Boolean
) {
    val now = System.currentTimeMillis()
    val daysLeft = if (lifetime || expiresAt <= 0L) 0 else
        ((expiresAt - now + 24L * 3600_000L - 1) / (24L * 3600_000L))
            .toInt().coerceAtLeast(0)
    val expiring = !lifetime && !expired && daysLeft in 1..3
    val status = when {
        expired -> "منقضی‌شده"
        expiring -> "رو به پایان"
        else -> "فعال"
    }
    val statusColor = if (expired) Color(0xFFF87171) else Color(0xFFFBBF24)
    val plan = if (lifetime) "پرو مادام‌العمر" else "پرو ماهانه"
    val daysText = when {
        lifetime -> "برای همیشه مال توئه ∞"
        expired -> "اشتراکت تموم شده"
        expiring -> "فقط " + faDigits(daysLeft.toString()) + " روز مانده!"
        else -> faDigits(daysLeft.toString()) + " روز از اشتراکت مانده"
    }
    val barFraction = when {
        lifetime -> 1f
        expired -> 0f
        else -> (daysLeft.toFloat() / ProState.MONTHLY_DAYS).coerceIn(0f, 1f)
    }
    val expiryText = if (lifetime) "نداره؛ همیشگیه ∞"
        else jalaliDateText(jalaliFromMillis(expiresAt))
    val priceText = if (lifetime) "۱۹۹٬۰۰۰ تومان، یک‌بار"
        else "۴۹٬۰۰۰ تومان / ماه"

    Column(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 248.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF3A3A3F),
                        0.55f to Color(0xFF101013),
                        1f to Color(0xFF2A2A2E)
                    )
                )
            )
            .drawBehind {
                // خط نور داخلی بالای کارت، عین inset سایت.
                drawLine(
                    color = Color(0x40FFFFFF),
                    start = Offset(22.dp.toPx(), 0.5.dp.toPx()),
                    end = Offset(size.width - 22.dp.toPx(), 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .border(1.dp, Color(0xFF55534A), RoundedCornerShape(22.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // چیپ طلایی کارت بانکی با قاب داخلی، عین سایت.
            Box(
                modifier = Modifier.width(44.dp).height(32.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFF6D365), Color(0xFFB8860B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                        .height(16.dp)
                        .border(
                            1.5.dp, Color(0x59000000),
                            RoundedCornerShape(4.dp)
                        )
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        statusColor.copy(alpha = 0.15f), RoundedCornerShape(99.dp)
                    )
                    .border(
                        1.dp, statusColor.copy(alpha = 0.55f),
                        RoundedCornerShape(99.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "●", fontFamily = Estedad, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, color = statusColor
                )
                Text(
                    text = status, fontFamily = Estedad, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, color = statusColor
                )
            }
        }
        Column {
            Text(
                text = plan, fontFamily = Estedad, fontSize = 21.sp,
                fontWeight = FontWeight.Bold, color = Color.White,
                letterSpacing = 0.2.sp, lineHeight = 29.sp
            )
        }
        Column {
            Text(
                text = daysText, fontFamily = Estedad, fontSize = 15.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFFF5E7C1)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(9.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0x29FFFFFF))
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(barFraction).height(9.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (expiring) Brush.horizontalGradient(
                                listOf(Color(0xFFD97706), Color(0xFFFBBF24))
                            ) else Brush.horizontalGradient(
                                listOf(Color(0xFFB8860B), Color(0xFFF6D365))
                            )
                        )
                )
            }
        }
        Column {
            val rows = mutableListOf<Pair<String, String>>()
            if (startedAt > 0L) {
                rows.add("تاریخ شروع" to jalaliDateText(jalaliFromMillis(startedAt)))
            }
            rows.add("تاریخ پایان" to expiryText)
            rows.add("مبلغ پرداختی" to priceText)
            rows.forEach { (label, value) ->
                Box(
                    modifier = Modifier.fillMaxWidth().height(1.dp)
                        .background(Color(0x24FFFFFF))
                )
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label, fontFamily = Estedad, fontSize = 13.5.sp,
                        color = Color(0xB8F5E7C1)
                    )
                    Text(
                        text = value, fontFamily = Estedad, fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFFF5E7C1),
                        textAlign = TextAlign.End
                    )
                }
            }
        }

    }
}

/**
 * مدیریت اشتراک، دقیقاً ترکیب نمونهٔ ۱+۳ سایت جدا:
 * کارت فلزی مشکی نمونهٔ ۱، دکمه‌های قرصی «تمدید» و «ارتقا به مادام‌العمر»
 * و ردیف پلن و قیمت نمونهٔ ۳، لیست مدیریت زیرش (یادآوری قبل از پایان،
 * تمدید خودکار، سابقهٔ پرداخت، بازیابی خرید، لغو تمدید خودکار).
 * منقضی‌شده هر دو گزینه را دارد: فعال‌سازی ماهانه و خرید مادام‌العمر.
 * مادام‌العمر فقط سابقه و بازیابی را می‌بیند.
 */
@Composable
private fun ProPillButton(
    text: String,
    gold: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(
                if (gold) Brush.horizontalGradient(
                    listOf(Color(0xFFB8860B), Color(0xFFF6D365))
                ) else Brush.horizontalGradient(
                    listOf(Color(0xFF101013), Color(0xFF101013))
                )
            )
            .border(
                1.5.dp,
                Color(0xFFF6D365),
                RoundedCornerShape(99.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text, fontFamily = Estedad, fontSize = 14.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (gold) Color(0xFF231A00) else Color(0xFFF7D154),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProToggle(on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.width(48.dp).height(28.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(
                if (on) Brush.horizontalGradient(
                    listOf(Color(0xFFB8860B), Color(0xFFF6D365))
                ) else Brush.horizontalGradient(
                    listOf(Color(0xFF475569), Color(0xFF475569))
                ),
                RoundedCornerShape(99.dp)
            )
            .border(1.dp, Color(0x66F6D365), RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier.size(22.dp)
                .background(
                    if (on) Color(0xFF231A00) else Color.White,
                    RoundedCornerShape(99.dp)
                )
        )
    }
}

@Composable
private fun ProManageRow(
    icon: String,
    title: String,
    subtitle: String,
    danger: Boolean = false,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp)
                .background(
                    if (danger) Color(0x26F87171) else Color(0x1AF6D365),
                    RoundedCornerShape(14.dp)
                )
                .border(
                    1.dp,
                    if (danger) Color(0x66F87171) else Color(0x66F6D365),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(text = icon, fontSize = 18.sp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title, fontFamily = Estedad, fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (danger) Color(0xFFFDA4AF) else Color.White
            )
            Text(
                text = subtitle, fontFamily = Estedad, fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFCBBD93), lineHeight = 20.sp
            )
        }
        trailing()
    }
}

@Composable
private fun ProManageDialog(
    icon: String,
    title: String,
    body: String,
    confirmText: String?,
    danger: Boolean = false,
    matteConfirm: Boolean = false,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit = {}
) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF3A2A05), Color(0xFF0D0D10),
                            Color(0xFF05070C)
                        )
                    )
                )
                .border(2.dp, Color(0xFFF6D365), RoundedCornerShape(28.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = icon, fontSize = 30.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title, fontFamily = Estedad, fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (danger) Color(0xFFFDA4AF) else Color(0xFFF7D154),
                textAlign = TextAlign.Center
            )
            if (body.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = body, fontFamily = Estedad, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White, textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )
            }
            content()
            if (confirmText != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            when {
                                danger -> Brush.horizontalGradient(
                                    listOf(Color(0xFF1A0505), Color(0xFF1A0505))
                                )
                                matteConfirm -> Brush.horizontalGradient(
                                    listOf(Color(0xFF101013), Color(0xFF101013))
                                )
                                else -> Brush.horizontalGradient(
                                    listOf(Color(0xFFB8860B), Color(0xFFF6D365))
                                )
                            }
                        )
                        .border(
                            1.5.dp,
                            if (danger) Color(0xFFFDA4AF) else Color(0xFFF6D365),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onConfirm() }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = confirmText, fontFamily = Estedad,
                        fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                        color = when {
                            danger -> Color(0xFFFDA4AF)
                            matteConfirm -> Color(0xFFF7D154)
                            else -> Color(0xFF231A00)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(11.dp))
            Text(
                text = "بستن", fontFamily = Estedad, fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8),
                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SubscriptionManagement(
    lifetime: Boolean,
    expired: Boolean,
    expiresAt: Long,
    startedAt: Long,
    autoRenew: Boolean,
    reminder: Boolean,
    history: List<ProState.Payment>,
    onRenew: () -> Unit,
    onUpgrade: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onToggleAutoRenew: (Boolean) -> Unit,
    onCancelAutoRenew: () -> Unit,
    onRestore: () -> String
) {
    var dialog by remember { mutableStateOf<String?>(null) }
    var restoreResult by remember { mutableStateOf("") }
    val expiryText = if (expiresAt > 0L)
        jalaliDateText(jalaliFromMillis(expiresAt)) else "—"
    val renewedExpiry = jalaliDateText(
        jalaliFromMillis(
            (if (expiresAt > System.currentTimeMillis()) expiresAt
            else System.currentTimeMillis()) +
                ProState.MONTHLY_DAYS * 24L * 3600_000L
        )
    )

    ProMetalStatusCard(
        lifetime = lifetime,
        expiresAt = expiresAt,
        startedAt = startedAt,
        expired = expired
    )
    Spacer(modifier = Modifier.height(14.dp))
    if (!lifetime) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProPillButton(
                text = if (expired) "فعال‌سازی ماهانه" else "تمدید",
                gold = false,
                modifier = Modifier.weight(1f)
            ) { dialog = "renew" }
            ProPillButton(
                text = if (expired) "خرید مادام‌العمر" else "ارتقا به مادام‌العمر",
                gold = true,
                modifier = Modifier.weight(1f)
            ) { dialog = "upgrade" }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
    // ردیف پلن و قیمت نمونهٔ ۳.
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0x0DFFFFFF), RoundedCornerShape(22.dp))
            .border(1.5.dp, Color(0xFFB8860B), RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "پلن", fontFamily = Estedad, fontSize = 12.5.sp,
                color = Color(0xFFCBBD93)
            )
            Text(
                text = if (lifetime) "مادام‌العمر ◆" else "ماهانه",
                fontFamily = Estedad, fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold, color = Color.White
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "قیمت", fontFamily = Estedad, fontSize = 12.5.sp,
                color = Color(0xFFCBBD93)
            )
            Text(
                text = if (lifetime) "۱۹۹٬۰۰۰ تومان، یک‌بار"
                    else "۴۹٬۰۰۰ تومان / ماه",
                fontFamily = Estedad, fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold, color = Color(0xFFF7D154)
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    // لیست مدیریت زیر کارت.
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0x0DFFFFFF), RoundedCornerShape(24.dp))
            .border(1.5.dp, Color(0xFFB8860B), RoundedCornerShape(24.dp))
            .padding(vertical = 6.dp)
    ) {
        if (!lifetime && !expired) {
            ProManageRow(
                icon = "⏰",
                title = "یادآوری قبل از پایان",
                subtitle = "سه روز مانده به پایان خبرت می‌کنیم",
                trailing = {
                    ProToggle(reminder) { onToggleReminder(!reminder) }
                }
            ) { onToggleReminder(!reminder) }
            Box(
                modifier = Modifier.fillMaxWidth().height(1.dp)
                    .padding(horizontal = 14.dp)
                    .background(Color(0x40F6D365))
            )
            ProManageRow(
                icon = "↻",
                title = "تمدید خودکار",
                subtitle = if (autoRenew) "سر وقت خودش تمدید می‌شه"
                    else "خاموشه؛ دستی تمدید کن",
                trailing = {
                    ProToggle(autoRenew) { onToggleAutoRenew(!autoRenew) }
                }
            ) { onToggleAutoRenew(!autoRenew) }
            Box(
                modifier = Modifier.fillMaxWidth().height(1.dp)
                    .padding(horizontal = 14.dp)
                    .background(Color(0x40F6D365))
            )
        }
        ProManageRow(
            icon = "🧾",
            title = "سابقه پرداخت",
            subtitle = "همه پرداخت‌های پرو اینجاست",
            trailing = {
                Text(
                    text = "‹", fontFamily = Estedad, fontSize = 20.sp,
                    color = Color(0xFFF7D154)
                )
            }
        ) { dialog = "history" }
        Box(
            modifier = Modifier.fillMaxWidth().height(1.dp)
                .padding(horizontal = 14.dp)
                .background(Color(0x40F6D365))
        )
        ProManageRow(
            icon = "♻️",
            title = "بازیابی خرید",
            subtitle = "گوشی عوض کردی؟ خریدت رو برگردون",
            trailing = {
                Text(
                    text = "‹", fontFamily = Estedad, fontSize = 20.sp,
                    color = Color(0xFFF7D154)
                )
            }
        ) {
            restoreResult = onRestore()
            dialog = "restore"
        }
        if (!lifetime && !expired) {
            Box(
                modifier = Modifier.fillMaxWidth().height(1.dp)
                    .padding(horizontal = 14.dp)
                    .background(Color(0x40F6D365))
            )
            ProManageRow(
                icon = "✕",
                title = "لغو تمدید خودکار",
                subtitle = if (autoRenew)
                    "اشتراک تا پایانش فعال می‌مونه"
                    else "تمدید خودکار از قبل خاموشه",
                danger = true,
                trailing = {
                    Text(
                        text = "‹", fontFamily = Estedad, fontSize = 20.sp,
                        color = Color(0xFFFCA5A5)
                    )
                }
            ) { dialog = "cancel" }
        }
    }

    when (dialog) {
        "renew" -> ProManageDialog(
            icon = "↻",
            title = if (expired) "فعال‌سازی ماهانه" else "تمدید ماهانه",
            body = if (expired)
                "۴۹٬۰۰۰ تومان؛ از امروز ۳۰ روز فعال می‌شه و تا " +
                    renewedExpiry + " ادامه داره."
            else
                "۴۹٬۰۰۰ تومان؛ ۳۰ روز به اشتراکت اضافه می‌شه و تا " +
                    renewedExpiry + " فعال می‌مونه.",
            confirmText = if (expired) "فعالش کن" else "تمدید کن",
            onConfirm = {
                dialog = null
                onRenew()
            },
            onClose = { dialog = null }
        )
        "upgrade" -> ProManageDialog(
            icon = "◆",
            title = if (expired) "خرید مادام‌العمر" else "ارتقا به مادام‌العمر",
            body = "۱۹۹٬۰۰۰ تومان، یک‌بار؛ هر ۱۵ قابلیت پرو برای همیشه " +
                "فعال می‌شن و دیگه تمدیدی در کار نیست.",
            confirmText = if (expired) "◆ خرید مادام‌العمر" else "◆ ارتقا بده",
            matteConfirm = true,
            onConfirm = {
                dialog = null
                onUpgrade()
            },
            onClose = { dialog = null }
        )
        "cancel" -> ProManageDialog(
            icon = "✕",
            title = "لغو تمدید خودکار",
            body = if (autoRenew)
                "تمدید خودکار خاموش می‌شه؛ اشتراکت تا " + expiryText +
                    " فعال می‌مونه و بعدش پرو قطع می‌شه."
            else
                "تمدید خودکار از قبل خاموشه؛ اشتراکت تا " + expiryText +
                    " فعال می‌مونه.",
            confirmText = if (autoRenew) "لغو کن" else null,
            danger = true,
            onConfirm = {
                dialog = null
                onCancelAutoRenew()
            },
            onClose = { dialog = null }
        )
        "history" -> ProManageDialog(
            icon = "🧾",
            title = "سابقه پرداخت",
            body = if (history.isEmpty()) "هنوز پرداختی ثبت نشده." else "",
            confirmText = null,
            onConfirm = { dialog = null },
            onClose = { dialog = null }
        ) {
            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    history.forEach { payment ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = payment.title,
                                    fontFamily = Estedad, fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (payment.at > 0L)
                                        jalaliDateText(jalaliFromMillis(payment.at))
                                    else "—",
                                    fontFamily = Estedad, fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFCBBD93)
                                )
                            }
                            Text(
                                text = faDigits(
                                    String.format(Locale.US, "%,d", payment.amount)
                                ).replace(",", "٬") + " تومان",
                                fontFamily = Estedad, fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFF7D154)
                            )
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().height(1.dp)
                                .background(Color(0x40F6D365))
                        )
                    }
                }
            }
        }
        "restore" -> ProManageDialog(
            icon = "♻️",
            title = "بازیابی خرید",
            body = when (restoreResult) {
                "active" -> "خریدت پیدا شد و پرو فعاله ◆"
                "expired" -> "اشتراک ماهانه‌ت پیدا شد ولی تموم شده؛ " +
                    "ماهانه دوباره بگیر یا مادام‌العمرش کن."
                else -> "خریدی روی این گوشی پیدا نشد."
            },
            confirmText = null,
            onConfirm = { dialog = null },
            onClose = { dialog = null }
        )
    }
}

/**
 * اشتراک پرو، دقیقاً نمونهٔ ۴ سایت «طلایی لوکس» با کادر قابلیت‌های
 * «پنل لیست دو ستونه»: مشکی و طلایی سرتاسری، الماس توی هالهٔ نور،
 * پنل دو ستونه با سربرگ طلایی، به شکل شیت از پایین با اسکریم و دستگیره.
 * قیمت فقط روی کاشی‌هاست، نه روی دکمهٔ فعال‌سازی.
 */
@Composable
fun ProScreen(
    records: List<RecordsDb.Record>,
    onClose: () -> Unit,
    onChanged: () -> Unit,
    onApplyFilter: (String, String) -> Unit
) {
    val context = LocalContext.current
    var pro by remember { mutableStateOf(ProState.isPro(context)) }
    var lifetime by remember { mutableStateOf(true) }
    var planLifetime by remember { mutableStateOf(ProState.isLifetime(context)) }
    var planExpiresAt by remember { mutableStateOf(ProState.expiresAt(context)) }
    var planStartedAt by remember { mutableStateOf(ProState.startedAt(context)) }
    var planExpired by remember { mutableStateOf(ProState.isExpired(context)) }
    var hasSubscription by remember {
        mutableStateOf(ProState.hasSubscription(context))
    }
    var autoRenew by remember { mutableStateOf(ProState.autoRenew(context)) }
    var expiryReminder by remember {
        mutableStateOf(ProState.reminderEnabled(context))
    }
    var paymentHistory by remember { mutableStateOf(ProState.history(context)) }
    // اشتراک‌دار (حتی منقضی‌شده) مدیریت اشتراک را می‌بیند، نه کاشی‌های خرید را.
    var showPlans by remember { mutableStateOf(!ProState.hasSubscription(context)) }
    fun refreshSubscription() {
        pro = ProState.isPro(context)
        planLifetime = ProState.isLifetime(context)
        planExpiresAt = ProState.expiresAt(context)
        planStartedAt = ProState.startedAt(context)
        planExpired = ProState.isExpired(context)
        hasSubscription = ProState.hasSubscription(context)
        autoRenew = ProState.autoRenew(context)
        expiryReminder = ProState.reminderEnabled(context)
        paymentHistory = ProState.history(context)
    }
    fun activateSelectedPlan() {
        // فعال‌سازی آزمایشی تا فاز هشتم و لایسنس واقعی؛ پلن و پایان ذخیره می‌شود.
        ProState.activate(context, lifetime)
        refreshSubscription()
        showPlans = false
        toast(context, "پرو فعال شد ◆")
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // زدن هر ردیف پنل قابلیت‌ها پاپ‌آپ توضیح وسط صفحه می‌آورد.
    val chips = listOf(
        ProChipInfo("🔒 گاوصندوق", "🔐", "گاوصندوق",
            "رکوردهای حساس قفل و از لیست و جستجو پنهان می‌شن؛ فقط با رمز خودت باز می‌شن.",
            "استفاده: روی هر رکورد، «خزانه» رو بزن"),
        ProChipInfo("خروجی Excel و PDF", "📄", "خروجی Excel و PDF",
            "رکوردها رو دسته‌بندی‌شده خروجی می‌گیری؛ PDF می‌تونه عکس‌ها رو هم داشته باشه.",
            "استفاده: بالای لیست، «Excel و PDF» رو بزن"),
        ProChipInfo("محو نامحدود", "🫥", "محو نامحدود",
            "بخش حساس عکس رو محو می‌کنی؛ رایگان روزی ۲ بار، با پرو نامحدود.",
            "استفاده: روی عکس هر رکورد، «محو عکس» رو بزن"),
        ProChipInfo("یادآور", "⏰", "یادآور",
            "برای هر رکورد تاریخ و ساعت دلخواه می‌ذاری و سر وقت خبرت می‌کنه.",
            "استفاده: روی هر رکورد، «یادآور» رو بزن"),
        ProChipInfo("آمار خرج", "📊", "آمار خرج",
            "جمع خرج ماه، میانگین و بانک پرخرج رو با نمودار نشون می‌ده.",
            "استفاده: صفحه اصلی، «آمار خرج» رو بزن"),
        ProChipInfo("گزارش ماهانه", "📈", "گزارش ماهانه",
            "خلاصه کامل ماه رو می‌سازه و می‌تونی متنی یا PDF بفرستیش.",
            "استفاده: صفحه اصلی، «گزارش ماهانه» رو بزن"),
        ProChipInfo("پوشه‌ی هوشمند", "🗂️", "پوشه هوشمند",
            "رکوردها خودکار بر اساس بانک، شخص، برنامه و برچسب دسته‌بندی می‌شن.",
            "استفاده: صفحه اصلی، «پوشه هوشمند» رو بزن"),
        ProChipInfo("پشتیبان‌گیری", "💾", "پشتیبان‌گیری",
            "از همه رکوردها و تنظیمات فایل پشتیبان می‌سازی و هر وقت خواستی برمی‌گردونی.",
            "استفاده: تنظیمات، «پشتیبان‌گیری» رو بزن"),
        ProChipInfo("قفل برنامه", "🔒", "قفل برنامه",
            "ورود به اسنپ‌کپی با رمز یا اثر انگشت و قفل گوشی انجام می‌شه.",
            "استفاده: تنظیمات، «قفل برنامه» رو بزن"),
        ProChipInfo("یادداشت و برچسب", "🏷️", "یادداشت و برچسب",
            "برای هر رکورد یادداشت و برچسب می‌ذاری تا سریع‌تر پیداش کنی.",
            "استفاده: روی هر رکورد، «برچسب» رو بزن"),
        ProChipInfo("جستجوی پیشرفته", "⌕", "جستجوی پیشرفته",
            "بر اساس متن، دسته، زمان و بازه مبلغ دقیق جستجو می‌کنی.",
            "استفاده: صفحه اصلی، «جستجوی پیشرفته» رو بزن"),
        ProChipInfo("حذف خودکار", "🧹", "حذف خودکار",
            "اسکرین‌شات اصلی سر وقت از گالری پاک می‌شه و رکوردش می‌مونه.",
            "استفاده: تنظیمات یا روی هر رکورد، «حذف از گالری» رو بزن"),
        ProChipInfo("اشتراک تمیز", "✦", "اشتراک تمیز",
            "وسط شماره‌های بلند رو می‌پوشونه تا امن‌تر بفرستیش.",
            "استفاده: روی هر رکورد، «اشتراک تمیز» رو بزن"),
        ProChipInfo("کپی مخاطب", "👤", "کپی مخاطب",
            "اسم و شماره رو با هم کپی می‌کنی یا مستقیم به مخاطب‌ها اضافه می‌کنی.",
            "استفاده: روی هر رکورد، «کپی مخاطب» رو بزن"),
        ProChipInfo("خاطره امروز", "🗓️", "خاطره امروز",
            "رکوردهای همین روز در سال‌های قبل رو نشونت می‌ده.",
            "استفاده: صفحه اصلی، «خاطره امروز» رو بزن")
    )
    var info by remember { mutableStateOf<ProChipInfo?>(null) }

    Box(
        modifier = Modifier.fillMaxSize()
            .background(Color(0x6B061426))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClose() }
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically(tween(320)) { it } + fadeIn(tween(320)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(max = 760.dp)
                        .shadow(
                            24.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            ambientColor = Color(0xFF061426), spotColor = Color(0xFF061426)
                        )
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0xFF241A02),
                                    0.42f to Color(0xFF0D0D10),
                                    1f to Color(0xFF05070C)
                                )
                            )
                        )
                        .border(
                            1.5.dp, Color(0x8CF5C518),
                            RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp)
                        .padding(top = 12.dp, bottom = 18.dp)
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(18.dp)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onClose() },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier.width(46.dp).height(5.dp)
                                .background(Color(0x47FFFFFF), RoundedCornerShape(4.dp))
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                      Box(
                        modifier = Modifier.size(104.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0f to Color(0x52F5C518),
                                        0.68f to Color(0x0DF5C518),
                                        0.72f to Color(0x00F5C518),
                                        1f to Color(0x00F5C518)
                                    )
                                )
                            )
                            .border(
                                1.dp, Color(0x66F5C518),
                                RoundedCornerShape(99.dp)
                            ),
                        contentAlignment = Alignment.Center
                      ) {
                        Canvas(modifier = Modifier.size(62.dp)) {
                            val w = size.width
                            val h = size.height
                            val diamond = Path().apply {
                                moveTo(w * 0.50f, h * 0.04f)
                                lineTo(w * 0.92f, h * 0.38f)
                                lineTo(w * 0.50f, h * 0.96f)
                                lineTo(w * 0.08f, h * 0.38f)
                                close()
                            }
                            drawPath(diamond, Color(0xFFF5C518))
                            drawPath(
                                diamond, Color(0xFF8A6100),
                                style = Stroke(width = 3f)
                            )
                            val facets = Path().apply {
                                moveTo(w * 0.08f, h * 0.38f)
                                lineTo(w * 0.92f, h * 0.38f)
                                moveTo(w * 0.50f, h * 0.04f)
                                lineTo(w * 0.34f, h * 0.38f)
                                lineTo(w * 0.50f, h * 0.96f)
                                lineTo(w * 0.66f, h * 0.38f)
                                lineTo(w * 0.50f, h * 0.04f)
                            }
                            drawPath(
                                facets, Color(0xFF8A6100),
                                style = Stroke(width = 2.5f)
                            )
                        }
                      }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "اسکرین‌شات‌هات لایق پروئن", fontFamily = Estedad,
                        fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        color = Color(0xFFF7D154), textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "۱۵ قابلیت حرفه‌ای؛ همه آفلاین، همه روی گوشی خودت",
                        fontFamily = Estedad, fontSize = 12.5.sp,
                        color = Color(0xFFCBBD93), textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    ProFeatureListPanel(chips, pro) { info = it }
                    Spacer(modifier = Modifier.height(16.dp))
                    if (hasSubscription && !showPlans) {
                        SubscriptionManagement(
                            lifetime = planLifetime,
                            expired = planExpired,
                            expiresAt = planExpiresAt,
                            startedAt = planStartedAt,
                            autoRenew = autoRenew,
                            reminder = expiryReminder,
                            history = paymentHistory,
                            onRenew = {
                                ProState.renewMonthly(context)
                                refreshSubscription()
                                toast(context, "اشتراک ماهانه تمدید شد ◆")
                            },
                            onUpgrade = {
                                ProState.upgradeLifetime(context)
                                refreshSubscription()
                                toast(context, "مادام‌العمر شد ◆")
                            },
                            onToggleReminder = { value ->
                                ProState.setReminderEnabled(context, value)
                                refreshSubscription()
                                toast(
                                    context,
                                    if (value) "یادآوری قبل از پایان روشن شد"
                                    else "یادآوری قبل از پایان خاموش شد"
                                )
                            },
                            onToggleAutoRenew = { value ->
                                ProState.setAutoRenew(context, value)
                                refreshSubscription()
                                toast(
                                    context,
                                    if (value) "تمدید خودکار روشن شد"
                                    else "تمدید خودکار خاموش شد"
                                )
                            },
                            onCancelAutoRenew = {
                                ProState.cancelAutoRenew(context)
                                refreshSubscription()
                                toast(context, "تمدید خودکار لغو شد")
                            },
                            onRestore = {
                                val result = ProState.restorePurchase(context)
                                refreshSubscription()
                                result
                            }
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            ProPlanTile(
                                modifier = Modifier.weight(1f),
                                name = "ماهانه",
                                per = "انعطاف‌پذیر، لغو هر وقت",
                                price = "۴۹٬۰۰۰",
                                pricePer = "تومان / ماه",
                                badge = null,
                                selected = !lifetime
                            ) { lifetime = false }
                            ProPlanTile(
                                modifier = Modifier.weight(1f),
                                name = "مادام‌العمر ◆",
                                per = "برای همیشه",
                                price = "۱۹۹٬۰۰۰",
                                pricePer = "تومان، یک بار",
                                badge = "به‌صرفه‌ترین",
                                selected = lifetime
                            ) { lifetime = true }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .shadow(
                                    12.dp, RoundedCornerShape(99.dp),
                                    ambientColor = Color(0xFFF5C518),
                                    spotColor = Color(0xFFF5C518)
                                )
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF1B1B1F), Color(0xFF0A0A0B),
                                            Color(0xFF050506)
                                        )
                                    ),
                                    RoundedCornerShape(99.dp)
                                )
                                .border(1.5.dp, Color(0xFFB8860B), RoundedCornerShape(99.dp))
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { activateSelectedPlan() }
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (lifetime) "◆ مادام‌العمر رو فعال کن"
                                    else "◆ فعال‌سازی ماهانه",
                                fontFamily = Estedad, fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold, color = Color(0xFFF7D154)
                            )
                        }
                    }
                    if (!hasSubscription || showPlans) {
                        Spacer(modifier = Modifier.height(9.dp))
                        Text(
                            text = "بعداً هم از تنظیمات می‌تونی پرو بشی",
                            fontFamily = Estedad, fontSize = 11.5.sp,
                            color = Color(0xFF7E97B2), textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        info?.let { chip ->
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(Color(0x8C061426))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { info = null }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 390.dp)
                        .shadow(
                            24.dp, RoundedCornerShape(32.dp),
                            ambientColor = Color.Black, spotColor = Color.Black
                        )
                        .clip(RoundedCornerShape(32.dp))
                        .background(
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to Color(0xFF3A2A05),
                                    0.58f to Color(0xFF0D0D10),
                                    1f to Color(0xFF05070C)
                                )
                            )
                        )
                        .border(2.dp, Color(0xFFF6D365), RoundedCornerShape(32.dp))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(66.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0x1AF6D365)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(66.dp)) {
                            drawCircle(
                                color = Color(0xFFF6D365),
                                radius = size.minDimension / 2f - 2.dp.toPx(),
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                                    )
                                )
                            )
                        }
                        Text(text = chip.icon, fontSize = 32.sp)
                    }
                    Spacer(modifier = Modifier.height(13.dp))
                    Text(
                        text = chip.title, fontFamily = Estedad, fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold, color = Color(0xFFF7D154),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(13.dp))
                    Text(
                        text = chip.description, fontFamily = Estedad, fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White, textAlign = TextAlign.Center,
                        lineHeight = 25.sp
                    )
                    Spacer(modifier = Modifier.height(13.dp))
                    Text(
                        text = chip.usage, fontFamily = Estedad, fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCBBD93), textAlign = TextAlign.Center,
                        lineHeight = 23.sp
                    )
                    if (!pro) {
                        Spacer(modifier = Modifier.height(13.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0xFF101013))
                                .border(1.5.dp, Color(0xFFF6D365), RoundedCornerShape(99.dp))
                                .clickable {
                                    activateSelectedPlan()
                                    info = null
                                }
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "◆ فعال‌سازی پرو", fontFamily = Estedad,
                                fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFF7D154)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(13.dp))
                    Text(
                        text = "بستن", fontFamily = Estedad, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.clip(RoundedCornerShape(99.dp))
                            .clickable { info = null }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}


/**
 * پنل هر قابلیت برای جای درست خودش در برنامه؛ صفحهٔ پرو فقط معرفی و فعال‌سازی است.
 * رکوردهای خزانه فقط داخل پنل خزانه دیده می‌شوند و بقیهٔ پنل‌ها آن‌ها را نمی‌گیرند.
 */
@Composable
fun ProFeaturePanel(
    featureId: String,
    records: List<RecordsDb.Record>,
    pro: Boolean,
    focusValue: String? = null,
    initialImageUri: String? = null,
    onChanged: () -> Unit,
    onApplyFilter: (String, String) -> Unit,
    onClose: () -> Unit = {}
) {
    val visible = records.filter { !it.vault }
    if (!pro && featureId != "redact") {
        PanelTitle("این قابلیت پروئه ◆")
        Text(
            text = "برای استفاده، پرو رو فعال کن. قابلیت‌های اصلی اسنپ‌کپی رایگان می‌مونن.",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
        )
        return
    }
    when (featureId) {
        "vault" -> VaultPanel(records, onChanged, focusValue)
        "export" -> ExportPanel(visible)
        "redact" -> RedactPanel(pro, initialImageUri)
        "reminder" -> ReminderPanel(visible, onChanged, focusValue)
        "tags" -> TagsPanel(visible, onChanged, focusValue)
        "search" -> AdvancedSearchPanel(visible, onApplyFilter)
        "folders" -> FoldersPanel(records, onApplyFilter)
        "stats" -> StatsPanel(records, monthly = false)
        "backup" -> BackupPanel(records, onChanged)
        // از روی رکورد: حذف انتخابی همان اسکرین‌شات؛ از تنظیمات: کشوی کلی.
        "autodelete" -> if (focusValue != null) {
            RecordAutoDeletePanel(visible, onChanged, focusValue)
        } else {
            AutoDeleteDrawer(onClose)
        }
        "share" -> SharePanel(visible, focusValue)
        "contact" -> ContactPanel(visible, focusValue)
        "onthisday" -> OnThisDayPanel(records)
        "lock" -> LockPanel()
        "monthly" -> StatsPanel(records, monthly = true)
    }
}

@Composable
private fun VaultPanel(records: List<RecordsDb.Record>, onChanged: () -> Unit, focusValue: String? = null) {
    val context = LocalContext.current
    val prefs = remember { ProState.prefs(context) }
    var pin by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    val hasPin = prefs.getString("vault_pin_hash", null) != null
    PanelTitle("🔐 خزانه امن")
    if (!unlocked) {
        Text(
            text = if (hasPin) "رمز خزانه رو بزن" else "یه رمز برای خزانه انتخاب کن",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
        )
        Spacer(modifier = Modifier.height(10.dp))
        ProField(pin, "رمز عددی", numeric = true, password = true) { pin = it.filter { ch -> ch.isDigit() }.take(8) }
        Spacer(modifier = Modifier.height(12.dp))
        ProButton(if (hasPin) "باز کردن خزانه" else "ساختن خزانه") {
            if (pin.length < 4) {
                toast(context, "رمز حداقل ۴ رقم باشه")
            } else if (!hasPin) {
                prefs.edit().putString("vault_pin_hash", VaultCrypto.hashPin(pin)).apply()
                unlocked = true
                toast(context, "خزانه ساخته شد")
            } else if (prefs.getString("vault_pin_hash", "") == VaultCrypto.hashPin(pin)) {
                unlocked = true
            } else {
                toast(context, "رمز اشتباهه")
            }
            pin = ""
        }
        return
    }
    val vaultRecords = records.filter { it.vault }
    Text(
        text = "رکوردهای خزانه رمزنگاری شدن و تو لیست اصلی دیده نمی‌شن.",
        fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8)
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (vaultRecords.isEmpty()) {
        Text(text = "خزانه خالیه", fontFamily = Estedad, color = Color(0xFFCBD5E1))
    }
    vaultRecords.take(10).forEach { record ->
      key(record.value) {
        val plain = remember(record.value) { ProEngine.decrypted(record) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) { RecordLine(plain) }
            ProButton("بیرون بیار", primary = false) {
                if (ProEngine.removeFromVault(context, record)) {
                    toast(context, "از خزانه بیرون اومد")
                    onChanged()
                }
            }
        }
      }
    }
    Spacer(modifier = Modifier.height(14.dp))
    PanelTitle("بردن به خزانه")
    records.filter { !it.vault && (focusValue == null || it.value == focusValue) }.take(8).forEach { record ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) { RecordLine(record) }
            ProButton("خزانه") {
                if (ProEngine.moveToVault(context, record)) {
                    toast(context, "رفت تو خزانه 🔐")
                    onChanged()
                } else {
                    toast(context, "نشد، دوباره تلاش کن")
                }
            }
        }
    }
}

@Composable
private fun ExportCategoryButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(
                when {
                    selected -> Color(0xFF052E16)
                    enabled -> Color(0xFF12263F)
                    else -> Color(0xFF0F172A)
                },
                RoundedCornerShape(99.dp)
            )
            .border(
                1.5.dp,
                when {
                    selected -> Color(0xFF22C55E)
                    enabled -> Color(0xFF155E75)
                    else -> Color(0xFF1E293B)
                },
                RoundedCornerShape(99.dp)
            )
            .clip(RoundedCornerShape(99.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            fontFamily = Estedad, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            color = when {
                selected -> Color.White
                enabled -> Color(0xFFCBD5E1)
                else -> Color(0xFF64748B)
            },
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ExportFormatButton(
    label: String,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(color, RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label, fontFamily = Estedad, fontSize = 15.sp,
            fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ExportPanel(records: List<RecordsDb.Record>) {
    val context = LocalContext.current
    val categories = listOf(
        "رسید بانکی", "شماره کارت", "چت‌ها",
        "کد رهگیری", "شماره موبایل", "متفرقه"
    )
    // «همه» پیش‌فرض انتخاب است؛ تا وقتی روشن است، دسته‌های جدا خاموش و
    // غیرقابل‌زدن‌اند، چون دیگر معنایی ندارد چیزی جدا انتخاب شود.
    var allSelected by remember { mutableStateOf(true) }
    var selectedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    // عکس فقط داخل PDF می‌آید؛ Excel عکس پشتیبانی نمی‌کند.
    var includePhotosInPdf by remember { mutableStateOf(true) }
    val selectedRecords = if (allSelected) {
        records
    } else {
        records.filter { it.category in selectedCategories }
    }

    fun noSelectionMessage(): Boolean {
        if (!allSelected && selectedCategories.isEmpty()) {
            toast(context, "اول یه دسته انتخاب کن")
            return true
        }
        if (selectedRecords.isEmpty()) {
            toast(context, "تو دسته انتخاب‌شده رکوردی نیست")
            return true
        }
        return false
    }

    PanelTitle("📄 خروجی")
    Text(
        text = "دسته و فرمت رو انتخاب کن؛ فایل تو دانلودها ذخیره می‌شه.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(14.dp))

    (listOf("همه") + categories).chunked(2).forEach { rowCategories ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            rowCategories.forEach { category ->
                val isAll = category == "همه"
                ExportCategoryButton(
                    label = category,
                    selected = if (isAll) allSelected else category in selectedCategories,
                    enabled = isAll || !allSelected,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isAll) {
                        allSelected = !allSelected
                        if (allSelected) selectedCategories = emptySet()
                    } else {
                        val next = if (category in selectedCategories) {
                            selectedCategories - category
                        } else {
                            selectedCategories + category
                        }
                        if (next.size == categories.size) {
                            // هر شش دسته جدا انتخاب شده‌اند؛ همان «همه» است.
                            allSelected = true
                            selectedCategories = emptySet()
                        } else {
                            selectedCategories = next
                        }
                    }
                }
            }
            if (rowCategories.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(9.dp))
    }

    Text(
        text = ProEngine.faDigits(selectedRecords.size.toString()) +
            " رکورد برای خروجی انتخاب شده",
        fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8)
    )
    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF12263F), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF155E75), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { includePhotosInPdf = !includePhotosInPdf }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "عکس‌ها هم تو PDF باشن",
                fontFamily = Estedad, fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold, color = Color.White
            )
            Text(
                text = "Excel عکس پشتیبانی نمی‌کنه",
                fontFamily = Estedad, fontSize = 11.5.sp, color = Color(0xFF94A3B8)
            )
        }
        Text(
            text = if (includePhotosInPdf) "روشن" else "خاموش",
            fontFamily = Estedad, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            color = if (includePhotosInPdf) Color(0xFF4ADE80) else Color(0xFF94A3B8)
        )
    }
    Spacer(modifier = Modifier.height(14.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExportFormatButton("Excel", Color(0xFF16A34A), Modifier.weight(1f)) {
            if (noSelectionMessage()) return@ExportFormatButton
            val uri = ProEngine.exportExcel(context, selectedRecords)
            if (uri != null) {
                toast(context, "Excel ذخیره شد")
                ProEngine.shareFile(
                    context, uri,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )
            } else toast(context, "خروجی Excel نشد")
        }
        ExportFormatButton("PDF", Color(0xFFDC2626), Modifier.weight(1f)) {
            if (noSelectionMessage()) return@ExportFormatButton
            val uri = ProEngine.exportPdf(
                context, selectedRecords,
                includePhotos = includePhotosInPdf
            )
            if (uri != null) {
                toast(context, "PDF ذخیره شد")
                ProEngine.shareFile(context, uri, "application/pdf")
            } else toast(context, "خروجی PDF نشد")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RedactPanel(pro: Boolean, initialImageUri: String? = null) {
    val context = LocalContext.current
    // وضعیت با عکس رکورد کلید می‌خورد تا اگر پنل برای رکورد دیگری باز شد،
    // عکس و انتخاب‌های رکورد قبلی روی آن نماند.
    var bitmap by remember(initialImageUri) { mutableStateOf<Bitmap?>(null) }
    var boxes by remember(initialImageUri) { mutableStateOf<List<RectF>>(emptyList()) }
    var current by remember(initialImageUri) { mutableStateOf<RectF?>(null) }
    var loading by remember(initialImageUri) {
        mutableStateOf(!initialImageUri.isNullOrBlank())
    }
    var loadError by remember(initialImageUri) { mutableStateOf<String?>(null) }
    var fromRecord by remember(initialImageUri) {
        mutableStateOf(!initialImageUri.isNullOrBlank())
    }
    val saveRequester = remember { BringIntoViewRequester() }

    fun loadUri(uri: Uri, recordPhoto: Boolean) {
        loading = true
        loadError = null
        try {
            // اول اندازه خوانده و نمونه‌برداری می‌شود تا عکس بزرگ گوشی را خفه نکند.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth > 0 && bounds.outHeight > 0 &&
                (bounds.outWidth / (sample * 2) >= 1600 ||
                    bounds.outHeight / (sample * 2) >= 1600)
            ) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val loaded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            if (loaded != null) {
                val scale = maxOf(loaded.width, loaded.height).toFloat() / 1600f
                bitmap = if (scale > 1f) {
                    Bitmap.createScaledBitmap(
                        loaded,
                        maxOf(1, (loaded.width / scale).toInt()),
                        maxOf(1, (loaded.height / scale).toInt()),
                        true
                    )
                } else loaded
                boxes = emptyList()
                current = null
                fromRecord = recordPhoto
            } else {
                bitmap = null
                loadError = if (recordPhoto) {
                    "عکس این رکورد خوانده نشد؛ خودت انتخابش کن"
                } else {
                    "عکس خوانده نشد"
                }
            }
        } catch (e: Exception) {
            bitmap = null
            loadError = if (recordPhoto) {
                "عکس این رکورد خوانده نشد؛ خودت انتخابش کن"
            } else {
                "عکس خوانده نشد"
            }
        } finally {
            loading = false
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) loadUri(uri, recordPhoto = false)
    }

    // وقتی از روی رکورد باز می‌شود، اسکرین‌شات همان رکورد خودکار عکس پنل است
    // و کاربر لازم نیست دوباره از گالری انتخابش کند.
    LaunchedEffect(initialImageUri) {
        if (!initialImageUri.isNullOrBlank()) {
            loadUri(Uri.parse(initialImageUri), recordPhoto = true)
        } else {
            loading = false
        }
    }

    // بعد از اولین انتخاب، دکمهٔ ذخیره خودش جلوی چشم می‌آید؛ زیر عکس بلند
    // از صفحه بیرون نمی‌ماند.
    LaunchedEffect(boxes.size) {
        if (boxes.size == 1) {
            try {
                saveRequester.bringIntoView()
            } catch (e: Exception) {
                // اگر پنل هنوز آماده نباشد، دکمه زیر عکس در دسترس است.
            }
        }
    }

    fun saveRedacted() {
        val bmp = bitmap ?: return
        if (boxes.isEmpty()) {
            toast(context, "اول روی بخش حساس بکش")
            return
        }
        val prefs = ProState.prefs(context)
        val calendar = Calendar.getInstance()
        val today = calendar.get(Calendar.YEAR) * 1000 +
            calendar.get(Calendar.DAY_OF_YEAR)
        val usedDay = prefs.getInt("redact_day", -1)
        // مقدار قدیمی فقط روز سال بود؛ همان روزِ امسال حساب می‌شود.
        val used = if (usedDay == today ||
            usedDay == calendar.get(Calendar.DAY_OF_YEAR)
        ) prefs.getInt("redact_count", 0) else 0
        if (!pro && used >= 2) {
            toast(context, "سهم رایگان امروز تموم شد؛ پرو نامحدوده ◆")
            return
        }
        val cleaned = ProEngine.redactBitmap(bmp, boxes)
        val uri = ProEngine.saveBitmap(context, cleaned)
        if (uri != null) {
            prefs.edit().putInt("redact_day", today)
                .putInt("redact_count", used + 1).apply()
            toast(context, "عکس تمیز ذخیره شد")
            ProEngine.shareFile(context, uri, "image/jpeg")
        } else toast(context, "ذخیره نشد")
    }

    PanelTitle("🫥 محو اطلاعات")
    Text(
        text = when {
            loading -> "عکس همین رکورد داره میاد..."
            bitmap != null && fromRecord ->
                "عکس همین رکورد انتخاب شده؛ روی بخش حساس بکش تا محو بشه."
            pro -> "عکس رو انتخاب کن و روی بخش حساس بکش تا محو بشه."
            else -> "رایگان روزی ۲ بار؛ پرو نامحدود. عکس رو انتخاب کن و روی بخش حساس بکش."
        },
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    loadError?.let { message ->
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFFCA5A5)
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    if (bitmap == null) {
        if (!loading) {
            ProButton("انتخاب عکس") { picker.launch("image/*") }
        }
    } else {
        ProButton("تغییر عکس", primary = false) { picker.launch("image/*") }
    }

    val bmp = bitmap
    if (bmp != null) {
        if (boxes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${faDigits(boxes.size.toString())} بخش انتخاب شد",
                fontFamily = Estedad, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.bringIntoViewRequester(saveRequester),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProButton("محو و ذخیره") { saveRedacted() }
                ProButton("پاک کردن انتخاب", primary = false) { boxes = emptyList() }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        // عکس با نسبت واقعی خودش وسط پنل می‌نشیند؛ قاب ثابت قبلی اسکرین‌شات
        // بلند را می‌کشید و له می‌کرد. کادر انتخاب هم دقیقاً روی خود عکس است.
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val imageRatio = bmp.width.toFloat() / bmp.height.toFloat()
            val displayWidth = minOf(maxWidth, 520.dp * imageRatio)
            val displayHeight = displayWidth / imageRatio
            Box(
                modifier = Modifier.size(displayWidth, displayHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(18.dp))
                    .pointerInput(bmp, boxes) {
                        // لمس روی عکس کامل مصرف می‌شود تا اسکرول پنل،
                        // کشیدن برای انتخاب بخش حساس را ندزدد.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startX = (down.position.x / size.width).coerceIn(0f, 1f)
                            val startY = (down.position.y / size.height).coerceIn(0f, 1f)
                            current = RectF(startX, startY, startX, startY)
                            var finished = false
                            while (!finished) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull {
                                    it.id == down.id
                                } ?: break
                                change.consume()
                                val x = (change.position.x / size.width).coerceIn(0f, 1f)
                                val y = (change.position.y / size.height).coerceIn(0f, 1f)
                                current = RectF(startX, startY, x, y)
                                if (!change.pressed) finished = true
                            }
                            current?.let { box ->
                                val normalized = RectF(
                                    minOf(box.left, box.right),
                                    minOf(box.top, box.bottom),
                                    maxOf(box.left, box.right),
                                    maxOf(box.top, box.bottom)
                                )
                                if (normalized.width() > 0.01f &&
                                    normalized.height() > 0.005f
                                ) {
                                    boxes = boxes + normalized
                                }
                            }
                            current = null
                        }
                    }
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val all = boxes + listOfNotNull(current)
                    all.forEach { box ->
                        drawRect(
                            color = Color(0x6622D3EE),
                            topLeft = Offset(
                                minOf(box.left, box.right) * size.width,
                                minOf(box.top, box.bottom) * size.height
                            ),
                            size = Size(
                                kotlin.math.abs(box.right - box.left) * size.width,
                                kotlin.math.abs(box.bottom - box.top) * size.height
                            )
                        )
                        drawRect(
                            color = Color(0xFF22D3EE),
                            topLeft = Offset(
                                minOf(box.left, box.right) * size.width,
                                minOf(box.top, box.bottom) * size.height
                            ),
                            size = Size(
                                kotlin.math.abs(box.right - box.left) * size.width,
                                kotlin.math.abs(box.bottom - box.top) * size.height
                            ),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

private fun faDigits(text: String): String {
    val digits = "۰۱۲۳۴۵۶۷۸۹"
    return text.map { ch -> if (ch in '0'..'9') digits[ch - '0'] else ch }
        .joinToString("")
}

// ---------- تاریخ شمسی (جلالی) ایران، بدون وابستگی تازه ----------
// الگوریتم تبدیل میلادی <-> شمسی؛ با تاریخ‌های معلوم آزمایش شد:
// 2024-03-20 = ۱ فروردین ۱۴۰۳، 2025-03-20 = ۳۰ اسفند ۱۴۰۳ (کبیسه)،
// 2025-03-21 = ۱ فروردین ۱۴۰۴، 2026-12-19 = ۲۸ آذر ۱۴۰۵ و
// رفت‌وبرگشت روزانهٔ ۲۰۱۵ تا ۲۰۳۵ بدون خطا.
// روز شمسی ایران با ساعت تهران حساب می‌شود، نه منطقهٔ زمانی گوشی؛
// وگرنه نزدیک نیمه‌شب یا با ساعت گوشیِ عقب، تاریخ یک روز عقب می‌افتد.
// تقویم میلادی صریح است تا زبان/تقویم پیش‌فرض گوشی (مثلاً فارسی)
// سال و ماه میلادی را جابه‌جا نکند.
private fun tehranCalendar(): Calendar =
    GregorianCalendar(TimeZone.getTimeZone("Asia/Tehran"))

private data class JalaliDate(val year: Int, val month: Int, val day: Int)

private val jalaliMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)

private data class JalCal(val leap: Int, val gregorianYear: Int, val marchDay: Int)

private fun jalCal(jalaliYear: Int): JalCal {
    val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )
    val gregorianYear = jalaliYear + 621
    var leapJalali = -14
    var previousBreak = breaks[0]
    var jump = 0
    for (i in 1 until breaks.size) {
        val currentBreak = breaks[i]
        jump = currentBreak - previousBreak
        if (jalaliYear < currentBreak) break
        leapJalali += (jump / 33) * 8 + ((jump % 33) / 4)
        previousBreak = currentBreak
    }
    var n = jalaliYear - previousBreak
    leapJalali += (n / 33) * 8 + (((n % 33) + 3) / 4)
    if (jump % 33 == 4 && jump - n == 4) leapJalali += 1
    val leapGregorian = gregorianYear / 4 -
        (((gregorianYear / 100) + 1) * 3) / 4 - 150
    val marchDay = 20 + leapJalali - leapGregorian
    if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
    var leap = (((n + 1) % 33) - 1) % 4
    if (leap == -1) leap = 4
    return JalCal(leap, gregorianYear, marchDay)
}

private fun gregorianDayNumber(year: Int, month: Int, day: Int): Int {
    var result = ((year + (month - 8) / 6 + 100100) * 1461) / 4 +
        (153 * ((month + 9) % 12) + 2) / 5 + day - 34840408
    result = result - (((year + 100100 + (month - 8) / 6) / 100) * 3) / 4 + 752
    return result
}

private fun dayNumberToGregorian(dayNumber: Int): Triple<Int, Int, Int> {
    var j = 4 * dayNumber + 139361631
    j += (((4 * dayNumber + 183187720) / 146097) * 3) / 4 * 4 - 3908
    val i = ((j % 1461) / 4) * 5 + 308
    val day = ((i % 153) / 5) + 1
    val month = ((i / 153) % 12) + 1
    val year = j / 1461 - 100100 + (8 - month) / 6
    return Triple(year, month, day)
}

private fun jalaliDayNumber(date: JalaliDate): Int {
    val cal = jalCal(date.year)
    return gregorianDayNumber(cal.gregorianYear, 3, cal.marchDay) +
        (date.month - 1) * 31 - (date.month / 7) * (date.month - 7) + date.day - 1
}

private fun dayNumberToJalali(dayNumber: Int): JalaliDate {
    val gregorianYear = dayNumberToGregorian(dayNumber).first
    var jalaliYear = gregorianYear - 621
    val cal = jalCal(jalaliYear)
    var k = dayNumber - gregorianDayNumber(gregorianYear, 3, cal.marchDay)
    if (k >= 0) {
        if (k <= 185) return JalaliDate(jalaliYear, 1 + k / 31, (k % 31) + 1)
        k -= 186
    } else {
        jalaliYear -= 1
        k += 179
        if (cal.leap == 1) k += 1
    }
    return JalaliDate(jalaliYear, 7 + k / 30, (k % 30) + 1)
}

private fun jalaliFromMillis(millis: Long): JalaliDate {
    val cal = tehranCalendar().apply { timeInMillis = millis }
    return dayNumberToJalali(
        gregorianDayNumber(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    )
}

private fun millisFromJalali(date: JalaliDate, hour: Int, minute: Int): Long {
    val (year, month, day) = dayNumberToGregorian(jalaliDayNumber(date))
    return tehranCalendar().apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }.timeInMillis
}

private fun jalaliMonthLength(year: Int, month: Int): Int = when {
    month <= 6 -> 31
    month <= 11 -> 30
    jalCal(year).leap == 0 -> 30
    else -> 29
}

private fun jalaliDateText(date: JalaliDate): String =
    faDigits("${date.day} ${jalaliMonthNames[date.month - 1]} ${date.year}")

// متن خوانای وقت یادآور: امروز/فردا ساعت …، وگرنه تاریخ شمسی و ساعت کامل.
private fun reminderWhenText(atMillis: Long): String {
    val cal = tehranCalendar().apply { timeInMillis = atMillis }
    val time = "%02d:%02d".format(
        cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
    )
    val startOfDay = { c: Calendar ->
        tehranCalendar().apply {
            timeInMillis = c.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    // گرد کردن برای روزهایی که ساعت رسمی جابه‌جا می‌شود.
    val dayDiff = Math.round(
        (startOfDay(cal) - startOfDay(tehranCalendar())) /
            (24 * 3600_000.0)
    )
    return faDigits(
        when (dayDiff) {
            0L -> "امروز ساعت $time"
            1L -> "فردا ساعت $time"
            else -> jalaliDateText(jalaliFromMillis(atMillis)) + " ساعت $time"
        }
    )
}


// انتخابگر تاریخ شمسی ایران و ساعت دلخواه؛ یادآور و حذف خودکار هر دو از
// همین استفاده می‌کنند تا تقویم و ساعت در همه‌جا یکدست باشد.
// وقت انتخاب‌شده با onChosenChange برمی‌گردد؛ ساعت نامعتبر یعنی null.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JalaliDateTimePicker(
    initialMillis: Long,
    summaryPrefix: String,
    onChosenChange: (Long?) -> Unit
) {
    val initialDate = remember(initialMillis) { jalaliFromMillis(initialMillis) }
    val today = remember(initialMillis) {
        jalaliFromMillis(System.currentTimeMillis())
    }
    val todayNumber = remember(initialMillis) { jalaliDayNumber(today) }
    var viewYear by remember(initialMillis) { mutableStateOf(initialDate.year) }
    var viewMonth by remember(initialMillis) { mutableStateOf(initialDate.month) }
    var selected by remember(initialMillis) { mutableStateOf(initialDate) }
    var hourText by remember(initialMillis) {
        mutableStateOf(
            faDigits(
                "%02d".format(
                    tehranCalendar().apply { timeInMillis = initialMillis }
                        .get(Calendar.HOUR_OF_DAY)
                )
            )
        )
    }
    var minuteText by remember(initialMillis) {
        mutableStateOf(
            faDigits(
                "%02d".format(
                    tehranCalendar().apply { timeInMillis = initialMillis }
                        .get(Calendar.MINUTE)
                )
            )
        )
    }
    // وقتی کیبورد باز می‌شود، ردیف ساعت و دقیقه خودش بالای کیبورد
    // اسکرول می‌شود تا زیر کیبورد نماند؛ برای یادآور و حذف خودکار هر دو.
    val timeBringIntoView = remember { BringIntoViewRequester() }
    var timeFocused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(timeFocused, imeBottom) {
        if (timeFocused && imeBottom > 0) {
            timeBringIntoView.bringIntoView()
        }
    }
    val hour = latinDigits(hourText).toIntOrNull()
    val minute = latinDigits(minuteText).toIntOrNull()
    val monthLength = jalaliMonthLength(viewYear, viewMonth)
    // ستون اول تقویم ایران شنبه است؛ شنبه در Calendar هفتمین روز است.
    val firstWeekdayOffset = remember(viewYear, viewMonth) {
        val (year, month, day) =
            dayNumberToGregorian(jalaliDayNumber(JalaliDate(viewYear, viewMonth, 1)))
        val cal = tehranCalendar().apply {
            clear()
            set(year, month - 1, day)
        }
        cal.get(Calendar.DAY_OF_WEEK) % 7
    }
    val cells: List<Int?> =
        List(firstWeekdayOffset) { null } + (1..monthLength).toList()

    LaunchedEffect(selected, hour, minute) {
        onChosenChange(
            if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                millisFromJalali(selected, hour, minute)
            } else {
                null
            }
        )
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProChip("ماه قبل", false) {
                if (viewMonth == 1) {
                    viewMonth = 12
                    viewYear -= 1
                } else viewMonth -= 1
            }
            Text(
                text = jalaliMonthNames[viewMonth - 1] + " " +
                    faDigits(viewYear.toString()),
                fontFamily = Estedad, fontSize = 16.sp,
                fontWeight = FontWeight.Bold, color = Color.White
            )
            ProChip("ماه بعد", false) {
                if (viewMonth == 12) {
                    viewMonth = 1
                    viewYear += 1
                } else viewMonth += 1
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("ش", "ی", "د", "س", "چ", "پ", "ج").forEach { label ->
                Text(
                    text = label, fontFamily = Estedad, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(modifier = Modifier.weight(1f).height(40.dp))
                    } else {
                        val date = JalaliDate(viewYear, viewMonth, day)
                        val isPast = jalaliDayNumber(date) < todayNumber
                        val isSelected = date == selected
                        val isToday = date == today
                        Box(
                            modifier = Modifier.weight(1f).height(40.dp)
                                .padding(2.dp)
                                .then(
                                    if (isSelected) Modifier.background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF0891B2),
                                                Color(0xFF22C55E)
                                            )
                                        ),
                                        RoundedCornerShape(99.dp)
                                    ) else Modifier
                                )
                                .then(
                                    if (isToday && !isSelected) Modifier.border(
                                        1.dp, Color(0xFF22D3EE),
                                        RoundedCornerShape(99.dp)
                                    ) else Modifier
                                )
                                .clip(RoundedCornerShape(99.dp))
                                .clickable(enabled = !isPast) {
                                    selected = date
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = faDigits(day.toString()),
                                fontFamily = Estedad, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isSelected -> Color.White
                                    isPast -> Color(0xFF475569)
                                    else -> Color(0xFFE2E8F0)
                                }
                            )
                        }
                    }
                }
                repeat(7 - week.size) {
                    Spacer(modifier = Modifier.weight(1f).height(40.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
                .bringIntoViewRequester(timeBringIntoView)
                .onFocusEvent { timeFocused = it.hasFocus },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "🕐 ساعت", fontFamily = Estedad, fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.height(5.dp))
                ProField(hourText, "ساعت", numeric = true) {
                    hourText = faDigits(
                        latinDigits(it).filter { ch -> ch.isDigit() }.take(2)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "دقیقه", fontFamily = Estedad, fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.height(5.dp))
                ProField(minuteText, "دقیقه", numeric = true) {
                    minuteText = faDigits(
                        latinDigits(it).filter { ch -> ch.isDigit() }.take(2)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = summaryPrefix + jalaliDateText(selected) +
                if (hour != null && minute != null) {
                    " · ساعت " + faDigits("%02d:%02d".format(hour, minute))
                } else "",
            fontFamily = Estedad, fontSize = 13.sp,
            fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// پاپ‌آپ وسط صفحه برای یادآور، با تقویم شمسی ایران و ساعت دلخواه.
@Composable
private fun JalaliReminderDialog(
    record: RecordsDb.Record,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val now = remember(record.value) { System.currentTimeMillis() }
    // شروع انتخاب از یادآور فعال فعلی، وگرنه یک ساعت دیگر.
    val initialMillis = remember(record.value) {
        if (record.reminder > now) record.reminder else now + 3600_000L
    }
    var chosenMillis by remember(record.value) { mutableStateOf<Long?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() }
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 430.dp)
                    .heightIn(max = 720.dp)
                    .shadow(
                        28.dp, RoundedCornerShape(26.dp),
                        ambientColor = Color(0xFF22D3EE),
                        spotColor = Color(0xFF22D3EE)
                    )
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xF712263F), Color(0xF70B1220))
                        ),
                        RoundedCornerShape(26.dp)
                    )
                    .border(1.dp, Color(0x7367E8F9), RoundedCornerShape(26.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◷ یادآور", fontFamily = Estedad, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9)
                    )
                    Text(
                        text = "✕", fontFamily = Estedad, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8),
                        modifier = Modifier.clip(RoundedCornerShape(99.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                RecordLine(record)
                Spacer(modifier = Modifier.height(8.dp))
                JalaliDateTimePicker(initialMillis, "⏰ ") { chosenMillis = it }
                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProButton("ثبت یادآور") {
                        val atMillis = chosenMillis
                        if (atMillis == null) {
                            toast(context, "ساعت رو درست بزن؛ ساعت ۰ تا ۲۳ و دقیقه ۰ تا ۵۹ ⏰")
                        } else {
                            if (atMillis <= System.currentTimeMillis()) {
                                toast(context, "این وقت گذشته؛ یه وقت آینده انتخاب کن ⏰")
                            } else {
                                ProEngine.scheduleReminder(context, record, atMillis)
                                toast(
                                    context,
                                    "یادآور گذاشته شد ⏰ " + reminderWhenText(atMillis)
                                )
                                onChanged()
                                onDismiss()
                            }
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                ) {
                    Text(text = "انصراف", fontFamily = Estedad, color = Color(0xFF94A3B8))
                }
            }
        }
    }
}

// ظاهر تأییدشدهٔ پنل یادآور: ساعت در دایرهٔ خط‌چین، عنوان و زیرمتن وسط،
// دو دکمهٔ آماده کنار هم و دکمهٔ تاریخ دلخواه تمام‌عرض با گرادیان برنامه.
@Composable
private fun ReminderPresetButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(Color(0xFF12263F), RoundedCornerShape(99.dp))
            .border(1.dp, Color(0xFF155E75), RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text, fontFamily = Estedad, fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold, color = Color(0xFFE0F2FE),
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ReminderPanel(records: List<RecordsDb.Record>, onChanged: () -> Unit, focusValue: String? = null) {
    val context = LocalContext.current
    var pickerRecord by remember { mutableStateOf<RecordsDb.Record?>(null) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(62.dp).rotate(-6f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0xFF22D3EE),
                    radius = size.minDimension / 2f - 1.dp.toPx(),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                    )
                )
            }
            Text(text = "⏰", fontSize = 30.sp)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "یادآور", fontFamily = Estedad, fontSize = 23.sp,
            fontWeight = FontWeight.Bold, color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "سر وقت خبرت می‌کنم", fontFamily = Estedad, fontSize = 14.sp,
            color = Color(0xFF94A3B8), textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    if (records.isEmpty()) {
        Text(
            text = "هنوز رکوردی نیست", fontFamily = Estedad, color = Color(0xFFCBD5E1),
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
    records.filter { focusValue == null || it.value == focusValue }.take(8).forEach { record ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = record.kind +
                    if (record.detail.isNotBlank()) " · " + record.detail else "",
                fontFamily = Estedad, fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = record.display, fontFamily = Estedad, fontSize = 12.5.sp,
                color = Color(0xFFCBD5E1), maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (record.reminder > System.currentTimeMillis()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⏰ یادآور فعاله · " + reminderWhenText(record.reminder),
                    fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF4ADE80),
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ReminderPresetButton("۱ ساعت دیگه", Modifier.weight(1f)) {
                    val at = System.currentTimeMillis() + 3600_000L
                    ProEngine.scheduleReminder(context, record, at)
                    toast(context, "یادآور گذاشته شد ⏰ " + reminderWhenText(at))
                    onChanged()
                }
                ReminderPresetButton("فردا همین وقت", Modifier.weight(1f)) {
                    val at = System.currentTimeMillis() + 24 * 3600_000L
                    ProEngine.scheduleReminder(context, record, at)
                    toast(context, "یادآور گذاشته شد ⏰ " + reminderWhenText(at))
                    onChanged()
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0891B2), Color(0xFF22C55E))
                        ),
                        RoundedCornerShape(99.dp)
                    )
                    .border(1.dp, Color(0xFF67E8F9), RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .clickable { pickerRecord = record }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "📅 تاریخ و ساعت دلخواه", fontFamily = Estedad,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (record.reminder > 0) {
                TextButton(onClick = {
                    ProEngine.cancelReminder(context, record)
                    toast(context, "یادآور لغو شد")
                    onChanged()
                }) {
                    Text(
                        text = "لغو یادآور", fontFamily = Estedad, fontSize = 13.sp,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }
    }
    pickerRecord?.let { record ->
        JalaliReminderDialog(
            record = record,
            onDismiss = { pickerRecord = null },
            onChanged = onChanged
        )
    }
}

@Composable
private fun TagsPanel(records: List<RecordsDb.Record>, onChanged: () -> Unit, focusValue: String? = null) {
    val context = LocalContext.current
    PanelTitle("🏷️ یادداشت و برچسب")
    Text(
        text = "برچسب‌ها با ویرگول جدا بشن؛ تو جستجو و پوشه هوشمند هم میان.",
        fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8)
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (records.isEmpty()) {
        Text(text = "هنوز رکوردی نیست", fontFamily = Estedad, color = Color(0xFFCBD5E1))
    }
    records.filter { focusValue == null || it.value == focusValue }.take(8).forEach { record ->
      key(record.value) {
        var tags by remember(record.value) { mutableStateOf(record.tags) }
        var note by remember(record.value) { mutableStateOf(record.note) }
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
            RecordLine(record)
            ProField(note, "یادداشت") { note = it }
            Spacer(modifier = Modifier.height(7.dp))
            ProField(tags, "برچسب‌ها؛ مثلاً: مهم، کاری") { tags = it }
            Spacer(modifier = Modifier.height(8.dp))
            ProButton("ذخیره") {
                val db = RecordsDb(context)
                db.updateNameNote(record.value, record.name, note.trim())
                db.updateTags(record.value, tags.trim())
                toast(context, "ذخیره شد")
                onChanged()
            }
        }
      }
    }
}

@Composable
private fun AdvancedSearchPanel(
    records: List<RecordsDb.Record>,
    onApplyFilter: (String, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("همه") }
    var period by remember { mutableStateOf("همه") }
    var minAmount by remember { mutableStateOf("") }
    var maxAmount by remember { mutableStateOf("") }
    val categories = listOf("همه", "رسید بانکی", "شماره کارت", "چت‌ها", "کد رهگیری", "شماره موبایل", "متفرقه")
    val periods = listOf("همه", "امروز", "این هفته", "این ماه")
    val now = System.currentTimeMillis()
    val results = records.filter { record ->
        val periodOk = when (period) {
            "امروز" -> now - record.time < 24 * 3600_000L
            "این هفته" -> now - record.time < 7 * 24 * 3600_000L
            "این ماه" -> now - record.time < 30L * 24 * 3600_000L
            else -> true
        }
        val amount = ProEngine.amountOf(record)
        val min = latinDigits(minAmount).filter { it.isDigit() }.toLongOrNull()
        val max = latinDigits(maxAmount).filter { it.isDigit() }.toLongOrNull()
        val digitQuery = latinDigits(query).replace(" ", "")
        val amountOk = (min == null || (amount != null && amount >= min)) &&
            (max == null || (amount != null && amount <= max))
        (category == "همه" || record.category == category) && periodOk && amountOk &&
            (query.isBlank() ||
                record.kind.contains(query) || record.detail.contains(query) ||
                record.display.contains(query) || record.value.contains(query) ||
                record.display.replace(" ", "").contains(digitQuery) ||
                record.value.contains(digitQuery) ||
                record.name.contains(query) || record.note.contains(query) ||
                record.tags.contains(query) || record.sourceApp.contains(query))
    }
    PanelTitle("⌕ جستجوی پیشرفته")
    ProField(query, "نام، مبلغ، شماره، برچسب…") { query = it }
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        categories.take(4).forEach { item ->
            ProChip(item, category == item) { category = item }
        }
    }
    Spacer(modifier = Modifier.height(7.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        categories.drop(4).forEach { item ->
            ProChip(item, category == item) { category = item }
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        periods.forEach { item -> ProChip(item, period == item) { period = item } }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            ProField(minAmount, "حداقل مبلغ", numeric = true) { minAmount = it }
        }
        Column(modifier = Modifier.weight(1f)) {
            ProField(maxAmount, "حداکثر مبلغ", numeric = true) { maxAmount = it }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = "${ProEngine.faDigits(results.size.toString())} نتیجه پیدا شد",
        fontFamily = Estedad, fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80)
    )
    results.take(6).forEach { RecordLine(it) }
    Spacer(modifier = Modifier.height(10.dp))
    ProButton("نمایش تو لیست اصلی") { onApplyFilter(query, category) }
}

@Composable
private fun FoldersPanel(
    records: List<RecordsDb.Record>,
    onApplyFilter: (String, String) -> Unit
) {
    val folders = remember(records) { ProEngine.smartFolders(records) }
    PanelTitle("🗂️ پوشه هوشمند")
    if (folders.isEmpty()) {
        Text(
            text = "هنوز پوشه‌ای ساخته نشده؛ چند اسکرین‌شات بگیر تا خودکار دسته‌بندی بشن.",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
        )
    }
    folders.forEach { folder ->
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 5.dp)
                .background(Color(0x1F22D3EE), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable { onApplyFilter(folder.query, folder.category) }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.title, fontFamily = Estedad, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = folder.subtitle, fontFamily = Estedad, fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            Text(
                text = ProEngine.faDigits(folder.count.toString()) + " مورد",
                fontFamily = Estedad, fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFF67E8F9)
            )
        }
    }
}

@Composable
private fun StatsPanel(records: List<RecordsDb.Record>, monthly: Boolean) {
    val context = LocalContext.current
    val stats = remember(records) { ProEngine.stats(records) }
    PanelTitle(if (monthly) "📈 گزارش ماهانه" else "📊 آمار خرج‌ها")
    val rows = listOf(
        "جمع خرج این ماه" to ProEngine.faNumber(stats.monthTotal) + " تومان",
        "رسیدهای این ماه" to ProEngine.faDigits(stats.monthCount.toString()) + " مورد",
        "جمع همه رسیدها" to ProEngine.faNumber(stats.total) + " تومان",
        "میانگین هر رسید" to ProEngine.faNumber(stats.average) + " تومان",
        "بیشترین بانک" to stats.topBank
    )
    rows.forEach { (label, value) ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label, fontFamily = Estedad, fontSize = 13.5.sp,
                color = Color(0xFFCBD5E1), modifier = Modifier.weight(1f)
            )
            Text(
                text = value, fontFamily = Estedad, fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    val maxMonth = stats.byMonth.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    stats.byMonth.forEach { (label, sum) ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label, fontFamily = Estedad, fontSize = 11.5.sp,
                color = Color(0xFF94A3B8), modifier = Modifier.width(64.dp)
            )
            Box(
                modifier = Modifier.weight(1f).height(14.dp)
                    .background(Color(0x1F94A3B8), RoundedCornerShape(99.dp))
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(
                        (sum.toFloat() / maxMonth.toFloat()).coerceIn(0.02f, 1f)
                    ).height(14.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0891B2), Color(0xFF22C55E))
                            ),
                            RoundedCornerShape(99.dp)
                        )
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = ProEngine.faNumber(sum), fontFamily = Estedad, fontSize = 11.5.sp,
                color = Color(0xFFCBD5E1)
            )
        }
    }
    if (monthly) {
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProButton("اشتراک گزارش") {
                ProEngine.shareText(context, ProEngine.monthlySummary(records))
            }
            ProButton("PDF گزارش", primary = false) {
                val uri = ProEngine.exportPdf(context, records, "گزارش ماهانه اسنپ‌کپی")
                if (uri != null) {
                    toast(context, "گزارش ذخیره شد")
                    ProEngine.shareFile(context, uri, "application/pdf")
                } else toast(context, "گزارش نشد")
            }
        }
    }
}

@Composable
private fun BackupPanel(records: List<RecordsDb.Record>, onChanged: () -> Unit) {
    val context = LocalContext.current
    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()
                    ?.use { it.readText() } ?: ""
                val added = ProEngine.restoreBackup(context, text)
                toast(
                    context,
                    if (added > 0) "${ProEngine.faDigits(added.toString())} رکورد برگشت"
                    else "رکورد تازه‌ای برنگشت"
                )
                onChanged()
            } catch (e: Exception) {
                toast(context, "فایل پشتیبان خوانده نشد")
            }
        }
    }
    // ظاهر تأییدشدهٔ پشتیبان‌گیری: کارت تیرهٔ فیروزه‌ای، آیکون داخل دایرهٔ
    // خط‌چین، هشدار خوانا بودن فایل و دکمه‌های قرصی تمام‌عرض.
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        val cardWidthPx = with(density) { maxWidth.coerceAtMost(390.dp).toPx() }
        Column(
            modifier = Modifier.widthIn(max = 390.dp).fillMaxWidth()
                .shadow(
                    22.dp, RoundedCornerShape(30.dp),
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                )
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF0E7490),
                            0.64f to Color(0xFF0C1524),
                            1f to Color(0xFF0C1524)
                        ),
                        center = Offset(cardWidthPx / 2f, -cardWidthPx * 0.15f),
                        radius = cardWidthPx * 1.05f
                    ),
                    RoundedCornerShape(30.dp)
                )
                .border(2.dp, Color(0xFF22D3EE), RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(62.dp)
                    .background(
                        Color(0xFF22D3EE).copy(alpha = 0.10f),
                        RoundedCornerShape(99.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0xFF22D3EE),
                        radius = size.minDimension / 2f - 2.dp.toPx(),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                            )
                        )
                    )
                }
                Text(text = "💾", fontSize = 30.sp, textAlign = TextAlign.Center)
            }
            Spacer(modifier = Modifier.height(13.dp))
            Text(
                text = "پشتیبان‌گیری", fontFamily = Estedad, fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold, color = Color.White,
                textAlign = TextAlign.Center, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(13.dp))
            Text(
                text = "از رکوردها و گاوصندوق یه فایل پشتیبان بگیر",
                fontFamily = Estedad, fontSize = 13.5.sp,
                color = Color(0xFFE2E8F0), textAlign = TextAlign.Center,
                lineHeight = 22.sp, modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(13.dp))
            Text(
                text = "⚠️ فایل پشتیبان خواناست؛ برای کسی نفرستش",
                fontFamily = Estedad, fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold, color = Color(0xFFFDE68A),
                textAlign = TextAlign.Center, lineHeight = 21.sp,
                modifier = Modifier.fillMaxWidth()
                    .background(
                        Color(0xFFFDE68A).copy(alpha = 0.12f),
                        RoundedCornerShape(18.dp)
                    )
                    .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(18.dp))
                    .padding(13.dp)
            )
            Spacer(modifier = Modifier.height(13.dp))
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF16A34A), Color(0xFF22C55E))
                        ),
                        RoundedCornerShape(99.dp)
                    )
                    .border(1.dp, Color(0xFF86EFAC), RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .clickable {
                        val uri = ProEngine.saveBackup(context, records)
                        if (uri != null) {
                            toast(context, "پشتیبان ذخیره شد")
                            ProEngine.shareFile(context, uri, "application/json")
                        } else toast(context, "پشتیبان نشد")
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "گرفتن پشتیبان", fontFamily = Estedad, fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold, color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(13.dp))
            Box(
                modifier = Modifier.fillMaxWidth()
                    .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .clickable {
                        importer.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "بازیابی از فایل", fontFamily = Estedad, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// سربرگ تأییدشدهٔ حذف از گالری: جارو داخل دایرهٔ خط‌چین، تیتر و زیرمتن وسط‌چین.
@Composable
private fun GalleryDeleteHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0xFF22D3EE),
                    radius = size.minDimension / 2f - 2.dp.toPx(),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                        )
                    )
                )
            }
            Text(text = "🧹", fontSize = 30.sp, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "حذف از گالری", fontFamily = Estedad, fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold, color = Color.White,
            textAlign = TextAlign.Center, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "فقط عکس همین رکورد پاک می‌شه، رکورد می‌مونه",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(modifier = Modifier.height(13.dp))
}

// حذف انتخابی اسکرین‌شات همین رکورد از گالری؛ رکورد و متنش در برنامه می‌ماند.
// کاربر خودش انتخاب می‌کند کدام عکس و کی پاک شود؛ جدا از حذف خودکار کلی تنظیمات.
@Composable
private fun RecordAutoDeletePanel(
    records: List<RecordsDb.Record>,
    onChanged: () -> Unit,
    focusValue: String
) {
    val context = LocalContext.current
    val record = records.firstOrNull { it.value == focusValue }
    var pickerOpen by remember(focusValue) { mutableStateOf(false) }
    // تأیید حذف عکسِ برنامه‌های دیگر در اندرویدهای تازه با خود گوشی است.
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && record != null) {
            RecordsDb(context).clearImage(record.imageUri)
            toast(context, "اسکرین‌شات از گالری حذف شد؛ رکوردش موند 🧹")
            onChanged()
        } else {
            toast(context, "حذف انجام نشد")
        }
    }
    GalleryDeleteHeader()
    if (record == null) {
        Text(
            text = "این رکورد پیدا نشد", fontFamily = Estedad,
            color = Color(0xFFCBD5E1), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        return
    }
    Text(
        text = record.kind +
            if (record.detail.isNotBlank()) " · " + record.detail else "",
        fontFamily = Estedad, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        color = Color.White, textAlign = TextAlign.Center, maxLines = 1,
        overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = record.display, fontFamily = Estedad, fontSize = 12.5.sp,
        color = Color(0xFFCBD5E1), textAlign = TextAlign.Center, maxLines = 1,
        overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (record.imageUri.isBlank()) {
        Text(
            text = "برای این رکورد اسکرین‌شاتی تو گالری نیست که حذف بشه.",
            fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8),
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        return
    }
    Text(
        text = when {
            record.autoDelete > System.currentTimeMillis() ->
                "🧹 حذف از گالری · " + reminderWhenText(record.autoDelete)
            record.autoDelete > 0L ->
                "وقت حذفش رسیده؛ «همین حالا حذف کن» رو بزن و تأیید کن."
            else -> "○ برای این رکورد حذفی زمان‌بندی نشده"
        },
        fontFamily = Estedad, fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = when {
            record.autoDelete > System.currentTimeMillis() -> Color(0xFF4ADE80)
            record.autoDelete > 0L -> Color(0xFFFBBF24)
            else -> Color(0xFF94A3B8)
        },
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
    )
    if (ProState.prefs(context).getBoolean("pro_autodelete", false)) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "حذف خودکار کلی تو تنظیمات هم روشنه و ممکنه زودتر پاکش کنه.",
            fontFamily = Estedad, fontSize = 12.sp, color = Color(0xFFFBBF24),
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(modifier = Modifier.height(13.dp))
    // حذف فوری: دکمهٔ قرمز تمام‌عرض نمونهٔ تأییدشده.
    Box(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFDC2626), Color(0xFFEF4444))
                ),
                RoundedCornerShape(20.dp)
            )
            .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable {
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        val request = MediaStore.createDeleteRequest(
                            context.contentResolver, listOf(Uri.parse(record.imageUri))
                        )
                        consentLauncher.launch(
                            IntentSenderRequest.Builder(request.intentSender).build()
                        )
                    } catch (e: Exception) {
                        toast(context, "حذف انجام نشد")
                    }
                } else {
                    val deleted = try {
                        context.contentResolver.delete(
                            Uri.parse(record.imageUri), null, null
                        )
                    } catch (e: Exception) {
                        0
                    }
                    if (deleted > 0) {
                        RecordsDb(context).clearImage(record.imageUri)
                        toast(context, "اسکرین‌شات از گالری حذف شد؛ رکوردش موند 🧹")
                        onChanged()
                    } else {
                        toast(context, "حذف انجام نشد")
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "همین حالا حذف کن", fontFamily = Estedad, fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(9.dp))
    // سه کاشی هم‌اندازه؛ دیگر ردیف اسکرولی نیست تا چیزی بریده نشود.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        listOf(1L, 6L, 24L).forEach { hours ->
            AutoDeleteTile(
                text = ProEngine.faDigits(hours.toString()) + " ساعت دیگه",
                selected = false,
                modifier = Modifier.weight(1f)
            ) {
                val at = System.currentTimeMillis() + hours * 3600_000L
                if (ProEngine.scheduleRecordAutoDelete(context, record, at)) {
                    toast(
                        context,
                        "حذف از گالری گذاشته شد 🧹 " + reminderWhenText(at)
                    )
                    onChanged()
                } else {
                    toast(context, "زمان‌بندی حذف نشد")
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(9.dp))
    Box(
        modifier = Modifier.fillMaxWidth()
            .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { pickerOpen = true }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "📅 تاریخ و ساعت دلخواه", fontFamily = Estedad,
            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
    if (record.autoDelete > 0L) {
        Spacer(modifier = Modifier.height(9.dp))
        Box(
            modifier = Modifier.fillMaxWidth()
                .border(1.5.dp, Color(0xFFFCA5A5), RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .clickable {
                    ProEngine.cancelRecordAutoDelete(context, record)
                    toast(context, "حذف از گالری لغو شد")
                    onChanged()
                }
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "لغو حذف", fontFamily = Estedad, fontSize = 14.sp,
                fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
    if (pickerOpen) {
        JalaliAutoDeleteDialog(
            record = record,
            onDismiss = { pickerOpen = false },
            onChanged = onChanged
        )
    }
}

// انتخاب تاریخ شمسی و ساعت دلخواه برای حذف اسکرین‌شات همین رکورد.
@Composable
private fun JalaliAutoDeleteDialog(
    record: RecordsDb.Record,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val now = remember(record.value) { System.currentTimeMillis() }
    val initialMillis = remember(record.value) {
        if (record.autoDelete > now) record.autoDelete else now + 3600_000L
    }
    var chosenMillis by remember(record.value) { mutableStateOf<Long?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() }
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 430.dp)
                    .heightIn(max = 720.dp)
                    .shadow(
                        28.dp, RoundedCornerShape(26.dp),
                        ambientColor = Color(0xFF22D3EE),
                        spotColor = Color(0xFF22D3EE)
                    )
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xF712263F), Color(0xF70B1220))
                        ),
                        RoundedCornerShape(26.dp)
                    )
                    .border(1.dp, Color(0x7367E8F9), RoundedCornerShape(26.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🧹 حذف از گالری", fontFamily = Estedad,
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = Color(0xFF67E8F9)
                    )
                    Text(
                        text = "✕", fontFamily = Estedad, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8),
                        modifier = Modifier.clip(RoundedCornerShape(99.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                RecordLine(record)
                Spacer(modifier = Modifier.height(8.dp))
                JalaliDateTimePicker(initialMillis, "🧹 حذف در ") {
                    chosenMillis = it
                }
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    ProButton("ثبت حذف از گالری") {
                        val atMillis = chosenMillis
                        if (atMillis == null) {
                            toast(
                                context,
                                "ساعت رو درست بزن؛ ساعت ۰ تا ۲۳ و دقیقه ۰ تا ۵۹ ⏰"
                            )
                        } else if (atMillis <= System.currentTimeMillis()) {
                            toast(context, "این وقت گذشته؛ یه وقت آینده انتخاب کن ⏰")
                        } else if (
                            ProEngine.scheduleRecordAutoDelete(
                                context, record, atMillis
                            )
                        ) {
                            toast(
                                context,
                                "حذف از گالری گذاشته شد 🧹 " +
                                    reminderWhenText(atMillis)
                            )
                            onChanged()
                            onDismiss()
                        } else {
                            toast(context, "زمان‌بندی حذف نشد")
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = "انصراف", fontFamily = Estedad,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoDeleteTile(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 22.dp)
    Box(
        modifier = modifier
            .background(
                if (selected) Color(0xFF052E16) else Color(0x14FFFFFF),
                shape
            )
            .border(
                if (selected) 2.dp else 1.5.dp,
                if (selected) Color(0xFF22C55E) else Color(0xFF155E75),
                shape
            )
            .clip(shape)
            .clickable { onClick() }
            .padding(horizontal = if (compact) 1.dp else 4.dp, vertical = if (compact) 7.dp else 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text, fontFamily = Estedad, fontSize = if (compact) 11.5.sp else 14.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            color = Color.White, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

// کشوی حذف خودکار: زیر ردیف خودش در تنظیمات باز می‌شود، نه پاپ‌آپ.
// دو حالت دارد: بعد از چند ساعت از شکار، یا در تاریخ و ساعت شمسی دلخواه
// (اسکرین‌شات‌هایی که تا آن وقت گرفته شوند همان وقت پاک می‌شوند).
@Composable
fun AutoDeleteDrawer(onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { ProState.prefs(context) }
    val savedAt = remember { prefs.getLong("pro_autodelete_at", 0L) }
    var mode by remember {
        mutableStateOf(
            if (prefs.getString("pro_autodelete_mode", "delay") == "at") "at" else "delay"
        )
    }
    var enabled by remember {
        mutableStateOf(
            prefs.getBoolean("pro_autodelete", false) &&
                !(mode == "at" && savedAt <= System.currentTimeMillis())
        )
    }
    var hours by remember {
        mutableStateOf(prefs.getInt("pro_autodelete_hours", 1).coerceIn(1, 168))
    }
    var customOpen by remember { mutableStateOf(mode == "at") }
    var chosenMillis by remember {
        mutableStateOf<Long?>(
            if (savedAt > System.currentTimeMillis()) savedAt else null
        )
    }
    // شروع انتخاب دلخواه از وقت ذخیره‌شده، وگرنه فردا همین وقت.
    val initialCustomMillis = remember {
        if (savedAt > System.currentTimeMillis()) savedAt
        else System.currentTimeMillis() + 24 * 3600_000L
    }
    val wasEnabled = remember { prefs.getBoolean("pro_autodelete", false) }
    val previousMode = remember {
        if (prefs.getString("pro_autodelete_mode", "delay") == "at") "at" else "delay"
    }

    fun save(atMillis: Long) {
        prefs.edit()
            .putBoolean("pro_autodelete", enabled)
            .putString("pro_autodelete_mode", mode)
            .putInt("pro_autodelete_hours", hours)
            .putLong("pro_autodelete_at", atMillis)
            .apply()
        when {
            // خاموش کردن، صف حذف‌های کلی قبلی را هم لغو می‌کند.
            !enabled -> ProEngine.cancelGlobalAutoDeletes(context)
            // تاریخ دلخواه شامل اسکرین‌شات‌های قبلی هم می‌شود، نه فقط
            // شکارهایی که بعد از روشن کردن گرفته می‌شوند.
            mode == "at" ->
                ProEngine.enqueueExistingForGlobalAutoDelete(context, atMillis)
            // برگشتن از تاریخ دلخواه به حالت چندساعته، صف وقت قبلی را
            // پاک می‌کند؛ ذخیرهٔ دوبارهٔ همان حالت چندساعته صف شکارهای
            // قبلی را نگه می‌دارد.
            !wasEnabled || previousMode == "at" ->
                ProEngine.cancelGlobalAutoDeletes(context)
        }
        toast(
            context,
            when {
                !enabled -> "حذف خودکار خاموش شد"
                mode == "at" ->
                    "حذف خودکار روشن شد · حذف در " + reminderWhenText(atMillis)
                else ->
                    "حذف خودکار روشن شد · بعد از " +
                        ProEngine.faDigits(hours.toString()) + " ساعت"
            }
        )
        onClose()
    }

    // ظاهر تأییدشدهٔ حذف خودکار: کارت تیرهٔ فیروزه‌ای، جاروی داخل دایرهٔ
    // خط‌چین، تیتر و وضعیت وسط‌چین، کاشی‌های ساعت و دکمهٔ سبز تمام‌عرض.
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().animateContentSize(tween(300)),
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        val drawerWidthPx = with(density) { maxWidth.toPx() }
        // روی گوشی باریک فاصلهٔ داخلی کمتر می‌شود تا تقویم و کاشی‌ها بریده نشوند.
        val drawerHorizontalPadding = 10.dp
        Column(
            modifier = Modifier.widthIn(max = 270.dp).fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF0E7490),
                            0.64f to Color(0xFF0C1524),
                            1f to Color(0xFF0C1524)
                        ),
                        center = Offset(drawerWidthPx / 2f, -drawerWidthPx * 0.15f),
                        radius = drawerWidthPx * 1.05f
                    ),
                    RoundedCornerShape(20.dp)
                )
                .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .padding(horizontal = drawerHorizontalPadding, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(30.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0xFF22D3EE),
                        radius = size.minDimension / 2f - 2.dp.toPx(),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                            )
                        )
                    )
                }
                Text(text = "🧹", fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "حذف خودکار", fontFamily = Estedad, fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold, color = Color.White,
                textAlign = TextAlign.Center, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "اسکرین‌شات اصلی پاک می‌شه، رکورد می‌مونه",
                fontFamily = Estedad, fontSize = 11.sp, color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                !enabled -> "○ خاموشه"
                mode == "at" && chosenMillis != null ->
                    "● روشنه · حذف در " + reminderWhenText(chosenMillis!!)
                mode == "at" -> "● روشنه · تاریخ و ساعت رو انتخاب کن"
                else ->
                    "● روشنه · بعد از " + ProEngine.faDigits(hours.toString()) + " ساعت"
            },
            fontFamily = Estedad, fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (enabled) Color(0xFF4ADE80) else Color(0xFF94A3B8),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(1, 6, 24).forEach { value ->
                AutoDeleteTile(
                    text = ProEngine.faDigits(value.toString()) + " ساعت",
                    selected = enabled && mode == "delay" && hours == value,
                    modifier = Modifier.weight(1f),
                    compact = true
                ) {
                    hours = value
                    mode = "delay"
                    enabled = true
                    customOpen = false
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxWidth()
                .background(
                    if (enabled && mode == "at") Color(0xFF052E16)
                    else Color.Transparent,
                    RoundedCornerShape(12.dp)
                )
                .border(
                    if (enabled && mode == "at") 2.dp else 1.5.dp,
                    if (enabled && mode == "at") Color(0xFF22C55E)
                    else Color(0xFF22D3EE),
                    RoundedCornerShape(12.dp)
                )
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    // اگر خاموش بوده یا حالت دیگری فعال بوده، تقویم باز می‌شود؛
                    // وگرنه همین دکمه کشوی تقویم را باز و بسته می‌کند.
                    customOpen = if (!enabled || mode != "at") true else !customOpen
                    mode = "at"
                    enabled = true
                }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "📅 تاریخ و ساعت دلخواه", fontFamily = Estedad,
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
        AnimatedVisibility(
            visible = customOpen,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(250)) + fadeOut(tween(200))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(6.dp))
                JalaliDateTimePicker(initialCustomMillis, "🧹 حذف در ") {
                    chosenMillis = it
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "اسکرین‌شات‌هایی که تا اون وقت گرفته بشن، همون وقت از گالری پاک می‌شن.",
                    fontFamily = Estedad, fontSize = 12.sp, color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxWidth()
                .shadow(
                    8.dp, RoundedCornerShape(12.dp),
                    ambientColor = Color(0xFF22C55E),
                    spotColor = Color(0xFF22C55E)
                )
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF16A34A), Color(0xFF22C55E))
                    ),
                    RoundedCornerShape(12.dp)
                )
                .border(1.dp, Color(0xFF86EFAC), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    if (enabled && mode == "at") {
                        val atMillis = chosenMillis
                        if (atMillis == null) {
                            toast(
                                context,
                                "ساعت رو درست بزن؛ ساعت ۰ تا ۲۳ و دقیقه ۰ تا ۵۹ ⏰"
                            )
                        } else if (atMillis <= System.currentTimeMillis()) {
                            toast(context, "این وقت گذشته؛ یه وقت آینده انتخاب کن ⏰")
                        } else {
                            save(atMillis)
                        }
                    } else {
                        save(chosenMillis ?: savedAt)
                    }
                }
                .padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "ثبت حذف خودکار", fontFamily = Estedad, fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "خاموش کردن", fontFamily = Estedad, fontSize = 11.sp,
                fontWeight = if (!enabled) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (!enabled) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                    .clickable {
                        enabled = false
                        customOpen = false
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text(
                text = "·", fontFamily = Estedad, fontSize = 11.sp,
                color = Color(0xFF94A3B8)
            )
            Text(
                text = "انصراف", fontFamily = Estedad, fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                modifier = Modifier.clip(RoundedCornerShape(99.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        }
    }
}

@Composable
private fun SharePanel(records: List<RecordsDb.Record>, focusValue: String? = null) {
    val context = LocalContext.current
    PanelTitle("✦ اشتراک تمیز")
    Text(
        text = "وسط شماره‌های بلند پوشیده می‌شه تا با خیال راحت بفرستی.",
        fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8)
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (records.isEmpty()) {
        Text(text = "هنوز رکوردی نیست", fontFamily = Estedad, color = Color(0xFFCBD5E1))
    }
    records.filter { focusValue == null || it.value == focusValue }.take(8).forEach { record ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) { RecordLine(record) }
            ProButton("اشتراک") {
                ProEngine.shareText(context, ProEngine.cleanShareText(record))
            }
        }
    }
}

@Composable
private fun ContactPanel(records: List<RecordsDb.Record>, focusValue: String? = null) {
    val context = LocalContext.current
    val contacts = records.filter {
        focusValue != null || it.kind == "شماره موبایل" || it.category == "چت‌ها"
    }
    PanelTitle("👤 کپی مخاطب")
    if (contacts.isEmpty()) {
        Text(
            text = "هنوز شماره موبایل یا چتی شکار نشده.",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
        )
    }
    contacts.filter { focusValue == null || it.value == focusValue }.take(8).forEach { record ->
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            RecordLine(record)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ProChip("کپی مخاطب", false) {
                    ProEngine.copyText(context, "مخاطب", ProEngine.contactText(record))
                    toast(context, "مخاطب کپی شد")
                }
                if (record.kind == "شماره موبایل") {
                    ProChip("افزودن به مخاطب‌ها", false) {
                        try {
                            val intent = Intent(
                                Intent.ACTION_INSERT,
                                ContactsContract.Contacts.CONTENT_URI
                            ).apply {
                                putExtra(
                                    ContactsContract.Intents.Insert.NAME,
                                    record.name.ifBlank { record.detail }
                                )
                                putExtra(
                                    ContactsContract.Intents.Insert.PHONE,
                                    record.value
                                )
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            toast(context, "مخاطب‌ها باز نشد")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnThisDayPanel(records: List<RecordsDb.Record>) {
    val context = LocalContext.current
    val memories = remember(records) { ProEngine.onThisDay(records) }
    PanelTitle("🗓️ خاطره امروز")
    if (memories.isEmpty()) {
        Text(
            text = "امروز خاطره‌ای از سال‌های قبل نیست؛ اسنپ‌کپی هر روز حواسش هست ✦",
            fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
        )
    }
    memories.take(8).forEach { record ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) { RecordLine(record) }
            ProButton("اشتراک", primary = false) {
                ProEngine.shareText(context, ProEngine.cleanShareText(record))
            }
        }
    }
}

@Composable
private fun LockPanel() {
    val context = LocalContext.current
    val prefs = remember { ProState.prefs(context) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("app_lock", false)) }
    var pin by remember { mutableStateOf("") }
    PanelTitle("🔒 قفل برنامه")
    Text(
        text = "با رمز یا قفل خود گوشی (اثر انگشت و چهره) برنامه باز می‌شه.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(12.dp))
    ProField(pin, "رمز عددی قفل", numeric = true, password = true) {
        pin = it.filter { ch -> ch.isDigit() }.take(8)
    }
    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProButton("ذخیره رمز") {
            if (pin.length < 4) {
                toast(context, "رمز حداقل ۴ رقم باشه")
            } else {
                // رمز قفل جدا از رمز خزانه است تا عوض کردنش خزانه را قفل نکند.
                prefs.edit().putString("app_lock_pin_hash", VaultCrypto.hashPin(pin)).apply()
                pin = ""
                toast(context, "رمز ذخیره شد")
            }
        }
        ProChip(if (enabled) "● قفل روشنه" else "○ قفل خاموشه", enabled) {
            if (!enabled && prefs.getString("app_lock_pin_hash", null) == null &&
                prefs.getString("vault_pin_hash", null) == null
            ) {
                toast(context, "اول رمز رو ذخیره کن")
            } else {
                enabled = !enabled
                prefs.edit().putBoolean("app_lock", enabled).apply()
                toast(context, if (enabled) "قفل برنامه روشن شد" else "قفل برنامه خاموش شد")
            }
        }
    }
}

// صفحه قفل برنامه؛ ظاهر تأییدشده: سرمه‌ای/فیروزه‌ای، دایره خط‌چین قفل بدون کادر بالا،
// شماره‌های درشت انگلیسی روی کارت‌های گرد، و اثر انگشت خطی خاکستری که با ضربه روشن می‌شود.
@Composable
fun AppLockScreen(onUnlock: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    // اثر انگشت پیش‌فرض خاموش و خاکستری است؛ با یک ضربه روشن و قفل گوشی باز می‌شود.
    var biometricActive by remember { mutableStateOf(false) }
    val deviceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            onUnlock()
        } else {
            biometricActive = false
        }
    }

    fun confirmPin() {
        val prefs = ProState.prefs(context)
        // نسخه‌های قبلی رمز قفل و خزانه یکی بود؛ همان هم پذیرفته می‌شود.
        val saved = prefs.getString("app_lock_pin_hash", null)
            ?: prefs.getString("vault_pin_hash", "")
        if (pin.length >= 4 && saved == VaultCrypto.hashPin(pin)) {
            onUnlock()
        } else {
            toast(context, "رمز اشتباهه")
            pin = ""
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C1524), Color(0xFF0B1220))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // دایره خط‌چین قفل، بدون هیچ کادری دور بخش بالا.
            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dash = size.minDimension * 0.09f
                    drawCircle(
                        color = Color(0xFF22D3EE),
                        radius = size.minDimension / 2f - 3f,
                        style = Stroke(
                            width = size.minDimension * 0.028f,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(dash, dash * 0.75f)
                            )
                        )
                    )
                }
                Text(text = "🔒", fontSize = 34.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "اسنپ‌کپی قفله", fontFamily = Estedad, fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold, color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "رمز رو بزن یا روی اثر انگشت بزن",
                fontFamily = Estedad, fontSize = 15.sp, color = Color(0xFFCBD5E1)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val dotCount = maxOf(4, pin.length)
                repeat(dotCount) { index ->
                    Text(
                        text = if (index < pin.length) "●" else "○",
                        fontSize = 28.sp,
                        color = if (index < pin.length) Color(0xFF67E8F9)
                        else Color(0xFF2A4A5E)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            // صفحه‌کلید عددی خود برنامه با رقم‌های درشت انگلیسی، چپ‌به‌راست.
            val keyRows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("⌫", "0", "✓")
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                keyRows.forEach { rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowKeys.forEach { key ->
                            Box(
                                modifier = Modifier.weight(1f).height(68.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF164E63), Color(0xFF0B1220)
                                            ),
                                            center = Offset(60f, 40f), radius = 260f
                                        ),
                                        RoundedCornerShape(24.dp)
                                    )
                                    .border(2.dp, Color(0xFF22D3EE), RoundedCornerShape(24.dp))
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        when (key) {
                                            "⌫" -> pin = pin.dropLast(1)
                                            "✓" -> confirmPin()
                                            else -> if (pin.length < 8) pin += key
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key, fontFamily = Estedad, fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (key == "✓") Color(0xFF4ADE80) else Color.White
                                )
                            }
                        }
                    }
                }
            }
            }
            Spacer(modifier = Modifier.height(18.dp))
            // اثر انگشت خطی؛ خاکستری و خاموش تا وقتی رویش زده شود.
            Column(
                modifier = Modifier.clip(RoundedCornerShape(24.dp))
                    .clickable {
                        if (!biometricActive) {
                            biometricActive = true
                            try {
                                val keyguard = context.getSystemService(
                                    Context.KEYGUARD_SERVICE
                                ) as KeyguardManager
                                val intent = keyguard.createConfirmDeviceCredentialIntent(
                                    "باز کردن اسنپ‌کپی", "با قفل گوشی بازش کن"
                                )
                                if (intent != null) {
                                    deviceLauncher.launch(intent)
                                } else {
                                    biometricActive = false
                                    toast(context, "قفل گوشی فعال نیست")
                                }
                            } catch (e: Exception) {
                                biometricActive = false
                                toast(context, "قفل گوشی باز نشد")
                            }
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val fingerColor = if (biometricActive) Color(0xFF4ADE80)
                else Color(0xFF64748B)
                Canvas(modifier = Modifier.width(82.dp).height(98.dp)) {
                    val w = size.width
                    val h = size.height
                    val stroke = Stroke(width = w * 0.05f, cap = StrokeCap.Round)
                    // هر ردیف: فاصله از چپ، بالای قوس، پایین سمت چپ، پایین سمت راست.
                    val ridges = listOf(
                        floatArrayOf(0.05f, 0.04f, 0.48f, 0.62f),
                        floatArrayOf(0.19f, 0.16f, 0.62f, 0.78f),
                        floatArrayOf(0.33f, 0.30f, 0.76f, 0.92f),
                        floatArrayOf(0.435f, 0.42f, 0.86f, 0.98f)
                    )
                    ridges.forEach { ridge ->
                        val left = w * ridge[0]
                        val right = w - left
                        val top = h * ridge[1]
                        val centerY = top + (right - left) / 2f
                        val path = Path().apply {
                            moveTo(left, h * ridge[2])
                            lineTo(left, centerY)
                            arcTo(
                                rect = androidx.compose.ui.geometry.Rect(
                                    left, top, right, top + (right - left)
                                ),
                                startAngleDegrees = 180f,
                                sweepAngleDegrees = 180f,
                                forceMoveTo = false
                            )
                            lineTo(right, h * ridge[3])
                        }
                        drawPath(path = path, color = fingerColor, style = stroke)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (biometricActive) "انگشتت رو بذار" else "بزن روش تا روشن بشه",
                    fontFamily = Estedad, fontSize = 13.sp,
                    color = if (biometricActive) Color(0xFF4ADE80) else Color(0xFF94A3B8)
                )
            }
        }
    }
}
