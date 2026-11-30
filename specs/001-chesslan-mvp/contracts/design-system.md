# Contract: Design System JavaFX — ChessLAN (Claro & Escuro)

**Feature**: `001-chesslan-mvp` | **Date**: 2026-11-29

Este documento define o Design System proprietário do ChessLAN para JavaFX (FXML + CSS), inspirado na clareza e legibilidade de aplicativos desktop modernos de xadrez, sem copiar identidades visuais de terceiros e sem dependência de frameworks web.

---

## 1. Tokens Visuais (Temas Escuro e Claro)

| Token CSS (JavaFX `-fx-*` / looked-up color) | Tema Escuro (`DARK` — padrão) | Tema Claro (`LIGHT`) | Uso |
|---|---|---|---|
| `-cl-bg-canvas` | `#16191D` | `#F4F5F7` | Fundo principal da janela |
| `-cl-bg-surface` | `#1F242B` | `#FFFFFF` | Cards, painéis laterais, lista de lances |
| `-cl-bg-elevated` | `#282F38` | `#E9EDF2` | Inputs, barras de status, botões secundários |
| `-cl-border-subtle` | `#323B46` | `#D5DCE4` | Divisores e bordas de cards |
| `-cl-text-primary` | `#F1F4F8` | `#1A2028` | Títulos, nomes de jogadores, lances |
| `-cl-text-secondary` | `#A4B0BE` | `#526071` | Labels auxiliares, metadados, IP/porta |
| `-cl-accent-primary` | `#2E9E6B` | `#1F8456` | CTA principal (Criar/Conectar/Confirmar) |
| `-cl-accent-primary-hover` | `#36B57B` | `#196D47` | Hover CTA principal |
| `-cl-danger` | `#D9534F` | `#C93B37` | Abandonar, erro de conexão, rejeição |
| `-cl-warning` | `#E09F3E` | `#C87D16` | Alerta de reconexão/timeout, proposta empate |
| `-cl-board-light` | `#E6DEC8` | `#EEE7D3` | Casas claras do tabuleiro |
| `-cl-board-dark` | `#5F7F63` | `#6D8C71` | Casas escuras do tabuleiro |
| `-cl-board-selected` | `rgba(246, 206, 70, 0.55)` | `rgba(246, 206, 70, 0.60)` | Destaque da casa selecionada |
| `-cl-board-last-move` | `rgba(170, 204, 68, 0.45)` | `rgba(170, 204, 68, 0.50)` | Origem e destino do último lance |
| `-cl-board-check` | `#E04747` (gradiente radial) | `#D93838` (gradiente radial) | Indicação do Rei em xeque |
| `-cl-board-legal-dot` | `rgba(20, 24, 28, 0.28)` | `rgba(20, 24, 28, 0.25)` | Marcador de casa vazia legal / anel captura |

---

## 2. Tipografia e Escala de Espaçamento

- **Fonte UI**: `"Segoe UI"`, `"Noto Sans"`, `"Liberation Sans"`, sans-serif (fallback nativo multiplataforma Windows/Linux).
- **Fonte Monospace (IP:Porta, notação SAN/PGN)**: `"JetBrains Mono"`, `"Consolas"`, `"Noto Sans Mono"`, monospace.
- **Escala tipográfica**:
  - `Display / Título Tela`: `24px` SemiBold
  - `Section Title`: `16px` SemiBold
  - `Body / Player Name`: `14px` Medium/Regular
  - `Caption / Coordenadas / Metadados`: `12px`
- **Escala de espaçamento**: múltiplos de `4px` (`8px`, `12px`, `16px`, `24px`, `32px`).
- **Raios de borda**: `8px` (botões/inputs), `12px` (cards e modais), `4px` (moldura interna do tabuleiro).

---

## 3. Catálogo de Telas do MVP (MVVM)

1. **`HomeView` / `HomeViewModel`**:
   - Cabeçalho com nome do jogador atual (edição rápida ou onboarding na primeira abertura) + badge do tema atual.
   - Menu central limpo com ações primárias: **Criar Partida**, **Encontrar Partida**, **Histórico de Partidas**, **Configurações**, **Sair**.
2. **`CreateMatchView` / `CreateMatchViewModel`**:
   - Formulário: Nome da partida, Nome do jogador, Seletor segmentado de Cor (Brancas / Aleatória / Pretas), Modalidade (`Sem relógio — MVP`), Switch "Anunciar na rede local", ComboBox de **Interface de Rede** (ex.: `Radmin VPN (26.x.x.x)`, `Wi-Fi (192.168.x.x)`), Porta TCP (`44555`).
   - Painel de espera ("Aguardando jogador") exibindo card copiável com IP selecionado + Porta + botão Cancelar Sala.
3. **`FindMatchView` / `FindMatchViewModel`**:
   - Coluna esquerda/superior: Lista em tempo real de partidas descobertas na LAN (atualizar / clique para entrar).
   - Coluna direita/inferior: Cartão **Conexão Direta (LAN / Radmin VPN / VPNs similares)** com campos `IP do Anfitrião` e `Porta` + botão Conectar.
4. **`GameView` / `GameViewModel`**:
   - Layout 2 colunas responsivas (mínimo janela `1024x680`, redimensionável):
     - **Esquerda/Centro (`~68%`)**: Barra superior do oponente (Nome, Cor, Status conexão), **Tabuleiro 8x8 quadrado centralizado** (orientação automática pela cor do jogador, coordenadas `a-h`/`1-8`, clique + arrastar/soltar, modal compacto de promoção), Barra inferior do jogador local (Nome, Cor, Indicador "Sua vez").
     - **Direita (`~32%`, min `300px`)**: Card de Status da Partida, Lista rolável de lances em 2 colunas (`1. e4 e5`), Banner interativo caso haja **Proposta de Empate** recebida (`Aceitar` / `Recusar`), Barra de ações (`Propor Empate`, `Abandonar`).
5. **`HistoryView` & `ReplayView` / `HistoryViewModel`**:
   - Lista de partidas salvas offline (data, adversário, cor jogada, resultado `1-0`/`0-1`/`1/2-1/2`, motivo).
   - Área de reprodução com tabuleiro somente leitura, lista de lances clicável e controles `|<<` (Início), `<` (Anterior), `>` (Próximo), `>>|` (Fim) + atalhos de teclado (setas `←` / `→`).
6. **`SettingsView` / `SettingsViewModel`**:
   - Nome do jogador, Alternância **Tema Claro / Tema Escuro** (aplicação imediata), Exibir coordenadas do tabuleiro (`Sim`/`Não`), Interface de rede preferida padrão.
