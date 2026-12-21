plugins {
    id("com.android.library")
}

// This module contains ONLY native code: it compiles the official Luau VM plus the
// Nexus engine and its JNI bridge into libnexus_luau.so (see src/main/cpp/CMakeLists.txt).
android {
    namespace = "com.nexus.executor.nativebridge"
    compileSdk = 35

    ndkVersion = "26.3.11579264"

    defaultConfig {
        minSdk = 24

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-fexceptions", "-frtti")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
