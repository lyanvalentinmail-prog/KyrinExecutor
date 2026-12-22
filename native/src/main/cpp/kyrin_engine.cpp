#include "kyrin_engine.h"

#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>

// luacode.h, like the VM headers, expects C++ linkage (Luau is built as C++).
#include "luacode.h"

namespace nexus {

namespace {

long long monotonicNs()
{
    return std::chrono::duration_cast<std::chrono::nanoseconds>(
               std::chrono::steady_clock::now().time_since_epoch())
        .count();
}

} // namespace

// ---------------------------------------------------------------------------
// Memory accounting / limits
// ---------------------------------------------------------------------------

void* Engine::allocTrampoline(void* ud, void* ptr, size_t osize, size_t nsize)
{
    return static_cast<Engine*>(ud)->alloc(ptr, osize, nsize);
}

void* Engine::alloc(void* ptr, size_t osize, size_t nsize)
{
    // Luau contract (see lmem.cpp): osize is valid iff ptr != NULL,
    // and "any reallocation to an equal or smaller size cannot fail".
    if (nsize == 0) {
        if (ptr) {
            usedBytes_ -= osize;
            free(ptr);
        }
        return nullptr;
    }

    if (memoryLimit_ > 0 && nsize > osize) {
        const size_t growth = nsize - osize;
        if (usedBytes_ + growth > memoryLimit_) {
            memoryExceeded_ = true;
            return nullptr; // original block stays valid, VM raises LUA_ERRMEM
        }
    }

    void* result = realloc(ptr, nsize);
    if (result) {
        usedBytes_ += nsize - osize;
    }
    return result;
}

size_t Engine::memoryUsed() const
{
    return usedBytes_;
}

// ---------------------------------------------------------------------------
// Time / cancellation interrupts
// ---------------------------------------------------------------------------

void Engine::interruptTrampoline(lua_State* L, int gc)
{
    // `gc >= 0` means the callback is invoked from the garbage collector; we only
    // interrupt actual script execution (mirrors the official Luau CLI behaviour).
    if (gc >= 0)
        return;

    Engine* self = static_cast<Engine*>(lua_callbacks(L)->userdata);
    if (self)
        self->onInterrupt(L, gc);
}

void Engine::onInterrupt(lua_State* L, int gc)
{
    if (gc >= 0)
        return;

    bool abort = false;
    const char* message = nullptr;

    if (cancelRequested_.load(std::memory_order_relaxed)) {
        abort = true;
        message = "execution cancelled";
    } else if (deadlineNs_ > 0 && monotonicNs() >= deadlineNs_) {
        abort = true;
        timedOut_ = true;
        message = "execution timed out";
    }

    if (!abort)
        return;

    // Repeating the error every safepoint would loop forever: disarm first,
    // exactly like the official Luau CLI Ctrl-C handler.
    lua_callbacks(L)->interrupt = nullptr;
    lua_rawcheckstack(L, 1); // reserve space for the error string
    luaL_error(L, "%s", message);
}

// ---------------------------------------------------------------------------
// Host functions: print / warn
// ---------------------------------------------------------------------------

int Engine::logLine(lua_State* L, const char* level)
{
    Engine* self = static_cast<Engine*>(lua_touserdata(L, lua_upvalueindex(1)));
    if (!self)
        return 0;

    const int top = lua_gettop(L);
    std::string line;
    for (int i = 1; i <= top; ++i) {
        size_t len = 0;
        const char* text = luaL_tolstring(L, i, &len);
        if (i > 1)
            line += '\t';
        line.append(text, len);
        lua_pop(L, 1); // luaL_tolstring pushes its result
    }

    if (level && strcmp(level, "WARN") == 0)
        self->pendingWarn_ = std::string("WARN: ") + line;
    else
        self->pendingOutput_.push_back(std::move(line));
    return 0;
}

int Engine::luaPrint(lua_State* L)
{
    return logLine(L, nullptr);
}

int Engine::luaWarn(lua_State* L)
{
    return logLine(L, "WARN");
}

// ---------------------------------------------------------------------------
// Lifecycle
// ---------------------------------------------------------------------------

Engine::Engine()
{
    createState();
}

Engine::~Engine()
{
    destroyState();
}

void Engine::createState()
{
    state_ = lua_newstate(&Engine::allocTrampoline, this);
    if (!state_)
        return;

    luaL_openlibs(state_);

    // Execution callbacks (time limit / cancellation) hang off the shared callback table.
    lua_callbacks(state_)->userdata = this;
    lua_callbacks(state_)->interrupt = &Engine::interruptTrampoline;

    registerHostFunctions();

    cancelRequested_.store(false, std::memory_order_relaxed);
    dirty_.store(false, std::memory_order_relaxed);
}

void Engine::destroyState()
{
    if (state_) {
        lua_close(state_);
        state_ = nullptr;
    }
}

void Engine::registerHostFunctions()
{
    // print(...) -> captured console line
    lua_pushlightuserdata(state_, this);
    lua_pushcclosurek(state_, &Engine::luaPrint, "print", 1, nullptr);
    lua_setglobal(state_, "print");

    // warn(...) -> captured console line with WARN level (Roblox-style helper)
    lua_pushlightuserdata(state_, this);
    lua_pushcclosurek(state_, &Engine::luaWarn, "warn", 1, nullptr);
    lua_setglobal(state_, "warn");
}

void Engine::reset()
{
    destroyState();
    usedBytes_ = 0;
    createState();
}

bool Engine::isRunning() const
{
    return running_.load(std::memory_order_relaxed);
}

void Engine::cancel()
{
    cancelRequested_.store(true, std::memory_order_relaxed);
}

const char* Engine::statusName(ExecStatus status)
{
    switch (status) {
    case ExecStatus::Ok: return "OK";
    case ExecStatus::SyntaxError: return "SYNTAX_ERROR";
    case ExecStatus::RuntimeError: return "RUNTIME_ERROR";
    case ExecStatus::Timeout: return "TIMEOUT";
    case ExecStatus::MemoryLimit: return "MEMORY_LIMIT";
    case ExecStatus::Cancelled: return "CANCELLED";
    case ExecStatus::InternalError: return "INTERNAL_ERROR";
    }
    return "UNKNOWN";
}

// ---------------------------------------------------------------------------
// Execution
// ---------------------------------------------------------------------------

ExecResult Engine::execute(const std::string& code, int timeoutMs, size_t memoryLimitBytes)
{
    ExecResult result;

    if (running_.exchange(true, std::memory_order_relaxed)) {
        result.status = ExecStatus::InternalError;
        result.error = "engine is already executing a script";
        return result;
    }

    // Recreate a state that previously died from a fatal error so every run starts
    // from a healthy, isolated environment.
    if (!state_ || dirty_.load(std::memory_order_relaxed)) {
        destroyState();
        usedBytes_ = 0;
        createState();
    }

    if (!state_) {
        running_.store(false, std::memory_order_relaxed);
        result.status = ExecStatus::InternalError;
        result.error = "failed to create Luau state";
        return result;
    }

    cancelRequested_.store(false, std::memory_order_relaxed);
    timedOut_ = false;
    memoryExceeded_ = false;
    memoryLimit_ = memoryLimitBytes;
    pendingOutput_.clear();
    pendingWarn_.clear();

    const auto started = std::chrono::steady_clock::now();
    deadlineNs_ = (timeoutMs > 0) ? monotonicNs() + static_cast<long long>(timeoutMs) * 1000000LL : 0;

    // Keep the interrupt armed for this run.
    lua_callbacks(state_)->interrupt = &Engine::interruptTrampoline;
    lua_callbacks(state_)->userdata = this;

    try {
        // 1) Compile source to bytecode (reports syntax errors as a status, not an exception).
        lua_CompileOptions options = {};
        options.optimizationLevel = 1;
        options.debugLevel = 1;

        size_t bytecodeSize = 0;
        char* bytecode = luau_compile(code.data(), code.size(), &options, &bytecodeSize);
        if (!bytecode) {
            running_.store(false, std::memory_order_relaxed);
            deadlineNs_ = 0;
            result.status = ExecStatus::InternalError;
            result.error = "compiler failed to allocate memory";
            return result;
        }

        // 2) Load the chunk; on failure the error message is left on the stack.
        const int loadStatus = luau_load(state_, "=nexus", bytecode, bytecodeSize, 0);
        free(bytecode);

        if (loadStatus != 0) {
            size_t len = 0;
            const char* message = lua_tolstring(state_, -1, &len);
            if (message)
                result.error.assign(message, len);
            else
                result.error = std::string("syntax error (") + lua_typename(state_, lua_type(state_, -1)) + ")";
            lua_pop(state_, 1);
            result.status = (loadStatus == LUA_ERRMEM) ? ExecStatus::MemoryLimit : ExecStatus::SyntaxError;
        } else {
            // 3) Run it, capturing every returned value.
            const int callStatus = lua_pcall(state_, 0, LUA_MULTRET, 0);
            if (callStatus != 0) {
                size_t len = 0;
                const char* message = lua_tolstring(state_, -1, &len);
                if (message)
                    result.error.assign(message, len);
                else
                    result.error = std::string("error object is a ") + lua_typename(state_, lua_type(state_, -1));
                lua_pop(state_, 1);

                if (timedOut_)
                    result.status = ExecStatus::Timeout;
                else if (cancelRequested_.load(std::memory_order_relaxed))
                    result.status = ExecStatus::Cancelled;
                else if (memoryExceeded_ || callStatus == LUA_ERRMEM)
                    result.status = ExecStatus::MemoryLimit;
                else
                    result.status = ExecStatus::RuntimeError;
            } else {
                const int returned = lua_gettop(state_);
                for (int i = 1; i <= returned; ++i) {
                    size_t len = 0;
                    const char* text = luaL_tolstring(state_, i, &len);
                    result.returns.emplace_back(text ? text : "?", text ? len : 1);
                    lua_pop(state_, 1);
                }
                result.status = ExecStatus::Ok;
            }
        }
    } catch (...) {
        result.status = ExecStatus::InternalError;
        result.error = "internal engine error";
        dirty_.store(true, std::memory_order_relaxed);
    }

    deadlineNs_ = 0;
    running_.store(false, std::memory_order_relaxed);

    // A run that hit the memory limit leaves the heap in a fragile state: start the
    // next run from a fresh, isolated state.
    if (result.status == ExecStatus::MemoryLimit)
        dirty_.store(true, std::memory_order_relaxed);

    const auto finished = std::chrono::steady_clock::now();
    result.durationMs = std::chrono::duration<double, std::milli>(finished - started).count();
    result.memoryBytes = usedBytes_;
    result.output = std::move(pendingOutput_);
    if (!pendingWarn_.empty())
        result.output.push_back(std::move(pendingWarn_));

    return result;
}

} // namespace nexus
