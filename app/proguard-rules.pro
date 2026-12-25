# ChessMe release shrinker / R8 rules

# Keep Kotlinx Serialization generated serializers and @Serializable models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chessme.**$$serializer { *; }
-keepclassmembers class com.chessme.** {
    *** Companion;
}
-keepclasseswithmembers class com.chessme.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Kotlin coroutines metadata used by Main dispatcher
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
