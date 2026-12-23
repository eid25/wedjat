# Keep Android entry points and GeckoView native/JNI bridges intact under R8.
-keep class com.eid.wedjat.WedjatApp { *; }
-keep class com.eid.wedjat.MainActivity { *; }
-keep class com.eid.wedjat.engine.DownloadService { *; }

# Mozilla GeckoView relies on JNI and reflection across its public and internal classes.
-keep class org.mozilla.gecko.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.geckoview.**

# ML Kit on-device translation dynamic model loaders.
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Kotlin coroutines and reflection-safe enums.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
