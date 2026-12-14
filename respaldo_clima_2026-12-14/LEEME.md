# Respaldo de la base del clima del reloj (2026-12-14)

Copia de `/data/data/it.kynetics.imwatch.weather/` (`databases/imwatch_weather.db` y `shared_prefs/`) tomada
antes de instalar Clima directo. Tenía los datos viejos del 15-ago-2014 (Monterrey, New York, Las Vegas).
No hace falta restaurarla: Clima directo reemplaza la tabla en cada actualización. Para quitar Clima directo:

```bash
adb -s 10.0.0.168:5555 uninstall mx.consultware.clima
```
