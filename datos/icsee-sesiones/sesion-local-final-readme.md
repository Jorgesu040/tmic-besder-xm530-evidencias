# A final · ICSee + XM530 sin WireGuard · 2026-12-12

## Montaje

- WireGuard **off**; `tun0` ausente; ruta a `192.168.137.100` por `eth0/1015`; `nc .100:34567` = **NC_OK**.
- ICSee `com.xm.csee` 7.9.8_G, sesión iniciada; UI completa (Share/Message/Cloud Storage/Settings y Device/Message/Service/Me).
- Proxy de cámara `mitmdump --mode transparent` en `:8080` solo para `443,8186,5150`; `6501/6510/6611` directos.
- Capturas: Android `tcpdump -i any` (no `tun0`); Kali `tcpdump -i eth3` por MAC.

## Red observada

- `movil_any.pcap`: 39.308 paquetes; **0 paquetes a `192.168.137.100`**.
- App: UDP P2P/relay `<ip-cloud-redactada>:8765`, `<ip-cloud-redactada>:8765`, etc.; TCP cloud; no LAN directa.
- `camara.pcap`: 16.106 paquetes.
  - TCP `192.168.137.100:43157 <-> access-rps.secu100.net[<relay-1>]:6611` = 3.966 frames / 1.058 MB (stream/RPS).
  - TCP `access-rps.secu100.net[<relay-2>]:6611` 3.609+3.126 frames; `access-rps.secu100.net[<relay-3>]:6611` 2.579+2.248 frames.
  - UDP `<ip-cloud-redactada>:8765` 43 frames; `<ip-cloud-redactada>:30000`.
- `camera.mitm`/`camera-mitm.log` 0 B; `camera.keys`/`camera.log` no generados: sin tráfico 443/8186/5150. El canal de cámara queda en `camara.pcap` raw.
- TLS de la app **sin keylog** en A (no hay WireGuard/mitmproxy en el móvil); el media cloud queda cifrado en el pcap.

## Feed

- `screens/final_A_15_live.png`: feed real con timestamp de cámara; `MonitorActivity`; sin 99%.
- `screens/final_A_16`/`17`: PTZ y movimientos; `final_A_18_light`: Light & Alarm; `final_A_19_ptz_rev`: PTZ Reverse; `final_A_20_ai`: AI; `final_A_21_snapshot`/`22_record`.

## UI interactuada (24 capturas)

- Device: Share (`final_A_02_share`), Message (abre Message del live view, `final_A_03_message`), Cloud Storage (`final_A_04_cloud`, `CloudWebActivity` en blanco), Settings (`final_A_06_settings`, `DevSettingActivity` completo), Service (`final_A_07_service`, `Cloud Service`), Me (`final_A_08_me`).
- `+`/Add Device/Other ways/Nearby (`final_A_09`–`12`); Nearby “No more devices”.
- Live: feed, PTZ, PTZ Reverse, Light & Alarm, AI, snapshot, grabación.
- La UI completa mostró Cloud/Service en la barra principal; no hubo que usar menús secundarios como en B.

## Conclusión

- **En esta A final, ICSee usó cloud/P2P, no LAN**, aunque WireGuard estaba apagado y `.100` era alcanzable: **0 paquetes a `.100`**; el stream de la cámara va por TCP `6611` contra IPs cloud.
- El A' anterior (misma A, sin WG) sí usó LAN directa (`10.722 UDP app↔.100`). La diferencia es el estado de la app/dispositivo: tras el login/reconfiguración, la app usa el dispositivo cloud/P2P y no la ruta LAN. El A' queda como evidencia histórica, no como comportamiento actual.
- La comparación A/B final: A = cloud directo (sin keylog móvil); B = cloud a través de WG (con `wg.mitm/keys`). Ambos con **0 paquetes a `.100`** en esta corrida.
- No se completó ninguna acción destructiva ni vinculación nueva; la cámara quedó Online y la app con sesión.

## Ficheros

- `movil_any.pcap` (13,2 MB), `camara.pcap` (4,4 MB), `network_summary.txt`.
- `camera.mitm`/`camera-mitm.log` 0 B; `camera.keys`/`camera.log` no generados.
- `screens/final_A_*.png` (24 PNG y XML cuando se generó).
- `wg_off_check.png` (no se pudo guardar por falta de directorio; el estado se verificó con `NC_OK`).
