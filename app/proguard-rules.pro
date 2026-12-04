# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.aura.director.data.**$$serializer { *; }
-keepclassmembers class com.aura.director.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.aura.director.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
