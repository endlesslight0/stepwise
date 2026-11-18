# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers class com.uptimeprep.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.uptimeprep.app.**$$serializer { *; }

# anthropic-java SDK: Jackson + kotlin-reflect rely on reflection over SDK model classes.
-keep class com.anthropic.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.** { *; }
# Optional annotations / JDK-only reflection referenced by Jackson and the SDK's
# class-based JSON-schema generator (unused here: the coach passes schemas by hand).
-dontwarn com.google.auto.value.AutoValue
-dontwarn java.beans.ConstructorProperties
-dontwarn java.beans.Transient
-dontwarn java.lang.reflect.AnnotatedParameterizedType
-dontwarn java.lang.reflect.AnnotatedType
