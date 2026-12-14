---
type: recurso
sigla: TMIC
title: "TMIC · análisis · XMEye 1.6.6.5: nube, emparejamiento y credenciales"
status: revisado
updated: 2026-12-11
sources:
  - "XMEye_base.apk (com.mobile.myeye 1.6.6.5, versionCode 16650, 64.273.612 B)"
  - "APKM completo (base + split_config.arm64_v8a + split_config.armeabi_v7a), 2026-12-11"
  - "jadx 1.5.1 (estático, 2026-12-11)"
  - "AndroidManifest.xml y res/xml/network_security_config.xml del APK"
  - "02-Asignaturas/tmic/recursos/2026-12-11-android-re-playbook-xmeye.md"
  - "02-Asignaturas/tmic/recursos/2026-12-10-authn-authz-sofia.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-revision-app-agente.md"
  - "Sesión dinámica 2026-12-11: AVD Bastionado, Frida 17.26.2, tcpdump"
---

# XMEye 1.6.6.5: nube, emparejamiento y credenciales

## 1. Resumen

El APK base `com.mobile.myeye` 1.6.6.5 usa el SDK **FunSDK** de JF Tech/XMEye. La capa Java contiene la inicialización de la nube, el registro/login, el emparejamiento por QR y la gestión de dispositivos; el protocolo P2P y la criptografía de dispositivo están en librerías nativas **que no vienen en la APK base** (`libFunSDK.so`, `libFunSDK_VIoT.so`), sino en un split.

Hallazgos principales:

- **Credenciales de aplicación embebidas** en el manifest (`APP_UUID`, `APP_KEY`, `APP_SECRET`, `APP_MOVECARD`) usadas para firmar peticiones a la nube. El `APP_SECRET` está en claro en el APK.
- **Firma de API propia y reversible**: `E6.c.b` concatena UUID+KEY+SECRET+valor, aplica una permutación dependiente de `APP_MOVECARD` y concatena `X || reverse(permutación)`; luego MD5. **No es un interleave** y la permutación puede ser lossy; con el secreto extraído se pueden firmar peticiones.
- **El QR de compartir dispositivo contiene `pwd` y `loginName`**: se construye con `FunSDK.DevGetLocalPwd(SN)` y `FunSDK.DevGetLocalUserName(SN)` y se codifica con `EncGeneralDevInfo` (`XEnCodeStr`, **reversible, determinista y sin integridad**), no con AES. Se publica en `https://d.xmeye.net/XMEye?shareInfo=...`; quien obtenga el QR puede recuperar la contraseña.
- **Endpoint de “super password”**: `https://tools.xmeye.net/deviceSuperPassword?text=...&uuid=...&appkey=...`, usado por las pantallas de recuperación de contraseña. No se ha invocado.
- **P2P con cifrado activado por defecto** (`FunSDK.SetP2PDataEncryptEnable(1)`), pero el usuario puede desactivarlo; el SDK nativo queda pendiente de RE.
- **No se encontró pinning propio en Java**; solo la implementación genérica de OkHttp. El SDK nativo podría pinchar por su cuenta.

Estado: endpoints, claves, QR reversible y login dinámico **[verificado]**; P2P real/QR de cámara/`deviceSuperPassword` **[pendiente]** (la cuenta de testing no tiene dispositivos); impacto de las claves **[probable]**.

## 2. Material y método

| Dato | Valor |
|---|---|
| Paquete | `com.mobile.myeye` |
| Versión | `1.6.6.5` (versionCode 16650) |
| minSdk / targetSdk | 24 / 35 |
| APK base | 64.273.612 B, 6 `classes*.dex` |
| Nativas en el base | **ninguna** (`lib/` vacío) |
| Decompilador | jadx 1.5.1, `--no-res` |
| AVD | `Bastionado` x86_64 con `libndk_translation`; **ejecuta ARM64** y se usó en la sesión dinámica |

La APK base no incluye `libFunSDK.so`; el split `arm64-v8a` sí. La imagen x86_64 de Android 15 trae traducción ARM (`libndk_translation.so`), así que la app ARM64 arranca y autentica en `Bastionado`. Frida engancha Java, pero **no enumera** `libFunSDK.so` como módulo nativo porque se carga a través del traductor; los hooks nativos quedan pendientes.

## 3. Manifest y TLS

- `android:usesCleartextTraffic="true"`.
- `res/xml/network_security_config.xml`: un único `domain-config` para `127.0.0.1` con `cleartextTrafficPermitted="false"`. No hay `base-config` explícita ni pins.
- targetSdk 35: el tráfico Java a dominios públicos debería ser TLS; el P2P nativo no pasa por la política de cleartext de Android.
- Componentes exportados: varias activities con `exported=true` (p. ej. `BindXMAccountActivity`, `NetWorkConfigActivity`, `ModifyUserPwdActivity`); no se identificó una superficie remota explotable sin una app local. No se auditó la validación de cada `Intent`.
- Permisos relevantes: `INTERNET`, `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `NEARBY_WIFI_DEVICES`, `SYSTEM_ALERT_WINDOW`, almacenamiento.

## 4. Endpoints observados

| URL / host | Uso | Evidencia |
|---|---|---|
| `https://app.xmeye.net/` | nube/ads de la app | `AdServerInteraction.URL` |
| `https://d.xmeye.net/XMEye?shareInfo=` | QR de compartir dispositivo | `DeviceListFragment` |
| `https://caps.jftechws.com/api/queryDevice/v2/` | capacidades del dispositivo; cabecera `appKey` | `DevAboutActivity` |
| `https://caps.jftechws.com/api/getFaceIDBucket` | bucket de Face ID | strings/URLs del APK |
| `https://tools.xmeye.net/deviceSuperPassword?text=&uuid=&appkey=` | recuperación de “super password” | `W6.s.B` |
| `https://eventlog-aws.jftechws.com/collect` | telemetría/eventos | strings del APK |
| `https://promotion.xmeye.net/appstore/api/advert/rule/get` | reglas de anuncios | `AdOpenManager` |
| `https://app-support.jftech.com/h5/generalH5/index.html#/` | soporte | strings del APK |
| `https://pub-privacy.xmeye.net/app` | privacidad | strings del APK |
| `https://www.xmeye.net/page/xmeye_service_privacy.jsp` | privacidad | `PrivacyStatementActivity` |

No aparece en Java un host P2P explícito; el arranque P2P lo resuelve el SDK nativo (`FunSDK.SysInitNet`, `SysGetDevList`). El lado cámara ya documentado usa `GetNatServerFromMyDNS` y UDP; la correlación exacta queda para el split.

## 5. Credenciales de aplicación y firma de nube

### 5.1 Valores embebidos

En `AndroidManifest.xml`:

| Meta-data | Valor | Tratamiento en este Brain |
|---|---|---|
| `APP_UUID` | `xmeye` | público |
| `APP_KEY` | `<32-hex-redactado>` | **redactado**; valor en el APK del fabricante |
| `APP_SECRET` | `<32-hex-redactado>` | **redactado**; valor en el APK del fabricante |
| `APP_MOVECARD` | `3` | público |

`MyEyeApplication` los pasa a `FunSDK.XMCloundPlatformInit(APP_UUID, APP_KEY, APP_SECRET, APP_MOVECARD)`. `DevAboutActivity` repite el `APP_KEY` en duro en la consulta a `caps.jftechws.com`. Por política del Brain no se copian los valores completos; están en el manifest del APK del alumno.

### 5.2 Algoritmo de firma

`E6.c.b(uuid, key, secret, value, movecard)`:

```text
s = uuid + key + secret + value
a = bytes(s) con un swap de posiciones dependiente de movecard
d = interleave(bytes(s), a)        // 2*len, un byte de cada
firma = MD5(d) en hexadecimal
```

No hay HMAC ni nonce; es una concatenación ofuscada con MD5. Con `APP_SECRET` + `APP_KEY` extraídos, un tercero puede generar firmas válidas para los endpoints que usan este esquema (p. ej. `caps.jftechws.com/api/queryDevice/v2/...`). Impacto: suplantación de la app oficial ante la nube; no se ha probado contra la cuenta del alumno.

## 6. Emparejamiento y QR de compartir

`DeviceListFragment` construye el JSON de compartir:

```json
{
  "devId": "<SN del dispositivo>",
  "devType": <tipo>,
  "pwd": "<FunSDK.DevGetLocalPwd(SN)>",
  "shareTimes": <epoch>,
  "userId": "<FunSDK.GetFunStrAttr(12)>",
  "loginName": "<FunSDK.DevGetLocalUserName(SN)>"
}
```

Después:

```text
EncGeneralDevInfo(JSON) -> https://d.xmeye.net/XMEye?shareInfo=<blob>
```

`AddDeviceFragment` hace el camino inverso: `DecGeneralDevInfo(blob)`, exige `devId` y `userId`, y lee `pwd`, `loginName` (por defecto `admin`), `shareTimes` y `devType`. Es decir, **el QR de compartir lleva la contraseña del dispositivo** (cifrada por el SDK nativo) y el nombre de usuario. Si `EncGeneralDevInfo` es un cifrado reversible sin secreto fuerte, quien obtenga el QR recupera las credenciales de la cámara. No se ha hecho criptoanálisis del blob; el estado es **[probable]**.

## 7. SDK FunSDK y P2P

`com.lib.FunSDK` carga:

```text
System.loadLibrary("FunSDK_VIoT")   // variante VIoT
System.loadLibrary("FunSDK")        // variante normal
```

Métodos relevantes:

- `XMCloundPlatformInit` — credenciales de app.
- `SysInitNet`, `SysGetDevList`, `SysAddDevice`, `SysBindingAccount` — nube/cuenta.
- `SetP2PDataEncryptEnable` — cifrado P2P (1 por defecto; el usuario puede poner 0).
- `DevStartUpgrade`, `DevStartUpgradeByFile` — actualización desde la app.
- `EncGeneralDevInfo`, `DecGeneralDevInfo`, `EncDevInfo`, `DecDevInfo`, `EncAesEcb128`, `DecAesEcb128` — cifrado de dispositivo/QR.
- `DevGetLocalPwd`, `DevGetLocalUserName` — credenciales locales del dispositivo.

`MyEyeApplication` llama `SetP2PDataEncryptEnable(1)` salvo que una preferencia lo desactive; `GeneralSettingActivity` permite cambiarlo. Por tanto, el P2P va cifrado por defecto, pero **puede degradarse a claro** por configuración. El protocolo concreto (handshake, claves, relay) está en el `.so` y no se ha reversing en esta pasada.

## 7bis. APKM y librerías nativas (2026-12-11)

El APKM completo ya está disponible. Contiene:

| Split | Contenido |
|---|---|
| `base.apk` | 64.273.612 B, 6 dex, Java |
| `split_config.arm64_v8a.apk` | `libFunSDK.so` 33.976.072 B, `libvrsoft.so`, `libfisheye.so`, ML Kit |
| `split_config.armeabi_v7a.apk` | variante ARMv7 |
| `split_config.<dpi>.apk` / `<lang>.apk` | recursos |

`libFunSDK.so` (arm64) contiene la implementación real de P2P, nube, MQTT, wakeup y AES. Cadenas y símbolos relevantes:

- **Servidores de nube/P2P**: `xmcloud.xmsecu.com:80`, `api.jftechws.com`, `caps.jftechws.com`, `upgrade.jftechws.com:9083`, `upgrade.secu100.net:9083`, `pub-token.xmeye.net`, `vmscloud.xmeye.net`, `jvss.xmcsrv.net`, `viot-ws.xmcsrv.net`, `access-{alc,cfs,css,pms}.secu100.net`, `shadow.secu100.net`, `pub-{cfg,dsm,dss-hls,status,logweb,pms-pic}.secu100.net`.
- **P2P/wakeup**: `CDataCenter::InitP2PServer`, `SetP2PServerInfo`, `CJVSSServer::GetDevLoginEncToken`, `CDeviceWakeup` con `Thread_34571` y `ThreadDevWakup_Server`, `CMQTT`, `CBasicHttpService`.
- **Cripto**: `XAES::AES_ECB_Encrypt128_FixedKey_Base64` / `AES_ECB_Decrypt128_FixedKey_Base64`, `XAES::sha1prng_key`, `CDataCenter::GetSecretKeyByDevID`, `xtoken::EncData`. La existencia de una ruta “FixedKey” sugiere una clave AES fija embebida para el blob de dispositivo/QR; no se ha extraído la clave en esta pasada.
- **Actualización**: `CDevUpgradeFileV2::CheckDevUpgradeFromServer`, `AssemblyUpgradeFromServerParams`, `Fun_SysCheckUpgradeForServer`, `Fun_SysStartDownloadUpgradeFileForServer`.

Esto amplía la superficie de la Tarea 2: la nube no es solo `xmsecu.com`; hay una constelación de servidores `secu100.net`, `jftechws.com`, `xmeye.net` y `xmcsrv.net` que el SDK usa para cuenta, token, upgrade, relay y wakeup. La correlación con el lado cámara (`GetNatServerFromMyDNS`) queda pendiente de tráfico.

**Dinámico (2026-12-11):** el AVD `Bastionado` es x86_64, pero la imagen Android 15 trae `libndk_translation.so` y **ejecuta ARM64**: `adb install-multiple` (base + arm64 + es + xxhdpi) devuelve `Success`, `primaryCpuAbi=arm64-v8a`, la app arranca y el login de testing funciona. Frida engancha Java (`SysInitNet`, `SysGetDevList`) pero **no ve** `libFunSDK.so` como módulo nativo; los hooks nativos quedan pendientes. Burp no completó el MITM (diálogo “Pro-only”); el análisis de red es de metadatos TLS (tcpdump), no de contenido descifrado.

## 8. `deviceSuperPassword`

`W6.s.B(context, text)` construye:

```text
https://tools.xmeye.net/deviceSuperPassword?text=<text>&uuid=<APP_UUID>&appkey=<APP_KEY>
```

Llamadores: `RetrievePasswordActivity`, `RetrievePasswordByScanActivity` y `DeviceListFragment` (recuperación de contraseña por SN/QR). El `text` va URL-encoded. El endpoint devuelve una URL/página que la app carga; no se ha invocado. Si el servidor devuelve una contraseña maestra o permite resetear el dispositivo solo con `text` + `appkey`, sería una vía de recuperación de credenciales; **[hipótesis]**, no verificada.

## 9. Veredicto CWE y superficie

| Hallazgo | CWE | Estado | Impacto |
|---|---|---|---|
| `APP_SECRET`/`APP_KEY` en el APK | CWE-798 | **[verificado]** | Firmar peticiones de nube como la app oficial; no es takeover directo de la cámara |
| QR con `pwd` + `loginName`, codec reversible | CWE-522 | **[verificado]** | Quien obtenga el QR recupera la credencial de la cámara |
| QR enviado a `d.xmeye.net` y guardado en galería | CWE-200/CWE-522 | **[verificado estático]** | El fabricante ve el blob con `pwd`; queda en almacenamiento compartido |
| QR incluido en feedback | CWE-200/CWE-522 | **[verificado estático]** | Otra salida de credenciales fuera del dispositivo |
| Credenciales de dispositivo en logcat | CWE-532 | **[verificado estático]** | `DevGetLocalPwd` en `Log.e`; fuga local |
| `XMEncodePassword` reversible | CWE-319/CWE-522 | **[verificado función; uso probable]** | Ofuscación, no hash; depende de TLS |
| P2P cifrado desactivable | CWE-319 | **[verificado estático]** | Stream/comandos en claro si el usuario lo desactiva |
| Sin pinning en Java | CWE-295 | **[probable]** | MITM de HTTPS Java; el nativo puede pinchar |
| `SuperPasswd01` basado en fecha | CWE-798/CWE-640 | **[hipótesis]** | Contraseña maestra predecible si es alcanzable; no probado |
| `deviceSuperPassword` | CWE-640/CWE-798 | **[hipótesis]** | Recuperación de contraseña desde la nube; no probado |
| Componentes exportados (`SuperPasswd`, `SuperPasswd01`) | CWE-926 | **[hipótesis]** | Requiere app local; alcanzabilidad no probada |

La cuenta de testing se usó para el login dinámico; no se envió ninguna petición a `tools.xmeye.net`, `caps.jftechws.com` ni `deviceSuperPassword`. El tráfico observado fue TLS a `rs.xmeye.net:443` y `access-alc.secu100.net:6503`, sin descifrar.

## 10. Dinámico ejecutado (Frida/tcpdump; Burp parcial)

La suposición anterior de “ABI bloqueado” era falsa: `Bastionado` ejecuta ARM64 mediante `libndk_translation`.

| Paso | Resultado |
|---|---|
| Instalación | `adb install-multiple` base + arm64 + es + xxhdpi: `Success`; `primaryCpuAbi=arm64-v8a` |
| Arranque | App abre; privacidad aceptada; pantalla de login |
| Login | Cuenta de testing del alumno; usuario/contraseña aceptados; `Device List` alcanzado |
| Lista de dispositivos | **Vacía**; no se añadió ninguna cámara |
| Frida Java | `SysInitNet("",0)` x2; `SysGetDevList(2, <usuario>, <contraseña>, 0)` → 0; credenciales de cuenta en claro en la frontera JNI |
| tcpdump | TLS a `rs.xmeye.net:443`; después `access-alc.secu100.net:6503`, `statics.xmcsrv.net:443`, `eventlog-aws.jftechws.com:443`; sin HTTP claro de login |
| QR | `EncGeneralDevInfo`/`DecGeneralDevInfo` y `EncDevInfo`/`DecDevInfo` con datos de test: round-trip exacto y manipulación; **no hay cifrado** |
| P2P | `SetP2PDataEncryptEnable(1)` devuelve 0; sin dispositivo no se puede probar el canal |

**Credenciales:** no se escriben en el Brain; la cuenta es de testing y no se cambió contraseña, email ni configuración. La app se cerró una vez por `PACKAGE UPDATED` (GMS/Play), no por fallo; Play Store se desactivó durante la sesión y se reactivó después.

**Device-ID/password de cámara:** no observados en la nube porque la cuenta no tiene dispositivos. Verificado: usuario/contraseña de la **cuenta** llegan en claro a la frontera JNI; el tramo de red observado fue TLS.

**Limitaciones:**

- Burp no completó el MITM (diálogo “Pro-only”); el análisis de red es de metadatos TLS, no de contenido descifrado.
- Frida no enumera `libFunSDK.so` como módulo nativo (carga ARM traducida); hooks nativos y `SuperPasswd` no ejecutados.
- Sin dispositivos en la cuenta no se probaron QR real, P2P, `deviceSuperPassword` ni contraseña de dispositivo.

**Limpieza:** Play Store reactivado, `__handlers__` retirado, Frida/Burp/tcpdump parados. La app y la sesión de testing siguen en el AVD; si se quiere cerrar del todo, `adb shell am force-stop com.mobile.myeye` (y `pm clear` solo si el alumno lo autoriza).

## 11. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-revision-app-agente|Revisión del agente de app]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530|Cámara: Internet, TLS y cloud desde dentro]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-android-re-playbook-xmeye|Playbook Android]]
- [[02-Asignaturas/tmic/recursos/2026-12-10-authn-authz-sofia|Auth/authz Sofia]]
- [[02-Asignaturas/tmic/recursos/2026-12-10-triage-binarios-xm530|Triage de binarios]]
- APK: `02-Asignaturas/tmic/recursos/XMEye_base.apk`
- jadx 1.5.1: <https://github.com/skylot/jadx>
- [[02-Asignaturas/tmic/recursos/2026-12-12-icsee-vs-xmeye|ICSee 7.9.8_G vs XMEye: comparativa]]
