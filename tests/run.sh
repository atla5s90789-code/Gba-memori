#!/bin/sh
# Pemakaian: tests/run.sh <folder source mGBA> <folder build>
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
MGBA=$(cd "$1" && pwd); OUT=$2
mkdir -p "$OUT"
cmake -S "$HERE/../native" -B "$OUT" -DMGBA_DIR="$MGBA" -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_POLICY_VERSION_MINIMUM=3.5 > "$OUT/cmake.log"
cmake --build "$OUT" --target emutest -j"$(nproc)"
clang --target=armv4t-none-eabi -c "$HERE/testrom.s" -o "$OUT/testrom.o"
OBJCOPY=$(command -v llvm-objcopy || ls /usr/lib/llvm-*/bin/llvm-objcopy 2>/dev/null | tail -n 1)
[ -n "$OBJCOPY" ] || OBJCOPY=$(command -v arm-none-eabi-objcopy || command -v objcopy)
"$OBJCOPY" -O binary -j .text "$OUT/testrom.o" "$OUT/testrom.gba"
"$OUT/emutest" "$OUT/testrom.gba" "$OUT/testrom.sav" "$OUT/testrom.ss"
