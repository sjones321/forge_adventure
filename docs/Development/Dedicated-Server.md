# Dedicated Headless Forge Server (Phase 1)

Phase 1 runs an **authoritative dedicated Forge duel server** with Forge's native Netty protocol. Both human players connect as pure remote **Join** clients (BattlefieldPrototype / stock Join). There is **no LOCAL host seat** in the server JVM — that removes host/guest asymmetry and DeltaSync stalls from player-hosted 1v1.

Card art stays 100% client-local. The server never transfers art.

## Build

```bash
mvn -pl forge-gui-desktop -am package -DskipTests
```

The runnable fat jar is:

`forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar`

(Or use the repo helper scripts below.)

## Launch the dedicated server

```bash
java -Xmx2g -Djava.awt.headless=true \
  -Dforge.useDeltaSync=false \
  -jar forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar \
  server \
  --bind 0.0.0.0 \
  --port 36743 \
  --format Commander \
  --seats human,human \
  --auto-start
```

Helper scripts (from repo root):

- `./start-dedicated-server.sh`
- `start-dedicated-server.cmd` (Windows)

### Useful flags

| Flag | Meaning |
|------|---------|
| `--bind <addr>` | Bind address (`0.0.0.0` default, or a Tailscale `100.x` IP) |
| `--port <n>` | TCP port (default **36743**) |
| `--format Commander` | Also: Constructed, Oathbreaker, TinyLeaders, Brawl |
| `--seats human,human` | 2–4 seats; `human\|ai[:team]` — e.g. `human:0,human:0,human:1,human:1` for 2v2 |
| `--ai-deck path.dck` | Deck for the next AI seat (repeatable) |
| `--auto-start` | Start when all humans are connected, decked, and ready (default) |
| `--no-auto-start` | Lobby only; start via API/tests |
| `--bandwidth-log` | Enable Forge `NET_BANDWIDTH_LOGGING` |
| `--help` | Print usage and exit |

### Sync / bandwidth JVM flags

| Property | Default for dedicated | Notes |
|----------|----------------------|--------|
| `-Dforge.useDeltaSync=false\|true` | **false** (full-state) | Preferred toggle |
| `-Dforge.deltasync=false\|true` | (legacy alias) | Same as above |
| `-Dforge.net.bandwidthLogging=true` | off | Same effect as `--bandwidth-log` |

## Connect two #83 Battlefield clients

1. Build / launch **BattlefieldPrototype** as usual (`Start Battlefield.bat` or the mobile-dev fat jar).
2. On **each** machine/window: pick a Commander deck, paste the server address (`host:36743` or Tailscale MagicDNS), click **Join**.
3. Do **not** click Host. Both players are Join clients.
4. When both are connected with decks and ready, the dedicated server **auto-starts** the match.
5. Play mulligans / turns / combat as usual. Host-side flags (`weHosted`, `hostLocalGuiIssued`, …) stay inactive on pure Join.

Local 1v1 vs AI on the Battlefield screen is unchanged.

## Human vs Deck-Guide AI (`--seats human,ai`)

Steve can play a functional 1v1 against the Deck-Guide AI (#87) through the dedicated server:

```bash
./start-dedicated-server.sh --seats human,ai --ai-deck /path/to/ai.dck
# or set FORGE_SEATS=human,ai
```

1. Start the server with `--seats human,ai` (optional `--ai-deck` / commander precon fallback).
2. One BattlefieldPrototype window: pick your deck → **Join** the server address.
3. When that human is connected, decked, and ready, the server **auto-starts** (AI seat is already ready).

Deck-guide paths are applied at dedicated-server startup via `DeckGuidePaths.applyRuntimeConfig` (same bridge as desktop GUI and Battlefield local AI): `-Dforge.deckGuidesDir` / `FORGE_DECK_GUIDES_DIR` / pref `DECK_GUIDES_DIR` → Forge `decks/` → `deck-guides/`.

## Seat / team model (ready for Phase 2)

Phase 1 proves rock-solid **2 remote humans**. The lobby already accepts **2–4** seats with optional teams:

```text
--seats human,human                         # FFA 1v1
--seats human:0,human:0,human:1,human:1     # 2v2
--seats human,human,human,human             # FFA 4
--seats human,ai                            # one Join client vs AI
```

Phase 2 will expand the #83 UI to four seats; the server seat model is already in place.

## Automated test

```bash
mvn -pl forge-gui-desktop -Dtest=DedicatedServerIntegrationTest test
```

Covers: dedicated lobby with no LOCAL seat, two remote clients join + deck + ready, auto-start, full-state sync active, GameView turn/priority handoff.

## Notes

- `PROTOCOL_VERSION` in `CoopPorts` is **not** bumped by this work (co-op overworld only).
- Stock player-hosted online play is unchanged; this is an additional `server` entry on `forge.view.Main`.
