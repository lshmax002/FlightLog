# Keep app entry points declared in AndroidManifest.xml
-keep class com.example.MainActivity { *; }
-keep class com.example.widget.FlightWidget2x1Provider { *; }
-keep class com.example.widget.FlightWidget4x1Provider { *; }
-keep class com.example.widget.FlightWidget2x2Provider { *; }
-keep class com.example.widget.FlightWidget4x2Provider { *; }
-keep class com.example.widget.BaseFlightWidgetProvider { *; }
-keep class androidx.core.content.FileProvider { *; }
-dontwarn com.huawei.system.**

# Keep Room database, generated impl, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.FlightDatabase_Impl { *; }

# Keep ViewModels instantiated via factory
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Keep RemoteViews reflection target used by FlightWidgetUpdater
-keepclassmembers class android.view.View {
    public void setBackgroundResource(int);
}

# Preserve concise stack traces while hiding local source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
