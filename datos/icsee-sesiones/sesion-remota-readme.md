# B final · ICSee + XM530 con WireGuard · 2026-12-12

## Montaje

- AVD `Bastionado` con `-gpu swiftshader`; ICSee `com.xm.csee` 7.9.8_G, sesión iniciada.
- Cámara `192.168.137.100` Online; app “Besder” Online.
- WireGuard `mitmdump --mode wireguard` en `:51820`; `tun0` `10.0.0.1/32`.
- LAN aislada: `blackhole 192.168.137.0/24` en la tabla VPN 1025.
- Proxy de cámara `mitmdump --mode transparent` en `:8080` solo para `443,8186,5150`.
- `6501/6510/6611` de la cámara van **directos** (mitmproxy HTTP cortaba `MSG_DEV_START_CON`/`MSG_START_STREAM`).
- Capturas: Android `tcpdump -i any` y `-i tun0`; Kali `tcpdump -i eth3` por MAC.

## Red observada

- `movil_tun.pcap`: 19.729 paquetes; **0 a `192.168.137.100`**.
- `movil_any.pcap`: 49.498 paquetes; WG `10.0.2.15:56468 <-> 192.168.1.64:51820` = 18.011 frames / 10 MB.
- App `tun0` TCP: 6.469×6611, 3.185×52246, 2.070×443, 1.768×51518, 926×43474, 728×54882, 196×8386, 186×6510, 153×6503.
- App `tun0` UDP: 560×34569, 106×53, 30×35342, 21×42282/39289/29900, 20×8765.
- Cámara `camara.pcap`: 23.049 paquetes.
  - TCP `192.168.137.100:43069 <-> access-rps.secu100.net[<relay-1>]:6611` = 10.639 frames / 3.479 MB (stream/RPS).
  - TCP `access-rps.secu100.net[<relay-4>]:6611` 5.696 frames/2.125 MB, `access-rps.secu100.net[<relay-5>]:6611` 3.056+2.860 frames.
  - UDP `<ip-cloud-redactada>:8765` 74 frames; `<ip-cloud-redactada>:30000`.
- `camera.mitm`/`camera-mitm.log` 0 B: el proxy de cámara no tuvo tráfico en 443/8186/5150; el canal de vídeo/Agent fue directo, capturado en el pcap.
- `wg.mitm` 8,78 MB; `wg.keys` 249 kB; `wg.log` 296 kB: TLS de la app descifrado.

## Feed

- `screens/final_45_live.png`: feed real con timestamp de cámara, sin “loading 99%”.
- `screens/final_04_live.png` y `final_09_live_re.png`: feed en Live.
- `screens/final_01.png`/`final_44_main.png`: lista con “Besder” Online.

## Opciones interactuadas

- **Device list:** Share (`final_02_share`), Message (abre el Message del live view, `final_03_message`/`final_34_message`), Settings (no abre; `final_35_settings`), Me (`final_36_me`).
- **Añadir dispositivo:** `+` (`final_37_add`), Add Device (`final_38_add_device`), Other ways (`final_39_otherways`), Nearby Cameras vacío (`final_40_nearby`). No se completó ninguna vinculación.
- **Live view:** PTZ (`final_05_ptz`, movimientos `final_06_ptz_moves`), PTZ Reverse/Flip Up-Down y Flip Left-Right (`final_07b`–`final_07d`).
- **Light & Alarm:** Control Mode Full/Infrared/Double (`final_10_full`, `final_11_ir`, `final_12_double`), Sensitivity High/Medium (`final_13`, `final_14`), Light ON Duration 30s/60s (`final_15`, `final_16`), Intelligent Alert (`final_17`), Human Detection (`final_18`, `final_19`), Show Trace (`final_20`, `final_21`), Smart Rule Settings (`final_22`, `final_23`), Warning Line (`final_24`), Warning Area (`final_25`).
- **AI:** panel de algoritmos (`final_26_ai`), More Algorithms (`final_27_ai_more`); el WebView se quedó y hubo que force-stop.
- **Barra superior:** snapshot (`final_46_snapshot`), grabación (`final_47_record`), SD (`final_48_sd`), micrófono (`final_49_mic`), altavoz (`final_50_speaker`).
- **Cloud Storage / Service / Settings:** la barra principal quedó simplificada, pero se abren desde el menú “…” del dispositivo y la pestaña **Service** de Me. Capturados: `final_71_more`, `final_72_cloud`, `final_73_cloud_loaded`, `final_76_service`, `final_77_settings_reopen`, `final_78_cloud_settings`; Settings muestra DevSettingActivity (`final_57_settings`) con Basic/Password/Storage/Recording/Smart Alarm/Network (`final_59`–`final_64`).
- **Incidencias:** la barra principal final mostró solo 3 acciones/pestañas; Cloud/Service requieren el menú “…” o Me. “More Algorithms” dejó un WebView que no cerraba con taps/back y se resolvió con force-stop. Intelligent Alert mostró “Waiting…” al principio y luego cargó.

## Ficheros

- `movil_any.pcap`, `movil_tun.pcap`, `camara.pcap`.
- `wg.mitm`, `wg.keys`, `wg.log`, `wg-mitm.log`.
- `camera.mitm` y `camera-mitm.log` 0 B; `camera.keys`/`camera.log` **no generados** (sin tráfico 443/8186/5150). El canal de cámara queda en `camara.pcap` raw.
- `network_summary.txt`.
- `screens/final_*.png` (y `.xml` cuando se generó).
- `wg_setup.png`, `wg_restart.png`, `wg_after.png` (estado del túnel).

## Conclusión

- La B final **funciona**: feed vivo con WireGuard, **0 paquetes a `.100`**, media/control por cloud/P2P (`6611`, `6501/6510/6611` directos).
- El proxy WG descifra el TLS de la app; el proxy de cámara no puede tocar `6501/6510` sin romper el stream, por eso se dejaron directos. El coste es perder el texto descifrado de ese canal; el pcap de `eth3` conserva los paquetes.
- La app quedó en modo simplificado en la barra principal, pero Cloud Storage y Service se alcanzan desde el menú “…”/Me y Settings desde la tarjeta; quedan capturados. No se completó ninguna acción destructiva ni vinculación de dispositivo.
