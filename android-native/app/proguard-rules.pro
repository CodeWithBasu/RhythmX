# Keep kotlinx.serialization serializers & Firebase/OkHttp models intact on release builds
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.rhythmx.app.model.**$$serializer { *; }
-keepclassmembers class com.rhythmx.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.rhythmx.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn okhttp3.**
-dontwarn okio.**
