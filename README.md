# Evidencias de auditoría de seguridad: cámara IP BESDER / Xiongmai XM530

Repositorio de evidencias experimentales y reproducibilidad correspondiente a la investigación universitaria sobre una cámara IP propia comercializada como **BESDER (`60S04MW-XMT201`)** basada en la plataforma **Xiongmai XM530** (`V5.00.R02.000307E0.10010.343917.0000000`, *build* `2023-08-29`), para la asignatura **Técnicas y Metodologías de Investigación en Ciberseguridad (TMIC)**.

---

## Correspondencia con el Anexo B de la Memoria Final (`E01`–`E11`)

| ID | Bloque de evidencia | Ubicación en este repositorio |
| --- | --- | --- |
| `E01` | Identificación física y placas | [`figuras/figura-01.png`](figuras/figura-01.png) a [`figura-03.jpg`](figuras/figura-03.jpg), [`galeria/evidencias-identificacion/`](galeria/evidencias-identificacion/) y [`videos/desmontaje-camara.mp4`](videos/desmontaje-camara.mp4) |
| `E02` | Adquisición e integridad del firmware (8 MiB, CRC32 `b1c224eb`) | [`docs/adquisicion.md`](docs/adquisicion.md), [`figuras/figura-08.png`](figuras/figura-08.png) y [`scripts/verificar-dump-uboot.cjs`](scripts/verificar-dump-uboot.cjs) |
| `E03` | Inventario inicial de particiones y sistemas CramFS/SquashFS/JFFS2 | [`datos/inventario-particiones.json`](datos/inventario-particiones.json), [`figuras/figura-09.png`](figuras/figura-09.png), [`figuras/figura-10.png`](figuras/figura-10.png) y [`scripts/inventariar-regiones-firmware.cjs`](scripts/inventariar-regiones-firmware.cjs) |
| `E04` | Cliente de PC, interfaz ActiveX y capturas locales | [`docs/red.md`](docs/red.md), [`galeria/evidencias-web/`](galeria/evidencias-web/) (incluidas [`cam-ui-10-cloud.jpg`](galeria/evidencias-web/reconocimiento-2026-11-02/cam-ui-10-cloud.jpg) y [`cam-ui-39-video-loss.jpg`](galeria/evidencias-web/reconocimiento-2026-11-02/cam-ui-39-video-loss.jpg)) y [`capturas/`](capturas/) |
| `E05` | Interfaz serie UART, `xmuart` en U-Boot y consola nula en el núcleo | [`docs/uart-root.md`](docs/uart-root.md), [`docs/firmware/2026-12-13-xmuart-uboot-y-consola.md`](docs/firmware/2026-12-13-xmuart-uboot-y-consola.md), [`galeria/xmuart-2026-12-13/`](galeria/xmuart-2026-12-13/) y [`scripts/ghidra-xmuart/`](scripts/ghidra-xmuart/) |
| `E06` | Cobertura completa del firmware (574 entradas y revisión estática) | [`datos/2026-12-04-inventario-candidatos-firmware.csv`](datos/2026-12-04-inventario-candidatos-firmware.csv), [`.xlsx`](datos/2026-12-04-inventario-candidatos-firmware.xlsx), [`docs/firmware/2026-12-04-dosier-candidatos-firmware.md`](docs/firmware/2026-12-04-dosier-candidatos-firmware.md) y [`docs/firmware/auditoria-2026-12-06/`](docs/firmware/auditoria-2026-12-06/) |
| `E07` | Entorno de análisis del firmware y priorización de binarios | [`figuras/diciembre/lab-firmware.png`](figuras/diciembre/lab-firmware.png), [`originales/diagramas/laboratorios-tmic.drawio`](originales/diagramas/laboratorios-tmic.drawio), [`datos/sofia-program-headers.txt`](datos/sofia-program-headers.txt) y [`docs/firmware/`](docs/firmware/) |
| `E08` | Análisis estático de la aplicación móvil iCSee (`7.9.8_G`) | [`docs/movil/2026-12-12-icsee-vs-xmeye.md`](docs/movil/2026-12-12-icsee-vs-xmeye.md), [`docs/movil/2026-12-11-nube-app-xmeye-xm530.md`](docs/movil/2026-12-11-nube-app-xmeye-xm530.md) y [`figuras/diciembre/90-icsee-logutils-funsdk-log.png`](figuras/diciembre/90-icsee-logutils-funsdk-log.png) |
| `E09` | Entorno móvil y comparación de las tres sesiones con iCSee | [`figuras/diciembre/lab-moviles.png`](figuras/diciembre/lab-moviles.png), [`capturas/icsee-sesiones/`](capturas/icsee-sesiones/), [`datos/icsee-sesiones/`](datos/icsee-sesiones/) y [`docs/movil/`](docs/movil/) |
| `E10` | Registro de tareas asistidas y verificación personal | Documentado en el Anexo A (Tabla 15) de la Memoria Final entregada |
| `E11` | Superficie de ataque, actualización, exposición pasiva y hallazgos | [`figuras/diciembre/fig1-superficie-ataque.png`](figuras/diciembre/fig1-superficie-ataque.png), [`docs/firmware/2026-12-11-auditoria-upgrade-xm530.md`](docs/firmware/2026-12-11-auditoria-upgrade-xm530.md), [`capturas/shodan-agregados/`](capturas/shodan-agregados/) y [`docs/shodan/`](docs/shodan/) *(detalle de hallazgos no publicados retenido; véase abajo)* |

---

## Figuras incorporadas en la ampliación de diciembre

| Figura (Memoria Final) | Contenido | Evidencia pública |
| --- | --- | --- |
| 8 | Laboratorio de análisis de la imagen de firmware y observación en vivo | [Abrir](figuras/diciembre/lab-firmware.png) |
| 9 | Montaje final de la cámara y del dispositivo Android emulado | [Abrir](figuras/diciembre/lab-moviles.png) |
| 16 | Valor por defecto de `xmuart` en el código de U-Boot (Ghidra) | [Abrir](galeria/xmuart-2026-12-13/anotadas/ghidra-02-xmuart-valor-defecto-anotada.png) |
| 17 | Consola nula durante el arranque del núcleo de Linux (Ghidra) | [Abrir](galeria/xmuart-2026-12-13/anotadas/ghidra-03-kernel-console-null-anotada.png) |
| 25 | Configuración del servicio en la nube durante la fase local | [Abrir](galeria/evidencias-web/reconocimiento-2026-11-02/cam-ui-10-cloud.jpg) |
| 26 | Superficie de ataque de la cámara | [Abrir](figuras/diciembre/fig1-superficie-ataque.png) |
| 37 | Estado de la opción de aviso por pérdida de vídeo en el cliente de PC | [Abrir](galeria/evidencias-web/reconocimiento-2026-11-02/cam-ui-39-video-loss.jpg) |
| 39 | Registro de mensajes de iCSee a través de su biblioteca (`JADX`) | [Abrir](figuras/diciembre/90-icsee-logutils-funsdk-log.png) |
| 40 | Fotografía, grabación de vídeo y almacenamiento en la nube en iCSee | [`final_A_21`](capturas/icsee-sesiones/final_A_21_snapshot.png) · [`final_A_22`](capturas/icsee-sesiones/final_A_22_record.png) · [`final_73`](capturas/icsee-sesiones/final_73_cloud_loaded.png) |
| 41 | Control de orientación sobre la imagen en directo | [Abrir](figuras/diciembre/31-icsee-pad-ptz.png) |
| 42 | Paneles de iluminación y análisis de imagen en iCSee | [`final_A_18`](capturas/icsee-sesiones/final_A_18_light.png) · [`final_A_20`](capturas/icsee-sesiones/final_A_20_ai.png) |
| 43 | Búsqueda de dispositivos desde una cuenta que ya tenía una cámara | [`final_A_09`](capturas/icsee-sesiones/final_A_09_add.png) · [`final_A_10`](capturas/icsee-sesiones/final_A_10_add_device.png) · [`final_A_12`](capturas/icsee-sesiones/final_A_12_nearby.png) |
| 44 | Diferencia entre una reproducción en curso y un intento de carga | [`30-icsee-video-local`](figuras/diciembre/30-icsee-video-local.png) · [`32-icsee-wireguard-carga99`](figuras/diciembre/32-icsee-wireguard-carga99.png) |
| 45 | Imagen en directo en las sesiones remota y local final | [`final_45_live`](capturas/icsee-sesiones/final_45_live.png) · [`final_A_15_live`](capturas/icsee-sesiones/final_A_15_live.png) |
| 46 | Totales agregados de las consultas pasivas en Shodan | [Abrir](capturas/shodan-agregados/shodan-consultas-2026-12-13.png) |

## Figuras de la entrega preliminar (noviembre)

| Figura (Preliminar) | Contenido | Evidencia |
| --- | --- | --- |
| 1 | Identidad exterior y conexiones | [Abrir](figuras/figura-01.png) |
| 2 | Placa principal: ambas caras | [Abrir](figuras/figura-02.png) |
| 3 | Placa frontal e interconexiones del conjunto óptico | [Abrir](figuras/figura-03.jpg) |
| 4 | Diagrama del laboratorio | [Abrir](figuras/figura-04.png) |
| 5 | Arquitectura | [Abrir](figuras/figura-5.mmd) |
| 6 | De la recepción por contacto al montaje soldado | [Abrir](figuras/figura-06.png) |
| 7 | Versión y parámetros de memoria en U-Boot | [Abrir](figuras/figura-07.png) |
| 8 | Lectura de flash a RAM y CRC32 | [Abrir](figuras/figura-08.png) |
| 9 | Validación manual de CramFS y CRC | [Abrir](figuras/figura-09.png) |
| 10 | Árboles extraídos de cuatro particiones | [Abrir](figuras/figura-10.png) |
| 11 | Escaneo de todos los puertos TCP | [Abrir](figuras/figura-11.png) |
| 12 | Control y comienzo de los medios en DVRIP | [Abrir](figuras/figura-12.png) |
| 13 | Credenciales del proceso en la shell temprana | [Abrir](figuras/figura-13.png) |
| 14 | Montajes temporales | [Abrir](figuras/figura-14.mmd) |
| 15 | Shell root y cámara operativa al mismo tiempo | [Abrir](figuras/figura-15.png) |

---

## Divulgación responsable y material retenido

Siguiendo prácticas de divulgación responsable, **se retienen temporalmente de este repositorio público** hasta completar la notificación al fabricante:

- El detalle técnico, diagramas de mecanismo, trazas de depuración y capturas de descompilación correspondientes a los hallazgos **`VUL-01`, `VUL-02`, `VUL-03`, `VUL-04` y `VUL-10`**, así como el catálogo consolidado que los desarrolla.
- Las herramientas propias de verificación activa, pruebas de concepto funcionales y cargas útiles asociadas a dichos hallazgos.

Asimismo, por criterios éticos, legales y de privacidad:

- **No se publican capturas PCAP brutas ni claves TLS** de las sesiones móviles y en la nube: se proporcionan únicamente resúmenes estadísticos y cronologías saneadas en [`datos/icsee-sesiones/`](datos/icsee-sesiones/), con direcciones IP públicas, direcciones MAC, tokens e identificadores del dispositivo redactados.
- **No se incluyen secretos, hashes de cuentas, claves de aplicación ni datos de dispositivos de terceros** (las capturas de Shodan en [`capturas/shodan-agregados/`](capturas/shodan-agregados/) recogen exclusivamente totales y facetas agregadas).

---

## Artefactos propietarios no redistribuidos (verificación por huella SHA-256)

No se redistribuyen imágenes completas del firmware ni binarios propietarios del fabricante. Para reproducibilidad y verificación independiente se documentan sus tamaños y huellas criptográficas:

| Artefacto | Versión / descripción | Tamaño (bytes) | SHA-256 |
| --- | --- | ---: | --- |
| `flash-original-8MiB.bin` | Volcado SPI NOR GD25Q64 (`CRC32 b1c224eb`, `V5.00.R02.000307E0`) | `8.388.608` | `4f48c7c63ba24bf346bc80a9c123f729c98f2360945da2cea35c487140367290` |
| `/usr/bin/Sofia` | Binario principal de servicios de la cámara (ELF32 ARM EABI5) | `5.109.712` | `e3422c68a749352c15d93d8d619e9033224f6993eeff16b0ee6ed87dc6858d74` |
| `/usr/lib/libdvr.so` | Biblioteca compartida auxiliar del firmware (ELF32 ARM) | `215.315` | `d08f0267d6dbe92146d962d7a1bff7843daa1e1359518d8745ad98694ea0cbef` |
| `com.xm.csee` (APKM) | Aplicación Android **iCSee** `7.9.8_G` (`versionCode 79830`, Google Play) | — *(base.apk: `88.368.129`)* | `b84730f875acdfb3c0bd8e5c85ae7b79fd169bbe1c462444b415a365d21197a0` |
| `XMEye_base.apk` | Aplicación Android **XMEye** `1.6.6.5` (`versionCode 16650`, > 50 MB, Google Play) | `64.273.612` | `82eb68c40fbc507cf7843c789aa108828bbc57f38d32629a3d9f21cb0769ada9` |

---

## Vídeo del desmontaje y verificación de integridad

https://github.com/user-attachments/assets/f265bce5-e55e-40a9-b1bc-8f64e651e0a7

- [Descargar el vídeo completo (58,5 MB)](videos/desmontaje-camara.mp4).
- [Manifiesto completo de archivos (`MANIFEST.json`)](MANIFEST.json) y [registro de procedencia (`procedencia.json`)](procedencia.json).
- Comprobación local de integridad de todos los ficheros del repositorio:
  ```sh
  node scripts/verificar-repositorio.cjs
  ```
