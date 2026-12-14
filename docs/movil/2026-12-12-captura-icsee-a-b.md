---
type: recurso
sigla: TMIC
title: "TMIC · captura · ICSee A/B sin y con WireGuard (2026-12-12)"
status: verificado
updated: 2026-12-12
sources:
  - "Sesión 2026-12-12: ICSee com.xm.csee 7.9.8_G, cámara 192.168.137.100, Kali eth3 192.168.137.1, AVD Bastionado"
  - "Evidencias locales: <capturas-locales-no-publicadas>/exito/A, B y README.md"
  - "02-Asignaturas/tmic/recursos/2026-12-12-goal-captura-icsee.md"
  - "02-Asignaturas/tmic/recursos/2026-12-12-icsee-vs-xmeye.md"
---

# Captura comparada ICSee A/B (sin y con WireGuard)

## Montaje

- Cámara `192.168.137.100`, MAC `00:13:00:XX:XX:XX`, gateway/DNS `192.168.137.1`; Kali `eth3` `.1/24`, `eth1` `192.168.1.64`, `eth0` NAT. [verificado]
- ICSee `com.xm.csee` 7.9.8_G en el AVD `Bastionado` (`emulator-5554`), cuenta de testing y cámara añadida como entrada IP/local “Besder”. [verificado]
- Proxy de cámara: `mitmdump --mode transparent --listen-port 8080` con keylog `camera.keys`. [verificado]
- B: WireGuard `xm530-wg`, `tun0` `10.0.0.1/32`, AllowedIPs `0.0.0.0/0`, endpoint `192.168.1.64:51820`, `mitmdump --mode wireguard` con keylog `wg.keys`. [verificado]

## Resultado A · sin WireGuard

- Ruta local disponible: `nc 192.168.137.100:80` y `:34567` OK desde el emulador. [verificado]
- “Besder” apareció **Offline**; live view y Settings no navegaron. [verificado]
- **Ningún TCP de la app a `192.168.137.100`**: 0 paquetes TCP; los 480 ICMP a `.100` eran de un `ping` root residual (PID 20673), ajeno a ICSee, identificado y matado antes de B. [verificado]
- La app resolvió el estado por la nube: `*.jftechws.com`, `secu100.net`, `promotion-en.xmeye.net`, `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, `new-shadow-server.secu100.net[<ip-redactada>]:8386`. [verificado]
- La cámara solo habló con cloud: `access-alc.secu100.net[<ip-redactada>]:6501`, `access-dss.secu100.net[<ip-agent-redactada>]:6510`, `<ip-cloud-redactada>:31000`, `access-css.secu100.net[<ip-redactada>]:6615`, `pub-cfg.secu100.net[<ip-redactada>]:8186`. [verificado]
- El TLS móvil de A no tiene keylog; el de cámara sí (`camera.mitm` 40.018 B, `camera.keys` 2.613 B). [verificado]

## Resultado B · con WireGuard

- Aislamiento: `blackhole 192.168.137.0/24` en la tabla VPN 1022; `nc .100:34567` falló (`NC_FAIL`). [verificado]
- **0 paquetes a `192.168.137.100`** en `tun0` y en `any`. [verificado]
- Todo el tráfico de la app salió encapsulado a `192.168.1.64:51820`: 10.221 frames UDP, ~4 MB en `any`. [verificado]
- Dentro del túnel: cloud `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>/<redactada>:443`, `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, etc. [verificado]
- La app mostró **“Besder” Online** tras el refresco cloud. [verificado]
- `wg.log` descifrado: 322 peticiones / 312 respuestas, 306×200, 3×404, 3×204; hosts `caps-eu.jftechws.com` (50), `eu-ams.jftechws.com` (41), `quicktracking-api.jftechws.com` (28), `promotion-en.xmeye.net` (20), `pub-status.secu100.net:7605` (20), `pub-cfg.secu100.net:8186` (19), `new-shadow-server.secu100.net[<ip-redactada>]:8386` (17), `access-pms.secu100.net:6502` (10); **0 referencias a `.100`**. [verificado]
- La cámara siguió solo con cloud, con `MSG_AGENT_REGISTER_RSP` y `MSG_DEV_REGISTER_RSP` 200. [verificado]
- Keylogs: `wg.keys` 462.721 B y `camera.keys` 5.299 B; `wg.mitm` 4.339.857 B y `camera.mitm` 45.951 B. [verificado]

## A' · live view local (tras corregir EGL)

- Tras reiniciar el AVD con `-gpu swiftshader`, WireGuard off y la app Online, live view abrió `MonitorActivity` y mostró feed tras reintentar. [verificado]
- `movil_live.pcap` (11.141 paquetes): UDP directo `10.0.2.15:51954 <-> 192.168.137.100:52694` = 10.722 frames / 1.261 kB en 44,9 s; control `10.0.2.15:43115 <-> .100:32876` (32 frames); cloud TCP `<ip-cloud-redactada>:443`, `new-shadow-server.secu100.net[<ip-redactada>]:8386`, etc. [verificado]
- `camara_live.pcap` (13.958 paquetes): UDP directo `192.168.137.100:52694 <-> 192.168.1.41:54683` = 13.881 frames / 1.530 kB en 54,2 s; control `.100:32876 <-> 192.168.1.41:59281` (37 frames); Agent TCP `access-dss.secu100.net[<ip-agent-redactada>]:6510`; P2P/relay UDP `access-rps.secu100.net[<relay-4>]:4999`, `<ip-cloud-redactada>:8765`. [verificado]
- PTZ: `live_ptz.png` (pad) y `live_after_ptz.png`; el comando va por el flujo de control UDP. [verificado]
- Conclusión A': el vídeo va por LAN directa; la nube solo estado/agente. La A original no abrió live view porque la entrada estaba Offline, no porque ICSee no pueda usar LAN. [verificado]

## A final · 2026-12-12 (`final_exit/A`)

- WireGuard off; `.100` alcanzable (`NC_OK`); UI completa; feed en `MonitorActivity`. `movil_any.pcap` 39.308 paquetes, **0 a `.100`**; `camara.pcap` 16.106; cámara TCP `.100:43157 <-> access-rps.secu100.net[<relay-1>]:6611` 3.966 frames/1.058 MB; UDP 8765/30000. [verificado]
- 24 capturas en `final_exit/A/screens`: Share, Message, Cloud Storage, Settings (`DevSettingActivity`), Service, Me, Add/Otherways/Nearby, live/PTZ/PTZ Reverse/Light & Alarm/AI/snapshot/record. [verificado]
- **La app usó cloud/P2P, no LAN**, aunque WG estaba off y `.100` era alcanzable. El A' anterior (LAN directa, 10.722 UDP a `.100`) fue un estado distinto de la app/dispositivo; tras el login/reconfiguración, ICSee prefiere cloud/P2P. [verificado]
- `camera.mitm`/`camera-mitm.log` 0 B; `camera.keys`/`camera.log` no generados; TLS móvil sin keylog en A (sin WG/mitmproxy). [verificado]

## B live view · intento cloud/P2P

- CA: `adb root` denegado y `/system` en erofs; se instaló con bind mount global `su -M` sobre `/system/etc/security/cacerts` (147 ficheros). El módulo Magisk `cacert` no la expuso. Es runtime; se pierde al reiniciar. [verificado]
- Fase mitmproxy: app Online; live view 99% / 0.0KB/s; `tun0` 0 paquetes a `.100`; app UDP `<ip-cloud-redactada>:8765`, 34569/29900/8777, TCP 6502/8186/8386/7605/6503; cámara P2P `access-rps.secu100.net[<relay-4>]:4999`/`<ip-cloud-redactada>:8765`. Parar el proxy de cámara y vaciar `XM530_PREROUTING` no cambió el 99%. [verificado]
- Fase WG normal (`wireguard-go`): `wg0` `10.0.0.2/24`, `10.0.0.53/32` DNS, peer `10.0.0.1/32`, puerto 51820; handshake y ping OK; `.100` bloqueado. `movil_tun.pcap` 11.455 paquetes, **0 a `.100`**; `movil_any.pcap` 23.897, WG `10.0.2.15 <-> 192.168.1.64:51820` 11.237 frames/2,975 MB; app P2P `<ip-cloud-redactada>:8765` 55; cámara `access-rps.secu100.net[<relay-4>]:4999` 584 y `<ip-cloud-redactada>:8765` 76. Live view sigue 99%. [verificado]
- Conclusión: el **camino de red B es cloud/P2P, sin LAN**, pero el **feed no se renderiza**. La causa probable es que “Besder” es una entrada IP/local no vinculada por serial/cloud; el estado Online llega de la nube, pero el canal de vídeo no completa. A' (LAN) sí muestra feed. [verificado]
- Para un B live view renderizado: vincular la cámara por serial/cloud en la cuenta (requiere autorización del alumno); no se hizo. [pendiente]

## Firmware

- ONVIF `GetDeviceInformation` (`:8899`): `H264` / `XM530_55X20-WG_8M` / `V5.00.R02.000307E0.10010.343917.S.ONVIF 21.06` / `HardwareId 00001`; serial redactado. [verificado]
- Baseline 2026-11-05 (DVRIP `SystemInfo`): misma base `V5.00.R02.000307E0.10010.343917.0000000`, build 2023-08-29; el sufijo ONVIF es forma de reporte. No hay cambio de firmware. [verificado]
- Check cloud de la app: 4× `POST https://upgrade.secu100.net/latestCacheMulti?` con `["<serial>"]` → `200 []`; no hay actualización ofrecida. No se descargó ni flasheó. [verificado]
- `camera.log` de live: solo `MSG_AGENT_REGISTER_*`/`MSG_DEV_REGISTER_*`. [verificado]

## Diferencias observadas

- A original: ICSee no usó la LAN para la entrada IP/Offline: no abrió TCP a `.100`; el estado y el refresco fueron cloud. [verificado]
- A' (Online y live view abierto): el vídeo sí usó LAN directa, con 10.722 UDP entre app y `.100`; el estado/agente siguió en cloud. [verificado]
- Sin LAN (B), el blackhole cortó `.100` y todo salió por WireGuard; la nube devolvió Online. [verificado]
- Live view en B caía con la GPU por defecto (`auto`) por `java.lang.IllegalArgumentException` en `EGLImpl._eglCreateContext` (`GLThread`); con `-gpu swiftshader` abre `MonitorActivity`, pero en B se queda en 99% y no renderiza el feed. [verificado]
- B live view: el camino de red es cloud/P2P (0 paquetes a `.100`), pero el vídeo no completa; parece requerir vinculación serial/cloud, no solo IP. [verificado]
- Settings se queda en “Waiting…” y Cloud Storage carga “Cloud Service” en blanco bajo el túnel. [verificado]
- La UI de B mostró la cuenta completa en Me y la de A la mostró parcialmente enmascarada. [verificado]

## Evidencia y limpieza

- `<capturas-locales-no-publicadas>/exito/A/`: `movil.pcap`, `movil_app.pcap` (sin ICMP, 3.436 paquetes, 0 a `.100`), `camara.pcap`, `camera.mitm`, `camera.keys`, `camera.log`, `timeline.md` y capturas/dumps `A_*`. [verificado]
- `<capturas-locales-no-publicadas>/exito/B\`: `movil_any.pcap`, `movil_tun.pcap`, `camara.pcap`, `wg.mitm`, `wg.keys`, `wg.log`, `camera.mitm`, `camera.keys`, `camera.log`, `timeline.md` y capturas/dumps `B_*`. [verificado]
- `<capturas-locales-no-publicadas>/exito/README.md`: informe comparativo y comandos de reproducción. [verificado]
- `<capturas-locales-no-publicadas>/exito/verificacion.txt`: salida reproducible de `capinfos`/`tshark`, conteos a `.100`, conversación WireGuard, `wg.log` y keylogs. [verificado]
- `<capturas-locales-no-publicadas>/exito/liveview_ok.png` y `postboot_live*.png`: feed en directo tras reiniciar el AVD con `-gpu swiftshader` y reintentar. [verificado]
- `<capturas-locales-no-publicadas>/exito/live\`: `movil_live.pcap`, `camara_live.pcap`, `camera.mitm/keys/log`, `timeline.md` y capturas de PTZ. [verificado]
- `<capturas-locales-no-publicadas>/exito/firmware\`: `getdeviceinfo.xml` (serial redactado), `upgrade_check.txt` y `README.md`. [verificado]
- `<capturas-locales-no-publicadas>/exito/B_live\` y `<capturas-locales-no-publicadas>/exito/B\live\`: `movil_any.pcap`, `movil_tun.pcap`, `camara.pcap`, `wg.mitm/keys/log`, `camera.mitm/keys/log`, `wg_plain_status.txt`, `network_summary.txt`, `timeline.md` y capturas. [verificado]
- `<capturas-locales-no-publicadas>/final_exit/A\` y `<capturas-locales-no-publicadas>/final_exit/B\`: capturas finales A/B; `<capturas-locales-no-publicadas>/final_exit/ANALISIS_APK.md`: informe del agente APK (A/B/A', RPS 6611, MITM, keylogs). [verificado]
- `<capturas-locales-no-publicadas>/exito/previo\`: grabación que el alumno detuvo antes de A (`camera.mitm`, `camera.pcapng`, `camera.keys`). [verificado]
- Limpieza: blackhole eliminado, WireGuard desconectado, `tun0` ausente, LAN a `.100` restaurada, proxy de cámara reiniciado y cámara online; solo usuario `admin`. [verificado]

## Limitaciones

- El reloj del emulador y los pcaps van en UTC; las horas de los timelines están en Europe/Madrid (UTC+1). [verificado]
- El `ping` root de A contaminó 480 ICMP; se excluyó del análisis y se mató. [verificado]
- Live view validado con `-gpu swiftshader`; el modo `auto` crasheaba en EGL. La A original no abrió live view por la entrada Offline; la prueba LAN es A'. En B el feed no renderiza (99%) porque la entrada IP/local no está vinculada por serial/cloud. Settings y Cloud Storage no completan bajo el túnel. [verificado]
- El paquete correcto es `com.xm.csee`; el handoff anterior decía `com.x.csee`. [verificado]

## Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-12-goal-captura-icsee|Goal: captura comparada ICSee A/B]]
- [[02-Asignaturas/tmic/recursos/2026-12-12-icsee-vs-xmeye|ICSee 7.9.8_G vs XMEye]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530|Protocolo DSS en claro]]
- [[02-Asignaturas/tmic/recursos/2026-12-12-montaje-passthrough-kali-xm530|Montaje con passthrough]]
