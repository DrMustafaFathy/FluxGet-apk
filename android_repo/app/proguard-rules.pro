-keep class com.fluxget.manager.** { *; }
-keepattributes SourceFile,LineNumberTable
-keep class android.webkit.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep public class com.caverock.androidsvg.** { *; }
-keep class com.google.flatbuffers.** { *; }
-dontwarn com.google.flatbuffers.**
-dontwarn pl.droidsonroids.gif.**

# youtubedl-android & ffmpeg
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-keep class com.yausername.youtubedl_common.** { *; }
-keep class io.github.junkfood02.youtubedl_android.** { *; }
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.* <fields>;
    @com.fasterxml.jackson.annotation.* <methods>;
}
-keepattributes Signature, InnerClasses, EnclosingMethod
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.compress.**
-dontwarn org.apache.commons.io.**

# libtorrent4j
-keep class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**
