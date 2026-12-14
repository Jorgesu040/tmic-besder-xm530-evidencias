---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Postura de seguridad en la config de fábrica (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/custom"
temas: [firmware, configuracion, firma, onvif, nube, identidad]
status: pendiente
updated: 2026-12-06
sources:
  - "Partición mtd4 custom extraída: FirmwareInfo, ProductDefinition, CustomConfig/*.custom, *.json; cotejada con el inventario el 2026-12-06"
  - "Lectura directa de ficheros de texto/JSON; sin ejecución"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Postura de seguridad en la config de fábrica (BESDER)

**Conclusión principal: la partición de configuración de fábrica (`/mnt/custom`) no contiene ninguna clave pública, certificado ni `.pem`. Esto confirma que la unidad no instala clave de verificación de firmware, por lo que el camino "no pub → skip check" de [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] es el efectivo: la verificación de firma del firmware no se aplica en este hardware. La config también habilita ONVIF y el relé de nube P2P XMEye (`push.umeye.cn`).** Cierra en gran parte el pendiente de la clave pública.

## Identidad y build

- TMIC, 2026-12-06: `FirmwareInfo` indica `PRODUCT_NAME=XM550_55X20-WG_...NetIPSimpOnvif..._SQUASHFS_V1.000.00.0.R`, `CHIP_ID=XM550`, `DEVICE_ID=55X20-WG`, `NET_PROTOCOL=NetIP,SimpOnvif`, y los ficheros de actualización `NET_UPGRADE_FILE`/`BURN_FILE` fechados 20230829 (coinciden con la fecha de modificación de los binarios). Fuente: `custom/FirmwareInfo`. [verificado]
- TMIC, 2026-12-06: `ProductDefinition` da `Hardware=XM530_55X20-WG_8M`, `CompatibleVersion=3`, `PackSize=3072`; `Device.json` da `WifiType=XM713G`, motor por UART. El SoC es de la familia XM530/XM550 de XiongMai. Fuente: `custom/ProductDefinition`, `custom/CustomConfig/Device.json`. [verificado]
- TMIC, 2026-12-06: `FirmwareInfo` filtra el usuario de compilación `LOGNAME=shixiaohui`; es una fuga menor de información del fabricante, no del alumno. Fuente: `custom/FirmwareInfo`. [verificado]

## Postura de seguridad

- TMIC, 2026-12-06: no existe ningún fichero de clave pública, certificado ni `.pem` en toda la partición `custom` (búsqueda de cabeceras `BEGIN PUBLIC/RSA/CERT` sin resultados). Por tanto la clave que `VerifyMx8QSign` de Sofia busca no está instalada por fábrica aquí; salvo que se instale por otra vía no observada, la verificación de firma se salta (`no pub → skip`). Fuente: `custom/`, [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]]. [verificado]
- TMIC, 2026-12-06: `NetWork.custom` habilita DHCP en `eth0`, NTP (`time.windows.com`) y el servicio de nube/push `PMS` hacia `push.umeye.cn:80` (relé P2P de XiongMai/XMEye); el dispositivo contacta por defecto con infraestructura de nube del fabricante. Fuente: `custom/CustomConfig/NetWork.custom`. [verificado]
- TMIC, 2026-12-06: ONVIF ("SimpOnvif") y NetIP están declarados como protocolos de red activos, lo que expone la superficie ONVIF (incluida `StartFirmwareUpgrade`) analizada en [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]]. Fuente: `FirmwareInfo` `NET_PROTOCOL`. [verificado]
- TMIC, 2026-12-06: `Ability.custom` y los demás `*.custom`/`*.json` son capacidades de audio/vídeo/detección/almacenamiento, sin credenciales ni flags de telnet/ssh/debug embebidos. El estado de telnet/debug depende de los binarios y del arranque, no de esta config. Fuente: `custom/CustomConfig/`. [verificado]

## Pendientes

- TMIC, 2026-12-06: queda por confirmar el valor del flag `0x143` que usa `VerifyMx8QSign` (ruta de config en `/mnt/mtd`, no en `custom`) y si alguna vía de fábrica instala la clave pública fuera de `custom`; ambos requieren leer `/mnt/mtd/Config` de la unidad u observación dinámica. Fuente: Sofia, custom. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] · [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|Arranque]] · [[02-Asignaturas/tmic/recursos/2026-12-06-libdvr-auditoria-logica|libdvr]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
