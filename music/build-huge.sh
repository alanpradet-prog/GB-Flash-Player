#!/bin/bash
# RGBDS 0.9.4. Only assemble the public-domain engine, never an example/song.
set -eu
dest="$(cd "$(dirname "$0")" && pwd)/src/main/assets/huge.bin"
cd "$1"
test "$(git rev-parse HEAD)" = d6863d29472e1e2fa75e75c3c826cda7e70b0c8e
tmp=$(mktemp -d)
# Effect 6 calls game-specific code, unavailable in our isolated bank.
sed -e 's/SECTION "Sound Driver", ROM0$/SECTION "Sound Driver", ROM0[$0206]/' \
    -e '/^fx_call_routine:$/a\    ret' hUGEDriver.asm > "$tmp/core.asm"
printf 'SECTION "Entry", ROM0[$0200]\n    jp hUGE_init\n    jp hUGE_dosound\n' >> "$tmp/core.asm"
rgbasm -o "$tmp/core.o" "$tmp/core.asm"
rgblink -p 0 -o "$tmp/core.bin" "$tmp/core.o"
dd if="$tmp/core.bin" of="$dest" bs=1 skip=512 count=15872 status=none
