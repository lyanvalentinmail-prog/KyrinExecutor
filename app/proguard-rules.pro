# Nexus Executor – ProGuard rules.
# Minification is disabled for debug builds; keep JNI entry points for release.
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.nexus.executor.engine.LuauNative { *; }
