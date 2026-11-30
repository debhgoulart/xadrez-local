# Data Model: ChessLAN — Fase 2.1 (Relógio Configurável Sincronizado)

**Feature**: `002-chess-clocks` | **Date**: 2026-11-29

---

## 1. Novas Entidades e Enums de Domínio (`domain.model`)

### 1.1. `TimeControlCategory` (em `DomainEnums`)
- `NO_CLOCK` ("Sem relógio")
- `BULLET` ("Bullet")
- `BLITZ` ("Blitz")
- `RAPID` ("Rapid")
- `CLASSICAL` ("Clássico")
- `CUSTOM` ("Personalizado")

### 1.2. `TerminationReason` (extensão em `DomainEnums`)
Adicionar aos valores existentes da Fase 1:
- `TIME_OUT` ("Tempo esgotado")
- `TIME_OUT_INSUFFICIENT_MATERIAL` ("Empate — Tempo esgotado vs. material insuficiente")

### 1.3. `TimeControl` (Value Object imutável)
- `category` (`TimeControlCategory`, obrigatório)
- `initialTimeSeconds` (`int`, `0` se `NO_CLOCK`; `60..10800` quando cronometrado, i.e., `1` a `180` minutos)
- `incrementSeconds` (`int`, `0` se `NO_CLOCK`; `0..60` quando cronometrado)
- `label` (`String`, ex.: `"Sem relógio"`, `"Bullet 1+0"`, `"Blitz 3+2"`, `"Rapid 10+5"`, `"Clássico 30+20"`, `"Personalizado 7+5"`)

**Validações**:
- Para `NO_CLOCK`: `initialTimeSeconds == 0` e `incrementSeconds == 0`.
- Para categorias cronometradas: `initialTimeSeconds` entre `60` (`1 min`) e `10800` (`180 min`), e `incrementSeconds` entre `0` e `60`.
- `isTimed()`: retorna `category != TimeControlCategory.NO_CLOCK`.
- `toPgnTagValue()`: retorna `"-"` se `!isTimed()`, senão `initialTimeSeconds + "+" + incrementSeconds`.
- Presets de fábrica em `TimeControl.presets()`:
  - `NO_CLOCK`: `"Sem relógio"` (`0+0`)
  - `BULLET`: `1+0`, `1+1`, `2+1`
  - `BLITZ`: `3+0`, `3+2`, `5+0`, `5+3`
  - `RAPID`: `10+0`, `10+5`, `15+10`
  - `CLASSICAL`: `30+0`, `30+20`, `60+30`

---

### 1.4. `ChessClock` / `ClockState` (Estado vivo do relógio em `GameSession`)
- `timeControl` (`TimeControl`)
- `whiteRemainingMs` (`long`, >= `0`)
- `blackRemainingMs` (`long`, >= `0`)
- `whiteClockStarted` (`boolean` — torna-se `true` quando as Pretas fazem seu 1º lance ou, caso queira-se iniciar após 1.e4 das Pretas, veja regra abaixo!)
  - *Regra exata de `FR-006`*:
    - Início da partida (0 lances): ambos os relógios parados (`whiteClockStarted = false`, `blackClockStarted = false`, `activeClock = null`).
    - Após 1º lance das Brancas (`ply == 1`): relógio das Pretas inicia (`blackClockStarted = true`, `activeClock = BLACK`). Brancas ainda não tinham relógio ativo, logo não recebem incremento no 1º lance (ou recebem apenas a partir de quando seu relógio já esteve ativo, conforme `FR-006`).
    - Após 1º lance das Pretas (`ply == 2`): relógio das Pretas desconta tempo decorrido + soma incremento (`blackClockStarted` já era `true`), e relógio das Brancas inicia (`whiteClockStarted = true`, `activeClock = WHITE`).
    - A partir de `ply >= 3`: sempre desconta tempo do lado que moveu, aplica incremento (`incrementSeconds * 1000L`) e ativa o turno do oponente.
- `lastUpdatedNanos` (`long`, referência monotônica do último marco no host)
- `runningColor` (`PieceColor`, nullable — `null` enquanto `NO_CLOCK`, partida encerrada ou antes do 1º lance das Brancas)

**Snapshot imutável (`ClockSnapshot`)**:
- `timed` (`boolean`)
- `whiteRemainingMs` (`long`)
- `blackRemainingMs` (`long`)
- `runningColor` (`PieceColor`, nullable)
- `whiteClockStarted` (`boolean`)
- `blackClockStarted` (`boolean`)

---

## 2. Extensões nas Entidades Existentes

- **`MatchConfig`**: substitui `String timeControlLabel` por `TimeControl timeControl` (mantendo getter/compatibilidade de rótulo).
- **`MatchLobby`** & **`DiscoveredLobby`**: substituem `String timeControlLabel` por `TimeControl timeControl`.
- **`PairedMatchContext`**: adiciona `TimeControl timeControl`.
- **`GameSession`**:
  - Mantém `ChessClock` internamente (com `LongSupplier nanoTimeSource`).
  - `tryPlayMove(...)` atualiza o relógio antes de aplicar o lance; se `consumeElapsedAndCheckTimeout()` detectar `remainingMs == 0`, retorna rejeição/encerramento por tempo esgotado (`TIME_OUT` ou `TIME_OUT_INSUFFICIENT_MATERIAL`) antes de aceitar o lance!
  - `checkTimeout()` permite ao ticker periódico do host concluir a partida exatamente quando o tempo zera.
- **`StoredMatch`** & **`MatchRepository.MatchSummary`**: incluem `TimeControl timeControl` (padrão `TimeControl.noClock()` para registros migrados da Fase 1).

---

## 3. Migração SQLite (`V2__time_control.sql`)

```sql
ALTER TABLE matches ADD COLUMN time_control_category TEXT NOT NULL DEFAULT 'NO_CLOCK';
ALTER TABLE matches ADD COLUMN initial_time_seconds INTEGER NOT NULL DEFAULT 0;
ALTER TABLE matches ADD COLUMN increment_seconds INTEGER NOT NULL DEFAULT 0;
ALTER TABLE matches ADD COLUMN time_control_label TEXT NOT NULL DEFAULT 'Sem relógio';
```
