# Feature Specification: ChessLAN — Fase 1 (MVP)

**Feature Branch**: `001-chesslan-mvp`

**Created**: 2026-11-29

**Status**: Clarified

**Input**: Prompt Mestre do Projeto ChessLAN — Especificação da Fase 1 (MVP) alinhada ao Roadmap completo (Fases 1 a 4).

## Clarifications

### Session 2026-11-29

- Q: O projeto funcionará apenas com Radmin VPN ou também com outras VPNs virtuais LAN? → A: Deve funcionar com Radmin VPN e outros aplicativos semelhantes de LAN virtual (ex.: ZeroTier, Hamachi, Tailscale), garantindo seleção de interface de rede e conexão manual IP:Porta.
- Q: Qual será a modalidade de tempo padrão no MVP? → A: Modo livre ("Sem relógio" ativo no MVP), mantendo apenas indicação informativa na criação de sala; relógios configuráveis permanecem na Fase 2.
- Q: O MVP incluirá botão de propor empate mútuo além de abandonar e empates automáticos? → A: Sim, o MVP deve incluir botão de Propor Empate durante a partida, permitindo ao oponente aceitar ou recusar.
- Q: O MVP incluirá alternância entre tema claro e tema escuro? → A: Sim, o MVP deve oferecer alternância entre Tema Claro e Tema Escuro nas configurações (ficando estilos de tabuleiro/peças para a Fase 3).
- Q: Em queda de rede além do timeout no MVP, como encerrar e persistir a partida? → A: Encerrar a sessão como abandonada por desconexão e salvar no histórico local apenas se ao menos 1 lance tiver sido jogado.
- Q: Autorização de repositório Git e criação das skills especializadas? → A: Aprovado para a etapa de planejamento/implementação (`git init` e criação das skills recomendadas).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Perfil Local e Navegação Inicial (Priority: P1)

Ao abrir o ChessLAN pela primeira vez, o jogador informa seu nome de exibição em uma tela inicial limpa e moderna. Esse nome é salvo localmente para execuções futuras. A partir da tela inicial, o jogador pode criar uma partida, encontrar uma partida existente, consultar o histórico local, acessar configurações básicas ou sair do aplicativo.

**Why this priority**: É o ponto de entrada obrigatório de toda sessão de jogo; sem identificação mínima do jogador e navegação principal, nenhum fluxo multiplayer ou de histórico é acessível.

**Independent Test**: Pode ser testado iniciando o aplicativo sem configuração prévia, preenchendo o nome do jogador, fechando e reabrindo o aplicativo para confirmar persistência e acessando cada item do menu principal.

**Acceptance Scenarios**:

1. **Given** que o aplicativo é aberto pela primeira vez sem perfil configurado, **When** o jogador informa um nome válido e confirma, **Then** o nome é persistido localmente e exibido na tela inicial.
2. **Given** que o jogador já salvou seu nome anteriormente, **When** o aplicativo é reaberto, **Then** o nome salvo é carregado automaticamente sem exigir nova digitação, podendo ser editado nas configurações ou no perfil.
3. **Given** que o jogador tenta confirmar um nome vazio ou apenas com espaços, **When** aciona a confirmação, **Then** o sistema impede o avanço e apresenta feedback claro de validação.

---

### User Story 2 - Criar Partida como Anfitrião (Host) (Priority: P1)

Um jogador seleciona "Criar Partida", define o nome da partida, confirma seu nome de jogador, escolhe a cor desejada (Brancas, Pretas ou Aleatória), visualiza a modalidade padrão do MVP ("Sem relógio") e seleciona a interface de rede apropriada (ex.: Wi-Fi, Ethernet, Radmin VPN ou outra rede virtual LAN semelhante) para disponibilizar a partida. O aplicativo passa a aguardar o oponente exibindo os dados de conexão (endereço IP local da interface selecionada, porta, status e resumo da partida).

**Why this priority**: Sem a criação de partida e abertura de sala pelo anfitrião, não existe sessão multiplayer possível.

**Independent Test**: Pode ser testado isoladamente abrindo a criação de partida em um computador, iniciando a sala e verificando a exibição de IP, porta, cor configurada, status "Aguardando jogador" e cancelamento seguro da sala antes da entrada de um oponente.

**Acceptance Scenarios**:

1. **Given** que o jogador está na tela de criação de partida, **When** preenche o nome da partida, escolhe cor (Brancas, Pretas ou Aleatória) e inicia a hospedagem, **Then** o sistema abre a sala, anuncia sua disponibilidade na rede local e exibe nome da partida, anfitrião, cor, modalidade ("Sem relógio"), IP da interface selecionada, porta e status "Aguardando jogador".
2. **Given** que o anfitrião possui múltiplas interfaces de rede ativas (ex.: Wi-Fi, Ethernet e adaptador de Radmin VPN ou VPN virtual semelhante), **When** seleciona uma interface específica ou usa a detecção automática, **Then** o endereço exibido corresponde à interface escolhida para orientar o oponente.
3. **Given** que o anfitrião está aguardando oponente, **When** cancela a espera e retorna ao menu, **Then** a sala é encerrada imediatamente, deixa de aparecer na descoberta de rede e libera os recursos de comunicação.

---

### User Story 3 - Descobrir e Entrar em Partida (LAN, Radmin VPN e VPNs Semelhantes) (Priority: P1)

O segundo jogador seleciona "Encontrar Partida". Ele visualiza uma lista atualizada automaticamente com partidas disponíveis na mesma rede local e também dispõe de entrada manual por endereço IP e porta para conectar-se diretamente em ambientes usando Radmin VPN, outros aplicativos de LAN virtual semelhantes ou redes onde o broadcast automático não alcance. Ao conectar-se, recebe sua cor complementar e a partida é iniciada simultaneamente nos dois computadores.

**Why this priority**: Completa o pareamento entre dois jogadores em computadores distintos, tanto em LAN física quanto via Radmin VPN e redes virtuais equivalentes.

**Independent Test**: Pode ser testado com duas instâncias do aplicativo (mesma máquina com portas/perfis distintos ou dois computadores na LAN, Radmin VPN ou VPN virtual equivalente): uma cria a partida e a outra descobre automaticamente na lista OU conecta manualmente via IP:Porta.

**Acceptance Scenarios**:

1. **Given** que há uma partida aberta na mesma rede local com descoberta habilitada, **When** outro jogador abre "Encontrar Partida", **Then** a partida aparece listada com nome da sala, anfitrião, cor disponível e endereço de origem.
2. **Given** que a descoberta automática não lista a sala (ex.: tráfego de broadcast bloqueado ou uso via Radmin VPN / VPN virtual semelhante), **When** o jogador informa o IP virtual/local e a porta do anfitrião manualmente e confirma, **Then** a conexão direta é estabelecida com sucesso.
3. **Given** que um jogador entra em uma sala já ocupada ou com porta/IP inválido, **When** tenta conectar, **Then** recebe uma mensagem clara de erro sem travar a interface.
4. **Given** que o anfitrião escolheu cor "Aleatória", **When** o segundo jogador se conecta, **Then** o anfitrião sorteia as cores de forma definitiva e ambos os computadores iniciam a partida com cores opostas e consistentes.

---

### User Story 4 - Jogar Partida Completa Sincronizada com Regras Oficiais (Priority: P1)

Com os dois jogadores conectados, ambos visualizam o tabuleiro centralizado (orientado pela própria cor), identificação dos jogadores, indicador de turno ativo, status de conexão, histórico de movimentos e controles para Propor Empate ou Abandonar a partida. Cada jogador só pode mover suas peças no seu turno, tanto por clique quanto por arrastar e soltar. O sistema exibe movimentos legais, destaca a última jogada e sinaliza xeque. O anfitrião valida cada movimento e solicitação de empate/abandono segundo as regras oficiais do xadrez (incluindo roque, en passant e promoção de peões) e sincroniza o estado oficial para ambos os jogadores até o encerramento (xeque-mate, empate oficial, empate por acordo mútuo ou abandono).

**Why this priority**: É o núcleo da experiência do ChessLAN; garante integridade competitiva, fluidez de uso e sincronização confiável.

**Independent Test**: Pode ser testado jogando uma partida completa entre dois clientes conectados, exercitando movimentos por clique e arrastar/soltar, tentativa de movimento ilegal, roque, en passant, promoção de peão, xeque, xeque-mate, empate automático, proposta de empate (aceita e recusada) e abandono.

**Acceptance Scenarios**:

1. **Given** que é a vez de um jogador, **When** ele seleciona ou começa a arrastar uma peça sua, **Then** todas as casas de destino legais são destacadas e movimentos ilegais são impedidos.
2. **Given** que o jogador executa um movimento válido (por clique ou arrastar e soltar), **When** o movimento é enviado ao anfitrião, **Then** o anfitrião valida a jogada, atualiza o estado oficial e ambos os tabuleiros exibem a peça movida, o destaque da última jogada, a atualização do histórico de lances e a troca de turno.
3. **Given** que um peão alcança a última fileira, **When** o jogador confirma o lance, **Then** o sistema solicita a escolha da peça de promoção (Dama, Torre, Bispo ou Cavalo) antes de concluir e transmitir o movimento.
4. **Given** que ocorre xeque, xeque-mate, afogamento (stalemate) ou outro empate oficial das regras do xadrez, **When** o lance é processado, **Then** o rei em xeque recebe destaque visual e, em caso de fim de jogo, ambos os jogadores veem o resultado final e o motivo do encerramento.
5. **Given** que a partida está em andamento e um jogador aciona "Propor Empate", **When** a proposta é enviada ao oponente, **Then** o oponente pode aceitar (encerrando a partida como empate por acordo mútuo para ambos) ou recusar (notificando o proponente e mantendo a partida em andamento).
6. **Given** que um jogador decide abandonar a partida em andamento, **When** confirma o abandono, **Then** a partida é encerrada com vitória do oponente por abandono e ambos são notificados.

---

### User Story 5 - Persistência Local Independente e Reprodução Offline do Histórico (Priority: P1)

Ao término de uma partida, tanto o computador do anfitrião quanto o computador do oponente salvam sua própria cópia local da partida com identificador único, nomes, cores, data/hora, resultado, motivo de encerramento, sequência de movimentos e notação padrão de xadrez (PGN). Posteriormente, mesmo sem rede ou conexão com o outro computador, qualquer um dos jogadores pode abrir "Histórico de Partidas", selecionar uma partida salva e reproduzir os lances passo a passo no tabuleiro.

**Why this priority**: Cumpre o critério explícito de conclusão do MVP: jogar entre computadores diferentes, finalizar a partida e consultar/reproduzir o histórico offline em cada máquina.

**Independent Test**: Pode ser testado finalizando uma partida entre dois computadores, desconectando a rede de ambos, abrindo o Histórico em cada computador e navegando pelos movimentos (início, anterior, próximo, fim) da partida registrada.

**Acceptance Scenarios**:

1. **Given** que uma partida foi concluída (xeque-mate, empate automático/mútuo, abandono ou desconexão após ao menos 1 lance), **When** o encerramento é processado, **Then** ambos os computadores gravam exatamente um registro da partida em seus respectivos armazenamentos locais.
2. **Given** que o evento de encerramento seja retransmitido ou processado mais de uma vez para o mesmo identificador de partida, **When** a persistência é acionada, **Then** nenhuma duplicata é criada no histórico local.
3. **Given** que o computador está totalmente offline, **When** o jogador acessa "Histórico de Partidas" e seleciona uma partida anterior, **Then** pode visualizar os metadados e avançar/retroceder lance a lance no tabuleiro com destaque da jogada atual e lista de movimentos.

---

### User Story 6 - Configurações, Tema Claro/Escuro e Preferências Locais (Priority: P2)

O jogador acessa "Configurações" para revisar ou alterar seu nome de perfil, alternar entre **Tema Claro e Tema Escuro**, selecionar a interface de rede preferida padrão e ajustar preferências básicas da interface suportadas no MVP (como exibir coordenadas do tabuleiro).

**Why this priority**: Entrega acessibilidade visual imediata (temas claro/escuro solicitados no Design System) e facilita o uso recorrente em redes híbridas (LAN + Radmin VPN/similares) sem bloquear os fluxos críticos P1.

**Independent Test**: Pode ser testado alterando o nome do jogador, alternando o tema entre Claro e Escuro e mudando a preferência de interface na tela de Configurações, verificando aplicação imediata e persistência após reiniciar o aplicativo.

**Acceptance Scenarios**:

1. **Given** que o jogador altera seu nome, tema (Claro/Escuro) ou preferência de exibição nas configurações e salva, **When** navega pelas telas ou reinicia o aplicativo, **Then** todas as alterações permanecem aplicadas de forma consistente e persistidas fora da pasta de instalação.

---

### Edge Cases

- **Desconexão abrupta ou queda de rede durante a partida**: Se a comunicação entre anfitrião e cliente cair por perda de rede ou fechamento inesperado do aplicativo, o lado remanescente detecta a perda após o timeout configurado, exibe aviso claro de desconexão e encerra a sessão como **abandonada por desconexão**. O registro da partida é salvo no histórico local **somente se ao menos 1 lance tiver sido jogado** (salas encerradas antes do primeiro lance não geram histórico). *Nota: a reconexão ativa a sessões em andamento pertence à Fase 2.*
- **Proposta de empate pendente ou repetida**: Cada jogador pode manter apenas uma proposta de empate pendente por vez e não pode enviar nova proposta enquanto a anterior aguardar resposta ou antes de um novo lance ocorrer. Se a partida terminar por xeque-mate, abandono ou desconexão enquanto houver proposta pendente, o desfecho oficial prevalece.
- **Tentativa de lance fora do turno ou mensagem adulterada**: O anfitrião rejeita qualquer solicitação de movimento enviada fora de turno, para peça adversária, com formato inválido ou movimento ilegal, mantendo o estado oficial intacto e notificando o remetente.
- **Concorrência na entrega do último lance, resposta de empate e abandono simultâneo**: O anfitrião serializa o processamento de eventos da partida para evitar estados divergentes (ex.: um lance válido de mate e um abandono/empate simultâneo resultam em apenas um desfecho oficial transmitido a ambos).
- **Múltiplas placas de rede / Radmin VPN e VPNs virtuais LAN semelhantes**: Computadores com Wi-Fi, Ethernet e adaptadores virtuais (Radmin VPN, ZeroTier, Hamachi, Tailscale, etc.) ativos simultaneamente podem possuir vários IPs locais/virtuais; o sistema deve identificar e listar todas as interfaces ativas com seus respectivos endereços IPv4 para escolha explícita ao criar partida, e a conexão manual `IP:Porta` deve aceitar conexões vindas de qualquer adaptador LAN/VPN compatível.
- **Broadcast/Multicast bloqueado por firewall ou VPN**: Quando a descoberta automática não encontra partidas (comum em túneis VPN ou redes restritas), a conexão manual por IP e porta continua integralmente funcional.
- **Fechamento da janela durante partida ativa**: Ao tentar fechar o aplicativo durante uma partida em andamento, o sistema solicita confirmação ao usuário e, se confirmado, notifica o encerramento e encerra a conexão e os recursos locais de forma limpa.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema MUST permitir cadastrar, persistir localmente e editar um nome de jogador exibido na tela inicial e nas partidas.
- **FR-002**: O sistema MUST apresentar uma tela inicial com identificação do jogador e ações para Criar Partida, Encontrar Partida, Histórico de Partidas, Configurações e Sair.
- **FR-003**: O sistema MUST permitir criar uma partida configurando nome da partida, nome do jogador, opção de cor (Brancas, Pretas ou Aleatória), disponibilidade na rede local e seleção de interface de rede (incluindo adaptadores físicos LAN e adaptadores virtuais como Radmin VPN e semelhantes). No MVP, a modalidade de tempo padrão é livre ("Sem relógio").
- **FR-004**: Ao criar uma partida, o sistema MUST iniciar uma sala hospedada localmente e exibir nome da partida, anfitrião, cor configurada, modalidade de tempo ("Sem relógio"), IP local, IP da interface selecionada, porta de conexão e status atual ("Aguardando jogador" / "Em andamento").
- **FR-005**: O sistema MUST anunciar partidas disponíveis na rede local (quando habilitado) e exibir uma lista de partidas descobertas na tela "Encontrar Partida".
- **FR-006**: O sistema MUST permitir conexão manual informando endereço IP e porta, funcionando de forma independente da descoberta automática e sendo plenamente funcional em redes locais físicas, Radmin VPN e outros aplicativos semelhantes de VPN LAN.
- **FR-007**: O sistema MUST impedir a entrada de um terceiro jogador em uma partida já em andamento entre dois participantes.
- **FR-008**: O sistema MUST exibir um tabuleiro interativo centralizado com coordenadas, orientação conforme a cor do jogador, destaque da casa selecionada, indicação visual de movimentos legais, destaque da última jogada e indicação visual de xeque.
- **FR-009**: O sistema MUST permitir movimentação de peças tanto por cliques (origem e destino) quanto por arrastar e soltar.
- **FR-010**: O sistema MUST validar todos os lances segundo as regras oficiais do xadrez, incluindo roque (curto e longo), en passant, promoção de peão (com escolha de peça), xeque, xeque-mate, afogamento e demais condições oficiais de empate.
- **FR-011**: O sistema MUST manter o anfitrião como autoridade única do estado oficial da partida; solicitações inválidas, fora de turno ou malformadas recebidas pela rede MUST ser validadas (tamanho, formato, versão, tipo e permissão) e rejeitadas sem alterar o estado do jogo.
- **FR-012**: O sistema MUST sincronizar em tempo real cada movimento válido, promoção, oferta/resposta de empate e evento de encerramento entre anfitrião e cliente, atualizando tabuleiro, histórico de movimentos e indicador de turno nos dois computadores.
- **FR-013**: O sistema MUST exibir indicadores claros de turno atual, identificação dos jogadores com suas cores e status da conexão durante toda a partida.
- **FR-014**: O sistema MUST permitir que qualquer jogador abandone a partida em andamento mediante confirmação, encerrando a partida para ambos e registrando o resultado correspondente.
- **FR-015**: O sistema MUST tratar timeouts, quedas de conexão e encerramento de janela com liberação segura das conexões e dos recursos locais, encerrando partidas interrompidas após timeout como abandonadas por desconexão.
- **FR-016**: Ao finalizar uma partida (por xeque-mate, empate oficial, empate por acordo mútuo, abandono ou desconexão após ao menos 1 lance jogado), ambos os computadores MUST persistir localmente sua própria cópia independente contendo: ID único da partida, nomes dos jogadores, cores, data e horário, resultado, motivo do encerramento, sequência de movimentos, posição inicial (quando aplicável), notação PGN e metadados para reprodução. Partidas encerradas com 0 lances jogados não devem ser gravadas no histórico.
- **FR-017**: A persistência de partidas MUST ser idempotente por ID único da partida, garantindo que não haja duplicação de registros em caso de repetição de mensagens ou eventos.
- **FR-018**: O sistema MUST oferecer uma seção de Histórico de Partidas acessível totalmente offline, permitindo listar partidas salvas, visualizar detalhes e reproduzir os lances passo a passo no tabuleiro (início, anterior, próximo, fim).
- **FR-019**: O sistema MUST armazenar dados locais (banco de histórico, configurações e logs) em diretórios apropriados do usuário para Windows e Linux, fora da pasta de instalação, sem caminhos absolutos dependentes de sistema operacional.
- **FR-020**: O sistema MUST ser empacotável como aplicativo desktop executável e instalável para Windows e Linux, sem dependência de servidor externo ou serviço em nuvem.
- **FR-021**: O sistema MUST permitir que qualquer jogador proponha empate durante a partida em andamento, exibindo ao oponente opções para aceitar (encerrando como empate por acordo mútuo) ou recusar (retomando o jogo), limitando a uma proposta pendente por vez.
- **FR-022**: O sistema MUST disponibilizar alternância entre Tema Claro e Tema Escuro nas configurações do aplicativo, aplicando o tema selecionado em todas as telas e persistindo a preferência localmente.

### Key Entities *(include if feature involves data)*

- **PlayerProfile**: Representa o jogador local da instalação, contendo identificador local estável, nome de exibição e preferências locais (tema claro/escuro, exibição de coordenadas e interface de rede preferida).
- **MatchLobby**: Representa uma sala criada pelo anfitrião antes ou durante a conexão, contendo identificador da sala, nome da partida, nome do anfitrião, configuração de cor, modalidade ("Sem relógio"), interface/endereço anunciado, porta e status.
- **GameSession**: Representa uma partida ativa em memória, contendo identificador único da partida, participantes (Brancas e Pretas), estado oficial do tabuleiro, turno atual, estado de eventual proposta de empate pendente, sequência de lances executados, status da conexão e resultado final quando encerrada.
- **MoveRecord**: Representa um lance individual dentro de uma partida, contendo número da jogada, notação algébrica padrão (SAN), coordenadas de origem/destino, peça promovida (quando aplicável) e estado resultante.
- **StoredMatch**: Representa a cópia local persistida de uma partida finalizada com ao menos 1 lance, contendo identificador único da partida (chave idempotente), nomes e cores dos jogadores, data/horário de início e término, resultado, motivo de encerramento (incluindo acordo mútuo ou desconexão), posição inicial (FEN quando aplicável), lista ordenada de lances e PGN completo.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Dois jogadores em computadores distintos (na mesma LAN física, via Radmin VPN ou VPN virtual semelhante) conseguem criar uma sala, conectar-se e iniciar o primeiro lance em menos de 60 segundos a partir da abertura do aplicativo.
- **SC-002**: 100% dos lances legais e ilegais testados (incluindo roque, en passant, promoção, xeque, xeque-mate e empates oficiais) e encerramentos por acordo mútuo ou abandono são validados corretamente sem divergência entre o estado exibido no anfitrião e no cliente.
- **SC-003**: Em condições normais de rede local ou VPN virtual, um movimento confirmado por um jogador é refletido no tabuleiro do oponente em menos de 300 ms (além da latência da rede).
- **SC-004**: 100% das partidas finalizadas com ao menos 1 lance (por mate, empate automático/mútuo, abandono ou desconexão) geram exatamente um registro persistido localmente em cada um dos dois computadores participantes, mesmo em cenário de reenvio do evento de encerramento; partidas encerradas com 0 lances não geram registros órfãos.
- **SC-005**: Com o computador desconectado de qualquer rede, o usuário consegue abrir o histórico local e reproduzir do primeiro ao último lance qualquer partida finalizada anteriormente em menos de 5 segundos após selecionar a partida.
- **SC-006**: O aplicativo inicia, aplica corretamente o tema Claro ou Escuro escolhido, persiste dados do usuário fora da pasta de instalação e executa o fluxo completo de partida e histórico tanto em Windows quanto em Linux.

## Assumptions

- **Modalidade de tempo no MVP**: O MVP opera em modo livre ("Sem relógio"), exibindo essa modalidade de forma informativa na criação de partida; relógios configuráveis sincronizados (Bullet, Blitz, Rapid, Clássico e incremento) ficam para a Fase 2.
- **Desconexão abrupta no MVP**: A recuperação ativa de sessão após queda de rede pertence à Fase 2; no MVP, quedas além do timeout encerram a partida como abandonada por desconexão e salvam no histórico local caso ao menos 1 lance tenha sido jogado.
- **Tema Claro/Escuro vs. Personalização Avançada**: O MVP entrega alternância completa entre Tema Claro e Tema Escuro para toda a interface; múltiplos temas de tabuleiro, conjuntos de peças e customização granular de cores pertencem à Fase 3.
- **Redes LAN e VPNs virtuais**: O aplicativo não deve depender de um adaptador específico pelo nome fixo; deve enumerar adaptadores ativos disponíveis (físicos e virtuais como Radmin VPN, ZeroTier, Hamachi, Tailscale) e permitir vinculação/conexão direta via `IP:Porta` quando broadcast UDP não atravessar o túnel.
- **Regras oficiais via biblioteca especializada**: Toda validação de regras, geração de movimentos legais, FEN e PGN será delegada a biblioteca especializada consolidada, evitando reimplementação manual de regras do xadrez.

## Scope Boundaries (Alinhamento ao Roadmap)

- **Incluído nesta especificação (Fase 1 — MVP)**: Perfil local, tela inicial, criação de partida com escolha de cor e interface de rede, descoberta LAN + entrada manual IP:Porta (compatível com Radmin VPN e VPNs virtuais semelhantes), tabuleiro interativo (clique + arrastar/soltar), regras oficiais completas, sincronização autoritativa pelo host, proposta de empate mútuo, abandono, tratamento de desconexão/timeout (persistindo se ≥ 1 lance), temas Claro e Escuro, persistência local idempotente em ambos os lados, histórico básico offline e reprodução lance a lance.
- **Fora do escopo desta fase (reservado para fases futuras)**:
  - **Fase 2**: Relógio configurável sincronizado, chat em tempo real, reconexão ativa de sessão, filtros/pesquisa avançados no histórico, importação/exportação de arquivos PGN, estatísticas por jogador.
  - **Fase 3**: IA local (Stockfish), múltiplos temas de tabuleiro/peças e customização visual avançada, efeitos sonoros, sistema de convites, torneios locais, modo espectador.
  - **Fase 4**: Perfis avançados, ranking local, banco de aberturas, análise pós-jogo com sugestões de lances, múltiplas partidas simultâneas.
