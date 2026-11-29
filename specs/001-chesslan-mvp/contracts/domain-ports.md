# Contract: Portas de Domínio e Aplicação (Clean Architecture)

**Feature**: `001-chesslan-mvp` | **Date**: 2026-11-29

Este contrato estabelece as fronteiras entre `domain`, `application`, `infrastructure` e `presentation`.

---

## 1. Portas de Domínio / Aplicação (`application.port`)

### 1.1. `ChessEnginePort`
Abstrai a biblioteca de xadrez (`chesslib`) garantindo zero acoplamento do domínio a APIs externas.
- `ChessPositionState createInitialState()`
- `ChessPositionState loadFromFen(String fen)`
- `List<LegalMoveOption> legalMovesFrom(String fen, String fromSquare)`
- `MoveValidationResult applyMove(String fen, String fromSquare, String toSquare, PromotionPiece promotion, List<String> uciHistory)`
  - Retorna: novo `fen`, `san`, `uci`, `isCheck`, `isCheckmate`, `isStalemate`, `isInsufficientMaterial`, `isThreefoldRepetition`, `isFiftyMoveRule`.
- `String buildPgn(PgnMetadata metadata, List<MoveRecord> moves)`

### 1.2. `MatchRepository`
Persistência local offline em SQLite com garantia idempotente.
- `void saveIdempotent(StoredMatch match)` — insere `StoredMatch` e `MoveRecord`s apenas se `match.matchId` ainda não existir.
- `List<MatchSummary> findAllOrderedByDateDesc()`
- `Optional<StoredMatch> findById(UUID matchId)`

### 1.3. `ProfileRepository`
- `PlayerProfile loadOrCreateDefault()`
- `void save(PlayerProfile profile)`

### 1.4. `MatchHostTransportPort` & `MatchClientTransportPort`
Desacoplam os casos de uso de partida dos sockets TCP.
- **Host**: `int startServer(int preferredPort, HostEventListener listener)`, `void sendToClient(ProtocolMessage msg)`, `void stop()`
- **Client**: `void connect(String hostIp, int port, HelloPayload hello, ClientEventListener listener)`, `void sendToHost(ProtocolMessage msg)`, `void disconnect()`

### 1.5. `DiscoveryPort` & `NetworkInterfacePort`
- `List<NetworkAdapterInfo> listActiveIpv4Adapters()`
- `void startAdvertising(LobbyBeacon beacon)` / `void stopAdvertising()`
- `void startListening(Consumer<List<DiscoveredLobby>> onLobbyListUpdated)` / `void stopListening()`

### 1.6. `AppPathsPort`
- `Path dataDirectory()` (SQLite)
- `Path configDirectory()`
- `Path logsDirectory()`

---

## 2. Regras de Dependência (Arch Gate)

1. `com.chesslan.domain.*` → **Proibido importar** `javafx.*`, `java.sql.*`, `java.net.*`, `com.github.bhlangonijr.*`, `com.fasterxml.jackson.*`.
2. `com.chesslan.application.*` → **Permitido importar** apenas `domain.*` e JDK padrão (`java.util`, `java.time`, `java.nio.file`, `org.slf4j`).
3. `com.chesslan.presentation.*` → **Proibido importar** `java.sql.*`, `java.net.*`, `com.chesslan.infrastructure.*`. Comunica-se apenas com `application.usecase.*` e `domain.model.*`.
4. `com.chesslan.app.*` → Único ponto de composição (wiring) conectando implementações de `infrastructure` aos casos de uso de `application` e injetando nos `ViewModel`s de `presentation`.
