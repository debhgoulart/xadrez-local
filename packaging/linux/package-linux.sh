#!/usr/bin/env bash
set -euo pipefail

# Packaging script for Linux (app-image / .deb / .rpm) using jlink + jpackage (Java 21 + JavaFX 21 jmods).
# Usage:
#   PATH_TO_FX_JMODS=/path/to/javafx-jmods-21.0.2 ./packaging/linux/package-linux.sh [app-image|deb|rpm]

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PACKAGE_TYPE="${1:-app-image}"
APP_VERSION="${APP_VERSION:-0.1.0}"
JAVA_HOME_BIN="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}"
PATH_TO_FX_JMODS="${PATH_TO_FX_JMODS:-}"

if [[ -z "$PATH_TO_FX_JMODS" || ! -d "$PATH_TO_FX_JMODS" ]]; then
    echo "ERROR: PATH_TO_FX_JMODS must point to an extracted OpenJFX 21 jmods directory (e.g. javafx-jmods-21.0.2)." >&2
    echo "Download JavaFX 21 jmods matching your architecture from https://gluonhq.com/products/javafx/" >&2
    exit 1
fi

if [[ ! -x "$JAVA_HOME_BIN/bin/jlink" || ! -x "$JAVA_HOME_BIN/bin/jpackage" ]]; then
    echo "ERROR: jlink/jpackage not found under $JAVA_HOME_BIN/bin. Set JAVA_HOME to a JDK 21 installation." >&2
    exit 1
fi

cd "$ROOT_DIR"
JAVA_HOME="$JAVA_HOME_BIN" mvn -q clean package

RUNTIME_DIR="$ROOT_DIR/target/runtime-image"
INPUT_DIR="$ROOT_DIR/target/jpackage-input"
DEST_DIR="$ROOT_DIR/target/installer-linux"

rm -rf "$RUNTIME_DIR" "$INPUT_DIR" "$DEST_DIR"
mkdir -p "$INPUT_DIR" "$DEST_DIR"

cp "$ROOT_DIR"/target/chesslan-*.jar "$INPUT_DIR/"
cp "$ROOT_DIR"/target/libs/*.jar "$INPUT_DIR/"
MAIN_JAR="$(basename "$(ls "$ROOT_DIR"/target/chesslan-*.jar | head -n1)")"

"$JAVA_HOME_BIN/bin/jlink" \
    --module-path "$PATH_TO_FX_JMODS:$JAVA_HOME_BIN/jmods" \
    --add-modules java.base,java.sql,java.logging,java.desktop,java.naming,jdk.crypto.ec,javafx.controls,javafx.fxml \
    --output "$RUNTIME_DIR" \
    --strip-debug \
    --no-man-pages \
    --no-header-files \
    --compress=2

"$JAVA_HOME_BIN/bin/jpackage" \
    --type "$PACKAGE_TYPE" \
    --name "ChessLAN" \
    --app-version "$APP_VERSION" \
    --vendor "ChessLAN" \
    --description "Multiplayer LAN Chess Desktop Application" \
    --runtime-image "$RUNTIME_DIR" \
    --input "$INPUT_DIR" \
    --main-jar "$MAIN_JAR" \
    --main-class "com.chesslan.app.ChessLanLauncher" \
    --icon "$ROOT_DIR/src/main/resources/assets/icon.png" \
    --dest "$DEST_DIR"

echo "Linux package generated in: $DEST_DIR"
