#!/bin/sh
# Testes que rodam sem Minecraft/Forge. Uso: sh tools/testar.sh   (precisa de JDK 17)
set -e
cd "$(dirname "$0")/.."
if command -v javac >/dev/null 2>&1; then javac() { command javac "$@"; }; else javac() { java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }; fi
J=src/main/java/br/narutoui
O=$(mktemp -d)
javac -d "$O/a" $J/Snapshot.java $J/Transitions.java $J/Layout.java tools/testes/Testes.java
java -cp "$O/a" br.narutoui.Testes
javac -d "$O/b" $(find tools/stubs -name '*.java') $J/Snapshot.java $J/Transitions.java $J/Reflect.java $J/State.java tools/testes/Ausentes.java
java -cp "$O/b" br.narutoui.Ausentes
rm -rf "$O"
