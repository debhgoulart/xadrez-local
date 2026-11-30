# Quickstart & Validation Guide: ChessLAN — Fase 2.1 (Relógio Configurável)

**Feature**: `002-chess-clocks` | **Date**: 2026-11-29

---

## 1. Validação Automatizada (`mvn test`)

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk mvn test
```

Validações específicas da Fase 2.1:
- `TimeControlTest`: validação dos presets (`Bullet`, `Blitz`, `Rapid`, `Clássico`, `NO_CLOCK`) e limites `1..180` min / `0..60` s no modo `CUSTOM`.
- `ChessClockTest`: simulação determinística com `LongSupplier` falso — relógios parados antes de `1. e4`, início no 1º lance de cada lado, desconto de tempo, acréscimo de incremento, formatação `MM:SS` / `MM:SS.d` (`< 20s`) / `H:MM:SS` e detecção de timeout exato.
- `ChessLibEngineAdapterTest`: `hasSufficientMatingMaterial` (`K` vs `K+Q` retorna `false` para `K`; `K+R` retorna `true`) e tags PGN `[TimeControl "180+2"]` / `[TimeControl "-"]` / `[Termination "time forfeit"]`.
- `SqliteMatchRepositoryTest` & `SqliteSchemaMigratorTest`: migração de banco criado com `V1` para `V2` preservando registros antigos como `NO_CLOCK`, e persistência/leitura de novas partidas com `TimeControl` e `TIME_OUT`.
- `ProtocolCodecAndValidatorTest`: versão `2`, rejeição de `v1` (`PROTOCOL_MISMATCH`), `CLOCK_SYNC` permitido apenas para `HOST` e rejeitado para `CLIENT`.
- `TcpMatchSyncIntegrationTest`: partida cronometrada em loopback com incremento aplicado após cada lance, sincronização `CLOCK_SYNC`, derrota por tempo esgotado (`TIME_OUT`) e empate por tempo esgotado vs. material insuficiente (`TIME_OUT_INSUFFICIENT_MATERIAL`).

---

## 2. Validação Manual Local (Duas Instâncias)

```bash
# Terminal 1 (Host)
JAVA_TOOL_OPTIONS="-Dchesslan.data.dir=/tmp/chesslan-host" mvn javafx:run

# Terminal 2 (Cliente)
JAVA_TOOL_OPTIONS="-Dchesslan.data.dir=/tmp/chesslan-client" mvn javafx:run
```

1. **Criar sala com `Bullet 1+1` (ou `Personalizado 1+2`)**: confirmar exibição da modalidade na tela de espera e na lista de descoberta do Cliente.
2. **Contagem e incremento**: jogar `1. e4` (relógio das Pretas inicia); jogar `1... e5` (relógio das Pretas recebe `+1s` / `+2s` e o das Brancas inicia).
3. **Alerta `< 20s` e Tempo Esgotado**: aguardar um dos relógios cair abaixo de `20s` (décimos `0:19.x` e destaque vermelho) até zerar em `0:00.0`; confirmar encerramento imediato nos dois computadores com `"Tempo esgotado"` e bloqueio de novos lances.
4. **Histórico Offline**: abrir **Histórico de Partidas** em ambos os lados e conferir exibição do tempo (`Bullet 1+1`), motivo `Tempo esgotado` e tag `[TimeControl]` no PGN salvo.
