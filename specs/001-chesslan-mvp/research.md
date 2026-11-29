# Research & Technical Decisions: ChessLAN — Fase 1 (MVP)

**Feature**: `001-chesslan-mvp` | **Date**: 2026-11-29

Este documento consolida a pesquisa técnica realizada na Fase 0 do planejamento, resolvendo todas as decisões de arquitetura, bibliotecas, protocolo de rede, compatibilidade VPN/multiplataforma e empacotamento para o ChessLAN MVP.

---

## 1. Motor de Regras do Xadrez (`chesslib`)

- **Decision**: Adotar `com.github.bhlangonijr:chesslib:1.3.7` encapsulada atrás da porta de domínio `ChessEnginePort` (adaptador `ChessLibEngineAdapter` na camada `infrastructure`).
- **Rationale**:
  - Implementa integralmente regras oficiais FIDE: movimentos legais (`board.legalMoves()`), roque curto/longo, *en passant*, promoção de peões (`Move(from, to, promotionPiece)`), xeque, xeque-mate (`board.isMated()`), afogamento (`board.isStaleMate()`), material insuficiente, repetição tríplice e regra dos 50 lances (`board.isDraw()`), além de suporte nativo a FEN e PGN (`PgnHolder` / exportação).
  - Isolar `chesslib` atrás de `ChessEnginePort` garante que o pacote `domain` permaneça livre de dependências de terceiros e facilita troca futura ou mocks em testes de aplicação.
- **Alternatives Considered**:
  - *Implementação própria das regras*: Rejeitada pela Constituição (Princípio III — Library-First) devido ao alto risco de bugs sutis em *en passant*, direitos de roque e repetições.
  - *Alternativas menores sem PGN completo*: Rejeitadas por exigirem parser PGN separado.
- **Mitigation (Risco JitPack)**: Como `chesslib` é publicada via JitPack (`https://jitpack.io`), o `pom.xml` declarará explicitamente o repositório JitPack e o CI/build local poderá utilizar cache Maven (`~/.m2`) ou espelho para garantir builds reproduzíveis.

---

## 2. Stack Desktop, Java 21 LTS e Estratégia `jlink` + `jpackage`

- **Decision**: Projeto Maven **não-modular** (sem `module-info.java` na aplicação) compilado para **Java 21 LTS** (`<maven.compiler.release>21</maven.compiler.release>`), usando **OpenJFX 21** (`javafx-controls`, `javafx-fxml`), classe `Launcher` separada (não estendendo `javafx.application.Application`), `jlink` para gerar runtime image com módulos JavaFX e `jpackage` para empacotamento nativo Windows e Linux.
- **Rationale**:
  - Bibliotecas essenciais (`chesslib`, `sqlite-jdbc`, `logback-classic`) não possuem `module-info.java` completo; manter a aplicação no classpath elimina conflitos de *split packages* e módulos automáticos.
  - Uma classe `ChessLanLauncher.main(String[] args)` que delega para `ChessLanApp.launchApp(args)` evita o erro clássico do OpenJFX (`JavaFX runtime components are missing`) quando executado fora do plugin Maven ou via `jpackage`.
  - Gerar uma imagem `jlink` contendo `java.base`, `java.sql`, `java.logging`, `java.desktop`, `java.naming`, `jdk.crypto.ec`, `javafx.controls`, `javafx.fxml` e passá-la ao `jpackage --runtime-image` produz instaladores autocontidos (`.deb`/`.rpm`/app-image no Linux; `.msi`/`.exe`/app-image no Windows) sem exigir Java instalado na máquina final.
- **Alternatives Considered**:
  - *Aplicação 100% modular (`module-info.java`)*: Rejeitada pelo atrito com dependências não modulares.
  - *Exigir JRE pré-instalada no usuário*: Rejeitada por violar o requisito de software instalável e executável independente.

---

## 3. Protocolo Multiplayer TCP e Segurança de Mensagens

- **Decision**: Comunicação TCP direta Host-Cliente com **enquadramento por prefixo de tamanho (4 bytes big-endian + payload UTF-8 JSON)**, serializado via **Jackson (`jackson-databind`)** com DTOs explícitos e campo `protocolVersion: 1`.
- **Rationale**:
  - Cumpre integralmente o Princípio II da Constituição (proibição de `ObjectInputStream`/`Serializable`).
  - Prefixo de 4 bytes permite validar o tamanho máximo **antes** de alocar buffer ou desserializar (`MAX_FRAME_BYTES = 65_536`), mitigando ataques de exaustão de memória e leituras parciais de stream TCP.
  - Todos os eventos do jogo no host são enfileirados em um executor serializado por sessão (`SingleThreadExecutor` / lock explícito da sessão), garantindo ordem total e evitando divergência em cenários concorrentes (ex.: mate simultâneo com abandono ou resposta de empate).
  - *Heartbeat* (`PING` a cada 5s) + `SO_TIMEOUT` / detector de inatividade de **15s** identificam quedas abruptas de conexão rapidamente, encerrando a partida no MVP como abandonada por desconexão.
- **Alternatives Considered**:
  - *NDJSON (`\n` como delimitador)*: Viável, porém prefixo de 4 bytes é mais robusto contra quebras de linha acidentais e permite corte preventivo de tamanho antes do parsing.
  - *Netty / gRPC*: Rejeitados pelo excesso de dependências e complexidade desnecessária para conexões ponto-a-ponto 1v1 em LAN.

---

## 4. Descoberta LAN (UDP) e Compatibilidade com Radmin VPN / VPNs Virtuais

- **Decision**:
  - Descoberta automática via **UDP Broadcast direcionado por interface** (enviando para o endereço de broadcast de cada sub-rede IPv4 ativa selecionada + `255.255.255.255`, porta UDP dedicada `44556`) com anúncios periódicos a cada 2s enquanto a sala aguarda jogador (`WAITING_FOR_PLAYER`).
  - Enumeração de todas as interfaces de rede ativas (`NetworkInterface.getNetworkInterfaces()`) filtrando interfaces loopback e down, exibindo nome amigável, tipo provável (LAN física vs. adaptador virtual como Radmin VPN `26.x.x.x`, ZeroTier, Hamachi, Tailscale) e IPv4.
  - O servidor TCP do host vincula em wildcard (`0.0.0.0:<porta>`, porta padrão `44555` com fallback configurável ou porta livre caso ocupada) enquanto exibe com destaque o IP da interface selecionada para compartilhamento.
  - Conexão manual `IP:Porta` sempre ativa e independente da descoberta UDP.
- **Rationale**:
  - Em ambientes como Radmin VPN, ZeroTier ou Hamachi, o tráfego broadcast UDP frequentemente é filtrado ou não atravessa determinados firewalls/adaptadores; vincular o TCP em `0.0.0.0` garante que conexões diretas pelo IP virtual da VPN funcionem mesmo se o usuário selecionou outra interface para exibição, e a entrada manual `IP:Porta` nunca depende do UDP.
  - Enviar UDP para o broadcast específico da interface (`InterfaceAddress.getBroadcast()`) aumenta significativamente a chance de descoberta funcionar também dentro de VPNs virtuais em modo L2/broadcast (como Radmin VPN em Windows).
- **Alternatives Considered**:
  - *Apenas Multicast (`239.x.x.x`)*: Rejeitado porque roteadores domésticos e adaptadores VPN virtuais frequentemente descartam multicast IGMP.
  - *Bind estrito apenas no IP escolhido*: Arriscado quando o usuário tem múltiplos adaptadores e conecta via IP alternativo; manter `0.0.0.0` com exibição clara do IP da interface selecionada (e opção avançada opcional) reduz falhas de conexão no MVP.

---

## 5. Persistência Local SQLite e Idempotência

- **Decision**: `org.xerial:sqlite-jdbc` com `PRAGMA journal_mode=WAL`, `PRAGMA foreign_keys=ON`, `PRAGMA busy_timeout=5000`, migrações SQL versionadas no startup (`SchemaMigrator` com tabela `schema_migrations`) e inserção idempotente em `matches` por `match_id TEXT PRIMARY KEY`.
- **Rationale**:
  - `xerial/sqlite-jdbc` embute bibliotecas nativas para Linux e Windows dentro do próprio JAR, sem instalação externa.
  - O uso de `match_id` (UUID v4 gerado pelo host ao iniciar a sessão) como chave primária permite `INSERT OR IGNORE` dentro de transação atômica com `match_moves`, garantindo idempotência absoluta mesmo em reenvios de `GAME_ENDED` ou cliques duplicados.
  - Separar dados de perfil/preferências em JSON/tabela `player_profile` no SQLite mantém um único ponto transacional confiável. (Usaremos a própria base SQLite para `player_profile` + `matches` + `match_moves`, mantendo logs em arquivos separados no diretório de estado).
- **Alternatives Considered**:
  - *Hibernate/JPA*: Rejeitado (dependência pesada e desnecessária para 3 tabelas com JDBC puro e DAOs limpos).
  - *Arquivos JSON soltos para histórico*: Rejeitado por requisito explícito de SQLite e menor confiabilidade transacional/filtros futuros (Fase 2).

---

## 6. Diretórios Multiplataforma (Linux XDG e Windows AppData)

- **Decision**: Implementação `OsAppPaths` detectando `os.name`:
  - **Linux**:
    - Dados (SQLite): `${XDG_DATA_HOME:-$HOME/.local/share}/chesslan`
    - Configuração: `${XDG_CONFIG_HOME:-$HOME/.config}/chesslan`
    - Logs/Estado: `${XDG_STATE_HOME:-$HOME/.local/state}/chesslan/logs`
  - **Windows**:
    - Dados & Logs: `${LOCALAPPDATA}\ChessLAN` (logs em `...\logs`)
    - Configuração: `${APPDATA}\ChessLAN`
  - Propriedade de override para testes/instâncias múltiplas na mesma máquina: `-Dchesslan.data.dir=...` (facilita rodar Host e Cliente na mesma máquina durante testes!).
- **Rationale**: Atende integralmente a XDG Base Directory Specification no Linux, às convenções do Windows e evita qualquer caminho absoluto hardcoded ou escrita na pasta de instalação (somente leitura após instalação via `jpackage`).

---

## 7. Design System JavaFX (Claro/Escuro) e UX do Tabuleiro

- **Decision**: Design System próprio em CSS JavaFX baseado em **tokens semânticos** (`tokens-dark.css`, `tokens-light.css` + `app.css` estrutural) com troca dinâmica de stylesheet em tempo de execução sem reiniciar o app.
- **Rationale**:
  - Evita qualquer dependência de frameworks web ou bibliotecas pesadas de skinning externas (mantendo controle total dos tokens e visual moderno inspirado em apps de xadrez comerciais).
  - Tabuleiro customizado (`ChessBoardView`) usando `GridPane` 8x8 + camada de overlay (`Pane`) para animação/arrastar suave de peças SVG/PNG de alta resolução (renderização vetorial ou PNG 2x/3x nítido), suportando clique-clique e drag-and-drop com feedback imediato de seleção, casas legais, captura, último lance e xeque.
  - Todos os callbacks de rede convertem atualizações para a **JavaFX Application Thread** via `Platform.runLater(...)`.
- **Alternatives Considered**:
  - *WebView com HTML/JS board*: Rejeitado — aplicação desktop JavaFX nativa deve evitar WebView pesado e manter renderização pura JavaFX.
  - *AtlantaFX / JFoenix*: Opcional/desnecessário para o MVP; CSS próprio bem estruturado reduz dependências externas e evita quebras entre versões do JavaFX.
