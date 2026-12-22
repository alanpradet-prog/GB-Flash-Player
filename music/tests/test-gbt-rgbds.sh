#!/usr/bin/env bash
# Inputs: AntonioND/gbt-player rgbds_example directories at v2.1.1 and
# 130e486 (gb/rgbds/rgbds_example), and a host build of the :music module.
# Optional fourth input: v1.2.1 rgbds_example directory.
# Only the player sources are used. The notes below are synthetic.
set -euo pipefail
module="$(cd "$(dirname "$0")/.." && pwd)"
v2="$(realpath "$1")"
v3="$(realpath "$2")"
out="$(realpath "${3:-$module/build/host}")"
v1=""
if [[ -n "${4:-}" ]]; then v1="$(realpath "$4")"; fi
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cd "$work"
cp "$v3/hardware.inc" "$v3/gbt_player.inc" .
# Map historical RGBDS section names to current syntax.
sed -E 's/, BSS/, WRAM0/;s/, HOME/, ROM0/;s/GLOBAL/EXPORT/' "$v2/gbt_player.asm" >a2.asm
sed -E 's/, (CODE|DATA),/, ROMX,/' "$v2/gbt_player_bank1.asm" >b2.asm
rgbasm -o a2.o a2.asm
rgbasm -o b2.o b2.asm
rgbasm -o driver.o "$v3/gbt_player.asm"
rgbasm -o b1.o "$v3/gbt_player_bank1.asm"
versions="2 3 4"
if [[ -n "$v1" ]]; then
  sed -E 's/, BSS/, WRAM0/;s/, HOME/, ROM0/;s/GLOBAL/EXPORT/' "$v1/gbt_player.asm" >a1.asm
  sed -E 's/, (CODE|DATA),/, ROMX,/;s/GLOBAL/EXPORT/' "$v1/gbt_player_bank1.asm" >b1old.asm
  rgbasm -o a1.o a1.asm
  rgbasm -o b1old.o b1old.asm
  versions="1 2 3 4"
fi
for v in $versions; do
case $v in
 1) objs="a1.o b1old.o";;
 2) objs="a2.o b2.o";;
 3) objs="driver.o b1.o";;
 4) rgbasm -D GBT_USE_MBC5_512BANKS=1 -o driver4.o "$v3/gbt_player.asm"; rgbasm -D GBT_USE_MBC5_512BANKS=1 -o b14.o "$v3/gbt_player_bank1.asm"; objs="driver4.o b14.o";;
esac
cat >fixture.asm <<END
SECTION "boot",ROM0[0]
ds \$300
SECTION "reserved",WRAM0[\$c000]
ds \$40
SECTION "order",ROMX[\$4200],BANK[2]
; A: P0 P1. B: P1. C: P0 P2 (speed 3, break to row 8 of P0). D: P0 P3 (jump back to order 1).
; P2 and P3 also play a note on channel 2 at row 0.
IF $v == 1
dw \$4400,\$4600,0
dw \$4600,0
dw \$4400,\$4800,0
dw \$4400,\$4a00,0
ELIF $v == 2
dw \$4400,\$4501,0
dw \$4501,0
dw \$4400,\$4602,0
dw \$4400,\$4705,0
ELIF $v == 3
db 3
dw \$4400
db 3
dw \$4501
db 0,0,0
db 3
dw \$4501
db 0,0,0
db 3
dw \$4400
db 3
dw \$4602
db 0,0,0
db 3
dw \$4400
db 3
dw \$4705
db 0,0,0
ELSE
dw 3,\$4400,3,\$4501,0,0
dw 3,\$4501,0,0
dw 3,\$4400,3,\$4602,0,0
dw 3,\$4400,3,\$4705,0,0
ENDC
SECTION "patterns",ROMX[\$4400],BANK[$([ $v -le 2 ] && echo 2 || echo 3)]
IF $v == 1
db \$ef,24
ds 510,0
db \$ef,36
ds 510,0
db 3,3,\$ef,30
ds 15*8-2,0
db 2,8
ds 512-15*8-4,0
db 0,0,\$ef,30
ds 31*8-4,0
db 1,1
ds 512-31*8-2,0
ELSE
db \$98,\$2f
ds 255,0
db \$a4,\$2f
ds 255,0
db \$4a,3,\$a4,\$2f
ds 2+14*4,0
db 0,\$49,8
ds 2+48*4,0
db 0,\$a4,\$2f,0,0
ds 30*4,0
db \$48,1
ds 3+32*4,0
ENDC
SECTION "end",ROMX[\$7fff],BANK[3]
db 0
END
rgbasm -o fixture.o fixture.asm
rgblink -p 0xff -o test$v.gb -n test$v.sym fixture.o $objs
rgbfix -v -p 0xff -m 0x19 test$v.gb
grep -E ' gbt_(play|loop|update)$' test$v.sym
done
javac -d "$work" "$module"/src/main/java/music/*.java "$module/tests/TestGbtAuto.java"
java -Xcheck:jni -ea -Djava.library.path="$out" -cp "$work" music.TestGbtAuto "$work"
