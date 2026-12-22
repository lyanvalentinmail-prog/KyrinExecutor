// JNI bridge between Kotlin (com.nexus.executor.engine.LuauNative) and the pure C++ engine.
// Every entry point is exception-safe: nothing may propagate across the JNI boundary.
#include <jni.h>

#include <cstdio>
#include <cstring>
#include <string>

#include "kyrin_engine.h"

namespace {

std::string jsonEscape(const std::string& input)
{
    std::string out;
    out.reserve(input.size() + 8);
    for (unsigned char c : input) {
        switch (c) {
        case '"': out += "\\\""; break;
        case '\\': out += "\\\\"; break;
        case '\b': out += "\\b"; break;
        case '\f': out += "\\f"; break;
        case '\n': out += "\\n"; break;
        case '\r': out += "\\r"; break;
        case '\t': out += "\\t"; break;
        default:
            if (c < 0x20) {
                char buffer[8];
                snprintf(buffer, sizeof(buffer), "\\u%04x", c);
                out += buffer;
            } else {
                out += static_cast<char>(c);
            }
        }
    }
    return out;
}

std::string jsonStringArray(const std::vector<std::string>& items)
{
    std::string out = "[";
    for (size_t i = 0; i < items.size(); ++i) {
        if (i > 0)
            out += ",";
        out += "\"" + jsonEscape(items[i]) + "\"";
    }
    out += "]";
    return out;
}

std::string resultToJson(const nexus::ExecResult& result)
{
    char header[192];
    snprintf(header, sizeof(header),
             "{\"status\":%d,\"statusName\":\"%s\",\"durationMs\":%.3f,\"memoryBytes\":%llu,",
             static_cast<int>(result.status),
             nexus::Engine::statusName(result.status),
             result.durationMs,
             static_cast<unsigned long long>(result.memoryBytes));

    std::string json = header;
    json += "\"error\":\"" + jsonEscape(result.error) + "\",";
    json += "\"output\":" + jsonStringArray(result.output) + ",";
    json += "\"returns\":" + jsonStringArray(result.returns);
    json += "}";
    return json;
}

jstring toJString(JNIEnv* env, const std::string& text)
{
    return env->NewStringUTF(text.c_str());
}

nexus::Engine* fromHandle(jlong handle)
{
    return reinterpret_cast<nexus::Engine*>(handle);
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeCreate(JNIEnv*, jclass)
{
    try {
        return reinterpret_cast<jlong>(new nexus::Engine());
    } catch (...) {
        return 0;
    }
}

JNIEXPORT void JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeDestroy(JNIEnv*, jclass, jlong handle)
{
    delete fromHandle(handle);
}

JNIEXPORT jstring JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeExecute(JNIEnv* env, jclass, jlong handle,
                                                        jstring code, jint timeoutMs,
                                                        jlong memoryLimitBytes)
{
    try {
        nexus::Engine* engine = fromHandle(handle);
        if (!engine)
            return toJString(env, "{\"status\":6,\"statusName\":\"INTERNAL_ERROR\","
                                  "\"error\":\"engine handle is null\",\"durationMs\":0,"
                                  "\"memoryBytes\":0,\"output\":[],\"returns\":[]}");

        const char* codeChars = env->GetStringUTFChars(code, nullptr);
        if (!codeChars)
            return toJString(env, "{\"status\":6,\"statusName\":\"INTERNAL_ERROR\","
                                  "\"error\":\"out of memory reading source\",\"durationMs\":0,"
                                  "\"memoryBytes\":0,\"output\":[],\"returns\":[]}");

        std::string source(codeChars);
        env->ReleaseStringUTFChars(code, codeChars);

        const nexus::ExecResult result = engine->execute(
            source,
            static_cast<int>(timeoutMs),
            memoryLimitBytes > 0 ? static_cast<size_t>(memoryLimitBytes) : 0);

        return toJString(env, resultToJson(result));
    } catch (...) {
        return toJString(env, "{\"status\":6,\"statusName\":\"INTERNAL_ERROR\","
                              "\"error\":\"native exception\",\"durationMs\":0,"
                              "\"memoryBytes\":0,\"output\":[],\"returns\":[]}");
    }
}

JNIEXPORT void JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeCancel(JNIEnv*, jclass, jlong handle)
{
    try {
        if (nexus::Engine* engine = fromHandle(handle))
            engine->cancel();
    } catch (...) {
        // never propagate
    }
}

JNIEXPORT void JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeReset(JNIEnv*, jclass, jlong handle)
{
    try {
        if (nexus::Engine* engine = fromHandle(handle))
            engine->reset();
    } catch (...) {
        // never propagate
    }
}

JNIEXPORT jlong JNICALL
Java_com_nexus_executor_engine_LuauNative_nativeMemoryUsed(JNIEnv*, jclass, jlong handle)
{
    try {
        if (nexus::Engine* engine = fromHandle(handle))
            return static_cast<jlong>(engine->memoryUsed());
    } catch (...) {
        // never propagate
    }
    return 0;
}

} // extern "C"
