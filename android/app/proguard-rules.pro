# Capacitor WebView & JS bridge rules
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firebase & Google Play Services Auth
-keep class io.capawesome.capacitorjs.plugins.firebase.authentication.** { *; }
-dontwarn com.google.errorprone.annotations.**
