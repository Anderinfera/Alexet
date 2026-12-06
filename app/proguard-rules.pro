-dontwarn coil3.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn androidx.media3.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.**
# Native LiteRT JNI (liblitert_jni.so) looks up these classes via FindClass on errors/init.
-keep class com.google.ai.edge.litert.LiteRtException { <init>(int, java.lang.String); }
-keep class com.google.ai.edge.litert.Status { *; }
-keep class com.google.ai.edge.litert.TensorType { *; }
-keep class com.google.ai.edge.litert.TensorType$ElementType { *; }
-keep class com.google.ai.edge.litert.TensorType$Layout { *; }
-keep class com.google.ai.edge.litert.TensorBufferRequirements { *; }
# Debug log (AppLog.describeChanges) prints changed fields by name.
-keepclassmembernames class dev.ander.alexet.data.AppSettings { <fields>; }
-keepclassmembernames class dev.ander.alexet.ui.gallery.Interaction { <fields>; }
# Commons Compress: optional Zstandard support (not used; .zst archives are not opened).
-dontwarn com.github.luben.zstd.**
