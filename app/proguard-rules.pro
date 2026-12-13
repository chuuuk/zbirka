# ProGuard / R8 rules for Zbirka (ua.zbirka.app)

# Keep remote/JSON-LD parsers and static initializers intact
-keep class ua.zbirka.app.data.remote.** { *; }
-keep class ua.zbirka.app.data.ai.** { *; }

# Keep Kotlinx Serialization generated serializers and DTOs
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
