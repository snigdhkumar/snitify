# Snitify Release R8 / ProGuard Rules

# Preserve line numbers and source file names for readable crash logs
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# WebView @JavascriptInterface bridges (CipherWebView / PoTokenWebView)
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.snitrix.snitify.utils.cipher.** { *; }

# Keep Services & Application entrypoints
-keep class com.snitrix.snitify.SnitrixApplication { *; }
-keep class com.snitrix.snitify.MainActivity { *; }
-keep class com.snitrix.snitify.playback.PlaybackService { *; }
-keep class com.snitrix.snitify.playback.DownloadService { *; }

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.snitrix.snitify.**$$serializer { *; }
-keep,includedescriptorclasses class com.metrolist.innertube.**$$serializer { *; }
-keepclassmembers class com.snitrix.snitify.** {
    *** Companion;
}
-keepclassmembers class com.metrolist.innertube.** {
    *** Companion;
}
-keepclasseswithmembers class com.snitrix.snitify.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.metrolist.innertube.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Data models & DB DTOs
-keep class com.snitrix.snitify.data.model.** { *; }
-keep class com.snitrix.snitify.data.db.** { *; }

# InnerTube / Ktor / OkHttp / Brotli / NewPipe Extractor
-keep class com.metrolist.innertube.** { *; }
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn org.brotli.**
-dontwarn org.mozilla.javascript.**
-dontwarn org.schabi.newpipe.**
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Kyant0/backdrop & Android RuntimeShader
-keep class com.snitrix.snitify.ui.component.backdrop.** { *; }
-dontwarn android.graphics.RuntimeShader

# Coil & Timber
-dontwarn coil.**
-dontwarn timber.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Supabase, Credential Manager, Google ID, WorkManager & Room
-keep class com.snitrix.snitify.data.sync.** { *; }
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class io.github.jan.supabase.** { *; }
-dontwarn io.github.jan.supabase.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**
