package com.nexus.executor.engine

/**
 * JNI entry points implemented in native/src/main/cpp/jni_bridge.cpp.
 * The shared library is built by the :native module and packaged into the APK.
 */
internal object LuauNative {

    init {
        System.loadLibrary("nexus_luau")
    }

    /** Creates an isolated engine; returns 0 on failure. */
    external fun nativeCreate(): Long

    external fun nativeDestroy(handle: Long)

    /** Executes [code]; returns a JSON document (see ExecutionResult.fromJson). */
    external fun nativeExecute(handle: Long, code: String, timeoutMs: Int, memoryLimitBytes: Long): String

    external fun nativeCancel(handle: Long)

    external fun nativeReset(handle: Long)

    external fun nativeMemoryUsed(handle: Long): Long
}
