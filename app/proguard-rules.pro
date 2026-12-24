# Keep the names, so that a crash report is easy to read. The code is public.
-dontobfuscate

# The C2PA library calls these classes from native code.
-keep class org.contentauth.c2pa.** { *; }
-keep class com.sun.jna.** { *; }
-dontwarn java.awt.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**

# Android makes these objects by name when the app starts. The rules of the libraries are old: they keep the class,
# but not its constructor. Without these lines the app closes before the first screen.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class * implements com.google.android.datatransport.runtime.backends.BackendFactory { <init>(); }
