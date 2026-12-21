# Enterprise Proguard Matrix for jFindMe
# 🚀 R8 Obfuscation & Shrinking Enabled; Preserve Android Entrypoints & Serialization Models
-repackageclasses 'o'

# Keep only Android Components, Reflection Models, and Explicit @Keep Entrypoints (allow R8 to obfuscate internal logic)
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.app.job.JobService
-keep public class * extends androidx.work.ListenableWorker
-keepclassmembers class * {
    @androidx.annotation.Keep *;
    @android.webkit.JavascriptInterface <methods>;
}

# Firebase Integrity Handshake
-keep class com.google.firebase.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.database.** { *; }
-dontwarn com.google.firebase.**

# Google Play Services Matrix
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Butterfly Angel Loader (Lottie)
-keep class com.airbnb.lottie.** { *; }

# Chaquopy Python Bridge (if utilized)
-keep class com.chaquo.python.** { *; }

# AndroidX Security & Identity
-keep class androidx.security.crypto.** { *; }

# Native Serialization Attributes
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keepattributes SourceFile, LineNumberTable

# Prevent obfuscation of field names used in Firebase Database mapping
-keepclassmembers class * {
  @com.google.firebase.database.IgnoreExtraProperties *;
  @com.google.firebase.database.PropertyName *;
}

# General Reflection Preservation
-keepclassmembernames class * {
    fun *(...);
    var *;
}

# Hardened Firebase & Telemetry Model Keep Rules
-keep class com.jdroidx.jfindme.data.model.** { *; }
-keepclassmembers class com.jdroidx.jfindme.data.model.** {
    <fields>;
    <methods>;
}

# Keep SystemLogger completely intact for dynamic logging & reflection
-keep class com.jdroidx.jfindme.utils.SystemLogger { *; }

# ZXing Barcode & QR Scanner Engine
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.journeyapps.barcodescanner.**
-dontwarn com.google.zxing.**

# AndroidX WorkManager & Coroutines
-keep class androidx.work.** { *; }
-keep class kotlinx.coroutines.** { *; }