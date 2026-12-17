-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.mega.NativeCore { *; }
-keep class ru.stormgames.mega.RomInfo { *; }
-keep class ru.stormgames.mega.NativeCore$NetplayStatusInfo { *; }
-keep class ru.stormgames.mega.NativeCore$NetplayLanRoomInfo { *; }
-keep class ru.stormgames.mega.** { *; }

# Keep kotlinx.serialization DTOs and generated serializers
-keepattributes RuntimeVisibleAnnotations,InnerClasses
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.stormmega.emulator.**$$serializer { *; }
-keepclassmembers class com.stormmega.emulator.** {
    *** Companion;
}
-keepclasseswithmembers class com.stormmega.emulator.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Manifest-referenced components
-keep class com.stormmega.emulator.StormMegaApplication { *; }
-keep class com.stormmega.emulator.update.UpdateContentProvider { *; }

# Keep app models, preferences, netplay, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormmega.emulator.model.** { *; }
-keep class com.stormmega.emulator.data.** { *; }
-keep class com.stormmega.emulator.netplay.** { *; }
-keep class com.stormmega.emulator.update.** { *; }
-keep class com.stormmega.emulator.vulkandriver.** { *; }
-keep class com.stormmega.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
