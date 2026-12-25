#!/bin/sh
# 게임 밖 미리보기: JOML=<JOML 클래스 폴더> tools/preview.sh <클래스> <출력.png> [인자]
set -e
: "${JOML:=/home/claude/joml}"
cd "$(dirname "$0")/.."
out=${TMPDIR:-/tmp}/arsenal-preview
mkdir -p "$out"
javac -nowarn -encoding UTF-8 -cp "$JOML" -d "$out" $(find src/client/java src/main/java -name '*.java' | xargs grep -L "net.minecraft\|dev.kosmx\|net.fabricmc\|com.mojang\|registry.ModItems") tools/*.java
java -Djava.awt.headless=true -cp "$out:$JOML" "$@"
