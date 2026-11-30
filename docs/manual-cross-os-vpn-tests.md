# Manual Cross-OS & Radmin VPN Validation Guide — ChessLAN (MVP)

Este roteiro valida o funcionamento ponta a ponta entre **Windows** e **Linux** tanto em **LAN física** quanto em **Radmin VPN** (ou VPNs virtuais LAN equivalentes como ZeroTier, Hamachi ou Tailscale).

---

## 1. Pré-requisitos

1. Dois computadores: **Máquina A (Linux)** e **Máquina B (Windows)**.
2. Ambos executando o ChessLAN empacotado via `jpackage` (ou `mvn javafx:run` em ambiente dev com Java 21).
3. Conectados na mesma rede local **ou** na mesma sala de **Radmin VPN** (ex.: faixa `26.x.x.x`).
4. Regra de firewall permitindo entrada TCP na porta **`44555`** (e UDP `44556` para descoberta automática na LAN).

---

## 2. Roteiro de Testes Manuais

### Cenário A — Perfil, Tema Claro/Escuro e Diretórios Multiplataforma (`SC-006`)
1. Abrir ChessLAN pela primeira vez em cada máquina.
2. Confirmar que nome vazio é rejeitado; informar um nome válido (ex.: `Carlos` no Linux, `Ana` no Windows).
3. Acessar **Configurações**, alternar entre **Tema Escuro** e **Tema Claro**, salvar e reiniciar o aplicativo.
4. Verificar que tema e nome permaneceram salvos e os arquivos foram criados fora da pasta de instalação:
   - Linux: `~/.local/share/chesslan/chesslan.db` e `~/.local/state/chesslan/logs/chesslan.log`
   - Windows: `%LOCALAPPDATA%\ChessLAN\chesslan.db` e `%LOCALAPPDATA%\ChessLAN\logs\chesslan.log`

### Cenário B — Descoberta Automática na LAN (`SC-001`)
1. Na **Máquina A**, abrir **Criar Partida**, escolher cor `Aleatória` e selecionar a interface Wi-Fi/Ethernet local.
2. Iniciar sala e verificar status **"Aguardando jogador..."** e exibição de `IP:44555`.
3. Na **Máquina B**, abrir **Encontrar Partida** e confirmar que a sala aparece na lista automática dentro de ~3 segundos.
4. Entrar pela lista e confirmar abertura simultânea do tabuleiro nos dois computadores com cores opostas.

### Cenário C — Conexão via Radmin VPN / Entrada Manual `IP:Porta` (`FR-006`, `SC-001`)
1. Na **Máquina B (Windows)** (ou Linux), abrir **Criar Partida** e selecionar o adaptador **Radmin VPN** (`26.x.x.x`) na lista de interfaces.
2. Copiar o endereço `26.x.x.x:44555` exibido na tela de espera.
3. Na outra máquina, abrir **Encontrar Partida**, digitar `26.x.x.x` e porta `44555` em **Conexão Direta** e clicar em **Conectar Manualmente**.
4. Confirmar pareamento imediato mesmo se o broadcast UDP estiver bloqueado pelo túnel VPN.
5. (Opcional) Tentar conectar uma 3ª instância na mesma sala e confirmar rejeição clara (`ROOM_FULL`).

### Cenário D — Regras Oficiais, Drag-and-Drop, Empate Mútuo e Encerramento (`SC-002`, `SC-003`)
1. Executar jogadas tanto por **clique** quanto por **arrastar e soltar**.
2. Validar indicação de casas legais, destaque da última jogada e bloqueio de peça no turno errado.
3. Exercitar em partida: **Roque**, **En passant**, **Promoção de peão** (modal de escolha) e **Xeque** (destaque no Rei).
4. Testar **Propor Empate**:
   - Jogador A propõe empate → Jogador B clica em **Recusar** → partida continua normalmente.
   - Após novo lance, testar aceitar proposta de empate (ou finalizar por xeque-mate / **Abandonar**).

### Cenário E — Desconexão Abrupta e Histórico Offline (`SC-004`, `SC-005`)
1. Jogar ao menos 2 lances em uma nova partida e desconectar o cabo/Wi-Fi/Radmin VPN de um dos computadores.
2. Confirmar que após o timeout (~15s), o aplicativo remanescente exibe aviso de desconexão e encerra a partida como **Abandonada por desconexão**.
3. Desconectar ambos os computadores da rede, abrir **Histórico de Partidas** em ambos e confirmar:
   - Cada máquina salvou exatamente 1 cópia da partida finalizada (sem duplicatas).
   - É possível reproduzir todos os lances passo a passo (`|<<`, `<`, `>`, `>>|` e setas `←`/`→`) offline.
