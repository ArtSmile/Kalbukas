# kotlinx.serialization: keep generated serializers of content DTOs.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.kalbukas.data.content.dto.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.kalbukas.data.content.dto.**$$serializer { *; }
