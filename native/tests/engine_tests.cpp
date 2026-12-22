// Functional tests for the Nexus Luau engine (host build, no Android/JNI involved).
#include "kyrin_engine.h"

#include <atomic>
#include <chrono>
#include <cstdio>
#include <string>
#include <thread>

using nexus::Engine;
using nexus::ExecResult;
using nexus::ExecStatus;

static int g_checks = 0;
static int g_failures = 0;

#define CHECK(cond, msg)                                                                          \
    do {                                                                                          \
        ++g_checks;                                                                               \
        if (!(cond)) {                                                                            \
            ++g_failures;                                                                         \
            std::printf("FAIL %s:%d  %s\n", __FILE__, __LINE__, msg);                             \
        }                                                                                         \
    } while (0)

static bool contains(const std::string& haystack, const char* needle)
{
    return haystack.find(needle) != std::string::npos;
}

static void testPrintAndReturns()
{
    Engine engine;
    ExecResult r = engine.execute("print(\"hello\", 1 + 1)\nreturn 42, \"two\", true", 5000, 0);
    CHECK(r.status == ExecStatus::Ok, "status should be OK");
    CHECK(r.output.size() == 1, "one print line expected");
    CHECK(!r.output.empty() && r.output[0] == "hello\t2", "print formatting");
    CHECK(r.returns.size() == 3, "three return values expected");
    CHECK(r.returns.size() == 3 && r.returns[0] == "42", "first return value");
    CHECK(r.returns.size() == 3 && r.returns[1] == "two", "second return value");
    CHECK(r.returns.size() == 3 && r.returns[2] == "true", "third return value");
    CHECK(r.error.empty(), "no error expected");
    CHECK(r.durationMs >= 0.0, "duration measured");
}

static void testWarnCapture()
{
    Engine engine;
    ExecResult r = engine.execute("warn(\"careful!\")\nprint(\"normal\")", 5000, 0);
    CHECK(r.status == ExecStatus::Ok, "status should be OK");
    CHECK(r.output.size() == 2, "warn + print lines expected");
    bool foundWarn = false;
    for (const std::string& line : r.output)
        if (contains(line, "careful!"))
            foundWarn = true;
    CHECK(foundWarn, "warn line captured");
}

static void testSyntaxError()
{
    Engine engine;
    ExecResult r = engine.execute("local x = ", 5000, 0);
    CHECK(r.status == ExecStatus::SyntaxError, "status should be SYNTAX_ERROR");
    CHECK(!r.error.empty(), "syntax error message expected");
}

static void testRuntimeError()
{
    Engine engine;
    ExecResult r = engine.execute("local t = nil\nreturn t.field", 5000, 0);
    CHECK(r.status == ExecStatus::RuntimeError, "status should be RUNTIME_ERROR");
    CHECK(contains(r.error, "nil"), "error mentions nil index");
}

static void testExplicitError()
{
    Engine engine;
    ExecResult r = engine.execute("error(\"boom\")", 5000, 0);
    CHECK(r.status == ExecStatus::RuntimeError, "status should be RUNTIME_ERROR");
    CHECK(contains(r.error, "boom"), "error message propagated");
}

static void testTimeout()
{
    Engine engine;
    const auto start = std::chrono::steady_clock::now();
    ExecResult r = engine.execute("while true do end", 200, 0);
    const auto elapsed = std::chrono::steady_clock::now() - start;
    const auto elapsedMs = std::chrono::duration_cast<std::chrono::milliseconds>(elapsed).count();

    CHECK(r.status == ExecStatus::Timeout, "status should be TIMEOUT");
    CHECK(contains(r.error, "timed out"), "timeout message");
    CHECK(elapsedMs >= 150, "did not return before the deadline");
    CHECK(elapsedMs < 5000, "timeout fired promptly");
}

static void testCancellation()
{
    Engine engine;
    std::atomic<bool> started{false};

    std::thread runner([&] {
        started.store(true);
        // Huge timeout: only cancel() can stop this run.
        ExecResult r = engine.execute("while true do end", 60000, 0);
        CHECK(r.status == ExecStatus::Cancelled, "status should be CANCELLED");
        CHECK(contains(r.error, "cancelled"), "cancellation message");
    });

    while (!started.load())
        std::this_thread::sleep_for(std::chrono::milliseconds(5));
    std::this_thread::sleep_for(std::chrono::milliseconds(150));
    engine.cancel();
    runner.join();
}

static void testMemoryLimit()
{
    Engine engine;
    // A single 32 MB string cannot fit into an 8 MB budget.
    ExecResult r = engine.execute("return string.rep(\"x\", 32 * 1024 * 1024)", 5000, 8 * 1024 * 1024);
    CHECK(r.status == ExecStatus::MemoryLimit, "status should be MEMORY_LIMIT");
    CHECK(contains(r.error, "memory"), "memory error message");

    // The engine must recover with a fresh state on the next run.
    ExecResult next = engine.execute("return 1 + 1", 5000, 8 * 1024 * 1024);
    CHECK(next.status == ExecStatus::Ok, "engine recovers after memory limit");
    CHECK(next.returns.size() == 1 && next.returns[0] == "2", "recovered run returns 2");
}

static void testMemoryGrowthTracked()
{
    Engine engine;
    ExecResult r = engine.execute("local t = {}\nfor i = 1, 200000 do t[i] = i end", 10000, 0);
    CHECK(r.status == ExecStatus::Ok, "allocation loop should succeed");
    CHECK(r.memoryBytes > 1000000, "heap usage tracked after growth");
}

static void testPersistentGlobalsAndReset()
{
    Engine engine;
    ExecResult first = engine.execute("sharedValue = 41", 5000, 0);
    CHECK(first.status == ExecStatus::Ok, "first run OK");

    ExecResult second = engine.execute("return sharedValue + 1", 5000, 0);
    CHECK(second.status == ExecStatus::Ok, "second run OK");
    CHECK(second.returns.size() == 1 && second.returns[0] == "42", "globals persist between runs");

    engine.reset();
    ExecResult third = engine.execute("return sharedValue", 5000, 0);
    CHECK(third.status == ExecStatus::Ok, "run after reset OK");
    CHECK(third.returns.size() == 1 && third.returns[0] == "nil", "reset clears globals");
}

static void testUnicodeOutput()
{
    Engine engine;
    ExecResult r = engine.execute("print(\"ñ á é → 🚀\")", 5000, 0);
    CHECK(r.status == ExecStatus::Ok, "unicode print OK");
    CHECK(!r.output.empty() && contains(r.output[0], "🚀"), "utf-8 preserved");
}

static void testEmptyScript()
{
    Engine engine;
    ExecResult r = engine.execute("", 5000, 0);
    CHECK(r.status == ExecStatus::Ok, "empty script is valid");
    CHECK(r.returns.empty(), "no returns");
    CHECK(r.output.empty(), "no output");
}

static void testNestedFunctionErrorsCarryPosition()
{
    Engine engine;
    ExecResult r = engine.execute("local function f()\n  error(\"inner\")\nend\nf()", 5000, 0);
    CHECK(r.status == ExecStatus::RuntimeError, "nested error status");
    CHECK(contains(r.error, "inner"), "nested error message");
    CHECK(contains(r.error, "2"), "error carries line information");
}

int main()
{
    testPrintAndReturns();
    testWarnCapture();
    testSyntaxError();
    testRuntimeError();
    testExplicitError();
    testTimeout();
    testCancellation();
    testMemoryLimit();
    testMemoryGrowthTracked();
    testPersistentGlobalsAndReset();
    testUnicodeOutput();
    testEmptyScript();
    testNestedFunctionErrorsCarryPosition();

    std::printf("\n%d checks, %d failures\n", g_checks, g_failures);
    if (g_failures == 0) {
        std::printf("ALL NATIVE ENGINE TESTS PASSED\n");
        return 0;
    }
    return 1;
}
