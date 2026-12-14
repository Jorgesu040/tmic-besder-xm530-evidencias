---
type: recurso
sigla: TMIC
title: "TMIC · análisis · Arquitectura del MITM transparente de la XM530"
status: verificado
updated: 2026-12-11
sources:
  - "Sesión 2026-12-11: cámara 192.168.137.9 (después .65), Kali 192.168.137.248, Windows 192.168.137.1"
  - "02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530.md"
---

# Arquitectura del MITM transparente de la XM530

> Variante final 2026-12-12: el adaptador USB Ethernet se pasó a Kali como `eth3`; Kali es gateway/DHCP de la cámara y no se usan rutas `/1`. Ver [[02-Asignaturas/tmic/recursos/2026-12-12-montaje-passthrough-kali-xm530|Montaje con passthrough]].

## 1. Idea en una frase

En vez de engañar a la cámara con ARP para que mande el tráfico al atacante, **se le cambia la ruta**: la cámara sigue usando su LAN normal, pero todo lo que va a Internet sale por Kali. Kali hace de router, redirige los puertos de nube a `mitmproxy`, termina el TLS y reenvía al servidor real.

## 2. Diagrama

```text
                         ┌──────────────────────────────────┐
                         │ Internet / nube XM               │
                         │ access-dss.secu100.net[<ip-dss-redactada>]:6501 (DSS)         │
                         │ access-dss.secu100.net[<ip-agent-redactada>]:6510   (DSS/agente)  │
                         └───────────────▲──────────────────┘
                                         │ TLS 2: proxy → nube
                                         │
┌────────────────────┐   Ethernet 5     ┌┴─────────────────────────────────┐
│ Cámara XM530       │   (misma L2)     │ Kali Linux                       │
│ CAM .9 (hoy .65)   │◄────────────────►│ eth2 192.168.137.248/24          │
│                    │                  │                                  │
│ rutas temporales:  │                  │ iptables -t nat PREROUTING       │
│ 0.0.0.0/1   → .248 │                  │   REDIRECT 443,8186,6501,6510,   │
│ 128.0.0.0/1 → .248 │                  │   6615,5150 → 127.0.0.1:8080     │
│ 192.168.137.0/24   │                  │              │                   │
│   → directo        │                  │              ▼                   │
└─────────┬──────────┘                  │  ┌────────────────────────────┐  │
          │                             │  │ mitmproxy :8080            │  │
          │ LAN local                   │  │ modo transparente          │  │
          │ (web, RTSP, DVRIP)          │  │ termina TLS de la cámara   │  │
          ▼                             │  │ HTTP/JSON en claro         │  │
┌────────────────────┐                  │  │ addon JSON + keylog        │  │
│ Windows .1         │                  │  └─────────────┬──────────────┘  │
│ Ethernet 5 / ICS   │                  │                │ TLS 1: cámara→proxy
└────────────────────┘                  │                ▼                 │
                                        │  eth0 10.0.2.15/24 (NAT)        │
                                        └────────────────┬─────────────────┘
                                                         │
                                                    Internet
```

La cámara conserva la LAN `192.168.137.0/24` directa: puede hablar con Windows `.1` y con Kali `.248` sin pasar por el proxy. Solo las rutas `/1` mandan el tráfico de Internet a Kali.

### 2.1 Versión Mermaid

```mermaid
flowchart LR
  subgraph LAN["Ethernet 5 · 192.168.137.0/24"]
    CAM["Cámara XM530<br/>192.168.137.9 (hoy .65)"]
    KALI_ETH2["Kali eth2<br/>192.168.137.248/24"]
    WIN["Windows .1<br/>Ethernet 5 / ICS"]
  end

  subgraph KALI["Kali Linux"]
    IPT["iptables NAT PREROUTING<br/>REDIRECT 443,8186,6501,6510,6615,5150<br/>a 127.0.0.1:8080"]
    MITM["mitmproxy :8080<br/>modo transparente<br/>TLS 1 termina aquí + addon JSON"]
    ETH0["eth0 10.0.2.15/24<br/>NAT"]
    IPT -->|"REDIRECT"| MITM
    MITM --> ETH0
  end

  CLOUD["Nube XM<br/>access-dss.secu100.net[<ip-dss-redactada>]:6501<br/>access-dss.secu100.net[<ip-agent-redactada>]:6510"]
  NET["Internet"]
  LOG["Logs JSON<br/>keylog para Wireshark"]

  CAM -->|"rutas 0.0.0.0/1 y 128.0.0.0/1 vía .248"| KALI_ETH2
  CAM -.->|"LAN local: web, RTSP, DVRIP"| WIN
  KALI_ETH2 -->|"tráfico de Internet"| IPT
  MITM -->|"TLS 2: reorigina"| CLOUD
  MITM -.->|"HTTP/JSON en claro"| LOG
  ETH0 -->|"NAT"| NET
  NET --- CLOUD
```

```mermaid
sequenceDiagram
  participant C as Cámara XM530
  participant K as Kali iptables
  participant M as mitmproxy 8080
  participant S as Nube XM

  C->>K: SYN a access-dss.secu100.net[<ip-dss-redactada>]:6501
  K->>M: REDIRECT a :8080
  M-->>C: TLS 1 (certificado propio)
  C->>M: POST / HTTP/1.1 (JSON)
  M->>S: TLS 2 + POST /
  S-->>M: 200 OK (JSON)
  M-->>C: 200 OK
  Note over M: addon JSON + keylog
```

Cómo leerlo:

- Flechas continuas: recorrido del paquete.
- Flechas discontinuas: tráfico local o información que se genera.
- La cámara **cree** hablar con la nube; en realidad termina el TLS en `mitmproxy`.
- Hay dos TLS: cámara↔proxy y proxy↔nube. El keylog descifra el primero en Wireshark.

## 3. Si solo has hecho ARP spoofing

| | ARP spoofing | Este montaje |
|---|---|---|
| Cómo desvías el tráfico | Mientes diciendo “la puerta de enlace soy yo” | Cambias la ruta: “Internet sale por Kali” |
| Capa | L2, MAC | L3, IP/ruta |
| Quién es el siguiente salto | Tu MAC | IP de Kali (`192.168.137.248`) |
| Forwarding/NAT | También hace falta | También hace falta |
| Estabilidad | Depende del veneno ARP y de ambos sentidos | Determinista mientras exista la ruta |
| Alcance | Toda la LAN o víctimas concretas | Solo la cámara y solo Internet |

En los dos casos el paquete acaba en tu máquina; la diferencia es **cómo convences a la víctima** para que te lo entregue.

## 4. Direcciones y roles

| Elemento | Dirección | Rol |
|---|---|---|
| Cámara | `192.168.137.9` durante la captura; ahora `.65` | Víctima; su tráfico de Internet va a Kali |
| Kali `eth2` | `192.168.137.248/24` | Puerta de enlace temporal de la cámara |
| Kali `eth0` | `10.0.2.15/24` (NAT de VirtualBox) | Salida a Internet |
| Windows `eth5` | `192.168.137.1/24` | LAN local, ICS y gestión |
| `mitmproxy` | `0.0.0.0:8080` | Termina TLS, parsea HTTP/JSON, reenvía |
| Nube DSS | `access-dss.secu100.net[<ip-dss-redactada>]:6501`, `access-dss.secu100.net[<ip-agent-redactada>]:6510` | Destinos reales del proxy |

## 5. Flujo de un paquete

1. La cámara quiere hablar con `access-dss.secu100.net[<ip-dss-redactada>]:6501`.
2. Su tabla de rutas dice que `0.0.0.0/1` sale por `192.168.137.248` (Kali).
3. La cámara envía la trama a la MAC de Kali.
4. Kali la recibe por `eth2`; `iptables` ve el puerto `6501` y hace `REDIRECT` al puerto local `8080`.
5. `mitmproxy` acepta el TLS de la cámara, lo termina y obtiene el `POST / HTTP/1.1` con el JSON.
6. `mitmproxy` abre un **segundo TLS** hacia `access-dss.secu100.net[<ip-dss-redactada>]:6501`, reenvía el JSON y recibe la respuesta.
7. La respuesta vuelve a la cámara por la misma conexión.
8. El addon escribe el JSON en claro; el keylog permite que Wireshark descifre el tramo cámara↔proxy.

## 6. Montaje paso a paso

### 6.1 Kali en la misma L2

- NIC puenteada a la interfaz de la cámara (Ethernet 5).
- IP `192.168.137.248/24`.
- Salida a Internet por `eth0` (NAT) o por la Wi-Fi.

### 6.2 Forwarding y NAT

```bash
sudo sysctl -w net.ipv4.ip_forward=1
sudo iptables -t nat -A POSTROUTING -s 192.168.137.0/24 -j MASQUERADE
sudo iptables -A FORWARD -s 192.168.137.0/24 -j ACCEPT
sudo iptables -A FORWARD -d 192.168.137.0/24 -j ACCEPT
```

Sin `ip_forward` y NAT, la cámara se queda sin Internet en cuanto le cambias la ruta.

### 6.3 Redirección al proxy

```bash
sudo iptables -t nat -A PREROUTING -i eth2 -s 192.168.137.9 \
  -p tcp -m multiport --dports 443,8186,6501,6510,6615,5150 \
  -j REDIRECT --to-ports 8080
```

`REDIRECT` cambia el puerto de destino a `8080`, pero el kernel guarda el destino original. `mitmproxy` lo recupera con `SO_ORIGINAL_DST` y sabe a qué servidor real conectarse.

### 6.4 Bloquear upgrade

```bash
sudo iptables -A FORWARD -s 192.168.137.9 -p tcp --dport 8083 -j REJECT
```

La cámara tiene `AutoUpgradeImp=0` ahora, pero el puerto `8083` es el de upgrade y no conviene dejar que llegue al servidor real durante una captura.

### 6.5 Proxy transparente

```bash
mitmdump --mode transparent --listen-port 8080 \
  --set ssl_insecure=true \
  -s /tmp/addon.py -w /tmp/flows.mitm
```

- `--mode transparent`: acepta el tráfico redirigido.
- `ssl_insecure=true`: no valida el certificado del servidor real.
- La cámara no valida el certificado de `mitmproxy`, así que acepta su CA autofirmada.
- `addon.py` escribe método, URL, cabeceras y cuerpo en JSON.
- `SSLKEYLOGFILE` permite descifrar el tramo cámara↔proxy en Wireshark.

### 6.6 Rutas en la cámara

Con un usuario temporal y root en la cámara:

```bash
route add -net 0.0.0.0 netmask 128.0.0.0 gw 192.168.137.248
route add -net 128.0.0.0 netmask 128.0.0.0 gw 192.168.137.248
```

Son dos rutas `/1` que cubren todo Internet sin tocar la LAN local. Al reiniciar se pierden; también se pueden borrar con `route del`.

### 6.7 Forzar reconexión

Las conexiones TLS que ya estaban abiertas siguen usando la ruta antigua. Hay que cerrarlas para que la cámara negocie de nuevo:

```bash
sudo tcpkill -i eth2 -9 "host 192.168.137.9 and port 6501"
```

También se puede hacer con `gdbserver` y `shutdown(fd)`, pero `tcpkill` es más rápido para este caso.

## 7. Por qué el TLS no es un obstáculo

La cámara fija `SSL_VERIFY_NONE`: no comprueba el certificado del servidor. `mitmproxy` presenta su propio certificado y la cámara lo acepta. Después, el proxy abre una conexión TLS normal al servidor real. Es un **MITM de TLS con terminación**, no un simple sniffer.

## 8. Errores típicos

- **UFW bloquea el 8080**: el `REDIRECT` llega, pero el `INPUT` lo tira. Hay que permitir el puerto o insertar una regla `INPUT` para la cámara.
- **UFW bloquea el forwarding**: aunque haya `FORWARD ACCEPT`, las cadenas de UFW pueden rechazar antes. Insertar las reglas al principio o usar `ufw route allow`.
- **No fuerzas la reconexión**: las conexiones ya establecidas siguen por la puerta de enlace antigua; hay que cerrarlas.
- **Cambias la ruta y no hay NAT**: la cámara pierde Internet.
- **Olvidas el 8083**: la cámara puede intentar actualizarse.
- **La IP de la cámara cambia tras reiniciar**: las reglas y rutas hay que actualizarlas.

## 9. Limpieza

1. Borrar las rutas `/1` de la cámara.
2. Parar `mitmdump` y `tcpkill`.
3. Borrar las reglas `iptables` añadidas y poner `ip_forward=0`.
4. Borrar el usuario temporal y los ficheros de `/tmp`.
5. Verificar que la cámara vuelve a salir por `.1` y que solo queda `admin`.

## 10. Glosario mínimo

- **Puerta de enlace**: IP a la que se envía el tráfico que no es de la LAN.
- **Ruta**: regla “para esta red, sal por esta IP”.
- **NAT**: reescribe la IP de origen para que la respuesta vuelva.
- **REDIRECT**: regla de `iptables` que manda un puerto a un proxy local.
- **Proxy transparente**: el cliente no configura proxy; el kernel redirige el tráfico.
- **SO_ORIGINAL_DST**: forma de recuperar el destino original después del `REDIRECT`.
- **TLS termination**: el proxy termina el cifrado, lee el contenido y abre otro TLS hacia el servidor.

## 11. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530|Protocolo DSS capturado en claro]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530|Cámara: Internet, TLS y cloud]]
- [[02-Asignaturas/tmic/recursos/2026-12-08-comportamiento-nube-app-xm530|Comportamiento de nube y app]]
