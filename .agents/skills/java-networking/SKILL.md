---
name: "java-networking"
description: "TCP framing, versioned JSON protocol, UDP LAN discovery, virtual LAN VPN adapter handling (Radmin VPN, ZeroTier, Hamachi, Tailscale), and concurrency control."
---

# Java Networking — ChessLAN

## Protocol & Security Rules

- NEVER use `ObjectInputStream` / `ObjectOutputStream` or Java `Serializable` over sockets.
- Frame TCP messages with a **4-byte big-endian length prefix** followed by UTF-8 JSON (`MessageEnvelope` with `protocolVersion = 1`).
- Reject any frame with length `<= 0` or `> 65_536` bytes (`MAX_FRAME_BYTES`) BEFORE allocating or parsing.
- Validate `protocolVersion`, `type`, sender role (`HOST`/`CLIENT`), `matchId`, and `expectedPly` on every incoming message.

## Authoritative Host & Concurrency

- Host binds TCP `ServerSocket` on `0.0.0.0:<port>` (`SO_REUSEADDR = true`) so connections succeed over both physical LAN and virtual VPN adapters (Radmin VPN `26.x.x.x`, ZeroTier, Hamachi, Tailscale).
- Serialize all state mutations (`MOVE_REQUEST`, `DRAW_OFFER`, `DRAW_RESPONSE`, `RESIGN`, timeout) through a single-threaded session executor per match.
- Allow at most ONE active client per match; reject additional connections with `JOIN_REJECTED (ROOM_FULL)` and close immediately.

## Discovery & Heartbeat

- UDP discovery runs on port `44556`: host broadcasts every `2_000 ms` to directed subnet broadcast addresses while `WAITING_FOR_PLAYER`; client expires stale lobbies after `6_000 ms`.
- Manual `IP:Port` TCP connection MUST work independently of UDP discovery.
- Heartbeat sends `PING` every `5_000 ms`; `INACTIVITY_TIMEOUT_MS = 15_000` triggers clean socket shutdown and `DISCONNECT_TIMEOUT`.
