package com.chesslan.app;

import com.chesslan.infrastructure.platform.OsAppPaths;

/**
 * Non-Application launcher entrypoint required for non-modular JavaFX / jpackage execution.
 */
public final class ChessLanLauncher {

    private ChessLanLauncher() {
    }

    public static void main(String[] args) {
        OsAppPaths paths = new OsAppPaths();
        paths.ensureDirectoriesExist();
        System.setProperty("chesslan.logs.dir", paths.logsDirectory().toString());
        ChessLanApp.launchApp(args);
    }
}
