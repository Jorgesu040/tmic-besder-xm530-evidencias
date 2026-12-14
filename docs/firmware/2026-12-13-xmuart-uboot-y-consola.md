---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Cómo se identificó xmuart y su sintaxis de modificación"
status: documentado
updated: 2026-12-13
sources:
  - "Alumno · identificación inicial del nombre y solicitud de capturas reales · 2026-12-13"
  - "Chat Categorización Camara · análisis y prueba UART del 2026-11-06 · thread 01a1827c-eef8-74e0-9eee-50670af414e7"
  - "[[02-Asignaturas/tmic/recursos/2026-10-28-uart-arranque-camara]]"
  - "[[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/procedencia.json]]"
---
# TMIC · Recurso · Cómo se identificó xmuart y su sintaxis de modificación

## Qué aportó cada paso

- TMIC, 2026-12-13: el alumno identificó primero el nombre `xmuart`; la dificultad para cambiarlo motivó revisar el firmware. Fuente: aclaración del alumno recogida en [[04-IA/registro]]. [verificado]
- TMIC, 2026-12-13: el historial del 6 de noviembre conserva consultas mediante Python para buscar cadenas y referencias, leer instrucciones ARM y seguir el indicador desde U-Boot hasta el kernel. Las capturas actuales de Ghidra documentan esa revisión sobre la misma imagen; no son capturas históricas del 6 de noviembre. Fuente: [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/historico-2026-11-06.txt|salidas originales recuperadas]]. [pendiente]

## 1. Por qué parecía un problema de consola

- TMIC, 2026-12-13: en el arranque habitual se recibían mensajes de U-Boot hasta `Uncompressing Linux... done, booting the kernel.`, pero después la UART quedaba en silencio; la web respondía con HTTP 200 en ese mismo arranque. Esto orientó la revisión hacia la selección de consola. Fuente: [[02-Asignaturas/tmic/recursos/2026-10-28-uart-arranque-camara#Diagnóstico del encendido de fábrica|diagnóstico original]]. [pendiente]

## 2. Qué hacía xmuart en U-Boot

- TMIC, 2026-12-13: la cadena `xmuart` aparece en `boot.bin` en el offset `0x1f218`. Una referencia desde la rutina que prepara los parámetros de arranque lleva a las instrucciones de `0x0ee0–0x0f10`. Encontrar la cadena orienta la búsqueda; seguir esa referencia permite conocer su uso. Fuente: salidas originales y contraste con radare2. [pendiente]
- TMIC, 2026-12-13: la rutina recupera el valor de la variable. Si no existe, las instrucciones de `0x0ef4` y `0x0ef8` escriben `1` en el byte `tag+9`; si existe, convierten su texto a número y guardan el resultado en ese mismo byte. U-Boot incluye el dato en el ATAG del fabricante `0x54410010`. Fuente: `boot.bin`, offsets `0x0ee0–0x0fa8`. [pendiente]

## 3. Por qué no funcionaba setenv xmuart 0

- TMIC, 2026-12-13: las referencias a la misma cadena llevan también a la implementación que procesa los cambios de entorno. Para `xmuart` y `xmauto` hay una comprobación adicional que no se aplica del mismo modo a las variables ordinarias. Fuente: `boot.bin`, bloque `0x0a934–0x0a994`. [pendiente]
- TMIC, 2026-12-13: en ese bloque se compara el nombre de variable con `xmuart`; al coincidir, se salta a una comprobación del argumento siguiente contra la cadena constante `nfsc`, situada en `0x2227c`. Si no coincide, se sale sin aplicar el cambio. Si coincide, se toma el argumento posterior como valor. Fuente: instrucciones ARM y [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/03-setenv-radare2.txt|contraste con radare2]]. [pendiente]

La posición de cada argumento explica la sintaxis observada:

| Posición | Contenido | Uso en esta implementación |
| --- | --- | --- |
| `argv[0]` | `setenv` | Comando invocado. |
| `argv[1]` | `xmuart` | Variable que se quiere cambiar. |
| `argv[2]` | `nfsc` | Cadena exigida por la comprobación especial. |
| `argv[3]` | `0` | Valor que se asignará. |

- TMIC, 2026-12-13: con `setenv xmuart 0`, `argv[2]` contiene `0`, que no coincide con la cadena exigida. La forma que quedó validada en esta unidad fue la siguiente; no se presenta como sintaxis general de U-Boot. Fuente: prueba UART original. [pendiente]

```text
setenv xmuart nfsc 0
printenv xmuart
```

## 4. Qué hacía el kernel con ese indicador

- TMIC, 2026-12-13: el parser del ATAG del fabricante copia el byte recibido en `tag+9` a una estructura del kernel. La rutina que procesa `console=` consulta ese indicador y lo compara con `1`; cuando coincide, selecciona `null` en lugar de la consola solicitada. Fuente: kernel ARM descomprimido, offsets `0x3dcfc4–0x3dd020` y `0x3e0408–0x3e0460`. [pendiente]
- TMIC, 2026-12-13: esto enlaza las dos partes del diagnóstico: el valor predeterminado de U-Boot activaba la rama que silenciaba la consola de Linux, aunque `bootargs` incluyera `console=ttyAMA0,115200`. Fuente: seguimiento del indicador entre los dos binarios y prueba original. [pendiente]

## 5. Cómo se comprobó en la cámara

- TMIC, 2026-12-13: el 6 de noviembre se mantuvieron `bootargs` y `bootcmd` y se cambió únicamente `xmuart` a `0` en RAM. La salida conservada muestra `xmuart=0`, `console [ttyAMA0] enabled`, actividad de Sofia y `(none) login:`; Enter produjo de nuevo el prompt. Fuente: último bloque del [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/historico-2026-11-06.txt|extracto histórico]]. [pendiente]
- TMIC, 2026-12-13: esa prueba recuperó la consola de autenticación; no eliminó el login ni concedió por sí sola una shell root. El cambio no se guardó con `saveenv` y se perdió al reiniciar. Las vías de acceso posteriores se documentan aparte en [[02-Asignaturas/tmic/recursos/2026-11-06-registro-vias-acceso-root-xm530]]. [pendiente]

## Direcciones para repetir la revisión en Ghidra

| Programa | Offset de archivo | Dirección virtual | Punto que revisar |
| --- | --- | --- | --- |
| `boot.bin` | `0x1f218` | `0x0801f218` | Cadena `xmuart`. |
| `boot.bin` | `0x0ee0` | `0x08000ee0` | Lectura del entorno y valor predeterminado. |
| `boot.bin` | `0x0a934` | `0x0800a934` | Comprobación especial de argumentos. |
| `boot.bin` | `0x2227c` | `0x0802227c` | Cadena de comparación. |
| Kernel descomprimido | `0x3dcfc4` | `0xc03e4fc4` | Parser del ATAG. |
| Kernel descomprimido | `0x3e0408` | `0xc03e8408` | Selección de la consola. |

- TMIC, 2026-12-13: las bases utilizadas son `0x08000000` para U-Boot y `0xc0008000` para el kernel descomprimido, en ARM little-endian de 32 bits. Los offsets del kernel no corresponden a su imagen comprimida. Fuente: referencias internas del análisis original y registros de importación de Ghidra. [pendiente]
- TMIC, 2026-12-13: se preparó y abrió en la aplicación un proyecto separado `Xmuart-v3.gpr`, indicado en [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/comandos-ghidra.json|los comandos de preparación]]. Se identificaron funciones concretas y se añadieron nombres, comentarios y prototipos para facilitar la lectura. Esas anotaciones son interpretación del análisis; no son nombres recuperados del código fuente. Fuente: [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/scripts/PrepareXmuart.java|script de anotación]] y capturas directas de CodeBrowser. [pendiente]
- TMIC, 2026-12-13: la firma anotada de `setenv_checked` usa dos parámetros, `argc` y `argv`. Se contrastó con el prólogo ARM, que conserva `r0` en `r8` y `r1` en `r4`; no se utilizó la firma de cuatro parámetros que tienen otras funciones de comandos de U-Boot. Fuente: instrucciones `0x0800a8c8` y `0x0800a8d4`. [pendiente]
- TMIC, 2026-12-13: cuatro entradas concretas de los literal pools se tiparon como punteros de solo lectura para facilitar su interpretación. Las capturas conservan los avisos que Ghidra presenta sobre tipos y convenios de llamada; las conclusiones se contrastan con las instrucciones ARM y la prueba UART original. Fuente: script de anotación y capturas. [pendiente]

Para abrir el mismo proyecto en Windows, usar **File → Open Project** en Ghidra y seleccionar:

```text
<directorio-proyecto-ghidra>/Xmuart-v3.gpr
```
*(Reconstruible mediante `scripts/ghidra-xmuart/build_ghidra.py` y `PrepareXmuart.java`.)*

En CodeBrowser, `G` permite ir a las direcciones de la tabla anterior.

## Archivos de apoyo

- [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/procedencia.json|Procedencia, hashes y rangos]].
- [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/historico-2026-11-06.txt|Salidas originales del 6 de noviembre]].
- [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/comandos-radare2.json|Comandos y versión de radare2 utilizados en el contraste actual]].
- [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/comandos-ghidra.json|Preparación del proyecto de Ghidra]].

## Capturas

- TMIC, 2026-12-13: las cuatro imágenes siguientes se obtuvieron directamente de las ventanas de Ghidra controladas en el PC, con el puntero fuera del código. No se editaron ni se compusieron a partir de texto o de las salidas exportadas de radare2. La memoria Word se conserva sin cambios. Fuente: [[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/capturas-ghidra.json|manifiesto de capturas con ventana, fecha y SHA-256]]. [pendiente]

### Comprobación del argumento adicional

![[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/ghidra-01-setenv-comprobacion.jpg]]

- TMIC, 2026-12-13: a la derecha, el pseudocódigo compara el nombre con `str_xmauto` y `str_xmuart`; después compara `argv[2]` con `str_nfsc` y toma `argv[3]` como valor. A la izquierda aparecen las llamadas de comparación y sus saltos. Los prefijos `str_` son etiquetas añadidas durante el análisis sobre las cadenas del binario. [pendiente]

### Valor predeterminado preparado por U-Boot

![[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/ghidra-02-xmuart-valor-defecto.jpg]]

- TMIC, 2026-12-13: el bloque de la derecha muestra `read_environment(str_xmuart)` y la escritura de `1` en el desplazamiento `+9` cuando no existe la variable. La rama alternativa convierte el valor recibido y lo escribe en ese mismo byte. [pendiente]

### Selección de la consola null en el kernel

![[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/ghidra-03-kernel-console-null.jpg]]

- TMIC, 2026-12-13: se ve la condición `uart_silent_flag == '\x01'`. En esa rama se copian los cuatro bytes de `str_null_console` al nombre de consola. La notación `_0_4_` de Ghidra representa esos cuatro bytes, `null`. El nombre del indicador y el de la función llamada se añadieron como anotaciones. [pendiente]

### Recepción del indicador desde el ATAG

![[02-Asignaturas/tmic/recursos/evidencias-uart/xmuart-2026-12-13/ghidra-04-kernel-atag.jpg]]

- TMIC, 2026-12-13: el pseudocódigo muestra la asignación del byte situado en `param_1 + 9` a `uart_silent_flag`; el ensamblador contiene la lectura con desplazamiento `#0x9` y su almacenamiento. Esto conecta el dato preparado por U-Boot con la comprobación de la captura anterior. [pendiente]
