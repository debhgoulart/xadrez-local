---
name: "javafx-design-system"
description: "ChessLAN JavaFX 21 Design System: Light/Dark CSS tokens, FXML structure, responsive 8x8 board, click + drag-and-drop, and desktop accessibility."
---

# JavaFX Design System — ChessLAN

## Theme Tokens & Styling

- Use looked-up color tokens defined in `tokens-dark.css` (default) and `tokens-light.css`, paired with structural layout rules in `app.css`.
- Switch themes at runtime via `ThemeManager` without restarting the application.
- Never import web DOM/CSS frameworks or `WebView` for core UI screens.

## Board & Desktop UX Standards

- Minimum window size `1024x680`, resizable with responsive square aspect-ratio binding for `ChessBoardView`.
- Board states MUST clearly distinguish: selected square, legal empty destination dot, legal capture ring, last move (`from` + `to`), and king-in-check radial alert.
- Support both click-to-move and drag-and-drop with an overlay drag layer (`Pane`), plus toggleable `a-h` / `1-8` coordinates and automatic color orientation.
- Keep dialogs (promotion choice, resign confirmation, window-close confirmation) focused and non-intrusive.
