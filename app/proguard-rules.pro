# PriSMS ProGuard / R8 rules

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.fortytwoquirks.prisms.**$$serializer { *; }
-keepclassmembers class com.fortytwoquirks.prisms.** {
    *** Companion;
}
-keepclasseswithmembers class com.fortytwoquirks.prisms.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities and database constructors
-keep class com.fortytwoquirks.prisms.data.local.*Entity { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep enum values for DataStore / serialization safety
-keepclassmembers enum com.fortytwoquirks.prisms.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Coroutines
-dontwarn kotlinx.coroutines.**
