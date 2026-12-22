# Nexus Executor – native module.
# Builds the official Luau VM + the Nexus engine + its JNI bridge into libnexus_luau.so.
cmake_minimum_required(VERSION 3.22.1)
project(nexus_luau LANGUAGES CXX C)

set(LUAU_DIR "${CMAKE_CURRENT_SOURCE_DIR}/luau")

if(NOT EXISTS "${LUAU_DIR}/CMakeLists.txt")
    message(FATAL_ERROR
        "Luau sources not found at ${LUAU_DIR}.\n"
        "Run scripts/fetch_luau.sh first (GitHub Actions does this automatically).")
endif()

# Only the compiler + VM are needed; skip CLI, tests and analysis tools.
set(LUAU_BUILD_CLI OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_WEB OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(LUAU_WERROR OFF CACHE BOOL "" FORCE)

add_subdirectory("${LUAU_DIR}" luau EXCLUDE_FROM_ALL)

add_library(nexus_luau SHARED
    kyrin_engine.cpp
    jni_bridge.cpp)

target_include_directories(nexus_luau PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}")

target_compile_features(nexus_luau PRIVATE cxx_std_17)
target_compile_options(nexus_luau PRIVATE -Wall -Wextra -fexceptions)

# Engine depends on the Luau compiler and VM.
target_link_libraries(nexus_luau PRIVATE
    Luau.Compiler
    Luau.VM
    Luau.Ast
    Luau.Bytecode
    Luau.Common
    log)
