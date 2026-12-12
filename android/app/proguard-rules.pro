# Keep Kotlin serialization generated serializers and companion objects
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.buttonsquared.workoutlog.**$$serializer { *; }
-keepclassmembers class com.buttonsquared.workoutlog.** {
    *** Companion;
}
-keepclasseswithmembers class com.buttonsquared.workoutlog.** {
    kotlinx.serialization.KSerializer serializer(...);
}
