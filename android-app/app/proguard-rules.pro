# Keep Kotlin metadata, annotations, and JavascriptInterface for WebView JSBridge
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, JavascriptInterface
-dontnote kotlinx.serialization.AnnotationsKt

# Keep Android WebView JavascriptInterface methods intact under R8
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# kotlinx.serialization runtime & generated serializers
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hookbell.app.data.** { *; }
-keepclassmembers class com.hookbell.app.data.** { *; }
-keep,includedescriptorclasses class com.hookbell.app.service.** { *; }
-keepclassmembers class com.hookbell.app.service.** { *; }
-keep,includedescriptorclasses class com.hookbell.app.**$$serializer { *; }

# Keep OkHttp / Okio optional platform integrations without warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# Keep @Keep annotated members
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}
