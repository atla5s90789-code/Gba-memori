#!/bin/sh
# Pemakaian: tests/java.sh <folder build>
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
javac -d "$1" "$HERE/../app/src/main/java/io/github/atla5s90789/gbamemori/RomFiles.java" "$HERE/java/RomFilesTest.java"
java -cp "$1" io.github.atla5s90789.gbamemori.RomFilesTest
