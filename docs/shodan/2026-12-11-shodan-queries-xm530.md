---
type: recurso
sigla: TMIC
title: "TMIC · medición · Catálogo de consultas Shodan para XM530/Xiongmai"
status: verificado
updated: 2026-12-11
sources:
  - "Shodan Search público (shodan.io/search), consultas 2026-12-11, 01:18–01:45 UTC"
  - "02-Asignaturas/tmic/recursos/2026-12-11-exposicion-shodan-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-10-triage-binarios-xm530.md"
---

# Catálogo de consultas Shodan — XM530 / Xiongmai

## 1. Objeto y línea roja

- **Objeto**: convertir los fingerprints del informe de exposición en un catálogo de consultas reproducible, probar cuáles admite la búsqueda pública sin login y dejar el resto listas para API o plan de pago.
- **Solo lectura del índice**: se leyeron páginas de resultados agregados (`/search`) y sus facetas. **No** se abrió ninguna `/host/<IP>`, **no** se envió tráfico a dispositivos de terceros y **no** se usaron credenciales. [verificado]
- **No** se accedió a la cámara del alumno ni a `10.0.0.39`. [verificado]
- Fecha y hora de las consultas: **2026-12-11, 01:18–01:45 UTC**. [verificado]

> Nota de alcance: este documento **no** sustituye al informe principal; solo aporta el catálogo y la evidencia de qué se puede medir sin cuenta.

## 2. Método y qué permite el acceso anónimo

| Capacidad | Sin login | Evidencia |
|---|---|---|
| Frase entrecomillada (`"texto"`) | Sí | devuelve *Total Results* + facetas |
| Varias frases (AND implícito) | Sí | `"NETSurveillance WEB" "uc-httpd"` → 44 |
| Texto libre sin comillas | Sí | `34567` → 815 |
| `port:` | **No** | *Please log in to use search filters* |
| `http.title:` | **No** | *Please log in to use search filters* |
| `country:`, `org:`, `product:`, `os:` | **No** | mismo error |
| Facetas de una búsqueda válida | Sí (top 5) | se leen como agregado |
| Volumen de consultas | **Límite bajo** | *Search usage limit reached* tras ~12 búsquedas |

[verificado] Los cuatro estados de respuesta son distinguibles y hay que registrarlos por separado:

1. **Recuento** → la consulta se ejecutó.
2. **`No results found`** → la consulta se ejecutó y devolvió 0 (dato real, no un error).
3. **`Please log in to use search filters`** → la consulta **no** se ejecutó; no se puede interpretar como 0.
4. **`Search usage limit reached`** → tampoco es un 0; es ausencia de medición.

Confundir (3) o (4) con (2) es el error metodológico más fácil de cometer en este trabajo.

## 3. Catálogo de consultas

### 3.1 Fingerprint web (UI Xiongmai)

| ID | Consulta | Estado sin login | Recuento | Etiqueta |
|---|---|---|---:|---|
| W1 | `port:80 http.title:"NETSurveillance WEB"` | **error de login** | — | [verificado] |
| W2 | `http.title:"NETSurveillance WEB"` | **error de login** | — | [verificado] |
| W3 | `"NETSurveillance WEB"` | ejecutada | **92** | [verificado] |
| W4 | `"NETSurveillance WEB" "uc-httpd"` | ejecutada | **44** | [verificado] |
| W5 | `"NETSurveillance WEB" "H264DVR"` | ejecutada | **0** | [verificado] |
| W6 | `"NETSurveillance WEB" "H264DVR 1.0"` | ejecutada | **0** | [verificado] |
| W7 | `"uc-httpd 1.0.0"` | no probada (límite) | — | [pendiente] |
| W8 | `NETSurveillance` (sin comillas) | **límite de uso** | — | [verificado] |

`W1` y `W2` son las consultas “canónicas” del producto y **no se pueden medir sin cuenta**. `W3` es el mejor sustituto anónimo, pero no es equivalente (ver §5, punto 2).

### 3.2 Fingerprint RTSP

| ID | Consulta | Estado sin login | Recuento | Etiqueta |
|---|---|---|---:|---|
| R1 | `"H264DVR 1.0"` | ejecutada | **81.967** | [verificado] |
| R2 | `"H264DVR"` | ejecutada | **81.976** | [verificado] |
| R3 | `"Server: H264DVR 1.0"` | **error de login** | — | [verificado] |
| R4 | `port:554 "H264DVR 1.0"` | **error de login** (deducido) | — | [probable] |
| R5 | `port:987 "H264DVR 1.0"` | **error de login** (deducido) | — | [probable] |
| R6 | `port:554,987 "H264DVR 1.0"` | **error de login** (deducido) | — | [probable] |

`R3` falla porque `Server:` se interpreta como nombre de filtro aunque esté dentro de comillas. [probable] `R1` ya captura el banner, así que `R3` es innecesaria: no aporta y además no es ejecutable sin cuenta.

`R4`–`R6` **no se ejecutaron**: se deducen del error observado en `port:8899` (O3) y en `port:80 http.title:` (W1), que confirman que cualquier `port:` exige cuenta. No deben citarse como mediciones. [probable]

### 3.3 ONVIF / gSOAP

| ID | Consulta | Estado sin login | Recuento | Etiqueta |
|---|---|---|---:|---|
| O1 | `"hsoap/2.8"` | ejecutada | **135** | [verificado] |
| O2 | `port:8899 "hsoap/2.8"` | **error de login** (deducido) | — | [probable] |
| O3 | `port:8899` | **error de login** | — | [verificado] |

### 3.4 Modelo, firmware y artefactos del firmware

| ID | Consulta | Estado sin login | Recuento | Etiqueta |
|---|---|---|---:|---|
| M1 | `XM530` | ejecutada | **1** (falso positivo) | [verificado] |
| M2 | `"XM530"` | ejecutada | **1** (el mismo falso positivo) | [verificado] |
| M3 | `"XM530_55X20-WG_8M"` | ejecutada | **0** | [verificado] |
| M4 | `"XMEye"` | ejecutada | **3** (todos ruido) | [verificado] |
| M5 | `"V5.00.R02"` | ejecutada | **0** | [verificado] |
| M6 | `"NewActive.exe"` | no reprobada (límite) | 0 según medición previa | [probable] |
| M7 | `"web.cab"` | ejecutada | **8** (todos ruido) | [verificado] |

### 3.5 Puertos por texto libre (lo que NO hay que hacer)

| ID | Consulta | Estado sin login | Recuento | Lectura |
|---|---|---|---:|---|
| P1 | `34567` | ejecutada | **815** | números de `Content-Length` y de `x-ws-request-id`; **no** es DVRIP |
| P2 | `8899` | ejecutada | **83.879** | `Location: http://IP:8899/login.asp` de routers coreanos; **no** es el puerto ONVIF |

[verificado] El texto libre de un número **no** busca en el campo puerto: busca la cadena en cualquier cabecera o cuerpo. `P2` está dominado por Korea Telecom (78.093 de 83.879) y por `GoAhead-Webs` (11.305), que son redirecciones de router, no cámaras.

### 3.6 Combinaciones con `XM530` / `XMEye` / versión

| ID | Consulta | Estado | Recuento | Etiqueta |
|---|---|---|---:|---|
| C1 | `"H264DVR 1.0" "XM530"` | no ejecutada (límite) | 0 esperado | [hipótesis] |
| C2 | `"H264DVR 1.0" "XMEye"` | no ejecutada (límite) | 0 esperado | [hipótesis] |
| C3 | `"NETSurveillance WEB" "V5.00.R02"` | no ejecutada (límite) | 0 esperado | [hipótesis] |
| C4 | `"NETSurveillance WEB" "web.cab"` | no ejecutada (límite) | 0 esperado | [hipótesis] |
| C5 | `"NETSurveillance WEB" "NewActive.exe"` | no ejecutada (límite) | 0 esperado | [hipótesis] |

C1–C5 se deducen de M3/M5/M6/M7: si el término suelto ya da 0 (o solo ruido), la intersección no puede subir. **No deben citarse como mediciones**; son expectativas.

## 4. Recuentos y facetas obtenidos

### 4.1 `"H264DVR 1.0"` — 81.967

| País | Hosts | | Puerto | Hosts |
|---|---:|---|---|---:|
| China (CN) | 46.046 | | 554 (RTSP) | 50.338 |
| Irán (IR) | 8.172 | | 987 (túnel HTTP) | 23.595 |
| Taiwán (TW) | 6.366 | | 8554 | 281 |
| Estados Unidos (US) | 3.804 | | 10554 | 73 |
| Vietnam (VN) | 3.137 | | 8081 | 14 |

| Organización | Hosts |
|---|---:|
| Aliyun Computing Co., LTD | 34.365 |
| Aliyun Computing Co.LTD | 9.607 |
| Chunghwa Telecom | 3.406 |
| Linode | 2.305 |
| Mobin Net | 1.269 |

**Productos (facetas)**: Ivanti EPMM 48, Sophos SSL VPN 40, Portainer 3, Jupyter 2, ASUS AiCloud 1.
**SO**: Linux 5.869, Linux 3.x 4.057, Linux 2.6.x 80.

[verificado] El facetado de producto asigna Ivanti EPMM y Sophos SSL VPN a hosts que contienen la cadena `H264DVR 1.0`. [probable] Eso indica que la consulta alcanza páginas que *hablan de* cámaras (informes, writeups), no solo banners de cámara.

### 4.2 `"NETSurveillance WEB"` — 92

| País | Hosts | | Puerto | Hosts |
|---|---:|---|---|---:|
| Japón (JP) | 23 | | 50000 | 27 |
| Corea (KR) | 18 | | 5984 | 13 |
| Tailandia (TH) | 11 | | 14265 | 12 |
| Rumanía (RO) | 10 | | 8500 | 6 |
| Vietnam (VN) | 5 | | 5172 | 5 |

**Organizaciones**: IIJ Internet 14, RCS & RDS 10, SK Broadband 10, Korea Telecom 8, AWN 6.
**SO**: Linux 31, Linux 3.x 20.

### 4.3 `"NETSurveillance WEB" "uc-httpd"` — 44

| País | Hosts | | Puerto | Hosts |
|---|---:|---|---|---:|
| Japón (JP) | 18 | | 50000 | 22 |
| Rumanía (RO) | 8 | | 5984 | 5 |
| Tailandia (TH) | 4 | | 5172 | 4 |
| Vietnam (VN) | 4 | | 9306 | 3 |
| Corea (KR) | 3 | | 3306 | 1 |

### 4.4 `"hsoap/2.8"` — 135

| País | Hosts | | Puerto | Hosts |
|---|---:|---|---|---:|
| Reino Unido (GB) | 69 | | 9090 | 89 |
| Estados Unidos (US) | 25 | | 8000 | 10 |
| Israel (IL) | 6 | | 8080 | 6 |
| Canadá (CA) | 5 | | 10001 | 5 |
| Irlanda (IE) | 5 | | 8086 | 4 |

`hsoap/2.8` responde con `302` y `Location: http://192.168.x.x:9090`, es decir, es el panel de un equipo detrás de NAT. [verificado] El puerto **8899 no aparece en el top-5**; el patrón dominante es 9090. [verificado]

## 5. Interpretación

1. **La consulta canónica del producto no es medible gratis.** `http.title:"NETSurveillance WEB"` está bloqueada. Cualquier cifra de “cámaras Xiongmai expuestas” que se presente sin cuenta se apoya en `W3`, que no es el mismo campo. [verificado]
2. **`W3` (92) es una medida rota, no una cota inferior fiable.** Lo delata su propio facetado: los puertos principales son 50000, 5984 (¡CouchDB!), 14265, 8500 y 5172, no el 80. Una población real de DVR Xiongmai no se concentra en 5984. [verificado] La explicación más probable es que el texto libre solo alcanza el cuerpo capturado de un subconjunto raro de hosts, mientras que el título se indexa en otro campo (`http.title`) que exige login. [hipótesis]
3. **`W4` (44 de 92) confirma que la mitad de `W3` ni siquiera muestra `uc-httpd`.** En la muestra pública hay hosts etiquetados `honeypot` y `cloud`. La frase suelta mezcla señuelos, paneles ajenos y páginas que mencionan el producto. [verificado]
4. **Los dos fingerprints de Xiongmai son disjuntos en el índice.** `NETSurveillance WEB` + `H264DVR 1.0` = **0** (W6). No es que no haya exposición: es que **ningún registro indexado contiene ambos**. Por tanto, la consulta “combinada” que pedía el informe **no sirve** para medir nada y devolvería un falso cero. [verificado]
5. **`H264DVR 1.0` (81.967) sigue siendo el único agregado grande y estable.** Es un banner RTSP de familia/OEM, con 50.338 hosts en 554 y 23.595 en 987. Sirve como **cota superior de superficie**, no como censo de XM530. [verificado]
6. **El modelo y el firmware no son seleccionables.** `XM530_55X20-WG_8M` = 0, `V5.00.R02` = 0, `NewActive.exe` = 0. `XM530` = 1 y `XMEye` = 3, y en ambos casos los hits son **subcadenas de identificadores aleatorios**: un `X-Amz-Cf-Id: Xm530f...` de una página 403 de CloudFront y claves SSH en base64 que contienen `XmEye`. [verificado]
7. **`web.cab` no es fingerprint.** Sus 8 resultados son `web.cablecolor.cl`, CORS de `app.cabinly.io`, etc. La cadena es demasiado corta y aparece en URLs legítimas. [verificado]
8. **`hsoap/2.8` no representa al XM530.** 135 hosts, 89 en 9090; el 8899 no aparece en el top-5 de puertos. [verificado] El patrón observado (302 a `192.168.x.x:9090`) apunta a paneles de otros equipos detrás de NAT, no al servicio ONVIF de la cámara. [probable] Que el mismo servidor responda en `:8899` en la unidad del alumno es cierto, pero **no** se traduce en una población medible con esta cadena. [probable]
9. **Deriva temporal**: el informe previo registró 81.886 para `"H264DVR 1.0"`; esta sesión, unas horas después, 81.967 (+81, ≈0,1 %). Los recuentos de Shodan se mueven; hay que fecharlos y no compararlos entre días sin margen. [verificado]

## 6. Por qué las consultas requeridas fallan (tabla de sustitución)

| Consulta pedida | Resultado | Sustituto anónimo | ¿Válido? |
|---|---|---|---|
| `port:80 http.title:"NETSurveillance WEB"` | error de login | `"NETSurveillance WEB"` | **No**: otro campo, población distinta |
| `... "H264DVR"` | 0 | — | **No**: intersección vacía en el índice |
| `... "H264DVR 1.0"` | 0 | — | **No**: idem |
| `"H264DVR 1.0"` | 81.967 | él mismo | Sí, como cota de familia |
| `"hsoap/2.8"` | 135 | él mismo | Sí, pero no es XM530 |
| `port:34567` | error de login | `34567` → 815 de ruido | **No** |
| `port:554` | error de login | `554` (no probado) | **No** |
| `port:8899` | error de login | `8899` → 83.879 de ruido | **No** |
| `Server: H264DVR 1.0` | error de login | `"H264DVR 1.0"` | Sí |
| `XM530` / `XMEye` / `V5.00.R02` | 0–3, ruido | ninguno | **No** |

## 7. Limitaciones

- **Sin cuenta no hay filtros**: no se puede segmentar por puerto, país, organización, producto ni versión. Los “recuentos por puerto” de §4 son facetas de la página, no consultas independientes. [verificado]
- **Límite de uso**: tras ~12 búsquedas la web pública devuelve `Search usage limit reached`. No es un 0. [verificado]
- **Contaminación por cuerpo HTML**: el texto libre alcanza páginas que *mencionan* el producto (informes, writeups, reproducciones), además de honeypots y hosts en cloud. [verificado]
- **Etiquetado de producto poco fiable**: el facetado asigna Ivanti/Sophos a hosts con `H264DVR 1.0`. [verificado]
- **Sin verificación activa**: no se ha confirmado ni modelo, ni firmware, ni vulnerabilidad por unidad. **Cero** peticiones a terceros. [verificado]
- **Los recuentos cambian**: ±0,1 % en horas. Citar siempre con fecha y hora. [verificado]

## 8. Párrafo de impacto para el CVE

> Una lectura pasiva del índice de Shodan (2026-12-11, 01:18–01:45 UTC, sin login y sin abrir ningún host) confirma que el fingerprint RTSP `Server: H264DVR 1.0` devuelve **81.967 hosts**, con **50.338** en el puerto 554 y **23.595** en el 987, concentrados en China (46.046), Irán (8.172), Taiwán (6.366), Estados Unidos (3.804) y Vietnam (3.137). Esa cifra mide **la superficie RTSP de la familia Xiongmai/OEM**, no unidades XM530: el modelo (`XM530_55X20-WG_8M`), la versión (`V5.00.R02`) y el OCX (`NewActive.exe`) devuelven **0**, y las variantes sueltas `XM530` y `XMEye` devuelven 1 y 3 resultados que son **subcadenas de identificadores aleatorios**, no dispositivos. La consulta web canónica `http.title:"NETSurveillance WEB"` **no es ejecutable sin cuenta**; su sustituto en texto libre devuelve solo 92 hosts, con puertos atípicos (50000, 5984, 14265) y hosts etiquetados como honeypot, por lo que **no puede presentarse como censo de la UI Xiongmai**. Más importante para el informe: la intersección `NETSurveillance WEB` + `H264DVR 1.0` es **0**, de modo que **no existe en el índice un registro que reúna ambos fingerprints** y cualquier consulta combinada produciría un falso cero. La conclusión defendible es que **hay una exposición amplia y verificable del banner RTSP de la familia** —la misma superficie donde se demostraron los crashes pre-auth y, en la unidad propia, el RCE root— pero que **el número de XM530 vulnerables no es medible pasivamente sin API de pago**, y no debe inferirse de estos recuentos.

## 9. Consultas listas para API / plan de pago

Ejecutar solo con cuenta propia y `facets`; nunca contra `/host/<IP>` de terceros.

```text
# 1. UI web Xiongmai (medición real)
http.title:"NETSurveillance WEB"
  facets: country, port, org, product, os

# 2. Intersección real de servicios en un mismo host
http.title:"NETSurveillance WEB" port:80

# 3. RTSP de familia, acotado
"H264DVR 1.0" port:554,987,8554
  facets: country, org

# 4. DVRIP (puerto propietario)
port:34567
  facets: country, org, product

# 5. ONVIF del XM530
port:8899 "hsoap/2.8"

# 6. Cruce por título y servidor web
http.title:"NETSurveillance WEB" "uc-httpd 1.0.0"

# 7. Búsqueda por CPE, si Shodan la tuviera
product:"Xiongmai" 
version:"V5.00.R02"
```

Notas de uso:

- `product:` y `version:` solo son útiles si Shodan ha perfilado el dispositivo; hoy **no** lo hace para esta familia (§5, punto 6). [probable]
- `port:34567` es la consulta correcta para DVRIP; `34567` en texto libre es ruido. [verificado]
- Guardar `total` y las facetas con marca de tiempo; no reutilizar cifras de otro día.

## 10. Referencias

- Shodan: <https://www.shodan.io/search?query=%22H264DVR+1.0%22>
- Shodan: <https://www.shodan.io/search?query=%22NETSurveillance+WEB%22>
- Shodan: <https://www.shodan.io/search?query=%22hsoap%2F2.8%22>
- [[02-Asignaturas/tmic/recursos/2026-12-11-exposicion-shodan-xm530|Exposición XM530 en Shodan]]
- [[02-Asignaturas/tmic/recursos/2026-12-10-triage-binarios-xm530|Triage XM530]]
