# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers class com.uptimeprep.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.uptimeprep.app.**$$serializer { *; }

# anthropic-java ships its own R8 rules (META-INF/proguard/anthropic-java-core.pro) that keep
# exactly what Jackson and Kotlin reflection need, so the SDK is shrunk rather than kept whole.
# MinifiedCoachTest (connectedMinifiedAndroidTest) checks a streamed reply still parses.
# Optional annotations / JDK-only reflection referenced by Jackson and the SDK's
# class-based JSON-schema generator (unused here: the coach passes schemas by hand).
-dontwarn com.google.auto.value.AutoValue
-dontwarn java.beans.ConstructorProperties
-dontwarn java.beans.Transient
-dontwarn java.lang.reflect.AnnotatedParameterizedType
-dontwarn java.lang.reflect.AnnotatedType
