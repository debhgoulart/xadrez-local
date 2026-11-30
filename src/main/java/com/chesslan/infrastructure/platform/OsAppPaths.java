package com.chesslan.infrastructure.platform;

import com.chesslan.application.port.AppPathsPort;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves cross-platform user data, config, and logs paths outside installation folders.
 * Supports Linux XDG Base Directory Specification, Windows AppData, and -Dchesslan.data.dir override.
 */
public final class OsAppPaths implements AppPathsPort {

    public static final String DATA_DIR_PROPERTY = "chesslan.data.dir";

    private final Path dataDir;
    private final Path configDir;
    private final Path logsDir;

    public OsAppPaths() {
        this(
                System.getProperty("os.name", "linux"),
                System.getProperty(DATA_DIR_PROPERTY),
                System.getenv(),
                Path.of(System.getProperty("user.home", "."))
        );
    }

    OsAppPaths(String osName, String overrideDir, Map<String, String> env, Path userHome) {
        if (overrideDir != null && !overrideDir.isBlank()) {
            Path base = Path.of(overrideDir.trim()).toAbsolutePath().normalize();
            this.dataDir = base.resolve("data");
            this.configDir = base.resolve("config");
            this.logsDir = base.resolve("logs");
            return;
        }

        String osLower = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        if (osLower.contains("win")) {
            Path localAppData = resolveEnvPath(env, "LOCALAPPDATA", userHome.resolve("AppData").resolve("Local"));
            Path appData = resolveEnvPath(env, "APPDATA", userHome.resolve("AppData").resolve("Roaming"));
            this.dataDir = localAppData.resolve("ChessLAN");
            this.configDir = appData.resolve("ChessLAN");
            this.logsDir = this.dataDir.resolve("logs");
        } else {
            Path xdgData = resolveEnvPath(env, "XDG_DATA_HOME", userHome.resolve(".local").resolve("share"));
            Path xdgConfig = resolveEnvPath(env, "XDG_CONFIG_HOME", userHome.resolve(".config"));
            Path xdgState = resolveEnvPath(env, "XDG_STATE_HOME", userHome.resolve(".local").resolve("state"));
            this.dataDir = xdgData.resolve("chesslan");
            this.configDir = xdgConfig.resolve("chesslan");
            this.logsDir = xdgState.resolve("chesslan").resolve("logs");
        }
    }

    private static Path resolveEnvPath(Map<String, String> env, String key, Path fallback) {
        if (env == null) {
            return fallback;
        }
        String value = env.get(key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Path.of(value.trim());
    }

    public void ensureDirectoriesExist() {
        try {
            Files.createDirectories(dataDir);
            Files.createDirectories(configDir);
            Files.createDirectories(logsDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to create ChessLAN user directories", e);
        }
    }

    @Override
    public Path dataDirectory() {
        return dataDir;
    }

    @Override
    public Path configDirectory() {
        return configDir;
    }

    @Override
    public Path logsDirectory() {
        return logsDir;
    }
}
