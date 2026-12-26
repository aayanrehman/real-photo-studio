# Keep the names, so that a crash report is easy to read. The code is public.
-dontobfuscate

# The C2PA library calls these classes from native code.
-keep class org.contentauth.c2pa.** { *; }
-keep class com.sun.jna.** { *; }
-dontwarn java.awt.**

# The depth model engine finds its Java classes from native code.
-keep class ai.onnxruntime.** { *; }

-dontwarn javax.naming.**
-dontwarn org.slf4j.**

# Android makes these objects by name when the app starts. The rules of the libraries are old: they keep the class,
# but not its constructor. Without these lines the app closes before the first screen.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class * implements com.google.android.datatransport.runtime.backends.BackendFactory { <init>(); }

# The native parts of ML Kit find Java classes and fields by name. The build cannot see that, and it removed many of
# them. The app then closed when the camera saw a person. Keep all of ML Kit.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class com.google.mediapipe.** { *; }
-keep class com.google.photos.** { *; }
