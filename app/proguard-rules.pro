# Filament / SceneView JNI: native methods are bound by exact class+method
# name, so these must never be renamed or stripped if minification is enabled.
-keep class com.google.android.filament.** { *; }
-keep class io.github.sceneview.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
