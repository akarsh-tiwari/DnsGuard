# DnsGuard v1.0.0 — R8 / ProGuard Release Keep Rules
-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses

# Native JNI & Rust FFI bindings
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.dnsguard.app.NativeEngineBridge { *; }
-keep class com.dnsguard.app.DnsGuardChannelBridge { *; }

# Android VpnService & Foreground Service
-keep public class com.dnsguard.app.DnsGuardVpnService extends android.net.VpnService {
    public <init>();
    public *;
}

# Java Helpers called from Kotlin & MethodChannel
-keep class com.dnsguard.app.SimTelephonyHelper { *; }
-keep class com.dnsguard.app.SimTelephonyHelper$* { *; }
-keep class com.dnsguard.app.PacketPriorityQueueHelper { *; }
-keep class com.dnsguard.app.EncryptedBackupHelper { *; }
-keep class com.dnsguard.app.PublicIpChecker { *; }

# Flutter Engine & Plugins
-keep class io.flutter.app.** { *; }
-keep class io.flutter.plugin.** { *; }
-keep class io.flutter.util.** { *; }
-keep class io.flutter.view.** { *; }
-keep class io.flutter.** { *; }
-keep class io.flutter.plugins.** { *; }
-dontwarn io.flutter.embedding.**

# LiteRT / TensorFlow Lite
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn org.tensorflow.lite.**
-dontwarn com.google.ai.edge.litert.**

# JSON / Gson Serialization
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keep class com.google.gson.** { *; }
-keep class com.dnsguard.app.models.** { *; }

# OkHttp & Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn kotlinx.coroutines.**
