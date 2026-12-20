# Keep class and method names readable for Play Protect static analysis while preserving R8 shrinking.
-dontobfuscate

# kotlinx.serialization: keep generated serializers of content DTOs and update DTOs.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.kalbukas.data.content.dto.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.kalbukas.data.content.dto.**$$serializer { *; }
-keepclassmembers class app.kalbukas.platform.update.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.kalbukas.platform.update.**$$serializer { *; }
