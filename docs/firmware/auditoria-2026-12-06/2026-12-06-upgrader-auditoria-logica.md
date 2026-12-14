---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de lógica del binario upgrader (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/romfs/bin/upgrader"
temas: [firmware, ingenieria-inversa, actualizacion, integridad]
status: pendiente
updated: 2026-12-06
sources:
  - "ELF /bin/upgrader (romfs), SHA-256 8e2d029c0daa75741222053a0db03cbd9a4c28629af10d3058a76c7c568914fa, cotejado contra el inventario el 2026-12-06"
  - "Descompilación estática con radare2 5.5.0 en WSL (pdf/pdc, sin r2dec); análisis aav"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de lógica del binario upgrader (BESDER)

**Conclusión principal: el upgrader no verifica autenticidad del firmware. La integridad en todas sus rutas se reduce a un CRC de 32 bits cotejado con un campo de la propia cabecera, por lo que una imagen modificada con el CRC recalculado supera la comprobación. No hay firma, HMAC ni clave pública en ninguna ruta de actualización.** El alcance de esta nota es el análisis estático, función por función, del ejecutable; no se ejecutó el binario ni se probó en la cámara.

## Identificación del binario

- TMIC, 2026-12-06: el objetivo es `/bin/upgrader` de la partición romfs, ELF ARM EABI5, EXEC, estático y stripped; entrada en `0x8a14`, `main` en `0x8218`; SHA-256 `8e2d029c…68914fa` coincidente con el inventario. [verificado]
- TMIC, 2026-12-06: `main` selecciona el modo por `argv[1]`: `sofia` (0x82b8), `file` (0x84e4) y `upimg` (0x8768). Fuente: `main` en `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: por cadenas y xrefs, las funciones propias del upgrader están entre `0x8218` y `~0xe000`; el resto de las 286 funciones son libc, zlib y zzip enlazadas estáticamente. Fuente: `afl` sobre `/bin/upgrader`. [verificado]

## Mapa de funciones analizadas

- TMIC, 2026-12-06: `fcn.00008ea4` es FlashInit: parsea `/proc/mtd`, abre `/dev/mtdN` y construye la tabla de particiones con su geometría; imprime "FlashInit: mtd%d,start:%x,size:%x,esize:%x name:%s". La geometría proviene del kernel, no de la imagen. Fuente: `fcn.00008ea4` (0x8ea4). [verificado]
- TMIC, 2026-12-06: `fcn.00009d28` es la verificación y quemado por fichero (modos `file`/`upimg`). Fuente: `fcn.00009d28` (0x9d28). [verificado]
- TMIC, 2026-12-06: `fcn.00009b88` orquesta el modo `sofia`: verifica por partición y luego quema. Fuente: `fcn.00009b88` (0x9b88). [verificado]
- TMIC, 2026-12-06: `fcn.0000976c` es UpdatePart (escritura por partición en el modo `sofia`). Fuente: `fcn.0000976c` (0x976c). [verificado]
- TMIC, 2026-12-06: `fcn.00009500` crea el socket de escucha y `fcn.000095d8` (SocketAccept) hace select y accept. Fuente: `fcn.00009500` (0x9500), `fcn.000095d8` (0x95d8). [verificado]
- TMIC, 2026-12-06: `fcn.00009144` es FlashWrite y `fcn.000092f8` es FlashRead; `fcn.00009450` es la rutina de CRC32. Fuente: xrefs desde `fcn.00009d28` y `fcn.0000976c`. [verificado]
- TMIC, 2026-12-06: `fcn.000115c4` es un envoltorio de syscall (`svc 0` con r7=0x34=52, `umount2` en ARM EABI) invocado desde FlashInit sobre `/mnt/custom` y `/mnt/web`; desmonta esos puntos antes de flashear y no procesa entrada externa. Fuente: `fcn.000115c4` (0x115c4), `fcn.00008ea4`. [verificado]
- TMIC, 2026-12-06: `fcn.0000df04` ("header crc mismatch") es el CRC de la cabecera gzip de zlib/zzip durante la lectura, no la integridad del firmware. Fuente: `fcn.0000b790`→`fcn.0000df04`. [verificado]

## Ruta de fichero (`upgrader file` / `upimg`) — `fcn.00009d28`

- TMIC, 2026-12-06: abre el fichero y lee una cabecera de 0x40 bytes; exige que empiece por "XM-DVR" (cadena 0x1f18f, comparación en 0x9dfc), si no imprime "file no XM header" y aborta (0x9e18). [verificado]
- TMIC, 2026-12-06: por cada partición lee otra cabecera de 0x40 y exige el magic `0x56190527` (0x9e48 y 0xa0cc); si no, "test header magic err" / "header magic err" y aborta. [verificado]
- TMIC, 2026-12-06: valida el tamaño de partición (bytes en big-endian con `rev`) con una cota superior; si se sale imprime "BurnPartion invalid size" (0x9ea0 y 0x9ff0). [verificado]
- TMIC, 2026-12-06: compara el `buildid` de la imagen con el de referencia mediante strcmp (0x9ef0); si no coincide imprime "buildid not match" y aborta (0x9f18). [verificado]
- TMIC, 2026-12-06: calcula un CRC sobre los datos de la partición (bucle en 0x9f40, `fcn.00009450`) y lo coteja con el campo de la cabecera (0x9fb0); si difiere imprime "test crc failed" y aborta (0x9fc0). [verificado]
- TMIC, 2026-12-06: tras pasar la verificación, una segunda pasada quema cada partición con FlashRead (`fcn.000092f8`), borrado (`fcn.00014b30`) y FlashWrite (`fcn.00009144`), en 0xa0a0 y siguientes. [verificado]

## Ruta sofia (socket + zip) — `fcn.00009500` / `fcn.000095d8` / `fcn.00009b88` / `fcn.0000976c`

- TMIC, 2026-12-06: `fcn.00009500` crea `socket(AF_INET=2, SOCK_STREAM=1, IPPROTO_TCP=6)` (0x9504), rellena el sockaddr a cero y solo fija `sin_family=2` y el puerto; `sin_addr` queda en INADDR_ANY (0.0.0.0). Fuente: `fcn.00009500`. [verificado]
- TMIC, 2026-12-06: el puerto se fija con `mov r3, 0x87; strh r3, [sp+2]`, es decir bytes `87 00`, que en orden de red es el puerto TCP `0x8700` = 34560; backlog `listen(fd, 5)` (0x9590); no se observa `SO_REUSEADDR` ni enlace a 127.0.0.1. Fuente: `fcn.00009500` (0x955c, 0x9590). [verificado]
- TMIC, 2026-12-06: `fcn.000095d8` (SocketAccept) hace select con timeout y accept, guarda el descriptor de envío e imprime "connected s_sendFd:%d"; si el descriptor de escucha es inválido imprime "bad listenFd". Fuente: `fcn.000095d8`. [verificado]
- TMIC, 2026-12-06: `fcn.00009b88` recorre cada partición: abre la entrada del zip (`fcn.0000af5c`), lee una cabecera de 0x40, valida una cota de tamaño y calcula el CRC (`fcn.00009450`) cotejándolo con el campo de la cabecera; si difiere imprime "check %s crc failed" y "check CRC err, stop and reboot" y aborta (0x9cac, 0x9cd0). Fuente: `fcn.00009b88`. [verificado]
- TMIC, 2026-12-06: solo si el CRC de todas las particiones es correcto, `fcn.00009b88` llama a `fcn.0000976c` (UpdatePart) para quemar cada partición (0x9cec). Fuente: `fcn.00009b88`. [verificado]
- TMIC, 2026-12-06: `fcn.0000976c` recibe una cabecera de 0x40 por el canal (`fcn.0000b790`), valida el tamaño ("UpdatePart invalid size", 0x98b4) y escribe a flash; no vuelve a comprobar magic, buildid ni CRC, porque esa verificación ya la hizo `fcn.00009b88`. Devuelve un JSON "OPSystemUpgrade"/"UpgradeProcess" con un campo "Ret". Fuente: `fcn.0000976c`. [verificado]
- TMIC, 2026-12-06: en el modo `sofia` `main` llama a `fcn.00009500` (0x88ac), `fcn.000095d8` (0x88b4) y `fcn.00009b88` (0x88c4); por tanto el listener TCP solo se activa en este modo. Fuente: `main`. [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: no hay verificación de autenticidad en ninguna ruta de actualización; la integridad es un CRC de 32 bits cotejado con un campo de la cabecera, recalculable por quien modifique la imagen. Fuente: `fcn.00009d28`, `fcn.00009b88`, `fcn.00009450`. [verificado]
- TMIC, 2026-12-06: el "cifrado" de la ruta `.dec` en `main` (0x8540-0x8690) es un XOR con clave trivial (detecta el primer byte `0x51`, semilla `0x50` y XOR de byte con `0x4b`); no aporta confidencialidad ni autenticidad. Cadenas "decrypt firmware begin/ok/failed". Fuente: `main`. [verificado]
- TMIC, 2026-12-06: hay asimetría de validación entre rutas: la ruta `sofia` (socket/zip) comprueba tamaño y CRC pero no el magic "XM-DVR"/`0x56190527` ni el `buildid`, mientras la ruta de fichero sí los comprueba; la ruta de red tiene menor control de procedencia. Fuente: `fcn.00009b88` frente a `fcn.00009d28`. [verificado]
- TMIC, 2026-12-06: `buildid` y los magic son controles de procedencia o anti-brick, no de seguridad, porque son cadenas y constantes en texto claro dentro de la imagen, triviales de falsificar. Fuente: `fcn.00009d28`. [verificado]
- TMIC, 2026-12-06: las escrituras se acotan a particiones MTD reales resueltas desde `/proc/mtd`, con offset relativo a la partición; no se observa escritura a un offset absoluto arbitrario tomado de la imagen. Lo que sí influye la imagen es qué partición y con qué datos. Fuente: `fcn.00008ea4`, `fcn.00009144`. [verificado]
- TMIC, 2026-12-06: durante una actualización en modo `sofia` el upgrader es un servidor TCP en `0.0.0.0:34560`; su alcanzabilidad real en la cámara (si está siempre activo o solo en una ventana de actualización, y si hay cortafuegos) no se ha probado dinámicamente. Fuente: `fcn.00009500`. [pendiente]
- TMIC, 2026-12-06: `fcn.00009450` es un CRC32 reflejado con tabla de 256 entradas (`crc = tabla[(crc^byte)&0xff] ^ (crc>>8)`, con inversión inicial y final), un checksum no criptográfico de 32 bits, coherente con el CRC de libdvr.so ya documentado. Fuente: `fcn.00009450` (0x9450). [verificado]
- TMIC, 2026-12-06: no hay invocación de intérprete ni de comandos externos en la lógica de actualización: no existe la cadena `/bin/sh` ni `busybox`, ni símbolos/cadenas de `system`, `execve`, `popen` o `fork` (las cadenas "...system call" son de `strerror`). Fuente: tabla de cadenas de `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: el reinicio ("Reboot by extern upgrader tool", 0x1edf3, referenciado desde `fcn.000094d4`) se hace por llamada al sistema, no por shell. Fuente: `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: no hay comprobación de versión ni de downgrade del firmware; la cadena "incompatible version" (0x1faa4) procede de zlib, no de la lógica del upgrader. El único control de procedencia es la igualdad de `buildid` en la ruta de fichero, que no impide reflashar una versión anterior con el `buildid` correcto. Fuente: `/bin/upgrader`, `fcn.00009d28`. [verificado]
- TMIC, 2026-12-06: queda por validar en la cámara el origen de las conexiones aceptadas en el puerto durante un upgrade, si Sofia valida la imagen antes de alimentar el socket, y los rangos de tamaño exactos admitidos por cada ruta; estos puntos requieren observación dinámica del dispositivo y quedan fuera del análisis estático de este binario, que no se ejecuta. [pendiente]

## Verificación dinámica (qemu-user, 2026-12-06)

- TMIC, 2026-12-06: con el análisis dinámico autorizado por el alumno, se ejecutó `/bin/upgrader` bajo `qemu-arm-static` con el rootfs del firmware (romfs + user), en entorno aislado, como no-root y sin red. Sin argumentos imprime su uso y confirma los tres modos: `sofia 0xe32dc user.img romfs.img uboot.img`, `file <bin>`, `upimg update.img 0x33fa`; build time `Jul 26 2023 19:49:34`. Fuente: ejecución qemu de `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: en modo `file`, `upgrader` abre la imagen como **archivo ZIP** (`zzip_opendir failed:<ruta>` con ficheros no-zip), confirmando en vivo que el contenedor de actualización es un ZIP procesado por la librería zzip/zlib enlazada; el zlib del firmware procesa, por tanto, la entrada de actualización (relevante para el eje de CVE de zlib). Fuente: ejecución qemu con ficheros de prueba. [verificado]
- TMIC, 2026-12-06: alimentado un ZIP válido mínimo con una entrada `u-boot.img` benigna, la ejecución recorre en vivo toda la cadena de aceptación y la registra: reconoce la partición por nombre (`--- u-boot.img`, `partcnt:1`), ejecuta el `FlashInit` que desmonta las particiones (`umount Custom Failed`, `umount Web Failed`), valida el tamaño (`'u-boot.img' partSize invalid:0`), valida el CRC (`check CRC err, stop and reboot`) y aborta con `update Failed` + `Reboot by extern upgrader tool`. En ningún punto aparece un paso de verificación de firma. Esto corrobora dinámicamente el hallazgo estático: la aceptación se basa en nombre+tamaño+CRC, sin autenticidad. Fuente: ejecución qemu con ZIP de prueba. [verificado]
- TMIC, 2026-12-06: no se forjó una imagen que supere el CRC (sería construir una imagen flasheable = exploit); la auditoría se detiene en observar las puertas de validación, no en producir una imagen aceptada. Fuente: decisión de alcance. [verificado]

## Limitaciones del método

- TMIC, 2026-12-06: descompilación estática con radare2 5.5.0 sin plugin de pseudo-C (r2dec no quedó instalado); el binario es estático y stripped, por lo que los nombres son `fcn.xxxxxxxx` anclados por cadenas y xrefs. Ahora sí se ejecutó bajo qemu-user (ver "Verificación dinámica"). [verificado]
- TMIC, 2026-12-06: de las 286 funciones de `afl`, 50 están en la región del programa (0x8000-0xe800); se revisó cada una con `pdsf` (cadenas y llamadas) y las de decisión se descompilaron. Fuente: `pdsf` sobre las 50 funciones de `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: desglose de esas 50 funciones por rol — lógica de actualización: `main` (0x8218), `fcn.00009d28` (verificar+quemar fichero), `fcn.00009b88` (orquesta sofia), `fcn.0000976c` (UpdatePart), `fcn.000095d8`/`fcn.00009500` (socket), `fcn.00009450` (CRC32); primitivas de flash con comprobación de dirección: `fcn.00009144` ("FlashWrite Invalid Addr"/"Doesn't Alias"/"Mem Erase Failed") y `fcn.000092f8` ("FlashRead Invalid Addr"); infraestructura de placa: `fcn.00008ea4` (FlashInit), `fcn.000094d4` (reboot), `fcn.00009390` (watchdog `/dev/wdt`), `fcn.0000a7b8` (MMZ `/dev/mem`); resto: glue de la librería zzip/zlib (`fcn.0000af5c`, `fcn.0000b790`, `fcn.0000c860` con strcmp/strchr, y funciones sin cadenas de 0xa000-0xd000) y pequeños auxiliares. Ninguna fuera de la lógica de actualización toma decisiones sobre entrada externa ni invoca comandos. Fuente: `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: el contenedor de la actualización (ZIP) lo parsea la librería zzip enlazada estáticamente; los posibles fallos de parseo a nivel de librería son un eje distinto del de esta auditoría de lógica y se tratan con la revisión por versión de zlib/zzip del inventario. [pendiente]

## Veredicto de lógica por función de decisión

- TMIC, 2026-12-06: `main` (0x8218) decide el modo por `argv[1]` y, en `upimg`, si existe `/mnt/custom/ImageHeadCheck` para fijar la referencia de `buildid`; también aplica el XOR de la ruta `.dec`. Veredicto: el XOR no es cifrado y, si `ImageHeadCheck` no existe, la referencia queda vacía y el flujo continúa, lo que debilita el control de `buildid`. Fuente: `main`. [verificado]
- TMIC, 2026-12-06: `fcn.00009d28` acepta la imagen solo si cumple magic "XM-DVR", magic de partición `0x56190527`, tamaño en rango, `buildid` igual y CRC igual, y entonces quema. Veredicto: cadena de comprobaciones coherente como anti-brick, pero la integridad es un CRC forjable y magic y `buildid` son datos del propio fichero, así que no autentica el origen. Fuente: `fcn.00009d28`. [verificado]
- TMIC, 2026-12-06: `fcn.00009b88` acepta cada partición solo si el tamaño está en rango y el CRC coincide, y si todas pasan, quema. Veredicto: no exige magic ni `buildid`, por lo que su control de procedencia es más débil que el de la ruta de fichero; la integridad sigue siendo solo CRC. Fuente: `fcn.00009b88`. [verificado]
- TMIC, 2026-12-06: `fcn.0000976c` (UpdatePart) decide el rango de flasheo por el tamaño recibido y escribe sin reverificar magic, `buildid` ni CRC. Veredicto: confía en que `fcn.00009b88` ya validó; no aporta verificación propia. Fuente: `fcn.0000976c`. [verificado]
- TMIC, 2026-12-06: `fcn.00009500` decide enlazar el socket a `INADDR_ANY:34560` y `fcn.000095d8` acepta la conexión entrante sin autenticar al par. Veredicto: la escucha queda expuesta a todas las interfaces y el código no controla el origen del peer. Fuente: `fcn.00009500`, `fcn.000095d8`. [verificado]
- TMIC, 2026-12-06: `fcn.00009144` y `fcn.000092f8` deciden rechazar direcciones fuera de rango o no alineadas ("Invalid Addr", "Doesn't Alias") y `fcn.00009450` reduce los datos a un checksum de 32 bits. Veredicto: las primitivas de flash acotan correctamente a la partición MTD; el CRC no es un control de autenticidad. Fuente: `fcn.00009144`, `fcn.000092f8`, `fcn.00009450`. [verificado]
- TMIC, 2026-12-06: `fcn.00009408`, `fcn.00009494`, `fcn.0000971c` y `fcn.000096e8` son accesores y envoltorios (progreso, descriptor, accept, close) sin decisión de seguridad propia. Veredicto: sin impacto en la lógica de aceptación o ubicación de la actualización. Fuente: `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: no existe protección anti-downgrade. En todo el binario no hay ninguna cadena de versión, "downgrade", "rollback" ni "older" (`izz`), y el único control de identidad de imagen es `buildid not match` (0x9f20 en `fcn.00009d28`), que es una comparación de **igualdad** del buildid contra la referencia de la placa, no una ordenación de versión. Veredicto: una imagen más antigua con el mismo buildid, magic y CRC válidos se acepta igual que una nueva; el flasheo no distingue ni impide el retroceso de versión. Fuente: `fcn.00009d28`, `izz` de `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: desensamblado de los auxiliares que no deciden sobre la actualización — `fcn.00009408` construye la tabla CRC32 reflejada (bucle de 0x100 entradas con el polinomio en `[0x944c]`), `fcn.00009494` calcula el porcentaje de progreso con coma flotante VFP (`[0x4ac]/[0x4b0]*100`, `vdiv`/`vmul`/`vcvt`), `fcn.0000a2b0` mapea memoria física abriendo `/dev/mmz` y llamando a `mmap` ("Memory Map Failed"), y `fcn.0000bbfc`, `fcn.0000c218` (versión "1.2.3"), `fcn.0000c990` y `fcn.0000cb84` son internos de la librería zzip/zlib que despachan por puntero de función (`blx r3`) sobre el descriptor de archivo. Veredicto: ninguno toma decisiones sobre la entrada de actualización externa; son tabla CRC, progreso, memoria y lógica de descompresión de librería. Fuente: `/bin/upgrader` (`pdf` de cada función). [verificado]

## Inventario de las 50 funciones del programa

- TMIC, 2026-12-06: la tabla enumera las 50 funciones de la región del programa (0x8000-0xe800); cada una se revisó por desensamblado (`pdf`) y por sus llamadas y cadenas (`pdsf`). Fuente: `/bin/upgrader`. [verificado]

| Dirección | Rol | Evidencia |
|---|---|---|
| 0x80d4 | Stub del runtime C | sin llamadas ni cadenas |
| 0x80f0 | `__stack_chk_fail` (fortify) | "stack smashing detected: … terminated" |
| 0x8218 | `main`: selección de modo y orquestación | cadenas de modos y "useage" |
| 0x8a14 | entry0 / arranque CRT | entrada ELF |
| 0x8a50 | Auxiliar del runtime | sin cadenas |
| 0x8ab8 | Envoltorio de 0x8a50 | llama a 0x8a50 |
| 0x8b00 | Thunk de constructores | `call r3` |
| 0x8b58 | Tamaño de sector/partición para FlashWrite | llamada desde 0x9144 |
| 0x8ea4 | FlashInit: `/proc/mtd` + umount `/mnt/custom`,`/mnt/web` | "FlashInit:" / "umount … Failed" |
| 0x9144 | FlashWrite con validación de dirección y alias | "FlashWrite Invalid Addr" / "Doesn't Alias" |
| 0x92f8 | FlashRead con validación de dirección | "FlashRead Invalid Addr" |
| 0x9390 | Watchdog `/dev/wdt` | "open watchdog" / "WatchdogWrite Failed" |
| 0x9408 | Accesor de variable global | sin cadenas ni llamadas |
| 0x9450 | CRC32 reflejado con tabla | `crc = tabla[(crc^b)&0xff]^(crc>>8)` |
| 0x9494 | Accesor de progreso | "process : %d" lo imprime el llamador |
| 0x94d4 | Reboot | "Reboot by extern upgrader tool" |
| 0x9500 | Crea socket TCP de escucha (0.0.0.0:34560) | "create listen socket fail!" |
| 0x95d8 | SocketAccept (select + accept) | "SocketAccept" / "accept fail!" |
| 0x96e8 | Cierre del socket | llama a close (0x16e50) |
| 0x971c | Envoltorio de accept/envío | llama a 0x95d8 |
| 0x976c | UpdatePart (ruta socket) | "UpdatePart" / "OPSystemUpgrade" |
| 0x9b88 | Orquesta la ruta sofia: CRC por partición | "check CRC err, stop and reboot" |
| 0x9d28 | Verificar y quemar por fichero | "XM-DVR" / "buildid not match" / "test crc failed" |
| 0xa2b0 | MMZ: mmap de `/dev/mmz` | "Memory Map Failed" |
| 0xa7b8 | MMZ: `/dev/mmz`, `/dev/mem` | "MmzGetAddr failed" |
| 0xa940 | Init de objeto zzip | open/strcpy/memset |
| 0xaa24 | Envoltorio zzip | llama a 0xa940 |
| 0xab24 | zzip opendir | malloc + 0xd56c |
| 0xabf4 | zzip opendir_ext_io | malloc + 0xd56c |
| 0xae54 | Fija errno | llama a 0x11cf4 |
| 0xaeb4 | zzip closedir/free | free + 0xf794 |
| 0xaf5c | Abre entrada del zip o partición (VFS) | cabecera "PK\x03\x04", "1.2.3" |
| 0xb790 | Lectura bufferizada de entrada | llama a inflate (0xdf04) |
| 0xbbfc | zzip readdir/scan de entradas | af5c / strcmp / strchr |
| 0xc218 | Init zzip (versión "1.2.3") | "1.2.3" |
| 0xc818 | Stub trivial | 8 bytes |
| 0xc860 | Casa nombre de entrada en el zip | strchr / strcmp |
| 0xc980 | Stub trivial | 16 bytes |
| 0xc990 | Seek/lectura zzip | memmove |
| 0xcb84 | Apertura e inflado de entrada | calloc |
| 0xcf94 | Libera/cierra entrada zzip | free ×5 |
| 0xd178 | zzip: helper de archivo | glue |
| 0xd2f0 | zzip: helper de archivo | glue |
| 0xd56c | zzip: abrir `.zip` | ".zip" + c990/cb84/d2f0 |
| 0xda60 | zlib inflate: helper | glue |
| 0xdb14 | zlib inflate: helper | glue |
| 0xdba4 | zlib inflate: helper | glue |
| 0xdce8 | zlib inflate: helper | glue |
| 0xddd8 | zlib inflateInit/reset | llama a 0xdce8 |
| 0xdf04 | zlib `inflate()` | "incorrect header check" / "invalid distance too far back" + CRC32 |

- TMIC, 2026-12-06: salvo la lógica de actualización (main, 9d28, 9b88, 976c, 95d8, 9500, 971c, 96e8, 9408, 9494, 9450) y las primitivas de flash (8b58, 9144, 92f8), las demás funciones son infraestructura de placa (8ea4, 94d4, 9390, a2b0, a7b8), runtime C (80d4, 80f0, 8a14, 8a50, 8ab8, 8b00) o librería zzip/zlib; ninguna de ellas decide sobre entrada externa ni invoca comandos. Fuente: `/bin/upgrader`. [verificado]
- TMIC, 2026-12-06: `fcn.0000df04` es `inflate()` de zlib y descomprime la imagen del firmware (entrada controlable por quien la suministre); por tanto el aviso de versión de zlib del inventario (CVE-2018-25032, CVE-2022-37434) es aplicable también a esta ruta. Fuente: `fcn.0000df04`, `fcn.0000b790`. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier de candidatos]] · [[02-Asignaturas/tmic/recursos/2026-10-31-primer-analisis-firmware|Primer análisis estático]] · inventario `2026-12-04-inventario-candidatos-firmware.xlsx`.
