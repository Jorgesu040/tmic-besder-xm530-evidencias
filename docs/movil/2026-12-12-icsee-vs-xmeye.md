---
type: recurso
sigla: TMIC
title: "TMIC · comparativa · ICSee 7.9.8_G vs XMEye 1.6.6.5"
status: revisado
updated: 2026-12-13
sources:
  - "APKM com.xm.csee_7.9.8_G-79830_2arch_7dpi_24lang_8389c7c504e15fa0550749e0faaa56b5_apkmirror.com.apkm (SHA-256 B84730F875ACDFB3C0BD8E5C85AE7B79FD169BBE1C462444B415A365D21197A0)"
  - "base.apk (com.xm.csee 7.9.8_G, versionCode 79830, 88.368.129 B, 7 dex); split_config.arm64_v8a.apk; split_config.armeabi_v7a.apk"
  - "AndroidManifest.xml; res/xml/network_security_config.xml; assets/banner_res/ic_banner_main.png; assets/geo_global_ca.cer"
  - "jadx 1.5.1 (estático, 2026-12-12); aapt2 36.1.0; apksigner 36.1.0"
  - "libFunSDK.so arm64 de ICSee (35.640.040 B) y de XMEye (33.976.072 B)"
  - "02-Asignaturas/tmic/recursos/2026-12-11-nube-app-xmeye-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-revision-app-agente.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-android-re-playbook-xmeye.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530.md"
  - "02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530.md"
  - "Confirmación del alumno, 2026-12-12: ICSee y XMEye comparten credenciales y cuenta [verificado por el alumno]"
  - "02-Asignaturas/tmic/recursos/2026-12-13-capturas-sofia-ghidra.md"
---

# ICSee 7.9.8_G frente a XMEye 1.6.6.5

> Análisis estático del APKM de iCSee (`com.xm.csee`) y comparación con el informe de XMEye (`com.mobile.myeye`). No se ha ejecutado la app, no se ha contactado con servicios del fabricante y no se ha usado ninguna cámara en esta pasada. Las etiquetas distinguen evidencia estática, confirmación del alumno, inferencia y pendiente.

## 1. Resumen

iCSee 7.9.8_G es un cliente **de la misma familia técnica que XMEye**: usa el SDK nativo **FunSDK** (`com.lib.FunSDK`, `libFunSDK.so`), inicializa la nube con `XMCloundPlatformInit`, autentica la cuenta contra `https://rs.xmeye.net/` y gestiona dispositivos con `SysGetDevList`/`SysAddDevice`. La capa Java es distinta (paquete `com.xm.csee`, UI `com.xworld`, clase de aplicación `com.mobile.main.MyApplication`) y la firma es de **XWorld**, no de xmeye.

Hallazgos principales:

- **Mismo backend de cuenta, con alta probabilidad**: ICSee usa `https://rs.xmeye.net/` como `REQUEST_URL` y llama a `FunSDK.SysGetDevList(usuario, contraseña)` igual que XMEye. El UUID de app por defecto es `xmeye`; el `appKey`/`appSecret` se cargan de un blob opaco, no del manifest. [verificado estático]
- **Mismo SDK y mismos símbolos**: ambos `libFunSDK.so` exportan `XMCloundPlatformInit`, `SysGetDevList`, `SysAddDevice`, `EncGeneralDevInfo`, `SetP2PDataEncryptEnable`, `SuperPasswd`/`SuperPasswd01` y la misma familia `XMCloudAPI`/`XMAccountAPI`/`XMServer::CMQTT`. [verificado estático]
- **53 de 58 dominios extraídos del `.so` de ICSee coinciden con XMEye**; los hosts de backend cambian solo de marca (`*.jftechws.com` en ICSee frente a `*.xmcsrv.net` en XMEye) y comparten `secu100.net`, `xmeye.net` y `bcloud365.net`. [verificado estático]
- **El QR de compartir de ICSee también lleva `pwd` y `loginName`** y usa `FunSDK.EncGeneralDevInfo`, el mismo codec que XMEye. En XMEye se demostró que el codec es reversible; en ICSee es [probable] por herencia del mismo símbolo, pendiente de prueba dinámica.
- **TLS más débil en la configuración de ICSee**: `usesCleartextTraffic=true`, sin `android:networkSecurityConfig` enlazado; el XML `res/xml/network_security_config.xml` existe pero **no está referenciado** desde `<application>`. No se encontró pinning ni `TrustManager` propio en Java. [verificado estático]
- **La afirmación del alumno** («mismas credenciales y misma cuenta/base de datos») queda registrada como **[verificado por el alumno]**, no como verificación técnica. La evidencia estática la apoya; la prueba definitiva (login cruzado y misma lista de dispositivos) sigue **[pendiente]**.

## 2. Material y método

| Dato | ICSee | XMEye |
|---|---|---|
| Paquete | `com.xm.csee` | `com.mobile.myeye` |
| Versión | `7.9.8_G` (versionCode 79830) | `1.6.6.5` (versionCode 16650) |
| Etiqueta | iCSee | XMEye |
| Firma | `CN=XWorld` | `CN=xmeye` |
| minSdk / targetSdk | 24 / 37 | 24 / 35 |
| compileSdk | 36 | 35 |
| APK base | 88.368.129 B, 7 `classes*.dex` | 64.273.612 B, 6 dex |
| Nativas en el base | ninguna (`lib/` vacío) | ninguna |
| Split arm64 | `libFunSDK.so` 35.640.040 B + 14 librerías | `libFunSDK.so` 33.976.072 B + `libvrsoft`, `libfisheye`, ML Kit |
| ABIs | arm64-v8a, armeabi-v7a | arm64-v8a, armeabi-v7a |
| Idiomas / dpi | 24 / 7 | 25 / 7 |
| Fecha del APKM | 2026-12-10 | — |

Método: `aapt2 dump badging/xmltree`, `apksigner verify --print-certs`, extracción del APKM con `tar`, decompilación Java con jadx 1.5.1 (`--no-res`) y extracción de cadenas/símbolos del `.so`. jadx agotó memoria al 99 % (7 dex, 40.687 archivos Java); las clases citadas están completas, pero puede haber rutas menores sin decompilar. No se usó `frida`, no se instaló la app y no se hizo tráfico.

## 3. Identidad y relación con XMEye

| Dimensión | ICSee 7.9.8_G | XMEye 1.6.6.5 |
|---|---|---|
| Clase `Application` | `com.mobile.main.MyApplication` | `com.mobile.myeye.MyEyeApplication` |
| UI | `com.xworld.MainActivity`; también `com.xm.kotlin.main.XMMainActivity` | `com.mobile.myeye.*` |
| Login | `com.xworld.activity.account.LoginPageActivity` | `com.mobile.myeye.activity.LoginPageActivity` |
| Añadir cámara | `com.xworld.activity.adddevice.*` (`AddDeviceActivity`, `SnAddDevActivity`, `QuickConfigResultActivity`, BLE/4G/IP) | `AddDeviceBySearchActivity`, `AddDeviceActivity`, `BindXMAccountActivity` |
| SDK | `com.lib.FunSDK` + `libFunSDK.so` | `com.lib.FunSDK` + `libFunSDK.so` |
| Nube | `XMCloundPlatformInit` + `SysGetDevList` + `rs.xmeye.net` | `XMCloundPlatformInit` + `SysGetDevList` + `rs.xmeye.net` |
| QR de compartir | `https://d.jfapp.net/CSee?shareInfo=` | `https://d.xmeye.net/XMEye?shareInfo=` |
| Firma de app | `CN=XWorld` | `CN=xmeye` |

**Interpretación:** no son la misma APK ni el mismo firmware de app; son **publicaciones distintas del mismo ecosistema**. La clase `com.mobile.main.MyApplication` de ICSee y la `com.mobile.myeye.MyEyeApplication` de XMEye no son la misma clase, pero ambas envuelven el mismo `com.lib.FunSDK`. La coexistencia es posible: distinto package y distinta firma, por lo que una no actualiza a la otra. El launcher de ICSee es `com.xworld.activity.welcome.view.WelcomePageActivity` (`exported=true`); el de XMEye no se reauditó.

## 4. La afirmación del alumno: mismas credenciales y misma cuenta

### 4.1 Lo que aporta el alumno

> «ICSee y XMEye usan las mismas credenciales y la misma base de datos/cuenta.»

Se registra como **[verificado por el alumno]** (2026-12-12). Es evidencia de experiencia de uso, no una verificación técnica de este análisis. No se ha reproducido con una cuenta ni con la cámara en esta pasada.

### 4.2 Evidencia estática que la apoya

| Evidencia | Dónde | Estado |
|---|---|---|
| ICSee usa `https://rs.xmeye.net/` como base de cuenta | `com/manager/db/Define.java` (`REQUEST_URL`, `RS_BASE_URL`); `com/manager/account/serverinteraction/AccountServerInteraction.java` | [verificado estático] |
| El login de ICSee llama a `FunSDK.SysGetDevList(usuario, contraseña, 0)` | `com/manager/account/XMAccountManager.java`, método `login` | [verificado estático] |
| Formato de cuenta: usuario/contraseña + `SysGetDevList`; social con `SysGetDevListEx` y prefijos `fb_`/`gg_` | `XMAccountManager.login`/`loginByUnionId` | [verificado estático] |
| App base/OEM: misma familia FunSDK, pero clases de app/UI y firma distintas (`CN=XWorld` vs `CN=xmeye`) | `AndroidManifest.xml` de ambos; `com.mobile.main.MyApplication` vs `com.mobile.myeye.MyEyeApplication` | [verificado estático] |
| XMEye usa el mismo host y la misma llamada | Informe XMEye §10: `SysGetDevList(2, <usuario>, <contraseña>, 0)` y `rs.xmeye.net:443` | [verificado] |
| ICSee inicializa la nube con `XMCloundPlatformInit` y UUID por defecto `xmeye` | `com/mobile/main/MyApplication.java:697`; `g3/g.java` (`f47995a = "xmeye"`) | [verificado estático] |
| XMEye usa `APP_UUID=xmeye` en el manifest | `AndroidManifest.xml` de XMEye; informe XMEye §5.1 | [verificado] |
| ICSee firma con el mismo esquema `MD5(X || reverse(permutación(X)))` | `com/utils/SignatureUtil.java`; comparado con `E6.c.b` de XMEye | [verificado estático] |
| ICSee usa el mismo `EncGeneralDevInfo`/`DecGeneralDevInfo` para QR | `com/xworld/dialog/DevQrCodeDlg.java`; `com/lib/FunSDK.java` | [verificado estático] |
| 53/58 dominios nativos coinciden; los de backend cambian solo de marca | `libFunSDK.so` de ambos; comparación de cadenas | [verificado estático] |

### 4.3 Qué se puede afirmar y qué no

- **Mismo host de cuenta y mismo mecanismo de login**: [verificado estático]. La cuenta se autentica en `rs.xmeye.net` mediante el SDK nativo, no en un backend propio de ICSee.
- **Mismo UUID de plataforma (`xmeye`) y mismo esquema de firma**: [verificado estático]. Esto es consistente con una misma plataforma de cuentas.
- **Misma base de datos lógica del servidor**: [probable], no verificable solo con el APK. El APK no contiene la base de datos; solo el cliente.
- **Las mismas credenciales aceptadas en ICSee**: [probable] y respaldado por la experiencia del alumno; falta la prueba de login cruzado.
- **La misma lista de dispositivos**: [pendiente]. Es la prueba dinámica más directa y de bajo riesgo: iniciar sesión en ICSee con la cuenta ya usada en XMEye y comparar la lista, sin añadir ni borrar dispositivos.
- **Mismas credenciales de dispositivo (`admin`/contraseña local)**: [pendiente]. El QR y `DevGetLocalPwd` son el mismo mecanismo, pero la sincronización local entre apps no se ha probado.

**Conclusión:** la afirmación del alumno es coherente con el código y con el backend observado; se puede presentar como **«compatible y muy probablemente la misma cuenta»**, no como «misma base de datos verificada». La verificación técnica requiere el login cruzado.

## 5. SDK, nativas y inicialización de nube

### 5.1 FunSDK

Ambas apps cargan `libFunSDK.so` desde el split arm64. La librería de ICSee es más nueva y unos 1,66 MB mayor, pero conserva el mismo conjunto de métodos JNI:

```text
XMCloundPlatformInit, SysInitNet, SysGetDevList, SysAddDevice,
SysBindingAccount, EncGeneralDevInfo, DecGeneralDevInfo,
EncDevInfo, DecDevInfo, SetP2PDataEncryptEnable,
GetVersionInfo, SuperPasswd, SuperPasswd01
```

ICSee añade `FunSDK.hello(String, String, String, String)` (nativa), que XMEye no declara en `com/lib/FunSDK.java`. Esa función se usa para transformar un blob de configuración camuflado como PNG en JSON (`cnAndroid`, `localData`, `oauth`). [verificado estático]

Símbolos nativos compartidos: `XMCloudAPI::IXMCloud`, `XMAccountAPI::IXMAccount`, `XMServer::CMQTT`, `CDataCenter::InitP2PServer`, `CJVSSServer::GetDevLoginEncToken`, `XAES`, `SuperPasswd`, `SuperPasswd01`, `CDevUpgradeFileV2`. [verificado estático]

### 5.2 Credenciales de aplicación

| App | UUID | appKey/appSecret | movecard | Evidencia |
|---|---|---|---|---|
| XMEye | `xmeye` | En claro en el manifest (valores ya redactados en el Brain) | 3 | `AndroidManifest.xml`; informe XMEye §5.1 |
| ICSee | `xmeye` por defecto | Blob opaco `assets/banner_res/ic_banner_main.png`, transformado por `FunSDK.hello`; JSON `cnAndroid` | 2 por defecto, configurable | `g3/g.java` (`D/E/F/G`, `z1`, `t`); `MyApplication:697` |

En ICSee no hay meta-data `APP_UUID`/`APP_KEY`/`APP_SECRET` en el manifest. `XMFunSDKManager` tiene una ruta que exigiría esas meta-data y lanzaría `RuntimeException`, pero `MyApplication` no la usa: llama directamente a `XMCloundPlatformInit(g.D(), g.E(), g.F(), g.G())`. `D()` devuelve `temp_app_uuid_` o `"xmeye"`; `E()`/`F()` devuelven `temp_app_key_`/`temp_app_secret_` o los valores de `cnAndroid`; `G()` devuelve `temp_app_move_card_` o `2`.

El blob `ic_banner_main.png` tiene 1.004 B, **no empieza con la firma PNG** y no contiene JSON legible; es un contenedor cifrado/ofuscado. No se ha descifrado ni se reproducen valores. [verificado estático: mecanismo; secretos no extraídos]

### 5.3 Firma de API

`com/utils/SignatureUtil.java` reproduce el mismo algoritmo corregido de XMEye:

```text
X = uuid + key + secret + value
A = permutación de X según movecard
D = X || reverse(A)
firma = MD5(D) en hexadecimal
```

Se usa, por ejemplo, en `checkQrCodeForPcLogin` contra `rs.xmeye.net/qr/authorize/...`. Es el mismo esquema, no un HMAC; con `appKey`/`appSecret` se pueden generar firmas. [verificado estático] El `movecard` por defecto de ICSee es 2 y el de XMEye 3; ambos pueden venir de configuración.

## 6. Endpoints y red

### 6.1 Java (verificado estático)

| Host | Uso | Evidencia |
|---|---|---|
| `https://rs.xmeye.net/` | cuenta, login, QR de login de PC, share | `Define.REQUEST_URL`; `AccountServerInteraction.URL`; `XMAccountManager.login` |
| `https://rs.jftechws.com` | servicios regionales/IDR | `IDRVisitorActivity`; lista de hosts Java |
| `https://rs.jftechws.ru` | variante Rusia | `CountryItem.getAmsUrl()` |
| `https://fdbs.jftechws.com/` | FDBS | `Define.FDBS_BASE_URL` |
| `https://rds.bcloud365.net` / `rds-test` | almacenamiento en nube | `Define.RDS_BASE_URL` |
| `https://jfdrive.bcloud365.net` | cloud drive (subida/descarga, álbum) | `T6/h.java`; lista de URLs |
| `https://jvss.jftechws.com` | JVSS (tipos de dispositivo, ficheros) | lista de URLs Java |
| `https://aisvr-new.bcloud365.net` | Alexa / asistentes | `ThirdServiceActivity`; deep links del manifest |
| `https://d.jfapp.net/CSee?shareInfo=` | QR de compartir dispositivo | `DevQrCodeDlg`; `DevShareQrCodeInfo` |
| `https://tools.xmeye.net/deviceSuperPassword?text=&uuid=&appkey=` | recuperación de super password | `XUtils.java:838`; `g3/g.java:1754` |
| `https://caps.jftechws.com` | capacidades del dispositivo | lista de hosts Java; mismo host que XMEye |
| `https://pairing.jftechws.com` | emparejamiento | lista de hosts Java |
| `https://ams.jftechws.com` | AMS | lista de hosts Java |
| `https://line-pms.xmeye.net/line-notify/login.do` | notificaciones LINE | `LocalSettingFragment` |
| `http://m.xm030.com/user/act/...` | verificación de producto | `VerifiProductActivity` (HTTP claro) |
| `https://app.xmeye.net`, `promotion.jftechws.com`, `app-support.jftech.com` | soporte, promoción, ads | lista de hosts Java |

### 6.2 Nativas (cadenas de `libFunSDK.so`)

| Host / puerto | Uso | ICSee | XMEye |
|---|---|---|---|
| `xmcloud.xmsecu.com:80` | nube/base | sí | sí |
| `access-alc.secu100.net:6503` (HTTPS) / `:6603` (HTTP) | acceso/relay | sí | sí |
| `shadow.secu100.net:6516` / `:6616` | shadow/relay | sí | sí |
| `new-shadow-server.secu100.net:8386` | shadow nuevo | sí | sí |
| `upgrade.secu100.net:9083` / `:8083` | upgrade | sí | sí |
| `upgrade.jftechws.com:9083` / `:8083` | upgrade de marca | sí | sí |
| `jfmq-v2.jftechws.com:1883` | MQTT | sí | — |
| `jfmq-v2.xmcsrv.net:1883` | MQTT | — | sí |
| `jvss.jftechws.com` / `jvss.xmcsrv.net` (80/443) | JVSS | sí | sí |
| `viot-ws.jftechws.com` / `viot-ws.xmcsrv.net` (80/443) | WebSocket VIoT | sí | sí |
| `pub-cfg`, `pub-dsm`, `pub-dss-hls`, `pub-logweb`, `pub-pms-pic`, `pub-status` `.secu100.net` | configuración/estado/DSS | sí | sí |
| `vmscloud.xmeye.net`, `xmcfs-cdn.xmeye.net`, `voes.bcloud365.net` | nube/CDN | sí | sí |

**Solapamiento:** 53 de 58 dominios de ICSee aparecen también en XMEye; los cinco exclusivos de ICSee son `ams-b.jftechws.com`, `ams.jftechws.com`, `jfmq-v2.jftechws.com`, `jvss.jftechws.com` y `viot-ws.jftechws.com`. Los seis exclusivos de XMEye son las variantes `xmcsrv.net` (`jfmq-v2`, `jvss`, `viot-ws`), `rs.xmeye.net`, `rs-b.xmeye.net` y `pub-token.xmeye.net`. La cifra incluye dominios de librerías/estándares; en los hosts de backend el patrón es el mismo con cambio de marca. [verificado estático]

No se ha observado tráfico. En las cadenas nativas aparecen URLs HTTP claras como `http://xmcloud.xmsecu.com:80`, `http://access-alc.secu100.net:6603` y varias de JVSS/VIoT en `:80`; el login de cuenta de XMEye se observó por TLS a `rs.xmeye.net:443`, y ICSee declara ese mismo host HTTPS. [verificado estático; tráfico de ICSee pendiente]

DNS/P2P: `MyApplication` usa `InitExV2(..., p2pDns, 8765)` si el país tiene `p2pDns`; en RU fija `SetDNSServers("<dns-publico-ru>")`. [verificado estático]

## 7. TLS, pinning y secretos

### 7.1 Configuración de red

| Comprobación | ICSee | XMEye |
|---|---|---|
| `usesCleartextTraffic` | `true` | `true` |
| `android:networkSecurityConfig` en `<application>` | **no** | sí (`@0x7f160008`) |
| XML de network security | existe, pero **no referenciado** | referenciado; solo `127.0.0.1` con `cleartextTrafficPermitted=false` |
| `allowBackup` | `true` | `false` |
| Pinning Java | no encontrado | no encontrado |
| `TrustManager` propio | no encontrado en paquetes de la app | no encontrado |

El `res/xml/network_security_config.xml` de ICSee contiene un `base-config` con `cleartextTrafficPermitted=true` y una excepción de CAs de usuario para dominios de ByteDance (`i.snssdk.com`, `is.snssdk.com`, `pangolin.snssdk.com`, etc.). **Pero el manifest no lo enlaza**: no hay atributo `android:networkSecurityConfig`. No se encontró otra ruta que lo cargue; por tanto, la política efectiva es la default de Android para target 24+ (CAs de sistema) más `usesCleartextTraffic=true`; el XML es un resto/asset no aplicado. [verificado estático]

Consecuencia práctica: aunque no hay pinning Java, una CA instalada como **usuario** no basta para `rs.xmeye.net`; para MITM haría falta CA de **sistema** (AVD rooteado) o parchear la confianza. El tráfico HTTP claro sí está permitido por `usesCleartextTraffic=true`. [verificado estático; prueba dinámica pendiente]

### 7.2 Pinning y nativas

No se encontró `CertificatePinner`, `X509TrustManager` propio, `HostnameVerifier` propio ni `sslSocketFactory` en `com.xworld`, `com.manager`, `com.mobile`, `com.lib` o `com.xm`; las apariciones de esas clases están en `okhttp3` y en SDK de terceros. [verificado estático]

`libFunSDK.so` usa OpenSSL (`SSL_CTX_new`, `SSL_get_peer_certificate`, `CXHttpsNet::SslCertificate`) y tiene su propia pila TLS para nube/P2P. No se ha determinado si valida el certificado del servidor, si acepta cualquier certificado o si hace pinning nativo; sería el siguiente paso con hooks nativos. [pendiente]

### 7.3 Secretos y almacenamiento

- **XMEye**: `APP_KEY`/`APP_SECRET` en claro en el manifest; ya documentado y redactado en el Brain. [verificado]
- **ICSee**: sin `APP_*` en el manifest; `appKey`/`appSecret` en el blob opaco `assets/banner_res/ic_banner_main.png`, transformado por `FunSDK.hello`; UUID por defecto `xmeye`. [verificado estático; valores no extraídos]
- **Clave AES estática** en `com/xm/data/PrivateData.java` para el QR de login de PC (`QR_CODE_LOGIN_KEY`). Presencia verificada; valor no reproducido. [verificado presencia]
- **`assets/geo_global_ca.cer`**: certificado `GeoTrust Global CA` (caducado en 2022), no es un pin privado ni una CA propia. [verificado]
- **Logging HTTP**: `BaseUrlManager` construye OkHttp con `HttpLoggingInterceptor.Level.BODY`; puede volcar cuerpos de peticiones/respuestas (tokens, credenciales) al log. [verificado estático; visibilidad en release pendiente]
- **Log de contraseña de dispositivo**: `AisvrBindHelper.java:628` registra `DevGetLocalUserName` y `DevGetLocalPwd` con `LogUtils.debugInfo`; `com/utils/LogUtils.java` tiene el switch a `true` y llama a `FunSDK.Log`; `MyApplication` inicializa `LogInit(..., log.txt, nivel 2/3)`. [verificado estático; CWE-532, impacto probable]
- **Ofuscación**: Java parcialmente ofuscado (`g3`, `W6`, `E6`), con nombres de app legibles; `libFunSDK.so` conserva símbolos C++ (`XMCloudAPI`, `SuperPasswd`); `libpglarmor.so` y `libapminsight*.so` sugieren hardening/APM de terceros. [verificado presencia; función no analizada]

## 8. QR, emparejamiento y nube

`DevQrCodeDlg` construye un `DevShareQrCodeInfo` con:

```text
devId, devType, userId, loginName, pwd, shareTimes, permissions, dt, devName, username
```

`loginName` y `pwd` salen de `FunSDK.DevGetLocalUserName`/`DevGetLocalPwd`; después se serializa a JSON y se codifica con `FunSDK.EncGeneralDevInfo`, quedando embebido en la URL:

```text
https://d.jfapp.net/CSee?shareInfo=<blob>
```

Es el mismo patrón que XMEye (`d.xmeye.net/XMEye?shareInfo=`), con la diferencia del dominio de marca y campos adicionales (`permissions`, `dt`, `username`). El manifest de ICSee declara `DEVICE_SHARE_URL=http://d.jfapp.net/CSee`, pero el código de share usa `https://d.jfapp.net/CSee?`; no se observó uso del valor HTTP para el blob. La generación es **local**: `g3.g.l` usa el codificador ZXing y pinta el bitmap, no hace una petición HTTP. El blob viaja dentro de la URL del QR y solo lo recibiría `d.jfapp.net` si alguien escanea/abre esa URL. En XMEye se verificó dinámicamente que `EncGeneralDevInfo` es reversible y maleable, sin cifrado real; en ICSee se usa el mismo símbolo nativo, por lo que el riesgo es **[probable]** y debe confirmarse con una cámara propia. [XMEye verificado; ICSee probable]

> **Matiz sobre XMEye §4.2:** la generación local de ICSee sugiere que `s.g` de XMEye también podría ser un generador de QR local y no una petición al servidor. Esa conclusión de XMEye no se ha reauditado en esta pasada; queda **[pendiente]**.

Otras salidas:

- **Feedback**: `FeedbackWebViewActivity.java:782` incluye `EncGeneralDevInfo` (con `pwd`) en el bean/JSON de feedback; si se envía el formulario, el backend de feedback recibe el blob. [verificado estático: inclusión; envío probable]
- **Alexa**: `ThirdServiceActivity` construye una URL de vinculación en `aisvr-new.bcloud365.net` con `username` y `password` como query params; antes los cifra con `FunSDK.EncAesEcb128` y una clave estática (`AbstractC2423a.a()`). No es texto plano, pero sigue siendo una credencial en URL. [verificado estático; impacto probable]
- **Nube**: ICSee añade `rds.bcloud365.net`, `jfdrive.bcloud365.net`, `aisvr-new.bcloud365.net`, `jvss.jftechws.com`; XMEye comparte `secu100.net` y `xmeye.net`, pero usa `xmcsrv.net` para MQTT/JVSS/VIoT. [verificado estático]

P2P: `MyApplication` lee `P2P_Data_Encrypt_Enable_new` (por defecto 1) y llama a `FunSDK.SetP2PDataEncryptEnable(j10)`; el usuario puede desactivarlo. Es el mismo comportamiento documentado en XMEye. [verificado estático]

## 9. Diferencias funcionales

| Área | ICSee | XMEye |
|---|---|---|
| Cuenta | Login XM + login social explícito (Google/Facebook/LINE/WeChat); `SysGetDevListEx` con prefijos `fb_`/`gg_` | Cuenta XM; `SysGetDevList` (no se auditó login social) |
| Añadir cámara | SN, QR, búsqueda LAN, AP, BLE, 4G, base station, IP | SN, QR, búsqueda LAN |
| Ecosistema | Alexa, Google Home, DuerOS, cloud drive, AI events | Nube/P2P/DSS clásicos |
| QR | `d.jfapp.net/CSee`; share, transfer, shareKey | `d.xmeye.net/XMEye`; share |
| Publicidad/analytics | Muy cargado: AnyThink/TopOn, Pangle, Facebook, Google, AppMetrica, APM (`libapminsight*`) | Más contenido, pero menos SDK de ads |
| Permisos | 48, incluidos calendario, `WRITE_SETTINGS`, `ACCESS_LOCAL_NETWORK`, `AD_ID` | 33 |
| Tamaño | 88,4 MB base, 7 dex | 64,3 MB base, 6 dex |
| targetSdk | 37 | 35 |

No se ha hecho un diff funcional de pantallas ni de flujos; la tabla es estática (manifest + clases + hosts). La app concreta recomendada para el XM530 no se puede decidir solo con el APK: XMEye es la que el Brain tiene probada; ICSee es un cliente hermano. El manual/etiqueta de la cámara es la autoridad. [probable]

## 10. Implicaciones para el laboratorio

1. **Coexistencia**: ICSee (`com.xm.csee`, firma XWorld) y XMEye (`com.mobile.myeye`, firma xmeye) pueden instalarse a la vez; no se actualizan entre sí.
2. **Prueba de cuenta compartida**: instalar ICSee en el AVD, iniciar sesión con la cuenta de testing ya usada en XMEye y comparar la lista de dispositivos. No añadir, borrar ni cambiar dispositivos sin autorización. Si aparece la misma cámara, se confirma la parte funcional de la afirmación del alumno. [pendiente]
3. **QR**: generar un QR de compartir solo con la cámara propia, decodificarlo localmente y comprobar `pwd`/`loginName`; no publicarlo ni abrir la URL `d.jfapp.net` desde una cuenta real. El QR de ICSee usa el mismo codec que XMEye. [pendiente]
4. **P2P**: comprobar el valor por defecto de `P2P_Data_Encrypt_Enable_new` y el efecto de `SetP2PDataEncryptEnable(0)` en el canal; el APK lo deja configurable. [pendiente]
5. **TLS**: para MITM Java hace falta CA de sistema en AVD rooteado; no basta CA de usuario. `usesCleartextTraffic=true` permite HTTP claro en rutas que lo usen. El pinning nativo de `libFunSDK.so` sigue sin evaluar. [verificado estático; dinámico pendiente]
6. **Nativas**: ICSee tiene el mismo problema de traducción ARM que XMEye en el AVD x86_64; para hooks de `libFunSDK.so` conviene un AVD ARM64 o un dispositivo físico. [pendiente]
7. **Superficie extra**: ICSee añade ads, asistentes, cloud drive, login social y backup; no conviene usarlo como baseline del laboratorio sin aislar esas rutas. XMEye sigue siendo la referencia documentada.

## 11. Hallazgos de seguridad (estado separado)

| Hallazgo | CWE | Estado | Comentario |
|---|---|---|---|
| `usesCleartextTraffic=true` y XML de network security no referenciado | CWE-319 | [verificado estático] | La política efectiva permite HTTP; el XML es un resto |
| Sin pinning ni `TrustManager` propio en Java | CWE-295 | [verificado estático; nativo pendiente] | MITM posible con CA de sistema; nativo sin evaluar |
| QR con `pwd`/`loginName` y codec reversible | CWE-522 | [XMEye verificado; ICSee probable] | Mismo `EncGeneralDevInfo`; probar con cámara propia |
| QR con blob en URL de `d.jfapp.net` e incluido en feedback | CWE-200/CWE-522 | [verificado estático] | La generación es local; el servidor ve el blob si se abre la URL; el feedback lo incluye al enviar |
| Contraseña local del dispositivo en log nativo | CWE-532 | [verificado estático; impacto probable] | `AisvrBindHelper` → `FunSDK.Log` → `log.txt` |
| Credenciales de cuenta cifradas en URL de Alexa | CWE-598 | [verificado estático; impacto probable] | AES-ECB con clave estática; no se reproduce la clave |
| `allowBackup=true` sin reglas de extracción | CWE-312/CWE-200 | [verificado manifest; impacto probable] | XMEye lo tiene a `false` |
| Credenciales de app en blob opaco | CWE-798 (material embebido) | [verificado mecanismo; secretos no extraídos] | Mejor que el manifest en claro de XMEye, pero no es un límite de seguridad |
| `SuperPasswd`/`SuperPasswd01` presentes en el `.so` | CWE-798/CWE-640 | [verificado símbolos; alcanzabilidad pendiente] | Heredado de XMEye; no probado |
| Componentes exportados y deep links | CWE-926 | [no evaluado] | Requiere auditoría de intents; fuera de esta pasada |

No se afirma que ICSee sea vulnerable por una cadena o un permiso. Los estados anteriores describen presencia y mecánica; el impacto real requiere prueba dinámica y, en varios casos, la cámara propia.

## 12. Limitaciones

- Análisis **solo estático**: no se ejecutó ICSee, no se inició sesión, no se contactó con `rs.xmeye.net` ni con ningún servicio del fabricante.
- jadx 1.5.1 agotó memoria al 99 % (7 dex, 40.687 archivos); las clases citadas están completas, pero puede haber rutas menores no decompiladas.
- `libFunSDK.so` se analizó por cadenas y símbolos, no con reversing completo; la validación TLS/pinning nativa queda pendiente.
- No se descifró `assets/banner_res/ic_banner_main.png`; no se compararon `appKey`/`appSecret` de ICSee con los de XMEye. La conclusión de «misma cuenta» se basa en host, UUID, llamada JNI y esquema de firma, no en el secreto de app.
- No se puede verificar la base de datos del servidor desde el APK; «misma BD» es [probable], no [verificado].
- El APKM es una publicación de APKMirror; la firma `CN=XWorld` es válida, pero no se comparó con una instalación de Play Store.
- No se auditaron intents/componentes exportados, WebViews, deep links ni la lógica de permisos en runtime.
- `assets/dic` y otros blobs no se analizaron; no se reproducen claves, tokens, IDs de terceros ni credenciales.

## 13. Pendientes

1. Login cruzado con la misma cuenta en ICSee y comparación de la lista de dispositivos (sin añadir/borrar).
2. Confirmar con la cámara propia si ICSee visualiza, reproduce y controla el XM530 igual que XMEye.
3. Generar y decodificar un QR de compartir de ICSee con la cámara propia; verificar `pwd`/`loginName` y la petición a `d.jfapp.net`.
4. Probar `SetP2PDataEncryptEnable(0/1)` y el canal P2P con la cámara propia.
5. Repetir el dinámico en ARM64 (AVD o físico) para enganchar `libFunSDK.so` y comprobar pinning/validación TLS nativa.
6. Comparar, sin exponer secretos, si el `appKey`/`appSecret` de ICSee coincide con el de XMEye (hash del valor, no el valor).
7. Revisar la alcanzabilidad de `SuperPasswd`/`SuperPasswd01` y las rutas de token AES en ICSee.
8. Auditar componentes exportados, deep links (`aisvr-new.bcloud365.net`, `d.jfapp.net`) y WebViews si se amplía el alcance.

## 14. Referencias

- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-app-xmeye-xm530|XMEye 1.6.6.5: nube, emparejamiento y credenciales]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-revision-app-agente|Revisión del agente de app XMEye]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-android-re-playbook-xmeye|Playbook Android XMEye]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-camara-internet-tls-xm530|Cámara: Internet, TLS y cloud desde dentro]]
- [[02-Asignaturas/tmic/recursos/2026-12-11-nube-dss-plano-xm530|Nube DSS: plano]]
- APKM: `com.xm.csee_7.9.8_G-79830_2arch_7dpi_24lang_8389c7c504e15fa0550749e0faaa56b5_apkmirror.com.apkm` (SHA-256 `B84730F8…97A0`)
- APK XMEye: `02-Asignaturas/tmic/recursos/XMEye_base.apk`
- jadx 1.5.1: <https://github.com/skylot/jadx>

## 15. Capturas para la memoria y alcance vigente

- TMIC, 2026-12-13: el alumno confirma que ICSee es la aplicación incluida en el alcance de la memoria. Fuente y alcance: instrucción del alumno en este chat; la confirmación no valida las hipótesis técnicas de esta comparativa. [verificado]
- TMIC, 2026-12-13: el [[02-Asignaturas/tmic/recursos/2026-12-13-capturas-sofia-ghidra|índice de figuras]] incorpora 17 capturas nuevas de ICSee, numeradas 80–96, obtenidas en JADX 1.5.6 y Ghidra. Las figuras 93–95 proceden de su propia libFunSDK.so; las imágenes de XMEye se conservan como antecedentes. Direcciones, clases, huellas y versiones limpias y anotadas constan en la galería y sus manifiestos. [pendiente]
- TMIC, 2026-12-13: las figuras 81–82 muestran que la URL shareInfo se entrega a un generador local de bitmap QR. La expectativa del pendiente 3 sobre una petición a d.jfapp.net no debe interpretarse como un envío ya observado ni como consecuencia automática de generar el QR. Las capturas solo documentan el código existente; no añaden una prueba dinámica. [pendiente]
