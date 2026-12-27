# Budget Circles ProGuard / R8 rules
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

# Preserve kotlinx.serialization generated serializers & companion objects
-keep,includedescriptorclasses class com.budgetcircles.app.model.**$$serializer { *; }
-keepclassmembers class com.budgetcircles.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.budgetcircles.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.budgetcircles.app.model.** { *; }
