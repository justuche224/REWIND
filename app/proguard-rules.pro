# Rewind release R8 / ProGuard rules

# Preserve line numbers for readable crash diagnostics while hiding original file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Room database, entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep WorkManager CoroutineWorker subclasses instantiated via reflection
-keep class com.zynkart.rewind.worker.** extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep NotificationListenerService implementation referenced in AndroidManifest.xml
-keep class com.zynkart.rewind.service.EchoNotificationListenerService { *; }
