# Add project specific ProGuard rules here.
# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class in.cloudignite.placeverify.**$$serializer { *; }
-keepclassmembers class in.cloudignite.placeverify.** {
    *** Companion;
}
-keepclasseswithmembers class in.cloudignite.placeverify.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Firestore DTOs and Domain Models
-keep class in.cloudignite.placeverify.data.model.** { *; }
-keep class in.cloudignite.placeverify.domain.model.** { *; }

# Keep Firebase classes
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
