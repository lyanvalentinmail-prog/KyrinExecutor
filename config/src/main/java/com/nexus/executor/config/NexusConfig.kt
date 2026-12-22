package com.nexus.executor.config

/**
 * Central configuration of Nexus Executor.
 * Every module reads its limits and identifiers from here – no magic numbers elsewhere.
 */
object NexusConfig {
    const val APP_NAME = "Nexus Executor"
    const val VERSION_NAME = "1.1.0"
    const val VERSION_CODE = 2

    // --- Floating overlay (Roblox detection) ---
    /** Package of the official Roblox Android client. */
    const val ROBLOX_PACKAGE = "com.roblox.client"

    /**
     * Lowercase fragments of Roblox window/activity class names that mean a match is
     * running (verified against real Roblox manifests: `startup.MainGameActivity`).
     * Any other Roblox window (splash, login, menus) counts as "not in a match".
     */
    val ROBLOX_GAME_WINDOW_HINTS = listOf("maingame", "gameplay")

    /** Official Luau version vendored by scripts/fetch_luau.sh. */
    const val LUAU_VERSION = "0.751"
    const val LUAU_COMMIT = "658989e5a686c2983fc47bbf28c20a4733aef232"

    /** Shared preferences file used by [com.nexus.executor.storage.SettingsStore]. */
    const val SETTINGS_FILE = "nexus_settings"

    /** Directory (inside filesDir) where scripts and projects are persisted. */
    const val STORAGE_DIR = "nexus"

    // --- Execution limits (defaults; the user can tune them in Settings) ---
    const val DEFAULT_TIMEOUT_MS = 10_000
    const val MIN_TIMEOUT_MS = 1_000
    const val MAX_TIMEOUT_MS = 60_000
    const val TIMEOUT_STEP_MS = 1_000

    const val DEFAULT_MEMORY_BYTES = 64L * 1024 * 1024      // 64 MB
    const val MIN_MEMORY_BYTES = 16L * 1024 * 1024          // 16 MB
    const val MAX_MEMORY_BYTES = 512L * 1024 * 1024         // 512 MB
    const val MEMORY_STEP_BYTES = 16L * 1024 * 1024         // 16 MB steps

    // --- Console ---
    const val CONSOLE_MAX_ENTRIES = 1_000

    // --- Scripts ---
    // Not `const`: only primitives and String can be compile-time constants.
    val SCRIPT_EXTENSIONS = listOf("lua", "luau")
    const val DEFAULT_SCRIPT_EXTENSION = "luau"
    const val DEFAULT_SCRIPT_NAME = "script"
    const val DEFAULT_PROJECT_NAME = "Mis scripts"
    const val MAX_NAME_LENGTH = 60

    const val SAMPLE_SCRIPT = """-- Nexus Executor · script de ejemplo
local player = { name = "NexusUser", level = 12 }

print("¡Hola desde Nexus Executor!")
print("Jugador:", player.name, "nivel", player.level)

local function greet(who)
    return string.format("Bienvenido, %s", who)
end

warn(greet(player.name))

-- Devuelve un resultado que verás en la consola
return {
    engine = "Luau $LUAU_VERSION",
    ok = true,
    math = 2 ^ 10,
}
"""
}
