# Respaldo de Facebook, Twitter e Instagram del reloj real

Sacado del reloj (10.0.0.168) el 2026-12-12, justo antes de borrar las 3 apps.

- `system_app/`: los APK de `/system/app` (p5). Su md5 coincide con `trabajo/p5/arbol/app/`.
- `dalvik-cache/`: sus `classes.dex` de `/data/dalvik-cache`.
- `data_data/`: sus carpetas de `/data/data` (bases y preferencias de 2014; datos personales).
- `data_system/packages.xml`: el `packages.xml` de antes del borrado.

Para restaurarlas: con el framework parado (`adb shell stop`), devolver los APK a `/system/app`
(dueño 1000:1000, modo 666 como estaban), las carpetas a `/data/data` con su uid
(facebook 10000, instagram 10016, twitter 10024) y `adb shell start`. Los originales completos
siguen en `particiones/` y `respaldo_emmc/`.
