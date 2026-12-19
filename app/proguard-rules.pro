# SnapCopy release (R8) rules.
# App code itself is obfuscated; only native/JNI-facing libraries are kept,
# because their Java/Kotlin class and method names are looked up from native code.

# Native methods anywhere
-keepclasseswithmembernames class * {
    native <methods>;
}

# ONNX Runtime (PaddleOCR) - JNI
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Tesseract4Android - JNI
-keep class com.googlecode.tesseract.** { *; }
-keep class com.googlecode.leptonica.** { *; }
-keep class cz.adaptech.tesseract4android.** { *; }
-dontwarn com.googlecode.tesseract.**
-dontwarn com.googlecode.leptonica.**

# ML Kit text recognition - bundled model / native bridge
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text.** { *; }
-dontwarn com.google.mlkit.**

# Keep Android entry points referenced from the manifest by name
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# Source file / line numbers for crash reports, without revealing original names
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
