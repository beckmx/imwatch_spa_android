#!/bin/sh
# Compila muneca.ko sin toolchain ARM de GNU: Apple clang genera el objeto ELF ARM directamente, y como
# todo (código, __this_module, .modinfo, __versions) está en un solo .c, el .o ya es el .ko.
# Requiere: trabajo/kernel_src (rama imx_2.6.35_android_r10.3_caf, clon parcial) con
# include/generated/autoconf.h generado por autoconf.py desde config_reloj, y versiones.h (crc.py).
set -e
AQUI=$(cd "$(dirname "$0")" && pwd)
K=${K:-$AQUI/../../../trabajo/kernel_src}
VERMAGIC='"2.6.35.7-gecd9cfa preempt mod_unload modversions ARMv5 "'
CLANG_INC=$(clang -print-resource-dir)/include
clang --target=armv5te-none-linux-gnueabi -march=armv5te -mtune=arm926ej-s -marm -mfloat-abi=soft \
  -mno-unaligned-access -fno-pic -fno-common -fno-strict-aliasing -fno-delete-null-pointer-checks \
  -fno-stack-protector -fno-unwind-tables -fno-asynchronous-unwind-tables -fno-builtin-memcpy \
  -ffreestanding -std=gnu89 -O2 -nostdinc -isystem "$CLANG_INC" \
  -I"$K/arch/arm/include" -I"$K/arch/arm/mach-mx23/include" -I"$K/arch/arm/plat-mxs/include" -I"$K/include" \
  -include "$K/include/generated/autoconf.h" -I"$AQUI" \
  -D__KERNEL__ -DMODULE -D__LINUX_ARM_ARCH__=5 -Uarm \
  -DKBUILD_STR\(s\)=\#s -DKBUILD_BASENAME=KBUILD_STR\(muneca\) -DKBUILD_MODNAME=KBUILD_STR\(muneca\) \
  -DVERMAGIC_RELOJ="$VERMAGIC" \
  -Wno-everything -c "$AQUI/muneca.c" -o "$AQUI/muneca.ko"
echo "listo: $AQUI/muneca.ko"
