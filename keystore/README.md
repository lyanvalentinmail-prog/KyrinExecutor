# Keystore de release – Nexus Executor

Este directorio contiene el material de firma de los APK de release:

| Archivo | Contenido |
| --- | --- |
| `nexus-release.keystore` | Keystore JKS/RSA-2048 con el par de claves de firma (alias `nexus-release`, validez 10 000 días) |
| `keystore.properties` | Ruta, alias y contraseñas que lee `app/build.gradle.kts` |

## Cómo se usa

- `app/build.gradle.kts` carga `keystore/keystore.properties` si existe y crea el
  `signingConfig` del build type `release`. Si el archivo no existe (por ejemplo, un
  fork limpio), `assembleRelease` genera un APK **sin firmar**.
- En CI, el workflow `release.yml` firma automáticamente el APK con este keystore.

## Contexto de seguridad (decisión asumida)

La firma se mantendrá **estable** para que los usuarios puedan instalar actualizaciones
encima de versiones anteriores (Android exige la misma firma). Para que el flujo
funcionara sin configuración externa, el keystore y sus contraseñas están **versionados
en este repositorio**: cualquier persona con acceso al repo puede firmar APKs que
Android aceptará como actualizaciones legítimas de Nexus Executor.

Esto es aceptable para una herramienta de sideload personal. Si el proyecto crece:

1. Genera un keystore nuevo (`keytool -genkeypair ...`).
2. Guarda keystore + contraseñas en **GitHub → Settings → Secrets and variables → Actions**
   (`NEXUS_KEYSTORE_BASE64`, `NEXUS_KEYSTORE_PASSWORD`, `NEXUS_KEY_ALIAS`, `NEXUS_KEY_PASSWORD`).
3. Cambia `app/build.gradle.kts` para leerlos de `System.getenv()` y borra este
   directorio del historial de git (`git filter-repo`).

## Fingerprint (SHA-256)

```
A3:3C:3F:3D:97:0F:AA:7B:F0:D4:84:45:FA:42:CC:AA:8F:A3:C4:35:46:93:5F:35:EE:31:77:19:AC:C5:17:D6
```

Puedes verificar un APK descargado con:

```bash
apksigner verify --print-certs NexusExecutor-*.apk | grep SHA-256
```
