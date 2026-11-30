---

description: "Actionable, dependency-ordered task list for ChessLAN Phase 2.1 (Configurable Synchronized Chess Clocks)"
---

# Tasks: ChessLAN — Fase 2.1 (Relógio Configurável Sincronizado)

**Input**: Design documents from `/specs/002-chess-clocks/`
**Prerequisites**: [plan.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/plan.md), [spec.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/spec.md), [research.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/research.md), [data-model.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/data-model.md), [contracts/](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/contracts/), [quickstart.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/quickstart.md)

**Tests**: Automated JUnit 5 + Mockito tests are REQUIRED per Constitution Principle III (clock math, presets/custom validation, FIDE insufficient-material timeout rule, protocol v2, TCP loopback sync/timeout, V1→V2 SQLite migration, and PGN `[TimeControl]`).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`..`[US4]`) for story phases only

---

## Phase 1: Foundational (Core Clock Models, DB Migration V2 & CSS Tokens)

**Purpose**: Core domain value objects, deterministic clock engine, SQLite V2 migration, and Light/Dark clock tokens

### Tests for Foundational Core

- [X] T001 [P] Write JUnit 5 tests for `TimeControl` presets (`NO_CLOCK`, `BULLET`, `BLITZ`, `RAPID`, `CLASSICAL`) and `CUSTOM` limits (`initialTimeSeconds` 60..10800 / 1..180 min, `incrementSeconds` 0..60) in `src/test/java/com/chesslan/domain/model/TimeControlTest.java`
- [X] T002 [P] Write JUnit 5 tests for `ChessClock` using injectable `LongSupplier` (both clocks idle before `1. e4`, Black clock starts after ply 1, White clock starts after ply 2, increment added only after active clock turn, exact timeout detection) in `src/test/java/com/chesslan/domain/model/ChessClockTest.java`
- [X] T003 [P] Write JUnit 5 test verifying `SqliteSchemaMigrator` upgrades an existing V1 database to V2 preserving Phase 1 matches with `NO_CLOCK` / `"Sem relógio"` defaults in `src/test/java/com/chesslan/infrastructure/persistence/SqliteSchemaMigratorTest.java`

### Implementation for Foundational Core

- [X] T004 [P] Extend `DomainEnums` with `TimeControlCategory` (`NO_CLOCK`, `BULLET`, `BLITZ`, `RAPID`, `CLASSICAL`, `CUSTOM`) and `TerminationReason` (`TIME_OUT`, `TIME_OUT_INSUFFICIENT_MATERIAL`), and create immutable `TimeControl` in `src/main/java/com/chesslan/domain/model/DomainEnums.java` and `src/main/java/com/chesslan/domain/model/TimeControl.java`
- [X] T005 Implement deterministic monotonic `ChessClock` and `ClockSnapshot` (`LongSupplier nanoTimeSource`, `onMoveCommitted`, `advanceAndCheckTimeout`, `applyAuthoritativeSync`) in `src/main/java/com/chesslan/domain/model/ChessClock.java`
- [X] T006 Create `V2__time_control.sql` (`ALTER TABLE matches ADD COLUMN time_control_category/initial_time_seconds/increment_seconds/time_control_label DEFAULT ...`) and update `SqliteSchemaMigrator` for ordered multi-version migrations in `src/main/resources/db/migrations/V2__time_control.sql` and `src/main/java/com/chesslan/infrastructure/persistence/SqliteSchemaMigrator.java`
- [X] T007 [P] Add clock state CSS tokens (`-cl-clock-idle-bg`, `-cl-clock-active-bg`, `-cl-clock-active-border`, `-cl-clock-low-bg`, `-cl-clock-low-text`) and clock badge styles in `src/main/resources/css/tokens-dark.css`, `src/main/resources/css/tokens-light.css`, and `src/main/resources/css/app.css`

**Checkpoint**: Foundation ready — `TimeControlTest`, `ChessClockTest`, and `SqliteSchemaMigratorTest` pass

---

## Phase 2: User Story 1 - Configurar Modalidade de Tempo ao Criar Partida (Priority: P1)

**Goal**: Anfitrião seleciona `Sem relógio`, `Bullet`, `Blitz`, `Rapid`, `Clássico` ou `Personalizado` (`1–180` min, `0–60` s) na criação de sala; modalidade aparece na sala em espera, descoberta UDP LAN e handshake TCP `v2`

**Independent Test**: Abrir `Criar Partida`, testar presets e modo `Personalizado` (validando limites inválidos), iniciar sala, verificar descrição na espera e na lista de descoberta, e parear com cliente confirmando que ambos recebem o mesmo `TimeControl`

### Tests for User Story 1

- [X] T008 [P] [US1] Update `HostMatchUseCaseTest` and `TcpHandshakeIntegrationTest` to verify `TimeControl` propagation in lobby, `WELCOME` packet, and `PROTOCOL_MISMATCH` rejection when protocolVersion != 2 in `src/test/java/com/chesslan/application/usecase/HostMatchUseCaseTest.java` and `src/test/java/com/chesslan/infrastructure/network/tcp/TcpHandshakeIntegrationTest.java`

### Implementation for User Story 1

- [X] T009 [P] [US1] Update `MatchConfig`, `MatchLobby`, `DiscoveredLobby`, and `PairedMatchContext` to carry `TimeControl` instead of raw string labels in `src/main/java/com/chesslan/domain/model/` and `src/main/java/com/chesslan/application/usecase/PairedMatchContext.java`
- [X] T010 [P] [US1] Update `TransportSignals`, `MessageEnvelope` (`CURRENT_PROTOCOL_VERSION = 2`), `MessageType` (`CLOCK_SYNC`), and `ProtocolPayloads` (`WireTimeControl`, `LobbyBeaconPayload`, `WelcomePayload`) in `src/main/java/com/chesslan/application/port/TransportSignals.java` and `src/main/java/com/chesslan/infrastructure/network/protocol/`
- [X] T011 [US1] Update `UdpDiscoveryService`, `TcpHostServer`, `TcpClientConnection`, `HostMatchUseCase`, and `JoinMatchUseCase` to propagate `TimeControl` across LAN discovery and TCP v2 handshake in `src/main/java/com/chesslan/infrastructure/network/` and `src/main/java/com/chesslan/application/usecase/`
- [X] T012 [US1] Update `CreateMatchViewModel`, `CreateMatchController`, and `CreateMatchView.fxml` with category selector (`Sem relógio`, `Bullet`, `Blitz`, `Rapid`, `Clássico`, `Personalizado`), preset buttons, validated `1..180` min / `0..60` s custom inputs, and waiting badge in `src/main/java/com/chesslan/presentation/screen/creatematch/` and `src/main/resources/fxml/CreateMatchView.fxml`
- [X] T013 [US1] Update `FindMatchViewModel` lobby description formatting to display `TimeControl.label()` in `src/main/java/com/chesslan/presentation/screen/findmatch/FindMatchViewModel.java`

**Checkpoint**: User Story 1 complete — hosts and clients pair with agreed `TimeControl`

---

## Phase 3: User Story 2 - Exibição e Sincronização Autoritativa dos Relógios Durante a Partida (Priority: P1)

**Goal**: Relógios das Brancas e Pretas exibidos juntos às `PlayerBar`s, destaque do relógio em contagem, incremento aplicado pelo host após cada lance, `CLOCK_SYNC` periódico (`1_000 ms`) e formatação com décimos de segundo (`MM:SS.d`) abaixo de `20s`

**Independent Test**: Jogar partida `1+2` em loopback verificando incremento aplicado apenas pelo host, `CLOCK_SYNC` rejeitado se enviado por cliente, realinhamento do cliente dentro de `<= 500 ms` e formatação `MM:SS` / `MM:SS.d` / `H:MM:SS`

### Tests for User Story 2

- [X] T014 [P] [US2] Update `ProtocolCodecAndValidatorTest` to test `CLOCK_SYNC` round-trip, `HOST`-only permission enforcement for `CLOCK_SYNC`, and `PROTOCOL_MISMATCH` for v1 envelopes in `src/test/java/com/chesslan/infrastructure/network/protocol/ProtocolCodecAndValidatorTest.java`
- [X] T015 [P] [US2] Add synchronized clock & increment test case to `TcpMatchSyncIntegrationTest` verifying host clock authority, increment on `MOVE_ACCEPTED`, and `CLOCK_SYNC` delivery in `src/test/java/com/chesslan/infrastructure/network/tcp/TcpMatchSyncIntegrationTest.java`

### Implementation for User Story 2

- [X] T016 [US2] Update `ProtocolValidator`, `MoveAcceptedPayload`, `ClockSyncPayload`, `TcpHostServer`, `TcpClientConnection`, `MatchHostTransportPort`, and `MatchClientTransportPort` for `CLOCK_SYNC` and move-level clock snapshots in `src/main/java/com/chesslan/infrastructure/network/` and `src/main/java/com/chesslan/application/port/`
- [X] T017 [US2] Integrate `ChessClock` into `GameSession` (with `LongSupplier` constructor support, move clock update, and `ClockSnapshot` exposure) in `src/main/java/com/chesslan/domain/model/GameSession.java`
- [X] T018 [US2] Update `ActiveMatchUseCase` to run serialized host clock ticker (`100 ms`), emit `CLOCK_SYNC` every `1_000 ms`, apply authoritative clock snapshots on client, and notify `SessionUiObserver.onClockUpdated` in `src/main/java/com/chesslan/application/usecase/ActiveMatchUseCase.java`
- [X] T019 [US2] Extend `PlayerBar` with integrated chess clock display, `formatClockMs` (`MM:SS`, `MM:SS.d` when `< 20_000 ms`, `H:MM:SS` when `>= 3_600_000 ms`), and active/idle/low-time CSS state classes in `src/main/java/com/chesslan/presentation/component/PlayerBar.java`
- [X] T020 [US2] Update `GameViewModel`, `GameController`, and `GameView.fxml` with `100 ms` JavaFX `Timeline` smooth visual countdown, instant resync on host updates, and top bar `timeControl` badge in `src/main/java/com/chesslan/presentation/screen/game/` and `src/main/resources/fxml/GameView.fxml`

**Checkpoint**: User Story 2 complete — clocks count smoothly, increment per move, and stay host-synchronized

---

## Phase 4: User Story 3 - Encerramento por Tempo Esgotado (Time Out) (Priority: P1)

**Goal**: Host detecta zeramento do relógio oficial, verifica material suficiente do oponente (FIDE), encerra imediatamente com `TIME_OUT` ou `TIME_OUT_INSUFFICIENT_MATERIAL`, rejeita lances atrasados e notifica ambos os lados

**Independent Test**: Usar `LongSupplier` determinístico em `GameSessionTest` e ticker curto em `TcpMatchSyncIntegrationTest` para confirmar derrota por tempo, empate quando oponente tem apenas Rei/Bispo/Cavalo e rejeição de lance pós-esgotamento

### Tests for User Story 3

- [X] T021 [P] [US3] Add `hasSufficientMatingMaterial` tests (`K` vs `K+Q` = false, `K+B` = false, `K+N` = false, `K+P`/`K+R`/`K+Q`/`K+B+N` = true) in `src/test/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapterTest.java`
- [X] T022 [P] [US3] Add deterministic timeout & late-move rejection tests in `src/test/java/com/chesslan/domain/model/GameSessionTest.java` and live loopback timeout test in `src/test/java/com/chesslan/infrastructure/network/tcp/TcpMatchSyncIntegrationTest.java`

### Implementation for User Story 3

- [X] T023 [US3] Add `hasSufficientMatingMaterial(String fen, PieceColor side)` to `ChessEnginePort` and implement FIDE mating-material check in `ChessLibEngineAdapter` in `src/main/java/com/chesslan/domain/rules/ChessEnginePort.java` and `src/main/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapter.java`
- [X] T024 [US3] Implement `GameSession.checkClockTimeout()` and pre-move timeout guard inside `tryPlayMove` producing `TIME_OUT` or `TIME_OUT_INSUFFICIENT_MATERIAL` in `src/main/java/com/chesslan/domain/model/GameSession.java`
- [X] T025 [US3] Wire authoritative host timeout conclusion, `GAME_ENDED` broadcast with final clock balances, and Portuguese outcome labels in `ActiveMatchUseCase` and `GameEndedPayload` in `src/main/java/com/chesslan/application/usecase/ActiveMatchUseCase.java` and `src/main/java/com/chesslan/infrastructure/network/protocol/ProtocolPayloads.java`

**Checkpoint**: User Story 3 complete — authoritative host timeout ends matches reliably with FIDE rules

---

## Phase 5: User Story 4 - Persistência de Controle de Tempo nos Metadados, PGN e Histórico Offline (Priority: P2)

**Goal**: Salvar `TimeControl` no SQLite e tags `[TimeControl]` / `[Termination]` no PGN, exibindo ritmo e motivo de tempo esgotado no Histórico/Replay offline com 100% de compatibilidade com partidas da Fase 1

**Independent Test**: Finalizar partida cronometrada por `TIME_OUT`, validar tags PGN, abrir Histórico offline e confirmar exibição do `TimeControl` junto a partidas pré-existentes da Fase 1 (`Sem relógio`)

### Tests for User Story 4

- [X] T026 [P] [US4] Update `ChessLibEngineAdapterTest` to assert `[TimeControl "180+2"]`, `[TimeControl "-"]`, and `[Termination "time forfeit"]` tags in generated PGN in `src/test/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapterTest.java`
- [X] T027 [P] [US4] Update `SqliteMatchRepositoryTest` to verify saving and loading `TimeControl` metadata and `TIME_OUT` termination reason in `src/test/java/com/chesslan/infrastructure/persistence/SqliteMatchRepositoryTest.java`

### Implementation for User Story 4

- [X] T028 [US4] Extend `PgnMetadata` and `ChessLibEngineAdapter.buildPgn` to emit `[TimeControl "..."]` (`base+inc` or `"-"`) and standard `[Termination "..."]` values in `src/main/java/com/chesslan/domain/rules/PgnMetadata.java` and `src/main/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapter.java`
- [X] T029 [US4] Update `StoredMatch`, `GameSession.toStoredMatch`, and `MatchRepository.MatchSummary` to include `TimeControl` in `src/main/java/com/chesslan/domain/model/StoredMatch.java`, `src/main/java/com/chesslan/domain/model/GameSession.java`, and `src/main/java/com/chesslan/application/port/MatchRepository.java`
- [X] T030 [US4] Update `SqliteMatchRepository` SQL `INSERT`/`SELECT` statements for `time_control_category`, `initial_time_seconds`, `increment_seconds`, and `time_control_label` in `src/main/java/com/chesslan/infrastructure/persistence/SqliteMatchRepository.java`
- [X] T031 [US4] Update `HistoryReplayViewModel` to display `TimeControl.label()` and Portuguese labels for `TIME_OUT` / `TIME_OUT_INSUFFICIENT_MATERIAL` in `src/main/java/com/chesslan/presentation/screen/history/HistoryReplayViewModel.java`

**Checkpoint**: User Story 4 complete — offline history, PGN, and backward compatibility verified

---

## Phase 6: Polish & Verification

**Purpose**: Cross-cutting boundary verification, full test run, and graphical desktop smoke test

- [X] T032 [P] Update `docs/manual-cross-os-vpn-tests.md` with Phase 2.1 clock & timeout validation steps in `docs/manual-cross-os-vpn-tests.md`
- [X] T033 Run full `JAVA_HOME=/usr/lib/jvm/java-21-openjdk mvn clean test` suite including `ArchitectureBoundaryTest` and verify zero regressions
- [X] T034 Run JavaFX desktop smoke test on `DISPLAY=:0` with `-Dchesslan.data.dir` validating `V1 → V2` migration and `CreateMatchView` / `GameView` startup

---

## Dependencies & Execution Order

- **Phase 1 (Foundational)**: Blocks all user stories (`T004`–`T007` must finish before `US1`–`US4`).
- **Phase 2 (`US1`)**: Depends on Phase 1 (`TimeControl`).
- **Phase 3 (`US2`)**: Depends on Phase 1 (`ChessClock`, CSS tokens) and Phase 2 (`TimeControl` in handshake/session).
- **Phase 4 (`US3`)**: Depends on Phase 3 (`GameSession` + `ActiveMatchUseCase` clock loop).
- **Phase 5 (`US4`)**: Depends on Phase 1 (`V2__time_control.sql`, `TimeControl`), Phase 4 (`TIME_OUT*` termination reasons).
- **Phase 6 (Polish)**: Depends on `US1`–`US4` completion.

### Parallel Opportunities

- Phase 1: `T001`, `T002`, `T003`, `T004`, `T007` can run in parallel.
- Phase 2 (`US1`): `T008`, `T009`, `T010` can run in parallel.
- Phase 3 (`US2`): `T014`, `T015` can run in parallel.
- Phase 4 (`US3`): `T021`, `T022` can run in parallel.
- Phase 5 (`US4`): `T026`, `T027` can run in parallel.
