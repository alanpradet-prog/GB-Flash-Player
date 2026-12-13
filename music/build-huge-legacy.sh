#!/bin/bash
# hUGEDriver before the introduction of six-byte instruments. Public domain.
set -eu
dest="$(cd "$(dirname "$0")" && pwd)/src/main/assets/huge-legacy.bin"
cd "$1"
tmp=$(mktemp -d)
git archive dd94884c56f51159eba1da8da06dc8f252bdf50d hUGEDriver.asm include | tar -x -C "$tmp"
cd "$tmp"
# Adapt macro and constant syntax for RGBDS 0.9.4.
sed -E -i 's/^([a-zA-Z0-9_]+): MACRO/MACRO \1/;s/^([a-zA-Z0-9_]+) ([Ee][Qq][Uu]) /DEF \1 \2 /' hUGEDriver.asm include/hUGE.inc
sed -i -e 's/SECTION "Sound Driver", ROM0$/SECTION "Sound Driver", ROM0[$0206]/' \
    -e '/^fx_call_routine:$/a\    ret' hUGEDriver.asm
printf '\nSECTION "Entry", ROM0[$0200]\n    jp hUGE_init\n    jp hUGE_dosound\n' >> hUGEDriver.asm
rgbasm -o core.o hUGEDriver.asm
rgblink -p 0 -o core.bin core.o
dd if=core.bin of="$dest" bs=1 skip=512 count=15872 status=none
