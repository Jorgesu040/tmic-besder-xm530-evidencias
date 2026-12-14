---
type: recurso
sigla: TMIC
title: "TMIC · análisis · Protocolo DSS de la nube XM530 capturado en claro"
status: verificado
updated: 2026-12-11
sources:
  - "Sesión 2026-12-11: cámara XM530 en 192.168.137.9, Kali en 192.168.137.248 (eth2/Ethernet 5)"
  - "mitmproxy transparente con iptables REDIRECT; addon de registro JSON"
  - "Flujos TLS termina dos por mitmproxy; keylog temporal para Wireshark"
  - "02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-08-comportamiento-nube-app-xm530.md"
---

# Protocolo DSS de la nube XM530 capturado en claro

## 1. Resumen

Se interpuso Kali en el camino de la cámara y se terminó el TLS con `mitmproxy` transparente. El tráfico de nube es **HTTP/1.1 con JSON sobre TLS**; una vez terminado el TLS, los mensajes se leen en claro.

Capturas obtenidas:

- `AgentProtocol` `MSG_AGENT_REGISTER_REQ` / `MSG_AGENT_REGISTER_RSP` contra `access-dss.secu100.net[<ip-agent-redactada>]:6510`.
- `DssProtocol` `MSG_DEV_REGISTER_REQ` / `MSG_DEV_REGISTER_RSP` contra `access-dss.secu100.net`, observado por `access-dss.secu100.net[<ip-dss-redactada>]:6501` y por `access-dss.secu100.net[<ip-agent-redactada>]:6510`.
- Respuestas `200 OK` con `KeepAliveIntervel` de 120-132 s.

No se capturó la app Android; esto es solo el canal cámara-nube.

## 2. Montaje

```text
cámara .9 ──eth5──> Kali .248 ──NAT──> Windows .1 ──Wi-Fi──> Internet
                         │
                         ├─ iptables REDIRECT 443/8186/6501/6510/6615/5150 -> 8080
                         ├─ mitmproxy --mode transparent
                         ├─ 8083 bloqueado
                         └─ keylog + addon JSON
```

Detalles:

- Kali `eth2` = `192.168.137.248/24`, puenteada a Ethernet 5.
- Rutas temporales en la cámara: `0.0.0.0/1` y `128.0.0.0/1` vía `.248`; la LAN local sigue directa.
- `iptables -t nat PREROUTING -i eth2 -s 192.168.137.9 -p tcp -m multiport --dports 443,8186,6501,6510,6615,5150 -j REDIRECT --to-ports 8080`.
- UFW bloqueaba el puerto 8080 y el forwarding; se añadieron reglas `INPUT`/`FORWARD` para la cámara.
- `tcpkill` se usó para forzar el cierre de ALC/DSS y que renegociaran por el proxy.
- `8083` (upgrade) se bloqueó con `FORWARD REJECT`.

## 3. Mensajes observados

### 3.1 AgentProtocol

Petición a `access-dss.secu100.net[<ip-agent-redactada>]:6510`:

```json
{ "AgentProtocol" : { "Body" : { "Area" : "Europe:Spain:Default", "AuthCode" : "<redactado>", "DevicePort" : "34567", "Encrypt" : "1", "RewriteOemID" : "General", "SerialNumber" : "<redactado>" }, "Header" : { "CSeq" : "1", "MessageType" : "MSG_AGENT_REGISTER_REQ", "Version" : "1.0" } } }
```

Respuesta:

```json
{"AgentProtocol":{"Body":{"KeepAliveIntervel":"132"},"Header":{"CSeq":"1","Version":"1.0","MessageType":"MSG_AGENT_REGISTER_RSP","ErrorNum":"200","ErrorString":"Success Ok"}}}
```

### 3.2 DssProtocol

Petición a `access-dss.secu100.net` (observada por `access-dss.secu100.net[<ip-dss-redactada>]:6501` y `access-dss.secu100.net[<ip-agent-redactada>]:6510`):

```json
{ "DssProtocol" : { "Body" : { "Area" : "Europe:Spain:Default", "AuthCode" : "<redactado>", "Enable" : "1", "LiveStatus" : [ "0", "0" ], "RewriteOemID" : "General", "SerialNumber" : "<redactado>", "StreamLevel" : "0_3:1_1_0", "StreamServerIPs" : [ "0.0.0.0", "0.0.0.0" ], "UserInfo" : [ { "InfoAuth" : "01", "InfoPwd" : "<redactado>", "InfoUsr" : "<redactado>" }, { "InfoAuth" : "01", "InfoPwd" : "<redactado>", "InfoUsr" : "<redactado>" } ] }, "Header" : { "CSeq" : "1", "MessageType" : "MSG_DEV_REGISTER_REQ", "Version" : "1.0" } } }
```

Respuesta:

```json
{"DssProtocol":{"Body":{"KeepAliveIntervel":"120"},"Header":{"CSeq":"1.0","ErrorNum":"200","ErrorString":"Success Ok","MessageType":"MSG_DEV_REGISTER_RSP","Version":"1.0"}}}
```

Observaciones:

- La petición incluye **dos** entradas `UserInfo` con `InfoAuth="01"`; `InfoUsr` e `InfoPwd` son blobs base64 de 16 bytes. No se han descifrado; parecen credenciales de aplicación cifradas/ofuscadas, no usuario/contraseña en claro. **No se reproducen sus valores.**
- `AuthCode` y `SerialNumber` son identificadores del dispositivo; se redactan.
- `LiveStatus`, `StreamLevel` y `StreamServerIPs` describen el estado de los streams; los dos servidores están a `0.0.0.0` en esta captura.
- El campo del servidor es `KeepAliveIntervel` (sic), con 120-132 s.

## 4. Corrección de atribución

La ficha anterior marcaba `6501 = access-alc` [probable] y `6510 = access-dss` [probable]. La captura muestra que **ambos puertos hablan `DssProtocol` y envían `Host: access-dss.secu100.net`**; `6501` no mostró un protocolo ALC distinto. Por tanto:

- `6501` y `6510` son nodos/endpoints del servicio DSS, o ALC reutiliza el protocolo DSS. **[probable]**
- La atribución `6501 = ALC` no queda respaldada por el payload observado. **[pendiente]** confirmar la función exacta de cada nodo.

## 5. Implicaciones

- El TLS de la cámara no autentica al servidor (`SSL_VERIFY_NONE`), así que el MITM es directo: no hace falta instalar una CA en la cámara.
- Una vez terminado el TLS, el protocolo es JSON legible; no hay una capa adicional de cifrado para los campos de control (`Area`, `DevicePort`, `StreamLevel`, etc.).
- `InfoUsr`/`InfoPwd` sí son blobs; su fuerza y esquema de cifrado quedan por analizar.
- La cámara envía su serial/AuthCode y el estado de sus streams a la nube; es telemetría/registro por defecto.
- El bloqueo de `8083` evitó que la comprobación de upgrade llegara al servidor real durante la captura.

## 6. Wireshark

`mitmproxy` generó un keylog temporal (`SSLKEYLOGFILE`) que permite descifrar el tramo **cámara ↔ proxy** en Wireshark. No se guarda en el Brain porque contiene secretos de sesión. Los flujos de `mitmproxy` y el addon JSON son la fuente principal para el análisis.

## 7. Limpieza

- Proxy, `tcpkill`, reglas `iptables`, `ip_forward` y archivos temporales de Kali retirados.
- Rutas temporales de la cámara eliminadas.
- Usuario temporal borrado; la cámara quedó solo con `admin`.
- La cámara se reinició y quedó en **`192.168.137.65`**; web original de 148.368 B, puertos 80/554/8899/34567 UP.
- No se tocó firmware ni se instaló ninguna actualización.

## 8. Límites

- No se capturó tráfico de la app Android ni del emparejamiento P2P.
- No se descifraron `InfoUsr`/`InfoPwd` ni se probaron credenciales.
- La captura es de la nube de la cámara; no de terceros.
- La IP de la cámara cambia tras los reinicios (`.9` → `.65`); las notas deben fecharse.

## 9. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-arquitectura-mitm-xm530|Arquitectura del MITM transparente]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530|Cámara: Internet, TLS y cloud]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-app-xmeye-xm530|XMEye: nube y app]]
- [[02-Asignaturas/tmic/recursos/2026-12-08-comportamiento-nube-app-xm530|Comportamiento de nube y app]]
- [[02-Asignaturas/tmic/recursos/2026-12-06-cloud-canal-trust-auditoria|Confianza del canal de nube]]
