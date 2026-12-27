# Budget Circles ProGuard rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.budgetcircles.app.model.**$$serializer { *; }
-keepclassmembers class com.budgetcircles.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.budgetcircles.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
