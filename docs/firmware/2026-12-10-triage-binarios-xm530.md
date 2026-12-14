---
type: recurso
sigla: TMIC
title: "TMIC · Triage de binarios del firmware XM530"
kind: analisis
status: cerrado
updated: 2026-12-10
sources:
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.csv"
  - "netstat -ltnp / -lunp en 10.0.0.39 (2026-12-10)"
  - "/proc/466/maps y /proc/449/cmdline en 10.0.0.39 (2026-12-10)"
  - "Sofia.bin (SHA-256 e3422c68…8d74), ARM32 LE, base 0x8000"
---

# Triage de binarios del firmware XM530

## 1. Pregunta

¿Hay algún binario del firmware, además de `Sofia`, que merezca una investigación propia por superficie remota o por ejecución de comandos? Si no lo hay, dejar justificado por qué el esfuerzo se concentró en `Sofia`.

## 2. Cobertura del inventario

El inventario `2026-12-04-inventario-candidatos-firmware.csv` tiene **574 entradas**: 461 archivos y 113 enlaces. De los archivos, **46 son ELF** y **29 son módulos ELF**; el resto son imágenes, textos, datos o scripts. Hay 23 entradas marcadas `P1` (aplicación principal, arranque o SDK), pero solo una es un servicio de red con todos los sockets remotos: `Sofia`.

## 3. Criterios de triage

Se prioriza un binario si cumple alguno de estos criterios:

1. Abre sockets `AF_INET`/`AF_INET6` y acepta conexiones remotas.
2. Parsea entrada no confiable (DVRIP, HTTP, RTSP, ONVIF, actualización, JSON, ficheros).
3. Llama a `system`, `popen`, `execl`, `mount` o escribe ficheros con datos de red.
4. Se ejecuta como root y no tiene separación de privilegios.
5. Está cargado en el mismo proceso que atiende la red (aunque sea una biblioteca).

Quedan fuera, por el alcance acordado, el firmware/flash y los ataques que exijan acceso físico o UART.

## 4. Resultado

| Binario | Tamaño | Rol | Superficie / evidencia | Veredicto |
|---|---:|---|---|---|
| `/usr/bin/Sofia` | 5.109.712 B | Aplicación principal | **Todos** los sockets remotos: TCP 80, 554, 8899, 34567, 23000; UDP 34569, 3702 y un puerto efímero (56218 en la comprobación). Contiene DVRIP, CGI web, RTSP, ONVIF, `CUserManager` y manejadores administrativos internos (`[detalle retenido hasta divulgación responsable]`). | **Objetivo principal** |
| `/usr/lib/libdvr.so` | 215.315 B | Biblioteca de Sofia | Cargada en el mismo proceso (`/proc/466/maps`: `b6ec7000-b6ef0000 r-xp`); no tiene sockets propios. | Analizar como parte de Sofia |
| `/usr/bin/dvrHelper` | 18.716 B | Lanzador/watchdog | PID 449; argumentos `dvrHelper /lib/modules /usr/bin/app.sh 127.0.0.1 9578 1`. Strings `Listening at port %d for debug`, `LibXmDvr_Debug_setDefaultPasswd`, `telnetctrl`. No aparece en `netstat`; el debug es local (loopback). | Futuro, solo acceso local |
| `/bin/upgrader` | 108.476 B | Actualización de firmware | Strings `SocketAccept`, `create listen socket`, `upgrader sofia 0xe32dc user.img romfs.img uboot.img`, `decrypt firmware`, `FlashWrite`. No está corriendo; se invoca para actualizar. | Futuro; fuera de alcance por flash |
| `/usr/bin/isp` | 619.731 B | Pipeline de imagen | Sin sockets en `netstat`; procesa hardware/vídeo. | Local; no prioritario |
| `/usr/sbin/wlandaemon` | 125.612 B | Configuración Wi-Fi | Sin sockets remotos en `netstat`; escribe configuración de red. | Futuro si se ataca la config Wi-Fi |
| `/usr/sbin/wifiscan` | 380.080 B | Escaneo Wi-Fi | Sin sockets remotos; entrada de radio. | Local; no prioritario |
| `/usr/bin/debug` | 131.216 B | CLI de depuración | Sin sockets; requiere consola/UART. | Futuro con acceso local |
| `/usr/web/index.htm`, `m.jsp` | 149.376 / 31.631 B | UI web | Estáticos; el login y la ventana `Account` los pinta el OCX por DVRIP. No hay motor JSP. | Revisión de frontend, no memoria |
| `/usr/lib/libXMcrypto.so` | 66.946 B | Criptografía | Cargada en Sofia (`b6f04000-b6f12000 r-xp`); soporta auth, no atiende red. | Apoyo al análisis de auth |
| `/usr/lib/modules/xm713g.ko` y demás `.ko` | hasta 835.144 B | Drivers | Sin sockets; superficie local/kernel. | Futuro: LPE local |
| `busybox`, `hostapd`, `wpa_supplicant` | 379–625 KB | Componentes estándar | Versiones conocidas; no son la aplicación. | Revisión de CVEs, no objetivo |

## 5. Por qué Sofia

1. **Es el único proceso con sockets remotos.** `netstat -ltnp` muestra 80, 554, 8899, 34567 y 23000 en `466/Sofia`; `netstat -lunp` muestra 34569, 3702 y un puerto efímero (56218) en el mismo PID. No hay otro listener.
2. **Concentra toda la lógica de ataque.** DVRIP (login y operaciones administrativas), CGI web, RTSP, ONVIF y el modelo de usuarios están en el mismo binario; un fallo allí es un fallo de todos los servicios.
3. **Es el que ejecuta comandos.** Los manejadores de `Sofia` que invocan `system()` o escriben ficheros (`[detalle retenido hasta divulgación responsable]`) residen en este mismo binario ejecutado como `root`; no hay un servicio separado con menos privilegios.
4. **`libdvr.so` no es un objetivo independiente.** Se carga en Sofia; sus funciones se alcanzan a través del mismo proceso y se analizan con el mismo binario base.
5. **`dvrHelper` y `upgrader` son locales o dormidos.** `dvrHelper` usa un debug en loopback y `upgrader` solo se activa durante una actualización; ninguno atiende los puertos remotos actuales. El primero es una línea futura si se obtiene acceso local; el segundo exige tocar firmware/flash, fuera del alcance.

**Conclusión:** no hay un candidato remoto mejor que `Sofia`. La elección no es solo por tamaño (5,1 MB frente a 18–835 KB de los demás), sino porque es el único binario que posee la superficie de red y la capacidad de ejecución. Los siguientes objetivos con sentido son `dvrHelper` (debug local), `upgrader` (parser de actualización), `wlandaemon`/`wifiscan` (configuración Wi-Fi) y los módulos del kernel (LPE local).

## 6. Evidencia reproducible

```sh
# Desde la cámara, como root (solo lectura)
ps | grep -E 'dvrHelper|Sofia|upgrader'
netstat -ltnp
netstat -lunp
grep -E 'libdvr|libXMcrypto' /proc/466/maps
cat /proc/449/cmdline
```

Resultado observado (2026-12-10): Sofia PID 466; dvrHelper PID 449; `upgrader` no está en `ps`; los cinco TCP y los tres UDP están en Sofia.

## 7. Líneas futuras

1. **`dvrHelper`:** entender el protocolo de debug en `127.0.0.1:9578` y `LibXmDvr_Debug_setDefaultPasswd`; solo útil con acceso local/UART.
2. **`upgrader`:** auditar el parser de imágenes (`XM header`, CRC, `decrypt firmware`) sin flashear; puede dar lectura/escritura de particiones o DoS.
3. **`wlandaemon`/`wifiscan`:** inyección en perfiles Wi-Fi y scripts de configuración; superficie local.
4. **Módulos del kernel:** `xm713g.ko` y drivers `xm530_*`; búsqueda de LPE local.
5. **`23000`:** aunque está en Sofia, no se identificó su submódulo; merece una nota aparte.
6. **CGI web y `usermanager.cgi`:** completar el sobre `Sign`/`VERK`/`DTAK`; es la superficie autenticada de la UI.
