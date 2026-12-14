# Respaldo de /system/etc/hosts del reloj (2026-12-14)

`hosts` es el original: solo `127.0.0.1 localhost` (25 bytes, dueño 1000:1000, modo 644).

El 2026-12-14, con el OK del usuario, se agregaron al reloj estas dos líneas:

```
127.0.0.1		www.imcloud.com
127.0.0.1		imcloud.com
```

Motivo: el dominio imcloud.com es de un tercero desde 2016. Si el reloj tiene internet (Compartir
Internet del iPhone por Bluetooth PAN), imagent enviaría su id y contraseña a /imenterprise/confirmdevice
y pediría apps o firmware a /imenterprise/updatedevice.

Verificado con `InetAddress.getByName` en dalvikvm: www.imcloud.com e imcloud.com resuelven a 127.0.0.1.
El `ping` del reloj no sirve para probar: no lee hosts (falla incluso con localhost).

Restaurar:

```bash
adb -s 10.0.0.168:5555 push hosts /system/etc/hosts
adb -s 10.0.0.168:5555 shell busybox chown 1000:1000 /system/etc/hosts
adb -s 10.0.0.168:5555 shell chmod 644 /system/etc/hosts
adb -s 10.0.0.168:5555 shell sync
```
