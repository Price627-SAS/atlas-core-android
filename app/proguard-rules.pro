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

# v3.0.0 Apex Engine: Shizuku AIDL UserService and system components
-keep class com.atlascore.android.IAtlasShellService** { *; }
-keep class com.atlascore.android.core.system.AtlasShellUserService { *; }
-keep class com.atlascore.android.core.automation.** { *; }
-keep class com.atlascore.android.core.network.** { *; }
-keep class com.atlascore.android.ui.overlay.** { *; }

# v4.0.0 Apex Singularity: AI Agent, Store Catalog, Benchmarks, OEM Scanner
-keep class com.atlascore.android.core.ai.** { *; }
-keep class com.atlascore.android.core.data.** { *; }
-keep class com.atlascore.android.core.system.** { *; }
-keep class com.atlascore.android.core.security.KeystoreCrypto { *; }
-keep class com.atlascore.android.ui.theme.** { *; }
-keep class com.rosan.dhizuku.** { *; }
-dontwarn com.rosan.dhizuku.**
-keep class androidx.documentfile.** { *; }
-keepattributes Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontwarn com.google.mediapipe.**
-dontwarn org.tensorflow.**
