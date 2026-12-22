pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Nexus Executor"

include(":app")
include(":ui")
include(":editor")
include(":luau-engine")
include(":console")
include(":scripts")
include(":storage")
include(":native")
include(":config")
include(":overlay")
