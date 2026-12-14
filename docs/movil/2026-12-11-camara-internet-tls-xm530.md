---
type: recurso
sigla: TMIC
title: "TMIC · análisis · Cámara XM530: Internet, TLS y servicios cloud (desde dentro)"
status: verificado
updated: 2026-12-11
sources:
  - "PCAP local no publicado: Primera conexion.pcapng (resumen saneado en esta nota)"
  - "Sesión de diagnóstico en vivo 2026-12-11: 192.168.137.233, Sofia PID 466"
  - "Sofia (SHA-256 e3422c68a749352c15d93d8d619e9033224f6993eeff16b0ee6ed87dc6858d74), strings/estático"
  - "docs/movil/2026-12-11-nube-app-xmeye-xm530.md"
---

# Cámara XM530: Internet, TLS y servicios cloud

## 1. Resumen

La cámara tiene salida a Internet y mantiene **dos conexiones TLS de larga duración** desde `Sofia` (PID 466):

| Destino actual | Servicio | Evidencia |
|---|---|---|
| `access-alc.secu100.net[<ip-redactada>]:6501` | **access-alc.secu100.net** | DNS <dns-publico-cn>; fd 50 -> inode 1256 |
| `access-dss.secu100.net[<ip-dss-redactada>]:6510` | **access-dss.secu100.net** [probable] | `Host:access-dss.secu100.net` en heap; fd 53 -> inode 253 |

El TLS es **mbedTLS estático** dentro de `Sofia` (sin `libssl`): strings `ssl_read_record`, `x509parse`, `TLSv1.0/1.1/1.2`. No se ha descifrado el contenido; solo se ha identificado el transporte, los endpoints y el estado de los sockets.

## 2. PCAP: `Primera conexion.pcapng`

Ventana de **53,5 s**, cámara `192.168.137.65` (IP anterior; ahora `192.168.137.233`).

### 2.1 TLS observado

| Frame | Tiempo | Destino | SNI |
|---:|---:|---|---|
| 31 | 5,092 s | `caps.xmcsrv.net[<ip-redactada>]:443` | `caps.xmcsrv.net` |
| 59 | 5,625 s | `pub-cfg.secu100.net[<ip-redactada>]:8186` | `pub-cfg.secu100.net` |
| 78 | 5,875 s | `pub-cfg.secu100.net[<ip-redactada>]:8186` | `pub-cfg.secu100.net` |
| 97 | 6,119 s | `access-css.secu100.net[<ip-redactada>]:6615` | `access-css.secu100.net[<ip-redactada>]` (IP como SNI) |
| 114 | 6,355 s | `pub-cfg.secu100.net[<ip-redactada>]:8186` | `pub-cfg.secu100.net` |
| 133 | 6,590 s | `pub-cfg.secu100.net[<ip-redactada>]:8186` | `pub-cfg.secu100.net` |
| 150 | 6,831 s | `access-dss.secu100.net[<ip-agent-redactada>]:6510` | `desktop` |
| 160 | 6,877 s | `access-alc.secu100.net[<ip-redactada>]:6501` | `desktop` |
| 171 | 6,938 s | `pub-cfg.secu100.net[<ip-redactada>]:8186` | `pub-cfg.secu100.net` |

- **Cinco sesiones TLS a `pub-cfg.secu100.net:8186`** en ~1,3 s. Es el patrón de varias consultas de configuración al recuperar Internet.
- **`caps.xmcsrv.net:443`**: capacidades/registro del dispositivo.
- **`access-css.secu100.net[<ip-redactada>]:6615`**: puerto de la familia `access-css`; SNI con la IP.
- **`access-dss.secu100.net[<ip-agent-redactada>]:6510` y `access-alc.secu100.net[<ip-redactada>]:6501`**: SNI `desktop`; corresponden a DSS y ALC (mismos puertos que las conexiones actuales).
- No hay ICMP en la ventana (confirmado en el pcap).

### 2.2 DNS

| Frame | Consulta | Respuesta |
|---:|---|---|
| 24-25 | `pub-cfg.secu100.net` | `pub-cfg.secu100.net[<ip-redactada>]`, `pub-cfg.secu100.net[<ip-redactada>]`, `pub-cfg.secu100.net[<ip-redactada>]`, `pub-cfg.secu100.net[<ip-redactada>]`, `pub-cfg.secu100.net[<ip-redactada>]`, `secu100.net[<ip-hls-redactada>]`, `pub-cfg.secu100.net[<ip-redactada>]` |
| 26-27 | `caps.xmcsrv.net` | `caps.xmcsrv.net[<ip-redactada>]` |

Servidor DNS: `<dns-publico-cn>`.

### 2.3 UDP 8765

- La cámara envía datagramas de **12 B** desde puertos efímeros a `<ip-cloud-redactada>`, `<ip-cloud-redactada>` y `<ip-cloud-redactada>` en `:8765`.
- Recibe respuestas de **32/76 B**; el patrón continúa hasta ~34,57 s.
- Es señalización/mantenimiento de conexión (NAT/P2P/cloud), no un flujo de vídeo. La captura sola no permite asignar la función exacta. **[probable]**

## 3. Dentro de la cámara (sesión de diagnóstico)

Desde una sesión de diagnóstico con privilegios de administrador en la cámara (`192.168.137.233`) se inspeccionaron las conexiones activas del proceso `Sofia`.

### 3.1 Conexiones actuales de Sofia

```text
tcp 0 0 192.168.137.233:48616  access-dss.secu100.net[<ip-dss-redactada>]:6510  ESTABLISHED 466/Sofia
tcp 0 0 192.168.137.233:40206   access-alc.secu100.net[<ip-redactada>]:6501   ESTABLISHED 466/Sofia
tcp 0 0 192.168.137.233:34567   192.168.137.1:*     ESTABLISHED 466/Sofia
tcp 0 0 127.0.0.1:*             127.0.0.1:23000     TIME_WAIT
```

- Se mantienen estables en una ventana de 30 s (muestras cada 5 s).
- No hay sockets UDP conectados en el momento de la muestra; los UDP de `Sofia` son listeners (34569, 3702 y efímeros).

### 3.2 FDs e inodos

| FD | Inodo | Destino |
|---:|---:|---|
| 50 | 1256 | `access-alc.secu100.net[<ip-redactada>]:6501` |
| 53 | 253 | `access-dss.secu100.net[<ip-dss-redactada>]:6510` |

`/proc/net/tcp` confirma los dos sockets establecidos hacia los puertos `0x1965` (`6501`, inodo 1256) y `0x196E` (`6510`, inodo 253) con direcciones públicas remotas redactadas.

### 3.3 TLS

- `Sofia` no carga `libssl`/`libcrypto`; el TLS está **estático** en el binario.
- Strings: `ssl_read_record`, `SSLv3 client has no certificate`, `TLSv1 client has no certificate`, `x509parse`, `TLSv1.2`.
- Por tanto, es **mbedTLS** (o derivado) en el propio `Sofia`; no hay un daemon TLS separado.

### 3.4 Memoria y hostnames

En el heap de `Sofia` aparecen, entre otros:

- `Host:access-dss.secu100.net`
- `access-alc.secu100.net`
- `access-pms.secu100.net`
- `access-rps.secu100.net`
- `access-tps.secu100.net`
- `pub-cfg.secu100.net`
- `pub-tcs.secu100.net`
- `upgrade.secu100.net`
- `mac.secu100.net`
- `members.3322.org`, `members.dyndns.org` (DDNS deshabilitado)

El string `POST / HTTP/1.1\r\nHost:%s...` con `access-dss.secu100.net` corresponde al **keepalive HTTP sobre TLS** del servicio DSS. Es la evidencia más fuerte de que `:6510` es DSS.

## 4. Atribución de endpoints

| Endpoint | Puerto | Evidencia | Estado |
|---|---:|---|---|
| `pub-cfg.secu100.net` | 8186 | SNI en 5 sesiones TLS; DNS | **[verificado]** |
| `caps.xmcsrv.net` | 443 | SNI; DNS | **[verificado]** |
| `access-alc.secu100.net` | 6501 | DNS access-alc.secu100.net[<ip-redactada>]; fd 50; string ALC | **[verificado]** |
| `access-dss.secu100.net` | 6510 | `Host:access-dss` en heap; fd 53; puerto 6510 en pcap | **[probable]** |
| `access-css` | 6615 | puerto de la familia; SNI IP access-css.secu100.net[<ip-redactada>] | **[probable]** |
| UDP 8765 | 8765 | señalización a 3 IPs; 12 B out/32-76 B in | **[probable]** |

`access-dss.secu100.net` no resuelve hoy en DNS público (NXDOMAIN); la cámara puede usar una IP cacheada/hardcodeada o un dominio interno. `access-cfs` tampoco resuelve; el resto sí.

## 5. Implicaciones

- **No hay HTTP en claro** en las conexiones observadas: el login/capacidades/config van por TLS. El pcap no muestra credenciales en claro.
- **Dependencia de cloud:** la cámara mantiene ALC/DSS abiertos de forma persistente; `pub-cfg` se consulta al arrancar/recuperar red; `caps` registra capacidades; UDP 8765 parece mantenimiento P2P/NAT.
- **SNI `desktop`:** los servicios 6501/6510 no usan su hostname real como SNI; el hostname va en la capa HTTP (`Host:access-dss`/ALC). Esto reduce la información que un observador pasivo obtiene del SNI.
- **mbedTLS estático:** no se puede usar `SSLKEYLOGFILE` ni un `libssl` externo para descifrar; haría falta instrumentar `Sofia` (GDB/hook) o extraer claves de memoria.
- **DNS <dns-publico-cn>:** la cámara usa DNS público chino; no hay DoH/DoT visible.

## 6. Limitaciones

- No se descifró el contenido TLS; las peticiones/respuestas exactas siguen siendo **[hipótesis]**.
- El pcap es de la IP anterior `.65`; las conexiones actuales usan IPs distintas (`.233`) y endpoints AWS diferentes, aunque los puertos/servicios coinciden.
- No se capturó un ClientHello actual desde la cámara; el SNI actual no se ha leído. La atribución 6510=DSS se basa en el `Host` de memoria y el puerto del pcap.
- UDP 8765 no se ha identificado funcionalmente; solo por patrón y puertos.
- No se probó `deviceSuperPassword` ni el emparejamiento P2P real (la cuenta de testing no tiene dispositivos).

## 7. Comprobación interna

En una consola local de diagnóstico sobre la cámara:

```sh
/bin/busybox netstat -tunp
/bin/busybox ls -l /proc/466/fd | /bin/busybox grep socket
/bin/busybox cat /proc/net/tcp
```

## 8. Limpieza

- Los binarios auxiliares en `/tmp` son temporales y desaparecen al reiniciar.
- Las cuentas temporales de laboratorio se retiraron dejando únicamente `admin`.
- No se dejó ninguna regla de firewall ni listener permanente.

## 9. Referencias

- `docs/movil/2026-12-11-nube-dss-plano-xm530.md`
- `docs/movil/2026-12-11-nube-app-xmeye-xm530.md`
- `docs/firmware/2026-12-10-triage-binarios-xm530.md`
