# Tauri/Android glue and the Rust <-> Kotlin media bridge are reached by name from JNI and from
# the manifest, so R8 must not rename or remove any of it.
-keep class com.limusic.desktop.** { *; }
-keepclasseswithmembers class * {
    native <methods>;
}
-keep class android.support.v4.media.** { *; }
-keep class androidx.media.** { *; }
-keepattributes *Annotation*

# Tauri's webview/plugin bridge is also reflective.
-keep class app.tauri.** { *; }
-dontwarn app.tauri.**
