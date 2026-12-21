package com.nexus.executor.engine

/** [LuauBridge] backed by the real C++ engine via JNI. */
internal class NativeLuauBridge : LuauBridge {

    private var handle: Long = LuauNative.nativeCreate()

    init {
        check(handle != 0L) { "No se pudo crear el motor Luau nativo" }
    }

    override fun execute(code: String, timeoutMs: Int, memoryLimitBytes: Long): String {
        check(handle != 0L) { "Motor cerrado" }
        return LuauNative.nativeExecute(handle, code, timeoutMs, memoryLimitBytes)
    }

    override fun cancel() {
        if (handle != 0L) LuauNative.nativeCancel(handle)
    }

    override fun reset() {
        if (handle != 0L) LuauNative.nativeReset(handle)
    }

    override fun memoryUsed(): Long {
        return if (handle != 0L) LuauNative.nativeMemoryUsed(handle) else 0L
    }

    override fun close() {
        if (handle != 0L) {
            LuauNative.nativeDestroy(handle)
            handle = 0L
        }
    }
}
