---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de lógica de libXMcrypto.so (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/lib/libXMcrypto.so"
temas: [firmware, ingenieria-inversa, criptografia, hwid]
status: pendiente
updated: 2026-12-06
sources:
  - "ELF /usr/lib/libXMcrypto.so, SHA-256 6c64c616eccde0d7d3dd2a028bf451b5d3df445f4eb647aae328af6f033318dd, cotejado contra el inventario el 2026-12-06"
  - "Descompilación estática con radare2 5.5.0 en WSL (pdc/pdf); binario con símbolos (no stripped)"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de lógica de libXMcrypto.so (BESDER)

**Conclusión principal: la "criptografía" de XiongMai no usa ninguna primitiva criptográfica real. El cifrado es una ofuscación XOR/NOT con constantes fijas, el relleno es `rand()` y la integridad es CRC32 y MD5 sin clave. No hay clave secreta, ni MAC con clave, ni firma asimétrica. Esto explica por qué `upgrader` no autentica el firmware: la plataforma no dispone de una primitiva de firma.** Continúa el análisis de [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]].

## Identificación

- TMIC, 2026-12-06: `/usr/lib/libXMcrypto.so`, ELF ARM, biblioteca dinámica, con símbolos (no stripped), 146 funciones; SHA-256 `6c64c616…f033318dd` coincidente con el inventario. [verificado]
- TMIC, 2026-12-06: no importa ninguna biblioteca ni símbolo criptográfico (no hay AES, DES, RC4, RSA, openssl ni mbedTLS); sus importaciones de uClibc son memcpy/memset/rand/srand/time, ficheros, ioctl, shm y mutex. Fuente: tabla de importaciones de `libXMcrypto.so`. [verificado]
- TMIC, 2026-12-06: el binario filtra una ruta de compilación del fabricante: `/home/jinze/BR/buildroot-2014.08/output/build/host-gcc-final-4.9.2/build/arm-xm-linux-uclibcgnueabi/libgcc`. Fuente: cadenas de `libXMcrypto.so`. [verificado]
- TMIC, 2026-12-06: los datos protegidos son HWID, OEM y activación, guardados en `/mnt/custom/hwid.conf` y `/mnt/mtd/Config/DevDesc` (objetos `g_hwid`, `g_dvr_hwinfo`, `g_cryptotype`). Fuente: cadenas y símbolos de `libXMcrypto.so`. [verificado]

## El esquema de cifrado

- TMIC, 2026-12-06: `CryptoEncrypt_OR` (0x83a0) transforma cada byte como `out = ~byte` y, para el slot 3, además `^0x5a`, con un reordenamiento de posiciones por tabla; son constantes fijas sin clave. Fuente: `CryptoEncrypt_OR`. [verificado]
- TMIC, 2026-12-06: `CryptoDecrypt_OR_Check` (0x7b68) "verifica" transformando `(byte-1) ^ 0xa5` y comparándolo con el valor almacenado; es una transformación de constante fija, no un MAC, y es trivial de reproducir. Fuente: `CryptoDecrypt_OR_Check`. [verificado]
- TMIC, 2026-12-06: `CryptoEncrypt` (0x84b0) copia el HWID de entrada (0x100 bytes), rellena 0x400 bytes con `rand()%0xff`, aplica las transformaciones OR por cuatro slots, escribe una cabecera fija `0xD2 0xD4` (`~0x2d`, `~0x2b`) y añade un CRC32 (`xmcrc32`) sobre 0x3fc bytes. Fuente: `CryptoEncrypt`. [verificado]
- TMIC, 2026-12-06: `CryptoDecrypt` (0x7e18) son envoltorios con `printf` de depuración ("or_sel=%d") sobre las variantes OR. Fuente: `CryptoDecrypt`. [verificado]
- TMIC, 2026-12-06: `CryptoCheck` (0x4ad4) es un stub que ejecuta `r0=0; bx lr`, es decir devuelve 0 sin comprobar nada. Fuente: `CryptoCheck`. [verificado]
- TMIC, 2026-12-06: `XM_MD5_Init`/`Update`/`Final` implementan MD5 estándar, usado como resumen sin clave; `crc32_table` y `xmcrc32` son el CRC32 reflejado ya documentado. Fuente: símbolos de `libXMcrypto.so`. [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: no existe confidencialidad real; el "cifrado" es ofuscación XOR/NOT con constantes conocidas (`0x5a`, `0xa5`, complemento), reproducible por cualquiera que lea el binario. Fuente: `CryptoEncrypt_OR`, `CryptoDecrypt_OR_Check`, `CryptoEncrypt`. [verificado]
- TMIC, 2026-12-06: no existe autenticidad; la integridad se apoya en CRC32 y MD5 sin clave, ambos forjables al recalcularlos; no hay MAC con clave ni firma. Esto concuerda con la ausencia de firma en `upgrader`. Fuente: `CryptoEncrypt`, `XM_MD5_*`. [verificado]
- TMIC, 2026-12-06: `CryptoCheck` no comprueba nada (devuelve 0), por lo que cualquier llamador que confíe en su resultado como validación acepta siempre. Su uso efectivo por otros binarios queda por rastrear. Fuente: `CryptoCheck`. [pendiente]
- TMIC, 2026-12-06: el relleno con `rand()` (con `srand`/`time` importados) no aporta seguridad y es predecible si se conoce la siembra; en cualquier caso no protege los datos. Fuente: `CryptoEncrypt`. [supuesto]

## Cobertura e inventario

- TMIC, 2026-12-06: de 146 funciones, ~60 son exportadas con nombre; se decompilaron las del núcleo criptográfico (`CryptoEncrypt`, `CryptoEncrypt_OR`, `CryptoDecrypt`, `CryptoDecrypt_OR_Check`, `CryptoCheck`) y se clasificaron el resto por nombre y símbolo. Fuente: `is`/`afl` de `libXMcrypto.so`. [verificado]
- TMIC, 2026-12-06: familias de funciones exportadas — cifrado/verificación: `CryptoEncrypt[_OR|_CRC|_MD5|_Special]`, `CryptoDecrypt[_OR|_OR_Check|_CRC|_CRCALL|_MD5]`, `Crypto_Burn_Encrypt`, `CryptoDecryptFlashData`, `CryptoEncryptFlashData`, `CryptoDecryptGetDataFlag`, `CryptoDirectGetFlashData`; HWID/activación/OEM: `GetHWIDFromXMmtd`, `SetHWIDToXMmtd`, `CryptoReadHWID`, `CryptoSetHWIDInfo`, `CryptoCheckHWID`, `CryptoBurnHWID[Activation|Nat|Mode]`, `CryptoBurnMacActivation`, `CryptoBurnOEMInfo`, `CryptoDirectGetMac`; hash/crc: `XM_MD5_*`, `crc32_table`, `xmcrc32`; soporte: listas enlazadas (`*Linklist`), bloqueo de flash (`Flash_Lock`/`Flash_UnLock`/`Flash_GetLockVersionV2`), fecha (`Xm*Date*`), info de dispositivo (`SystemGet*`, `show_dvr_info`, `CryptoGetDevInfo`, `CryptoGetHiChipType`). Fuente: `libXMcrypto.so`. [verificado]

## Limitaciones

- TMIC, 2026-12-06: descompilación estática con radare2 5.5.0 sin pseudo-C externo; no se ejecutó el binario. El uso efectivo de cada función por `Sofia` u otros binarios (en especial de `CryptoCheck`) requiere rastreo entre binarios y queda pendiente. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|Auditoría de upgrader]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier de candidatos]] · inventario `2026-12-04-inventario-candidatos-firmware.xlsx`.
