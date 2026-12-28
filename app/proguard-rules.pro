# Keep serialization-generated serializers for Room entities (sync payloads)
-keepclassmembers class ir.hse.system.core.data.db.** {
    *** Companion;
}
-keepclasseswithmembers class ir.hse.system.core.data.db.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ir.hse.system.**$$serializer { *; }
-keepclassmembers class ir.hse.system.** {
    *** Companion;
}

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Firebase
-dontwarn com.google.firebase.**
