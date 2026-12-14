---
type: recurso
sigla: TMIC
title: "TMIC · Dónde guarda los logs la cámara XM530"
status: cerrado
updated: 2026-12-11
sources:
  - "Sofia.bin (strings y xrefs; base 0x8000)"
  - "xmroot/mtd3/bin/app.sh y dvrHelper"
  - "Lectura en vivo en 10.0.0.39 (2026-12-11), usuario temporal eliminado después"
---

# Dónde guarda los logs la cámara XM530

## 1. Resumen

La cámara separa los logs entre **RAM (`/var`, se pierde al reiniciar)** y **flash (`/mnt/mtd`, jffs2, persiste)**.

- **Log vivo principal:** `/var/sofia.log` (lo abre `dvrHelper` y lo escribe `Sofia`).
- **Copia persistente al salir/crashear Sofia:** `/mnt/mtd/sofia.log`, hecha por `app.sh`.
- **Volcado de caída:** `/var/halted.log` → `/mnt/mtd/halted.log` (solo los últimos 20 KB).
- **Info anormal:** `/var/abnormalInfo/` (vacío en el snapshot; se llena en eventos).
- **Logs de error persistentes:** `/mnt/mtd/Config/RPSConnError.txt`, `/mnt/mtd/Config/WifiConnError.txt`.
- **Log de FTP/otros:** `/mnt/mtd/Log/Log` (`[probable]` FTP, por el string `Ftp: /mnt/mtd/Log/Log Open failed!`).
- **Wi-Fi:** `/var/tmp/wifi_list_log`, `/var/tmp/wlandebug`.

## 2. Evidencia estática

Strings de `Sofia` (vaddr; offset = vaddr − 0x8000):

| String | vaddr |
|---|---:|
| `/var/sofia.log` | `0x43697f` (string `cat /var/sofia.log`) |
| `/mnt/mtd/sofia.log` | `0x3ea5bd` |
| `/var/abnormalInfo` | `0x3ea5ab` |
| `/var/abnormalInfo/sofia.log` | `0x3ea5d0` |
| `/mnt/mtd/halted.log` | `0x3ea5ec` |
| `/var/abnormalInfo/halted.log` | `0x3ea600` |
| `/mnt/mtd/Config/sofia.log` | `0x3ea537` |
| `/mnt/mtd/Log/Log` | `0x3ea500` |
| `/mnt/mtd/Log/ns` | (archivo vivo; no string de log) |
| `/mnt/mtd/Config/RebootAbnormal` | `0x3eef8c` |
| `/var/abnormalInfo/kmsg.log` | `0x3f61cc` |
| `/var/abnormalInfo/appNoBitrate.log` | `0x3f61e7` |
| `/var/abnormalInfo/dmesg.txt` | `0x430312` |
| `/var/tmp/wpa.log`, `/var/tmp/wpa2.log` | `0x43038e`/`0x4303b5` |
| `/mnt/mtd/Log/ipsee.txt` | `0x4185ba` |
| `/mnt/mtd/Log/TelPubBase` | `0x440281` |

`app.sh`:

```sh
/usr/bin/Sofia
touch /mnt/mtd/Config/maintain
echo 1 > /mnt/mtd/Config/RebootAbnormal
cp /var/sofia.log /mnt/mtd/sofia.log
dmesg > /var/halted.log
date >> /var/halted.log
cat /proc/umap/* >> /var/halted.log
cat /proc/meminfo >> /var/halted.log
tail -c 20480 /var/halted.log > /mnt/mtd/halted.log
```

`dvrHelper` contiene `open /var/sofia.log` y `Cannot connect with %s to send log.`.

## 3. Evidencia en vivo (2026-12-11)

Con un usuario temporal de solo lectura:

```text
-rwxrwxrwx  10849  /var/sofia.log
/var/halted.log: No such file or directory
/var/abnormalInfo: vacío
/mnt/mtd/sofia.log: No such file or directory
/mnt/mtd/halted.log: No such file or directory
/mnt/mtd/Config/sofia.log: No such file or directory
```

`/mnt/mtd/Log`:

```text
Log          4124 B   (probable FTP)
ns             59 B   modo 600; estado/credencial, no log
adpw           64 B   estado, no log
SysTime        12 B
cloudExAbility 12 B
producerInfo   41 B
```

`/mnt/mtd/Config`:

```text
RPSConnError.txt   2489 B
WifiConnError.txt  2476 B
```

`/var/tmp`:

```text
wifi_list_log  570 B
wlandebug      438 B
```

## 4. Persistencia y recuperación

- `/var` es **ramfs**: `/var/sofia.log`, `/var/halted.log` y `/var/abnormalInfo/` se pierden al reiniciar.
- `/mnt/mtd` es **jffs2**: `sofia.log`, `halted.log`, `RPSConnError.txt`, `WifiConnError.txt` y `Log/Log` persisten.
- `app.sh` solo copia `sofia.log`/`halted.log` cuando Sofia termina; en un arranque normal con Sofia viva, esas copias pueden no existir.
- Si Sofia cae, el watchdog reinicia; `app.sh` debería dejar `/mnt/mtd/sofia.log` y `/mnt/mtd/halted.log` (últimos 20 KB).
- `RebootAbnormal` y `maintain` son flags de estado, no logs.

## 5. Cómo leerlos desde consola de diagnóstico

Desde una sesión root de diagnóstico en el laboratorio se inspeccionaron las rutas en caliente y persistentes:

```sh
ls -l /var/sofia.log /mnt/mtd/sofia.log /mnt/mtd/halted.log /var/abnormalInfo /mnt/mtd/Log
cat /var/sofia.log
```

No subir estos logs a servicios externos: pueden contener MAC, serial, IP, SSID, rutas y tokens de sesión. El usuario temporal de prueba se eliminó al finalizar; la cámara quedó solo con `admin`.

## 5.2 Limpieza de registros tras las pruebas

*(Las órdenes de automatización interna se retienen hasta divulgación responsable.)*

Rutas de registro que se truncaron o limpiaron al restaurar el estado limpio de la unidad:

- `/var/sofia.log` (truncar)
- `/var/halted.log`, `/var/Sofia.log`
- `/mnt/mtd/sofia.log`, `/mnt/mtd/halted.log`, `/mnt/mtd/Config/sofia.log`
- `/mnt/mtd/Log/Log`, `/mnt/mtd/Log/ipsee.txt`
- `/mnt/mtd/Config/RPSConnError.txt`, `/mnt/mtd/Config/WifiConnError.txt`
- `/var/tmp/wifi_list_log`, `/var/tmp/wlandebug`
- `/tmp/abnormalInfo/appNoBitrate.log`
- contenido de `/var/abnormalInfo/*`

No se tocan `/mnt/mtd/Log/ns` ni `adpw` (estado/credenciales, no logs). Tras reiniciar, `OPLogQuery` mostró **8 entradas nuevas** y **0 de `tmictest`**; la cámara quedó solo con `admin`.

Cuidado: el borrado es destructivo para los logs. No afecta a configuración, cuentas ni firmware.

## 5.1 Log de la UI `Setting > Info > LOG`

El listado de la UI (entradas `Log In[Username or password is incorrect] tmictest,DV...`) es el **log de auditoría/eventos**, no el `/var/sofia.log` de depuración.

- Almacenamiento: **`/mnt/mtd/Log/Log`** `[probable, alta confianza]`.
- Es el único archivo grande de log en flash: **4.124 B** en el snapshot.
- Empieza por `1f 8b 08`, es decir, está **comprimido con gzip**. Sofia lo descomprime internamente; `/bin/busybox` de esta build **no tiene applet gzip**, por eso no se puede volcar con `gzip -dc` desde la shell.
- Una descarga directa por el HTTPD interno se corta en 2.619 B porque sirve el binario como C-string y se detiene en el primer NUL; no es el tamaño real.
- La UI lo consulta por DVRIP (`OPLogQuery`) y ofrece **Log Export** y **Remove**; `Remove` debería limpiar/reescribir este almacén.
- Persiste en `/mnt/mtd` (jffs2); no se pierde al reiniciar.
- `/mnt/mtd/Log/ns` (59 B) y `adpw` (64 B) no son este log.

Por tanto: **log de auditoría de la UI → `/mnt/mtd/Log/Log`**; **log de depuración → `/var/sofia.log`**. Son dos cosas distintas.

**Descarga limpia por DVRIP:** no hace falta decodificar el binario. El comando `OPLogQuery` (MsgId **1442**) devuelve las mismas entradas que la UI. Consulta usada:

```json
{"Name":"OPLogQuery","SessionID":"0x...","OPLogQuery":{
  "BeginTime":"2026-12-11 00:00:00",
  "EndTime":"2026-12-12 00:00:00",
  "LogPosition":0,
  "Type":"LogAll"}}
```

Respuesta: `Ret:100`, lista `OPLogQuery` con 128 entradas; cada una tiene `Position`, `Time`, `Type`, `User`, `Data`. Formato de `Data`:

```text
usuario,transporte:IP,Ret
tmictest,DVRIP-Web:10.0.0.36,205
```

En el snapshot: **128 entradas**, **119 de `tmictest`**, primera a las `03:17:42`. Exportado a:

```text
logs-camara-2026-12-11.csv  (no publicado)
logs-camara-2026-12-11.json (no publicado)
```

Los logs contienen IP de origen y usuarios; no subirlos a servicios externos.

## 6. Conclusión

El log principal en caliente es **`/var/sofia.log`**. Las copias persistentes son **`/mnt/mtd/sofia.log`** y **`/mnt/mtd/halted.log`**, creadas por `app.sh` al terminar Sofia. `/var/abnormalInfo/` es el directorio de volcados anormales. El log que muestra la UI `Setting > Info > LOG` es **`/mnt/mtd/Log/Log`** (comprimido, persistente); no es lo mismo que `/var/sofia.log`. El resto de `/mnt/mtd/Log` son archivos de estado, no logs.
