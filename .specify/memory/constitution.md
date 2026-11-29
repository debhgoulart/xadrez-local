<!--
Sync Impact Report:
- Version change: [unratified template] -> 1.0.0
- Modified principles: Initial ratification (Principles I through V established)
- Added sections: Technical Constraints & Dependencies; Development Workflow & Progressive Roadmap Governance; Governance
- Removed sections: None
- Follow-up TODOs: None (initial project ratification date set to 2026-11-29)
-->

# ChessLAN Constitution

## Core Principles

### I. Modular Clean Architecture & Layer Isolation
The codebase MUST follow a modular layered architecture separating **Domain** (entities, chess rules, domain models), **Application** (use cases, session orchestration, services), **Infrastructure** (SQLite persistence, TCP/UDP networking, OS path resolution), and **Presentation** (JavaFX views, FXML, CSS, ViewModels under MVVM).
- Domain logic MUST NOT depend on JavaFX, JDBC, or socket APIs.
- Network communication MUST NOT depend on Presentation or UI components.
- Presentation MUST NOT access SQLite/JDBC directly; all data flows through Application use cases and interfaces defined at inner layers.
- Architectural decisions MUST be documented and coupling minimized.

### II. Authoritative Host & Secure Multiplayer Protocol
Multiplayer MUST follow a decentralized client-server topology with zero dependency on external or cloud servers: the match creator runs an embedded host server holding the authoritative game state, and the opponent connects as a client.
- Only the host validates moves and advances official game state; clients MUST NOT be allowed to inject illegal moves or mutate authoritative state directly.
- Network communication MUST use a structured, versioned message protocol (e.g., framed JSON or equivalent explicit text/binary schema) and MUST NOT use Java native object serialization (`Serializable` / `ObjectInputStream`).
- Every incoming network message MUST be validated for maximum payload size, format, protocol version, message type, and sender permissions/turn ownership.
- Sockets, threads, timeouts, and disconnects MUST be managed safely with explicit concurrency control and deterministic resource cleanup.

### III. Library-First Chess Rules & Automated Testability
Official chess rules, move validation, special moves (castling, en passant, promotion), game-end detection (checkmate, stalemate, insufficient material, repetition, 50-move rule), FEN, and PGN MUST be delegated to a vetted specialized library (e.g., `chesslib`) rather than hand-rolled from scratch.
- Automated JUnit 5 tests (with Mockito where isolation is appropriate) MUST cover chess rules, special moves, check/checkmate/draw conditions, SQLite persistence, idempotent storage, TCP messaging/protocol validation, state synchronization, disconnects/reconnection (in its phase), and PGN import/export.
- Manual cross-OS test scripts (Windows + Linux, including Radmin VPN) MUST complement automated tests for real-network verification.

### IV. Local-First Persistence & Idempotent History
Each ChessLAN installation MUST maintain its own independent local SQLite database; full database synchronization across peers is prohibited.
- When a match concludes, both host and client MUST persist their own independent copy containing a unique match ID, player names, colors, timestamps, result, termination reason, move sequence, initial position (when non-standard), PGN notation, and replay metadata.
- Match persistence MUST be idempotent (keyed by unique match ID) so repeated network events or reconnects never create duplicate history records.
- Match history browsing and game replay MUST remain fully functional offline.

### V. Cross-Platform Native Desktop & Cohesive Design System
ChessLAN MUST run natively as an installable desktop application on both Windows and Linux targeting Java 21 LTS and packaged via `jpackage` with a bundled Java runtime.
- File paths MUST use cross-platform APIs with zero OS-hardcoded absolute paths.
- User data (SQLite database, logs, local preferences/profile) MUST be stored outside the application installation directory, adhering to the XDG Base Directory Specification on Linux and standard user application data directories (`APPDATA`/`LOCALAPPDATA`) on Windows.
- UI screens MUST follow a cohesive, documented JavaFX Design System (light and dark themes, responsive layouts, accessible contrast, reusable components, board-centric match view) inspired by modern chess applications without importing web-only UI assumptions.

## Technical Constraints & Dependencies

- **Runtime & Build**: Java 21 LTS, Maven, JavaFX (OpenJFX), SLF4J + Logback, JUnit 5, Mockito, `jpackage`.
- **Persistence**: SQLite via `sqlite-jdbc` (JDBC) with versioned schema migrations.
- **Networking**: Java TCP Sockets for match sessions and UDP Broadcast/Multicast for LAN discovery, always paired with manual IP:Port entry to guarantee connectivity over Radmin VPN and restricted networks.
- **Dependency Discipline**: Every third-party dependency MUST be evaluated for Java 21 compatibility, active maintenance, documentation, licensing, and necessity before inclusion. Unnecessary dependencies are prohibited.

## Development Workflow & Progressive Roadmap Governance

- **Spec Kit Mandatory Workflow**: All development MUST follow `Constitution -> Specify -> Plan -> Tasks -> Analyze -> Implement` using available Spec Kit commands. No phase implementation may begin without an approved specification, plan, and task breakdown.
- **Phased Delivery**:
  - **Phase 1 (MVP)**: Player profile, create/join match, color selection, LAN discovery + manual IP:Port (Radmin VPN compatible), interactive board (click + drag-and-drop), official rule validation, TCP move sync, turn/connection indicators, match termination, idempotent SQLite persistence on both peers, basic offline history and replay.
  - **Phase 2 (Experience & Reliability)**: Configurable chess clocks (host-authoritative), real-time session chat, session reconnection/recovery, advanced history filters/search, full PGN import/export, player statistics.
  - **Phase 3 (Extended Desktop Platform)**: Local AI opponent (e.g., Stockfish integration), board/piece/theme customization, audio feedback, match invites, local tournaments, read-only spectator mode.
  - **Phase 4 (Future Evolution)**: Richer profiles, local ranking, performance analytics, opening explorer, post-game analysis/best-move hints, advanced settings, multi-match support.
- **Phase Gate Rule**: Phase 1 MVP MUST be completed and validated before starting Phase 2. Transitions between phases require explicit user approval. Future phases MUST inform clean architectural seams today without speculative over-engineering or premature feature implementation.

## Governance

- This Constitution supersedes ad-hoc design choices across all specifications, plans, tasks, and implementations.
- **Amendments**: Any change to Core Principles, Technical Constraints, or Roadmap Governance requires documenting the rationale, updating the semantic version, and obtaining explicit user approval.
- **Versioning Policy**: Semantic versioning (`MAJOR.MINOR.PATCH`):
  - `MAJOR`: Backward-incompatible principle removals or redefinitions.
  - `MINOR`: New principle or materially expanded technical/governance constraint.
  - `PATCH`: Clarifications, wording improvements, or typo fixes.
- **Compliance Review**: Every `/speckit-plan` and `/speckit-analyze` execution MUST verify alignment with Principles I–V and Phase Scope boundaries before `/speckit-implement` proceeds.

**Version**: 1.0.0 | **Ratified**: 2026-11-29 | **Last Amended**: 2026-11-29
