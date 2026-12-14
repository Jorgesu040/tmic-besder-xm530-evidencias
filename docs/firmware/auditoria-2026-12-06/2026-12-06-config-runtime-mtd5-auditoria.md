---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Config de runtime mtd5 (cuentas y servicios) (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/InvestigacionFirmware/regiones-mtd/_mtd5-mtd-jffs2/extracted/Config"
temas: [firmware, configuracion, cuentas, autenticacion, dvrip]
status: pendiente
updated: 2026-12-06
sources:
  - "Partición mtd5 (jffs2, /mnt/mtd) extraída: Config/Account1, Account2, DeviceInfo, Json/*, __tempinfo; cotejada con el inventario el 2026-12-06"
  - "Lectura directa de ficheros (JSON/texto); valores secretos no reproducidos por política del Brain"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Config de runtime mtd5 (cuentas y servicios) (BESDER)

**Conclusión principal: la partición de runtime `/mnt/mtd` (mtd5, jffs2) sí estaba extraída y contiene las cuentas del dispositivo. El usuario `admin` tiene el grupo de autoridad completo (incluida `SysUpgrade`) y su contraseña se guarda con el esquema propietario de XiongMai de 8 caracteres (hash corto no estándar), conocido por ser débil (espacio reducido, mapeo fijo). El protocolo NetIP/DVRIP escucha en TCP 34567. La extracción incluye estado de runtime real (IP/MAC), lo que indica que el volcado se tomó de un equipo en uso.** Amplía [[02-Asignaturas/tmic/recursos/2026-12-06-config-fabrica-postura-seguridad|config de fábrica]] con la capa de runtime.

## Cuentas y autorización

- TMIC, 2026-12-06: `Config/Account1` define dos grupos: `admin` (lista de autoridad completa: `ShutDown`, `Account`, `DefaultConfig`, `SysUpgrade`, `ImExport`, `NetConfig`, `StorageManager`, PTZ, etc., 25 permisos) y `user` (solo `Monitor_01`, `Replay_01`). Fuente: `Account1`. [verificado]
- TMIC, 2026-12-06: existe el usuario `admin` con la lista de autoridad del grupo administrador y `Reserved=true`. La contraseña está presente (no vacía) y se almacena como una cadena de 8 caracteres no hexadecimal, que es el formato del hash propietario de XiongMai (derivado corto, no un hash salado estándar). No se reproduce el valor. Fuente: `Account1` (campo `Password`). [verificado]
- TMIC, 2026-12-06: el esquema de 8 caracteres de XiongMai es débil por diseño: espacio de salida muy reducido y mapeo determinista desde el resumen de la contraseña, lo que lo hace vulnerable a recuperación offline; es una debilidad de almacenamiento de credenciales independiente de cuál sea la contraseña concreta. Fuente: `Account1`, análisis del formato. [supuesto]
- TMIC, 2026-12-06: la autoridad `SysUpgrade` es un permiso con nombre del modelo de cuentas, lo que concuerda con que la actualización por NetIP pase por la puerta de autorización `COperateSet` documentada en [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]]: actualizar requiere una cuenta con ese permiso (admin). Fuente: `Account1`, Sofia. [verificado]

## Servicios y red

- TMIC, 2026-12-06: `DeviceInfo` fija el puerto del protocolo NetIP/DVRIP de XiongMai en `TCPPort:34567` (distinto del `0x8700`=34560 del socket de `upgrader`); es el puerto administrativo principal del daemon `Sofia`. Fuente: `DeviceInfo`. [verificado]
- TMIC, 2026-12-06: los JSON de runtime (`System`, `General`, `NetWork`) no exponen con nombre claro flags de firma de firmware, telnet o depuración; el flag `0x143` que consulta `VerifyMx8QSign` parece un índice de configuración interno, no un campo JSON legible aquí, por lo que su valor sigue sin poder leerse de estos ficheros. Fuente: `Json/System`, `Json/General`. [pendiente]

## Estado de runtime capturado

- TMIC, 2026-12-06: `Config/__tempinfo` y `RPSConnError.txt` contienen estado de ejecución real (una fecha de 2025, `ifconfig` con una IP y una MAC del equipo), lo que indica que mtd5 se volcó de una unidad que había estado en uso, no de valores de fábrica vírgenes. Es coherente con auditar el dispositivo real del laboratorio. Fuente: `__tempinfo`, `RPSConnError.txt`. [verificado]

## Limitaciones

- TMIC, 2026-12-06: lectura estática de ficheros extraídos; valores de contraseña y secretos no reproducidos por política del Brain. El valor del flag `0x143`, la pertenencia a `NotEncryptMsgID` y la fuerza real de la contraseña del admin requieren análisis dinámico o herramientas específicas, ahora autorizados por el alumno. Fuente: `mtd5/Config`. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-config-fabrica-postura-seguridad|Config de fábrica]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] · [[02-Asignaturas/tmic/recursos/2026-12-06-libdvr-auditoria-logica|libdvr]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|Síntesis]].
