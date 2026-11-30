# Research & Technical Decisions: ChessLAN — Fase 2.1 (Relógio Configurável Sincronizado)

**Feature**: `002-chess-clocks` | **Date**: 2026-11-29

---

## 1. Fonte de Tempo Monotônica e Controle Autoritativo no Host

- **Decision**: Utilizar relógio monotônico via `LongSupplier` injetável (padrão `System::nanoTime` em produção) dentro de um objeto de domínio `ChessClock` gerenciado exclusivamente no `hostSerialExecutor` de `ActiveMatchUseCase`.
- **Rationale**:
  - `System.nanoTime()` é imune a saltos de horário do sistema operacional (NTP, horário de verão, ajuste manual), evitando descontos ou ganhos artificiais de tempo durante uma partida.
  - Injetar um `LongSupplier` (ou `NanoClock`) permite que testes unitários e de integração avancem o relógio deterministicamente em milissegundos sem `Thread.sleep()` lento ou instável.
  - Serializar as verificações periódicas do ticker (`ScheduledExecutorService` a cada `100 ms`) submetendo `tickClock()` no mesmo `hostSerialExecutor` que processa `MOVE_REQUEST`, `RESIGN` e `DRAW_RESPONSE` elimina condições de corrida entre um lance em trânsito e o zeramento do relógio.
- **Alternatives Considered**:
  - *`System.currentTimeMillis()` / `Instant.now()`*: Rejeitado por sofrer com ajustes de relógio do SO.
  - *Timers separados por turno no JavaFX `Timeline`*: Rejeitado porque a autoridade do tempo não pode residir na thread de UI nem no cliente (Constitution Princípio II).

---

## 2. Sincronização de Tempo Cliente–Host (`MOVE_ACCEPTED` + `CLOCK_SYNC`)

- **Decision**:
  - Elevar `CURRENT_PROTOCOL_VERSION` para **`2`** (`HELLO`/`WELCOME`, `LOBBY_BEACON`, `MOVE_ACCEPTED` e novo `CLOCK_SYNC`).
  - `WELCOME` transporta `TimeControl` completo (`category`, `initialSeconds`, `incrementSeconds`, `label`).
  - `MOVE_ACCEPTED` passa a incluir `whiteRemainingMs`, `blackRemainingMs`, `whiteClockStarted` e `blackClockStarted` calculados imediatamente após descontar o tempo do turno e somar o incremento.
  - Durante turnos ativos, o host envia `CLOCK_SYNC` a cada `1_000 ms` com os saldos oficiais em milissegundos.
  - O cliente (e a UI do host) usa um `Timeline` JavaFX (`100 ms`) para interpolar visualmente o relógio ativo localmente entre pacotes e **realinha imediatamente** ao receber `MOVE_ACCEPTED` ou `CLOCK_SYNC`. O cliente nunca declara `TIME_OUT`.
- **Rationale**: Mantém contagem fluida a 10 Hz (décimos de segundo `< 20s` suaves) sem sobrecarregar a rede, mantendo erro visual típico `< 100 ms` (bem abaixo do limite de `500 ms` de `SC-002`) e preservando rejeição clara `PROTOCOL_MISMATCH` se uma versão antiga da Fase 1 tentar conectar.
- **Alternatives Considered**:
  - *Enviar pacote UDP/TCP a cada 100 ms*: Rejeitado por gerar tráfego de rede desnecessário.

---

## 3. Regra Oficial FIDE para Tempo Esgotado vs. Material Insuficiente

- **Decision**: Adicionar `boolean hasSufficientMatingMaterial(String fen, PieceColor side)` em `ChessEnginePort` / `ChessLibEngineAdapter`. Quando o relógio oficial de `flaggedSide` zerar, o host verifica `hasSufficientMatingMaterial(currentFen, flaggedSide.opposite())`:
  - Se `true` → `GameResult` favorece `flaggedSide.opposite()` com `TerminationReason.TIME_OUT`.
  - Se `false` (oponente possui apenas Rei, Rei+Bispo ou Rei+Cavalo sem outros peões/peças suficientes) → `GameResult.DRAW` com `TerminationReason.TIME_OUT_INSUFFICIENT_MATERIAL`.
- **Rationale**: `chesslib`'s `board.isInsufficientMaterial()` só retorna `true` quando *ambos* os lados não têm material de mate (`K vs K`, `K+B vs K`, etc.). No esgotamento de tempo, basta o vencedor potencial não ter material para dar mate (`K+Q vs K` quando o lado com a Dama perde no tempo resulta em empate oficial FIDE).

---

## 4. Evolução do Banco SQLite (`V2__time_control.sql`)

- **Decision**: Atualizar `SqliteSchemaMigrator` para aplicar migrações incrementais ordenadas (`V1` → `V2`) e adicionar `V2__time_control.sql` com `ALTER TABLE matches ADD COLUMN ... DEFAULT ...` (`time_control_category`, `initial_time_seconds`, `increment_seconds`, `time_control_label`).
- **Rationale**: Garante zero perda de dados em instalações existentes da Fase 1 (`SC-004`), mantendo partidas antigas automaticamente como `NO_CLOCK` / `"Sem relógio"`.
- **Alternatives Considered**:
  - *Recriar tabela `matches`*: Rejeitado por risco desnecessário em dados existentes; SQLite suporta `ALTER TABLE ... ADD COLUMN` com `NOT NULL DEFAULT` nativamente.

---

## 5. Formato PGN Padrão (`[TimeControl]` e `[Termination]`)

- **Decision**: Estender `PgnMetadata` com `TimeControl` para emitir:
  - `[TimeControl "-"]` quando `NO_CLOCK` (Sem relógio).
  - `[TimeControl "<initialSeconds>+<incrementSeconds>"]` quando cronometrado (ex.: `"180+2"` para Blitz 3+2, `"600+0"` para Rapid 10+0).
  - `[Termination "time forfeit"]` para `TIME_OUT` (ou `"insufficient material"` / nome da terminação conforme PGN padrão).
- **Rationale**: Segue a especificação PGN padrão usada por Chess.com, Lichess e ferramentas desktop de xadrez, preparando o terreno para importação/exportação PGN na Fase 2.5.
