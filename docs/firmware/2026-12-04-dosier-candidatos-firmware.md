---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Candidatos de la cámara BESDER para ingeniería inversa"
kind: inventario
location: "LaboratorioCamara/2026-10-31-uart/InvestigacionFirmware/regiones-mtd"
temas: [firmware, inventario, ingenieria-inversa]
status: pendiente
updated: 2026-12-06
sources:
  - "flash-original-8MiB.bin y firmware-lab.bin, cotejados el 2026-12-04"
  - "Árboles de regiones-mtd, listado-squashfs.txt y verificacion-extracciones-20261108-203310.json"
  - "analisis-superficial/sofia-readelf-Wd.txt y scripts extraídos de la unidad"
---
# TMIC · Recurso · Candidatos de la cámara BESDER para ingeniería inversa

TMIC, 2026-12-06: la hoja **Revisión P3** del [inventario Excel](2026-12-04-inventario-candidatos-firmware.xlsx) recoge las 266 rutas de apoyo. Para retomar una ruta, filtrar por grupo y comparar «Tipo inicial» con «Tipo comprobado». Cada fila conserva la evidencia y el límite de la comprobación. [pendiente]

TMIC, 2026-12-06: P4 queda sin asignar por decisión expresa del alumno en este chat. [verificado]

**Empezaría por `/usr/bin/app.sh`, `/usr/bin/Sofia` y `/mnt/custom/ProductDefinition`.** El primero muestra en una línea qué aplicación lanza la cámara. El segundo es ese programa, identificado además en el listado de procesos de la sesión con vídeo. El tercero permite situar el análisis en la variante de producto examinada. Juntos dan una primera pregunta manejable: ¿qué funciones corresponden a esta cámara y cuáles solo están empaquetadas en un firmware compartido?

El [inventario por ruta](2026-12-04-inventario-candidatos-firmware.csv) contiene **574 entradas**: 461 archivos regulares y 113 enlaces. Para cada una se indica partición, ruta interna, ruta de Linux, tipo de nodo, prioridad y motivo. Se incluyen tamaño y SHA-256 cuando procede. En los datos persistentes y archivos de cuentas se conservan solo metadatos. Los nombres de los ficheros son reproducibles aunque un extractor de Windows omita enlaces simbólicos.

## Por dónde empezar

| Orden | Candidatos y partición | Evidencia y pregunta de análisis |
|---|---|---|
| 1 · Arranque de la aplicación | **romfs** — `/etc/inittab`, `/etc/init.d/rcS`, `/etc/init.d/dnode`. **user** — `/usr/bin/dvrHelper`, `/usr/bin/app.sh`, `/usr/bin/Sofia` | `inittab` remite a `rcS`. Este prepara la placa y entrega a `dvrHelper` la ruta de `app.sh`. El script ejecuta Sofia y contiene instrucciones de registro posteriores a su salida. Permite distinguir qué prepara Linux, qué supervisa el auxiliar y qué hace la aplicación. |
| 2 · Identidad y capacidades del modelo | **custom** — `/mnt/custom/FirmwareInfo`, `/mnt/custom/ProductDefinition`, `/mnt/custom/CustomConfig/Ability.custom`, `Device.json`, `Encode.json`, `Isp.json` y los demás perfiles del mismo directorio | Son textos pequeños. Conviene empezar por identidad y capacidades y comparar después los perfiles de imagen, grabación y detección con la interfaz observada. Un valor de fábrica puede diferir del valor guardado por el usuario. |
| 3 · Aplicación y bibliotecas de plataforma | **user** — `/usr/bin/Sofia`, `/usr/lib/libdvr.so`, `/usr/lib/libXMcrypto.so` | Sofia ocupa 5.109.712 bytes. Su tabla ELF declara ambas bibliotecas como dependencias directas. `libdvr.so` conserva símbolos que permiten poner nombre a partes del SDK. Empezaría por esta biblioteca junto a Sofia y dejaría `libXMcrypto.so` para cuando la pregunta requiera estudiar esa dependencia. |
| 4 · Imagen y soporte de placa | **user** — `/usr/etc/loadmod`, `/usr/etc/loadpublic`, `/usr/lib/modules/loadxm530`, `/usr/bin/isp`, `/usr/lib/modules/xm530_vi.ko`, `xm530_isp.ko`, `xm530_h264.ko` | `loadmod` selecciona por nombre `loadxm530` y después incluye `loadpublic`. El cargador enumera controladores de entrada de vídeo, procesamiento y codificación. Leer esa secuencia permite elegir un módulo concreto antes de abrir un binario ARM. Hay variantes de cargador para otras configuraciones. |

**Cómo leer la prioridad.** P1 reúne 23 rutas para reconstruir el flujo principal y los valores de fábrica. P2 reúne 108 para estudiar una función concreta. P3 reúne 266 recursos de apoyo, enlaces y datos de estado. Otras 174 rutas quedan como base común y 3 pasan a la lista separada de avisos de bibliotecas. El criterio es cuánto ayuda cada archivo a explicar el producto. La atribución al fabricante sigue abierta cuando la única pista es su nombre. Las filas cuentan rutas, incluso cuando dos contienen los mismos bytes.

## Qué más merece revisión

| Familia | Rutas representativas en Linux | Qué aporta |
|---|---|---|
| Periféricos y protocolos de la cámara | `/usr/bin/Squirrel/ptz/MainPtz`, `/usr/bin/Squirrel/ptz/PELCOD.nut`, `/usr/bin/Squirrel/rs485/MainRS485` | El árbol contiene lógica legible. Por ejemplo, el fichero de Pelco-D declara una clase que extiende la base PTZ. Sirve para estudiar la abstracción de periféricos. La presencia del código por sí sola deja abierta la compatibilidad física de esta unidad. |
| Visión | `/usr/bin/pbd_gray_8_384X216_inst.param`, `/usr/bin/pbd_gray_8_384X216_inst.xmnn` y los pares para 512×384 y `pdfeature` | Hay tres pares con el mismo nombre base. Se pueden comparar sus formatos y parámetros. El nombre orienta la función probable, mientras que su uso efectivo queda pendiente. |
| Red y radio | `/usr/sbin/wlandaemon`, `/usr/sbin/routeswitch`, `/usr/sbin/wifiscan`, `/usr/sbin/WifiTest_iw`, `/usr/lib/modules/xm713g.ko` | Permiten contrastar las decisiones de integración de la radio con las ramas de `loadpublic`. Utilidades comunes como `iw` y `brctl` quedan en la base. |
| Mantenimiento de placa | `/bin/upgrader`, `/bin/regs`, `/bin/key_up`, `/usr/bin/armbenv`, `/usr/bin/debug`, `/sbin/envext` | Los cinco primeros son ELF. El último es un archivo de texto de ocho bytes. La ubicación en `sbin` no basta para clasificar algo como programa. La finalidad exacta de cada auxiliar queda por contrastar. |
| Cliente web y presentación | `/usr/web/index.htm`, `/usr/web/config.js`, `/usr/web/m.jsp`, `/usr/web/reminder.html`, `/usr/resource/theme.xml` | Separar páginas, scripts y recursos gráficos permite relacionar lo que entrega la cámara con lo que ejecuta el navegador. `m.jsp` mostraba JavaScript empaquetado en la captura web. La extensión no prueba que exista un servidor Java. |
| Configuración persistente | `/mnt/mtd/FactoryCfg/Camera.fac`, `/mnt/mtd/Config/Json/Camera`, `/mnt/mtd/Config/Json/AVEnc`, `/mnt/mtd/Flags/IRCutReverseFlag` | Complementan los valores de fábrica de `/mnt/custom`. Son candidatos para distinguir la configuración de esta unidad de la común al modelo. El inventario refleja la vista JFFS2 extraída. |
| Cuentas y configuración con posibles credenciales | `/etc/passwd`, `/etc/group`, `/mnt/mtd/Config/Account1`, `/mnt/mtd/Config/Account2`, `/mnt/mtd/Config/ppp/pap-secrets` | Interesan por su procedencia y por la separación entre cuentas del sistema, de la aplicación y perfiles de conectividad. El inventario identifica estas rutas y las de registros relacionados sin reproducir sus valores. |
| Recursos de menor prioridad | `/mnt/custom/data/Strings/Spanish`, `/usr/web/logo.gif`, `/usr/share/music/customAlarmVoice.pcm` | Idiomas, iconos y sonidos ayudan a interpretar textos e interfaces. El último es un enlace a almacenamiento persistente. El CSV conserva cada ruta para poder volver a ella. |

**Una comparación que ahorra trabajo.** `/usr/bin/netinit` y `/usr/bin/dvrHelper` tienen 18.716 bytes y coinciden byte a byte. Basta con analizar una copia y anotar los dos nombres. Sigue teniendo sentido distinguir dónde se invoca cada nombre, porque un ejecutable puede consultar el nombre con el que se ha lanzado.

## Bibliotecas comunes con avisos por versión

| Biblioteca y rutas | Evidencia local | Conclusión para esta unidad |
|---|---|---|
| zlib — `/lib/libz.so`, `/lib/libz.so.1`, `/lib/libz.so.1.2.8` | Los tres ELF contienen las cadenas de versión 1.2.8 de compresión y descompresión. Las dos últimas rutas tienen el mismo SHA-256. La primera contiene una compilación distinta. | La versión entra en los rangos publicados para CVE-2018-25032 y CVE-2022-37434. Queda por comprobar si se incorporaron parches y si la aplicación utiliza la funcionalidad correspondiente. [NVD, CVE-2018-25032](https://nvd.nist.gov/vuln/detail/CVE-2018-25032) · [Corrección publicada por zlib](https://github.com/madler/zlib/releases/tag/v1.2.13). |

**Caso sin versión suficiente para atribuir un aviso.** El nombre `/lib/libuClibc-0.9.33.3-git.so` identifica una compilación de desarrollo. NVD delimita CVE-2022-30295 para uClibc hasta 0.9.33.2. Para decidir si la compilación local comparte el problema hace falta identificar su revisión y sus parches. También se mantienen en la base `/usr/lib/libjson.so.0`, `/usr/lib/libiw.so.29` y `/usr/lib/libnl.so.1`. Los números de estos nombres identifican interfaces binarias y son insuficientes para atribuir una versión exacta del proyecto. Esta lista recoge coincidencias documentadas, con alcance limitado a las versiones identificadas. [NVD, CVE-2022-30295](https://nvd.nist.gov/vuln/detail/CVE-2022-30295).

## Procedencia y cobertura

| Partición | Origen | Archivos | Enlaces | Ruta durante el arranque |
|---|---|---:|---:|---|
| mtd0 · boot | 0x000000 · 256 KiB | — | — | Región de U-Boot, sin ruta de archivo propia. Su integración de placa queda como candidato si se estudia el cargador. |
| mtd1 · kernel | 0x040000 · 1.536 KiB | — | — | Imagen del kernel ARM. Los módulos distribuidos aparte sí figuran por ruta. |
| mtd2 · romfs | 0x1C0000 · 1.280 KiB | 34 | 112 | `/` |
| mtd3 · user | 0x300000 · 4.544 KiB | 340 | 1 | `/usr` |
| mtd4 · custom | 0x770000 · 256 KiB | 46 | 0 | `/mnt/custom` |
| mtd5 · mtd | 0x7B0000 · 320 KiB | 41 | 0 | `/mnt/mtd` |

TMIC, 2026-12-04: se cotejaron `flash-original-8MiB.bin` y `InvestigacionFirmware/firmware-lab.bin`. Ambas imágenes dan SHA-256 `4f48c7c63ba24bf346bc80a9c123f729c98f2360945da2cea35c487140367290`. Se compararon además las seis regiones extraídas byte a byte con sus intervalos en el original. Fuente: archivos locales del laboratorio. [pendiente]

TMIC, 2026-12-04: la enumeración reutiliza la extracción conservada. Para CramFS y JFFS2 se usó el manifiesto de nodos y para SquashFS el listado de archivo, contrastando los tamaños de sus 340 archivos regulares. El CSV omite directorios y versiones históricas de nodos. Las rutas de Linux se reconstruyen con los montajes de `rcS`, por lo que un archivo del sistema raíz bajo `/usr` puede quedar oculto tras montar mtd3. La presencia de un módulo o recurso en disco tampoco demuestra su carga durante el arranque. [pendiente]

Antecedentes del laboratorio: [[02-Asignaturas/tmic/recursos/2026-11-08-inventario-manual-firmware|Mapa de particiones y extracción manual]] · [[02-Asignaturas/tmic/recursos/2026-10-31-primer-analisis-firmware|Primer análisis estático]].
