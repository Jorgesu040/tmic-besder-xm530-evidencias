---
type: recurso
sigla: TMIC
title: "TMIC · MITM · mitmproxy corta los mensajes reverso de la cámara (2026-12-12)"
status: verificado
updated: 2026-12-12
sources:
  - "camera-mitm.log de la sesión 2026-12-12 (E:\<capturas-locales-no-publicadas>/exito/B_final\previo\camera-mitm.log)"
  - "wg.log / wg-mitm.log de la sesión 2026-12-12"
  - "02-Asignaturas/tmic/recursos/2026-12-12-captura-icsee-a-b.md"
---

# mitmproxy y los mensajes reverso de la cámara

## Hallazgo

- En `camera-mitm.log` aparecen peticiones **servidor → cámara** sobre conexiones TLS de la cámara:
  - `MSG_DEV_START_CON` (AgentProtocol; `DestPort=34567`, `AgentServerPort=6611`, `ServiceType=RpsCmd`).
  - `MSG_START_STREAM` (DssProtocol; `StreamID=1`, `StreamServerPort=8088`).
- mitmproxy las registra como `Unexpected data from server` y acto seguido hace `server disconnect`/`client disconnect`. La cámara no llega a procesar el mensaje.
- Consecuencia: la cámara no arranca el stream; la app se queda en “loading…99%” y pide HLS/segmentos que devuelven 404. El 404 es un síntoma, no la causa.
- Relación con el `camera.log`: no aparece `MSG_START_STREAM`/`MSG_DEV_START_CON` en el log del addon porque el proxy corta la conexión antes de que la cámara lo reciba/procese.

## Causa

- El proxy de cámara usa `mitmproxy --mode transparent` (HTTP/1.1). No está diseñado para peticiones iniciadas por el servidor en una conexión keep-alive; al ver un `POST /` del servidor hacia el cliente, lo trata como dato inesperado y cierra.
- No es un problema de certificado: la CA es correcta (`CN=mitmproxy`, SHA-256 `09:7F:6D:…:E8:8B`) y el TLS se descifra; los HLS/404 se ven en claro.
- No es la cámara ni la nube: el móvil personal fuera de la LAN ve la cámara; el camino nube↔cámara funciona.

## Fix aplicado

- Excluir `6501` y `6510` (Agent/DSS) del redirect NAT; dejar solo `443,8186,5150` hacia `:8080`.
- Reiniciar el proxy de cámara para cortar conexiones establecidas y forzar que Agent/DSS reconecten directos.
- Mantener el mitmproxy WireGuard para el tráfico de la app.
- El Agent/DSS directo se sigue capturando en `eth3` (pcap), pero no se descifra.

## Estabilidad del proxy WireGuard

- `wg-mitm.log` muestra errores repetidos al intentar reenviar `255.255.255.255:34569`:
  `RuntimeError: unable to connect to 255.255.255.255: Permission denied`.
- Son broadcast de descubrimiento de la app; no son el bloqueo del live view, pero ensucian el log y pueden tumbar el proxy si se repiten.
- Mitigación: ruta blackhole para `255.255.255.255/32` en la tabla VPN o filtro en el cliente; no siempre se puede añadir (SELinux/rtnetlink).

## Pendiente

- La app del emulador está deslogueada (“Join Now”); hay que entrar con la misma cuenta que el móvil para probar el live view.
- Si tras el bypass sigue el 404/HLS, revisar la entrada IP/local vs el dispositivo cloud de la cuenta.
- Certificados: hay 3 módulos de CA redundantes; no son la causa. Limpiar después de la prueba, dejando una sola CA.

## Evidencia local

- `exito/B_final/previo/camera-mitm.log`.
- `exito/B_final/previo/wg-mitm-broadcast.log`.
- `exito/B_final/previo/nat.txt`.
- `exito/B_final/B_fix_home2.png` (onboarding/Join Now).
