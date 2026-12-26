# KronoFiles V 4.0 — ProGuard / R8 Keep Rules

-keep class com.example.process.** { *; }
-keep class com.example.output.** { *; }
-keep class com.example.data.db.** { *; }
-keep class com.example.model.** { *; }

# Keep Room generated implementations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Preserve line numbers for offline local diagnostic logs
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
