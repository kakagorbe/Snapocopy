package com.snapcopy.app.pro

import android.app.DatePickerDialog
import android.app.KeyguardManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.snapcopy.app.data.RecordsDb
import com.snapcopy.app.ui.theme.Estedad
import java.util.Calendar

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
    ProFeature("autodelete", "🧹", "حذف خودکار", "گالری تمیز", "تنظیمات"),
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
fun ProScreen(
    records: List<RecordsDb.Record>,
    onClose: () -> Unit,
    onChanged: () -> Unit,
    onApplyFilter: (String, String) -> Unit
) {
    val context = LocalContext.current
    var pro by remember { mutableStateOf(ProState.isPro(context)) }
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier.fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF164E63), Color(0xFF0B1220)),
                    center = Offset(900f, 0f), radius = 1400f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "اشتراک پرو", fontFamily = Estedad, fontSize = 24.sp,
                        fontWeight = FontWeight.Bold, color = Color.White
                    )
                    Text(
                        text = "همه امکانات کامل اسنپ‌کپی", fontFamily = Estedad,
                        fontSize = 13.sp, color = Color(0xFFCBD5E1)
                    )
                }
                Box(
                    modifier = Modifier.size(54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0xFFFACC15),
                            radius = size.minDimension / 2f - 2.dp.toPx(),
                            style = Stroke(
                                width = 1.8.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(8f, 7f))
                            )
                        )
                    }
                    Text(text = "◆", fontSize = 28.sp, color = Color(0xFFFACC15))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (pro) "● پرو فعاله" else "○ پرو فعال نیست؛ محو اطلاعات روزی ۲ بار رایگانه",
                fontFamily = Estedad, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (pro) Color(0xFF4ADE80) else Color(0xFFFBBF24)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "هر قابلیت تو جای درست خودش تو برنامه‌ست؛ اینجا فقط معرفی و فعال‌سازیه.",
                fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8)
            )
            Spacer(modifier = Modifier.height(14.dp))

            proFeatures.chunked(2).forEach { rowFeatures ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowFeatures.forEach { feature ->
                        Column(
                            modifier = Modifier.weight(1f)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0x3322D3EE), Color(0x1F22C55E))
                                    ),
                                    RoundedCornerShape(17.dp)
                                )
                                .border(1.dp, Color(0xFF0E7490), RoundedCornerShape(17.dp))
                                .clip(RoundedCornerShape(17.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = feature.icon + " " + feature.title,
                                fontFamily = Estedad, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold, color = Color.White,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = feature.subtitle, fontFamily = Estedad,
                                fontSize = 12.sp, color = Color(0xFFCBD5E1), maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = (if (pro || feature.id == "redact") "◆ " else "🔒 ") +
                                    feature.location,
                                fontFamily = Estedad, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (pro || feature.id == "redact") {
                                    Color(0xFFFACC15)
                                } else Color(0xFF94A3B8),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (rowFeatures.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (!pro) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProButton("فعال کردن پرو") {
                        // فعال‌سازی آزمایشی تا فاز هشتم و لایسنس واقعی؛
                        // قیمت: ماهانه ۴۹٬۰۰۰ تومان، مادام‌العمر ۱۹۹٬۰۰۰ تومان.
                        ProState.setPro(context, true)
                        pro = true
                        toast(context, "پرو فعال شد ◆")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ماهانه ۴۹٬۰۰۰ تومان · مادام‌العمر ۱۹۹٬۰۰۰ تومان",
                    fontFamily = Estedad, fontSize = 12.5.sp, color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)
            ) {
                Text(text = "بستن", fontFamily = Estedad, color = Color(0xFF94A3B8))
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
    onApplyFilter: (String, String) -> Unit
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
        "autodelete" -> AutoDeletePanel()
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
private fun ExportPanel(records: List<RecordsDb.Record>) {
    val context = LocalContext.current
    PanelTitle("📄 Excel و PDF")
    Text(
        text = "همه رکوردها مرتب خروجی گرفته و تو دانلودها ذخیره می‌شن.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProButton("خروجی Excel") {
            val uri = ProEngine.exportExcel(context, records)
            if (uri != null) {
                toast(context, "Excel ذخیره شد")
                ProEngine.shareFile(
                    context, uri,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                )
            } else toast(context, "خروجی Excel نشد")
        }
        ProButton("خروجی PDF") {
            val uri = ProEngine.exportPdf(context, records)
            if (uri != null) {
                toast(context, "PDF ذخیره شد")
                ProEngine.shareFile(context, uri, "application/pdf")
            } else toast(context, "خروجی PDF نشد")
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
    ProButton("فقط رسیدها", primary = false) {
        val receipts = records.filter { it.category == "رسید بانکی" }
        if (receipts.isEmpty()) {
            toast(context, "هنوز رسیدی نیست")
            return@ProButton
        }
        val uri = ProEngine.exportExcel(context, receipts)
        if (uri != null) {
            toast(context, "Excel رسیدها ذخیره شد")
            ProEngine.shareFile(
                context, uri,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            )
        } else toast(context, "خروجی نشد")
    }
}

@Composable
private fun RedactPanel(pro: Boolean, initialImageUri: String? = null) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var boxes by remember { mutableStateOf<List<RectF>>(emptyList()) }
    var current by remember { mutableStateOf<RectF?>(null) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                // اول اندازه خوانده و نمونه‌برداری می‌شود تا عکس بزرگ گوشی را خفه نکند.
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1600 ||
                    bounds.outHeight / (sample * 2) >= 1600
                ) {
                    sample *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val loaded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                if (loaded != null) {
                    val maxSide = 1600
                    val scale = maxOf(loaded.width, loaded.height).toFloat() / maxSide
                    bitmap = if (scale > 1f) {
                        Bitmap.createScaledBitmap(
                            loaded,
                            (loaded.width / scale).toInt(),
                            (loaded.height / scale).toInt(),
                            true
                        )
                    } else loaded
                    boxes = emptyList()
                } else {
                    toast(context, "عکس خوانده نشد")
                }
            } catch (e: Exception) {
                toast(context, "عکس خوانده نشد")
            }
        }
    }
    LaunchedEffect(initialImageUri) {
        if (!initialImageUri.isNullOrBlank() && bitmap == null) {
            try {
                val uri = Uri.parse(initialImageUri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1600 ||
                    bounds.outHeight / (sample * 2) >= 1600
                ) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val loaded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                if (loaded != null) {
                    val scale = maxOf(loaded.width, loaded.height).toFloat() / 1600f
                    bitmap = if (scale > 1f) Bitmap.createScaledBitmap(
                        loaded, (loaded.width / scale).toInt(),
                        (loaded.height / scale).toInt(), true
                    ) else loaded
                    boxes = emptyList()
                }
            } catch (e: Exception) {
                toast(context, "عکس رکورد خوانده نشد؛ خودت انتخابش کن")
            }
        }
    }
    PanelTitle("🫥 محو اطلاعات")
    Text(
        text = if (pro) "عکس رو انتخاب کن و روی بخش حساس بکش تا محو بشه."
        else "رایگان روزی ۲ بار؛ پرو نامحدود. عکس رو انتخاب کن و روی بخش حساس بکش.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(12.dp))
    ProButton("انتخاب عکس") { picker.launch("image/*") }
    val bmp = bitmap
    if (bmp != null) {
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier.fillMaxWidth()
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color(0x4D67E8F9), RoundedCornerShape(18.dp))
                .pointerInput(bmp) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val x = (offset.x / size.width).coerceIn(0f, 1f)
                            val y = (offset.y / size.height).coerceIn(0f, 1f)
                            current = RectF(x, y, x, y)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val start = current ?: return@detectDragGestures
                            val x = (change.position.x / size.width).coerceIn(0f, 1f)
                            val y = (change.position.y / size.height).coerceIn(0f, 1f)
                            current = RectF(start.left, start.top, x, y)
                        },
                        onDragEnd = {
                            current?.let { box ->
                                val normalized = RectF(
                                    minOf(box.left, box.right), minOf(box.top, box.bottom),
                                    maxOf(box.left, box.right), maxOf(box.top, box.bottom)
                                )
                                if (normalized.width() > 0.02f && normalized.height() > 0.01f) {
                                    boxes = boxes + normalized
                                }
                            }
                            current = null
                        },
                        onDragCancel = { current = null }
                    )
                }
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxWidth().height(360.dp)
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(360.dp)) {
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
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProButton("محو و ذخیره") {
                if (boxes.isEmpty()) {
                    toast(context, "اول روی بخش حساس بکش")
                    return@ProButton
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
                    return@ProButton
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
            ProButton("پاک کردن انتخاب", primary = false) { boxes = emptyList() }
        }
    }
}

private fun faDigits(text: String): String {
    val digits = "۰۱۲۳۴۵۶۷۸۹"
    return text.map { ch -> if (ch in '0'..'9') digits[ch - '0'] else ch }
        .joinToString("")
}

// متن خوانای وقت یادآور: امروز/فردا ساعت …، وگرنه تاریخ و ساعت کامل.
private fun reminderWhenText(atMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = atMillis }
    val time = "%02d:%02d".format(
        cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
    )
    val startOfDay = { c: Calendar ->
        Calendar.getInstance().apply {
            timeInMillis = c.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    // گرد کردن برای روزهایی که ساعت رسمی جابه‌جا می‌شود.
    val dayDiff = Math.round(
        (startOfDay(cal) - startOfDay(Calendar.getInstance())) /
            (24 * 3600_000.0)
    )
    val date = "%04d/%02d/%02d".format(
        cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
    return faDigits(
        when (dayDiff) {
            0L -> "امروز ساعت $time"
            1L -> "فردا ساعت $time"
            else -> "$date ساعت $time"
        }
    )
}

// انتخاب تاریخ و ساعت دلخواه با تقویم و ساعت خود گوشی؛ اول تاریخ، بعد ساعت.
private fun showCustomReminderPicker(
    context: Context,
    record: RecordsDb.Record,
    onChanged: () -> Unit
) {
    val now = System.currentTimeMillis()
    // شروع انتخاب از یادآور فعال فعلی، وگرنه یک ساعت دیگر.
    val initial = Calendar.getInstance().apply {
        timeInMillis = if (record.reminder > now) record.reminder else now + 3600_000L
    }
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val chosen = Calendar.getInstance().apply {
                        clear()
                        set(year, month, day, hour, minute, 0)
                    }
                    if (chosen.timeInMillis <= System.currentTimeMillis()) {
                        toast(context, "این وقت گذشته؛ یه وقت آینده انتخاب کن ⏰")
                    } else {
                        ProEngine.scheduleReminder(
                            context, record, chosen.timeInMillis
                        )
                        toast(
                            context,
                            "یادآور گذاشته شد ⏰ " +
                                reminderWhenText(chosen.timeInMillis)
                        )
                        onChanged()
                    }
                },
                initial.get(Calendar.HOUR_OF_DAY),
                initial.get(Calendar.MINUTE),
                true
            ).show()
        },
        initial.get(Calendar.YEAR),
        initial.get(Calendar.MONTH),
        initial.get(Calendar.DAY_OF_MONTH)
    ).apply {
        // تاریخ‌های گذشته اصلاً انتخاب نمی‌شوند.
        datePicker.minDate = startOfToday
    }.show()
}

@Composable
private fun ReminderPanel(records: List<RecordsDb.Record>, onChanged: () -> Unit, focusValue: String? = null) {
    val context = LocalContext.current
    PanelTitle("◷ یادآور")
    if (records.isEmpty()) {
        Text(text = "هنوز رکوردی نیست", fontFamily = Estedad, color = Color(0xFFCBD5E1))
    }
    records.filter { focusValue == null || it.value == focusValue }.take(8).forEach { record ->
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            RecordLine(record)
            if (record.reminder > System.currentTimeMillis()) {
                Text(
                    text = "⏰ یادآور فعاله · " + reminderWhenText(record.reminder),
                    fontFamily = Estedad, fontSize = 12.sp, color = Color(0xFF4ADE80)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ProChip("۱ ساعت دیگه", false) {
                    ProEngine.scheduleReminder(
                        context, record, System.currentTimeMillis() + 3600_000L
                    )
                    toast(context, "یادآور گذاشته شد ⏰")
                    onChanged()
                }
                ProChip("فردا همین وقت", false) {
                    ProEngine.scheduleReminder(
                        context, record, System.currentTimeMillis() + 24 * 3600_000L
                    )
                    toast(context, "یادآور گذاشته شد ⏰")
                    onChanged()
                }
                ProChip("📅 تاریخ و ساعت دلخواه", false) {
                    showCustomReminderPicker(context, record, onChanged)
                }
                if (record.reminder > 0) {
                    ProChip("لغو", false) {
                        ProEngine.cancelReminder(context, record)
                        toast(context, "یادآور لغو شد")
                        onChanged()
                    }
                }
            }
        }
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
    PanelTitle("💾 پشتیبان‌گیری")
    Text(
        text = "از همه رکوردها و تنظیمات پرو یه فایل امن ساخته می‌شه؛ هر وقت خواستی برگردونش.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProButton("ساختن پشتیبان") {
            val uri = ProEngine.saveBackup(context, records)
            if (uri != null) {
                toast(context, "پشتیبان ذخیره شد")
                ProEngine.shareFile(context, uri, "application/json")
            } else toast(context, "پشتیبان نشد")
        }
        ProButton("برگرداندن", primary = false) {
            importer.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
    }
}

@Composable
private fun AutoDeletePanel() {
    val context = LocalContext.current
    val prefs = remember { ProState.prefs(context) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("pro_autodelete", false)) }
    var hours by remember { mutableStateOf(prefs.getInt("pro_autodelete_hours", 1)) }
    PanelTitle("🧹 حذف خودکار")
    Text(
        text = "اسکرین‌شات اصلی بعد از شکار، خودکار از گالری پاک می‌شه تا گالری تمیز بمونه. رکوردش تو اسنپ‌کپی می‌مونه.",
        fontFamily = Estedad, fontSize = 13.sp, color = Color(0xFFCBD5E1)
    )
    Spacer(modifier = Modifier.height(14.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        ProChip(if (enabled) "● روشنه" else "○ خاموشه", enabled) {
            enabled = !enabled
            prefs.edit().putBoolean("pro_autodelete", enabled).apply()
            toast(context, if (enabled) "حذف خودکار روشن شد" else "حذف خودکار خاموش شد")
        }
        listOf(1, 6, 24).forEach { value ->
            ProChip(
                ProEngine.faDigits(value.toString()) + " ساعت",
                hours == value
            ) {
                hours = value
                prefs.edit().putInt("pro_autodelete_hours", value).apply()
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
