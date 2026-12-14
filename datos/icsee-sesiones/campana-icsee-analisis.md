# Análisis de la campaña A/B final · ICSee 7.9.8_G + XM530

**Fecha:** 2026-12-12  
**Ámbito:** pcaps `final_exit/A`, `final_exit/B` y `exito/live` (A' histórico), `wg.log`, `wg.keys`, `wg.mitm`, logs del intento B previo y análisis estático de ICSee.  
**Naturaleza:** análisis de solo lectura. No se modificó la cámara, el emulador, las capturas ni los README. No se enviaron credenciales ni se contactó con servicios del fabricante.

---

## Resumen ejecutivo

- **A final y B final son cloud-first/RPS**: en ambas la app hizo **0 paquetes a `192.168.137.100`** aunque la LAN era alcanzable. El vídeo viajó por **TCP 6611** entre la app y la cámara a través de los mismos relays (`access-rps.secu100.net[<rango-relay-redactado>]`), no por la LAN.
- **A' demuestra que ICSee también sabe usar LAN**: con WireGuard off y la app en otro estado, el vídeo fue **UDP directo `10.0.2.15 ↔ 192.168.137.100:52694`** (10.722 frames en la app, 13.881 en la cámara). La diferencia A/A' es de **estado de app/dispositivo**, no de conectividad.
- **6501/6510 son control TLS; 6611 es RPS y no es TLS**: 6501/6510 transportan `DssProtocol`/`AgentProtocol`; 6611 transporta framing RPS (`ff0100…`) con JSON legible (`OPMonitor`, `Claim`, `StreamType`, `TransMode`) y blobs base64. La etiqueta “6611 cifrado” no se sostiene para estas capturas.
- **El fallo de mitmproxy está explicado**: el proxy HTTP transparente cortaba los `POST` **iniciados por el servidor** (`MSG_DEV_START_CON`, `MSG_START_STREAM`) como `Unexpected data from server`; la cámara no arrancaba el stream y la app caía a HLS `8180/8088`, con **78 respuestas 404** en el intento previo. Al dejar 6501/6510/6611 directos, la cámara conectó a RPS 6611 y el feed funcionó.
- **B final tiene keylog de la app, no de la cámara**: `wg.keys` permite reconstruir al menos **170 peticiones / 153 respuestas HTTP** en `movil_tun`; `wg.log` registra **192/177**, todas 200, sin 404 ni HLS. El TLS de la cámara (6501/6510/6615) sigue cifrado.
- **La campaña confirma la arquitectura estática de ICSee** (`FunSDK`, `secu100.net`, `jftechws`, `caps`, `ams`, `pub-cfg`, `pub-status`, `access-pms`, `new-shadow`, `jfdrive`, `upgrade`) y añade la pieza RPS 6611. No prueba vulnerabilidades, QR, login ni que XMEye se comporte igual.

---

## 1. Corpus y montaje

### 1.1 A final y B final

| Escenario | Fichero | Paquetes | Tamaño | Duración | Ruta de media | Keylog |
|---|---|---:|---:|---:|---|---|
| A final app | `A/movil_any.pcap` | 39.308 | 13.214.419 B | 706,4 s | Cloud/RPS 6611; 0 a `.100` | No |
| A final cámara | `A/camara.pcap` | 16.106 | 4.401.947 B | 683,2 s | RPS 6611 a `access-rps.secu100.net[<rango-relay-redactado>]` | No |
| B final app (outer) | `B/movil_any.pcap` | 49.498 | 27.266.296 B | 1.117,1 s | WireGuard a `192.168.1.64:51820` | `wg.keys` |
| B final app (túnel) | `B/movil_tun.pcap` | 19.729 | 8.987.629 B | 1.113,7 s | Cloud/RPS 6611; 0 a `.100` | `wg.keys` |
| B final cámara | `B/camara.pcap` | 23.049 | 8.091.894 B | 1.106,3 s | RPS 6611 a `access-rps.secu100.net[<rango-relay-redactado>]` | No |

A final: 24 capturas de UI; feed real en `MonitorActivity` (`final_A_15_live.png`). B final: 90 capturas; feed real (`final_45_live.png`, `final_04_live.png`); barra superior simplificada, con Cloud/Service accesibles por el menú “…” o la pestaña Service de Me.

### 1.2 A' histórico (LAN directa)

| Elemento | Fichero | Paquetes | Tamaño | Duración | Ruta de media |
|---|---|---:|---:|---:|---|
| A' app | `exito/live/movil_live.pcap` | 11.141 | 1.640.336 B | 45,0 s | UDP directo a `.100:52694` |
| A' cámara | `exito/live/camara_live.pcap` | 13.958 | 1.761.405 B | 54,2 s | UDP directo a `192.168.1.41:54683` |

A' tenía WireGuard off, cámara Online y live view abierto; el feed se cargó tras reintentar. Es la prueba de que ICSee **puede** usar LAN directa; no es el comportamiento de A final.

### 1.3 La contradicción A' vs A final

Misma red, mismo `.100` alcanzable (`NC_OK`), resultados distintos:

- **A'**: la app abrió el live view con la entrada local/IP y el vídeo fue UDP directo a `.100:52694`; la nube solo llevó estado/agente (`6510`).
- **A final**: tras login/reconfiguración, la app trató la cámara como dispositivo cloud/P2P y usó RPS 6611; no envió ni un paquete a `.100`.
- **Interpretación**: la disponibilidad de LAN no determina el camino. Decide el **estado de la app/dispositivo** (tipo de entrada, caché de conexión, binding cloud). El disparador exacto no se ha aislado; **[probable]** que sea la entrada cloud/P2P la que activa RPS. La contradicción se conserva, no se oculta.

---

## 2. Rutas de media y pares IP:puerto

### 2.1 Volúmenes por flujo

| Flujo | A final | B final | A' |
|---|---:|---:|---:|
| TCP 6611 app | 15.330 fr / 4,17 MB | 13.312 fr / 7,25 MB | 0 |
| TCP 6611 cámara | 15.925 fr / 4,12 MB | 22.704 fr / 7,67 MB | 0 |
| UDP 52694 app | 0 | 0 | 10.722 fr / 1,26 MB |
| UDP 52694 cámara | 0 | 0 | 13.881 fr / 1,53 MB |
| TCP 6501 cámara | 20 fr / 5,2 KB | 36 fr / 9,3 KB | 0 |
| TCP 6510 cámara | 40 fr / 10,7 KB | 60 fr / 15,9 KB | 7 fr / 1,5 KB |
| TCP 6510 app | 143 fr / 30,9 KB | 347 fr / 59,6 KB | 0 |
| UDP 8765 app | 48 fr / 3,2 KB | 52 fr / 3,2 KB | 16 fr / 1,1 KB |
| UDP 8765 cámara | 43 fr / 3,0 KB | 74 fr / 5,1 KB | 2 fr / 137 B |
| UDP 4999 cámara | 0 | 0 | 27 fr / 2,0 KB |
| UDP 30000 cámara | 4 fr / 456 B | 6 fr / 684 B | 0 |
| TCP 8180/8088 | 0 | 0 | 0 |

Lectura: **6611 es el canal de vídeo/control RPS** en A/B; **52694 es el canal LAN** en A'; **6501/6510** son control TLS; **8765/4999/30000** son señalización/telemetría pequeña, no vídeo; **8180/8088** no aparecen en las capturas finales.

### 2.2 Pares principales RPS 6611

| Escenario | Relay `IP:6611` | App (frames / kB) | Cámara (frames / kB) |
|---|---|---|---:|
| A final | `access-rps.secu100.net[<relay-1>]:6611` | 3.753 / 1.063 | 3.966 / 1.058 |
| A final | `access-rps.secu100.net[<relay-2>]:6611` | 3.462 / 903 + 3.052 / 830 | 3.609 / 890 + 3.126 / 816 |
| A final | `access-rps.secu100.net[<relay-3>]:6611` | 2.492 / 659 + 2.178 / 626 | 2.579 / 649 + 2.248 / 617 |
| B final | `access-rps.secu100.net[<relay-1>]:6611` | 6.292 / 3.338 | 10.639 / 3.479 |
| B final | `access-rps.secu100.net[<relay-4>]:6611` | 3.285 / 2.029 | 5.696 / 2.125 |
| B final | `access-rps.secu100.net[<relay-5>]:6611` | 1.803 / 941 + 1.434 / 853 | 3.056 / 1.003 + 2.860 / 979 |

Los bytes de la app y de la cámara en el mismo relay son casi idénticos (dentro del overhead TCP): **ambos extremos abren TCP 6611 al mismo relay y este los empareja**. No es una conexión directa app↔cámara. Hay relays secundarios pequeños (`access-rps.secu100.net[<relay-7>]`, `access-rps.secu100.net[<relay-8>]`, `access-rps.secu100.net[<relay-6>]` en A; `access-rps.secu100.net[<relay-6>]` en B) para control/sesión.

### 2.3 A' LAN directa

| Flujo | App | Cámara |
|---|---:|---:|
| UDP `10.0.2.15:51954 ↔ 192.168.137.100:52694` | 10.722 fr / 1,26 MB | — |
| UDP `192.168.137.100:52694 ↔ 192.168.1.41:54683` | — | 13.881 fr / 1,53 MB |
| UDP control `:32876` | 32 fr / 3,4 KB | 37 fr / 3,6 KB |
| UDP 4999 a `access-rps.secu100.net[<relay-4>]` | 0 | 27 fr / 2,0 KB |
| UDP 8765 | 16 fr / 1,1 KB | 2 fr / 137 B |

La app y la cámara se ven por LAN (la cámara ve `192.168.1.41`, el host/NAT; la app ve `.100`). El control PTZ va por UDP 32876. La nube solo aparece en el agente `6510` y en señalización menor.

### 2.4 Comparación de volúmenes

- A final: 6611 app 4,17 MB / cámara 4,12 MB; 0 LAN.
- B final: 6611 app 7,25 MB / cámara 7,67 MB; 0 LAN; WG outer 18.011 frames / 10 MB.
- A': UDP 52694 app 1,26 MB / cámara 1,53 MB; 0 RPS.
- La diferencia de bytes B vs A se explica por la ventana más larga (1.113 s vs 706 s) y por más sesiones/streams, no por un protocolo distinto.

---

## 3. App y nube: endpoints, DNS y comparación estática

### 3.1 Endpoints observados

| Host / endpoint | Puerto | A | B | Rol inferido | Evidencia | Estado |
|---|---:|---|---|---|---|---|
| `caps-eu.jftechws.com` | 443 | sí | sí | Capacidades/registro del dispositivo | DNS/SNI; `wg.log` `/api/reqCaps`, `/api/queryDevice` | [verificado] |
| `eu-ams.jftechws.com` | 443 | sí | sí | AMS/cuenta EU | DNS/SNI; `wg.log` `/userinfo2`, `/acquery` | [verificado] |
| `api.jftechws.com` / `api-eu.jftechws.com` | 443 | sí | sí | API de privacidad/analítica | `wg.log` `/privacy/query`, `/aisvr/...` | [verificado] |
| `quicktracking-api.jftechws.com` | 443 | sí | sí | Telemetría/eventos | `wg.log` `/unify_logs` (28) | [verificado] |
| `pub-cfg.secu100.net` | 8186 | sí | sí | Configuración remota | SNI; `wg.log` `POST /` | [verificado] |
| `pub-status.secu100.net` | 7601/7605 | sí | sí | Estado/telemetría | SNI; `wg.log` | [verificado] |
| `access-pms.secu100.net` | 6502 | sí | sí | PMS (push/media service) | SNI; `wg.log` `/v2` | [verificado] |
| `new-shadow-server.secu100.net` | 8386 | sí (SNI IP) | sí (SNI nombre) | Shadow/config | SNI B; `wg.log` `/api/v1/config/get` | [verificado] |
| `access-alc.secu100.net[<ip-6503-1>]`, `access-alc.secu100.net[<ip-6503-2>]`, `access-alc.secu100.net[<ip-6503-3>]` | 6503 | sí | sí | ALC/CFS; suscripción | `wg.log` `GET /subscribe?token=<redactado>` | [probable] |
| `access-dss.secu100.net[<ip-agent-redactada>]` | 6510 | sí | sí | Agent/DSS; control | TLS sin SNI; `wg.log` `POST /`; log previo `AgentProtocol` | [verificado] |
| `access-dss.secu100.net[<ip-dss-redactada>]` | 6501 | cámara | cámara | DSS; control de stream | log previo `DssProtocol`; TLS | [verificado] |
| `access-css.secu100.net[<ip-redactada>]` | 6615 | cámara | cámara | Config/capacidades; TLS 1.2 | ClientHello; cipher `0x003c` | [probable] |
| `access-rps.secu100.net[<rango-relay-redactado>]` | 6611 | app+cámara | app+cámara | RPS/relay de media | JSON `OPMonitor`; pares de bytes | [verificado] |
| `<ip-cloud-redactada>`, `<ip-cloud-redactada>`, etc. | 8765 UDP | app+cámara | app+cámara | P2P/discovery/keepalive | paquetes pequeños 12-232 B | [probable] |
| `access-rps.secu100.net[<relay-4>]` | 4999 UDP | — | — | P2P/probe (solo A') | 27 frames/2 KB | [probable] |
| `<ip-cloud-redactada>` | 30000 UDP | cámara | cámara | Telemetría/keepalive | 4-6 frames | [pendiente] |
| `secu100.net[<ip-hls-redactada>]` | 8180 | — | — | HLS (solo intento B previo) | 404 en `wg-mitm.log` | [verificado previo] |
| `access-rps.secu100.net[<relay-2>]` | 8088 | — | — | Stream/HLS (solo intento B previo) | 404 en `wg-mitm.log` | [verificado previo] |
| `jfdrive.bcloud365.net` | 443 | sí | sí | Cloud drive/álbum | DNS/SNI; `wg.log` `/user/userinfo` | [verificado] |
| `promotion-en.xmeye.net` | 443 | sí | sí | Publicidad | DNS/SNI; `wg.log` | [verificado] |
| `app-support.jftech.com` | 443 | sí | sí | Soporte/feedback | DNS/SNI; `wg.log` | [verificado] |
| `boss.jftechsoft.com`, `boss-api-as.jftechsoft.com` | 443 | sí | sí | Backend/OTA de app | DNS/SNI; `wg.log` `/sr-ota/check-update` | [verificado] |
| `statics.jftechws.com` | 443 | sí | sí | Assets estáticos | DNS/SNI | [verificado] |
| `upgrade.secu100.net` | 443 | sí | sí | Comprobación de upgrade | DNS/SNI; `wg.log` | [verificado] |
| `cos-eu-nor-01-1322449504.cos.eu-frankfurt.myqcloud.com` | 443 | sí | — | CDN/cloud storage (Tencent COS) | DNS/SNI; 229 KB en A | [verificado] |
| `api-integral-mall.jftechws.com` | 443 | sí | sí | Mall/integral | DNS/SNI | [verificado] |
| `aiotsecu.com` | DNS | — | sí | P2P/cloud; función no aislada | 13 consultas DNS en B | [probable] |
| `rs.xmeye.net` | 443 | no | no | Login/cuenta | Análisis estático; no hubo login | [no observado] |
| `d.jfapp.net`, `tools.xmeye.net` | 443 | no | no | QR/superpassword | Análisis estático; no ejercitado | [no observado] |

Volumen de `wg.log` (B final): 192 peticiones / 177 respuestas, todas 200. Top hosts: `caps-eu.jftechws.com` 42, `quicktracking-api.jftechws.com` 28, `eu-ams.jftechws.com` 20, `promotion-en.xmeye.net` 16, `new-shadow-server.secu100.net[<ip-redactada>]:8386` 14, `access-dss.secu100.net[<ip-agent-redactada>]:6510` 11, `app-support.jftech.com` 8, `access-alc.secu100.net[<ip-6503-1>]:6503` 7, `pub-cfg.secu100.net:8186` 6. Top rutas: `/unify_logs` 28, `/` 21, `/subscribe` 13, anuncios 9+4+3, mensajes de soporte 8, `/v2` 8, configuración 6, `jfdrive` 4, privacidad 3. No hay `rs.xmeye.net`, `d.jfapp.net`, `tools.xmeye.net`, `jvss`, `viot`, `8180`, `8088`, `m3u8` ni respuestas 404.

### 3.2 DNS

- **A app**: DNS del emulador `10.0.2.3`; consultas a `caps-eu`, `ams`, `eu-ams`, `api`, `api-eu`, `quicktracking`, `pub-cfg`, `pub-status`, `access-pms`, `secu100.net`, `new-shadow` (por IP/SNI), `jfdrive`, `upgrade`, `promotion-en`, `app-support`, `boss*`, `statics`, `cos...myqcloud`, `www.baidu.com`, Google/Facebook.
- **B app**: DNS del túnel `10.0.0.53`; mismos hosts EU, más `aiotsecu.com` (13), `new-shadow-server.secu100.net` explícito, `download.wireguard.com` (setup), Google/Play.
- **Cámara**: los pcaps de cámara **no contienen DNS**; usa IPs cacheadas/hardcodeadas o su DNS no se capturó. En el informe previo usaba `<dns-publico-cn>`.
- **No se observó `rs.xmeye.net`**: no hubo login durante la captura; la sesión ya estaba iniciada. Tampoco se observaron `d.jfapp.net` ni `tools.xmeye.net`.

### 3.3 Comparación con el análisis estático de ICSee

| Host estático (Brain) | Observado en A/B | Estado |
|---|---|---|
| `rs.xmeye.net` (cuenta/login) | No; sesión ya iniciada | [no ejercitado] |
| `caps.jftechws.com` | `caps-eu.jftechws.com` | [verificado; alias EU] |
| `api.jftechws.com` | `api.jftechws.com` / `api-eu.jftechws.com` | [verificado] |
| `ams.jftechws.com` | `ams.jftechws.com` / `eu-ams.jftechws.com` | [verificado] |
| `pub-cfg.secu100.net:8186` | Sí | [verificado] |
| `pub-status.secu100.net:7601/7605` | Sí | [verificado] |
| `access-pms.secu100.net:6502` | Sí | [verificado] |
| `new-shadow-server.secu100.net:8386` | Sí (B con SNI) | [verificado] |
| `access-alc/cfs.secu100.net:6503` | IP:6503 con `/subscribe` | [probable; sin SNI] |
| `access-dss`/Agent 6501/6510 | Cámara 6501/6510; app 6510 | [verificado; log previo] |
| RPS/P2P 6611 | Sí, app+cámara | [verificado] |
| HLS 8180/8088 | Solo intento B previo, 404 | [verificado previo] |
| `jfdrive.bcloud365.net` | Sí | [verificado] |
| `upgrade.secu100.net` | Sí | [verificado] |
| `d.jfapp.net` / `tools.xmeye.net` | No | [no ejercitado] |

**Conclusión parcial:** la campaña confirma la familia de hosts del análisis estático y añade los alias regionales EU (`caps-eu`, `eu-ams`, `api-eu`). No confirma el flujo de login/cuenta ni QR/superpassword porque no se ejercitaron.

---

## 4. Cámara: 6501, 6510, 6611, 8765 y 30000

### 4.1 Qué es cada flujo

| Flujo | Función | Evidencia |
|---|---|---|
| TCP 6510 | `AgentProtocol`: registro/keepalive y `MSG_DEV_START_CON` | Log B previo: `AgentProtocol` `POST /`, `MSG_AGENT_REGISTER_REQ/RSP`, `MSG_DEV_START_CON` |
| TCP 6501 | `DssProtocol`: registro/keepalive y `MSG_START_STREAM` | Log B previo: `DssProtocol` `POST /`, `MSG_DEV_REGISTER_REQ/RSP`, `MSG_START_STREAM` |
| TCP 6611 | RPS/relay de media y control de sesión | JSON `OPMonitor`/`Claim`, `StreamType=Main`, `TransMode=TCP`; pares de bytes app/cámara |
| UDP 8765 | Descubrimiento/keepalive P2P/NAT | Paquetes de 12-232 B; no vídeo |
| UDP 4999 | Probe P2P (solo A') | 27 frames/2 KB desde la cámara a `access-rps.secu100.net[<relay-4>]` |
| UDP 30000 | Telemetría/keepalive de cámara | 4-6 frames a `<ip-cloud-redactada>`; función exacta [pendiente] |
| TCP 8180/8088 | HLS/stream server de fallback | Solo intento B previo; 404; no en A/B/A' finales |

### 4.2 6611 no es TLS

En `camara.pcap` y `movil_tun.pcap`, los frames de 6611 empiezan por `ff0100…` y contienen:

```json
{"Channel":0,"CombinMode":"CONNECT_ALL","StreamType":"Main","TransMode":"TCP"}
{"Name":"OPMonitor","Ret":100,"SessionID":"<redactado>"}
{"AliveInterval":30,"ChannelNum":1,"DeviceType":"IPC","Ret":100,"SessionID":"<redactado>"}
```

También hay blobs base64; algunos decodifican a tokens/sesiones (redactados) y otros son binario opaco. **No hay TLS en 6611**: `tshark` no encuentra handshake TLS en ese puerto. Por tanto:

- 6501/6510: TLS (establecido antes de la captura; sin ClientHello/ServerHello en la ventana).
- 6615: TLS 1.2 con cipher `0x003c` (`TLS_RSA_WITH_AES_128_CBC_SHA256`), handshake visible.
- 6611: RPS framing + JSON/base64, **no TLS**.
- 8765/4999/30000: UDP sin TLS; payload pequeño/opaco.

No se ha determinado si los blobs base64 de 6611 están cifrados por la aplicación ni cómo se relaciona con `SetP2PDataEncryptEnable`; **[pendiente]**.

### 4.3 Por qué 6611 empareja app y cámara

La app y la cámara abren TCP 6611 **al mismo relay** (`access-rps.secu100.net[<relay-1>]`, etc.) y el relay reenvía. La prueba es la simetría de bytes:

- A: app recibe 1.063 kB de `<relay-1>`; cámara envía 1.058 kB al mismo `<relay-1>`.
- B: app recibe 3.338 kB de `<relay-1>`; cámara envía 3.479 kB; `<relay-4>`: 2.029 vs 2.125 kB; `<relay-5>`: 1.794 vs 1.982 kB.

No es una conexión directa app↔cámara: son dos conexiones al relay, emparejadas por sesión RPS (`OPMonitor`/`Claim`). Esto explica por qué A/B tienen **0 paquetes a `.100`** y aun así feed.

---

## 5. Fallo de mitmproxy, HLS y 404

### 5.1 Secuencia del fallo (B previo)

En `exito/B_final/previo/camera-mitm.log`:

1. `6510` recibe del servidor un `POST /` con `AgentProtocol`:
   - `MSG_DEV_START_CON`
   - `DestPort=34567`, `AgentServerPort=6611`, `ServiceType=RpsCmd`, `ProtocolMode=tcp`
   - `ClientToken`/`SessionId` = `<redactado>`
2. `6501` recibe del servidor un `POST /` con `DssProtocol`:
   - `MSG_START_STREAM`
   - `StreamID=1`, `StreamServerIP=access-rps.secu100.net[<relay-1>]`, `StreamServerPort=8088`
3. mitmproxy registra `Unexpected data from server` y hace `server disconnect`/`client disconnect`; la cámara no procesa el mensaje.
4. La cámara no arranca RPS 6611; la app se queda en “loading…99%” y pide HLS:
   - `GET https://secu100.net[<ip-hls-redactada>]:8180/hls/<redactado>`
   - `GET http://access-rps.secu100.net[<relay-2>]:8088/download/<redactado>`
5. El intento previo acumula **78 respuestas 404** y 109 líneas con `8180/8088` en `wg-mitm.log`.

### 5.2 Causa

`mitmproxy --mode transparent` está pensado para HTTP/1.1 **iniciado por el cliente**. En una conexión TLS keep-alive, el servidor envía un `POST` hacia la cámara; el proxy lo interpreta como dato inesperado y cierra. No es un problema de certificado ni de la cámara: el TLS se descifraba correctamente; el problema es el **direccionamiento servidor→cliente** sobre la conexión.

### 5.3 Fix y efecto

- Excluir `6501`, `6510` y `6611` del redirect NAT; dejar solo `443,8186,5150` al proxy de cámara.
- Reiniciar el proxy para cortar conexiones establecidas y forzar reconexión directa.
- Resultado:
  - B previo: solo **2 paquetes** en 6611 (sin stream).
  - B fix (`exito/B_final/camara_fix.pcap`): **3.775 frames** en 6611; ya hay canal RPS.
  - B final: **22.704 frames / 7,67 MB** en 6611; feed correcto.
- El 404 de HLS es **síntoma**, no causa: sin `MSG_START_STREAM` la cámara no publica; la app prueba HLS y recibe 404. Al dejar el control directo, el stream arranca por RPS y HLS deja de usarse.

### 5.4 Por qué 6501/6510 directos lo arreglan

Porque preservan los `POST` servidor→cámara que el proxy HTTP no sabe reenviar. 6611 se deja directo porque es RPS binario, no HTTP/TLS; no hay nada que mitmproxy pueda parsear y sí mucho que romper. El coste es que el contenido de 6501/6510 deja de verse en claro; el pcap de `eth3` conserva los paquetes, pero sin keylog de cámara quedan cifrados.

---

## 6. Cobertura TLS y keylogs

| Componente | A final | B final | A' | Qué queda cifrado |
|---|---|---|---|---|
| App TLS 443 | Sin keylog | `wg.keys`; 170 req/153 resp reconstruidas | Sin keylog | A: TLS de app; B: descifrado |
| App 6510 | Sin keylog | `wg.keys`; `POST /` visible | Sin app 6510 | A: TLS; B: descifrado |
| App 6503/6502/8386/8186/7605 | Sin keylog | `wg.keys`; visible | Sin keylog | A: TLS; B: descifrado |
| Cámara 6501/6510 | Sin keylog | Sin keylog | `camera.mitm/keys` existen; no reanalizados | TLS de cámara; solo Application Data |
| Cámara 6615 | Sin keylog | Sin keylog | Sin keylog | TLS 1.2; handshake visible |
| Cámara 6611 | RPS visible | RPS visible | — | No TLS; JSON/base64 |
| UDP 8765/4999/30000 | Visible | Visible | Visible | Sin TLS; payload pequeño/opaco |
| `camera.mitm` | 0 B | 0 B | 104.473 B | Proxy de cámara histórico |
| `wg.mitm` / `wg.keys` | — | 8.781.015 B / 249.453 B (1.387 líneas) | — | App TLS B |

- `wg.log`: **192 peticiones / 177 respuestas**, todas 200; **0 respuestas 404**; 0 URLs `8180/8088`/`m3u8`; 0 `rs.xmeye.net`, 0 `d.jfapp.net`, 0 `tools.xmeye.net`, 0 `jvss`/`viot`.
- `movil_tun` con `wg.keys`: 170 req/153 resp HTTP; 71 frames HTTP/2. La diferencia con `wg.log` (192/177) indica que el addon cubre algo más que el subconjunto HTTP reconstruible; no se han volcado cuerpos sensibles.
- A no tiene keylog; solo se ven SNI/versiones TLS y el RPS 6611 en claro. El único HTTP claro de A es local: `127.0.0.1:20657 → 42940 /createbind`.
- La cámara no tiene keylog en A/B final; 6501/6510 siguen cifrados. El 6615 muestra handshake TLS 1.2 `0x003c`; el resto de 6501/6510 no tiene handshake en la ventana (conexiones previas).

---

## 7. UI y estado: no confundir UI con red

| Escenario | UI | Feed | Camino de red |
|---|---|---|---|
| A final | Completa: Share/Message/Cloud/Settings + Device/Message/Service/Me; 24 capturas | Sí (`final_A_15_live`) | Cloud/RPS 6611 |
| B final | Barra superior simplificada; Cloud/Service por “…” o Me; 90 capturas | Sí (`final_45_live`, `final_04_live`) | Cloud/RPS 6611 tras WG |
| A' | Completa; timeline de PTZ | Sí (`liveview_ok`) | LAN directa UDP 52694 |

- A y A' tienen UI completa, pero distinto camino; B tiene UI simplificada y el mismo camino que A. **La UI no determina la red**.
- B `Cloud Storage` cargó (`final_73_cloud_loaded`); A `CloudWebActivity` quedó en blanco. Es una diferencia de UI/contenido, no de path.
- B “More Algorithms” dejó un WebView que no cerraba; se resolvió con force-stop. No es red.
- B Settings se abrió desde la tarjeta, no desde la lista; Cloud/Service desde el menú/Me. Es navegación, no conectividad.

---

## 8. Comparación con XMEye

- Ambos usan `FunSDK`/`libFunSDK.so` y la misma familia de hosts (`secu100.net`, `jftechws.com`, `xmeye.net`, `bcloud365.net`). La campaña de ICSee confirma `caps-eu`, `eu-ams`, `api-eu`, `pub-cfg`, `pub-status`, `access-pms`, `new-shadow`, `jfdrive`, `upgrade`.
- **No se capturó XMEye** en esta campaña. La comparación con XMEye es estática: mismo SDK/backend, distinto package/firma/UI; no se puede afirmar que XMEye use RPS 6611 igual sin capturarlo.
- La pieza RPS 6611 y el fallback HLS 8180/8088 son coherentes con `libFunSDK` (RPS, DSS, Agent, HLS), pero la atribución exacta de cada relay a un hostname (`access-rps.secu100.net`) queda **[probable]**: no hay SNI en 6611 y no se resolvió el reverse DNS.
- `rs.xmeye.net` no aparece porque no hubo login; el análisis estático lo mantiene como host de cuenta. `d.jfapp.net`/`tools.xmeye.net` no se ejercitaron.

---

## 9. Conclusiones numeradas

1. **A/B final son cloud-first/RPS**: 0 paquetes a `.100`; el vídeo va por TCP 6611 a relays `access-rps.secu100.net[<rango-relay-redactado>]`; app y cámara se emparejan en el mismo relay. La LAN estaba disponible pero no se usó.
2. **A' demuestra LAN directa**: UDP 52694 app↔cámara, control 32876; ICSee puede usar LAN. La diferencia con A final es estado de app/dispositivo, no conectividad.
3. **6501/6510 son control TLS** (`DssProtocol`/`AgentProtocol`); **6611 es RPS** y no es TLS: framing `ff0100` + JSON `OPMonitor`/`Claim` + base64. La etiqueta “6611 cifrado” es incorrecta para estas capturas.
4. **8765/4999/30000 no son vídeo**: son señalización/telemetría pequeña. 4999 solo aparece en A' (P2P); 30000 solo en cámara.
5. **El fallo MITM es de dirección servidor→cliente**: mitmproxy HTTP transparente corta `MSG_DEV_START_CON`/`MSG_START_STREAM`; la cámara no arranca RPS; la app cae a HLS 8180/8088 y recibe 404. El 404 es síntoma.
6. **El fix directo 6501/6510/6611 funciona**: B previo 2 paquetes en 6611; B fix 3.775; B final 22.704 y feed. El coste es perder el contenido TLS de 6501/6510.
7. **B final tiene keylog de app, no de cámara**: `wg.keys` descifra 170/153 HTTP; `wg.log` 192/177, todo 200, sin 404/HLS. 6501/6510/6615 de cámara siguen cifrados.
8. **La campaña confirma la arquitectura estática**: hosts EU, `pub-cfg/status`, `access-pms`, `new-shadow`, `jfdrive`, `upgrade`, RPS 6611. No confirma login (`rs.xmeye.net`), QR (`d.jfapp.net`) ni superpassword (`tools.xmeye.net`).
9. **No es una prueba de vulnerabilidad**: demuestra topología, caminos y un fallo de instrumentación; no prueba account DB, QR reversible, P2P encryption, HLS exitoso ni comportamiento de XMEye.
10. **La UI no es un indicador de red**: A/A' completas con caminos distintos; B simplificada con el mismo RPS que A.

---

## 10. Tests siguientes

1. **Aislar el disparador A vs A'**: misma cámara/cuenta, alternar entrada IP/local y entrada cloud/P2P; capturar y anotar `ConnectionType`/RPS en logcat. Repetir A final y A' con el mismo estado de UI.
2. **Parsear RPS 6611 completo**: mapear `OPMonitor`, `Claim`, `StreamType`, `TransMode`, `SessionID`; determinar qué blobs base64 son cifrado de aplicación y si `SetP2PDataEncryptEnable` aplica a 6611 o solo a UDP P2P.
3. **Descifrar 6501/6510 en B final**: keylog de cámara o instrumentación de `Sofia` (GDB/hook) para ver `MSG_DEV_START_CON`/`MSG_START_STREAM` en la corrida buena y comparar con el log previo.
4. **Reproducir el fallo controladamente**: proxy solo 6501/6510 → confirmar 6611 ausente y 404; luego directo → confirmar 6611 y feed. Medir 404/HLS antes/después.
5. **Probar HLS 8180/8088 en su camino bueno**: cloud playback/recording, `pub-dss-hls`, y comparar con el 404 del intento fallido.
6. **Login/QR con cámara propia**: `rs.xmeye.net`, `d.jfapp.net`, `tools.xmeye.net`; no publicar QR ni seriales; verificar codec reversible solo en local.
7. **Repetir A/B con XMEye**: misma cámara/cuenta; comprobar si usa 6611/RPS o un camino distinto; la estática dice mismo SDK, pero falta captura.
8. **TLS de cámara**: versiones/cifrados de 6501/6510; 6615 TLS 1.2 RSA-CBC; validación de certificado; intentar keylog/instrumentación.
9. **P2P UDP**: alternar `SetP2PDataEncryptEnable(0/1)` y observar 4999/8765/6611; ver si el flag afecta al RPS o solo al P2P.
10. **IPv6**: A' intentó IPv6 a 8186/443 sin datos; repetir con dual-stack para ver si ICSee usa IPv6 en algún camino.

---

## 11. Limitaciones

- Campaña de una sola cámara/cuenta y un solo dispositivo; no se probó login, QR, superpassword ni cloud playback.
- A/B no son simultáneos y las UI difieren; A' es histórico. La comparación A/A' es de estado, no de una variable controlada.
- 6501/6510 de la cámara no tienen handshake en la ventana (conexiones previas); sin keylog no se conoce su versión TLS exacta.
- 6611 se ha leído parcialmente: JSON claro y base64; no se han descifrado todos los blobs ni se ha atribuido el relay a un hostname concreto.
- `wg.log` (192/177) y `movil_tun` (170/153) no coinciden exactamente; parte del HTTP/2 o de los flujos puede no reconstruirse. No se han volcado cuerpos sensibles.
- El 404/HLS se documenta en el intento B previo, no en A/B/A' finales; no se ha probado un HLS exitoso.
- No se ha auditado la cámara ni el emulador; no se ha modificado nada. No se afirma una vulnerabilidad por una cadena, un puerto o un permiso.

---

## 12. Inventario

| Ruta | Bytes | Paquetes | Papel |
|---|---:|---:|---|
| `final_exit/A/movil_any.pcap` | 13.214.419 | 39.308 | App A; cloud/RPS; 0 `.100` |
| `final_exit/A/camara.pcap` | 4.401.947 | 16.106 | Cámara A; RPS 6611 |
| `final_exit/A/network_summary.txt` | 3.968 | — | Resumen A |
| `final_exit/A/README.md` | 3.250 | — | Montaje/resultados A |
| `final_exit/A/camera.mitm`, `camera-mitm.log` | 0 | — | Sin tráfico de cámara 443/8186/5150 |
| `final_exit/A/screens/` | — | — | 24 capturas A |
| `final_exit/B/movil_any.pcap` | 27.266.296 | 49.498 | App B outer; WG |
| `final_exit/B/movil_tun.pcap` | 8.987.629 | 19.729 | App B dentro del túnel |
| `final_exit/B/camara.pcap` | 8.091.894 | 23.049 | Cámara B; RPS 6611 |
| `final_exit/B/wg.mitm` | 8.781.015 | — | Flows mitmproxy B |
| `final_exit/B/wg.keys` | 249.453 | — | Keylog TLS app B (1.387 líneas) |
| `final_exit/B/wg.log` | 295.967 | — | 192 req/177 resp; todo 200 |
| `final_exit/B/wg-mitm.log` | 377.564 | — | Log del proxy WG; errores broadcast |
| `final_exit/B/network_summary.txt` | 2.787 | — | Resumen B |
| `final_exit/B/README.md` | 4.928 | — | Montaje/resultados B |
| `final_exit/B/camera.mitm`, `camera-mitm.log` | 0 | — | Sin tráfico de cámara 443/8186/5150 |
| `final_exit/B/screens/` | — | — | 90 capturas B |
| `exito/live/movil_live.pcap` | 1.640.336 | 11.141 | A' app; LAN directa |
| `exito/live/camara_live.pcap` | 1.761.405 | 13.958 | A' cámara; LAN directa |
| `exito/live/camera.mitm` | 104.473 | — | Proxy de cámara A' |
| `exito/live/camera.keys` | 8.689 | — | Keylog de cámara A' |
| `exito/live/camera.log` | 27.484 | — | Log del addon de cámara A' |
| `exito/live/timeline.md` | 2.208 | — | Cronología/PTZ A' |
| `exito/B_final/previo/camera-mitm.log` | 8.156 | — | Fallo `Unexpected data from server` |
| `exito/B_final/previo/camera.log` | 9.873 | — | Log del addon de cámara B previo |
| `exito/B_final/previo/camera.mitm` | 71.342 | — | Flows del proxy de cámara B previo |
| `exito/B_final/previo/camera.keys` | 10.245 | — | Keylog de cámara B previo |
| `exito/B_final/previo/wg-mitm-broadcast.log` | 138.816 | — | Errores de broadcast del proxy WG |
| `exito/B_final/previo/camara.pcap` | 5.174.987 | — | B previo; 6611 solo 2 paquetes |
| `exito/B_final/previo/wg-mitm.log` | 153.514 | — | 78 respuestas 404; 109 líneas 8180/8088 |
| `exito/B_final/camara_fix.pcap` | 1.110.644 | — | B fix; 3.775 frames 6611 |
| `exito/B_final/wg_fix.keys` | 142.579 | — | Keylog B fix |
| `exito/B_final/wg_fix.mitm` | 3.603.172 | — | Flows B fix |

---

## 13. Fuentes

- `docs/movil/2026-12-12-icsee-vs-xmeye.md` — análisis estático de ICSee.
- `docs/movil/2026-12-12-captura-icsee-a-b.md` — campaña A/B y A'.
- `docs/movil/2026-12-12-mitm-reverse-http-xm530.md` — fallo de mitmproxy y fix.
- `docs/movil/2026-12-11-nube-dss-plano-xm530.md` — DSS/Agent en claro.
- `docs/movil/2026-12-11-camara-internet-tls-xm530.md` — TLS y endpoints de cámara.
- `docs/movil/2026-12-11-arquitectura-mitm-xm530.md` — arquitectura del MITM.
- `datos/icsee-sesiones/sesion-local-final-*` (`<capturas-locales-no-publicadas>/final_exit/A/`) — resumen/README A.
- `datos/icsee-sesiones/sesion-remota-*` (`<capturas-locales-no-publicadas>/final_exit/B/`) — resumen/README B (PCAP/keylogs no publicados).
- `datos/icsee-sesiones/sesion-local-previa-timeline.md` (`<capturas-locales-no-publicadas>/exito/live/`) — A' histórico.
- `<capturas-locales-no-publicadas>/exito/B_final/previo/` y `B_final/` — intento fallido y fix.
- Herramientas: `tshark` 4.6.10; `mitmdump` en Kali para lectura de `wg.mitm`; `wg.log` como fuente JSON.

> **Redacción:** seriales, tokens, session IDs, `ClientToken`, `Authorization`, `accessKey` y claves se sustituyen por `<redactado>`. No se incluyen credenciales, seriales ni claves en este informe.
