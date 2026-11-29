# Implementation Plan: ChessLAN — Fase 1 (MVP)

**Branch**: `001-chesslan-mvp` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/spec.md)

**Input**: Feature specification from `/specs/001-chesslan-mvp/spec.md`

## Summary

O **ChessLAN (Fase 1 — MVP)** é uma aplicação desktop nativa em **Java 21 LTS + JavaFX 21** para partidas de xadrez multiplayer em rede local (LAN) ou VPNs virtuais (Radmin VPN, ZeroTier, Hamachi, Tailscale), sem servidor externo ou nuvem. A arquitetura segue **Clean Architecture em 4 camadas** (`domain`, `application`, `infrastructure`, `presentation` com **MVVM**), topologia descentralizada **Host autoritativo sobre TCP** com protocolo JSON enquadrado/versionado, descoberta automática **UDP** com fallback obrigatório por `IP:Porta`, validação oficial das regras via **`chesslib`** encapsulada atrás de `ChessEnginePort`, persistência local independente e idempotente em **SQLite** nos dois computadores, histórico offline com reprodução lance a lance, temas **Claro e Escuro** e empacotamento nativo multiplataforma via **`jlink` + `jpackage`** para Windows e Linux.

## Technical Context

**Language/Version**: Java 21 LTS (OpenJDK 21, compilação com `maven.compiler.release=21`)

**Primary Dependencies** *(compatíveis com Java 21 LTS e licenças permissivas/GPL+CE)*:
- UI Desktop: `org.openjfx:javafx-controls` & `javafx-fxml` (`21.0.2`, GPLv2+Classpath Exception) + `javafx-maven-plugin` (`0.0.8`)
- Regras do Xadrez & PGN/FEN: `com.github.bhlangonijr:chesslib:1.3.7` (JitPack, Apache-2.0, isolada via `ChessEnginePort`)
- Serialização de Protocolo: `com.fasterxml.jackson.core:jackson-databind` (`2.17.x`, Apache-2.0 — JSON estruturado versionado; zero serialização nativa Java)
- Persistência JDBC: `org.xerial:sqlite-jdbc` (`3.54.1.0`, Apache-2.0 — binários nativos Windows/Linux embutidos)
- Logging: `org.slf4j:slf4j-api` (`2.0.x`, MIT) + `ch.qos.logback:logback-classic` (`1.5.x`, EPL-1.0/LGPL-2.1)

**Storage**: SQLite local independente por computador (modo WAL, migrações SQL versionadas `V1__init.sql`, diretório de dados XDG no Linux e `%LOCALAPPDATA%` / `%APPDATA%` no Windows; fora da pasta de instalação)

**Testing**: JUnit 5 (`junit-jupiter`) + Mockito (`mockito-core` / `mockito-junit-jupiter`) + testes de integração TCP loopback e SQLite em diretório temporário

**Target Platform**: Desktop Windows (10/11 x64) e Linux (x64, X11/Wayland), empacotado via `jlink` + `jpackage` com runtime Java 21 embutido

**Project Type**: Aplicação desktop multiplataforma (`desktop-app`) Maven não-modular com classe `Launcher` separada

**Performance Goals**:
- Transmissão e renderização de lance em LAN/VPN < 300 ms (excluindo latência de rede)
- Interface JavaFX responsiva a 60 fps durante seleção, destaque de casas legais e arrastar/soltar
- Carregamento de histórico e início de reprodução offline < 5 s

**Constraints**:
- Zero dependência de servidor externo ou nuvem; 100% funcional offline para histórico/replay
- Zero caminhos absolutos dependentes de SO; conformidade XDG Base Directory (Linux) e Windows AppData
- Proibido uso de `ObjectInputStream`/`Serializable` na rede; limite estrito de frame TCP (`65_536` bytes) e validação completa no host
- Escopo estrito da Fase 1 MVP (sem relógio ativo, sem chat, sem reconexão ativa, sem IA/Stockfish, sem torneios/espectador)

**Scale/Scope**: Partidas 1v1 ponto-a-ponto em LAN/VPN; histórico local de dezenas a milhares de partidas por máquina; 6 telas principais (Home, CreateMatch, FindMatch, Game, History/Replay, Settings) em temas Claro e Escuro

## Constitution Check

*GATE: Evaluated before Phase 0 research and re-verified after Phase 1 design.*

| Princípio / Restrição | Status (Pre-Design & Post-Design) | Evidência no Design |
|---|---|---|
| **I. Modular Clean Architecture & Layer Isolation** | **PASS** | Pacotes `domain`, `application`, `infrastructure`, `presentation` e `app` com regras explícitas em [domain-ports.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/contracts/domain-ports.md); zero import de JavaFX/JDBC/Net no `domain`. |
| **II. Authoritative Host & Secure Multiplayer Protocol** | **PASS** | Topologia Host autoritativo + framing TCP 4-byte + JSON Jackson versionado (`v1`), `MAX_FRAME_BYTES=65536`, validação de turno/ply/permissão e executor serializado por sessão em [network-protocol.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/contracts/network-protocol.md). |
| **III. Library-First Chess Rules & Automated Testability** | **PASS** | `chesslib` encapsulada em `ChessLibEngineAdapter`; suíte JUnit 5 + Mockito para regras, protocolo, TCP loopback e SQLite definida em [quickstart.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/quickstart.md). |
| **IV. Local-First Persistence & Idempotent History** | **PASS** | SQLite local por máquina, `match_id PRIMARY KEY` com `INSERT OR IGNORE`, persistência condicional (`moves >= 1`) e replay offline em [data-model.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/data-model.md). |
| **V. Cross-Platform Native Desktop & Cohesive Design System** | **PASS** | `OsAppPaths` (XDG Linux / AppData Windows), `jlink` + `jpackage` e Design System próprio Claro/Escuro em [design-system.md](file:///home/debhg/Projetos/xadrez-local/specs/001-chesslan-mvp/contracts/design-system.md). |
| **Roadmap & Phase Gate** | **PASS** | Escopo travado na Fase 1 (MVP) conforme `spec.md` clarificada; Fases 2–4 documentadas apenas como fronteiras de extensibilidade. |

## Project Structure

### Documentation (this feature)

```text
specs/001-chesslan-mvp/
├── spec.md                       # Especificação clarificada (Fase 1 MVP)
├── plan.md                       # Este arquivo (/speckit-plan)
├── research.md                   # Decisões técnicas e pesquisa (Fase 0)
├── data-model.md                 # Entidades de domínio e schema SQLite (Fase 1)
├── quickstart.md                 # Guia de validação automatizada e manual (Fase 1)
├── checklists/
│   └── requirements.md           # Checklist de qualidade da spec (16/16)
├── contracts/
│   ├── network-protocol.md       # Protocolo TCP/UDP v1 e regras de validação
│   ├── domain-ports.md           # Portas Clean Architecture e regras de dependência
│   └── design-system.md          # Tokens Claro/Escuro, tipografia e telas JavaFX
└── tasks.md                      # Saída futura de /speckit-tasks
```

### Source Code (repository root)

```text
xadrez-local/
├── .gitignore
├── pom.xml
├── docs/
│   └── manual-cross-os-vpn-tests.md
├── packaging/
│   ├── icons/
│   ├── linux/                    # Scripts jlink/jpackage Linux (.deb/.rpm/app-image)
│   └── windows/                  # Scripts jlink/jpackage Windows (.msi/.exe/app-image)
└── src/
    ├── main/
    │   ├── java/com/chesslan/
    │   │   ├── app/              # ChessLanLauncher, ChessLanApp, AppContext (wiring manual)
    │   │   ├── domain/
    │   │   │   ├── model/        # PlayerProfile, MatchConfig, MatchLobby, GameSession, MoveRecord, GameOutcome, StoredMatch
    │   │   │   └── rules/        # ChessEnginePort, LegalMoveOption, MoveValidationResult, PgnMetadata
    │   │   ├── application/
    │   │   │   ├── port/         # MatchRepository, ProfileRepository, MatchHostTransportPort, MatchClientTransportPort, DiscoveryPort, AppPathsPort
    │   │   │   └── usecase/      # ProfileUseCase, HostMatchUseCase, JoinMatchUseCase, ActiveMatchUseCase, HistoryUseCase
    │   │   ├── infrastructure/
    │   │   │   ├── chess/        # ChessLibEngineAdapter
    │   │   │   ├── network/
    │   │   │   │   ├── protocol/ # MessageEnvelope, DTOs v1, JsonFrameCodec, ProtocolValidator
    │   │   │   │   ├── tcp/      # TcpHostServer, TcpClientConnection, HeartbeatMonitor
    │   │   │   │   └── discovery/# UdpDiscoveryService, NetworkInterfaceResolver
    │   │   │   ├── persistence/  # SqliteConnectionFactory, SqliteSchemaMigrator, SqliteMatchRepository, SqliteProfileRepository
    │   │   │   └── platform/     # OsAppPaths (XDG Linux / Windows AppData + -Dchesslan.data.dir)
    │   │   └── presentation/
    │   │       ├── theme/        # ThemeManager (DARK/LIGHT runtime switching)
    │   │       ├── navigation/   # SceneNavigator
    │   │       ├── component/    # ChessBoardView, PromotionDialog, MoveListPanel, PlayerBar
    │   │       └── screen/       # home, creatematch, findmatch, game, history, settings (FXML + ViewModels)
    │   └── resources/
    │       ├── fxml/
    │       ├── css/              # app.css, tokens-dark.css, tokens-light.css
    │       ├── assets/           # Peças de xadrez + ícone do aplicativo
    │       ├── db/migrations/    # V1__init.sql
    │       └── logback.xml
    └── test/
        └── java/com/chesslan/
            ├── domain/
            ├── application/
            └── infrastructure/   # ChessLibEngineAdapterTest, ProtocolCodecTest, TcpMatchIntegrationTest, SqliteMatchRepositoryTest
```

**Structure Decision**: Projeto único Maven (`src/main` + `src/test`) com pacotes rigorosamente separados por camadas da Clean Architecture (`domain`, `application`, `infrastructure`, `presentation`, `app`), evitando complexidade desnecessária de múltiplos submódulos Maven no MVP, mantendo isolamento testável e preparação direta para `jlink` + `jpackage`. Também inclui a inicialização do Git (`git init`) e criação das skills de projeto aprovadas antes da implementação.

## Complexity Tracking

Nenhuma violação constitucional identificada. Todas as abstrações adotadas (`ChessEnginePort`, `MatchRepository`, portas de transporte e `AppPathsPort`) são exigidas diretamente pelos Princípios I, II, III, IV e V da Constituição.
