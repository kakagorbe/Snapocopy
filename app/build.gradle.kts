import java.io.File
import java.util.Properties
import java.net.URI
import java.security.MessageDigest
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}


// امضای انتشار از key.properties (کنار پروژه، بیرون از گیت) یا متغیرهای محیطی خوانده می‌شود.
// هیچ رمز یا کلیدی در کد نیست. اگر هیچ‌کدام نباشد، بیلد انتشار بدون امضا ساخته می‌شود
// تا R8 قابل تست باشد؛ نسخه نهایی فروشگاه حتماً باید با کلید انتشار امضا شود.
val keystorePropertiesFile = rootProject.file("key.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
fun signingValue(propertyName: String, envName: String): String? =
    keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envName)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "SNAPCOPY_STORE_FILE")
val releaseStorePassword = signingValue("storePassword", "SNAPCOPY_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "SNAPCOPY_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "SNAPCOPY_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.snapcopy.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.snapcopy.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // موتور هوش مصنوعی فقط برای گوشی‌های واقعی لازم است؛ حجم برنامه بی‌خود زیاد نمی‌شود.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // هر نوع گوشی فایل خودش را دانلود می‌کند تا حجم دانلود کمتر شود؛
    // نسخه universal هم برای وقتی ساخته می‌شود که نوع گوشی معلوم نیست.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                val store = File(releaseStoreFile!!)
                storeFile = if (store.isAbsolute) store else rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "SnapCopy: key.properties / SNAPCOPY_* env not set; " +
                        "release build will be UNSIGNED (test only, not for stores)."
                )
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// فونت فارسی استعداد هنگام بیلد دانلود و داخل برنامه گذاشته می‌شود،
// چون فایل فونت باینری است و در ریپو نگه داشته نمی‌شود.
abstract class DownloadFontsTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val fontDir = File(outputDir.get().asFile, "font")
        fontDir.mkdirs()
        val target = File(fontDir, "estedad_variable.ttf")
        if (!target.exists() || target.length() == 0L) {
            val url = "https://cdn.jsdelivr.net/gh/aminabedi68/Estedad@master/" +
                "fonts/variable/Estedad%5Bwght%5D.ttf"
            URI(url).toURL().openStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        File(fontDir, "estedad.xml").writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <font-family xmlns:android="http://schemas.android.com/apk/res/android">
                <font android:fontStyle="normal" android:fontWeight="400" android:font="@font/estedad_variable" android:fontVariationSettings="'wght' 400" />
                <font android:fontStyle="normal" android:fontWeight="500" android:font="@font/estedad_variable" android:fontVariationSettings="'wght' 500" />
                <font android:fontStyle="normal" android:fontWeight="700" android:font="@font/estedad_variable" android:fontVariationSettings="'wght' 700" />
            </font-family>
            """.trimIndent()
        )
    }
}

val downloadFonts by tasks.registering(DownloadFontsTask::class) {
    outputDir.set(layout.buildDirectory.dir("generated/res/fonts"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(
            downloadFonts,
            DownloadFontsTask::outputDir
        )
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    debugImplementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // خواندن متن اسکرین‌شات روی خود گوشی، بدون اینترنت
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // خواندن متن فارسی روی خود گوشی
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    // اجرای مدل هوش مصنوعی فارسی PaddleOCR روی خود گوشی، بدون اینترنت
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.21.1")
}

// دادهٔ زبان فارسی هنگام بیلد دانلود و داخل برنامه گذاشته می‌شود.
abstract class DownloadTessdataTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val dir = File(outputDir.get().asFile, "tessdata")
        dir.mkdirs()
        listOf("fas", "eng").forEach { lang ->
            val target = File(dir, lang + ".traineddata")
            if (!target.exists() || target.length() == 0L) {
                val url = "https://cdn.jsdelivr.net/gh/tesseract-ocr/tessdata_fast@main/" + lang + ".traineddata"
                URI(url).toURL().openStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }
}

val downloadTessdata by tasks.registering(DownloadTessdataTask::class) {
    outputDir.set(layout.buildDirectory.dir("generated/assets/tessdata"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            downloadTessdata,
            DownloadTessdataTask::outputDir
        )
    }
}

// مدل‌های هوش مصنوعی فارسی PaddleOCR هنگام بیلد دانلود و داخل برنامه گذاشته می‌شوند،
// چون باینری‌اند و در ریپو نگه داشته نمی‌شوند. هش هر فایل بررسی می‌شود تا مدل خراب وارد نشود.
abstract class DownloadPaddleTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val dir = File(outputDir.get().asFile, "paddle")
        dir.mkdirs()
        val base = "https://huggingface.co/vladadu/pp-ocrv5-arabic-mobile-onnx/resolve/main/"
        val files = listOf(
            Triple(
                "PP-OCRv5_mobile_det.onnx", "det.onnx",
                "c8d9b07063420ce5365c74e42532de48238feeeedcdb7a330b195708bc38a93f"
            ),
            Triple(
                "arabic_PP-OCRv5_mobile_rec.onnx", "rec.onnx",
                "4e2f4ae42104e1b272463966c56ddafa3c6ad98ce9d8c7ed765ce66666ea13e1"
            ),
            Triple(
                "arabic_PP-OCRv5_mobile_rec_dict.txt", "dict.txt",
                "7f92f7dbb9b75a4787a83bfb4f6d14a8ab515525130c9d40a9036f61cf6999e9"
            )
        )
        files.forEach { (remote, local, sha) ->
            val target = File(dir, local)
            if (!target.exists() || target.length() == 0L) {
                URI(base + remote).toURL().openStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            target.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val actual = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
            if (actual != sha) {
                target.delete()
                throw org.gradle.api.GradleException("Paddle model hash mismatch: " + local)
            }
        }
    }
}

val downloadPaddle by tasks.registering(DownloadPaddleTask::class) {
    outputDir.set(layout.buildDirectory.dir("generated/assets/paddle"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            downloadPaddle,
            DownloadPaddleTask::outputDir
        )
    }
}
