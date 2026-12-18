import java.io.File
import java.net.URI
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.snapcopy.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.snapcopy.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // خواندن متن اسکرین‌شات روی خود گوشی، بدون اینترنت
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // خواندن متن فارسی روی خود گوشی
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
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
                val url = "https://cdn.jsdelivr.net/gh/tesseract-ocr/tessdata_best@main/" + lang + ".traineddata"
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
