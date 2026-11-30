package com.chesslan.domain;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces Clean Architecture dependency isolation across Domain, Application, and Presentation layers.
 */
class ArchitectureBoundaryTest {

    private static final Pattern IMPORT_PATTERN = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([\\w.]+)\\s*;", Pattern.MULTILINE);
    private static final Path JAVA_ROOT = Path.of("src/main/java/com/chesslan");

    @Test
    void domainLayerHasNoExternalFrameworkOrInfrastructureDependencies() throws IOException {
        List<String> forbidden = List.of(
                "javafx.",
                "java.sql.",
                "java.net.",
                "com.github.bhlangonijr.",
                "com.fasterxml.jackson.",
                "com.chesslan.application.",
                "com.chesslan.infrastructure.",
                "com.chesslan.presentation.",
                "com.chesslan.app."
        );
        List<String> violations = scanImports(JAVA_ROOT.resolve("domain"), forbidden);
        assertTrue(violations.isEmpty(), "Domain boundary violations: " + violations);
    }

    @Test
    void applicationLayerHasNoUiOrInfrastructureDependencies() throws IOException {
        List<String> forbidden = List.of(
                "javafx.",
                "java.sql.",
                "java.net.",
                "com.github.bhlangonijr.",
                "com.fasterxml.jackson.",
                "com.chesslan.infrastructure.",
                "com.chesslan.presentation.",
                "com.chesslan.app."
        );
        List<String> violations = scanImports(JAVA_ROOT.resolve("application"), forbidden);
        assertTrue(violations.isEmpty(), "Application boundary violations: " + violations);
    }

    @Test
    void presentationLayerHasNoDirectDatabaseNetworkOrInfrastructureDependencies() throws IOException {
        List<String> forbidden = List.of(
                "java.sql.",
                "java.net.Socket",
                "java.net.ServerSocket",
                "java.net.Datagram",
                "java.net.Inet",
                "java.net.NetworkInterface",
                "com.github.bhlangonijr.",
                "com.fasterxml.jackson.",
                "com.chesslan.infrastructure.",
                "com.chesslan.app."
        );
        List<String> violations = scanImports(JAVA_ROOT.resolve("presentation"), forbidden);
        assertTrue(violations.isEmpty(), "Presentation boundary violations: " + violations);
    }

    private static List<String> scanImports(Path directory, List<String> forbiddenPrefixes) throws IOException {
        if (!Files.exists(directory)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(p -> p.toString().endsWith(".java"))
                    .flatMap(file -> {
                        try {
                            String content = Files.readString(file);
                            Matcher m = IMPORT_PATTERN.matcher(content);
                            var found = new java.util.ArrayList<String>();
                            while (m.find()) {
                                String imp = m.group(1);
                                for (String prefix : forbiddenPrefixes) {
                                    if (imp.startsWith(prefix)) {
                                        found.add(file + " -> " + imp);
                                    }
                                }
                            }
                            return found.stream();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .toList();
        }
    }
}
