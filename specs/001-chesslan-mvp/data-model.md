# Data Model: ChessLAN — Fase 1 (MVP)

**Feature**: `001-chesslan-mvp` | **Date**: 2026-11-29

Este documento define as entidades de domínio, transições de estado e o esquema relacional local em SQLite para a Fase 1 (MVP), com ganchos limpos para as Fases 2–4 sem complexidade especulativa.

---

## 1. Entidades de Domínio (Camada `domain`)

### 1.1. `PlayerProfile`
Representa a identidade local e preferências da instalação.
- `playerId` (`UUID`, imutável, gerado na primeira execução)
- `displayName` (`String`, 1..32 caracteres após `trim`, obrigatório)
- `themeMode` (`ThemeMode`: `DARK` | `LIGHT`, padrão `DARK`)
- `showCoordinates` (`boolean`, padrão `true`)
- `preferredNetworkInterface` (`String`, nullable — nome da interface ou `AUTO`)
- `updatedAt` (`Instant`)

**Regras de validação**:
- `displayName` não pode ser nulo, vazio ou composto apenas por espaços; caracteres de controle são removidos.

---

### 1.2. `NetworkAdapterInfo`
Representa uma interface de rede elegível exibida na criação de partida e configurações.
- `interfaceName` (`String`, ex.: `wlan0`, `eth0`, `radmin0`)
- `displayName` (`String`, nome legível do adaptador)
- `ipv4Address` (`String`, ex.: `26.142.10.5`, `192.168.1.25`)
- `broadcastAddress` (`String`, nullable)
- `adapterKind` (`AdapterKind`: `PHYSICAL_LAN` | `VIRTUAL_VPN` | `OTHER`)

---

### 1.3. `MatchConfig` & `MatchLobby`
Representa a sala aberta pelo anfitrião antes do início da partida.
- `lobbyId` (`UUID`)
- `matchName` (`String`, 1..48 caracteres, padrão `"Partida de <Nome>"`)
- `hostPlayerId` (`UUID`)
- `hostDisplayName` (`String`)
- `colorPreference` (`ColorPreference`: `WHITE` | `BLACK` | `RANDOM`)
- `timeControlLabel` (`String`, fixo no MVP como `"UNLIMITED"` / `"Sem relógio"`)
- `discoverableOnLan` (`boolean`, padrão `true`)
- `advertisedIp` (`String`)
- `tcpPort` (`int`, `1024..65535`, padrão `44555`)
- `status` (`LobbyStatus`: `WAITING_FOR_PLAYER` | `IN_PROGRESS` | `CLOSED`)

---

### 1.4. `GameSession`
Representa o estado oficial da partida em andamento (autoridade no host; projeção sincronizada no cliente).
- `matchId` (`UUID`, chave única global e idempotente da partida)
- `matchName` (`String`)
- `whitePlayer` (`ParticipantInfo`: `playerId`, `displayName`)
- `blackPlayer` (`ParticipantInfo`: `playerId`, `displayName`)
- `initialFen` (`String`, posição inicial padrão `"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"`)
- `currentFen` (`String`)
- `sideToMove` (`PieceColor`: `WHITE` | `BLACK`)
- `moves` (`List<MoveRecord>`)
- `pendingDrawOfferBy` (`PieceColor`, nullable — garante no máximo 1 proposta pendente por vez)
- `drawOfferCooldownPly` (`int` — `ply` em que uma recusa ocorreu, impedindo reenvio antes do próximo lance)
- `status` (`SessionStatus`: `IN_PROGRESS` | `FINISHED`)
- `outcome` (`GameOutcome`, nullable enquanto `IN_PROGRESS`)
- `startedAt` (`Instant`)
- `endedAt` (`Instant`, nullable)

**Transições de Estado (`GameSession`)**:
```text
WAITING_FOR_PLAYER ──(Cliente entra & handshake OK)──► IN_PROGRESS
                                                            │
      ┌──────────────┬───────────────┬──────────────┬───────┴────────┐
      ▼              ▼               ▼              ▼                ▼
  CHECKMATE      AUTO_DRAW      MUTUAL_DRAW     RESIGNATION     DISCONNECT_ABANDON
  (Mate)     (Afogamento/50m/   (Acordo mútuo)  (Abandono)     (Timeout de rede)
              Rep/Insuf.)
      └──────────────┴───────────────┴──────────────┴────────────────┘
                                     │
                                     ▼
                                 FINISHED
                (se moves.size() >= 1 -> persistência idempotente em ambos)
```

---

### 1.5. `MoveRecord`
Representa um meio-lance (*ply*) oficial da partida.
- `plyIndex` (`int`, `1..N`)
- `uci` (`String`, ex.: `"e2e4"`, `"e7e8q"`)
- `san` (`String`, ex.: `"e4"`, `"e8=Q+"`, `"O-O"`)
- `fromSquare` (`String`, `"a1".."h8"`)
- `toSquare` (`String`, `"a1".."h8"`)
- `promotionPiece` (`PromotionPiece`, nullable: `QUEEN` | `ROOK` | `BISHOP` | `KNIGHT`)
- `fenAfter` (`String`)
- `isCheck` (`boolean`)
- `playedAt` (`Instant`)

---

### 1.6. `GameOutcome` & `TerminationReason`
- `result`: `WHITE_WIN` (`1-0`) | `BLACK_WIN` (`0-1`) | `DRAW` (`1/2-1/2`)
- `terminationReason`:
  - `CHECKMATE`
  - `STALEMATE`
  - `INSUFFICIENT_MATERIAL`
  - `THREEFOLD_REPETITION`
  - `FIFTY_MOVE_RULE`
  - `MUTUAL_AGREEMENT` (Proposta de empate aceita)
  - `RESIGNATION` (Abandono voluntário)
  - `DISCONNECT_TIMEOUT` (Abandonada por desconexão — lado desconectado perde; se indeterminado, registra vencedor como o jogador conectado remanescente)
- `winnerColor` (`PieceColor`, nullable se `DRAW`)

---

### 1.7. `StoredMatch`
Projeção persistida localmente em cada computador quando `moves.size() >= 1`.
- `matchId` (`UUID`, `PRIMARY KEY` idempotente)
- `matchName` (`String`)
- `localPlayerColor` (`PieceColor` — identifica qual cor o usuário desta instalação jogou)
- `whitePlayerName` (`String`)
- `blackPlayerName` (`String`)
- `result` (`GameResult`: `1-0`, `0-1`, `1/2-1/2`)
- `terminationReason` (`TerminationReason`)
- `initialFen` (`String`)
- `pgnText` (`String` — notação PGN completa com tags `[Event]`, `[Site]`, `[Date]`, `[White]`, `[Black]`, `[Result]`, `[Termination]`)
- `moveCount` (`int` — total de meio-lances)
- `startedAt` (`Instant`)
- `endedAt` (`Instant`)
- `moves` (`List<MoveRecord>`)

---

## 2. Esquema Relacional SQLite (`V1__init.sql`)

```sql
CREATE TABLE IF NOT EXISTS schema_migrations (
    version INTEGER PRIMARY KEY,
    applied_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS player_profile (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    player_id TEXT NOT NULL,
    display_name TEXT NOT NULL,
    theme_mode TEXT NOT NULL DEFAULT 'DARK',
    show_coordinates INTEGER NOT NULL DEFAULT 1,
    preferred_interface TEXT,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS matches (
    match_id TEXT PRIMARY KEY,
    match_name TEXT NOT NULL,
    local_player_color TEXT NOT NULL,
    white_player_name TEXT NOT NULL,
    black_player_name TEXT NOT NULL,
    result TEXT NOT NULL,
    termination_reason TEXT NOT NULL,
    initial_fen TEXT NOT NULL,
    pgn_text TEXT NOT NULL,
    move_count INTEGER NOT NULL,
    started_at TEXT NOT NULL,
    ended_at TEXT NOT NULL,
    saved_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_matches_ended_at ON matches(ended_at DESC);
CREATE INDEX IF NOT EXISTS idx_matches_players ON matches(white_player_name, black_player_name);

CREATE TABLE IF NOT EXISTS match_moves (
    match_id TEXT NOT NULL,
    ply_index INTEGER NOT NULL,
    uci TEXT NOT NULL,
    san TEXT NOT NULL,
    from_square TEXT NOT NULL,
    to_square TEXT NOT NULL,
    promotion_piece TEXT,
    fen_after TEXT NOT NULL,
    is_check INTEGER NOT NULL DEFAULT 0,
    played_at TEXT NOT NULL,
    PRIMARY KEY (match_id, ply_index),
    FOREIGN KEY (match_id) REFERENCES matches(match_id) ON DELETE CASCADE
);
```

### Regras de Idempotência e Integridade
1. **Inserção Idempotente**: `INSERT OR IGNORE INTO matches (...) VALUES (...)` usando `match_id` como chave primária, seguido de `INSERT OR IGNORE INTO match_moves (...)` dentro da mesma transação SQLite. Se `matches` já possuir `match_id`, a transação faz *no-op* seguro.
2. **Filtro de Partidas Vazias**: A camada `Application` verifica `moves.size() >= 1` antes de invocar `MatchRepository.saveIdempotent(...)`. Partidas desconectadas ou fechadas com `0` lances não são gravadas.
3. **Extensibilidade Fase 2–4**: Colunas de relógio (`time_control_type`, `initial_seconds`, `increment_seconds`) e estatísticas serão adicionadas em futuras migrações (`V2__...sql`) sem quebrar dados da Fase 1.
