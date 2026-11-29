-keep class com.mulocoolbot.gymtracker.data.local.** { *; }
-keep class com.mulocoolbot.gymtracker.data.backup.** { *; }

-keep class androidx.sqlite.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * implements androidx.room.RoomDatabaseConstructor { *; }
-keepnames class * extends androidx.room.RoomDatabase

-keep class androidx.datastore.** { *; }

-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

-keepattributes *Annotation*,InnerClasses
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.mulocoolbot.gymtracker.**$$serializer { *; }
-keepclassmembers class com.mulocoolbot.gymtracker.** {
    *** Companion;
}

-keep class org.jetbrains.compose.resources.AndroidContextProvider { *; }

-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-keep class javax.activation.** { *; }
-dontwarn java.awt.**
-dontwarn javax.activation.**
-dontwarn org.apache.harmony.**
