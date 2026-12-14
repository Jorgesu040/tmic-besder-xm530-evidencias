---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de los scripts de arranque (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/{romfs/etc,user/bin,user/etc}"
temas: [firmware, arranque, root, ejecucion-codigo, firma]
status: pendiente
updated: 2026-12-06
sources:
  - "Scripts extraídos: /etc/inittab, /etc/init.d/rcS, /etc/init.d/dnode (mtd2 romfs); /usr/bin/app.sh, /usr/etc/loadmod, /usr/etc/loadpublic (mtd3 user); cotejados con el inventario el 2026-12-06"
  - "Lectura directa de los scripts (texto); binarios no ejecutados"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de los scripts de arranque (BESDER)

**Conclusión principal: el arranque da shell de root automático por UART sin contraseña, cablea la vía SD no autenticada de `dvrHelper`/`netinit`, y ejecuta como root cualquier `/mnt/custom/extapp.sh` presente en la partición de configuración (flash escribible). Los scripts no instalan ninguna clave pública RSA, lo que hace plausible que el bypass de firma de [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] (`no pub → skip`) esté activo en esta unidad.** Enlaza con [[02-Asignaturas/tmic/recursos/2026-12-06-dvrhelper-auditoria-logica|dvrHelper]].

## Cadena de arranque

- TMIC, 2026-12-06: `inittab` lanza `/etc/init.d/rcS` como sysinit y mantiene `::respawn:/sbin/getty -L ttyS000 115200 vt100 -n root -I "Auto login as root ..."`; la opción `-n` omite el prompt de login, por lo que la consola serie da shell de **root sin contraseña**. La línea `askfirst:/bin/sh` está comentada. Fuente: `romfs/etc/inittab`. [verificado]
- TMIC, 2026-12-06: `rcS` monta las particiones (`squashfs`/`cramfs` mtd3 en `/usr`, `cramfs` mtd4 en `/mnt/custom`, `jffs2` mtd5 en `/mnt/mtd`, con `flash_eraseall` de recuperación si el montaje jffs2 falla), carga módulos vía `/usr/etc/loadmod`, ejecuta `netinit` y finalmente `dvrHelper /lib/modules /usr/bin/app.sh 127.0.0.1 9578 1 &`. Fuente: `romfs/etc/init.d/rcS`. [verificado]
- TMIC, 2026-12-06: `app.sh` arranca `/usr/bin/Sofia` y gestiona logs (`sofia.log`, `halted.log`); `dvrHelper` actúa de supervisor que relanza `app.sh`. Fuente: `user/bin/app.sh`, `rcS`. [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: ejecución de código como root al arranque desde la partición de configuración: `rcS` hace `if [ -f /mnt/custom/extapp.sh ];then /mnt/custom/extapp.sh & fi`. `/mnt/custom` es flash escribible (mtd4); quien pueda escribir ahí (p. ej. por la vía de actualización o acceso físico) consigue ejecución persistente como root en cada arranque. Fuente: `rcS`. [verificado]
- TMIC, 2026-12-06: la vía SD no autenticada de `dvrHelper`/`netinit` (ejecución de `/home/sd_run.sh`, flasheo de `sd_upgrade_all.bin`) está efectivamente cableada en el arranque, porque `rcS` ejecuta `netinit` y `dvrHelper`. Confirma que el hallazgo de [[02-Asignaturas/tmic/recursos/2026-12-06-dvrhelper-auditoria-logica|dvrHelper]] no es código muerto. Fuente: `rcS`. [verificado]
- TMIC, 2026-12-06: ni `loadmod` ni `loadpublic` instalan una clave pública de verificación de firmware; `loadpublic` solo carga módulos de wifi/USB y utilidades (`custom_gpio.sh`, `routeswitch`). Esto encaja con el camino "no pub → skip check" de [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]]: si la clave no se instala por otra vía (fábrica en `/mnt/custom`), la verificación de firma se salta. Dónde (o si) se instala la clave queda por confirmar leyendo `/mnt/custom`. Fuente: `loadmod`, `loadpublic`. [pendiente]
- TMIC, 2026-12-06: `loadpublic` lee parámetros de motor de `/mnt/mtd/Log/motorset` y `/mnt/custom/CustomConfig/*.init` hacia `insmod kmotor.ko $motor_params`, pero esa línea está comentada; aun así es un patrón de interpolación de fichero de configuración en argumentos de `insmod` a vigilar si se reactiva. Fuente: `loadpublic` (`get_motor_params`). [supuesto]

## Cobertura y limitaciones

- TMIC, 2026-12-06: revisados `inittab`, `rcS`, `dnode`, `app.sh`, `loadmod`, `loadpublic` (todos P1 de arranque). No se ejecutó nada; la presencia real de `extapp.sh`, de la clave pública en `/mnt/custom` y el estado del flag `0x143` de Sofia requieren leer la partición `custom` de esta unidad u observación dinámica. Fuente: scripts de arranque. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] · [[02-Asignaturas/tmic/recursos/2026-12-06-dvrhelper-auditoria-logica|dvrHelper]] · [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
