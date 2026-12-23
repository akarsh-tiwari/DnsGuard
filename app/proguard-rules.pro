# DnsGuard v1.0.0 — R8 / ProGuard Keep Rules
# Preserves JNI, Rust FFI callbacks, Android VpnService, LiteRT/TFLite, Flutter & Java helpers.

-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses

# Preserve native JNI methods across all classes
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Preserve DnsGuard Android & Java helper classes + public bridge APIs
-keep class com.dnsguard.app.** { *; }
-keep class com.example.vpn.** { *; }
-keep class com.example.nativebridge.** { *; }
-keep class com.example.helpers.** { *; }
-keep class com.example.engine.** { *; }

# Android VpnService & Foreground Service
-keep public class * extends android.net.VpnService {
    public <init>();
    public *;
}

# Flutter embedding & plugin channels
-keep class io.flutter.app.** { *; }
-keep class io.flutter.plugin.** { *; }
-keep class io.flutter.util.** { *; }
-keep class io.flutter.view.** { *; }
-keep class io.flutter.** { *; }
-keep class io.flutter.plugins.** { *; }
-dontwarn io.flutter.embedding.**

# LiteRT / TensorFlow Lite native interpreter hooks
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn org.tensorflow.lite.**
-dontwarn com.google.ai.edge.litert.**

# JSON / Gson / Serialization models
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keep class com.google.gson.** { *; }
-keep class com.dnsguard.app.models.** { *; }
-keep class com.example.model.** { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# OkHttp / Conscrypt
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
