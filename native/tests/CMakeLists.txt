# Host-side test-suite for the Nexus Luau engine.
# Compiles the exact same kyrin_engine.cpp used by the Android .so.
cmake_minimum_required(VERSION 3.16)
project(nexus_engine_tests LANGUAGES CXX C)

set(LUAU_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../src/main/cpp/luau")

if(NOT EXISTS "${LUAU_DIR}/CMakeLists.txt")
    message(FATAL_ERROR "Luau sources missing – run scripts/fetch_luau.sh first")
endif()

set(LUAU_BUILD_CLI OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_WEB OFF CACHE BOOL "" FORCE)
set(LUAU_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(LUAU_WERROR OFF CACHE BOOL "" FORCE)

add_subdirectory("${LUAU_DIR}" luau EXCLUDE_FROM_ALL)

add_executable(engine_tests
    engine_tests.cpp
    "${CMAKE_CURRENT_SOURCE_DIR}/../src/main/cpp/kyrin_engine.cpp")

target_include_directories(engine_tests PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/../src/main/cpp")
target_compile_features(engine_tests PRIVATE cxx_std_17)
target_compile_options(engine_tests PRIVATE -Wall -Wextra)

find_package(Threads REQUIRED)

target_link_libraries(engine_tests PRIVATE
    Luau.Compiler
    Luau.VM
    Luau.Ast
    Luau.Bytecode
    Luau.Common
    Threads::Threads)
