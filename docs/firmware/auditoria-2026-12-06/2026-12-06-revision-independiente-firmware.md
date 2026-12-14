---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Revisión independiente del firmware BESDER: defectos propios y avisos aplicables"
kind: informe
location: "LaboratorioCamara/2026-10-31-uart/InvestigacionFirmware/regiones-mtd"
temas: [firmware, ingenieria-inversa, vulnerabilidades, dvrip, onvif, video, kernel, auditoria]
status: completado
updated: 2026-12-12
sources:
  - "Muestra Sofia SHA-256 e3422c68a749352c15d93d8d619e9033224f6993eeff16b0ee6ed87dc6858d74, verificada el 2026-12-06"
  - "Análisis estático propio con radare2 5.5.0, readelf/objdump, capstone y Ghidra 12.2; sin ejecución"
  - "Capturas Flujo_cargar_pagina_login_incorrecto_y_correcto.pcapng e Interaccion_camara_interfaz.pcapng, lectura con TShark"
  - "Corpus local 2026-11-08-cve y avisos primarios de NVD/MITRE/VulDB"
  - "Fichas previas 2026-12-06-* y 04-IA/board-coordinacion-astra.md"
---
# TMIC · Recurso · Revisión independiente del firmware BESDER

**Tesis.** Esta compilación no ofrece una cadena de confianza de extremo a extremo. La actualización se reduce a CRC y comprobaciones del propio fichero; el login DVRIP transporta un secreto reutilizable sin nonce; la sesión es un contador predecible; la configuración y las cuentas se guardan sin atomicidad y pueden declarar éxito tras un fallo; el pipeline de detección conserva el último resultado cuando la inferencia falla; y el kernel es un 3.10.103 sin canarios ni KASLR. Además, varios avisos públicos de la familia XiongMai son aplicables **por presencia de la función**, aunque el build exacto no figure en la lista del aviso.

El informe separa tres cosas: **defecto demostrado en la muestra**, **consecuencia inferida** y **observación pendiente en la unidad**. Ninguna prueba se ha ejecutado contra la cámara; todo es estático o lectura de capturas.

## 1. Qué debe atender el propietario primero

| Prioridad | Qué puede salir mal | Componente | Consecuencia respaldada | Acción inmediata |
|---|---|---|---|---|
| **P1** | ONVIF podría aceptar operaciones sin comprobar contraseña | `Sofia`, ONVIF 8899/80 | **CVE-2025-65856**: respaldado que `OnvifPwdCheckout.Enable=false` y el stack 21.06 están presentes, y que `0x1ae9c8` no exige `Security` cuando el bit 0 de `0x565960` es 0; inferido que un cliente ONVIF puede consultar información/URIs sin credenciales | `OnvifPwdCheckout.Enable=true`; WS-Security obligatorio; deshabilitar ONVIF si no se usa |
| **P1** | Actualización por red sin atar la imagen al modelo/buildid y con éxito falso | `upgrader` 34560, `CUpgrader::onUpgrade` | **BES-PER-04 + BES-PER-03**: la ruta socket valida tamaño/CRC pero no magic/buildid; el padre declara `UpgradeFinish` sin `WEXITSTATUS` | Bloquear 34560; no actualizar por red; exigir firma y readback; corregir el estado de éxito |
| **P1** | Robo o replay de la credencial de administración en la LAN | `Sofia`, DVRIP 34567 | **BES-SVC-06**: secreto corto en claro, sin nonce, reutilizable (replay). **BES-SVC-05**: SessionID contador `0x%08x`; el secuestro no está demostrado | TLS/VPN; segmentar la cámara; cambiar la contraseña; no exponer 34567 |
| **P2** | Un cambio de cuenta o de configuración se confirma y luego se pierde | `Sofia`, `Account1/2`, `Json/*` | **BES-PER-01 + BES-PER-02 + BES-PER-05**: éxito falso si fallan las dos copias; guardado no atómico; fallback a defaults | Copia de la config; evitar cortes; actualizar; verificar cuentas tras reiniciar |
| **P2** | La detección de personas queda obsoleta o la alarma se pega | `Sofia`, `PedProc_v2`/`Display_osd` | **BES-VID-01 + BES-VID-02 + BES-VID-03**: el fallo no publica estado; el consumidor no distingue fallo de «sin detección»; el OSD conserva cajas | No confiar en la alarma como único control; reiniciar el módulo tras un fallo; corregir el contrato |
| **P2** | El bloqueo de fuerza bruta se elude cambiando la contraseña | `Sofia`, `AddLock` | **BES-SVC-04**: el contador solo avanza si se repite la misma contraseña; umbral 5 y bloqueo de IP 1800 s | Vigilar intentos; no confiar en el bloqueo; corregir el contador |
| **P3** | Un proceso con root accede a memoria física arbitraria y puede vaciar el asignador | `mmz.ko` | **BES-KER-01 + BES-KER-02**: `mmz_mmap` sin acotar; `MmzReset` sin propiedad | No es remoto; contener el daemon; corregir el driver |
| **P3** | DoS remoto por la pila TCP/IP y Wi-Fi/TLS débiles | kernel 3.10.103, `wpa_supplicant` 2.6, PolarSSL 1.3.x | **BES-KER-04**: SegmentSmack/FragmentSmack/SACK, KRACK, PolarSSL; sin backport oficial | Filtrar en el borde; actualizar o aislar; no usar Wi-Fi abierta |
| **P3** | Alcance del acceso físico a la unidad | UART, SD, U-Boot | **BES-PER-06 + BES-KER-03**: configuración de consola, `sd_run.sh`, U-Boot editable | Control físico; sellar UART; no dejar SD; secure boot |
| **P3** | El cliente web descarga un ActiveX por HTTP | PC del operador | **BES-SVC-08**: `xmsecu.com:8080/ocx/NewActive.exe` sin hash ni HTTPS | No usar la UI web en redes no confiables; migrar de cliente |
| **Indet.** | `ModifyUser` tiene autorización invertida, pero no se localiza llamador | `Sofia` | **BES-SVC-01**: defecto confirmado; escalada a `admin` refutada por R1; alcanzabilidad indeterminada | Corregir la lógica; revisar plugins/procesos externos |
| **Indet.** | `upgrade.cgi` podría no exigir sesión | `Sofia` HTTPD | **BES-SVC-09**: el parser rutea antes de una comprobación visible; handler no analizado | Exigir sesión/CSRF/`SysUpgrade`; probar en banco |
| **Descartado** | Un mensaje 1009 con `Ret:100`/`SessionID` no marca la sesión | `Sofia`, DVRIP | **CVE-2024-3765 refutado por R3**: el handler real `0x208e54` exige contraseña, no lee `SessionID` y escribe `[conn+0x14]=1`, no `[conn+0]=100` | Mantener 1009/1010 fuera de la lista pre-login como defensa; no hay CVE aplicable en esta build |

## 2. Defectos propios

### 2.1 Actualización y persistencia

- **BES-PER-04 · La ruta socket del `upgrader` no ata la imagen al modelo.** En `0x9b88` se valida el tamaño y el CRC de cada parte, pero no el magic `0x56190527` ni el buildid; la ruta fichero `0x9d28` sí lo hace. `FlashWrite` (`0x9144`) solo compara el retorno de `write()` con la longitud, y `main` (`0x88e0`) reinicia tanto en éxito como en fallo. Si 34560 es alcanzable, un ZIP con tamaño y CRC válidos no está atado a esta cámara. **Consecuencia respaldada:** la ruta de red no hereda las comprobaciones de Sofia. **Inferida:** brick o arranque con imagen parcial. [Evidencia: board, BES-PER-04]
- **BES-PER-03 · `UpgradeFinish` sin esperar al hijo.** `CUpgrader::onUpgrade` (`0x4564c`) hace `vfork`+`execv("/var/upgrader")`, un único `waitpid(WNOHANG)` y, si el pipe se cierra, duerme 200 s y declara `Process:100`/`UpgradeFinish` sin mirar `WEXITSTATUS`. **Consecuencia respaldada:** EOF se convierte en éxito. **Inferida:** falsa confirmación y arranque con partición parcial. [BES-PER-03]
- **BES-PER-01 · `SaveFile` devuelve éxito si fallan las dos copias de cuentas.** `0x3fc14` abre `Account1` y `Account2` con `fopen("wb")`, registra el fallo de `fwrite` y sigue; `0x40198` pone `r5=1` y los llamadores responden `Ret=100`. **Consecuencia respaldada:** el flujo de respuesta trata el fallo de E/S como éxito. **Inferida:** un alta, borrado o cambio de contraseña puede no persistir y reaparecer tras reiniciar. [BES-PER-01]
- **BES-PER-02 · Guardado JSON no atómico.** `CConfigManager::saveFile` (`0x23458`) limpia el flag dirty antes de escribir, ignora `remove`/`rename`, trunca el principal con `gzopen("wb")` y no propaga el fallo de `gzwrite`; no hay `fsync`. La muestra ya tiene `General`/`General.second`, `NetWork`/`NetWork.second` y `System`/`System.second` de generaciones distintas. **Consecuencia respaldada:** el código no propaga el fallo y el cargador acepta copias por fichero. **Inferida:** pérdida silenciosa de ajustes y del mapa de usuarios ONVIF. [BES-PER-02]
- **BES-PER-05 · Corrupción de cuentas → defaults.** Si `Account1` y `Account2` no parsean, `CUserManager::initialize` (`0x3d900`) llama a `SetDefault` y emite `AccountRestore`; si `Users` es nulo, intenta restaurar desde `/mnt/mtd/Log/adpw`. **Consecuencia respaldada:** el camino existe y no aborta. **Inferida:** corromper ambas copias puede devolver el equipo a una cuenta por defecto. [BES-PER-05]
- **BES-PER-06 · Script de la SD como root.** `netinit`/`dvrHelper` monta la SD en `/home` y ejecuta `/home/sd_run.sh` con `/bin/sh`, sin tamaño, CRC ni firma; la «atadura a MAC» solo escribe el MAC actual. **Consecuencia respaldada:** ejecución de un script de la SD como root. **Inferida:** una SD preparada ejecuta código arbitrario. [BES-PER-06]

### 2.2 Servicios, sesiones y cuentas

- **BES-SVC-06 · Credencial reutilizable en claro.** El login DVRIP envía `CommunicateKey` vacío y un `PassWord` ASCII corto, sin nonce ni challenge; `EncryptType:"MD5"` es una etiqueta, no un digest de 32 hex; el canal es TCP/34567 sin TLS. **Consecuencia respaldada:** un observador pasivo obtiene un secreto reutilizable; un replay es indistinguible de un login legítimo. [BES-SVC-06]
- **BES-SVC-05 · SessionID predecible.** El ID es un contador global de 32 bits (`0x4efa2c`), formateado `0x%08x` (`0x467ab9`, `0x204204`). R1 confirma generación y formato, pero **no** el secuestro: falta demostrar que el servidor acepte el ID sin asociarlo al socket/IP y una operación que confíe solo en él. [BES-SVC-05]
- **BES-SVC-03 · Oráculo de usuarios.** El login produce 205 (no existe), 203 (contraseña mala), 206 (bloqueado), 207 (blacklist) y 208 (en uso); solo para nombres distintos de `admin` se envían tal cual; para `admin` se enmascaran como 124/137. **Consecuencia respaldada:** enumeración de cuentas distintas de `admin` y detección de estado sin contraseña. [BES-SVC-03]
- **BES-SVC-04 · Bloqueo eludible.** `AddLock` (`0x3b4b4`) solo incrementa si la IP ya está en la lista y la contraseña es idéntica; el umbral es 5 y el bloqueo de IP 1800 s. Cambiar el secreto en cada intento no incrementa. **Consecuencia respaldada:** password spraying sin bloqueo; repetir la misma contraseña bloquea la IP (DoS de un NAT compartido). [BES-SVC-04]
- **BES-SVC-02 · Permisos de grupo no aplicados.** La comprobación interna de permisos (`[función y dirección retenidas hasta divulgación responsable]`) lee solo `Users[i].AuthorityList`; no fusiona `Groups[].AuthorityList`. **Consecuencia respaldada:** cuando las listas difieren, la autorización usa la del usuario; cambiar el grupo no cambia los permisos efectivos de sus usuarios. [BES-SVC-02]
- **BES-SVC-01 · `ModifyUser` con autorización invertida, sin escalada demostrada.** `0x3a7f8` comprueba `"Account"` en **otros** usuarios (salta el objetivo) y en el request, no en el solicitante. R1 añade: exige la contraseña del objetivo, delega en `ModifyPassword`, **no escribe `AuthorityList`** y **no tiene llamador localizado** (solo la vtable `0x3ef2f4`). **Consecuencia respaldada:** defecto de autorización. **Refutado:** toma de `admin` o cambio de authority por esta ruta. [BES-SVC-01]
- **BES-SVC-08 · ActiveX por HTTP.** `web/config.js` apunta a `http://xmsecu.com:8080/ocx/NewActive.exe` y `web.cab` sin hash ni HTTPS; el login de `index.htm` se delega en `ocx.Login`. **Consecuencia respaldada:** la integridad del cliente de administración depende de un binario externo sin integridad. **Inferida:** MITM en el PC del operador. [BES-SVC-08]

### 2.3 Vídeo, detección y OSD

- **BES-VID-01 · Fallo de inferencia indistinguible de «sin detección».** Si `XM_IA_PedDect_Work` falla o devuelve >6 objetivos, `PedProc_v2` no escribe `[state+0x4c]` ni `[state+0x50]`; el consumidor lee el último resultado. `Ped_GetResult` devuelve el indicador, no un estado. **Consecuencia respaldada:** si el último estado era 0, el fallo se ve como «sin detección»; si era 1, la alarma queda pegada. [BES-VID-01]
- **BES-VID-02 · Overlay congelado.** En el camino de fallo no se llama a `Display_osd`; las regiones conservan la última geometría. **Consecuencia respaldada:** si el vídeo sigue y la inferencia falla, las cajas quedan congeladas indefinidamente. [BES-VID-02]
- **BES-VID-03 · Estado obsoleto tras recrear.** `Ped_Destory`/`Ped_Create` no reinician `+0x4c`/`+0x50`; antes del primer frame válido, `Ped_GetResult` devuelve el resultado anterior. [BES-VID-03]
- **BES-VID-04 · Consumidor sin capacidad.** `Ped_GetResult` copia `count` sin comparar con el destino; la fachada ignora el retorno. El productor acota a 6, así que es defensa en profundidad, no una ruta demostrada. [BES-VID-04]
- **BES-VID-05 · `Livdvr_hichannelSendMsg` sin cota.** `libdvr.so` `0x21ad8` copia `len` a un frame de `0x104` sin `len<=0x101`; ningún binario de MTD3 importa la función. Defecto latente, no vulnerabilidad demostrada. [BES-VID-05]
- **BES-VID-06 · Coordenadas sin validar en `CaptureSetCover`.** La ruta `Display_osd` filtra el orden; la ruta PFDR no. Si `x2<x1`, el `width` unsigned puede ser enorme. Falta analizar `xm530_rgn.ko` para saber si el driver acota. **Indeterminado.** [BES-VID-06]

### 2.4 Kernel y controladores

- **BES-KER-01 · `mmz_mmap` sin acotar.** Si `vm_pgoff` no cae en ningún bloque, el driver no devuelve error: desbloquea y llama a `remap_pfn_range` con `pfn=vm_pgoff`; tampoco acota la longitud. Con `mmz_start=0x82300000` y `size=0x5D00000` (de `loadxm530` y `mem=35M`), un `pgoff<0x82300` mapea la RAM del kernel. **Consecuencia respaldada:** lectura/escritura de memoria física desde un proceso con el fd. **Límite:** post-root (`/dev/mmz` 0600/0660 root:root). [BES-KER-01]
- **BES-KER-02 · `MmzReset` sin propiedad.** El ioctl `0x4D00` hace `kfree()` de todos los nodos; `mmz_free` es un stub; `strncpy` no garantiza NUL. **Consecuencia respaldada:** un proceso con el fd puede vaciar la lista y corromper el pipeline. Post-root. [BES-KER-02]
- **BES-KER-03 · Kernel 3.10.103 sin endurecimiento.** Sin `.config`, sin `kallsyms`, sin `__stack_chk_fail`, sin firma de módulos, sin KASLR; U-Boot 2014.04 editable y una referencia estática a la consola serie. **Consecuencia respaldada:** cualquier primitiva de escritura en kernel es estable. [BES-KER-03]

  TMIC, 2026-12-12: En esta cámara, conectar la interfaz serie UART no concede una sesión root. La sesión con privilegios se obtuvo tras un proceso adicional documentado en el [[02-Asignaturas/tmic/recursos/2026-11-06-cierre-laboratorio-xm530|registro del laboratorio del 6 de noviembre]]. Fuente: corrección del alumno sobre la unidad estudiada. [verificado]
- **BES-KER-04 · Avisos de terceros.** Dirty COW (local), SegmentSmack/FragmentSmack y SACK 2019 (remotos, sin backport en 3.10), KRACK en `wpa_supplicant` 2.6, PolarSSL 1.3.x. **Consecuencia inferida:** DoS remoto y debilidades Wi-Fi/TLS; no se demostró explotación. [BES-KER-04]
- **BES-KER-05 · zlib descartado.** `libz.so.1.2.8` no la importa ningún ELF; el único `inflate` real es 1.2.3 estático en `upgrader`. CVE-2018-25032 y CVE-2022-37434 no son alcanzables por la librería compartida. [BES-KER-05]

## 3. Avisos públicos aplicables

| CVE | Veredicto | Por qué | Límite |
|---|---|---|---|
| **CVE-2024-3765** | **Descartado en esta build** | msgid 1009 es pre-login y llega a `CmdsUserLogin`, pero `0x208e54` (`OnDASlogin`) exige contraseña, no lee `SessionID` y no copia `Ret` a `[conn+0]`; escribe `[conn+0x14]=1` | La PoC pública puede aplicar a otra build; no se descarta otro handler que use `Ret` |
| **CVE-2025-65856** | **Confirmado con reserva** | ONVIF 21.06; `OnvifPwdCheckout.Enable=false`; gate `0x1ae9c8` sin `Security` si bit 0 de `0x565960` es 0; handlers `SystemReboot`/`GetDeviceInformation` sin auth propia | No se probó que el bit sea exactamente `OnvifPwdCheckout.Enable`; no se trazaron los 31 endpoints |
| **CVE-2021-38827 / 38828** | **Aplicable por mecanismo** | Login en claro/reutilizable; SessionID predecible | No se probó replay; versión nominal antigua |
| **CVE-2021-41506** | **Aplicable en código; exposición local** | `dvrHelper`/`libdvr` con contraseña estática; `rcS` bind 127.0.0.1:9578 | No se probó el login; no se confirmó la contraseña activa |
| **CVE-2026-79395** | **Aplicable condicional** | `0x1ae594` acepta si `[cuenta+0x4c]==0` | Falta una cuenta con contraseña vacía |
| **CVE-2019-11878** | **Plausible; condicionado; no alcanzable por defecto** | El código existe, pero la ruta exige `table[0x57]` (AES) y `[r4+0xc]==0x63`; el default es 0 y la config no lo activa. R3: DoS por asignación no acotada demostrado; lectura/escritura fuera del cuerpo inferidas | Solo si se activa AES; falta el framing TCP para probar un largo enorme |
| **CVE-2025-65857** | Plausible | `GetStreamUri` podría devolver `user/password` en el URI | Falta la rama por defecto |
| **CVE-2026-79394** | Plausible, con indicio en contra | `RTSP.IsServer=true`; `Server.Anonymity=false` sugiere auth | Falta un `DESCRIBE` sin `Authorization` |
| **CVE-2022-26259 / 45460** | Indeterminado | HTTP/RTSP están en Sofia; no se localizó la función del aviso | Productos DVR/NVR |
| **CVE-2022-45045** | Probablemente parcheado | `OPMachine`/`DebugShell` existen como nombres, pero no hay `system()`/`popen()` alcanzable | Falta el campo JSON exacto |

**Descartes con evidencia:** CVE-2017-7577, CVE-2017-16725 y CVE-2018-10088 (no hay `uc-httpd`/`NetSurveillance`); CVE-2019-10710/10711 y CVE-2020-9527/9528/9529 (Hi3510/HiChip, no XM550); CVE-2018-17915/17917/17919 (servicio cloud XMeye); CVE-2023-39068 (`service.XM` ausente); CVE-2026-120226 (`P2PAPI.dll` de Windows); CVE-2026-34005 (no hay `hostname %s`/`system()`); CVE-2026-79393 (no hay `wsa5:Action` ni el patrón); CVE-2026-79396 (no hay `bin/config.xml`); CVE-2020-22253 (9530 deshabilitado). El detalle está en [board, BES-CVE-08].

## 4. Discrepancias con análisis anteriores

| Afirmación previa | Lo que muestra esta revisión | Estado |
|---|---|---|
| 205 = «User not valid» y 206 = «locked» como códigos universales del wire | Son internos; solo se envían para nombres distintos de `admin`; para `admin` se enmascaran 124/137; 203 = contraseña mala | Corregido y ampliado (BES-SVC-03) |
| El bloqueo DVRIP tiene un umbral inalcanzable | El umbral es **5** y el bloqueo de IP **1800 s**; el defecto es que solo incrementa con la misma contraseña | Corregido por A3 y el coordinador (BES-SVC-04) |
| `ModifyUser` permite a cualquier sesión modificar cualquier cuenta, incluida `admin` | La función comprueba otros usuarios/el request, salta el objetivo, exige la contraseña del objetivo, no escribe `AuthorityList` y no tiene llamador localizado | **Escalada refutada** por R1 (BES-SVC-01) |
| El SessionID predecible permite secuestrar una sesión | Generación/formato confirmados; falta el eslabón de aceptación por ID y la comprobación de IP | Rebajado a no demostrado (BES-SVC-05) |
| `mmz_mmap` devuelve `-EINVAL` | Devuelve `-EAGAIN` (`mvnne r0,#10`) | Corregido por R2 (BES-KER-01) |
| La ruta socket del `upgrader` omite `"XM-DVR"`, magic y buildid | La omisión material es el magic `0x56190527` y el buildid; `"XM-DVR"` es cabecera de contenedor y la ruta ZIP no la lee | Matizado por R2 (BES-PER-04) |
| `libdvr.so` contiene el parser de medios/OSD/DVRIP | No lo contiene: 1603 símbolos de LED/frontboard/PTZ/motor/NAND/backup/red/wifi/JSON/cripto | **Descartado** por A1 (BES-VID-07) |
| zlib 1.2.8 entra en los rangos de CVE-2018-25032/CVE-2022-37434 | Ningún ELF importa `libz`; el único `inflate` real es 1.2.3 en `upgrader` | **Descartado por alcanzabilidad** (BES-KER-05) |
| CVE-2019-11878 es aplicable | El código existe, pero la ruta exige `table[0x57]`; el default es 0 y la config no activa AES | **Condicionado / no alcanzable por defecto** (BES-CVE-02) |
| El consumidor de `PedProc_v2` guarda el recuento y procesa la salida con éxito | Cierto, pero el camino de fallo no publica nada y el consumidor no distingue fallo de cero detecciones | Ampliado (BES-VID-01) |
| CVE-2024-3765 no aplica porque el build no está en la lista | R3 demuestra que el handler real (`0x208e54`) exige contraseña y no copia `Ret` a `[conn+0]`; la versión no era el criterio, pero el mecanismo tampoco está | **Descartado en esta build** (BES-CVE-01) |

## 5. Descartes importantes

- **No hay OOB por recuento en `Display_osd` ni por índice en `CaptureSetCover`:** clamp a 15, índice <32, canal < `[0x4cca94]`, retorno −1; el camino de limpieza deshabilita las regiones sobrantes.
- **`libdvr.so` no parsea medios/OSD/DVRIP:** es una biblioteca de periféricos, red, backup, JSON y cripto; `dvr_hichannelRecvCb` es una trama serie que sí valida longitud.
- **zlib 1.2.8 no tiene consumidor:** los CVE de 2018/2022 no son alcanzables por la librería compartida.
- **CVE de otras familias:** uc-httpd/NetSurveillance, Hi3510/HiChip, cloud XMeye, `service.XM`, `P2PAPI.dll` de Windows, `bin/config.xml` de otra build OEM, `wsa5:Action` de ONVIF 16.12 y `HostName`→`system()` no están presentes.
- **9530 no está habilitado:** `TranCommData.bEnable=false`; el debug real es 9578/loopback.
- **RTSP anónimo no está demostrado:** `RTSP.Server.Anonymity=false` sugiere que se espera autenticación; falta un `DESCRIBE` sin `Authorization`.
- **CVE-2024-3765 no se reproduce en esta build:** el msgid 1009 es pre-login, pero el handler real exige contraseña y no usa `SessionID` como prueba; el `Ret:100` se compara, no se copia. La PoC pública no sustituye la evidencia local.

## 6. Cobertura verificable

| Componente | Qué se examinó | Profundidad | Resultado |
|---|---|---|---|
| `Sofia` (5.109.712 B, SHA-256 `e3422c68…8d74`) | Actualización (`CUpgrader`, `VerifyMx8QSign`), cuentas/sesión (`login`, `IsPasswdValid`, `AddLock`, `SessionID`, dispatcher, comprobación de permisos `[retenida]`, `ModifyUser`, logout, barrido), vídeo (`PedProc_v2`, `Display_osd`, `CaptureSetCover`, `Ped_GetResult`, `HumanDetect`), config (`saveFile`, `start`, `initialize`), HTTP/ONVIF/RTSP | Profunda, dirigida por funciones y cadenas | 20+ hallazgos; correcciones R1/R2/R3 |
| `libdvr.so` (215.315 B, SHA-256 `d08f0267…0cbef`) | 1603 símbolos; debug password; `dvr_hichannelRecvCb`; `Livdvr_hichannelSendMsg`; `hi_channel_send_to_dev`; FIFO | Profunda | 1 defecto latente; parser de medios descartado |
| `upgrader` (108.476 B, SHA-256 `8e2d029c…14fa`) | 50 funciones del programa; rutas fichero/socket; `FlashWrite`/`FlashRead`; `main`; reboot | Profunda | Ruta socket sin magic/buildid; sin readback/rollback |
| `dvrHelper`=`netinit` (18.716 B, SHA-256 `4f6c9bb2…7bd4c`) | Bloque SD; `sd_run.sh`; `setDefaultPasswd`; `Debug_open`; MAC | Profunda | Script de SD como root; credencial estática |
| `mmz.ko` (12.538 B, SHA-256 `c1360818…faa5`) | `mmz_mmap`, `mmz_ioctl`, `MmzReset`, `mmz_alloc`, `mmz_free`, init | Profunda | Mapeo físico sin acotar; reset sin propiedad |
| `mtd1-kernel.bin` (1.572.864 B, SHA-256 `89c12ba9…4fe3`) | Versión, vermagic, `.config`, `kallsyms`, canarios, KASLR, módulos | Profunda | 3.10.103+; sin hardening |
| `mtd0-boot.bin` (262.144 B, SHA-256 `2c3c66a8…f943`) | U-Boot 2014.04; `bootargs`; `bootdelay`; `tftp`/`flwrite` | Profunda | Entorno editable; sin secure boot |
| 29 módulos `.ko` | Vermagic, firmas, `srcversion`; `xm713g`/`cfg80211`/`dwc2`/`bridge` en triage | Triage | Todos cargables; `xm713g` es fork AltoBeam |
| `pbd_*.xmnn`/`pdfeature_*.xmnn` + `.param` | Formato, tamaños, carga en Sofia | Parcial | Sin cabecera; loader no localizado |
| `web/index.htm`, `config.js`, `m.jsp` | Login ActiveX, endpoints, credenciales | Media | ActiveX por HTTP; sin credenciales embebidas |
| mtd5 `Config/Json/*`, `Account1/2` | Generaciones, `OnvifPwdCheckout`, `TranCommData`, `RTSP`, cuentas | Media | `OnvifPwdCheckout=false`; `TranCommData=false`; `Anonymity=false`; `Account1=Account2` |
| mtd4 `CustomConfig/*` | Identidad, red, claves públicas | Media (previa) | Sin clave pública; push a `push.umeye.cn` |
| 29 CVE de aplicación | Producto, versión, función, configuración, parche | Documental + estática | 5 aplicables/condicionales, 1 descartado por refutación (CVE-2024-3765), 1 condicionado no alcanzable (CVE-2019-11878), 5 plausibles, 17 descartados |

**Cifras del inventario:** 574 filas, 113 enlaces, 461 archivos regulares, 396 SHA-256 distintos, 46 ELF y 29 módulos. **Examinados en profundidad:** 7 binarios/imágenes; **triage:** 4 módulos y 29 vermagic; **modelos:** 3 pares; **superficies:** web y config. El resto de las 574 filas está inventariado, no examinado en profundidad.

## 7. Candidatos que siguen abiertos

1. **CVE-2024-3765:** R3 refutó el mecanismo en esta build; queda por revisar si otra build o plugin usa el path `0x209b70→0x208e54`.
2. **CVE-2025-65856:** recorrer los 31 endpoints ONVIF y confirmar uno sin `Security`.
3. **CVE-2025-65857:** determinar qué rama usa `GetStreamUri` (URI con `user/password` o con `token`).
4. **CVE-2026-79394:** `DESCRIBE` RTSP sin `Authorization`; el `Anonymity=false` es un indicio en contra.
5. **CVE-2026-79395:** estado del byte `+0x4c` para `admin` y para cuentas sin contraseña.
6. **CVE-2019-11878:** confirmar el flag `0x57` en runtime; en los defaults es 0.
7. **`upgrade.cgi`:** analizar `0x25063c`/`0x250884` y confirmar sesión/CSRF/`SysUpgrade`.
8. **SessionID:** localizar la función de búsqueda/validación por ID y comprobar si acepta el ID sin IP/socket.
9. **OPMonitor/logout:** comprobar si el stream de medios sobrevive al logout o al cambio de sesión.
10. **RGN:** analizar `xm530_rgn.ko` (`SetAttr`/`SetBitMap`) para cerrar BES-VID-06.
11. **Modelos `.xmnn`:** localizar el `open/read` y la validación de tamaño.
12. **`xm713g.ko`:** revisar los ~40 ioctls con `copy_from_user` variable.
13. **PolarSSL:** fijar la versión exacta y comprobar los CVEs de 1.3.x.
14. **34560:** confirmar alcanzabilidad externa y ventana de ejecución del `upgrader`.
15. **AES/`NotEncryptMsgID`:** confirmar los defaults compilados y la pertenencia de `OPSystemUpgrade`.
16. **Cuentas:** confirmar si existen cuentas distintas de `admin` y la fuerza real del hash.
17. **Alerta:** confirmar si `HumanDetect` se reenvía a la app/centro de monitoreo y con qué timeout.

## 8. Metodología y límites

- **Solo estático:** no se ejecutó el firmware, no se usó qemu, no se contactó 10.0.0.35 ni ningún servicio. Las capturas se leyeron con TShark en modo lectura.
- **Verificación de muestra:** SHA-256 de `Sofia`, `libdvr.so`, `upgrader`, `dvrHelper`, `mmz.ko`, kernel y U-Boot recalculados. Las direcciones son vaddr; en `Sofia`, offset = vaddr − 0x8000 (primer segmento) o − 0x10000 (segundo).
- **Herramientas:** radare2 5.5.0, `readelf`/`objdump`, capstone 5.0.7, Ghidra 12.2 headless, TShark, Python para parsear DVRIP y descomprimir JSON.
- **Segunda lectura:** R1 (cuentas/sesión), R2 (persistencia/kernel) y R3 (CVE críticos). R1 refutó la escalada de `ModifyUser`; R2 corrigió `-EAGAIN` y el alcance de `"XM-DVR"`; R3 refutó CVE-2024-3765, confirmó CVE-2025-65856 con reserva y rebajó CVE-2019-11878 a plausible condicionado.
- **Límites:** no se demostró explotación; los impactos de runtime son inferencias estáticas. La ausencia de un llamador o de una comparación no prueba que no exista en otro binario o plugin. No se reprodujeron credenciales, hashes de contraseña, SessionID ni valores sensibles.
- **Datos que solo el dispositivo puede cerrar:** valor del flag `0x57`, `OnvifPwdCheckout` efectivo, alcanzabilidad de 34560/34567/8899/554, estado `+0x4c` de las cuentas, y el comportamiento real de la alerta/OSD.

## 9. Evidencia y enlaces

- Board de coordinación: [[04-IA/board-coordinacion-astra|board]]. Entradas por lote: [[04-IA/board-coordinacion-astra#Persistencia, arranque y mantenimiento (lote 2)|lote 2]], [[04-IA/board-coordinacion-astra#Servicios, sesiones y cuentas (lote 3)|lote 3]], [[04-IA/board-coordinacion-astra#Kernel, controladores y terceros (lote 4)|lote 4]], [[04-IA/board-coordinacion-astra#Vídeo y multimedia (lote 1)|lote 1]], [[04-IA/board-coordinacion-astra#Avisos públicos aplicables (lote 5)|lote 5]].
- Fichas previas: [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|síntesis]], [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]], [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]], [[02-Asignaturas/tmic/recursos/2026-12-06-libdvr-auditoria-logica|libdvr]], [[02-Asignaturas/tmic/recursos/2026-12-06-config-runtime-mtd5-auditoria|mtd5]], [[02-Asignaturas/tmic/recursos/2026-12-06-mmz-kernel-auditoria-logica|mmz]], [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|arranque]].
- Corpus CVE: `LaboratorioCamara/2026-11-08-cve/` (`cve-records`, `tabla-anexo.md`).
- Capturas: `VMCompartida/Flujo_cargar_pagina_login_incorrecto_y_correcto.pcapng` y `Interaccion_camara_interfaz.pcapng`.

## 10. Estado del cierre

- **Lotes 1–5:** entregados y publicados en el board.
- **Segunda lectura:** R1, R2 y R3 cerradas. R3 refutó CVE-2024-3765 (el handler real exige contraseña y no lee `SessionID`), confirmó CVE-2025-65856 con reserva y rebajó CVE-2019-11878 a plausible condicionado.
- **Cierre:** nota registrada en [[04-IA/registro|el registro]] y en [[04-IA/board-coordinacion-astra|el board]]. Limitaciones explícitas en la sección 8; los candidatos abiertos quedan en la sección 7 con el dato que falta para cerrarlos.
- **No hay cuota de vulnerabilidades:** los descartes y los defectos de fiabilidad se documentan con el mismo rigor que los CVE aplicables.
