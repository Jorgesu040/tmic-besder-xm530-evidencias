---
type: recurso
sigla: TMIC
title: "TMIC · medición · Exposición XM530/Xiongmai en Shodan (pasiva)"
status: verificado
updated: 2026-12-11
sources:
  - "Shodan Search público, consultas 2026-12-11 (solo páginas de resultados agregados)"
  - "docs/firmware/2026-12-10-triage-binarios-xm530.md"
---

# Exposición XM530/Xiongmai en Shodan

## 1. Método y línea roja

- **Solo lectura del índice**: se consultaron páginas de resultados de `shodan.io/search` y sus facetas agregadas. No se abrió ninguna página `/host/<IP>`, no se envió tráfico a dispositivos de terceros y no se usaron credenciales.
- Fecha de consulta: **2026-12-11**.
- Las consultas con filtros (`port:`, `country:`) exigen cuenta; sin login solo se pudieron usar cadenas entrecomilladas y leer las facetas que Shodan muestra en la página pública.
- Los recuentos son **agregados y aproximados**. Shodan mezcla cámaras, DVR, honeypots y servicios que comparten banner; no son “unidades XM530 vulnerables”.

## 2. Consultas y recuentos

| Consulta | Total | Lectura |
|---|---:|---|
| `"H264DVR 1.0"` | **81.967** | banner RTSP de la familia Xiongmai/OEM; no es exclusivo de XM530 |
| `H264DVR` | **81.976** | casi idéntico; el entrecomillado exacto aporta 9 |
| `"hsoap/2.8"` | **135** | servidor gSOAP/ONVIF; genérico, no solo Xiongmai |
| `"XM530_55X20-WG_8M"` | **0** | el modelo exacto no está indexado como texto |
| `"NewActive.exe"` | **0** | el OCX de la UI no aparece en el índice |
| `XM530` | **1** | falso positivo (`X-Amz-Cf-Id`), no un dispositivo |
| `XMEye` | **3** | falsos positivos por subcadenas en claves SSH/base64 |
| `"V5.00.R02"` | **0** | la versión de firmware no está indexada |

> **Deriva temporal:** la medición anterior daba 81.886 para `"H264DVR 1.0"`; la de 01:18–01:45 UTC da **81.967** (+81, ~0,1 %). Citar siempre con fecha y hora. `XM530`/`XMEye` no son selectores válidos: los hits son subcadenas de identificadores aleatorios, no cámaras.

## 3. Facetas de `"H264DVR 1.0"`

### 3.1 Países

| País | Hosts |
|---|---:|
| China (CN) | 46.046 |
| Irán (IR) | 8.172 |
| Taiwán (TW) | 6.366 |
| Estados Unidos (US) | 3.804 |
| Vietnam (VN) | 3.137 |

### 3.2 Puertos

| Puerto | Hosts |
|---|---:|
| 554 (RTSP) | 50.338 |
| 987 (HTTP/RTSP tunnel) | 23.595 |
| 8554 (RTSP alternativo) | 281 |
| 10554 | 73 |
| 8081 | 14 |

### 3.3 Organizaciones

| Organización | Hosts |
|---|---:|
| Aliyun Computing Co., LTD | 34.365 |
| Aliyun Computing Co.LTD | 9.607 |
| Chunghwa Telecom | 3.406 |
| Linode | 2.305 |
| Mobin Net | 1.269 |

La concentración en Aliyun y en China/Irán sugiere una mezcla de ISPs, VPS y reventa de cámaras OEM; no permite atribuir modelo ni firmware.

## 3bis. Consulta `NETSurveillance WEB` (2026-12-11)

La unidad propia tiene exactamente:

```html
<title>NETSurveillance WEB</title>
```

en `/index.htm` (148.368 B en bruto, 146.922 caracteres decodificados). Los headers HTTP son solo `Content-type: text/html` y `Expires: 0`; **no** incluyen `Server: H264DVR 1.0` (ese banner es del RTSP, no del HTTP).

Consultas pasivas probadas:

| Consulta | Resultado |
|---|---|
| `"NETSurveillance WEB"` (texto libre) | **92** hosts |
| `"NETSurveillance"` (texto libre) | **101** hosts |
| `"NETSurveillance WEB" "H264DVR"` (texto libre) | **0** |
| `"NETSurveillance WEB" "H264DVR 1.0"` (texto libre) | **0** |
| `port:80 http.title:"NETSurveillance WEB"` | **requiere login** (“Please log in to use search filters”) |
| `port:80 http.title:"NETSurveillance WEB" "H264DVR"` | **requiere login** |

Facetas de `"NETSurveillance WEB"`: Japón 23, Corea 18, Tailandia 11, Rumanía 10, Vietnam 5; puertos 50000 (27), 5984 (13), 14265 (12), 8500 (6), 5172 (5); organizaciones IIJ 14, RCS&RDS 10, SK Broadband 10, Korea Telecom 8, AWN 6. De los 92, **44** contienen además `uc-httpd`.

**Interpretación:** los 92 resultados de texto libre son en su mayoría `uc-httpd 1.0.0` en puertos 50000/5984/14265, una UI distinta de la XM530; no son evidencia de esta cámara. El `0` de `"NETSurveillance WEB" "H264DVR"` **no** significa que no haya solape: Shodan separa el título HTTP del banner RTSP, y **ningún registro indexado contiene ambos campos**; la consulta combinada produce un **falso cero**. La consulta correcta es `port:80 http.title:"NETSurveillance WEB"` (y, si se quiere cruzar, `port:80 http.title:"NETSurveillance WEB" "H264DVR"`), ambas con login/API. El título `NETSurveillance WEB` es compartido por muchas interfaces Xiongmai/DVR; úsalo como fingerprint de UI, no como modelo.

El catálogo completo de consultas, con la tabla de sustitución y los estados “login requerido / límite de uso / 0 real”, está en `2026-12-11-shodan-queries-xm530.md`.

## 4. Facetas de `"hsoap/2.8"`

| País | Hosts |
|---|---:|
| Reino Unido (GB) | 69 |
| Estados Unidos (US) | 25 |
| Israel (IL) | 6 |
| Canadá (CA) | 5 |
| Irlanda (IE) | 5 |

| Puerto | Hosts |
|---|---:|
| 9090 | 89 |
| 8000 | 10 |
| 8080 | 6 |
| 10001 | 5 |
| 8086 | 4 |

`hsoap/2.8` es el servidor gSOAP que también responde en la XM530 (`:8899`), pero el puerto 9090 es típico de otras cámaras/ONVIF; el banner por sí solo no identifica Xiongmai.

## 5. Interpretación

1. **`H264DVR 1.0` es un banner compartido**: lo usan DVR/cámaras Xiongmai y muchos OEM. Los 81.967 hosts son una **cota superior de la familia**, no 81.967 XM530.
2. **La mayoría expone RTSP (554) o el túnel HTTP (987)**: es la superficie donde se observaron caídas ante cabeceras RTSP sobredimensionadas (`CSeq`/URI) y hallazgos previos a la autenticación (`[detalle retenido hasta divulgación responsable]`). La exposición es real, pero la vulnerabilidad exacta por unidad no se puede confirmar pasivamente.
3. **El modelo/firmware no está en el banner**: `XM530_55X20-WG_8M` y `V5.00.R02` dan 0. Sin `product:`/`version:` (requiere login/API) no se puede segmentar por build.
4. **`hsoap/2.8` es minoritario (135)**: el fingerprint ONVIF de esta familia no es el dominante; la superficie ONVIF sin auth (incluido `StartFirmwareUpgrade`) queda limitada a las unidades que expongan 8899/9090.
5. **Honeypots**: algunas entradas de `H264DVR 1.0` están etiquetadas `honeypot`; los recuentos incluyen señuelos y servicios no-cámara.

## 6. Párrafo de impacto para el CVE

> Una consulta pasiva a Shodan (2026-12-11, 01:18–01:45 UTC) devuelve **81.967 hosts** con el banner RTSP `Server: H264DVR 1.0`, de los cuales **50.338** exponen el puerto 554 y **23.595** el 987; la población se concentra en China (46.046), Irán (8.172), Taiwán (6.366), Estados Unidos (3.804) y Vietnam (3.137), con una fuerte presencia de Aliyun (34.365 + 9.607). Este banner es compartido por cámaras y DVR Xiongmai y por varios OEM, por lo que **no es un recuento de XM530**: es una cota superior de la familia que expone la misma superficie RTSP analizada en la unidad propia (`[detalle de hallazgos no publicados retenido hasta divulgación responsable]`). La consulta `"hsoap/2.8"` añade 135 hosts con el servidor gSOAP/ONVIF, pero el modelo y el firmware no aparecen en el banner. La consulta combinada `"NETSurveillance WEB" "H264DVR"` da **0**, pero es un **falso cero**: Shodan separa el título HTTP del banner RTSP y ningún registro contiene ambos; la consulta real requiere `http.title:` + `port:80` y login/API. La afectación exacta por unidad requeriría verificación activa, que **no se ha realizado**. El dato debe presentarse como **exposición de la familia/superficie**, no como número de dispositivos vulnerables.

## 7. Limitaciones y siguientes pasos

- Sin API key de Shodan no se pueden usar `port:`, `country:`, `product:` ni `version:`; los recuentos por país/puerto son facetas de la página pública, no consultas independientes.
- Para una medición más fina: API de Shodan con `facets` y `product:"XM530"` de forma exclusivamente agregada y pasiva.
- No se debe inferir “81.967 cámaras vulnerables”; el informe debe citar el fingerprint y la limitación.
- Línea roja mantenida: **cero** peticiones a hosts de terceros.
- Catálogo detallado de consultas y tabla de sustitución: `2026-12-11-shodan-queries-xm530.md`.

## 8. Referencias

- Shodan: <https://www.shodan.io/search?query=%22H264DVR+1.0%22>
- Shodan: <https://www.shodan.io/search?query=%22hsoap%2F2.8%22>
- `docs/shodan/2026-12-11-shodan-queries-xm530.md`
- `docs/firmware/2026-12-10-triage-binarios-xm530.md`
