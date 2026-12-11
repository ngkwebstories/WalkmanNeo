# Media3 / Room ship consumer rules. Extras kept for safety:
-keep class com.walkman.neo.playback.PlaybackService { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
