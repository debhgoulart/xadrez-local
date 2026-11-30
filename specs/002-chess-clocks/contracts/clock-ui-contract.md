# Contract: UI & Design System JavaFX — Relógio Configurável (Fase 2.1)

**Feature**: `002-chess-clocks` | **Date**: 2026-11-29

---

## 1. Tela `CreateMatchView` (Configuração do Tempo)

- Substitui o badge fixo `"Sem relógio"` por um seletor claro de **Modalidade de Tempo**:
  - Categorias (botões segmentados ou `ComboBox`): `Sem relógio`, `Bullet`, `Blitz`, `Rapid`, `Clássico`, `Personalizado`.
  - Presets rápidos exibidos para a categoria ativa:
    - `Bullet`: `1+0`, `1+1`, `2+1`
    - `Blitz`: `3+0`, `3+2`, `5+0`, `5+3`
    - `Rapid`: `10+0`, `10+5`, `15+10`
    - `Clássico`: `30+0`, `30+20`, `60+30`
  - Quando `Personalizado` selecionado: dois campos numéricos validados (`Minutos iniciais: 1..180` e `Incremento (seg): 0..60`) + preview em tempo real do rótulo resultante (`Personalizado X+Y`).
- Na tela de espera da sala (`waitingCard`), exibe o badge da modalidade escolhida (`"Blitz 3+2"`).

---

## 2. Tela `FindMatchView` (Lista de Salas)

- Cada item na `ListView` de partidas descobertas exibe o rótulo de tempo (`"Partida do Carlos • Anfitrião: Carlos • Blitz 3+2 • Você joga de Pretas • 192.168.1.20:44555"`).

---

## 3. Tela `GameView` & Componente `PlayerBar` / `ChessClockView`

- Cada `PlayerBar` (Oponente no topo e Jogador Local embaixo) incorpora um **display de relógio** alinhado à direita com fonte monospace (`JetBrains Mono` / `Consolas` / `Noto Sans Mono`, `18px` bold):
  - **Partida Sem Relógio (`!timed`)**: display oculto (`visible = false`, `managed = false`); barra superior mantém badge discreto `"Sem relógio"`.
  - **Partida Cronometrada (`timed`)**:
    - Barra superior exibe o badge com a modalidade (ex.: `"Blitz 3+2"`).
    - Relógio **ativo (em contagem)**: estilo destacado (`-cl-clock-active` — fundo elevado com borda `-cl-accent-primary`).
    - Relógio **inativo (aguardando)**: estilo neutro/suave (`-cl-clock-idle`).
    - Relógio em **tempo crítico (`< 20_000 ms`)**: formatação `MM:SS.d` (ex.: `0:19.4`) e estilo de alerta (`-cl-clock-low` usando token `-cl-danger`).
    - Relógio `>= 60 min` (`>= 3_600_000 ms`): formatação `H:MM:SS` (ex.: `1:00:00`).
    - Relógio `>= 20s` e `< 60 min`: formatação `MM:SS` (ex.: `03:02`).

### Tokens CSS Adicionados (`tokens-dark.css` & `tokens-light.css`)
- `-cl-clock-idle-bg`, `-cl-clock-active-bg`, `-cl-clock-active-border`, `-cl-clock-low-bg`, `-cl-clock-low-text`.

---

## 4. Tela `HistoryReplayView`

- Lista de partidas exibe o rótulo do controle de tempo (`ex.: Blitz 3+2` ou `Sem relógio`).
- Cabeçalho de detalhes exibe o controle de tempo junto ao resultado e motivo (incluindo `"Tempo esgotado"` e `"Empate — Tempo esgotado (material insuficiente)"`).
