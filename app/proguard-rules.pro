# Filament 1.52.0 uses JNI. Preserve its Java API and native method names.
-keep class com.google.android.filament.** { *; }
# Preserve app native entry points if introduced later.
-keepclasseswithmembernames class * {
    native <methods>;
}
# Android component and AndroidX consumer rules are supplied by AGP/dependencies.

# ONNX Runtime JNI types are accessed by native code.
-keep class ai.onnxruntime.** { *; }

# SoundFont JNI entry points.
-keep class com.pxr.beatball.audio.SoundFontNative { *; }

-keep class com.pxr.beatball.audio.Mp3Native { *; }
