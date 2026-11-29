---

description: "Actionable, dependency-ordered task list for ChessLAN Phase 1 (MVP)"
---

# Tasks: ChessLAN — Fase 1 (MVP)

**Input**: Design documents from `/specs/001-chesslan-mvp/`
**Prerequisites**: [plan.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/plan.md), [spec.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/spec.md), [research.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/research.md), [data-model.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/data-model.md), [contracts/](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/contracts/), [quickstart.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/quickstart.md)

**Tests**: Automated JUnit 5 + Mockito tests are REQUIRED per Constitution Principle III (chess rules, special moves, check/draw, SQLite idempotency, TCP protocol validation, loopback synchronization, disconnects, and PGN).

**Organization**: Tasks are grouped by user story (`US1`–`US6`) to enable independent implementation and testing of each increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story label (`[US1]`..`[US6]`) for story phases only

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project configuration, Maven build setup, logging, and creation of the approved project skills

- [ ] T001 Create `.gitignore` covering `target/`, `.idea/`, `*.iml`, `*.db`, `*.log`, and OS temp files in `.gitignore`
- [ ] T002 Create `pom.xml` targeting Java 21 (`maven.compiler.release=21`) with pinned dependencies and verified licenses (`javafx-controls`/`javafx-fxml` `21.0.2`, `chesslib:1.3.7` via JitPack, `jackson-databind:2.17.2`, `sqlite-jdbc:3.54.1.0`, `slf4j-api:2.0.16`, `logback-classic:1.5.12`, `junit-jupiter:5.11.3`, `mockito-junit-jupiter:5.14.2`, `javafx-maven-plugin:0.0.8`, `maven-dependency-plugin`) in `pom.xml`
- [ ] T003 [P] Configure rolling file and console logging using `${chesslan.logs.dir}` property in `src/main/resources/logback.xml`
- [ ] T004 [P] Create project skill `java-architecture` defining Clean Architecture 4-layer boundaries and MVVM rules in `.agents/skills/java-architecture/SKILL.md`
- [ ] T005 [P] Create project skill `java-networking` defining 4-byte TCP JSON framing, UDP LAN discovery, and Radmin/VPN interface selection in `.agents/skills/java-networking/SKILL.md`
- [ ] T006 [P] Create project skill `chess-domain-logic` defining `ChessEnginePort` usage, SAN/FEN/PGN rules, and replay determinism in `.agents/skills/chess-domain-logic/SKILL.md`
- [ ] T007 [P] Create project skill `javafx-design-system` defining ChessLAN Light/Dark CSS tokens, FXML conventions, and JavaFX board interaction patterns in `.agents/skills/javafx-design-system/SKILL.md`
- [ ] T008 [P] Create project skill `java-testing` defining JUnit 5, Mockito, TCP loopback, and temporary SQLite testing conventions in `.agents/skills/java-testing/SKILL.md`
- [ ] T009 [P] Create project skill `desktop-packaging` defining non-modular `jlink` + `jpackage` workflows for Linux and Windows in `.agents/skills/desktop-packaging/SKILL.md`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core domain models, chess rules adapter, OS paths, SQLite migrations, Design System tokens, and JavaFX app bootstrap

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Tests for Foundational Chess Engine & Platform Paths

- [ ] T010 [P] Write JUnit 5 tests verifying XDG Linux, Windows AppData, and `-Dchesslan.data.dir` override resolution in `src/test/java/com/chesslan/infrastructure/platform/OsAppPathsTest.java`
- [ ] T011 [P] Write JUnit 5 tests covering legal/illegal moves, castling, en passant, promotion, check, checkmate, stalemate, insufficient material, threefold repetition, 50-move rule, and PGN export in `src/test/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapterTest.java`

### Implementation for Foundational Core

- [ ] T012 [P] Create domain enums (`PieceColor`, `ColorPreference`, `ThemeMode`, `SessionStatus`, `LobbyStatus`, `AdapterKind`, `PromotionPiece`, `GameResult`, `TerminationReason`) in `src/main/java/com/chesslan/domain/model/DomainEnums.java`
- [ ] T013 [P] Create domain value objects (`PlayerProfile` with `displayName` 1..32 trimmed non-blank validation, `NetworkAdapterInfo`, `ParticipantInfo`, `MoveRecord`, `GameOutcome`) in `src/main/java/com/chesslan/domain/model/`
- [ ] T014 [P] Create domain chess rules contract (`ChessEnginePort`, `ChessPositionState`, `LegalMoveOption`, `MoveValidationResult`, `PgnMetadata`) in `src/main/java/com/chesslan/domain/rules/`
- [ ] T015 [P] Create application port interfaces (`AppPathsPort`, `ProfileRepository`, `MatchRepository`, `MatchHostTransportPort`, `MatchClientTransportPort`, `DiscoveryPort`, `NetworkInterfacePort`) in `src/main/java/com/chesslan/application/port/`
- [ ] T016 Implement `OsAppPaths` following Linux XDG (`XDG_DATA_HOME`, `XDG_CONFIG_HOME`, `XDG_STATE_HOME`), Windows (`LOCALAPPDATA`, `APPDATA`), and `-Dchesslan.data.dir` override in `src/main/java/com/chesslan/infrastructure/platform/OsAppPaths.java`
- [ ] T017 Create initial SQLite schema migration (`schema_migrations`, `player_profile`, `matches`, `match_moves`, indexes) in `src/main/resources/db/migrations/V1__init.sql`
- [ ] T018 Implement `SqliteConnectionFactory` (WAL mode, `foreign_keys=ON`, `busy_timeout=5000`) and `SqliteSchemaMigrator` in `src/main/java/com/chesslan/infrastructure/persistence/`
- [ ] T019 Implement `ChessLibEngineAdapter` wrapping `com.github.bhlangonijr.chesslib.Board` and PGN generation behind `ChessEnginePort` in `src/main/java/com/chesslan/infrastructure/chess/ChessLibEngineAdapter.java`
- [ ] T020 [P] Create Design System CSS token stylesheets for Dark and Light themes plus shared layout rules in `src/main/resources/css/tokens-dark.css`, `src/main/resources/css/tokens-light.css`, and `src/main/resources/css/app.css`
- [ ] T021 [P] Add chess piece vector/high-DPI assets (white/black K, Q, R, B, N, P) and application icon in `src/main/resources/assets/pieces/` and `src/main/resources/assets/icon.png`
- [ ] T022 Implement `ThemeManager` (runtime `DARK`/`LIGHT` switching) and `SceneNavigator` in `src/main/java/com/chesslan/presentation/theme/ThemeManager.java` and `src/main/java/com/chesslan/presentation/navigation/SceneNavigator.java`
- [ ] T023 Implement `AppContext` (manual DI wiring), `ChessLanApp` (`javafx.application.Application` with global `stop()` / `Stage.setOnCloseRequest` hook releasing active TCP servers, client sockets, UDP discovery, and executors across all screens), and non-JavaFX `ChessLanLauncher` entrypoint in `src/main/java/com/chesslan/app/`

**Checkpoint**: Foundation ready — `mvn test` passes foundational tests and app window boots cleanly

---

## Phase 3: User Story 1 - Perfil Local e Navegação Inicial (Priority: P1) 🎯 MVP

**Goal**: Jogador cadastra/persiste seu nome localmente na primeira abertura e navega entre Criar Partida, Encontrar Partida, Histórico, Configurações e Sair

**Independent Test**: Abrir aplicativo sem perfil salvo, tentar salvar nome vazio (bloqueado), salvar nome válido, reiniciar aplicativo e confirmar persistência automática e navegação pelas telas

### Tests for User Story 1

- [ ] T024 [P] [US1] Write JUnit 5 + Mockito unit tests for `ProfileUseCase` (blank name rejection, trim, max 32 chars, first-run default profile) in `src/test/java/com/chesslan/application/usecase/ProfileUseCaseTest.java`
- [ ] T025 [P] [US1] Write SQLite integration test for `SqliteProfileRepository` load/update round-trip in `src/test/java/com/chesslan/infrastructure/persistence/SqliteProfileRepositoryTest.java`

### Implementation for User Story 1

- [ ] T026 [US1] Implement `SqliteProfileRepository` persisting single-row `player_profile` (`id = 1`, `player_id`, `display_name`, `theme_mode`, `show_coordinates`, `preferred_interface`) in `src/main/java/com/chesslan/infrastructure/persistence/SqliteProfileRepository.java`
- [ ] T027 [US1] Implement `ProfileUseCase` (`loadProfile`, `updateDisplayName`, `updatePreferences`, validation rules) in `src/main/java/com/chesslan/application/usecase/ProfileUseCase.java`
- [ ] T028 [US1] Implement `HomeViewModel`, `HomeController`, and `HomeView.fxml` with first-run name prompt, active player badge, and navigation buttons (Create, Find, History, Settings, Exit) in `src/main/java/com/chesslan/presentation/screen/home/` and `src/main/resources/fxml/HomeView.fxml`
- [ ] T029 [US1] Wire `ProfileUseCase` and `HomeView` as initial scene in `AppContext` and `ChessLanApp` in `src/main/java/com/chesslan/app/`

**Checkpoint**: User Story 1 fully functional and independently verifiable

---

## Phase 4: User Story 2 - Criar Partida como Anfitrião (Priority: P1)

**Goal**: Jogador configura sala (nome da partida 1..48 chars, cor Brancas/Pretas/Aleatória, "Sem relógio", interface de rede LAN ou VPN virtual), inicia servidor TCP e visualiza IP/porta/"Aguardando jogador" com anúncio UDP opcional e cancelamento limpo

**Independent Test**: Abrir Criar Partida, selecionar interface de rede (LAN ou adaptador Radmin VPN/virtual), iniciar sala, verificar IP/porta/"Sem relógio"/"Aguardando jogador" e cancelar sala verificando encerramento de porta TCP e beacon UDP

### Tests for User Story 2

- [ ] T030 [P] [US2] Write JUnit 5 tests for `JsonFrameCodec` and `ProtocolValidator` (4-byte framing, `MAX_FRAME_BYTES = 65_536` rejection, `protocolVersion != 1` rejection, malformed JSON) in `src/test/java/com/chesslan/infrastructure/network/protocol/ProtocolCodecAndValidatorTest.java`
- [ ] T031 [P] [US2] Write JUnit 5 + Mockito tests for `HostMatchUseCase` (matchName validation, port range 1024..65535, lobby lifecycle, safe cancel) in `src/test/java/com/chesslan/application/usecase/HostMatchUseCaseTest.java`

### Implementation for User Story 2

- [ ] T032 [P] [US2] Create `MatchConfig` and `MatchLobby` domain models (`lobbyId`, `matchName` 1..48 chars, `colorPreference`, `timeControlLabel = "UNLIMITED"`, `tcpPort` default `44555`, `LobbyStatus`) in `src/main/java/com/chesslan/domain/model/`
- [ ] T033 [P] [US2] Create versioned protocol envelope and payload DTOs (`MessageEnvelope`, `MessageType`, `HelloPayload`, `WelcomePayload`, `JoinRejectedPayload`, `LobbyBeacon`, `ErrorPayload`) in `src/main/java/com/chesslan/infrastructure/network/protocol/`
- [ ] T034 [US2] Implement `JsonFrameCodec` (4-byte big-endian length prefix + UTF-8 Jackson serialization, max 64 KiB guard) and `ProtocolValidator` in `src/main/java/com/chesslan/infrastructure/network/protocol/`
- [ ] T035 [US2] Implement `NetworkInterfaceResolver` enumerating active IPv4 adapters (`PHYSICAL_LAN`, `VIRTUAL_VPN` such as Radmin `26.x.x.x`/ZeroTier/Hamachi/Tailscale, broadcast addresses) in `src/main/java/com/chesslan/infrastructure/network/discovery/NetworkInterfaceResolver.java`
- [ ] T036 [US2] Implement `TcpHostServer` binding `0.0.0.0:<port>` with `SO_REUSEADDR`, single-client slot enforcement (`ROOM_FULL` for 3rd player), and deterministic shutdown in `src/main/java/com/chesslan/infrastructure/network/tcp/TcpHostServer.java`
- [ ] T037 [US2] Implement UDP beacon broadcaster (`port 44556`, every `2_000 ms` while `WAITING_FOR_PLAYER`, directed subnet broadcast) in `src/main/java/com/chesslan/infrastructure/network/discovery/UdpDiscoveryService.java`
- [ ] T038 [US2] Implement `HostMatchUseCase` coordinating `TcpHostServer`, `UdpDiscoveryService`, and `NetworkInterfaceResolver` in `src/main/java/com/chesslan/application/usecase/HostMatchUseCase.java`
- [ ] T039 [US2] Implement `CreateMatchViewModel`, `CreateMatchController`, and `CreateMatchView.fxml` (color selector, adapter dropdown, "Sem relógio" badge, waiting panel displaying both selected interface IP as primary copyable `IP:Port` and detected primary local LAN IP when distinct, plus cancel action) in `src/main/java/com/chesslan/presentation/screen/creatematch/` and `src/main/resources/fxml/CreateMatchView.fxml`

**Checkpoint**: User Story 2 functional — host creates lobby, advertises over LAN, displays selected VPN/LAN IP:Port, and cancels cleanly

---

## Phase 5: User Story 3 - Descobrir e Entrar em Partida (LAN, Radmin VPN e VPNs Semelhantes) (Priority: P1)

**Goal**: Segundo jogador visualiza partidas descobertas na LAN em tempo real ou conecta manualmente via `IP:Porta` (Radmin VPN e similares), recebe cor atribuída (inclusive sorteio `RANDOM`) e entra na partida

**Independent Test**: Subir Host em instância 1; instância 2 descobre via lista UDP OU conecta manualmente via `127.0.0.1:44555` (ou IP virtual VPN); 3ª instância recebe erro claro `ROOM_FULL` sem travar UI

### Tests for User Story 3

- [ ] T040 [P] [US3] Write TCP loopback integration test verifying `HELLO`/`WELCOME` handshake, `RANDOM` color assignment, invalid port/unreachable host error handling, and `ROOM_FULL` rejection for 3rd client in `src/test/java/com/chesslan/infrastructure/network/tcp/TcpHandshakeIntegrationTest.java`

### Implementation for User Story 3

- [ ] T041 [US3] Complete `UdpDiscoveryService` listener mode (`port 44556`, `6_000 ms` stale-lobby expiration, thread-safe lobby list updates) in `src/main/java/com/chesslan/infrastructure/network/discovery/UdpDiscoveryService.java`
- [ ] T042 [US3] Implement `TcpClientConnection` with `CONNECT_TIMEOUT_MS = 5_000`, `HANDSHAKE_TIMEOUT_MS = 5_000`, `HELLO` dispatch, and clean error callbacks in `src/main/java/com/chesslan/infrastructure/network/tcp/TcpClientConnection.java`
- [ ] T043 [US3] Implement `JoinMatchUseCase` (discover lobbies, validate manual IP/port, connect, resolve definitive White/Black pairing from `WELCOME`) in `src/main/java/com/chesslan/application/usecase/JoinMatchUseCase.java`
- [ ] T044 [US3] Implement `FindMatchViewModel`, `FindMatchController`, and `FindMatchView.fxml` (live LAN lobby table + manual `IP:Port` panel for Radmin VPN / virtual LANs + clear connection status/errors) in `src/main/java/com/chesslan/presentation/screen/findmatch/` and `src/main/resources/fxml/FindMatchView.fxml`

**Checkpoint**: Host and Client can pair over LAN discovery or manual `IP:Port` (Radmin VPN compatible) and transition to the Game screen

---

## Phase 6: User Story 4 - Jogar Partida Completa Sincronizada com Regras Oficiais (Priority: P1)

**Goal**: Dois jogadores jogam partida completa sincronizada com tabuleiro interativo (clique + arrastar/soltar), movimentos legais, roque, en passant, promoção, xeque, proposta de empate mútuo, abandono e detecção de desconexão por timeout

**Independent Test**: Jogar partida completa em loopback entre duas instâncias exercitando clique, arrastar/soltar, lance ilegal bloqueado, roque, en passant, promoção, xeque, proposta de empate (recusada e aceita), abandono e queda abrupta após timeout

### Tests for User Story 4

- [ ] T045 [P] [US4] Write JUnit 5 tests for `GameSession` state machine (turn ownership, `expectedPly` stale rejection, single pending draw offer, draw refusal cooldown at same ply, serialized concurrent mate vs resign) in `src/test/java/com/chesslan/domain/model/GameSessionTest.java`
- [ ] T046 [P] [US4] Write TCP loopback integration test for full synchronized match flow (`MOVE_REQUEST`/`MOVE_ACCEPTED`/`MOVE_REJECTED`, `DRAW_OFFER`/`DRAW_RESPONSE`, `RESIGN`, `GAME_ENDED`, `PING`/`PONG` heartbeat timeout, and loopback move-reflection latency `< 300 ms` assertion) in `src/test/java/com/chesslan/infrastructure/network/tcp/TcpMatchSyncIntegrationTest.java`

### Implementation for User Story 4

- [ ] T047 [P] [US4] Create gameplay protocol DTOs (`MoveRequestPayload`, `MoveAcceptedPayload`, `MoveRejectedPayload`, `DrawOfferPayload`, `DrawResponsePayload`, `ResignPayload`, `GameEndedPayload`, `PingPongPayload`) in `src/main/java/com/chesslan/infrastructure/network/protocol/`
- [ ] T048 [US4] Implement `GameSession` domain aggregate with serialized transition rules, legal move lookup delegation, draw offer cooldown, and `GameOutcome` creation in `src/main/java/com/chesslan/domain/model/GameSession.java`
- [ ] T049 [US4] Implement `HeartbeatMonitor` (`PING` every `5_000 ms`, `INACTIVITY_TIMEOUT_MS = 15_000` disconnect trigger) in `src/main/java/com/chesslan/infrastructure/network/tcp/HeartbeatMonitor.java`
- [ ] T050 [US4] Implement `ActiveMatchUseCase` (host single-threaded session executor validating client/local moves, draw offers, resignations, disconnect termination, and broadcasting official state; client projection updates including local `DISCONNECT_TIMEOUT` synthesis when `HeartbeatMonitor` times out before `GAME_ENDED`) in `src/main/java/com/chesslan/application/usecase/ActiveMatchUseCase.java`
- [ ] T051 [P] [US4] Implement `ChessBoardView` custom JavaFX control (8x8 `GridPane` + drag overlay `Pane`, orientation flip, toggleable coordinates, selection highlight, legal dots/capture rings, last-move highlight, king-in-check radial alert, click-to-move & smooth drag-and-drop) in `src/main/java/com/chesslan/presentation/component/ChessBoardView.java`
- [ ] T052 [P] [US4] Implement `PromotionDialog`, `MoveListPanel`, and `PlayerBar` reusable JavaFX components in `src/main/java/com/chesslan/presentation/component/`
- [ ] T053 [US4] Implement `GameViewModel`, `GameController`, and `GameView.fxml` (responsive 2-column layout, turn & connection badges, Draw Offer prompt banner, Resign confirmation, window-close confirmation during active match, end-of-game summary modal) in `src/main/java/com/chesslan/presentation/screen/game/` and `src/main/resources/fxml/GameView.fxml`

**Checkpoint**: Complete 2-player multiplayer matches work end-to-end with authoritative host validation

---

## Phase 7: User Story 5 - Persistência Local Independente e Reprodução Offline do Histórico (Priority: P1)

**Goal**: Ambos os computadores salvam cópia independente e idempotente da partida finalizada (`moves >= 1`) em SQLite e permitem consultar e reproduzir qualquer partida offline passo a passo

**Independent Test**: Finalizar partida entre duas instâncias, simular reenvio de `GAME_ENDED` (verificar zero duplicatas), desconectar rede, abrir Histórico em ambas as instâncias e navegar lance a lance (início, anterior, próximo, fim)

### Tests for User Story 5

- [ ] T054 [P] [US5] Write SQLite integration tests for `SqliteMatchRepository` (atomic save of `matches` + `match_moves`, `INSERT OR IGNORE` idempotency on duplicate `match_id`, `findAllOrderedByDateDesc`, `findById` offline replay reconstruction) in `src/test/java/com/chesslan/infrastructure/persistence/SqliteMatchRepositoryTest.java`
- [ ] T055 [P] [US5] Write JUnit 5 + Mockito unit tests for `HistoryUseCase` verifying 0-move games are not saved and >=1-move games trigger idempotent save + replay step navigation in `src/test/java/com/chesslan/application/usecase/HistoryUseCaseTest.java`

### Implementation for User Story 5

- [ ] T056 [P] [US5] Create `StoredMatch` and `MatchSummary` domain models in `src/main/java/com/chesslan/domain/model/`
- [ ] T057 [US5] Implement `SqliteMatchRepository` with transactional `INSERT OR IGNORE` idempotent persistence and offline queries in `src/main/java/com/chesslan/infrastructure/persistence/SqliteMatchRepository.java`
- [ ] T058 [US5] Implement `HistoryUseCase` (`saveFinishedMatchIfPlayed` enforcing `moves.size() >= 1`, `listMatches`, `loadMatchForReplay`) and hook automatic idempotent persistence into `ActiveMatchUseCase` on both host and client (including local `DISCONNECT_TIMEOUT` termination when `moves.size() >= 1`) in `src/main/java/com/chesslan/application/usecase/HistoryUseCase.java` and `src/main/java/com/chesslan/application/usecase/ActiveMatchUseCase.java`
- [ ] T059 [US5] Implement `HistoryReplayViewModel`, `HistoryReplayController`, and `HistoryReplayView.fxml` (offline match list, metadata header, read-only `ChessBoardView`, clickable `MoveListPanel`, `|<<`, `<`, `>`, `>>|` controls and keyboard arrow navigation) in `src/main/java/com/chesslan/presentation/screen/history/` and `src/main/resources/fxml/HistoryReplayView.fxml`

**Checkpoint**: MVP Core Complete — two machines play, disconnect/finish, and replay matches offline from independent SQLite databases

---

## Phase 8: User Story 6 - Configurações, Tema Claro/Escuro e Preferências Locais (Priority: P2)

**Goal**: Jogador edita nome, alterna instantaneamente entre Tema Claro e Tema Escuro, configura exibição de coordenadas e interface de rede padrão com persistência local

**Independent Test**: Abrir Configurações, alternar Tema Claro/Escuro (verificar mudança imediata em toda a UI), desativar coordenadas, escolher interface preferida, salvar, reiniciar aplicativo e confirmar persistência

### Implementation for User Story 6

- [ ] T060 [US6] Implement `SettingsViewModel`, `SettingsController`, and `SettingsView.fxml` (display name input, Light/Dark theme toggle wired to `ThemeManager`, show-coordinates toggle, preferred network adapter selector) in `src/main/java/com/chesslan/presentation/screen/settings/` and `src/main/resources/fxml/SettingsView.fxml`
- [ ] T061 [US6] Apply persisted `PlayerProfile` preferences (`themeMode`, `showCoordinates`, `preferredNetworkInterface`) on startup and when creating matches/opening board views in `src/main/java/com/chesslan/app/ChessLanApp.java` and `src/main/java/com/chesslan/presentation/screen/creatematch/CreateMatchViewModel.java`

**Checkpoint**: All Phase 1 MVP User Stories (`US1`–`US6`) complete and verified

---

## Phase 9: Polish, Packaging & Cross-Cutting Verification

**Purpose**: Architectural boundary enforcement, native `jpackage` installers for Linux and Windows, manual cross-OS/VPN test guide, and full quickstart validation

- [ ] T062 [P] Write automated architectural boundary test enforcing all Clean Architecture rules: `com.chesslan.domain.*` has zero references to `javafx.*`, `java.sql.*`, `java.net.*`, `chesslib`, or `jackson`; `com.chesslan.application.*` has zero references to `javafx.*` or `com.chesslan.infrastructure.*`; and `com.chesslan.presentation.*` has zero references to `java.sql.*`, `java.net.*`, or `com.chesslan.infrastructure.*` in `src/test/java/com/chesslan/domain/ArchitectureBoundaryTest.java`
- [ ] T063 [P] Create Linux `jlink` + `jpackage` packaging script (`.deb`/`.rpm`/app-image) with explicit `PATH_TO_FX_JMODS` validation and clear error instructions in `packaging/linux/package-linux.sh`
- [ ] T064 [P] Create Windows `jlink` + `jpackage` packaging script (`.msi`/`.exe`/app-image) with explicit `PATH_TO_FX_JMODS` validation and WiX/app-image guidance in `packaging/windows/package-windows.ps1`
- [ ] T065 [P] Document cross-OS manual test script for Windows ↔ Linux LAN and Radmin VPN / virtual LAN validation in `docs/manual-cross-os-vpn-tests.md`
- [ ] T066 Run full automated test suite (`mvn test`), verify Linux `jpackage` build if `jmods` are present, and execute end-to-end validation steps in `specs/001-chesslan-mvp/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Starts immediately — creates `pom.xml`, logging, `.gitignore`, and project skills.
- **Phase 2 (Foundational)**: Depends on `T002` (`pom.xml`) — BLOCKS all user stories (`US1`–`US6`).
- **Phase 3 (`US1` — Profile & Home)**: Depends on Phase 2 completion.
- **Phase 4 (`US2` — Host Create Match)**: Depends on Phase 2 + `US1` profile availability (`T027`).
- **Phase 5 (`US3` — Find & Join Match)**: Depends on `US2` protocol/discovery infrastructure (`T033`–`T037`).
- **Phase 6 (`US4` — Synchronized Gameplay)**: Depends on `US2` + `US3` transport/handshake (`T036`, `T042`).
- **Phase 7 (`US5` — Idempotent Persistence & Offline Replay)**: Depends on Phase 2 (`T017`–`T019`) for repository/replay, and integrates with `US4` (`T050`) at `T058`.
- **Phase 8 (`US6` — Settings & Light/Dark Theme)**: Depends on Phase 2 (`T022`) and `US1` (`T027`).
- **Phase 9 (Polish & Packaging)**: Depends on `US1`–`US6` completion.

### Parallel Opportunities

- Within **Phase 1**: `T003`–`T009` (logback + 6 skills) can all run in parallel after `T002`.
- Within **Phase 2**: `T010`, `T011`, `T012`, `T013`, `T014`, `T015`, `T020`, `T021` can run in parallel.
- Within **Phase 4 (`US2`)**: `T030`, `T031`, `T032`, `T033` can run in parallel.
- Within **Phase 6 (`US4`)**: `T045`, `T046`, `T047`, `T051`, `T052` can run in parallel before `T053` wiring.
- Within **Phase 7 (`US5`)**: `T054`, `T055`, `T056` can run in parallel.
- Within **Phase 9**: `T062`, `T063`, `T064`, `T065` can run in parallel.

---

## Parallel Example: User Story 4 (Gameplay)

```text
# Parallel test & component creation inside Phase 6:
T045 [P] [US4] GameSessionTest (turn/draw/concurrency unit tests)
T046 [P] [US4] TcpMatchSyncIntegrationTest (TCP loopback match sync)
T047 [P] [US4] Gameplay protocol DTOs (MoveRequest/Accepted/Draw/Resign/GameEnded)
T051 [P] [US4] ChessBoardView (click + drag-and-drop + highlights)
T052 [P] [US4] PromotionDialog, MoveListPanel, PlayerBar
```

---

## Implementation Strategy

### Incremental MVP Delivery

1. **Foundation (`Phase 1 + Phase 2`)**: Build Maven skeleton, skills, domain/rules (`chesslib`), `OsAppPaths`, SQLite migrations, and Light/Dark CSS tokens.
2. **Identity & Lobby (`Phase 3 + Phase 4 + Phase 5`)**: Deliver onboarding, host room creation with LAN/Radmin VPN adapter selector, UDP discovery, and manual `IP:Port` join. **Checkpoint**: two instances pair reliably.
3. **Core Chess Experience (`Phase 6`)**: Deliver full interactive board, official rules, mutual draw offer, resign, and disconnect handling. **Checkpoint**: full playable LAN/VPN match.
4. **Offline Persistence & Settings (`Phase 7 + Phase 8`)**: Deliver idempotent SQLite saving on both peers, offline replay, and Light/Dark theme switching. **Checkpoint**: all `SC-001`–`SC-006` criteria satisfied.
5. **Packaging & Release Gate (`Phase 9`)**: Verify architectural boundaries, produce `jpackage` scripts/artifacts, and complete `quickstart.md` validation.
