# Contract: Protocolo de Rede TCP e Descoberta UDP (v1)

**Feature**: `001-chesslan-mvp` | **Protocol Version**: `1`

Este contrato define todas as mensagens trocadas entre Host e Cliente sobre TCP e os beacons de descoberta na LAN sobre UDP. Nenhuma serialização nativa Java é permitida.

---

## 1. Transporte e Enquadramento TCP (Framing)

- **Porta TCP padrão**: `44555` (configurável pelo host; fallback se ocupada).
- **Encoding**: UTF-8 JSON.
- **Framing binário**:
  - `4 bytes` big-endian (`int` sem sinal efetivo) indicando `payloadLength` em bytes.
  - `payloadLength` bytes contendo o JSON UTF-8.
- **Limites de segurança**:
  - `MAX_FRAME_BYTES = 65_536` (64 KiB). Qualquer frame com `payloadLength <= 0` ou `> 65_536` encerra imediatamente a conexão com erro de protocolo.
  - `CONNECT_TIMEOUT_MS = 5_000`
  - `HANDSHAKE_TIMEOUT_MS = 5_000`
  - `HEARTBEAT_INTERVAL_MS = 5_000`
  - `INACTIVITY_TIMEOUT_MS = 15_000`

### Envelope Comum (`MessageEnvelope`)

```json
{
  "protocolVersion": 1,
  "type": "MOVE_REQUEST",
  "messageId": "uuid-v4",
  "timestamp": "2026-11-29T23:30:00Z",
  "payload": { }
}
```

### Validação Obrigatória na Recepção
1. Tamanho do frame dentro de `1..65_536` bytes.
2. JSON bem-formado correspondente ao `type` esperado.
3. `protocolVersion == 1` (se incompatível, responder `ERROR` / `JOIN_REJECTED` e fechar).
4. `type` válido e permitido para o remetente atual (`HOST` vs `CLIENT`) e para o estado atual (`HANDSHAKE`, `IN_PROGRESS`, `FINISHED`).

---

## 2. Catálogo de Mensagens TCP

### 2.1. Handshake & Pareamento

| `type` | Direção | Payload & Regras |
|---|---|---|
| `HELLO` | Cliente → Host | `{ "playerId": "uuid", "displayName": "Ana", "clientAppVersion": "1.0.0" }` |
| `WELCOME` | Host → Cliente | `{ "matchId": "uuid", "matchName": "Sala 1", "hostPlayerId": "uuid", "hostDisplayName": "Carlos", "whitePlayer": {...}, "blackPlayer": {...}, "initialFen": "...", "timeControl": "UNLIMITED" }` |
| `JOIN_REJECTED` | Host → Cliente | `{ "code": "ROOM_FULL" \| "PROTOCOL_MISMATCH" \| "INVALID_HELLO", "reason": "..." }` (enviada caso terceiro jogador tente conectar ou protocolo seja incompatível; fecha conexão logo após). |

### 2.2. Jogabilidade & Sincronização

| `type` | Direção | Payload & Regras |
|---|---|---|
| `MOVE_REQUEST` | Cliente → Host | `{ "matchId": "uuid", "expectedPly": 4, "from": "e2", "to": "e4", "promotion": null \| "QUEEN" \| "ROOK" \| "BISHOP" \| "KNIGHT" }` — Host valida se é o turno do cliente, se `expectedPly == currentMoves.size()`, e se o lance é legal via `ChessEnginePort`. |
| `MOVE_ACCEPTED` | Host → Cliente | `{ "matchId": "uuid", "plyIndex": 5, "from": "e2", "to": "e4", "uci": "e2e4", "san": "e4", "promotion": null, "fenAfter": "...", "sideToMove": "BLACK", "isCheck": false }` — Enviada somente após o host atualizar o estado oficial. |
| `MOVE_REJECTED` | Host → Cliente | `{ "matchId": "uuid", "reasonCode": "NOT_YOUR_TURN" \| "ILLEGAL_MOVE" \| "STALE_PLY" \| "GAME_FINISHED", "message": "..." }` |

### 2.3. Empate Mútuo, Abandono e Encerramento

| `type` | Direção | Payload & Regras |
|---|---|---|
| `DRAW_OFFER` | Ambos ↔ Ambos | `{ "matchId": "uuid", "offeredByColor": "WHITE" \| "BLACK", "atPly": 12 }` — Se originada no cliente, o host valida que não há proposta pendente nem cooldown ativo no mesmo `ply`, registra `pendingDrawOfferBy` e encaminha ao jogador local do host (e vice-versa quando originada no host). |
| `DRAW_RESPONSE` | Ambos ↔ Ambos | `{ "matchId": "uuid", "accepted": true \| false, "respondingColor": "BLACK" }` — Host valida que existe proposta pendente direcionada ao remetente. Se `accepted == true`, host emite `GAME_ENDED` (`DRAW`, `MUTUAL_AGREEMENT`). Se `false`, limpa pendência, registra cooldown neste `ply` e notifica o proponente. |
| `RESIGN` | Cliente → Host | `{ "matchId": "uuid", "resigningColor": "BLACK" }` — Host valida e emite `GAME_ENDED` (`WHITE_WIN`, `RESIGNATION`). *(Quando o próprio host abandona, emite `GAME_ENDED` diretamente).* |
| `GAME_ENDED` | Host → Cliente | `{ "matchId": "uuid", "result": "WHITE_WIN" \| "BLACK_WIN" \| "DRAW", "terminationReason": "CHECKMATE" \| "STALEMATE" \| "INSUFFICIENT_MATERIAL" \| "THREEFOLD_REPETITION" \| "FIFTY_MOVE_RULE" \| "MUTUAL_AGREEMENT" \| "RESIGNATION" \| "DISCONNECT_TIMEOUT", "winnerColor": "WHITE" \| "BLACK" \| null, "pgnText": "...", "moveCount": 24, "endedAt": "..." }` |

### 2.4. Heartbeat & Erro

| `type` | Direção | Payload & Regras |
|---|---|---|
| `PING` | Ambos | `{ "seq": 42 }` |
| `PONG` | Ambos | `{ "seq": 42 }` |
| `ERROR` | Host → Cliente | `{ "code": "INVALID_FORMAT" \| "PAYLOAD_TOO_LARGE" \| "UNAUTHORIZED", "message": "..." }` |

---

## 3. Descoberta Automática na LAN (UDP)

- **Porta UDP**: `44556`
- **Frequência de anúncio (Host)**: a cada `2_000 ms` enquanto `LobbyStatus == WAITING_FOR_PLAYER` e `discoverableOnLan == true`. Para imediatamente ao entrar em `IN_PROGRESS` ou `CLOSED`.
- **Expiração na lista do Cliente**: salas sem beacon por `> 6_000 ms` são removidas automaticamente da lista "Encontrar Partida".
- **Alvos de envio**: broadcast da sub-rede da interface selecionada (`InterfaceAddress.getBroadcast()`) + todas as sub-redes IPv4 ativas elegíveis quando em modo `AUTO`, com fallback explícito para conexão manual `IP:Porta` (Radmin VPN / ZeroTier / Hamachi / Tailscale).

### Payload JSON do Beacon UDP (`MAX 1024 bytes`)

```json
{
  "protocolVersion": 1,
  "type": "LOBBY_BEACON",
  "lobbyId": "uuid",
  "matchName": "Amistoso LAN",
  "hostName": "Carlos",
  "hostColorPreference": "RANDOM",
  "timeControl": "UNLIMITED",
  "advertisedIp": "26.142.10.5",
  "tcpPort": 44555
}
```
