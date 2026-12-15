#!/usr/bin/env bash
# Compila e roda os testes da logica PURA (sem Minecraft/Forge). Precisa so de um JDK 17+.
set -euo pipefail
cd "$(dirname "$0")"
OUT=$(mktemp -d)
SRC=../../src/main/java/com/uchihaultimate
if command -v javac >/dev/null 2>&1; then JAVAC=(javac); else JAVAC=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${JAVAC[@]}" -d "$OUT" $(find stubs -name '*.java') \
  $SRC/eyes/Eye.java $SRC/eyes/EyeOrigin.java $SRC/eyes/EyeSide.java $SRC/eyes/EyeType.java \
  $SRC/core/EyeData.java $SRC/core/EyeRules.java $SRC/core/EyeTransplants.java $SRC/core/EyeProgress.java $SRC/core/Owners.java \
  RulesTest.java
java -cp "$OUT" RulesTest
