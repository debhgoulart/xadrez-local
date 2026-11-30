# Implementation Plan: ChessLAN — Fase 2.1 (Relógio Configurável Sincronizado)

**Branch**: `002-chess-clocks` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/spec.md)

**Input**: Feature specification from `/specs/002-chess-clocks/spec.md`

## Summary

A **Fase 2.1 (Relógio Configurável Sincronizado)** adiciona controle de tempo completo ao ChessLAN mantendo a arquitetura Clean Architecture (4 camadas + MVVM) e o **Host como autoridade única oficial do tempo**. Inclui categorias pré-definidas (**Sem relógio**, **Bullet**, **Blitz**, **Rapid**, **Clássico**) e modo **Personalizado** (`1–180` min + `0–60` s incremento), cálculo monotônico no domínio (`ChessClock` com `LongSupplier` injetável), verificação FIDE de material insuficiente ao zerar o tempo (`hasSufficientMatingMaterial`), protocolo de rede **v2** (`WELCOME` com `TimeControl`, saldos de relógio em `MOVE_ACCEPTED` e pacotes periódicos `CLOCK_SYNC`), relógios visuais com décimos de segundo `< 20s` nos temas Claro/Escuro, migração SQLite retrocompatível (`V2__time_control.sql`) e tags PGN `[TimeControl]` / `[Termination]`.

## Technical Context

**Language/Version**: Java 21 LTS (OpenJDK 21, `maven.compiler.release=21`)

**Primary Dependencies**: Mesmas dependências da Fase 1 sem novas bibliotecas externas (`OpenJFX 21.0.2`, `chesslib 1.3.7`, `jackson-databind 2.17.2`, `sqlite-jdbc 3.54.1.0`, `slf4j 2.0.16`, `logback 1.5.12`, `JUnit 5.11.3`, `Mockito 5.14.2`)

**Storage**: SQLite local existente estendido via migração `V2__time_control.sql` (`ALTER TABLE matches ADD COLUMN ... DEFAULT ...`), preservando 100% dos registros da Fase 1 como `NO_CLOCK`

**Testing**: JUnit 5 + Mockito + relógio monotônico determinístico injetável (`LongSupplier`) + testes TCP loopback e migração SQLite V1 → V2

**Target Platform**: Desktop Windows (10/11 x64) e Linux (x64) empacotáveis via `jpackage` e GitHub Actions

**Project Type**: Aplicação desktop JavaFX (`desktop-app`) Maven — extensão incremental do código existente

**Performance Goals**:
- Sincronização de relógio cliente-host com deriva `<= 500 ms` (`CLOCK_SYNC` a cada `1_000 ms` + atualização em cada `MOVE_ACCEPTED`)
- Atualização visual suave a `100 ms` na JavaFX Application Thread sem bloquear I/O
- Encerramento autoritativo por `TIME_OUT` detectado pelo host em até `<= 200 ms` após zerar (ticker `100 ms`)

**Constraints**:
- Zero nova dependência de terceiros
- Nenhuma lógica de tempo autoritativa no cliente ou na camada `presentation`
- Protocolo v2 rejeita explicitamente clientes/hosts v1 incompatíveis com `PROTOCOL_MISMATCH`
- Escopo restrito à Fase 2.1 (sem chat, sem reconexão ativa, sem filtros avançados ou importação PGN)

**Scale/Scope**: Atualiza telas `CreateMatch`, `FindMatch`, `Game` (`PlayerBar`), `HistoryReplay`, além de `domain`, `application`, `infrastructure/network`, `infrastructure/chess` e `infrastructure/persistence`

## Constitution Check

*GATE: Evaluated before Phase 0 and re-verified after Phase 1 design.*

| Princípio / Restrição | Status | Evidência no Design |
|---|---|---|
| **I. Modular Clean Architecture & Layer Isolation** | **PASS** | `TimeControl` e `ChessClock` residem puros em `domain.model` (apenas `LongSupplier` do JDK); UI apenas formata/interpola visualmente em `presentation`. |
| **II. Authoritative Host & Secure Multiplayer Protocol** | **PASS** | Somente o host executa `ChessClock`, aplica incrementos e declara `TIME_OUT`; `ProtocolValidator` permite `CLOCK_SYNC` apenas vindo do `HOST` e eleva versão para `v2` em [clock-protocol-v2.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/contracts/clock-protocol-v2.md). |
| **III. Library-First Chess Rules & Automated Testability** | **PASS** | Verificação de material suficiente FIDE encapsulada em `ChessLibEngineAdapter`; relógio determinístico com `LongSupplier` testado sem `sleep` flakey. |
| **IV. Local-First Persistence & Idempotent History** | **PASS** | Migração `V2__time_control.sql` mantém `match_id PRIMARY KEY` idempotente e retrocompatibilidade total com partidas da Fase 1 em [data-model.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/data-model.md). |
| **V. Cross-Platform Native Desktop & Cohesive Design System** | **PASS** | Tokens CSS Claro/Escuro para relógio ativo/ocioso/crítico em [clock-ui-contract.md](file:///home/debhg/Projetos/xadrez-local/specs/002-chess-clocks/contracts/clock-ui-contract.md). |
| **Roadmap & Phase Gate** | **PASS** | Fase 1 concluída e tagueada (`v0.1.0-mvp`); escopo estrito na Fase 2.1 sem antecipar itens 2.2–2.6. |

## Project Structure

### Documentation (this feature)

```text
specs/002-chess-clocks/
├── spec.md                       # Especificação da Fase 2.1
├── plan.md                       # Este arquivo (/speckit-plan)
├── research.md                   # Decisões técnicas (Fase 0)
├── data-model.md                 # TimeControl, ChessClock e V2__time_control.sql (Fase 1)
├── quickstart.md                 # Cenários de validação automatizada e manual (Fase 1)
├── checklists/
│   └── requirements.md           # Checklist de qualidade (16/16)
├── contracts/
│   ├── clock-protocol-v2.md      # Protocolo TCP/UDP v2 e CLOCK_SYNC
│   └── clock-ui-contract.md      # UI de criação, relógio em partida e histórico
└── tasks.md                      # Saída futura de /speckit-tasks
```

### Source Code Touchpoints (repository root)

```text
src/
├── main/
│   ├── java/com/chesslan/
│   │   ├── domain/
│   │   │   ├── model/            # DomainEnums (+TimeControlCategory, +TIME_OUT*), TimeControl, ChessClock, ClockSnapshot, MatchConfig, MatchLobby, DiscoveredLobby, GameSession, StoredMatch
│   │   │   └── rules/            # ChessEnginePort (+hasSufficientMatingMaterial), PgnMetadata (+timeControl)
│   │   ├── application/
│   │   │   ├── port/             # TransportSignals (+WireTimeControl/ClockSyncPacket), DiscoveryPort, MatchHostTransportPort, MatchClientTransportPort, MatchRepository (+MatchSummary timeControl)
│   │   │   └── usecase/          # PairedMatchContext (+timeControl), HostMatchUseCase, JoinMatchUseCase, ActiveMatchUseCase (ticker 100ms + CLOCK_SYNC 1000ms)
│   │   ├── infrastructure/
│   │   │   ├── chess/            # ChessLibEngineAdapter (hasSufficientMatingMaterial + PGN [TimeControl] & [Termination])
│   │   │   ├── network/
│   │   │   │   ├── protocol/     # MessageType (+CLOCK_SYNC), MessageEnvelope (v2), ProtocolPayloads, ProtocolValidator
│   │   │   │   └── tcp/          # TcpHostServer, TcpClientConnection
│   │   │   └── persistence/      # SqliteSchemaMigrator (multi-version V1->V2), SqliteMatchRepository
│   │   └── presentation/
│   │       ├── component/        # PlayerBar (relógio integrado com formatação MM:SS / MM:SS.d / H:MM:SS + estados CSS)
│   │       └── screen/           # creatematch (presets + personalizado), findmatch (exibir tempo), game (Timeline 100ms + badges), history (exibir tempo + tempo esgotado)
│   └── resources/
│       ├── css/                  # tokens-dark.css, tokens-light.css, app.css (estilos de relógio)
│       ├── db/migrations/        # V2__time_control.sql
│       └── fxml/                 # CreateMatchView.fxml, GameView.fxml
└── test/
    └── java/com/chesslan/
        ├── domain/model/         # TimeControlTest, ChessClockTest, GameSessionTest (atualizado)
        ├── infrastructure/
        │   ├── chess/            # ChessLibEngineAdapterTest (+mating material + PGN TimeControl)
        │   ├── network/protocol/ # ProtocolCodecAndValidatorTest (v2 + CLOCK_SYNC + v1 reject)
        │   ├── network/tcp/      # TcpHandshakeIntegrationTest, TcpMatchSyncIntegrationTest (+clock sync & timeout)
        │   └── persistence/      # SqliteSchemaMigratorTest (V1->V2), SqliteMatchRepositoryTest
```

**Structure Decision**: Extensão incremental direta da arquitetura existente do MVP sem novos submódulos ou dependências externas, preservando 100% do isolamento das camadas validado por `ArchitectureBoundaryTest`.

## Complexity Tracking

Nenhuma violação constitucional identificada.
