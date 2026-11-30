---
name: "java-testing"
description: "JUnit 5, Mockito, TCP loopback integration testing, temporary SQLite testing, and architecture boundary tests for ChessLAN."
---

# Java Testing — ChessLAN

## Test Categories Required

1. **Unit Tests (Domain & Application)**:
   - `GameSessionTest`, `ProfileUseCaseTest`, `HostMatchUseCaseTest`, `HistoryUseCaseTest` using JUnit 5 + Mockito.
2. **Rules & Protocol Tests**:
   - `ChessLibEngineAdapterTest` covering all FIDE special moves and draw rules.
   - `ProtocolCodecAndValidatorTest` covering 4-byte framing, `MAX_FRAME_BYTES = 65_536`, version mismatch, and malformed payloads.
3. **Persistence Integration Tests**:
   - Use JUnit `@TempDir` with `SqliteConnectionFactory` to verify `V1__init.sql`, WAL mode, `INSERT OR IGNORE` idempotency, and offline replay queries.
4. **TCP Loopback Integration Tests**:
   - Bind ephemeral port (`0`) on `127.0.0.1` to run deterministic `TcpHandshakeIntegrationTest` and `TcpMatchSyncIntegrationTest` without flaky port collisions.
5. **Architecture Boundary Tests**:
   - Parse/scan source files under `src/main/java` to enforce Clean Architecture package import constraints.
