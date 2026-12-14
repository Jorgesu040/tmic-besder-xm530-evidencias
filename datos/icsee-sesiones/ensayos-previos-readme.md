# Captura comparada ICSee A/B · 2026-12-12

Evidencia de la comparación de ICSee `com.xm.csee` 7.9.8_G con la cámara XM530 `192.168.137.100` en dos escenarios:

- **A, sin WireGuard:** la app tiene ruta local a la cámara y se comprueba si la usa.
- **B, con WireGuard:** la LAN se aísla con `blackhole 192.168.137.0/24`; todo debe ir por Internet/nube.

## Montaje

- Cámara: `192.168.137.100`, MAC `00:13:00:XX:XX:XX`, gateway/DNS `192.168.137.1` (Kali `eth3`).
- Kali: `eth3` `192.168.137.1/24`, `eth1` `192.168.1.64/24`, `eth0` `10.0.2.15/24`.
- Android: AVD `Bastionado`, `emulator-5554`, `eth0` `10.0.2.15/24`, ruta `192.168.137.0/24` por `10.0.2.2`.
- Cámara con `mitmdump --mode transparent --listen-port 8080` + keylog `camera.keys`.
- B: WireGuard `xm530-wg`, `tun0` `10.0.0.1/32`, endpoint `192.168.1.64:51820`, `mitmdump --mode wireguard` + keylog `wg.keys`.

## Resultados

| Comprobación | A · sin WireGuard | B · con WireGuard |
|---|---|---|
| Estado de “Besder” | **Offline** | **Online** (tras refresco cloud) |
| Paquetes a `192.168.137.100` | 0 TCP; 480 ICMP de un `ping` root ajeno a la app | **0** en `tun0` y `any` |
| Salida del tráfico de la app | cloud directa (`<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, `new-shadow-server.secu100.net[<ip-redactada>]:8386`, DNS `*.jftechws.com`/`secu100.net`) | encapsulado a `192.168.1.64:51820`; dentro, cloud (`<ip-cloud-redactada>`, `<ip-cloud-redactada>`, `<ip-cloud-redactada>/<redactada>`, `<ip-cloud-redactada>`, etc.) |
| TLS de la app | sin keylog (no pasa por mitmproxy) | descifrado: 322 req/312 resp, 306×200, **0 referencias a `.100`** |
| Cámara | solo cloud (`access-alc.secu100.net[<ip-redactada>]:6501`, `access-dss.secu100.net[<ip-agent-redactada>]:6510`, `<ip-cloud-redactada>:31000`, `access-css.secu100.net[<ip-redactada>]:6615`, `pub-cfg.secu100.net[<ip-redactada>]:8186`) | igual, solo cloud |
| Live view | no navega (Offline) | crash `GLThread`/`EGLImpl._eglCreateContext` (OpenGL del emulador) |
| Settings | no navega (Offline) | “Waiting…” persistente |
| Cloud Storage | WebView con página de compra | WebView “Cloud Service” en blanco |
| Message / Service / Me | Message vacío, Explore, cuenta de testing | Message vacío, Cloud Service en blanco, cuenta de testing completa |

**Conclusión:** la A original no abrió live view porque la entrada IP/local estaba Offline; su tráfico fue cloud. En **A'** (Online, live view abierto, WireGuard off), el vídeo usó **LAN directa** (10.722 UDP a `.100`). En B, el blackhole cortó `.100` y todo salió por WireGuard; la nube devolvió Online. Por tanto, ICSee **sí puede usar LAN para el vídeo** cuando el dispositivo está Online; el estado/agente siguen en cloud.

## A' · live view local (GPU SwiftShader)

Con WireGuard off y la app Online, live view abrió `MonitorActivity` y mostró feed tras reintentar. `movil_live.pcap` (11.141 paquetes) contiene **10.722 UDP** entre app y `.100:52694` (1,26 MB); `camara_live.pcap` (13.958) contiene **13.881 UDP** entre `.100:52694` y `192.168.1.41:54683` (1,53 MB). El vídeo va por LAN; el cloud solo estado/agente. La A original no abrió live view por la entrada Offline.

## B live view · intento cloud/P2P

Con WireGuard y `.100` bloqueado, live view abre `MonitorActivity` pero queda en **“Please wait while loading…99%”, 0.0KB/s**:

- mitmproxy WG: `tun0` 0 paquetes a `.100`; app↔`<ip-cloud-redactada>:8765`, UDP 34569/29900/8777, TCP 6502/8186/8386/7605/6503; cámara P2P `access-rps.secu100.net[<relay-4>]:4999`/`<ip-cloud-redactada>:8765`.
- WG normal (`wireguard-go`): `movil_any.pcap` 23.897 paquetes, WG `10.0.2.15 <-> 192.168.1.64:51820` 11.237 frames/2,975 MB; `movil_tun.pcap` 11.455, **0 a `.100`**; app P2P `<ip-cloud-redactada>:8765` 55; cámara `access-rps.secu100.net[<relay-4>]:4999` 584 y `<ip-cloud-redactada>:8765` 76.

**Conclusión B:** el camino de red es cloud/P2P, sin LAN, pero el feed no se renderiza. La causa probable es que “Besder” es una entrada IP/local no vinculada por serial/cloud; el estado Online llega de la nube, pero el canal de vídeo no completa. Para un B live view renderizado hay que vincular la cámara por serial/cloud.

## Firmware

- ONVIF `GetDeviceInformation` (`:8899`): `XM530_55X20-WG_8M`, `V5.00.R02.000307E0.10010.343917.S.ONVIF 21.06`.
- Baseline 2026-11-05: misma base `V5.00.R02.000307E0.10010.343917.0000000`, build 2023-08-29; el sufijo ONVIF es forma de reporte. **Sin cambio de firmware.**
- 4× `POST https://upgrade.secu100.net/latestCacheMulti?` → `200 []`: no hay actualización ofrecida. No se descargó ni flasheó.

## Artefactos

### A · `exito/A/`

- `movil.pcap` (4.188 paquetes), `movil_app.pcap` (3.436, filtrado sin el ICMP del ping root), `camara.pcap` (1.136), `camera.mitm` (40.018 B), `camera.keys` (2.613 B), `camera.log` (9.901 B).
- `timeline.md`, capturas `A_00`–`A_14` y dumps `A_*.xml`.
- El TLS móvil de A no tiene keylog.

### B · `exito/B/`

- `movil_any.pcap` (22.292 paquetes), `movil_tun.pcap` (11.288), `camara.pcap` (513).
- `wg.mitm` (4.339.857 B), `wg.keys` (462.721 B), `wg.log` (564.729 B); `camera.mitm` (45.951 B), `camera.keys` (5.299 B), `camera.log` (10.930 B).
- `timeline.md`, capturas `B_00`–`B_29` y dumps `B_*.xml`.
- `wg.log` contiene el HTTP descifrado; `wg.keys`/`camera.keys` permiten descifrar TLS en Wireshark.

### A' · `exito/live/`

- `movil_live.pcap`, `camara_live.pcap`, `camera.mitm/keys/log`, `timeline.md`.
- `postboot_home.png`, `postboot_live.png`, `postboot_live2.png`, `liveview_ok.png`, `live_ptz.png`, `live_after_ptz.png`.

### B live · `exito/B_live/` y `exito/B/live/`

- `movil_any.pcap`, `movil_tun.pcap`, `camara.pcap`, `wg.mitm/keys/log`, `camera.mitm/keys/log`.
- `wg_plain_status.txt`, `network_summary.txt`, `timeline.md`, `B_plain_home.png`, `B_plain_live1.png`, `B_plain_now.png`, `B_live_view*.png`.

### Firmware · `exito/firmware/`

- `getdeviceinfo.xml` (serial redactado), `upgrade_check.txt`, `README.md`.

### Verificación

- `verificacion.txt`: salida reproducible de `capinfos`/`tshark`, conteos a `.100`, conversación WireGuard, estadísticas de `wg.log` y keylogs.

### Anteriores

- `previo/camera.mitm`, `previo/camera.pcapng`, `previo/camera.keys`: grabación detenida por el alumno antes de A.
- `app_lan/` e `intento1/`: capturas anteriores, no forman parte de esta comparación.

## Reproducir

```bash
# A
ssh -i ~/.ssh/id_kali_test jorge@192.168.1.64
~/xm530/start_camera_mitm.sh
# Kali: tcpdump -i eth3 -s 0 -w .../A/camara.pcap ether host 00:13:00:XX:XX:XX
# Android: su -c 'tcpdump -i any -s 0 -w /sdcard/A_movil.pcap'
# Interactuar ICSee y guardar screenshots/UI/timeline

# B
# Activar xm530-wg; comprobar tun0
adb shell su -c 'ip route add blackhole 192.168.137.0/24 table 1022'
adb shell su -c 'ip route get 192.168.137.100'   # blackhole
adb shell su -c 'echo | toybox nc -w 4 192.168.137.100 34567'  # debe fallar
~/xm530/start_wg.sh
# Android: su -c 'tcpdump -i any -s 0 -w /sdcard/B_any.pcap'
# Android: su -c 'tcpdump -i tun0 -s 0 -w /sdcard/B_tun.pcap'
# Kali: tcpdump -i eth3 ... -w .../B/camara.pcap
```

## Limpieza

- `blackhole` eliminado; WireGuard desconectado; `tun0` ya no existe; LAN a `.100` vuelve a funcionar.
- Proxy de cámara reiniciado en `:8080`; `MSG_AGENT_REGISTER_RSP 200` y `MSG_DEV_REGISTER_RSP 200` de nuevo.
- Cámara: solo usuario `admin` (verificado tras la limpieza).
- No se tocó firmware ni se dejaron usuarios temporales.

## Limitaciones

- El reloj del emulador y los pcaps van en UTC; las horas de este informe son Europe/Madrid (UTC+1).
- El `ping` root de A (PID 20673) contaminó 480 ICMP; se identificó, se excluyó del análisis y se mató antes de B.
- Live view no se pudo validar por el fallo EGL del emulador; no es un fallo de red ni del túnel.
- Settings y Cloud Storage dependen de un canal/WebView que no completa bajo el túnel; se documenta el estado observado.
- La app ICSee se llama `com.xm.csee` (no `com.x.csee`).
