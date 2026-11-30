package com.chesslan.infrastructure.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OsAppPathsTest {

    @Test
    void usesDataDirOverrideWhenSystemPropertyProvided(@TempDir Path tempDir) {
        OsAppPaths paths = new OsAppPaths("Linux", tempDir.toString(), Map.of(), Path.of("/home/user"));
        assertEquals(tempDir.resolve("data"), paths.dataDirectory());
        assertEquals(tempDir.resolve("config"), paths.configDirectory());
        assertEquals(tempDir.resolve("logs"), paths.logsDirectory());
        assertEquals(tempDir.resolve("data").resolve("chesslan.db"), paths.databaseFile());
    }

    @Test
    void resolvesLinuxXdgEnvVarsWhenPresent() {
        Map<String, String> env = Map.of(
                "XDG_DATA_HOME", "/custom/data",
                "XDG_CONFIG_HOME", "/custom/config",
                "XDG_STATE_HOME", "/custom/state"
        );
        OsAppPaths paths = new OsAppPaths("Linux", null, env, Path.of("/home/alice"));
        assertEquals(Path.of("/custom/data/chesslan"), paths.dataDirectory());
        assertEquals(Path.of("/custom/config/chesslan"), paths.configDirectory());
        assertEquals(Path.of("/custom/state/chesslan/logs"), paths.logsDirectory());
    }

    @Test
    void fallsBackToStandardLinuxXdgDirectoriesWhenEnvMissing() {
        OsAppPaths paths = new OsAppPaths("Linux", null, Map.of(), Path.of("/home/alice"));
        assertEquals(Path.of("/home/alice/.local/share/chesslan"), paths.dataDirectory());
        assertEquals(Path.of("/home/alice/.config/chesslan"), paths.configDirectory());
        assertEquals(Path.of("/home/alice/.local/state/chesslan/logs"), paths.logsDirectory());
    }

    @Test
    void resolvesWindowsAppDataAndLocalAppData() {
        Map<String, String> env = Map.of(
                "LOCALAPPDATA", "C:\\Users\\Alice\\AppData\\Local",
                "APPDATA", "C:\\Users\\Alice\\AppData\\Roaming"
        );
        OsAppPaths paths = new OsAppPaths("Windows 11", null, env, Path.of("C:\\Users\\Alice"));
        assertTrue(paths.dataDirectory().toString().endsWith("ChessLAN"));
        assertTrue(paths.configDirectory().toString().endsWith("ChessLAN"));
        assertTrue(paths.logsDirectory().toString().endsWith("logs"));
    }
}
