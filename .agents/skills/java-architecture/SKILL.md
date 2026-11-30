---
name: "java-architecture"
description: "Clean Architecture 4-layer boundaries, SOLID, MVVM, and manual dependency injection conventions for ChessLAN."
---

# Java Architecture — ChessLAN

## Layer Boundaries (NON-NEGOTIABLE)

1. **`com.chesslan.domain.*`** (Entities, Value Objects, Domain Rules Ports):
   - MUST NOT import `javafx.*`, `java.sql.*`, `java.net.*`, `com.github.bhlangonijr.*`, `com.fasterxml.jackson.*`, or outer layers.
2. **`com.chesslan.application.*`** (Ports & Use Cases):
   - Imports only `com.chesslan.domain.*`, JDK core (`java.util`, `java.time`, `java.nio.file`), and `org.slf4j.*`.
   - MUST NOT import `javafx.*` or `com.chesslan.infrastructure.*`.
3. **`com.chesslan.infrastructure.*`** (Adapters: ChessLib, TCP/UDP, SQLite, OS Paths):
   - Implements interfaces defined in `domain.rules` and `application.port`.
   - MUST NOT import `javafx.*` or `com.chesslan.presentation.*`.
4. **`com.chesslan.presentation.*`** (JavaFX Views, FXML Controllers, ViewModels under MVVM):
   - Communicates exclusively via `application.usecase.*` and `domain.model.*`.
   - MUST NOT import `java.sql.*`, `java.net.*`, or `com.chesslan.infrastructure.*`.
5. **`com.chesslan.app.*`** (Composition Root):
   - Single wiring point (`AppContext`) assembling infrastructure adapters, use cases, and presentation ViewModels.

## Threading & MVVM Rules

- Background network/DB tasks NEVER mutate JavaFX properties directly; wrap UI state updates with `Platform.runLater(...)`.
- Controllers stay thin: bind FXML controls to ViewModel properties/commands and forward user intents cleanly.
