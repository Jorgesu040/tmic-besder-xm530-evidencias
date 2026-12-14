---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Clasificación de isp y debug (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/bin/{isp,debug}"
temas: [firmware, ingenieria-inversa, triage]
status: pendiente
updated: 2026-12-06
sources:
  - "ELF /usr/bin/isp (619731 B) y /usr/bin/debug (131216 B), ARM 32-bit, dinámicos, stripped; cotejados contra el inventario el 2026-12-06"
  - "Análisis estático con radare2 5.5.0 en WSL (izz, ii, aaa, pD); binarios no ejecutados"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Clasificación de isp y debug (BESDER)

**Conclusión principal: ni `isp` ni `debug` contienen lógica de actualización de firmware, flasheo, ni ejecución de comandos derivada de entrada externa. Se descartan como objetivos de la auditoría de fallos de lógica del actualizador. Quedan como superficies separadas (no de actualización): el IPC local de depuración de `isp` y el protocolo "Debug" por socket de `debug`.** Continúa el hilo de [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] y [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]].

## isp (procesador de imagen)

- TMIC, 2026-12-06: `/usr/bin/isp`, ELF ARM, dinámico, stripped, 619731 B; SHA-256 1b127844…22e3c3b4. No importa `system`, `popen`, `exec*` ni `fork`; no tiene superficie de ejecución de comandos. Fuente: `ii` de `isp`. [verificado]
- TMIC, 2026-12-06: es el daemon de tuning del sensor (`XM_MPI_SYS_Bind`/`VI_Bind`, `ISP_Run_SocSystem`); su única entrada de control es un dispatch de comandos de depuración numéricos por IPC local: una FIFO `Ispfifo` y una cola de mensajes SysV con clave en `/tmp/ispmsg`,`/tmp/ispmsg2` ("Ispfifo read a debug cmd %d", "camera_save_debug_cmd"). Fuente: cadenas de `isp`. [verificado]
- TMIC, 2026-12-06: no hay cadenas de actualización, flash, firma, credenciales ni socket de red; la superficie es local (quien pueda escribir en `/tmp/ispmsg` ya está en el dispositivo). Veredicto: sin relevancia para la lógica del actualizador. Fuente: `isp`. [verificado]

## debug (utilidad de diagnóstico)

- TMIC, 2026-12-06: `/usr/bin/debug`, ELF ARM, dinámico, stripped, 131216 B; SHA-256 e9905a5b…ee972d51. Importa `popen` y `fork`. Fuente: `ii` de `debug`. [verificado]
- TMIC, 2026-12-06: el `fork` (fcn.0000f7dc, 0xf80c/0xf874) es rutina de daemonización estándar (cadenas "can't fork", "can't change directory to /", "can't ignore SIGHUP"); no ejecuta programas de entrada. Fuente: `debug` fcn.0000f7dc. [verificado]
- TMIC, 2026-12-06: el `popen` (0xc59c) ejecuta la cadena **fija** "timetest" (construida byte a byte en pila: t,i,m,e,t,e,s,t) en modo lectura; no se construye con datos externos, por lo que no hay inyección de comandos. Fuente: `debug` 0xc540-0xc59c. [verificado]
- TMIC, 2026-12-06: `debug` incorpora autotests criptográficos (AES-ECB/CBC/CFB/CTR, vectores HMAC de la RFC 2202, "RSA key validation") y un protocolo "Debug" de `libdvr` sobre un socket de escucha (`DebugProc_thrd`, `listenSock`, `DebugPackMake`, comandos RS/RSV/EAS/B64/AED/LK con "RSV: V OK/Failed"). Es una superficie de red separada, no de actualización. Fuente: cadenas de `debug`. [verificado]
- TMIC, 2026-12-06: si `debug` se ejecuta y expone ese socket, su protocolo (incluidas operaciones de firma/verificación "RSV" y de "LK") sería una superficie a auditar por separado; si exige o no autenticación y en qué puerto escucha requiere seguir el flujo de `DebugProc_thrd` y observación dinámica. Veredicto: fuera del alcance de la auditoría del actualizador; anotado como pendiente aparte. Fuente: `debug`. [pendiente]

## Cierre del triage de binarios confirmados

- TMIC, 2026-12-06: con `upgrader`, `libXMcrypto`, `dvrHelper`, `Sofia` (CUpgrader) auditados y `isp`/`debug` descartados por no tener lógica de actualización, queda cubierto el conjunto de binarios confirmados del inventario para el objetivo de fallos de lógica del actualizador. Fuente: dosier e inventario. [verificado]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]] · [[02-Asignaturas/tmic/recursos/2026-12-06-libxmcrypto-auditoria-logica|libXMcrypto]] · [[02-Asignaturas/tmic/recursos/2026-12-06-dvrhelper-auditoria-logica|dvrHelper]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
