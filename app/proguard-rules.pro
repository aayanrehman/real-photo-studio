# Keep the names, so that a crash report is easy to read. The code is public.
-dontobfuscate

# The C2PA library calls these classes from native code.
-keep class org.contentauth.c2pa.** { *; }
-keep class com.sun.jna.** { *; }
-dontwarn java.awt.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**
