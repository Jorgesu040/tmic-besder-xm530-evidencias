---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de lógica de dvrHelper (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/bin/dvrHelper"
temas: [firmware, ingenieria-inversa, arranque, sd, ejecucion-codigo]
status: pendiente
updated: 2026-12-06
sources:
  - "ELF /usr/bin/dvrHelper (= /usr/bin/netinit), SHA-256 4f6c9bb28a227f5f4c154b6a6591b700271910dc7bba04754d67692b1927bd4c, cotejado contra el inventario el 2026-12-06"
  - "Descompilación estática con radare2 5.5.0 en WSL (pdc/pdf); binario stripped, símbolos del PLT por import"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de lógica de dvrHelper (BESDER)

**Conclusión principal: dvrHelper monta una tarjeta SD insertada y, sin autenticación, ejecuta `/home/sd_run.sh` con `/bin/sh` y puede flashear `/home/sd_upgrade_all.bin`. Es una vía de ejecución de código y de actualización de firmware por medio extraíble que solo exige acceso físico. Las llamadas a `system`/`popen` usan cadenas fijas, por lo que no hay inyección de comandos por configuración.** `dvrHelper` es idéntico byte a byte a `netinit`. Continúa el análisis de [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]] y [[02-Asignaturas/tmic/recursos/2026-12-06-libxmcrypto-auditoria-logica|libXMcrypto]].

## Identificación

- TMIC, 2026-12-06: `/usr/bin/dvrHelper`, ELF ARM, dinámico, stripped, 90 funciones; enlaza `libdvr.so`, `libXMcrypto.so`, `libjson.so.0`, `libpthread.so.0`, `libc.so.0`; sin RELRO. SHA-256 `4f6c9bb2…1927bd4c`, idéntico a `/usr/bin/netinit`. [verificado]
- TMIC, 2026-12-06: `main` llama (0x955c) a `fcn.0000b114` (0xb114, 1572 bytes), que concentra todas las llamadas a `system`, `popen` y `execl`; el resto de funciones son configuración de red, JSON y envoltorios de `libdvr`. Fuente: xrefs a los PLT de `system`/`popen`/`execl`, todos en `fcn.0000b114`. [verificado]

## Ejecución de comandos (fcn.0000b114)

- TMIC, 2026-12-06: los argumentos de `system`/`popen` son cadenas fijas del binario: `lsmod | grep ^sdio0_sd`, `lsmod | grep ^sdio1_sd`, `dmesg | grep 'new freq 195312'`, `cp /bin/upgrader /var/upgrader`, `timetest`, `rmmod xm_wdt`; no se construyen con datos externos, por lo que no hay inyección de comandos. Fuente: `fcn.0000b114`. [verificado]
- TMIC, 2026-12-06: la función detecta la SD por `lsmod`/`dmesg`, y después monta `/dev/mmcblk0p1` (o `/dev/mmcblk0`) en `/home` como `vfat` con `mount(...,4,...)`. Fuente: `fcn.0000b114` (0xb52c-0xb5a8). [verificado]
- TMIC, 2026-12-06: si existe `/home/sd_upgrade_all.bin` y el contenido de `/home/mac` coincide (`memcmp` de 0x11 bytes) con la MAC del dispositivo (`NetGetMAC`), copia `/bin/upgrader` a `/var/upgrader` y ejecuta `execl("/var/upgrader","upgrader","file","/home/sd_upgrade_all.bin")`, es decir flashea esa imagen por la ruta de fichero de upgrader. Fuente: `fcn.0000b114` (0xb5c8-0xb2fc). [verificado]
- TMIC, 2026-12-06: si existe `/home/sd_run.sh`, ejecuta `system("rmmod xm_wdt")` y luego `execl("/bin/sh","sh","/home/sd_run.sh")`; este camino no comprueba la MAC ni ninguna otra credencial. Fuente: `fcn.0000b114` (0xb688-0xb6e4). [verificado]
- TMIC, 2026-12-06: los indicadores `/mnt/mtd/factorytest_flag` y `/mnt/mtd/Config/LP_NetWorkConfiged` gobiernan otras ramas pero no bloquean la lógica de la SD, que se alcanza cuando hay controladora SD y se monta la tarjeta. Fuente: `fcn.0000b114` (0xb1a8-0xb1f4). [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: existe ejecución de código no autenticada por medio extraíble: una SD con `/home/sd_run.sh` se ejecuta como script de shell en el arranque, sin comprobación de MAC ni credencial; con acceso físico equivale a control total del dispositivo. Fuente: `fcn.0000b114`. [verificado]
- TMIC, 2026-12-06: la actualización de firmware por SD (`sd_upgrade_all.bin`) sí exige que `/home/mac` coincida con la MAC del equipo, pero la MAC no es secreta (está impresa y es visible en la red), por lo que es una atadura débil; además la imagen solo pasa las comprobaciones de la ruta de fichero de upgrader (magic, buildid, CRC), sin firma. Fuente: `fcn.0000b114`, [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]]. [verificado]
- TMIC, 2026-12-06: asimetría de controles: el flasheo por SD está atado a la MAC pero la ejecución de `sd_run.sh` no exige nada; el camino más potente (shell) es el menos protegido. Fuente: `fcn.0000b114`. [verificado]
- TMIC, 2026-12-06: la explotabilidad real en esta unidad depende de que exista ranura o controladora SD accesible físicamente; el modelo mini-cube examinado podría no exponerla. Requiere comprobación del hardware. Fuente: ficha de hardware de la cámara. [pendiente]

## Cobertura

- TMIC, 2026-12-06: de 90 funciones, la superficie de ejecución de comandos está aislada en `fcn.0000b114` (confirmado por los xrefs a los PLT de `system`/`popen`/`execl`); las demás son configuración de red (`NetSendarp`, `NetGetMAC`, gateway, `inet_addr`/`connect` para envío de log), parseo JSON y envoltorios de `libdvr`, sin construir comandos. El análisis se centró en la función de ejecución por ser donde reside el riesgo de lógica. Fuente: `dvrHelper`. [verificado]

## Limitaciones

- TMIC, 2026-12-06: descompilación estática con radare2 5.5.0; binario stripped (nombres del PLT por importación); no se ejecutó. La presencia física de SD y el momento exacto de ejecución en el arranque requieren observación en el dispositivo. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]] · [[02-Asignaturas/tmic/recursos/2026-12-06-libxmcrypto-auditoria-logica|libXMcrypto]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
