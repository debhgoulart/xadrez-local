# Contract: Protocolo de Rede TCP/UDP (v2 — Suporte a Relógio Sincronizado)

**Feature**: `002-chess-clocks` | **Protocol Version**: `2`

---

## 1. Versionamento e Compatibilidade

- `MessageEnvelope.CURRENT_PROTOCOL_VERSION` passa de `1` para **`2`**.
- Caso um cliente v1 tente conectar em um host v2 (ou vice-versa), `ProtocolValidator` rejeita com `PROTOCOL_MISMATCH` e mensagem legível informando necessidade de atualizar o aplicativo (`JOIN_REJECTED`).
- Limite máximo de frame (`65_536` bytes), framing de 4 bytes big-endian + UTF-8 JSON e proibição de serialização nativa Java permanecem inalterados.

---

## 2. Alterações nas Mensagens Existentes e Nova Mensagem `CLOCK_SYNC`

### 2.1. `WireTimeControl` (Objeto embutido)
```json
{
  "category": "BLITZ",
  "initialTimeSeconds": 180,
  "incrementSeconds": 2,
  "label": "Blitz 3+2"
}
```

### 2.2. `LOBBY_BEACON` (UDP porta `44556`)
- `protocolVersion: 2`
- Campo `timeControl`: passa a usar objeto `WireTimeControl` (ou campos estruturados) permitindo exibir `"Blitz 3+2"` diretamente na lista "Encontrar Partida".

### 2.3. `WELCOME` (Host → Cliente)
- Inclui `timeControl`: `WireTimeControl`.

### 2.4. `MOVE_ACCEPTED` (Host → Cliente)
Adiciona estado autoritativo do relógio após o lance:
```json
{
  "matchId": "uuid",
  "plyIndex": 2,
  "from": "e7",
  "to": "e5",
  "uci": "e7e5",
  "san": "e5",
  "promotion": null,
  "fenAfter": "...",
  "sideToMove": "WHITE",
  "isCheck": false,
  "whiteRemainingMs": 180000,
  "blackRemainingMs": 180450,
  "whiteClockStarted": true,
  "blackClockStarted": true
}
```

### 2.5. `CLOCK_SYNC` (Host → Cliente — Novo tipo em `MessageType`)
Enviado periodicamente (~`1_000 ms`) enquanto houver relógio ativo correndo em turnos longos:
```json
{
  "matchId": "uuid",
  "whiteRemainingMs": 174200,
  "blackRemainingMs": 180450,
  "runningColor": "WHITE",
  "whiteClockStarted": true,
  "blackClockStarted": true,
  "seq": 14
}
```
- `ProtocolValidator` permite `CLOCK_SYNC` **somente** para `SenderRole.HOST` (`CLIENT` nunca pode enviar `CLOCK_SYNC`).
- Validação de payload: `matchId != null`, `whiteRemainingMs >= 0`, `blackRemainingMs >= 0`.

### 2.6. `GAME_ENDED` (Host → Cliente)
Inclui saldos finais opcionais e novos motivos de término `TIME_OUT` / `TIME_OUT_INSUFFICIENT_MATERIAL`.
```json
{
  "matchId": "uuid",
  "result": "BLACK_WIN",
  "terminationReason": "TIME_OUT",
  "winnerColor": "BLACK",
  "pgnText": "...",
  "moveCount": 27,
  "endedAt": "...",
  "whiteRemainingMs": 0,
  "blackRemainingMs": 42150
}
```
