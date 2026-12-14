---
type: recurso
sigla: TMIC
title: "TMIC · Recurso · Auditoría de lógica de mmz.ko (BESDER)"
kind: repositorio
location: "LaboratorioCamara/2026-10-31-uart/analisis-superficial/user/lib/modules/mmz.ko"
temas: [firmware, kernel, driver, memoria, mmap]
status: pendiente
updated: 2026-12-06
sources:
  - "Módulo de kernel /usr/lib/modules/mmz.ko, 12538 B, ARM, ELF relocatable, con símbolos locales; cotejado con el inventario el 2026-12-06"
  - "Análisis estático con radare2 5.5.0 en WSL (is, af/pdf en Thumb); módulo no cargado ni ejecutado"
  - "02-Asignaturas/tmic/recursos/2026-12-04-inventario-candidatos-firmware.xlsx"
---
# TMIC · Recurso · Auditoría de lógica de mmz.ko (BESDER)

**Conclusión principal: el manejador `mmz_mmap` de `/dev/mmz` no rechaza las direcciones físicas fuera de las zonas MMZ registradas. Recorre la lista de zonas, pero la pertenencia a una zona solo decide los atributos de caché del mapeo; en ambos casos (dentro o fuera de zona) llama a `remap_pfn_range` con el `vm_pgoff` suministrado por el espacio de usuario. Por tanto `/dev/mmz` permite mapear memoria física arbitraria elegida por el offset de `mmap`. El impacto depende de los permisos del nodo `/dev/mmz`.** Se relaciona con el camino de mmap de [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]]/[[02-Asignaturas/tmic/recursos/2026-12-06-sofia-upgrader-auditoria-logica|Sofia]].

## Identificación

- TMIC, 2026-12-06: `/usr/lib/modules/mmz.ko`, ELF ARM relocatable, 12538 B, con símbolos locales; exporta vía `xm_mmz_fops` los manejadores `mmz_open`, `mmz_mmap` (0x3f4), `mmz_ioctl` (0xa24, 1096 B) y `mmz_proc_open`; importa `__arm_ioremap`, `remap_pfn_range`, `seq_open`. Es el asignador de zonas de memoria (Media Memory Zone) de la plataforma XiongMai. Fuente: `is`/`il` de `mmz.ko`. [verificado]

## Lógica de `mmz_mmap` (0x3f4)

- TMIC, 2026-12-06: toma `vma->vm_pgoff` (offset 0x4c) y lo desplaza `<<12` para obtener la dirección física pedida; luego recorre la lista enlazada de zonas registradas (anchor en .LANCHOR1) comparando la dirección con `[nodo+0x28]` (base) y `[nodo+0x28]+[nodo+0x2c]` (base+tamaño). Fuente: `mmz_mmap` 0x408-0x454. [verificado]
- TMIC, 2026-12-06: si la dirección cae dentro de una zona, lee `[nodo+0x30]` y, según sea 0 o no, limpia (`bic 0x3c`) o activa (`orr 0x6f`) bits de `vma->vm_page_prot`/flags, es decir elige caché/no-caché; pero tanto en el caso "encontrada" como en el "no encontrada" (lista agotada) el flujo converge en 0x46c y ejecuta `remap_pfn_range` con el `pgoff` del usuario. No hay rama que devuelva error por dirección fuera de zona. Fuente: `mmz_mmap` 0x458-0x494. [verificado]
- TMIC, 2026-12-06: en consecuencia, la comprobación de zona no es un control de acceso sino solo de atributos de caché; cualquier proceso que pueda abrir `/dev/mmz` puede mapear memoria física arbitraria eligiendo `vm_pgoff`, lo que equivale a lectura/escritura de memoria física (incluida la del kernel) desde ese proceso. Fuente: `mmz_mmap`. [verificado]

## Hallazgos de lógica

- TMIC, 2026-12-06: `mmz_mmap` carece de validación de rango real: no acota la dirección física a las zonas MMZ ni a la RAM del dispositivo antes de `remap_pfn_range`. Es un fallo de lógica de validación de entrada en el límite kernel/usuario. Fuente: `mmz_mmap`. [verificado]
- TMIC, 2026-12-06: el impacto de seguridad depende de los permisos del nodo `/dev/mmz`: si es accesible a un uid no privilegiado, es una primitiva de acceso a memoria del kernel (escalada a kernel); en esta unidad, root ya es trivial por el login automático de UART ([[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|arranque]]), por lo que el valor marginal como escalada local es menor, pero sigue siendo relevante para un proceso comprometido no root. Fuente: `mmz_mmap`, arranque. [verificado]

## Creación y permisos del nodo `/dev/mmz`

- TMIC, 2026-12-06: resuelto el objetivo de permisos del nodo a partir del rootfs (sin necesidad del dispositivo vivo): `/dev/mmz` **no** se crea con un `mknod` explícito (`romfs/etc/init.d/dnode` solo hace `mknod` de console/null/ttyS000/ttyAMA*) ni existe como nodo estático en `romfs/dev` (vacío). Lo crea `mdev`: `romfs/etc/init.d/rcS` registra `mdev` como hotplug (`echo /sbin/mdev > /proc/sys/kernel/hotplug`) y hace `mdev -s`, de modo que el `device_create`/clase sysfs del módulo `mmz.ko` dispara la creación del nodo. Fuente: `romfs/etc/init.d/rcS`, `dnode`, `romfs/dev`. [verificado]
- TMIC, 2026-12-06: **no hay `mdev.conf`** en ninguna partición del rootfs (romfs ni user), por lo que `mdev` (busybox) aplica su política por defecto al crear `/dev/mmz`: modo `0660` y propietario `root:root`. En esa configuración el nodo **no es accesible a un uid no root**; la primitiva de memoria física de `mmz_mmap` queda, por tanto, **tras la frontera de root** (es un primitivo post-root, no un cruce de privilegio por sí mismo). Como root ya es trivial por UART, el fallo de `mmz_mmap` no añade una escalada nueva en esta unidad de serie, pero sí sería explotable por un proceso no root si una personalización posterior aflojara los permisos del nodo (p. ej. una regla `mdev.conf` o un `chmod` en `extapp.sh`). Fuente: ausencia de `mdev.conf`; comportamiento por defecto de busybox `mdev`. [verificado]
- TMIC, 2026-12-06: `mmz_ioctl` (1096 B), por contraste, sí valida correctamente la frontera usuario/kernel: antes de cada `__copy_from_user` ejecuta la comprobación tipo `access_ok` (compara `dirección+tamaño` del puntero de usuario contra `addr_limit`, leído de `current_thread_info()+8`, con el patrón `adds`/`sbcslo`) y copia estructuras de tamaño fijo (0x2c) hacia `mmz_alloc_cached`. No se observa desbordamiento ni falta de validación en la ruta ioctl; el fallo de validación está localizado en `mmz_mmap`. Fuente: `mmz_ioctl` 0x8000a80-0x8000ad8. [verificado]

## Otros módulos (triage)

- TMIC, 2026-12-06: `xm_wdt.ko` (4585 B) expone `wdt_open`/`wdt_ioctl` sobre `/dev/wdt`; es el watchdog estándar (keepalive/timeout) que `upgrader`/`dvrHelper` paran con `rmmod xm_wdt`; sin superficie de datos externos relevante. El resto de `.ko` propios (`xm530_*`, `xm650_*`, `acodec`, `gpio_i2c`, `xm_i2c`, `log`, `lcd`) son drivers de medios/periféricos; los de wifi (`cfg80211`, `xm713g`, `dwc2`, `bridge`) son de stock. Fuente: listado de `modules`. [verificado]

## Limitaciones

- TMIC, 2026-12-06: análisis estático en Thumb del módulo relocatable; no se cargó ni se ejecutó. Los permisos de `/dev/mmz` ya quedan resueltos arriba (0660 root:root por `mdev` sin `mdev.conf`); la RAM física real del SoC y la confirmación en vivo del nodo requerirían observación en el dispositivo. Fuente: `mmz.ko`, rootfs. [pendiente]

Antecedentes: [[02-Asignaturas/tmic/recursos/2026-12-06-sintesis-auditoria-firmware|Síntesis]] · [[02-Asignaturas/tmic/recursos/2026-12-06-upgrader-auditoria-logica|upgrader]] · [[02-Asignaturas/tmic/recursos/2026-12-06-arranque-init-auditoria-logica|arranque]] · [[02-Asignaturas/tmic/recursos/2026-12-04-dosier-candidatos-firmware|Dosier]].
