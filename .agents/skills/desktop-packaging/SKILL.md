---
name: "desktop-packaging"
description: "Cross-platform Java 21 + JavaFX 21 packaging using non-modular jlink and jpackage for Linux and Windows."
---

# Desktop Packaging — ChessLAN

## Non-Modular Hybrid Build

- Application code remains on the classpath (no `module-info.java`) with `ChessLanLauncher` (non-`Application` main class) delegating to `ChessLanApp`.
- Build a custom runtime image with `jlink` combining JDK 21 modules (`java.base,java.sql,java.logging,java.desktop,java.naming,jdk.crypto.ec`) and OpenJFX 21 jmods (`javafx.controls,javafx.fxml`) via `PATH_TO_FX_JMODS`.
- Run `jpackage` pointing `--runtime-image` to the `jlink` output and `--input` to `target/libs` + main JAR.

## Platform Targets & Data Isolation

- **Linux**: `.deb`, `.rpm`, or `app-image` built on Linux; user data stored in XDG directories (`$XDG_DATA_HOME/chesslan`, `$XDG_CONFIG_HOME/chesslan`, `$XDG_STATE_HOME/chesslan/logs`).
- **Windows**: `.msi` / `.exe` (requires WiX Toolset) or `app-image` built on Windows; user data stored in `%LOCALAPPDATA%\ChessLAN` and `%APPDATA%\ChessLAN`.
- Never write databases, configs, or logs inside the application installation folder.
