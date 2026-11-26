# Keep Kotlin metadata & annotations for serialization
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx.serialization runtime & generated serializers
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hookbell.app.data.** { *; }
-keepclassmembers class com.hookbell.app.data.** { *; }
-keep,includedescriptorclasses class com.hookbell.app.**$$serializer { *; }

# Keep OkHttp / Okio optional platform integrations without warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# Keep AndroidX / Compose / Coroutines internals cleanly
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}
