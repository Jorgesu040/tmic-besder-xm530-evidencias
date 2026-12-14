---
type: recurso
sigla: TMIC
title: "TMIC · auditoría · Actualización XM530: handshake ONVIF, firma y alcance"
status: revisado
updated: 2026-12-11
sources:
  - "Prueba ONVIF en vivo 2026-12-11 sobre 10.0.0.39:8899"
  - "Sofia.bin (SHA-256 e3422c68…8d74), 55X20-WG, V5.00.R02.000307E0.10010.343917.S.ONVIF 21.06"
  - "02-Asignaturas/tmic/recursos/2026-12-10-update-rce-preauth-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica.md"
  - "02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica.md"
  - "02-Asignaturas/tmic/recursos/2026-12-10-authn-authz-sofia.md"
  - "02-Asignaturas/tmic/recursos/2026-12-06-config-fabrica-postura-seguridad.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-revision-update-agente.md"
  - "ONVIF Core Specification 8.3.9 (firmware upgrade, two-phase)"
  - "flash-original-8MiB.bin (LaboratorioCamara/2026-10-31-uart)"
---

# Auditoría de actualización XM530

## 1. Respuesta corta

**`StartFirmwareUpgrade` es un handshake ONVIF en dos fases, no una actualización completa ni una sesión del dispositivo.**

- **Fase 1:** `POST /onvif/device_service` con `StartFirmwareUpgrade` responde `HTTP 200` **sin `wsse:Security`** y devuelve `UploadUri`, `UploadDelay` y `ExpectedDownTime`. El handler `0x1A644C` solo registra el evento y construye la respuesta; **no escribe estado global, no abre puerto y no crea sesión**.
- **Fase 2:** el `POST` real a `/FirmwareUpgrade` **no está implementado en esta build**. `GetCapabilities` devuelve `FirmwareUpgrade=false` y `HttpFirmwareUpgrade=false`; un `POST` con cuerpo vacío a `/FirmwareUpgrade` en 80/8899 devuelve **404 File Not Found** del servidor web. No hay ruta de subida ni handler; no se envió imagen. La fase 1 es un **stub** que devuelve una URI estándar aunque la capacidad esté desactivada.

```xml
<tds:StartFirmwareUpgradeResponse>
  <tds:UploadUri>http://10.0.0.39:8899/FirmwareUpgrade</tds:UploadUri>
  <tds:UploadDelay>PT5S</tds:UploadDelay>
  <tds:ExpectedDownTime>PT300S</tds:ExpectedDownTime>
</tds:StartFirmwareUpgradeResponse>
```

La cadena por ONVIF, **solo si la fase 2 existiera**, sería:

```text
StartFirmwareUpgrade (fase 1, sin auth, stub) -> UploadUri
  -> POST /FirmwareUpgrade (fase 2: 404, NO implementada)
  -> [cadena por ONVIF NO viable en esta build]
```

La cadena real de actualización sigue existiendo por las vías autenticadas ya documentadas:

```text
CGI upgrade.cgi / DVRIP OPSystemUpgrade / cloud
  -> imagen CRC/VersionCRC válidos (firma omitida)
  -> CUpgrader::onUpgrade -> InstallDesc.Script -> system()
  -> root
```

Estado: **fase 1 [verificado]**, **fase 2 [404/no implementada]**, **cadena por ONVIF [no viable]**, **firma/CRC/InstallDesc.Script [verificado estático]**. No se envió imagen.

## 2. Qué se sabía y qué añade esta pasada

Lo ya documentado y no repetido:

- `upgrade.cgi` es autenticado: `Salt` de sesión, IP de cliente, flag de login y privilegio `Upgrade`/`SysUpgrade`; sin token da `Ret:105 "not login"` o `Ret:136 "Salt error"`.
- El `Salt` de challenge de `login.cgi` no vale como sesión.
- `OPSystemUpgrade` (DVRIP) solo responde tras el bypass 1009 de CVE-2024-3765; el `begin/data` no se validó.
- `CUpgrader::onUpgrade` (`FUN_0004564c`) ejecuta `InstallDesc` y `Script`; `system@plt` es `0x11FA8`.
- `VerifyMx8QSign` se salta sin clave pública y con `table[0x143]=0`; la integridad es CRC/VersionCRC.
- El `upgrader` de `0.0.0.0:34560` no autentica al par, pero no está corriendo en reposo.

Lo nuevo/corregido de esta pasada:

1. **`StartFirmwareUpgrade` es fase 1 de un handshake ONVIF**; el handler `0x1A644C` no mantiene estado.
2. **`UpgradeSystemFirmware` es un no-op** en `0x1AF1F4`: solo loguea y retorna; **[descartado]**.
3. **`StartSystemRestore` sí tiene handler** en `0x1A6584` (`/SystemRestore`, downtime 300); **no probado**.
4. **Direcciones de `system` corregidas:** `0x45A58` (fijo `cat /proc/umap/mmz`), `0x4719C` (`Script`) y `0x47C54` (fijo, rama external-tool). `0x471B4` **no es una llamada**: es `mov r1,r0`.
5. **`Command` no va a `system`:** va a la tabla `0x43AB4`; solo `Script` con `Command == "Shell"` llega a `system`.
6. **`InstallDesc` se abre en `0x45AAC`**; `Script` se ejecuta en `0x4719C` tras una blacklist débil (`telnetd`, `sleep`, `/debug`, longitud <=99).

## 3. Evidencia en vivo (2026-12-11)

Petición enviada (sin `wsse`, sin usuario, sin contraseña):

```http
POST /onvif/device_service HTTP/1.1
Host: 10.0.0.39:8899
Content-Type: application/soap+xml; charset=utf-8

<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
            xmlns:tds="http://www.onvif.org/ver10/device/wsdl">
  <s:Body><tds:StartFirmwareUpgrade/></s:Body>
</s:Envelope>
```

Respuesta:

```text
HTTP/1.1 200 OK
Server: hsoap/2.8
Content-Type: application/soap+xml; charset=utf-8
...
<tds:StartFirmwareUpgradeResponse>
  <tds:UploadUri>http://10.0.0.39:8899/FirmwareUpgrade</tds:UploadUri>
  <tds:UploadDelay>PT5S</tds:UploadDelay>
  <tds:ExpectedDownTime>PT300S</tds:ExpectedDownTime>
</tds:StartFirmwareUpgradeResponse>
```

Comprobaciones adicionales, todas de solo lectura:

| Prueba | Resultado |
|---|---|
| `POST StartFirmwareUpgrade` sin auth | `200`, respuesta válida, sin fault |
| `GET /FirmwareUpgrade` | sin respuesta (no es un GET estático) |
| `HEAD /FirmwareUpgrade` | `404 File Not Found` del servidor web |
| `POST /FirmwareUpgrade` con cuerpo vacío en 8899 | `404 File Not Found`; no hay handler |
| `POST /FirmwareUpgrade` con cuerpo vacío en 80 | `404 File Not Found`; no hay handler |
| `GetCapabilities` | `FirmwareUpgrade=false`, `HttpFirmwareUpgrade=false` |
| Puertos tras la fase 1 | `80/554/8899/34567` UP; no se inició reboot |
| `GetSystemDateAndTime` sin auth | `200` (ONVIF estándar; no es el hallazgo) |

**No se envió ninguna imagen.** Se hizo un `POST` con cuerpo vacío a `/FirmwareUpgrade` en 80/8899 y devolvió **404**; no hay handler de subida. La fase 1 no flashea; la fase 2 no está implementada en esta build.

## 4. Estático: operaciones ONVIF

En `Sofia.bin` aparecen, en la tabla de cadenas de gSOAP:

| Cadena | Dirección | Uso |
|---|---:|---|
| `soap_UpgradeSystemFirmware` | `0x41AB70` | **no-op**; solo log |
| `soap_StartFirmwareUpgrade` | `0x41AB8B` | handshake fase 1; handler `0x1A644C` |
| `soap_StartSystemRestore` | `0x41ABA6` | handler `0x1A6584`; `/SystemRestore` |

`FUN_001ae8a4` referencia `StartFirmwareUpgrade` en `0x1AF220` y `UpgradeSystem` en `0x1AF1F4`. Es el despachador/tabla del servidor gSOAP, no una comprobación de autenticación. La prueba en vivo confirma que la fase 1 llega al handler sin `wsse`.

El handler `0x1A644C` construye `http://%s:%d/FirmwareUpgrade` en `0x1C8668` (cadena en `0x42F249`), fija `UploadDelay=5`, `ExpectedDownTime=300` y envía la respuesta con `0x1A2928`. **No escribe estado global ni crea sesión.**

## 5. Formato de imagen y firma

### 5.1 Volcado de flash de 8 MiB

`flash-original-8MiB.bin` es el volcado completo de la flash, no el paquete de actualización. Layout comprobado:

| Offset | Contenido | Evidencia |
|---:|---|---|
| `0x000000` | U-Boot (vector ARM `0f 00 00 ea`) | cabecera y strings de U-Boot |
| `0x040000` | kernel uImage | magic `27 05 19 56` |
| `0x1C0000` | cramfs `romfs` | magic `45 3D CD 28` |
| `0x300000` | squashfs `user` | magic `hsqs` |
| `0x770000` | cramfs `custom` | magic `45 3D CD 28` |
| `0x7B0000` | `mtd` | datos persistentes |

### 5.2 Paquete que consume `upgrader`

Según la auditoría previa (`2026-12-06-upgrader-auditoria-logica.md`), que se mantiene vigente:

- Cabecera de `0x40` bytes con `XM-DVR`, `buildid` y metadatos.
- Por cada partición, otra cabecera de `0x40` con nombre, tamaño y CRC.
- Ruta fichero (`0x9D28`): exige `XM-DVR`, magic `0x56190527`, `buildid` y CRC.
- Ruta socket/ZIP (`0x9500`/`0x9B88`): valida tamaño y CRC por partición; **no** exige `XM-DVR`, magic ni `buildid`.
- No hay firma, HMAC ni clave; el CRC32 es el único control de integridad.
- **Sin anti-downgrade robusto:** Sofia comprueba `CompatibleVersion` y `VersionCRC`, pero son checks forjables, no una política robusta.

### 5.3 Firma y ejecución

- `VerifyMx8QSign` existe, pero sin clave pública y con `table[0x143]=0` devuelve “skip check Mx8Q”. La premisa “sin clave pública” viene de `2026-12-06-config-fabrica-postura-seguridad.md`; se marca **[probable]** si no se re-verifica.
- `CUpgrader::onUpgrade` acepta CRC + VersionCRC; la firma no es un control efectivo en esta unidad.
- `InstallDesc` se abre en `0x45AAC`; `Script` se ejecuta en `0x4719C` si `Command == "Shell"`, con blacklist débil.
- `Command` distinto de `"Shell"` va a la tabla `0x43AB4`, no a `system`.
- Consecuencia: una imagen con CRC/VersionCRC recalculados puede pasar la aceptación; si el `InstallDesc.Script` se ejecuta antes del burn, sería ejecución de comandos. **No se ha construido ni enviado** una imagen; es un veredicto estático/[probable].

## 6. Alcance de los disparadores

| Disparador | Autenticación | Estado | Notas |
|---|---|---|---|
| ONVIF `StartFirmwareUpgrade` | **Fase 1: ninguna**; fase 2: no implementada | **[verificado fase 1 / 404 fase 2]** | Handler `0x1A644C` devuelve `UploadUri`; `GetCapabilities=false`; `POST /FirmwareUpgrade` 404 |
| ONVIF `StartSystemRestore` | No probado | **[no probado]** | Handler `0x1A6584`; `/SystemRestore`; downtime 300 |
| ONVIF `UpgradeSystemFirmware` | — | **[descartado estático]** | No-op en `0x1AF1F4`; solo log |
| CGI `upgrade.cgi` | `Salt` + IP + login + privilegio | **[verificado]** | `Ret:105/136` sin sesión válida |
| DVRIP `OPSystemUpgrade` status | 1009 (CVE-2024-3765) | **[verificado]** | `Ret:100` con hardware |
| DVRIP `begin/data` 1520/1522 | 1009 / sesión | **[no verificado]** | El begin anterior colgó la cámara; no repetir sin unidad desechable |
| `upgrader` 34560 | Ninguna (socket) | **[verificado estático]** | **No es trigger independiente**: expuesto durante `onUpgrade`; cerrado en reposo |
| Cloud `DownloadFile` | Cuenta/cloud | **[no probado]** | Llamada estática `0x27A1EC`; flujo cloud no probado |
| SD local (`dvrHelper`) | Acceso físico | **[no probado]** | `upgrader file` local; no es bypass remoto |

**Conclusión de alcance:** la fase 1 de ONVIF `StartFirmwareUpgrade` es alcanzable sin auth, pero **la fase 2 no existe** (`404`, `GetCapabilities=false`). No hay cadena de actualización por ONVIF en esta build: el handshake es un **stub** (`StartFirmwareUpgrade` no añade un mecanismo de upgrade explotable; el resto de operaciones ONVIF sin autenticación se mantiene retenido hasta divulgación responsable).

## 7. Cadena y veredicto CVE

```text
1. POST /onvif/device_service  StartFirmwareUpgrade   (fase 1, sin auth, stub)
2. POST UploadUri /FirmwareUpgrade                    (404; no implementado)
   [cadena ONVIF no viable en esta build]
```

La cadena real de actualización es la ya documentada por CGI/DVRIP/cloud:

```text
3. upgrade.cgi / OPSystemUpgrade / DownloadFile      (autenticado o 1009)
4. Imagen con CRC/VersionCRC válidos                 (firma omitida)
5. upgrader / CUpgrader::onUpgrade
6. InstallDesc.Script -> system()                    (solo si Command=="Shell"; root)
```

- **CWE-347 (firma/CRC):** el candidato **más defendible**. `VerifyMx8QSign` omitible + CRC/VersionCRC forjables + `upgrader` sin firma.
- **CWE-78 (`Script` -> `system`):** **[probable]**; requiere que `InstallDesc.Script` se ejecute tras aceptar CRC/VersionCRC. `Command` no va a `system`.
- **CWE-306 (handshake sin auth):** **no es un CVE de upgrade**. La fase 1 es un stub sin estado y la fase 2 no existe; no hay función crítica alcanzable. No reclamar CVE nuevo por esto.
- **No reclamar:** RCE pre-auth por ONVIF; “sesión”; `UpgradeSystemFirmware`; `Command -> system`; `0x471B4` como llamada. La cadena de update real está detrás de auth (CGI/DVRIP/cloud).
- **CVSS:** el update real se puntúa por CWE-347+CWE-78 una vez autenticado; el stub ONVIF no justifica CVSS alto.

## 8. Qué no se ha probado y por qué

1. **Fase 2 (`POST /FirmwareUpgrade`):** no implementada; el POST vacío devolvió 404. No se envió imagen; una imagen válida por las vías autenticadas sigue siendo riesgo de flash/brick.
2. **Aceptación de una imagen forjada:** requiere CRC/VersionCRC válidos e `InstallDesc`; no se hizo.
3. **`StartSystemRestore`:** handler localizado; no se invocó.
4. **`InstallDesc.Script` en qemu:** falta el experimento con `touch` benigno para saber si ejecuta sin imágenes válidas.
5. **Begin/data DVRIP:** el intento previo colgó/reinició; no se repitió.

## 9. Recomendación

1. Corregir las notas previas: `system` en `0x45A58/0x4719C/0x47C54`; `0x471B4` no es llamada; `Command` en `0x43AB4`; `UpgradeSystemFirmware` no-op; `StartSystemRestore` añadido.
2. Priorizar **CWE-347 + CWE-78**; citar **CVE-2025-65856** como contexto. No reclamar CWE-306 por el stub `StartFirmwareUpgrade`.
3. La fase 2 está **no implementada** (`404`, `GetCapabilities=false`); no hay handler que localizar. Si se quiere cerrar el frente, buscar el upload real en `upgrader:34560` o en las vías autenticadas, no en `/FirmwareUpgrade`.
4. Probar `InstallDesc.Script` en qemu con `touch` benigno; no en la cámara.
5. Cualquier prueba de subida, solo en unidad desechable o snapshot.
6. Mitigación inmediata: bloquear `:8899` (ONVIF) y no exponer la cámara a Internet.

## 10. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-revision-update-agente|Revisión del agente de update]]
- [[02-Asignaturas/tmic/recursos/2026-12-10-update-rce-preauth-xm530|Update RCE pre-auth (informe previo)]]
- [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|Auditoría upgrader]]
- [[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Auditoría CUpgrader]]
- CVE-2025-65856 / CISA ICSA-26-113-05: <https://www.cisa.gov/news-events/ics-advisories/icsa-26-113-05>
- CVE-2024-3765: <https://www.cve.org/CVERecord?id=CVE-2024-3765>
