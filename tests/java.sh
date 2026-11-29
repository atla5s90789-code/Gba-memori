#!/bin/sh
# Pemakaian: tests/java.sh <folder build>
# menguji bagian Java yang tidak bergantung pada Android
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
javac -d "$1" "$HERE/../app/src/main/java/io/github/atla5s90789/gbamemori/RomFiles.java" "$HERE/java/RomFilesTest.java" \
    "$HERE/../app/src/main/java/io/github/atla5s90789/gbamemori/PadLayout.java" "$HERE/java/PadLayoutTest.java"
java -cp "$1" io.github.atla5s90789.gbamemori.RomFilesTest
java -cp "$1" io.github.atla5s90789.gbamemori.PadLayoutTest
