# Room Database
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.example.novastreammobile.data.local.** { *; }

# API & Retrofit Models
-keep class com.example.novastreammobile.data.api.** { *; }
-keepclassmembers class com.example.novastreammobile.data.api.** { *; }

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil Image Loader
-keep class coil.** { *; }

# Serialization, Gson & Network
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclassmembers enum * { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

