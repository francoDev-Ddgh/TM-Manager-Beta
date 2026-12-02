# TMP File Manager

File manager dual para Android con acceso a `/data/local/tmp` vía Shizuku y `/sdcard` como puente de transferencia.

## Características

- **Dos pantallas deslizables**: `/data/local/tmp` (vía Shizuku UserService) y `/sdcard/` (acceso directo con MANAGE_EXTERNAL_STORAGE).
- File manager completo en ambas pantallas: listar, navegar, crear carpeta, renombrar, eliminar, copiar, mover, comprimir, descomprimir, selección múltiple.
- Compresión `.zip` (crear y extraer). Extracción `.rar` (solo lectura, licencia RARLAB no permite crear).
- Papelera dual unificada: soft-delete a `.trash` en cada origen, vista combinada en Ajustes → Papelera.
- Transferencias grandes entre fuentes con streaming real, pausar/reanudar, archivos `.part` + metadata `.part.meta`, Foreground Service con notificación.

## Requisitos

- Android 11 (API 30) o superior.
- [Shizuku](https://github.com/RikkaApps/Shizuku) instalado y corriendo para acceder a `/data/local/tmp`.
- Permiso `MANAGE_EXTERNAL_STORAGE` para acceder a `/sdcard`.

## Compilar

```bash
./gradlew assembleRelease