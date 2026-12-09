-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.mega.NativeCore { *; }
-keep class ru.stormgames.mega.RomInfo { *; }
-keep class ru.stormgames.mega.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormmega.emulator.model.** { *; }
-keep class com.stormmega.emulator.data.** { *; }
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
