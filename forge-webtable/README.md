# Forge Web Tabletop

Headless 1v1 Commander browser tabletop on Forge's rules engine (`forge-game` + `forge-ai`).
No Swing UI. No DeltaSync / two-client networking — one JVM host, thin Chrome clients over WebSocket.

## Launch

From the repo root:

```bash
./forge-webtable/scripts/run-webtable.sh
```

Or:

```bash
mvn -pl forge-webtable -am package -DskipTests
java -Djava.awt.headless=true -Dforge.webtable.assetsDir="$PWD/forge-gui" \
  -jar forge-webtable/target/forge-webtable-*-SNAPSHOT.jar --port 8765 --ws-port 8766
```

Open **http://localhost:8765** in Chrome.

- `--port` / `FORGE_WEBTABLE_PORT` — HTTP UI (default `8765`)
- `--ws-port` / `FORGE_WEBTABLE_WS_PORT` — WebSocket (default `8766`)
- Decks: `USER_DIR/decks/commander/*.dck` (sample adventure starter Commander decks are copied if empty)

## Architecture

| Piece | Role |
|---|---|
| `WebTableGuiBase` | Headless `IGuiBase` (no Swing) |
| `WebTableGuiGame` | `AbstractGuiGame` + prompt bridge |
| `PromptBridge` | Blocking `IGuiGame` prompts ↔ JSON |
| `WebTableSession` | Seat tokens + match lifecycle |
| `WebTableHttpServer` | Static UI + lobby REST + card art |
| `WebTableWsServer` | Netty WebSocket state / actions |

Seat routing is by token so a second human seat (Tiny over Tailscale) and 4-seat 2v2 can extend the same host.
