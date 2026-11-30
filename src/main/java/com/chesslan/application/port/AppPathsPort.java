package com.chesslan.application.port;

import java.nio.file.Path;

/**
 * Cross-platform user data, config, and logs directory resolver.
 */
public interface AppPathsPort {
    Path dataDirectory();

    Path configDirectory();

    Path logsDirectory();

    default Path databaseFile() {
        return dataDirectory().resolve("chesslan.db");
    }
}
