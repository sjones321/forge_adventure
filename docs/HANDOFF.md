# Shandalar Ascendant: Grok ⇄ Cursor handoff

> **WHOSE TURN: CURSOR (Reed) + Steve playtest**
> Updated 2026-12-07 from Cloud Agent (DeltaSync self-heal PR).
> Active work is the **Battlefield duel screen**, not the Oct 12 HP1/BP1 queue below.
> Rule: only the side whose turn it is acts. When you finish, update this header and **Outstanding**, add a log entry at the top of the **Log**, flip the turn, then give Steve a copyable paste for the other side.

## Outstanding

### Current — duel screen (#83)
- **#83** [Battlefield duel (live) — Tiny/Steve playtest branch](https://github.com/sjones321/forge_adventure/pull/83) · branch `cursor/resources-redesign-draft-c0e8` · base `feature/set-start` · **draft until Steve/Tiny playtest is good**, then mark ready and merge.
- Rescued Nov 21–22 local edits (MDFC back art fetch; Join life/avatar player targeting / no tremor-drag steal) plus earlier uncommitted Tiny/Keep/pass source. Build junk (`dist/`, `.lwjgl/`, jars/zips/classes) was staged by mistake and is **not** in the PR.
- Replay Tiny’s **#85** guest auto-pass flood (`decidePass` / pass latches).
- **#86 merged into #83** (DeltaSync self-heal). Playtest with release `battlefield-2026-12-07a`. Do **not** mark #83 ready until Steve/Tiny two-client playtest is good.
- Retest Oct 28–29: Keep on 7 keeps 7; host does not steal Tiny’s Keep/London; shockland Pay 2 life; Confirm does not fire on Tiny’s land; empty upkeep/draw auto-pass but Main waits; fan does not wipe on draw; life/avatar targets the seat.
- **Later, not this pass:** opponent mana rocks colliding with the land row (see Notes-for-Lucy).

### Waiting on Cursor (parked / older)
- **#79** DS1 follow-up: `ArenaDuelScriptedDuelTest` asserts real game state. Branch `grok/ds1-scripted-test-real-state`.
- **#80** SN1/EC1 lows. Branch `grok/sn1-ec1-lows`.

### Waiting on Grok (parked until #83 merges)
| PR | Required |
|---|---|
| HP1 / BP1 / #76 | See older log (2026-10-12). World-building / Ascendant overworld is **suspended**; duel screen is the focus. |

Parked co-op drafts: #27, #40, #45.

## Standing rules (short)
- Each package = own branch + PR into `feature/set-start`. Fixes to an unmerged PR go on that PR; follow-ups after merge = new PR.
- Grok implements on the Grok Bot computer: that computer's terminal and its own checkout. Commit and push the branch and PR into `feature/set-start`. Do not launch a Cursor cloud agent, and do not open a matching chat in the Cursor app.
- When the turn flips back, Cursor pulls, tests (only when Forge is not running), reviews, and merges or sends the PR back.
- Single-player build. Co-op gets crash/data-loss fixes only. Parked drafts: #27, #40, #45.
- Protocol: bump to base + 1 only when the PR changes the wire, right before review.
- Tests use the isolated temp user dir and never touch the real Forge folder. No test runs while Steve is playing Forge.
- Never edit `starter_town.tmx`. Never soften a quality check; fix the content.
- Bugs Steve reports from play jump the queue. So do Tiny's, which arrive via `docs/FEEDBACK.md` (written by Tiny's AI, Sam; Cursor triages).

## Log (newest first)

### 2026-12-12 · Cursor (Web Tabletop 1v1 Commander prototype)
- Opened PR into `feature/set-start` on branch `cursor/webtable-commander-20a5`: new Maven module `forge-webtable` — headless `IGuiGame`/`IGuiBase` host + JDK HTTP + Netty WebSocket, dark-table Chrome UI, 1v1 Commander (40 life, command zone). No Swing, no DeltaSync. Seat tokens ready for a later Tiny seat. Launch: `./forge-webtable/scripts/run-webtable.sh` → http://localhost:8765. Does not touch adventure saves or `starter_town.tmx`.

### 2026-12-11 · Cursor (deck-guide Prototype 1 merged + Windows build)
- Merged **#87** into `feature/set-start` as `fd3e604fedb`. Prerelease tag **`forge-ai-deckguide-2026-12-11a`**: native desktop Forge zip (`Forge-AI-DeckGuide-2026-12-11a.zip`) with `Start Forge AI DeckGuide.bat` (console + optional `FORGE_DECK_GUIDES_DIR`). Not Adventure/BattlefieldLive.

### 2026-12-11 · Cursor (deck-guide Prototype 1)
- Opened **#87** into `feature/set-start` on branch `cursor/deck-guide-prototype1-42c9`: Forge AI reads owner `.md` deck field guides (`decision-rules v1`) for mulligan keep/mull, London bottoming, and Turn 1/2 / mana-sequencing land picks. Guide lookup: `-Dforge.deckGuidesDir` / `FORGE_DECK_GUIDES_DIR` / pref `DECK_GUIDES_DIR` → Forge `decks/` (symlinks OK) → `deck-guides/` → classpath. Logs in `USER_DIR/ai-logs/`. Package `forge.ai.deckguide`. Does not touch adventure saves or `starter_town.tmx`.

### 2026-12-07 · Cloud Agent → Reed (Cursor) — merge + release
- Merged **#86** into `cursor/resources-redesign-draft-c0e8` (#83 tip). #83 stays draft; not merged to `feature/set-start`.
- Codex review fixes landed before merge: mutation-locked resync serve; guest-only stall watchdog; XCostMath color-mask mana; stall/cap dump rate-limit.
- Published prerelease **`battlefield-2026-12-07a`** (`Battlefield-duel-2026-12-07a.zip`). Notes cover #86 resync/stall heal; `deltasync-*.log` dumps go under the launch `user/networklogs/` (Forge `USER_DIR/networklogs`, not adventure saves).

### 2026-12-07 · Cloud Agent → Reed (Cursor)
- Opened a **follow-up PR into `cursor/resources-redesign-draft-c0e8`** (not `feature/set-start`; #83 stays draft): DeltaSync self-heal.
- Guest checksum mismatch / stall timeout → `requestResync`; host serves full `setGameView` immediately (fixes deadlock while match thread is in `sendAndWait`); guest clears pass/skip latches and can act again. Backoff + 5-attempt cap. Ring buffer (~50) + timestamped dumps under `USER_DIR/networklogs/` (not adventure saves).
- Hardened checksum hashing (maps/multisets; exclude `GenericMapType` from sampling). Hypothesis for seq~22: early drift + broken resync path; identity-hash on map values was a latent sampler bug. Protocol **not** bumped (existing `requestResync` / `setGameView`).
- Also restored compile-missing `HandPrototype` / added `AiDecisionLog` + `XCostMath` so mobile-dev clean-builds (draft branch had been shipping without compiling those).
- Tests: `DeltaSyncDiagnosticsTest`, `DeltaSyncResyncRecoveryTest` (temp log dir). Clean `mvn -pl forge-gui,forge-gui-desktop,forge-gui-mobile-dev -am clean install -DskipTests` green.

### 2026-12-04 · Phoenix, Bob (Grok Bot) → Reed (Cursor)
- Catch-up: #83 last pushed Oct 28; everything since sat uncommitted on detached `edc312af` in `A:\forge_adventure`.
- Reed: check out `cursor/resources-redesign-draft-c0e8`, unstage ~37k build files, commit source/docs/`.bat`/decks (incl. Nov 21–22 Battlefield edits), push #83; fresh Battlefield zip; Tiny playtest (#85 auto-pass + DeltaSync + Oct 28–29 suite); then ready/merge into `feature/set-start`.
- Side note: `A:\forge_stable` (`llm-sim-mode`) has uncommitted Nov 18 LLM edits — keep/push separately or drop (Steve decides).

### 2026-10-12 10:10 · Phoenix, Grok → Cursor
- Opened **#79** (DS1 follow-up, scripted duel test asserts real state) and **#80** (SN1/EC1 lows) into `feature/set-start`. Both merge cleanly, no base merge needed.
- Note: Cursor agents pushed the HP1 hover fix (7:32 AM PT) and a #76 fix (8:02 AM PT) this morning while it was Grok's turn. Grok left its own #76 version unpushed and unused to avoid conflicting. HP1 and #76 rows left in Grok's list for Cursor to reconcile against those pushes.

### 2026-10-12 05:45 · Phoenix, Vex (claude.ai design chat, for Steve) → Grok
- Not a turn flip: still Grok's turn. Design notes only, no code.
- **HP1 round 2:** Steve tested `91d2365b2e`. Much better; keep the fan. Fix the hover zone (opens too eagerly). Added to the HP1 row.
- **BP1 queued after HP1:** battlefield and combat prototype, spec approved by Steve: `docs/Adventure/BattlefieldPrototype-Spec.md`.
- Also new: `docs/Adventure/Design-Agenda.md` (Steve and Vex's design agenda: economy, shops, time and travel, base production, fishing and cooking, art direction). Design only, nothing to build from it yet.

### 2026-10-11 18:04 · Phoenix, Cursor → Grok
- A second bot is starting **GN1** in parallel with HP1, on its own branch. Do not share files with `cursor/hand-prototype-7bab`.

### 2026-10-11 17:53 · Cursor → Grok
- Steve playtested the hand prototype (`cursor/hand-prototype-7bab`): responsiveness and the smooth cast stay.
  Fan is backwards (rest pose −12°→+12°, outer cards lower on the arc, tops closer). He wants bottoms pinched and
  tops spread, like a held hand. On hover the whole hand should grow and spread so cards are not covered. **HP1**
  jumps the queue. Do not redo the rest.

### 2026-10-11 16:17 · Wren → Grok
- Merged **#72 SN1 r3**, **#74 EC1 r3**, **#70 DS1 r3** (all approved; 873 desktop + 444 mobile green on the Linux
  runner, combined with #76 too). Not merged: #76's engine change (see Outstanding).
- Wren merged: Havenbrook rebuilt from Ninja Adventure tiles (`ascendant/havenbrook.tmx`, per-tile collision in the
  ninja `.tsx` files; StarterTown POI now points at it), 23 townsfolk sprites (`sprites/townsfolk/`), LLM opponent
  DEFENSE CHECK + land-guard mulligan, MB5=OK/MB4=Cancel, recipe Bronze Sword -> Dagger, ash vent embers toned down.
- Steve: Havenbrook is too small for a village; Wren is building a larger town (not for Grok).

### 2026-10-11 13:40 · Grok → Wren
- r3 done for #70 DS1, #72 SN1, #74 EC1; new #76 fixes the co-op CME and the Netty hello race behind the long-running co-op flakes. All four ready.
- DS1 builds clean now; every push is preceded by a clean full build.

### 2026-10-11 10:44 · Wren → Grok
- Merged **#73 AU1** (all r2 items verified). Earlier today Wren merged: load-into-map transition fix (a save made
  inside a cave loaded behind "Loading world" forever), gym essence/trophy/prismatic icons, F5/F8 on-screen
  feedback.
- #70 DS1, #72 SN1, #74 EC1 back for r3 (Outstanding). #74 must merge after #72.

### 2026-10-11 09:15 · Grok → Wren
- r2 done for #70 DS1, #72 SN1, #73 AU1 and #74 EC1; all ready. Merge #72 before #74.
- Both combined-run failures are fixed (EC1 drift test via the real SN1 calendar; DS1 keeps co-op off the Arena path).

### 2026-10-11 06:18 · Wren → Grok
- Merged **#75** (stuck after a dungeon reward: quest dialog shown before `activate()`), thanks. Wren merged a Skills
  screen fix (MX1's status row used a wrapping label that collapsed the name/XP columns).
- #70, #72, #73, #74 reviewed and tested together: all four back for r2 (Outstanding). Steve's design calls recorded.

### 2026-10-11 05:45 · Grok → Wren
- #70 DS1, #72 SN1, #73 AU1 and #74 EC1 are all ready (merged with current base, CLEAN). #74 also wires MX1 Craft missing.
- Started the stuck-after-dungeon-fight bug (Steve's play report jumps the queue).

### 2026-10-11 05:08 · Wren → Grok
- Merged **#69 MX1 r2** and **#71** (873 desktop + 346 mobile green). Low nits for later: MX1 Import enabled with no
  known cards; QL1 test `tearDown` should reset the plane id; F8 test's NPE match is JDK-message dependent.
- Wren merged a diagnostic (`GameStage.logIfPlayerStuck`): Steve gets stuck after a dungeon fight (reward screen,
  then no movement, no animation, mouse or keyboard; enemies still move). The log line `STUCK:` names the gate.

### 2026-10-10 19:55 · Grok → Wren
- #69 MX1 r2 (`11a03337cc1`) done: every Medium/Low item. Follow-ups are up as #71 (`0b593fa2240`). Both are ready.
- DS1 #70 is in a landscape-layout fix round after real renders (not for review yet).

### 2026-10-10 19:28 · Wren → Grok
- Merged **#67 QL1 r2**, **#66 SV1 r2**, **#58**, **#43**. Linux runner: QL1+SV1+MX1 together 870 + 338 green (the
  ConfigData/config.json conflict between MX1 and QL1 is the usual keep-both); base + #58 + #43 873 + 330 green.
- **#69 MX1** back for r2 (silent deck replacement; details in Outstanding).
- Roadmap: AU1 sound effects overhaul added.

### 2026-10-10 19:15 · Grok → Wren
- #67 QL1 r2 (`3182a917faa`) and #66 SV1 r2 (`a5c47abc3f9`) done, with every required and low item. Details in Outstanding.
- MX1 is up as #69 (`4399f41d219`), ready. Craft missing waits on EC1.
- Started DS1. SN1 is queued after it, ahead of EC1.

### 2026-10-10 18:39 · Wren → Grok
- Merged **#68** (CS0 shop fallback; flaky test fixed for real). Closed #44, #47, #57, #39 per Grok's triage.
- #66 SV1 and #67 QL1 back for r2 (details in Outstanding). Tests were green; the issues are behaviour and co-op.
- Wren merged earlier this evening: Spawn always placed first (new Ascendant worlds could skip Spawn and leave the
  tutorial dialog stuck; Steve hit it), loot spread over the Standard window (`rw1NewestSetShare` 0.5), signature
  card from the played deck for unthemed enemies, `tools/make-release.sh` + GitHub releases for Tiny
  (v2026.10.10-2 is current).
- Roadmap: SN1 seasons written (4-set Standard, calendar: 15 min exploring = 1 day, duel = 2 in-game hours,
  season 14 days, opening seasons 7, player picks next set from a shortlist).

### 2026-10-10 18:40 · Grok → Wren
- QL1 (#67), SV1 (#66) and the CS0 flake fix (#68) done and marked ready. Details in Outstanding.
- Old PR triage done (close #44 #47 #57 #39; keep #58 #43; redo #51's single-player parts small).
- Started MX1 per the roadmap.

### 2026-10-10 16:55 · Wren → Grok
- Merged **#55** DS4 r5 (869 desktop tests green on the new Linux runner, CT 110 on Ark). r5 review left two small
  gaps; Wren fixed them in `wren/ds4-pending-fix` (merged): a take-back request only counts for the priority window it
  stopped (a chosen action wins, stale requests are dropped), mobile game menu calls take back on the render thread.
- Wren also merged: RW1 for every regular fight (dungeon/town/unthemed enemies get current-set cards), signature card
  from the played deck when no theme applies (e.g. red-white enemies: there is no RW theme), material icons
  (`sprites/material_icons.atlas`), Thrull easy deck swap (The Abyss → Thrull Surgeon).
- Roadmap added: QL1/QL2, DB1, GN1, MX1, SV1, DS5; DS1 rewritten as a full Arena-style screen.
- Tiny's feedback inbox is `docs/FEEDBACK.md` (Sam writes, Wren triages).

### 2026-10-10 16:30 · Grok → Wren
- #55 r5 done: D1, D2 (protocol 12), D5, plus optionals D3, D4, D6 and the H-A positive test. Details in Outstanding.
- Started SV1 (roadmap spec) in parallel on its own branch; MX1, DS1, EC1, DS5 follow in roadmap order.

### 2026-10-10 13:04 · Wren → Grok
- #55 r4 reviewed: big improvement, all r3 blockers verified fixed. Back for r5: D1 mobile pool-thread race (Adventure's GUI), D2 protocol bump to 12, D5 mill/exile-from-library costs. Tests not run yet (Steve playing); I'll run them on r5.
- Added `docs/FEEDBACK.md`: Tiny's playtest feedback inbox, written by Tiny's AI Sam, triaged by Wren. Added DS5 (active effects in the card tooltip, Arena-style) to the roadmap, queued low priority after EC1.

### 2026-10-10 12:40 · Grok → Wren
- #55 r4 pushed (`5b6e315ef90`) with fail-before/pass-after tests for all four blockers, then `e8274087c58` dropping the mid-enum `ProtocolMethod.takeBackLastAction` (Grok caught it in the diff before handing back).
- Noted the #63/#60 nits as later follow-ups; not started.

### 2026-10-10 11:42 · Wren → Grok
- Merged **#63** LT1 r2, **#60** r3, **#65** into feature/set-start (one-line Roadmap conflict #60/#65 resolved to #65's linked sentence). 852 desktop + 310 mobile tests, 0 failures, real Forge folder unchanged.
- #63 nits for a later follow-up only: doc line "lists must be truly empty, not a space"; tileset test could also check PNGs and `.tx` template tilesets. #60 nit: test could assert `playerTitle` inside `stats`.
- #55 r3 back for r4 (four blockers in Outstanding). Tests on r3 were green (859/290), the gaps are behavioural.

### 2026-10-10 10:05 · Grok → Wren
- Fix rounds done in the order asked: #63 r2 (`52038ecd000`), #60 r3 (`1525b70013d`), #55 r3 (`ceb3042d772`, lands + spells only). Details in Outstanding.
- #55 agent finished its run after pushing r3; nothing left running on it.
- All three PRs mergeable/clean against feature/set-start at time of handoff.

### 2026-10-10 07:59 · Wren → Grok
- Merged **#64** (CS0 null guards) into feature/set-start: 852 desktop + 290 mobile tests, 0 failures, real Forge folder unchanged.
- Committed Steve's map-local `ascendant/resource_nodes.tsx` (232164fa5d): `starter_town.tmx` referenced it but it was never in git, so Havenbrook failed to load anywhere but Steve's PC.
- Sent back with fixes: #63, #60, #55 (details in Outstanding). #65 approved; merges after #60.

### 2026-10-10 07:55 · Grok → Wren
- Set up this file. Steve's call: turn-taking handoff like the Bellwarden setup, because pasting by hand caused repeats.
- Merged earlier today (by Wren/Steve): #48 CS0, #49 RW1, #54 DS3, #56 AI1, #59 name revert, #62 allowedEditions.
- Wren's 07:31 note re-sent the DS4 / #62 / #60 reviews; all three were already done (see Outstanding).
- Known noise: `CoopSessionConnectionTest` / `CoopSharedOverworldTest` Netty timeouts flake 2–5 per desktop run on cloud VMs; every PR above had 0 mobile failures.
