# Nexus Executor

**Nexus Executor** es una aplicación Android para el ecosistema de Roblox: un executor con
interfaz de editor **Luau**, administración de scripts por proyectos, consola de registros y
un motor de ejecución basado en la **VM oficial de Luau** compilada con C++ / Android NDK.

> El motor ejecuta **Luau estándar** en un estado aislado con límites de tiempo y memoria.
> No inyecta APIs del cliente de Roblox: los scripts que usan la API de Roblox se desarrollan
> aquí y se exportan a Roblox Studio (`.luau`).

---

## Características

| Área | Implementación |
| --- | --- |
| Interfaz | Jetpack Compose, tema **AMOLED negro + violetas**, animaciones, barra inferior (Inicio · Editor · Scripts · Ajustes) |
| Editor Luau | Resaltado de sintaxis (lexer propio), numeración de líneas, selección/edición, **autocompletado** (palabras clave, builtins, librerías `string.*`/`table.*`/…) |
| Motor | VM oficial **Luau 0.751** vía C++ + NDK (`libnexus_luau.so`), ejecución **asíncrona**, captura de `print`/`warn`, resultados `return`, errores con línea, **límite de tiempo** y **límite de memoria**, cancelación, reinicio del estado |
| Consola | Registros info/resultado/aviso/error, filtros por nivel, historial (1000 entradas), limpieza |
| Scripts | Proyectos, crear/renombrar/eliminar, guardar/abrir, recientes, **importar** `.lua`/`.luau` y **exportar** por SAF (sin permisos) |
| Ajustes | Timeout 1–60 s, memoria 16–512 MB, limpiar consola, reiniciar motor, acerca de |
| Bola flotante | Estilo Delta: **bola violeta arrastrable** que aparece al entrar en una partida de Roblox (detección por servicio de accesibilidad), al tocarla se abre el **executor flotante** con editor/scripts/consola y **X para cerrar**; ejecuta en el motor de Nexus sin modificar Roblox |
| CI | GitHub Actions: compilar C++, integrar Luau (fetch fijado), verificar Kotlin (lint + tests), generar APK, publicarlo como artifact |

---

## Estructura del repositorio (módulos Gradle)

```
Nexus Executor/
├── app/           # Activity, navegación, pantallas, ViewModels, graph de dependencias
├── ui/            # Tema AMOLED (colores, tipografía) y componentes compartidos
├── editor/        # Lexer Luau, autocompletado, componente de editor Compose (+ tests)
├── luau-engine/   # API Kotlin asíncrona del motor, JNI, resultados (+ tests)
├── console/       # ConsoleStore (historial/filtros) y panel Compose (+ tests)
├── scripts/       # ScriptRepository: proyectos, import/export, recientes (+ tests)
├── storage/       # Persistencia en archivos JSON + SharedPreferences (+ tests)
├── native/        # Código C++: motor (kyrin_engine), puente JNI y CMake
│   └── src/main/cpp/luau/   # VM oficial de Luau (fetch, git-ignored)
├── config/        # NexusConfig: límites, versiones, constantes
├── overlay/       # Bola flotante: servicio de ventana, detección de partidas de Roblox, ventana Compose (+ tests)
├── scripts/       # fetch_luau.sh (integración fijada), test_native.sh
└── .github/workflows/build.yml
```

---

## Instalación y compilación

Guía completa en **[docs/instalacion.md](docs/instalacion.md)**. Resumen:

### Opción A — Descargar el APK de GitHub Releases (sin Android Studio)

1. Abre la pestaña **Releases** → `…/releases` y descarga
   `NexusExecutor-<tag>-release.apk` del release más reciente.
2. Instala el APK en tu dispositivo Android (8.0+, API 26+ recomendado; mínimo API 24).
   Activar “Instalar apps de orígenes desconocidos” cuando lo pida el sistema.
3. El release está **firmado con clave estable** → las siguientes versiones se instalan
   encima sin desinstalar.

**Publicar una release** (lo hace el workflow `Release APK`):

```bash
git tag v1.0.1 && git push origin v1.0.1     # por tag
# o bien: Actions → Release APK → Run workflow (manual, tag opcional)
```

### Opción B — Compilar localmente

```bash
# Requisitos: JDK 17, Android SDK + NDK 26.3.11579264 + CMake 3.22.1 (Android Studio los instala)
./scripts/fetch_luau.sh        # integra Luau 0.751 en native/src/main/cpp/luau
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew lintDebug testDebugUnitTest   # verificación Kotlin
```

### Tests del motor (sin Android SDK)

```bash
./scripts/test_native.sh       # compila el motor con CMake/g++ y ejecuta 43+ checks
```

---

## Cómo funciona la ejecución

1. **EXECUTE** → `EditorViewModel` lanza `LuauEngine.execute()` en `Dispatchers.IO`.
2. El puente JNI llama a `nexus::Engine::execute()` en C++:
   `luau_compile` → `luau_load` → `lua_pcall` sobre un `lua_State` propio.
3. Un **allocator** limita la memoria (fallo → `LUA_ERRMEM` controlado) y un
   **interrupt callback** corta por tiempo o cancelación en el siguiente safepoint.
4. `print`/`warn` se capturan a C++ y vuelven a la **consola**; lo mismo los valores
   `return` y los errores con su línea (`nexus:1: …`).
5. Resultado parseado en Kotlin (`ExecutionResult`) y publicado en UI + consola.

## Permisos

La app **no solicita ningún permiso**: la importación/exportación usa el
Storage Access Framework (pickers del sistema) y los scripts se guardan en el
almacenamiento privado. No hay acceso a red.

## Licencia del motor

Luau está bajo licencia MIT ([LICENSE.txt](native/src/main/cpp/luau/LICENSE.txt) tras el fetch)
© Roblox Corporation. El resto del código es del repositorio.
