# Preserve crash stack-trace filenames/line numbers & annotations for Play Console deobfuscation
-keepattributes *Annotation*,InnerClasses,Signature,SourceFile,LineNumberTable

-dontnote kotlinx.serialization.SerializationKt

# Keep kotlinx.serialization serializers across both model & data network DTO packages
-keep,includedescriptorclasses class com.rhythmx.app.model.**$$serializer { *; }
-keepclassmembers class com.rhythmx.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.rhythmx.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.rhythmx.app.data.**$$serializer { *; }
-keepclassmembers class com.rhythmx.app.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.rhythmx.app.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep WorkManager workers, receivers & Media3 components
-keep class com.rhythmx.app.notifications.** { *; }
-keep class com.rhythmx.app.audio.PlaybackService { *; }
-keep class com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor { *; }

-dontwarn okhttp3.**
-dontwarn okio.**
