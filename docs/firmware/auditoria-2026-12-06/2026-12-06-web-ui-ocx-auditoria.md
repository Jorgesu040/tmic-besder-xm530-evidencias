---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de la UI web y el plugin OCX (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/web"
temas: [firmware, web, activex, mitm, autenticacion]
status: pendiente
updated: 2026-12-06
sources:
  - "Partición web servida (/mnt/web = user/web): index.htm (149376 B), config.js (792 B), English.js, err.htm, imágenes; sin scripts de servidor"
  - "Lectura directa de los ficheros estáticos; el servidor HTTP/ONVIF lo implementa Sofia (ver ficha de Sofia)"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de la UI web y el plugin OCX (BESDER)

**Conclusión principal: la consola web (NetSurveillance WEB) es una SPA estática servida por Sofia que delega TODA la funcionalidad (login, vídeo en directo, configuración) en un control nativo ActiveX/OCX. El `config.js` indica al navegador que descargue y ejecute ese plugin (`NewActive.exe` / `web.cab`) desde una URL HTTP en claro de un dominio de terceros (`http://xmsecu.com:8080/ocx/NewActive.exe`), lo que es una entrega de ejecutable nativo susceptible de MITM / cadena de suministro. No hay scripts de servidor en la partición web (confirma que el HTTP/CGI lo sirve Sofia) ni secretos embebidos en los activos estáticos.**

## Contenido de la partición web

- TMIC, 2026-12-06: `/mnt/web` (user/web) contiene solo activos estáticos: `index.htm` (149 KB, SPA), `config.js`, `English.js` (i18n), `err.htm`, imágenes `.jpg/.gif/.png`. **No hay** ficheros `.cgi`/`.sh`/`.php`/`.lua`/`.nut`, es decir no hay lógica de servidor en esta partición; el servidor HTTP/ONVIF y los endpoints los implementa `Sofia` ([[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]]). Fuente: `find user/web`. [verificado]
- TMIC, 2026-12-06: no se hallaron secretos embebidos (claves, tokens, contraseñas) en los activos; las apariciones de "password" son cadenas de i18n (`English.js`) y estilos de campos del formulario (`index.htm`). Fuente: `grep` de secretos en `user/web`. [verificado]

## Dependencia de ActiveX/OCX y entrega insegura

- TMIC, 2026-12-06: `config.js` define `LoardAddress="http://xmsecu.com:8080/ocx/NewActive.exe"`, `DownLoadAddr` igual y `cabAddress="web.cab#version=1,0,0,1"`, con el comentario "if Null download cab else download exe". Es decir, para operar, el navegador descarga y ejecuta un **plugin nativo** desde un **dominio de terceros por HTTP en claro**. Un atacante con capacidad de MITM (red local, DNS, o control del dominio) puede servir un ejecutable malicioso que el usuario administrador es inducido a ejecutar: compromiso del equipo del operador, no de la cámara. Fuente: `config.js`. [verificado]
- TMIC, 2026-12-06: toda la consola se apoya en el control OCX: el login es `ocx.Login(ipaddress, hostport, username, password)` (index.htm ~l.837), y el vídeo/config usan `ocx.StartRealPlay`, `ocx.SetColor`, `ocx.SetSpecialParamEx`, `ocx.RetrievePassWord`, etc. El JS pasa la contraseña **en claro al OCX**, que realiza por dentro el intercambio DVRIP/NetIP (con el hash propietario débil de XiongMai, ver [[02-Asignaturas/tmic/recursos/2026-12-06-config-runtime-mtd5-auditoria|mtd5]] y el `CUserManager::IsPasswdValid` del cotejo con Codex). No hay vía de navegador puro: es una interfaz dependiente de IE/ActiveX. Fuente: `index.htm` (función `ld()` y llamadas `ocx.*`). [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: la entrega del plugin por HTTP desde `xmsecu.com` es el punto débil de la superficie web: no hay integridad ni autenticidad del binario descargado (ni TLS ni firma verificada en el flujo JS), lo que lo hace MITM-able. Es una debilidad del lado cliente/operador, complementaria a la ausencia de autenticidad del firmware en el lado dispositivo. Fuente: `config.js`. [verificado]
- TMIC, 2026-12-06: la consola no implementa el hash de contraseña en el cliente JS (lo hace el OCX), por lo que no se puede caracterizar aquí el algoritmo de login web; se corresponde con el login DVRIP que valida `Users[].Password` (hash XM de 8 chars). Que la propia UI se sirva por HTTP o HTTPS en esta unidad es una propiedad del servidor (Sofia) y de la config, a confirmar en vivo. Fuente: `index.htm`, correlación. [pendiente]

## Limitaciones

- TMIC, 2026-12-06: análisis estático del contenido servido; el binario OCX (`NewActive.exe`) no está en el firmware (se descarga aparte) y no se analizó. La disponibilidad real del dominio `xmsecu.com`, el uso de HTTP vs HTTPS del servidor y el comportamiento del OCX quedan fuera de los ficheros extraídos. Fuente: `user/web`. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]] · [[02-Asignaturas/tmic/recursos/2026-12-06-config-runtime-mtd5-auditoria|mtd5]] · [[02-Asignaturas/tmic/recursos/2026-12-06-config-fabrica-postura-seguridad|config de fábrica]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|Síntesis]].
