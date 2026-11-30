# ChessLAN

Aplicativo desktop multiplataforma (**Linux e Windows**) para jogar **xadrez multiplayer diretamente pela rede local (LAN)** ou por **VPNs virtuais** (como **Radmin VPN**, ZeroTier, Hamachi e Tailscale) — **sem internet, sem conta e sem servidor externo**.

Cada computador salva automaticamente sua própria cópia das partidas finalizadas em um banco **SQLite local**, permitindo consultar e reproduzir jogos lance a lance mesmo totalmente offline.

---

## O que o projeto faz (Fase 1 + Fase 2.1)

- **Perfil local persistente**: salva seu nome de jogador e preferências fora da pasta de instalação.
- **Hospedar partida (Host)**:
  - Escolha o nome da sala, cor (**Brancas**, **Pretas** ou **Aleatória**), controle de tempo (**Sem relógio**, **Bullet**, **Blitz**, **Rapid**, **Clássico** ou **Personalizado** `1–180 min` + `0–60 s`) e a interface de rede (Wi-Fi, Ethernet ou adaptador VPN como Radmin VPN).
  - Exibe `IP:Porta` pronto para copiar e anuncia a sala automaticamente na rede local.
- **Relógio autoritativo sincronizado (Fase 2.1)**:
  - O anfitrião é a autoridade oficial do tempo (com ativação após o 1º lance, incremento por lance, sincronização periódica e regra oficial FIDE para tempo esgotado vs. material insuficiente).
  - Exibe décimos de segundo e destaque visual abaixo de `20s`.
- **Entrar em partida (Cliente)**:
  - **Descoberta automática na LAN**: lista salas abertas na mesma rede em tempo real.
  - **Conexão direta por IP e Porta**: funciona mesmo quando o broadcast estiver bloqueado ou através de túneis VPN (ex.: Radmin VPN `26.x.x.x:44555`).
- **Tabuleiro interativo & regras oficiais**:
  - Movimentação por **clique** e por **arrastar e soltar**.
  - Destaque de movimentos legais, última jogada, xeque, escolha de promoção de peão, roque, *en passant*, xeque-mate e empates oficiais.
  - Validação autoritativa pelo anfitrião (impede movimentos ilegais ou fora de turno).
  - Controles de **Propor Empate** (aceitar/recusar) e **Abandonar**.
- **Temas Claro e Escuro**: alternância imediata nas Configurações.
- **Histórico & Replay Offline**: lista partidas concluídas e permite avançar/retroceder lance a lance (`|<<`, `<`, `>`, `>>|` ou setas `←` / `→`).

---

## Pré-requisitos

- **Java 21 LTS** (OpenJDK 21)
- **Apache Maven 3.10+**
- **Ambiente gráfico** (X11/Wayland no Linux ou Desktop Windows)

> **Dica (Linux com múltiplos JDKs):** se outra versão do Java for a padrão no sistema, aponte `JAVA_HOME` para o JDK 21 (ex.: `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk`).

---

## Como rodar

### 1. Abrir o aplicativo em modo desenvolvimento

Na raiz do projeto:

**Linux e Windows (quando Java 21 já é o padrão):**

```bash
mvn javafx:run
```

**Se você tiver múltiplas versões do Java instaladas e precisar fixar o JDK 21:**

- **Linux (Bash):**
  ```bash
  JAVA_HOME=/usr/lib/jvm/java-21-openjdk mvn javafx:run
  ```
- **Windows (PowerShell):**
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21"
  mvn javafx:run
  ```
- **Windows (CMD):**
  ```cmd
  set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21
  mvn javafx:run
  ```

---

### 2. Testar dois jogadores no mesmo computador

Você pode abrir duas janelas isoladas (Host e Cliente) usando diretórios de dados separados (`-Dchesslan.data.dir`):

**Linux (Bash):**

```bash
# Terminal 1 — Anfitrião (Host)
JAVA_TOOL_OPTIONS="-Dchesslan.data.dir=/tmp/chesslan-host" mvn javafx:run

# Terminal 2 — Oponente (Cliente)
JAVA_TOOL_OPTIONS="-Dchesslan.data.dir=/tmp/chesslan-client" mvn javafx:run
```

**Windows (PowerShell):**

```powershell
# Terminal 1 — Anfitrião (Host)
$env:JAVA_TOOL_OPTIONS = "-Dchesslan.data.dir=$env:TEMP\chesslan-host"
mvn javafx:run
```

```powershell
# Terminal 2 — Oponente (Cliente)
$env:JAVA_TOOL_OPTIONS = "-Dchesslan.data.dir=$env:TEMP\chesslan-client"
mvn javafx:run
```

**Windows (CMD):**

```cmd
:: Terminal 1 — Anfitrião (Host)
set JAVA_TOOL_OPTIONS=-Dchesslan.data.dir=%TEMP%\chesslan-host
mvn javafx:run

:: Terminal 2 — Oponente (Cliente)
set JAVA_TOOL_OPTIONS=-Dchesslan.data.dir=%TEMP%\chesslan-client
mvn javafx:run
```

1. Na janela 1, cadastre um nome, clique em **Criar Partida** e depois em **Iniciar Sala e Aguardar Oponente**.
2. Na janela 2, cadastre outro nome, clique em **Encontrar Partida**, escolha a sala descoberta (ou conecte manualmente em `127.0.0.1` na porta `44555`).

---

### 3. Jogar entre dois computadores (LAN, Linux ↔ Windows e VPN)

O protocolo de rede do ChessLAN é multiplataforma — **um jogador no Linux pode jogar normalmente contra outro no Windows** (qualquer um dos dois pode atuar como Host ou Cliente).

1. **Conecte os dois computadores na mesma rede**:
   - **Mesma rede local (Wi-Fi / cabo)**: funciona entre Windows ↔ Windows, Linux ↔ Linux e Linux ↔ Windows.
   - **À distância via VPN virtual**:
     - **Windows ↔ Windows**: **Radmin VPN**, ZeroTier, Tailscale ou Hamachi.
     - **Linux ↔ Windows** (ou Linux ↔ Linux): use uma VPN virtual com cliente nativo para os dois sistemas, como **Tailscale** ou **ZeroTier** *(o Radmin VPN oficial não possui cliente nativo para Linux)*.
2. **Libere o firewall no computador Host**:
   - **TCP `44555`** (comunicação da partida — obrigatório; no Windows Defender Firewall, permita acesso em redes privadas/públicas quando solicitado).
   - **UDP `44556`** (descoberta automática na LAN — opcional).
3. **No Host**:
   - Vá em **Criar Partida**.
   - Se estiver usando VPN virtual, selecione o adaptador da VPN (ex.: **Radmin VPN**, **ZeroTier**, **Tailscale**) no seletor de interface de rede.
   - Clique em **Iniciar Sala** e copie o endereço exibido (ex.: `26.142.10.5:44555`).
4. **No Cliente**:
   - Vá em **Encontrar Partida**.
   - Se a sala aparecer na lista automática da LAN, dê duplo clique para entrar; caso esteja em VPN ou rede com broadcast bloqueado, informe o **IP** e a **Porta** na caixa **Conexão Direta** e clique em **Conectar Manualmente**.

---

## Como rodar os testes automatizados

- **Linux (Bash):**
  ```bash
  mvn test
  # ou fixando JDK 21:
  JAVA_HOME=/usr/lib/jvm/java-21-openjdk mvn test
  ```
- **Windows (PowerShell / CMD):**
  ```powershell
  mvn test
  ```

A suíte (JUnit 5 + Mockito) valida:
- Regras oficiais do xadrez, movimentos especiais, empates e geração PGN (`chesslib`)
- Máquina de estados da partida e proposta de empate
- Enquadramento e validação do protocolo TCP JSON (sem serialização nativa Java)
- Pareamento e partida completa em loopback TCP (`localhost`)
- Persistência idempotente em SQLite e replay offline
- Isolamento das camadas da Clean Architecture

Para o roteiro manual entre Windows e Linux com Radmin VPN, veja [docs/manual-cross-os-vpn-tests.md](docs/manual-cross-os-vpn-tests.md).

---

## Onde os dados locais são salvos

Os bancos SQLite, configurações e logs ficam sempre **fora** da pasta de instalação:

- **Linux (XDG Base Directory)**:
  - Banco de dados: `~/.local/share/chesslan/chesslan.db` (ou `$XDG_DATA_HOME/chesslan`)
  - Logs: `~/.local/state/chesslan/logs/` (ou `$XDG_STATE_HOME/chesslan/logs`)
- **Windows**:
  - Banco de dados e logs: `%LOCALAPPDATA%\ChessLAN\`

---

## Empacotamento instalável (`jpackage`)

Os scripts em `packaging/` geram um runtime reduzido com `jlink` e empacotam o aplicativo nativo com `jpackage` (necessário ter os módulos **OpenJFX 21 `jmods`** para o sistema de destino):

- **Linux** (`.deb`, `.rpm` ou `app-image`):
  ```bash
  PATH_TO_FX_JMODS=/caminho/para/javafx-jmods-21.0.2 ./packaging/linux/package-linux.sh app-image
  ```
- **Windows** (`.msi`, `.exe` ou `app-image` — executar no Windows):
  ```powershell
  $env:PATH_TO_FX_JMODS = "C:\caminho\para\javafx-jmods-21.0.2"
  .\packaging\windows\package-windows.ps1 -PackageType app-image
  ```

---

## Estrutura e Documentação Técnica

- **Arquitetura**: Clean Architecture em 4 camadas (`domain`, `application`, `infrastructure`, `presentation` com MVVM) e protocolo TCP autoritativo no host.
- **Documentação Spec Kit**:
  - Constituição do projeto: [.specify/memory/constitution.md](.specify/memory/constitution.md)
  - Especificação (Fase 1 MVP): [specs/001-chesslan-mvp/spec.md](specs/001-chesslan-mvp/spec.md)
  - Plano técnico e contratos: [specs/001-chesslan-mvp/plan.md](specs/001-chesslan-mvp/plan.md)
  - Guia rápido de validação: [specs/001-chesslan-mvp/quickstart.md](specs/001-chesslan-mvp/quickstart.md)

### Roadmap previsto
- **Fase 1 (MVP — atual)**: Partidas LAN/VPN, regras oficiais, empate mútuo, temas Claro/Escuro, histórico SQLite e replay offline.
- **Fase 2**: Relógio sincronizado (Bullet/Blitz/Rapid/Clássico), chat na partida, reconexão ativa, filtros avançados, importação/exportação PGN e estatísticas.
- **Fase 3**: IA local (Stockfish), temas de tabuleiro/peças, sons, convites, torneios locais e modo espectador.
- **Fase 4**: Perfis avançados, ranking local, banco de aberturas e análise pós-jogo.
