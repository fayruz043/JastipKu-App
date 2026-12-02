# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers and source filenames for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations & generics for Firestore, Moshi, and Retrofit
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Domain models & Firestore DTOs deserialized via reflection (e.g. toObject)
-keep class com.jastipresu.domain.model.** { *; }
-keep class com.jastipresu.data.repository.JastiperLiveLocation { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.Exclude *;
}

# Firebase & Google Play Services warnings
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Moshi & Retrofit / OkHttp
-keepclassmembers,allowobfuscation class * {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.JsonClass <init>(...);
}
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**

# MapLibre Native SDK & JNI bindings
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**

# Stream WebRTC Native SDK & JNI bindings
-keep class org.webrtc.** { *; }
-keep class io.getstream.webrtc.** { *; }
-dontwarn org.webrtc.**
-dontwarn io.getstream.webrtc.**

# Coil image loader
-dontwarn coil.**

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**

