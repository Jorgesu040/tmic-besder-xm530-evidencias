---
type: recurso
sigla: TMIC
title: "TMIC · montaje · XM530 con Ethernet passthrough y Kali gateway"
status: verificado
updated: 2026-12-12
sources:
  - "Sesión 2026-12-12: USB Realtek B8-FB-B3-XX-XX-XX pasado a Kali como eth3"
  - "Cámara XM530 en 192.168.137.100 por DHCP MAC 00:13:00:XX:XX:XX"
  - "02-Asignaturas/tmic/recursos/2026-12-11-arquitectura-mitm-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530.md"
---

# XM530 con Ethernet passthrough y Kali gateway

## 1. Arquitectura final

```text
Cámara .100 ──cable──> [eth3 .1] Kali [eth1 .64] <──Wi-Fi── Windows/QEMU <── Emulador
                                  [eth0 10.0.2.15] ──NAT──> Internet
```

- El adaptador USB Realtek **ya no está en Windows**: se pasó a Kali como `eth3` (`r8152`).
- Windows solo conserva Wi-Fi; no hay `Ethernet 5` ni ICS en el camino.
- Kali `eth3` es la puerta de enlace de la cámara: `192.168.137.1/24`.
- La cámara obtiene `192.168.137.100` por DHCP con reserva de MAC.
- `dnsmasq` sirve DHCP/DNS por `eth3`.
- `iptables` redirige por **MAC** los puertos `443,8186,6501,6510,6615,5150` a `mitmproxy:8080`, y bloquea `8083`.
- El móvil sigue entrando por `eth1 .64` con WireGuard de mitmproxy; su pcap se toma en `tun0` dentro del emulador.

## 2. Direcciones

| Elemento | Dirección | Nota |
|---|---|---|
| Cámara | `192.168.137.100` | Reserva DHCP por MAC |
| Kali `eth3` | `192.168.137.1/24` | Gateway/DHCP/DNS/MITM cámara |
| Kali `eth1` | `192.168.1.64/24` | SSH y endpoint WireGuard móvil |
| Kali `eth0` | `10.0.2.15/24` | NAT a Internet |
| Windows | Wi-Fi | Sin Ethernet 5; ICS fuera |
| Emulador | `tun0` `10.0.0.1/32` | WireGuard userspace |

## 3. Configuración aplicada

- Perfil NetworkManager `xm530-cam3`: `eth3`, manual, `192.168.137.1/24`, `never-default`.
- Perfiles antiguos de `eth2` y DHCP desactivados (`autoconnect no`).
- Servicio `xm530-dnsmasq.service`:
  - `interface=eth3`
  - rango `.100-.200`
  - gateway y DNS `.1`
  - `dhcp-host=00:13:00:XX:XX:XX,192.168.137.100`
- `/usr/local/sbin/xm530-network-up.sh`: `ip_forward`, cadenas `XM530_*`, NAT y reglas por MAC.
- `/usr/local/sbin/xm530-network-down.sh`: retirada ordenada.
- `8083` rechazado por MAC para no permitir upgrade.

## 4. Scripts de captura

| Script | Dónde | Función |
|---|---|---|
| `~/xm530/start_wg.sh` | Kali | WireGuard + proxy móvil, `wg.log` y `wg.keys` |
| `~/xm530/start_capture_camera.sh` | Kali | `dumpcap` en `eth3` por MAC |
| `~/xm530/start_camera_mitm.sh` | Kali | proxy transparente `:8080`, `camera.log` y `camera.keys` |
| `adb shell su -c "tcpdump -i tun0 ..."` | Windows | pcap interior del móvil |
| `~/xm530/README_xm530.md` | Kali | orden de arranque y rutas |

Orden recomendado:

1. `start_wg.sh`
2. `sudo start_capture_camera.sh` y `tcpdump -i tun0` en el móvil
3. `start_camera_mitm.sh`
4. Reiniciar la cámara para capturar DHCP y primeros mensajes.

## 5. Hallazgos asociados

- La app XMEye (`com.mobile.myeye`) **no mostró pinning** en `rs.xmeye.net`; con WireGuard + CA se capturaron `loginExist`, `msdlistCode`, `userinfo2`, etc.
- `tcpdump -i tun0` en el emulador captura todo el tráfico interior; con `wg.keys` Wireshark descifra el TLS.
- La CA del emulador está instalada en `/system` en caliente; no persiste tras reinicio.
- La cámara quedó con solo `admin`, web original 148.368 B y puertos 80/554/8899/34567 UP.

## 6. Límites

- El cuerpo de XMEye va cifrado a nivel de aplicación; se ven URLs/cabeceras, no el JSON interno.
- Si se reinicia el emulador, hay que reinstalar la CA.
- Si se desconecta el USB de Kali, `eth3` desaparece y la cámara pierde gateway.
- No se ha probado la captura de vídeo/P2P de la app.
- No se tocó firmware.

## 7. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-arquitectura-mitm-xm530|Arquitectura del MITM transparente]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530|Protocolo DSS en claro]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530|Internet, TLS y cloud]]
