---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de lógica de armbenv (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/bin/armbenv"
temas: [firmware, ingenieria-inversa, u-boot, entorno, memoria]
status: pendiente
updated: 2026-12-06
sources:
  - "ELF /usr/bin/armbenv, 5648 B, ARM 32-bit LSB, dinámico (uClibc), stripped, SHA-256 1a2d3e72614e30e09998bc6358bdb4815cdea3b6b04624051f84d3fb3020af86; cotejado el 2026-12-06"
  - "Análisis estático con radare2 5.5.0 en WSL (izz, aa, pdf de main y del setter); binario no ejecutado"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de lógica de armbenv (BESDER)

**Conclusión principal: `armbenv` es la utilidad de usuario que lee (`-r`) y escribe (`-s para valor`) el entorno de arranque de U-Boot ("armboot") a través de las funciones `setbenv`/`envgetvalue` de `libdvr.so`. Los parámetros aceptados son una lista blanca que NO incluye `bootcmd` ni `bootargs` (no se puede reescribir la orden de arranque por esta vía), pero sí `bootdelay` y parámetros de red/hardware. El defecto de lógica/seguridad es que el camino de escritura compone `"%s=%s"` con `sprintf` sobre un buffer de pila de solo 0x40 (64) bytes sin comprobar la longitud del valor, lo que es un desbordamiento de pila si el valor supera ~58 bytes.** Se relaciona con la cadena de confianza de arranque de [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|arranque]].

## Identificación

- TMIC, 2026-12-06: `/usr/bin/armbenv`, ELF ARM 32-bit, dinámico (uClibc), stripped, 5648 B, SHA-256 `1a2d3e72…3020af86`. Enlaza `libdvr.so` (de donde importa `setbenv` y `envgetvalue`), `libXMcrypto.so`, `libjson.so.0` y `libpthread`. Uso: `-r` muestra el entorno armboot, `-s [para] [value]` fija un parámetro. Fuente: `is`/`izz` de `armbenv`, `main` 0x863c. [verificado]

## Lógica de decisión

- TMIC, 2026-12-06: `main` (0x863c) exige `argc>1`; compara `argv[1]` contra `-r` (0x846) y `-s` (0x829); para `-s` exige `argc==4` (`cmp r5, 4`), es decir `armbenv -s <para> <value>`; en otro caso imprime el uso. Fuente: `main` 0x8660-0x86ac. [verificado]
- TMIC, 2026-12-06: los parámetros que `-s` reconoce son una **lista blanca** por nombre (comparación `strcmp` sucesiva): `bootdelay`, `baudrate`, `ipaddr`, `netmask`, `ethaddr`, `icache`, `dcache`, `wbuffer`, `mtdfix`, `xmuart`, `HWID`, `ob_start`, `ob_data`, `appauto`, `log_serverip`, `xmauto`; un nombre fuera de la lista da "Unknow parameter". No aparecen `bootcmd` ni `bootargs`, por lo que **esta herramienta no reescribe la orden de arranque** de U-Boot directamente. Fuente: cadenas de `.rodata` (0x8e11-0x8ea8) y los `strcmp` de `main`. [verificado]
- TMIC, 2026-12-06: `bootdelay` SÍ es escribible, lo que permite alterar la ventana de autoboot de U-Boot (p. ej. ponerla a 0 para ocultar el prompt, o alargarla); `appauto`/`log_serverip` también escriben a `/mnt/mtd/Log/LogConfig.cf`. Cambiar estos parámetros requiere ya ejecutar `armbenv` como root (trivial por UART, ver [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|arranque]]). Fuente: `main`, `.rodata`. [verificado]

## Hallazgo de seguridad: sprintf sin acotar en el setter

- TMIC, 2026-12-06: el setter genérico (0x8a48) hace `sub sp, sp, 0x40` (buffer de pila de 64 bytes) y luego `sprintf(sp, "%s=%s", para, value)` (fmt `%s=%s` en 0x8e75) seguido de `setbenv(sp)`; **no comprueba la longitud de `value`** (ni de la pareja `para=value`) antes del `sprintf`. Como `value` viene de `argv[3]` sin límite, un valor de más de ~58 bytes desborda el buffer de 0x40 y machaca el `lr`/`r4` guardados (la función hace `push {r4, lr}`), es decir un desbordamiento de pila con posible control de flujo. Fuente: `armbenv` setter 0x8a48-0x8a6c. [verificado]
- TMIC, 2026-12-06: impacto: `armbenv` es root, así que el desbordamiento no cruza por sí mismo una frontera de privilegio (quien lo ejecuta ya es root por UART). El riesgo real solo aparecería **si un componente privilegiado pasara un valor de origen externo a `armbenv -s`**. Fuente: `armbenv`, correlación. [verificado]
- TMIC, 2026-12-06: rastreados los llamadores en todo el rootfs: la cadena `armbenv` **no aparece en ningún fichero** (ni scripts ni binarios), es decir ningún `system("armbenv …")` ni invocación por nombre; y la función de librería que usa (`setbenv`) solo la referencian `armbenv` y `libdvr.so` —`Sofia` **no importa `setbenv` ni referencia `armbenv`**—. Conclusión: nada del firmware alimenta `armbenv -s` con entrada externa; el desbordamiento del `sprintf` es un defecto **solo local y post-root** (ejecución manual por consola), no alcanzable por red con lo observado. Fuente: `grep -rla armbenv/setbenv` en romfs+user, `izz` de `Sofia`. [verificado]

## Internos del entorno U-Boot en libdvr (`src/misc/env.c`)

- TMIC, 2026-12-06: trazadas en `libdvr.so` las funciones que `armbenv` envuelve. El módulo `env.c` exporta `env_init`, `setbenv`, `envgetvalue`/`envgetvalue_t`, `set_uboot_env`, `save_uboot_env`, `get_boot_env` y privadas `do_setenv`, `do_saveenv`, `envmatch`, `crc32.constprop.1`, con globales `g_envptr`, `boot_env_offset`, `boot_env_bak_offset`, `boot_env_size`. El entorno reside en **`/dev/mtd0`** (cadena en `env.c`) y hay un **offset de respaldo** (`boot_env_bak_offset`), es decir el formato de entorno redundante de U-Boot (copia principal + copia de seguridad). Fuente: `is` de `libdvr.so`, cadenas `/dev/mtd0`, `env.c`. [verificado]
- TMIC, 2026-12-06: `do_saveenv` (0xff60) borra y reescribe el bloque de entorno con `ioctl` de MTD (p. ej. `MEMERASE`, códigos `0x40104da6`/`0x40104d14`) y la integridad del bloque es un **CRC32** (`crc32.constprop.1`, 0x100f0), sin firma ni HMAC. Al escribir se **recalcula el CRC**, por lo que cualquier escritura desde userspace-root produce un entorno con CRC válido: integridad sí, autenticidad no, igual que la imagen de firmware. Fuente: `do_saveenv`, `crc32.constprop.1`. [verificado]
- TMIC, 2026-12-06: la lista blanca de parámetros (sin `bootcmd`/`bootargs`) es una restricción **solo de la CLI `armbenv`**; la API de libdvr `set_uboot_env`/`do_setenv` es el setter genérico de U-Boot, así que un componente root que la use directamente podría fijar variables arbitrarias (incluidas `bootcmd`/`bootargs`), reescribiendo la orden de arranque con solo integridad CRC. En esta unidad el único consumidor hallado de la API es `armbenv` (ver abajo), que sí filtra. Fuente: símbolos `do_setenv`/`set_uboot_env` de `libdvr.so`, correlación con la CLI. [supuesto]

## Cobertura y limitaciones

- TMIC, 2026-12-06: análisis estático de `main`, del setter y de los símbolos de `env.c` en `libdvr.so` (partición `/dev/mtd0`, CRC32, respaldo). No se desensambló byte a byte `do_setenv` para confirmar si filtra nombres de variable. No se ejecutó el binario. La alcanzabilidad externa quedó resuelta (ningún proceso alimenta `armbenv -s`). Fuente: `armbenv`, `libdvr.so`. [verificado]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|Arranque]] · [[02-Asignaturas/tmic/recursos/2026-12-06-libdvr-auditoria-logica|libdvr]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|Síntesis]].
