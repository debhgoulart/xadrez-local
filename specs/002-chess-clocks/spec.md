# Feature Specification: ChessLAN — Fase 2.1 (Relógio Configurável Sincronizado)

**Feature Branch**: `002-chess-clocks`

**Created**: 2026-11-29

**Status**: Draft

**Input**: Fase 2.1 — Relógio configurável sincronizado para o ChessLAN (Bullet, Blitz, Rapid, Clássico, tempo personalizado e incremento por lance), mantendo o anfitrião como autoridade oficial do tempo, com indicação de derrota por tempo esgotado e persistência nos metadados/PGN da partida.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Configurar Modalidade de Tempo ao Criar Partida (Priority: P1)

Ao criar uma partida, o anfitrião escolhe a modalidade de tempo desejada entre opções pré-definidas — **Sem relógio**, **Bullet**, **Blitz**, **Rapid** e **Clássico** — ou define um **Tempo personalizado** informando os minutos iniciais e o **incremento por lance** em segundos. A modalidade escolhida aparece no resumo da sala em espera e é exibida na lista de partidas descobertas para que o oponente saiba o ritmo antes de entrar.

**Why this priority**: Sem a configuração da modalidade de tempo na criação de sala e sua visibilidade para quem entra, o relógio sincronizado não pode ser selecionado nem acordado entre os jogadores.

**Independent Test**: Pode ser testado abrindo "Criar Partida", alternando entre presets (Bullet, Blitz, Rapid, Clássico, Sem relógio) e modo Personalizado (validando limites de minutos e incremento), abrindo a sala e confirmando a exibição da modalidade na tela de espera e na descoberta de partidas.

**Acceptance Scenarios**:

1. **Given** que o anfitrião está na tela de criação de partida, **When** seleciona uma modalidade (Bullet, Blitz, Rapid, Clássico, Sem relógio) ou escolhe um preset rápido (ex.: `3+2`, `10+0`), **Then** o sistema exibe claramente o tempo inicial e o incremento configurados antes de iniciar a sala.
2. **Given** que o anfitrião seleciona **Personalizado**, **When** informa tempo inicial válido (ex.: 1 a 180 minutos) e incremento por lance válido (ex.: 0 a 60 segundos), **Then** a sala é criada com essa configuração; valores inválidos (como tempo inicial igual ou menor que zero ou incremento negativo) são bloqueados com mensagem clara.
3. **Given** que a sala com relógio está aguardando jogador, **When** um oponente visualiza a sala descoberta ou entra na partida, **Then** ambos recebem e visualizam exatamente a mesma modalidade de tempo inicial configurada.

---

### User Story 2 - Exibição e Sincronização Autoritativa dos Relógios Durante a Partida (Priority: P1)

Durante uma partida com relógio ativo, ambos os computadores exibem dois relógios claros junto às barras dos jogadores (Brancas e Pretas), destacando visualmente o relógio em contagem ativa no turno atual. O anfitrião mantém a referência oficial do tempo: a cada lance válido executado, o anfitrião aplica o incremento por lance ao jogador que moveu, calcula os tempos oficiais restantes de ambos os lados e sincroniza esses valores para os dois tabuleiros. Em partidas configuradas como "Sem relógio", os relógios não são exibidos como contagem regressiva (mantendo a indicação discreta de partida livre).

**Why this priority**: É o núcleo funcional da Fase 2.1; garante que ambos os jogadores enxerguem tempos consistentes e que nenhum cliente possa adulterar ou estender artificialmente o próprio relógio.

**Independent Test**: Pode ser testado jogando uma partida sincronizada com incremento (ex.: `1+2` ou `3+2`), observando o destaque do relógio ativo, a contagem regressiva durante o turno, o acréscimo do incremento imediatamente após cada lance e o realinhamento dos relógios no cliente com o valor oficial enviado pelo anfitrião.

**Acceptance Scenarios**:

1. **Given** que a partida iniciou com relógio configurado (ex.: `5+3`), **When** o jogador das Brancas faz o primeiro lance e depois o das Pretas responde, **Then** a contagem ativa alterna entre os relógios conforme o turno e cada jogador recebe o incremento configurado ao concluir seu lance.
2. **Given** que o relógio de um jogador está ativo e abaixo de um limiar de tempo crítico (ex.: menos de 20 segundos), **When** o tempo continua correndo, **Then** a interface exibe precisão com décimos de segundo e destaque visual de alerta de pouco tempo.
3. **Given** que há pequena oscilação ou latência de rede entre anfitrião e cliente, **When** o anfitrião confirma um movimento ou envia atualização oficial de tempo, **Then** o relógio exibido no cliente é ajustado para refletir o saldo oficial autoritativo do anfitrião.

---

### User Story 3 - Encerramento por Tempo Esgotado (Time Out) (Priority: P1)

Quando o relógio oficial mantido pelo anfitrião atinge zero para o jogador cujo turno está ativo, o anfitrião encerra imediatamente a partida por **tempo esgotado**, declara a vitória do oponente (ou empate caso o oponente não possua material suficiente para dar xeque-mate segundo as regras oficiais) e notifica ambos os computadores com o resultado e o motivo claros. Nenhuma jogada enviada após o esgotamento do tempo é aceita.

**Why this priority**: Sem a detecção autoritativa de fim por tempo esgotado, o relógio seria meramente decorativo e não definiria o desfecho da partida.

**Independent Test**: Pode ser testado iniciando uma partida com tempo curto (ex.: 1 minuto ou sessão controlada em teste) e deixando o relógio oficial zerar tanto para o anfitrião quanto para o cliente, verificando encerramento imediato, bloqueio de lances posteriores e exibição do motivo "Tempo esgotado" nos dois lados.

**Acceptance Scenarios**:

1. **Given** que é a vez de um jogador e seu relógio oficial no anfitrião chega a `00:00`, **When** o oponente possui material suficiente para mate, **Then** o anfitrião encerra a partida imediatamente com vitória do oponente por **tempo esgotado** e transmite o resultado a ambos os computadores.
2. **Given** que o relógio oficial chega a `00:00`, **When** ocorre simultaneamente a chegada de um pedido de lance atrasado após o vencimento, **Then** o anfitrião rejeita o lance e mantém o encerramento oficial por tempo esgotado.
3. **Given** que o relógio de um jogador chega a `00:00`, **When** o oponente possui apenas material insuficiente para dar xeque-mate pelas regras oficiais, **Then** o resultado oficial registrado é empate por tempo esgotado com material insuficiente.

---

### User Story 4 - Persistência de Controle de Tempo nos Metadados, PGN e Histórico Offline (Priority: P2)

Ao finalizar uma partida com relógio (por xeque-mate, empate, abandono, desconexão ou tempo esgotado), os dois computadores gravam em seus históricos locais a modalidade de tempo, tempo inicial, incremento e o resultado/motivo correspondentes. A notação PGN salva inclui as tags padrão de controle de tempo e término, e a tela de Histórico e Replay exibe a modalidade de tempo de cada partida (mantendo total compatibilidade com partidas antigas salvas na Fase 1 sem relógio).

**Why this priority**: Preserva o contexto completo das partidas rápidas/clássicas no histórico offline e mantém o padrão PGN completo antes mesmo da importação/exportação em arquivo da Fase 2.5.

**Independent Test**: Pode ser testado finalizando uma partida com controle de tempo (inclusive uma encerrada por tempo esgotado), abrindo o Histórico offline nos dois computadores e verificando a exibição da modalidade (ex.: `Blitz 3+2`), do motivo `Tempo esgotado` e da presença da tag `[TimeControl "..."]` no PGN persistido, além de abrir normalmente partidas anteriores da Fase 1.

**Acceptance Scenarios**:

1. **Given** que uma partida `Blitz 3+2` foi concluída com ao menos 1 lance jogado, **When** o usuário consulta o Histórico de Partidas offline, **Then** visualiza o controle de tempo (`Blitz 3+2`) e o motivo real de encerramento (incluindo `Tempo esgotado` quando aplicável).
2. **Given** que o histórico local já contém partidas salvas na Fase 1 sem dados de relógio, **When** o aplicativo é atualizado e abre o Histórico offline, **Then** todas as partidas antigas permanecem acessíveis e exibem `"Sem relógio"` normalmente.

---

### Edge Cases

- **Partida encerrada por tempo com 0 lances jogados**: Como o relógio entra em contagem ativa após o primeiro lance de cada jogador (ou caso uma sala seja abandonada antes de haver lances), partidas com 0 lances não poluem o histórico local; se o tempo das Pretas expirar após `1. e4` (1 lance já jogado), a partida é salva normalmente no histórico.
- **Corrida entre último lance em trânsito e esgotamento do relógio**: O anfitrião serializa verificação de tempo e validação do lance recebido no mesmo ponto de decisão; o evento que ocorrer primeiro no relógio/estado oficial do anfitrião prevalece de forma única para ambos os jogadores.
- **Pausa / congelamento momentâneo de janela ou relógio no cliente**: O cliente faz contagem regressiva visual local apenas para fluidez da interface, mas nunca decide derrota por tempo nem aplica incremento por conta própria; qualquer divergência é corrigida pelo valor autoritativo vindo do anfitrião.
- **Atraso de rede (lag) em VPN virtual**: O tempo gasto em trânsito não é descontado retroativamente de forma inconsistente — a referência oficial permanece no relógio do anfitrião, acompanhada de sincronização periódica durante turnos longos para evitar deriva visual perceptível no cliente.
- **Migração de histórico da Fase 1**: Bancos locais existentes criados na Fase 1 devem ser atualizados automaticamente sem perda de perfis nem de partidas já salvas.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema MUST permitir configurar o controle de tempo na criação de partida com as categorias **Sem relógio**, **Bullet**, **Blitz**, **Rapid**, **Clássico** e **Personalizado**.
- **FR-002**: O sistema MUST oferecer presets rápidos por categoria (ex.: Bullet `1+0`, `1+1`, `2+1`; Blitz `3+0`, `3+2`, `5+0`, `5+3`; Rapid `10+0`, `10+5`, `15+10`; Clássico `30+0`, `30+20`, `60+30`) e permitir no modo **Personalizado** definir tempo inicial (em minutos, `1` a `180`) e incremento por lance (em segundos, `0` a `60`).
- **FR-003**: O sistema MUST validar os valores personalizados de tempo inicial e incremento antes de abrir a sala, impedindo configurações inválidas.
- **FR-004**: O sistema MUST incluir a descrição do controle de tempo configurado nos dados exibidos da sala criada, nos anúncios de descoberta na rede local e no handshake inicial entre anfitrião e cliente.
- **FR-005**: Durante partidas com relógio ativo, o sistema MUST exibir os dois relógios (Brancas e Pretas) posicionados junto às barras correspondentes dos jogadores, com destaque visual claro para o relógio atualmente em contagem.
- **FR-006**: Em partidas com relógio ativo, o sistema MUST iniciar a contagem regressiva ativa após o primeiro lance de cada jogador (após o 1º lance das Brancas passa a contar o das Pretas; após o 1º lance das Pretas passam a alternar continuamente), aplicando o incremento configurado ao jogador imediatamente após cada lance oficial confirmado (a partir do momento em que seu relógio já estiver ativo).
- **FR-007**: O anfitrião MUST atuar como autoridade única e oficial do tempo restante de ambos os jogadores; clientes MUST NOT alterar seus saldos de tempo por conta própria nem declarar fim de partida por tempo.
- **FR-008**: O anfitrião MUST enviar os saldos oficiais de tempo de Brancas e Pretas a cada movimento aceito e também em sincronizações periódicas durante turnos longos para manter o cliente visualmente alinhado.
- **FR-009**: Quando o tempo restante exibido for inferior a `20` segundos, a interface MUST exibir décimos de segundo (`MM:SS.d`) e aplicar indicação visual discreta de tempo crítico.
- **FR-010**: Quando o relógio oficial de um jogador atingir `0` no anfitrião, o anfitrião MUST encerrar imediatamente a partida, rejeitar lances subsequentes e notificar ambos os computadores com o resultado oficial: vitória do oponente por tempo esgotado ou empate caso o oponente não possua material suficiente para dar xeque-mate.
- **FR-011**: O sistema MUST persistir localmente em ambos os computadores os metadados do controle de tempo (categoria, tempo inicial em segundos, incremento em segundos e rótulo resumido) e o motivo `TIME_OUT` quando aplicável, preservando compatibilidade integral com partidas já salvas sem relógio.
- **FR-012**: O sistema MUST incluir a tag PGN `[TimeControl "..."]` (formato padrão em segundos `base+incremento`, ou `"-"` para Sem relógio) e a tag `[Termination "..."]` correspondente na geração de PGN da partida.
- **FR-013**: A tela de Histórico de Partidas e Replay MUST exibir o controle de tempo e o motivo de encerramento (incluindo derrota/empate por tempo esgotado) na listagem e nos detalhes da partida offline.

### Key Entities *(include if feature involves data)*

- **TimeControl**: Representa a configuração do relógio de uma partida, contendo categoria (`NO_CLOCK`, `BULLET`, `BLITZ`, `RAPID`, `CLASSICAL`, `CUSTOM`), tempo inicial em segundos, incremento por lance em segundos e rótulo legível (ex.: `"Blitz 3+2"`).
- **ClockState**: Representa o estado vivo dos relógios durante uma sessão ativa, contendo tempo restante das Brancas em milissegundos, tempo restante das Pretas em milissegundos, indicação de qual lado está correndo, timestamp de referência do último marco oficial e flag indicando se o relógio já foi ativado pelos lances iniciais.
- **StoredMatch (Extensão Fase 2.1)**: Amplia o registro histórico persistido com os atributos de `TimeControl` e o novo motivo de encerramento `TIME_OUT` (ou `TIME_OUT_INSUFFICIENT_MATERIAL`), mantendo valores padrão retrocompatíveis para registros da Fase 1.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Um jogador consegue selecionar qualquer modalidade pré-definida ou personalizada e iniciar uma sala com relógio configurado em menos de 15 segundos na tela de criação de partida.
- **SC-002**: Durante uma partida sincronizada em rede local ou VPN, a diferença entre o relógio exibido no cliente e o relógio oficial do anfitrião após cada lance e sincronização periódica permanece dentro de `<= 500 ms` (além da latência da rede).
- **SC-003**: 100% das partidas em que o relógio oficial zera encerram em até `1 segundo` após atingir `00:00`, bloqueiam qualquer lance posterior e registram o mesmo resultado oficial e PGN válido nos dois computadores.
- **SC-004**: 100% das partidas salvas na Fase 1 continuam abrindo e sendo reproduzidas sem erros após a atualização do banco local para suportar metadados de relógio.

## Assumptions

- **Início da contagem no 1º lance**: Para evitar que um jogador perca tempo durante a transição de tela logo após a conexão, o relógio das Pretas começa a contar após o 1º lance das Brancas e o das Brancas começa a contar após o 1º lance das Pretas (regra padrão usada em plataformas modernas como Chess.com/Lichess).
- **Limiar de precisão em décimos de segundo**: Abaixo de `20` segundos restantes, o relógio passa a mostrar décimos (`0:19.8`) com destaque visual de alerta; acima de `20` segundos, exibe `MM:SS` (ou `H:MM:SS` se `>= 60` minutos).
- **Sem perda de compatibilidade de protocolo dentro da mesma versão do app**: Partidas da Fase 2.1 assumem que ambos os computadores executam a versão atualizada com suporte a relógio; o protocolo de rede deve incluir o `TimeControl` no handshake e rejeitar com mensagem clara caso versões incompatíveis tentem parear.
- **Escopo estrito da Fase 2.1**: Chat em tempo real (2.2), reconexão ativa após queda (2.3), filtros/pesquisa no histórico (2.4), importação/exportação de arquivo `.pgn` (2.5) e estatísticas (2.6) permanecem fora desta especificação.
