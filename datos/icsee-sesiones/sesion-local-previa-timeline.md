# Timeline · live view y PTZ (A' local, GPU SwiftShader)

- Fecha: 2026-12-12 (Europe/Madrid; emulador/pcaps en UTC, 1 h menos).
- AVD `Bastionado` reiniciado con `-gpu swiftshader` (SwiftShader, OpenGL ES 3.0).
- WireGuard desconectado; cámara `192.168.137.100` Online; ICSee `com.xm.csee`.
- App en `MonitorActivity`; el feed se cargó tras reintentar.

| Hora local | Acción | Evidencia | Resultado |
|---|---|---|---|
| 04:43:55 | ICSee tras reinicio | `postboot_home.png` | “Besder” Online; UI completa |
| 04:44:08 | Live view | `postboot_live.png` | `MonitorActivity`; “loading…99%”, 0.0KB/s |
| 04:44:2x | Timeout | `postboot_live2.png` | “Timeout when getting video data. Try again?” |
| 04:45:52 | Reintento | `liveview_ok.png` | **Feed en directo**; imagen IR, timestamp de cámara |
| 04:48:33 | Abrir PTZ | `live_ptz.png` | Pad PTZ sobre el feed |
| 04:48:4x | PTZ arriba | `live_after_ptz.png` | Comando enviado; feed sigue |
| 04:49:00 | Fin de captura | `movil_live.pcap`, `camara_live.pcap` | Capturas detenidas |

## Red observada

- `movil_live.pcap`: 11.141 paquetes.
  - UDP directo `10.0.2.15:51954 <-> 192.168.137.100:52694`: 10.722 frames, 1.261 kB, 44,9 s.
  - UDP control `10.0.2.15:43115 <-> 192.168.137.100:32876`: 32 frames.
  - TCP cloud `<ip-cloud-redactada>:443`, `<ip-cloud-redactada>:443`, `new-shadow-server.secu100.net[<ip-redactada>]:8386`, `<ip-cloud-redactada>:443`.
- `camara_live.pcap`: 13.958 paquetes.
  - UDP directo `192.168.137.100:52694 <-> 192.168.1.41:54683`: 13.881 frames, 1.530 kB, 54,2 s.
  - UDP control `192.168.1.41:59281 <-> 192.168.137.100:32876`: 37 frames.
  - TCP cloud Agent `192.168.137.100:33138 <-> access-dss.secu100.net[<ip-agent-redactada>]:6510`.
  - UDP P2P/relay `access-rps.secu100.net[<relay-4>]:4999`, `<ip-cloud-redactada>:8765`.

**Conclusión:** con WireGuard off y la app Online, el **vídeo va por LAN directa** (UDP 52694); la nube solo aparece en el estado/agente y en flujos pequeños. La entrada IP/Offline del A original impedía abrir el live view; no era una limitación de ICSee para usar LAN.

## Ficheros

- `postboot_home.png`, `postboot_live.png`, `postboot_live2.png`, `liveview_ok.png`, `live_ptz.png`, `live_after_ptz.png`.
- `movil_live.pcap`, `camara_live.pcap`, `camera.mitm`, `camera.keys`, `camera.log`.
