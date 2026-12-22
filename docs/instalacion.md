# Instalación de Nexus Executor

## Requisitos

| Elemento | Versión |
| --- | --- |
| Sistema operativo del dispositivo | Android 7.0+ (API 24); recomendado Android 8+ |
| JDK | 17 (Temurin/OpenJDK) |
| Android SDK | Platform 35 |
| Android NDK | 26.3.11579264 |
| CMake | 3.22.1 |
| Gradle | 8.9 (usado vía wrapper incluido) |
| Android Studio | Ladybug o superior (opcional, para compilar localmente) |

---

## Opción A — Instalar el APK desde GitHub Releases

1. Abre la pestaña **Releases** del repositorio
   (`https://github.com/lyanvalentinmail-prog/KyrinExecutor/releases`).
2. Descarga el asset `NexusExecutor-<tag>-release.apk` del release más reciente.
3. Instálalo en tu dispositivo Android 7.0+ (API 24+). Si el sistema lo pide,
   activa “Instalar apps de orígenes desconocidas” para tu gestor de archivos.
4. El APK de release está **firmado con clave estable**: puedes instalar nuevas
   versiones encima de las anteriores sin desinstalar.

Los releases se publican automáticamente desde GitHub Actions:

- **Por tag**: `git tag v1.0.1 && git push origin v1.0.1` → workflow *Release APK*.
- **Manual**: pestaña Actions → *Release APK* → *Run workflow* (tag opcional).

También puedes descargar builds de prueba desde **Actions → CI → Artifacts**
(`NexusExecutor-debug-<sha>`, APK de debug sin firma de release).

---

## Bola flotante sobre Roblox (overlay)

La app puede flotar sobre Roblox con una **bola arrastrable** que abre el executor
(ventana con X para cerrar). Configúrala desde **Ajustes → Bola flotante**:

1. Activa el **switch de la bola flotante**.
2. **Concede “Superponer sobre otras apps”** (pantalla del sistema).
3. **Activa la detección de partida** (Ajustes de accesibilidad → Nexus Executor →
   activar). La detección solo lee el nombre de la ventana activa; no recoge contenido.
4. Entra a una partida de Roblox: aparece la bola. **Tócala** para abrir el executor;
   **arrastrala** para moverla; la **X** cierra la ventana (la bola queda).

Notas:

- Si la detección de partida no está activa, puedes usar **“Mostrar también en el
  menú”** para que la bola aparezca con Roblox abierto.
- “Última ventana de Roblox” en Ajustes muestra qué ventana detectó (útil para
  ajustar la detección).
- Los scripts se ejecutan en el motor de Nexus; la bola es un asistente flotante
  y **no modifica Roblox**.

---

## Opción B — Compilar desde el código fuente

### 1. Clonar

```bash
git clone https://github.com/lyanvalentinmail-prog/KyrinExecutor.git
cd KyrinExecutor
```

### 2. Instalar el toolchain

Con Android Studio: **SDK Manager → SDK Tools** → marca:

- **NDK (Side by side)** → `26.3.11579264`
- **CMake** → `3.22.1`
- **Android SDK Platform 35**

Sin Android Studio (cmdline-tools):

```bash
sdkmanager "platforms;android-35" "build-tools;35.0.0" \
           "ndk;26.3.11579264" "cmake;3.22.1"
sdkmanager --licenses
```

Asegúrate de tener `JAVA_HOME` apuntando a un JDK 17.

### 3. Integrar Luau (fetch fijado a 0.751)

```bash
./scripts/fetch_luau.sh
```

Descarga la VM oficial desde `codeload.github.com` y verifica que el tag no se haya
movido respecto al commit fijado en el script. Los fuentes quedan en
`native/src/main/cpp/luau/` (ignorado por git).

### 4. Compilar

```bash
./gradlew assembleDebug
```

APK resultante:

```
app/build/outputs/apk/debug/app-debug.apk
```

### 5. Verificar (lo mismo que hace CI)

```bash
./gradlew lintDebug testDebugUnitTest   # Kotlin: lint + unit tests
./scripts/test_native.sh                # C++: motor + Luau en el host
```

### 6. Instalar en un dispositivo conectado (adb)

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Opción C — Compilar solo el motor nativo (sin Android)

Útil para desarrollar el motor C++:

```bash
./scripts/test_native.sh
```

Compila `kyrin_engine.cpp` + Luau con CMake/g++ y ejecuta la suite
(`native/tests/engine_tests.cpp`): print/warn, errores, timeout, cancelación,
límite de memoria, persistencia de globales, UTF-8, etc.

---

## Solución de problemas

| Problema | Solución |
| --- | --- |
| `Luau sources not found` | Ejecuta `./scripts/fetch_luau.sh` |
| `CMake was not found` o versión distinta | Instala CMake 3.22.1 desde SDK Manager |
| `NDK not found` / `android.ndkVersion` | Instala `ndk;26.3.11579264` con sdkmanager |
| `JAVA_HOME is not set` | Exporta `JAVA_HOME` a un JDK 17 |
| El APK se bloquea al instalar | Activa “instalar apps desconocidas” para tu gestor |
| El script se detiene con “tiempo agotado” | Sube el límite en **Ajustes → Tiempo máximo** (máx. 60 s) |
| “Límite de memoria” | Sube **Ajustes → Memoria máxima** (máx. 512 MB) o simplifica el script |
