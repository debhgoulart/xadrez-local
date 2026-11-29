# Quickstart & Validation Guide: ChessLAN — Fase 1 (MVP)

**Feature**: `001-chesslan-mvp` | **Date**: 2026-11-29

Este guia define os cenários verificáveis para validar a Fase 1 (MVP) após a implementação.

---

## 1. Pré-requisitos do Ambiente

- **Java 21 LTS** (`java -version` apontando para JDK 21)
- **Apache Maven 3.10+**
- **Ambiente gráfico** (X11/Wayland no Linux ou Desktop Windows) para execução da UI JavaFX
- Para testes reais em rede entre máquinas: 2 computadores na mesma LAN **ou** conectados via **Radmin VPN** (ou VPN virtual equivalente) com porta TCP configurada (`44555` padrão) liberada no firewall.

---

## 2. Validação Automatizada (Suite Completa)

Executar na raiz do repositório após o build:

```bash
mvn test
```

Cobertura esperada de validação automatizada:
- Regras oficiais via `ChessEnginePort` (`chesslib`): movimentos legais/ilegais, roque, *en passant*, promoção, xeque, mate, afogamento, material insuficiente, repetição tríplice, 50 lances e geração PGN.
- Codec/Validador de protocolo TCP JSON: enquadramento, rejeição de frames `> 64 KiB`, versão inválida, lance fora de turno e concorrência.
- Integração TCP loopback (`localhost`): criação de partida, pareamento, rejeição de 3º jogador, fluxo de movimentos, proposta de empate (aceita/recusada), abandono e timeout de desconexão.
- Persistência SQLite: migração `V1__init.sql`, gravação idempotente (`match_id` duplicado não cria duplicata), regra de `0 lances` não gravados e leitura offline.

---

## 3. Validação Local com Duas Instâncias (Mesma Máquina)

Executar duas instâncias com diretórios de dados isolados para simular dois computadores independentes:

```bash
# Terminal 1 (Host)
mvn javafx:run -Dchesslan.data.dir=/tmp/chesslan-host

# Terminal 2 (Cliente)
mvn javafx:run -Dchesslan.data.dir=/tmp/chesslan-client
```

### Checklist End-to-End Local
1. **Onboarding e Tema (`SC-006`)**: Informar nomes distintos em cada instância; alternar Tema Claro/Escuro em Configurações na instância 2 e confirmar aplicação imediata e persistência após reiniciar.
2. **Criação e Descoberta (`SC-001`)**: Instância 1 cria partida ("Teste MVP", cor Aleatória); Instância 2 abre "Encontrar Partida" e vê a sala listada (ou conecta manualmente em `127.0.0.1:44555`).
3. **Tabuleiro e Regras (`SC-002`, `SC-003`)**: Jogar lances por clique e por arrastar/soltar, testar promoção de peão e roque; tentar mover peça fora de turno (deve ser bloqueado).
4. **Proposta de Empate (`FR-021`)**: Testar proposta recusada (jogo continua) e posteriormente encerrar uma partida por acordo mútuo ou xeque-mate/abandono.
5. **Persistência Idempotente e Offline (`SC-004`, `SC-005`)**: Fechar as duas instâncias, reabrir em modo offline (sem rede/sem sala ativa), abrir **Histórico de Partidas** em ambos e reproduzir todos os lances passo a passo.

---

## 4. Validação Real Cross-OS e Radmin VPN (`Windows ↔ Linux`)

1. Instalar ou executar o pacote gerado via `jpackage` em uma máquina **Linux** e outra **Windows** conectadas ao mesmo grupo **Radmin VPN** (ou rede LAN local).
2. No Host, selecionar a interface **Radmin VPN** na tela *Criar Partida* e confirmar que o IP virtual (`26.x.x.x`) e a porta (`44555`) aparecem no painel de espera.
3. No Cliente, usar a conexão manual (`26.x.x.x:44555`) caso o broadcast UDP não apareça na lista automática.
4. Concluir uma partida inteira, desconectar da VPN e validar que o histórico e o replay funcionam integralmente offline em ambos os sistemas operacionais e que os dados foram gravados em:
   - Linux: `~/.local/share/chesslan/` e `~/.config/chesslan/`
   - Windows: `%LOCALAPPDATA%\ChessLAN\` e `%APPDATA%\ChessLAN\`
