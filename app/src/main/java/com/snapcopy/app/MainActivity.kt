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
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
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
 * برنامه باز می‌شود و چهار دسترسی حیاتی را می‌گیرد:
 * خواندن گالری، نمایش روی سایر برنامه‌ها، اعلان‌ها و اجرای بدون محدودیت در پس‌زمینه.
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

private data class PermissionItem(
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

    val items = remember(tick) {
        listOf(
            PermissionItem(
                title = "دسترسی به گالری",
                description = "برای خواندن اسکرین‌شات‌ها و دسته‌بندی خودکار آن‌ها لازم است.",
                granted = hasGalleryPermission(context),
                onRequest = { permissionLauncher.launch(galleryPermissionName()) }
            ),
            PermissionItem(
                title = "نمایش روی سایر برنامه‌ها",
                description = "برای منوی شناور لبهٔ صفحه و دستگیرهٔ همیشه آماده لازم است تا بدون باز کردن برنامه، شماره کارت‌ها را ببینید.",
                granted = Settings.canDrawOverlays(context),
                onRequest = { openOverlaySettings(context) }
            ),
            PermissionItem(
                title = "اعلان‌ها",
                description = "برای نوتیفیکیشن سریع پین‌شده و یادآور هوشمند لازم است.",
                granted = hasNotificationPermission(context),
                onRequest = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            ),
            PermissionItem(
                title = "اجرای بدون محدودیت در پس‌زمینه",
                description = "تا سرویس شکار اسکرین‌شات توسط سیستم بسته نشود و همیشه آماده بماند.",
                granted = isIgnoringBatteryOptimizations(context),
                onRequest = { openBatterySettings(context) }
            )
        )
    }

    val allGranted = items.all { it.granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "اسنپ‌کپی",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "مرتب‌ساز هوشمند اسکرین‌شات‌ها",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "فاز اول: اسکلت و مجوزها. این چهار دسترسی را فعال کنید تا برنامه آمادهٔ شکار اسکرین‌شات شود.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
        )
        Spacer(modifier = Modifier.height(4.dp))

        items.forEach { item ->
            PermissionCard(item)
        }

        if (allGranted) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Text(
                    text = "همهٔ مجوزها آماده است؛ فاز اول کامل شد. قدم بعدی سرویس تشخیص اسکرین‌شات است.",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionCard(item: PermissionItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (item.granted) "فعال است" else "هنوز فعال نشده",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.granted) Color(0xFF15803D) else Color(0xFFB45309)
                )
            }
            Text(
                text = item.description,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            if (!item.granted) {
                Button(onClick = item.onRequest) {
                    Text(text = "فعال کردن")
                }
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
