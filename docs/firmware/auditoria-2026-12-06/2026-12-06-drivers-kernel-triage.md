---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Triage de los drivers de kernel (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/lib/modules"
temas: [firmware, kernel, driver, triage, mmap, ioctl]
status: pendiente
updated: 2026-12-06
sources:
  - "Módulos .ko de /usr/lib/modules; análisis estático con radare2 5.5.0 en WSL (is, af/pdf en Thumb); módulos no cargados"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Triage de los drivers de kernel (BESDER)

**Conclusión principal: de todos los módulos propios de XiongMai, solo `mmz.ko` presenta el fallo de validación (mapeo de memoria física sin acotar, ver [[02-Asignaturas/tmic/recursos/2026-12-06-mmz-kernel-auditoria-logica|mmz]]). Los drivers de medios/periféricos exponen a espacio de usuario solo `ioctl` con `__copy_from_user` (patrón estándar con `access_ok`), y el único otro `mmap` con `remap_pfn_range` (`xm530_isp`) mapea páginas que el propio kernel asigna, no una dirección elegida por el usuario, por lo que es seguro.** Cierra el objetivo de los módulos de kernel.

## Método

- TMIC, 2026-12-06: se revisó cada `.ko` por sus símbolos (`is`) para localizar manejadores `*_mmap` y `*_ioctl` y los imports de riesgo (`remap_pfn_range`, `__arm_ioremap`, `__copy_from_user`), y se desensambló el `mmap` de los dos únicos módulos que importan `remap_pfn_range` (`mmz`, `xm530_isp`). Fuente: `modules/`. [verificado]

## Resultado del triage

- TMIC, 2026-12-06: único módulo con `mmap` + `remap_pfn_range` que toma la dirección del `vm_pgoff` del usuario sin acotar: `mmz.ko` (`mmz_mmap`). Es el fallo documentado en su ficha. Fuente: [[02-Asignaturas/tmic/recursos/2026-12-06-mmz-kernel-auditoria-logica|mmz]]. [verificado]
- TMIC, 2026-12-06: `xm530_isp.ko` (`isp_mmap`, 0xe8) también usa `remap_pfn_range`, pero obtiene las páginas con `__alloc_pages_nodemask` (asignación del kernel) y las mapea; no mapea una dirección física elegida por el usuario. Patrón de buffer asignado por el driver: sin fallo de acotación. Fuente: `xm530_isp.ko` `isp_mmap`. [verificado]
- TMIC, 2026-12-06: los demás drivers de captura/salida/región/códec exponen solo `ioctl` con `__copy_from_user`/`__copy_to_user` (`xm530_vi`/`vo`/`h264`/`rgn`/`vdec`, `xm650_vi`/`rgn`/`ahd_vi`, `xm_i2c`, `log`, `xm_i2s`); siguen el patrón estándar del kernel (comprobación `access_ok` antes de copiar, como se verificó en `mmz_ioctl`). No se observa superficie de mapeo de memoria arbitraria. Fuente: símbolos de los módulos. [verificado]
- TMIC, 2026-12-06: `gpio_i2c`, `acodec`, `xm_rtc` exponen `ioctl` sin `copy_from_user` (comandos sin estructura de usuario); `lcd`, `xm_ir`, `xm_usb0`, `sdio0_sd` no exponen `ioctl` ni `mmap` propios. Los módulos de wifi/USB (`cfg80211`, `xm713g`, `dwc2`, `bridge`, `stp`, `llc`, `wifi_pdn`) son de stock de Linux, fuera del foco de este triage. Fuente: símbolos de los módulos. [verificado]

## Limitaciones

- TMIC, 2026-12-06: triage por símbolos y desensamblado puntual de los `mmap`; no se recorrió función por función cada `ioctl` de los drivers de medios (se verificó el patrón en `mmz_ioctl` como representativo). No se cargó ningún módulo. Un repaso exhaustivo de cada `ioctl` y de los permisos de los nodos `/dev` requeriría más tiempo y el dispositivo. Fuente: `modules/`. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-mmz-kernel-auditoria-logica|mmz]] · [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|Síntesis]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
