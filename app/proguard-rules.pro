# Keep rules for Atlas Core (R8 release builds)

# Preserve Shizuku reflection access (Shizuku.newProcess)
-keep class rikka.shizuku.** { *; }
-keepclassmembers class rikka.shizuku.Shizuku {
    private static *** newProcess(...);
}

# Preserve kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.atlascore.android.core.model.**$$serializer { *; }
-keepclassmembers class com.atlascore.android.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.atlascore.android.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.atlascore.android.core.model.** { *; }
-keepclassmembers class android.os.SystemProperties {
    public static java.lang.String get(java.lang.String, java.lang.String);
}
