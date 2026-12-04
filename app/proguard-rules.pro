# BuildConfig
-keep class com.example.novastreammobile.BuildConfig { *; }

# Room Database
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.example.novastreammobile.data.local.** { *; }

# API, Retrofit, Sync & Backup Models
-keep class com.example.novastreammobile.data.api.** { *; }
-keepclassmembers class com.example.novastreammobile.data.api.** { *; }
-keep class com.example.novastreammobile.data.hindi.** { *; }
-keep class com.example.novastreammobile.data.scraper.** { *; }
-keep class com.example.novastreammobile.data.backup.** { *; }
-keep class com.example.novastreammobile.data.sync.** { *; }

# WorkManager & Foreground Service
-keep class com.example.novastreammobile.data.sync.NewEpisodeWorker { *; }
-keep class com.example.novastreammobile.data.download.NovaStreamDownloadService { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Firebase Analytics, Auth, Google Sign-In & Realtime Database
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil Image Loader
-keep class coil.** { *; }

# Serialization, Gson & Network
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclassmembers enum * { *; }
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
