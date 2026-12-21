// Nexus Executor – isolated Luau execution engine.
// Pure C++ (no JNI) so it can be unit-tested on the host and linked into the Android .so.
#pragma once

// NOTE: Luau headers are C++-compatible and expect C++ linkage (its libraries are
// compiled as C++), so they must NOT be wrapped in extern "C".
#include "lua.h"
#include "lualib.h"

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace nexus {

enum class ExecStatus : int {
    Ok = 0,
    SyntaxError = 1,
    RuntimeError = 2,
    Timeout = 3,
    MemoryLimit = 4,
    Cancelled = 5,
    InternalError = 6,
};

struct ExecResult {
    ExecStatus status = ExecStatus::Ok;
    std::string error;                 // empty unless status != Ok
    std::vector<std::string> output;   // lines produced by print()/warn()
    std::vector<std::string> returns;  // stringified values returned by the chunk
    double durationMs = 0.0;
    size_t memoryBytes = 0;            // engine heap usage after the run
};

// Each Engine owns exactly one lua_State; executions must be serialized by the caller.
class Engine {
public:
    Engine();
    ~Engine();

    Engine(const Engine&) = delete;
    Engine& operator=(const Engine&) = delete;

    // Runs `code` in the isolated Luau state. Blocks the calling thread.
    // timeoutMs > 0 enables a wall-clock limit, memoryLimitBytes > 0 a heap limit.
    ExecResult execute(const std::string& code, int timeoutMs, size_t memoryLimitBytes);

    // Requests the running script to stop at the next VM safepoint. Thread-safe.
    void cancel();

    // Drops the whole Lua state (globals are lost). Safe to call between executions.
    void reset();

    // Bytes currently requested from the system allocator by this engine.
    size_t memoryUsed() const;

    // True while execute() is running.
    bool isRunning() const;

    static const char* statusName(ExecStatus status);

private:
    static void* allocTrampoline(void* ud, void* ptr, size_t osize, size_t nsize);
    void* alloc(void* ptr, size_t osize, size_t nsize);

    static void interruptTrampoline(lua_State* L, int gc);
    void onInterrupt(lua_State* L, int gc);

    static int luaPrint(lua_State* L);
    static int luaWarn(lua_State* L);
    static int logLine(lua_State* L, const char* level);

    void createState();
    void destroyState();
    void registerHostFunctions();

    lua_State* state_ = nullptr;
    size_t usedBytes_ = 0;
    size_t memoryLimit_ = 0;          // 0 = unlimited
    std::atomic<bool> cancelRequested_{false};
    std::atomic<bool> running_{false};
    std::atomic<bool> dirty_{false};  // state must be recreated after a fatal error
    bool timedOut_ = false;
    bool memoryExceeded_ = false;
    long long deadlineNs_ = 0;        // monotonic deadline while running, 0 = none

    // Lines captured while a script is running (drained into ExecResult).
    std::vector<std::string> pendingOutput_;
    std::string pendingWarn_;
};

} // namespace nexus
