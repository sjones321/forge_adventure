---
name: "Brawl - Talrand"
format: "HistoricBrawl"
commander: "Talrand, Sky Summoner"
colors: [U]
role: "control"
engine: ""
power_tier: "unproven"
power_tier_note: "No games logged yet. The list is 102 cards as pasted (commander plus 101); Brawl is 100, so two cards must go. Suggested cuts: Frogify and Quick Study (pending Steve's answer)."
record_w: 0
record_l: 0
games_logged: 0
deck_size: 102
lands: 33
land_drops: 33
creatures: 20
avg_mv_nonland: 2.72
last_updated: "2026-12-06"
list_source: "pasted Arena export (2026-12-06)"
status: "active"
guide: "full"
tags: [mtga, deck, brawl]
archetype: "mono-blue spellslinger (Drake tokens)"
---

# Brawl - Talrand (Talrand, Sky Summoner)

> One source of truth for this deck. The dashboard and Obsidian read this file. Sync rewrites only the
> `auto:` blocks (decklist, mana, roles) when the Arena list changes, and adds a change-log entry. Everything
> else is hand-written and is never touched by sync.

## At a glance

- **Plan:** Mono-blue spellslinger tempo. Talrand, Sky Summoner makes a 2/2 flying Drake every time you cast an instant or sorcery. 37 cards in the list are instants or sorceries (cheap card draw, counters, bounce and removal), so each turn you cast two or three of them, hold up counters on the opponent's turn, and build a sky full of Drakes. Lords (Windstorm Drake, Favorable Winds, Cynette, Patchwork Banner naming Drake) and cost reducers (Sapphire Medallion, Geist of Saint Thalia, Mocking Sprite, Warden of Evos Isle) make it faster.
- **Commander:** Talrand, Sky Summoner, {2}{U}{U}, a 2/2. Whenever you cast an instant or sorcery spell, create a 2/2 blue Drake with flying. Each time he is recast from the command zone he costs {2} more.
- **Speed (expectation until Field Guide games are logged):** Talrand on turn 4 (turn 3 with Arcane Signet or Mind Stone on turn 2). A first Drake or two by turn 4, a flying team and the first real attack by turns 6 to 8. This is not a fast deck; the early turns are for card selection, reducers and holding counters.
- **Tier:** unproven. No games logged yet.
- **Biggest weaknesses:** a deck that does very little until it has mana and Talrand; sweepers and edict effects that hit the Drakes; Talrand getting removed at sorcery speed while you are tapped out; hexproof, ward and graveyard decks (no hate and few answers to indestructible threats); decking yourself with Mr. Spock and draw spells.
- **List status:** this is 102 cards as pasted (commander plus 101). Brawl is 100, so two cards must go. The pending suggestion is **Frogify** and **Quick Study**; Steve has not answered yet. Nothing in this guide depends on those two. Commit // Memory is not on Arena and is not in the list.

## How Talrand works (verified oracle text, Scryfall)

> Whenever you cast an instant or sorcery spell, create a 2/2 blue Drake creature token with flying.

What that means in practice:

- **The Drake comes when you cast the spell, before it resolves.** A counterspell on your spell does not stop the Drake. Casting your own counterspell is also a Drake.
- **Only instants and sorceries count.** Creatures, artifacts, enchantments and equipment do not. Neither do abilities: Otawara's channel, Mind Stone's sacrifice, Wizard Class levels, Fountainport and equip never make a Drake. Three Steps Ahead is an instant, so it does; its copy mode copies a creature or artifact, not a spell.
- **Casting from foretell or flashback counts.** Behold the Multiverse and Ravenform can be foretold for {2} (not a cast, no Drake) and cast later for less, and each Think Twice flashback is another cast.
- **The Drake is a creature token with summoning sickness.** It cannot attack the turn it is made. Cast your instants on the opponent's turn (end step is best) so the Drakes can attack on your turn and can block on theirs. Lightning Greaves and Swiftfoot Boots give haste to one creature, including a fresh Drake.
- **Drake is a creature type.** Patchwork Banner naming Drake gives +1/+1 to every Drake token, to Thunder Drake and to Windstorm Drake.
- **Talrand is a 2/2 for four.** He is the engine, not the finisher. If he dies or is exiled you can pay the commander tax and recast him, but each recast costs {2} more. Keep him alive when you can; the Drakes and the lords win the game even without him.
- **Cost reducers only remove the generic part of a cost** (the number in the cost, not the colored symbols). {U} spells and Counterspell ({U}{U}) cannot go lower. A {1}{U} spell becomes {U} with one reducer, and a second reducer does nothing for it. The reducers are best on {2}{U}, {3}{U} and bigger spells (see the cost table below).

**Effective cost with reducers** (reducers apply when the spell's type matches: Sapphire Medallion all blue spells; Geist of Saint Thalia noncreature spells; Mocking Sprite instants and sorceries; Warden of Evos Isle creature spells with flying):

| Generic part of cost | Examples | One reducer | Two reducers | Three reducers |
|---|---|---|---|---|
| 0 | Counterspell, Opt, Consider, Brainstorm, Ponder, Pongify, Swan Song | no change | no change | no change |
| 1 | Mana Leak, Essence Scatter, Negate, Don't Make a Sound, Deduce, Deliberate, Think Twice, Geistwave, Banishing Betrayal, Resculpt, Chart a Course, Accumulate Wisdom, Curate, Refute, Cryptic Command | only the colored mana is left ({U}, {U}{U}, {U}{U}{U}) | same | same |
| 2 | Quick Study, Thirst for Discovery, Stock Up, Brainsurge, Ravenform, Repulse, Faebloom Trick, Anthropological Mission | {1}{U} | {U} | {U} |
| 3 | Behold the Multiverse, Tamiyo's Epiphany, Aetherize, Patchwork Banner ({3}), creatures such as Thunder Drake, Clinquant Skymage and Cynette | {2}{U} | {1}{U} | {U} |

Example: with Sapphire Medallion, Geist and Mocking Sprite all in play, Behold the Multiverse costs {U} for a Drake, scry 2 and two cards.

## Game plan and win conditions

1. **Turn 1:** Island. Cast a 1-mana flash flier (Spectral Sailor or Illvoi Galeblade) at the opponent's end step, or Ponder, Opt or Consider if you want a land. Do not tap out on your own turn without a reason.
2. **Turn 2:** the best of Geist of Saint Thalia, Mischievous Mystic, Buzz Bots, Arcane Signet or Mind Stone (a rock on turn 2 means Talrand on turn 3), or hold up Counterspell, Mana Leak, Essence Scatter or Don't Make a Sound.
3. **Turn 3:** a rock if you did not play one, Mocking Sprite, Aven Wind Mage, Cloudkin Seer, Patchwork Banner (name Drake), or Anthropological Mission. Keep counter mana up when you have nothing proactive.
4. **Turn 4:** Talrand when the way is clear (see the deploy rules), with Swiftfoot Boots or a counter available to protect him. From here, cast every spare instant at the opponent's end step.
5. **Turns 5 to 6:** lords, bigger fliers and card engines (Windstorm Drake, Cynette, Clinquant Skymage, Ravenhill Flock). Use cost reducers to cast two or three spells per turn.
6. **Turn 7 and later:** swing with the fliers when they cannot be blocked or when the lords make them lethal. Keep a counter up for a sweeper.

**Win conditions:**

- **A wide team of Drakes with lords.** Each Drake is 2/2 flying. With Favorable Winds, Cynette and Patchwork Banner it is 5/5, and Windstorm Drake makes it a 6/5 flier. Ten of those is lethal quickly.
- **A few large fliers** (Curator of Destinies 5/5, Stockman 3/4, Windreader Sphinx 3/7, Sphinx of False Conclusions 4/2) that grow with draw payoffs (Clinquant Skymage, Ravenhill Flock, Wizard Class level 3, Proft's Eidetic Memory).
- **Aven Wind Mage and Thunder Drake** when you cast many spells in one turn (each spell is +1/+1 on Aven Wind Mage until end of turn; the second spell each turn is a counter on Thunder Drake).
- **Control the game with counters and bounce** while Drakes accumulate; you are not trying to race, you are trying to be the only player who casts their good spells.

## Turn-by-turn plan

| Phase | What to do | Good plays |
|---|---|---|
| Turn 1 | Land, then a one-mana play. Flash creatures go at the opponent's end step | Illvoi Galeblade, Spectral Sailor, Ponder, Opt, Consider, Wizard Class. Play Rivendell tapped now if you have nothing to cast |
| Turn 2 | Build the engine or hold up a counter | Geist of Saint Thalia, Mischievous Mystic, Buzz Bots, Arcane Signet, Mind Stone, Favorable Winds, Counterspell or Mana Leak up |
| Turn 3 | A rock or reducer, then a creature | Mocking Sprite, Aven Wind Mage, Cloudkin Seer, Patchwork Banner, Sapphire Medallion, Anthropological Mission. Talrand if you have four mana |
| Turn 4 | Talrand with protection, then cast instants at their end step | Talrand plus Swiftfoot Boots later, Faebloom Trick, Behold the Multiverse (or foretell it earlier), Deliberate, Think Twice |
| Turns 5 to 6 | Lords and cost reducers, two or three spells a turn | Windstorm Drake, Cynette, Banner naming Drake, Clinquant Skymage, Ravenhill Flock, Brainsurge, Tamiyo's Epiphany |
| Turn 7+ | Attack when it is safe, hold Aetherize or a counter | Curator of Destinies, Windreader Sphinx, Mulldrifter, Wizard Class level 2 and 3, Treasure Cruise, Cryptic Command |
| Always | Cast instants on the opponent's end step, sorceries on your turn after combat when possible | Chart a Course after you attack |

## Mulligan guide

Opening hands are 7 cards. The repo's other Brawl guides note a free first mulligan in casual Brawl; confirm the mulligan rules in your queue, because ranked Brawl may differ. With 33 lands in a 99-card library (101 now, 99 after the pending cuts), the chances in your opening seven are:

| Lands in the 7 | Chance |
|---|---|
| 0 | 5% |
| 1 | 20% |
| 2 | 32% |
| 3 | 26% |
| 4 | 13% |
| 5 or more | 4% |

Two to four lands is about 71%. Talrand sits in your command zone and is always available, so a hand with three lands is a hand with a four-mana play on turn 4.

**What counts as a play.** Cheap card draw, filtering, flash fliers, counters, bounce, reducers and rocks are all real plays in this deck. A hand of one land and four cheap cantrips is not "no plays". Count a card as a **cheap play** when it costs two or less with no reducers and does something now:

- One-mana digging: Opt, Consider, Ponder, Brainstorm, Sleight of Hand
- One-mana creatures: Spectral Sailor, Illvoi Galeblade (flash fliers)
- Two-mana draw: Accumulate Wisdom, Deduce, Deliberate, Think Twice, Curate, Chart a Course, Proft's Eidetic Memory, Wizard Class
- Two-mana creatures, reducers and rocks: Geist of Saint Thalia, Mischievous Mystic, Buzz Bots, Arcane Signet, Mind Stone, Sapphire Medallion, Favorable Winds
- Cheap interaction: Counterspell, Mana Leak, Don't Make a Sound, Essence Scatter, Negate, Swan Song, Pongify, Rapid Hybridization, Banishing Betrayal, Geistwave, Resculpt

- **Keep if all of these are true:**
  - 2 to 4 lands (3 is the best)
  - at least 2 cheap plays, or 1 cheap play and a 3-mana creature (Mocking Sprite, Cloudkin Seer, Aven Wind Mage)

**Snap keeps**

- 3 lands with a cantrip, a cheap counter and a reducer.
- 2 lands with a rock (Arcane Signet, Mind Stone) and two cantrips.
- 2 to 3 lands with Geist of Saint Thalia or Mocking Sprite and several cantrips.
- 1 land only when you are on the draw, have at least one one-mana dig (Ponder, Opt, Consider, Brainstorm, Sleight of Hand) and at least three cheap plays. Ponder plus two draw spells is a keep on the draw.

**Mulligan**

- 0 lands.
- 1 land on the play, unless you hold two or more one-mana digs and at least three cheap plays.
- 4 lands and no cheap play (it is all land and big spells).
- 5 or more lands with fewer than two cheap plays.
- A hand of only expensive spells (Windreader Sphinx, Treasure Cruise, Curator of Destinies, Zuko's Exile) and lands.

**What to bottom** (six-card and worse hands)

- Bottom first: Windreader Sphinx, Treasure Cruise, Curator of Destinies, Zuko's Exile.
- Then a fifth land, or a second reducer that you cannot cast yet.
- Keep your cheap digging, your land drops, flash creatures, Geist of Saint Thalia, and one counter.
- A six-card hand with two lands and a cantrip is a keep.

**Worked odds for the Dec 4 hand** (Island, Illvoi Galeblade, Ponder, Accumulate Wisdom, Deduce, Windreader Sphinx and one more card): the old overlay wanted a mulligan because it counted only the one land and the big spell and ignored the four cheap plays. With one land, a one-mana dig (Ponder), a flash 1-drop and two cantrips, this is a **keep on the draw**. Simulation of my own (Ponder on turn 1, a land drop each turn, no other digging): with a seventh card that is not a land, the second land arrives in time for turn 2 about 93% of the time on the draw and about 89% on the play, and the third land in time for turn 3 about 55% on the draw (35% on the play). If the seventh card is a second land, it is a clear keep. On the play with a nonland seventh card, it is a close call and the rules below say mulligan (one dig only).

**Example hands**

- **Keep:** Island, Island, Island, Ponder, Mana Leak, Geist of Saint Thalia, Aven Wind Mage. Three lands, a dig, a counter and two creatures.
- **Keep:** Island, Island, Arcane Signet, Opt, Consider, Counterspell, Mocking Sprite. Two lands, a rock for Talrand on turn 3, two cantrips and a counter.
- **Keep:** Island, Island, Rivendell, Brainstorm, Deliberate, Think Twice, Cloudkin Seer. Three lands and three cantrips.
- **Keep on the draw:** Island, Illvoi Galeblade, Ponder, Accumulate Wisdom, Deduce, Windreader Sphinx, plus a nonland. One land, but four cheap plays and a one-mana dig.
- **Mulligan:** Island, Windreader Sphinx, Treasure Cruise, Curator of Destinies, Zuko's Exile, Cryptic Command, Stockman. One land and nothing to cast before turn 5.
- **Mulligan:** Island, Island, Island, Island, Reliquary Tower, Windstorm Drake, Mulldrifter. Five lands and two expensive creatures.
- **Mulligan:** Fountainport, Reliquary Tower, Mind Stone, Cryptic Command, Counterspell, Essence Scatter, Refute. Two lands that make only {C}. Counterspell and Refute need {U}{U}.
- **Mulligan:** Island, Faebloom Trick, Behold the Multiverse, Tamiyo's Epiphany, Treasure Cruise, Windstorm Drake, Curator of Destinies. One land on the play and every spell costs three or more.

## Key cards and synergies

Plain-language notes are next to each picture. Oracle text was checked on Scryfall (2026-12-06). Each card is a single copy (Brawl).

### The commander

**Talrand, Sky Summoner**

<img src="https://cards.scryfall.io/normal/front/1/b/1be3ed47-072e-481a-b3d9-dc232ac4b24f.jpg?1783911937" alt="Talrand, Sky Summoner" width="200">

{2}{U}{U}, 2/2. Every time you cast an instant or sorcery spell, you get a 2/2 blue Drake with flying. The Drake arrives when you cast the spell, so a spell that gets countered still makes one. Each recast from the command zone costs {2} more.

### Cost reducers (they only cut the generic part of a cost)

**Sapphire Medallion**

<img src="https://cards.scryfall.io/normal/front/a/7/a77850b2-6478-449e-bdb9-5b92650e3504.jpg?1783911209" alt="Sapphire Medallion" width="200">

{2} artifact. Blue spells you cast cost {1} less. Works on creatures too, the only reducer here that does.

**Geist of Saint Thalia**

<img src="https://cards.scryfall.io/normal/front/9/c/9c334530-0880-46b5-a358-9603eee3cecf.jpg?1789128026" alt="Geist of Saint Thalia" width="200">

{1}{U}, 1/2 flier, legendary. Noncreature spells cost {1} less, so cantrips, counters, rocks, equipment and enchantments are all cheaper.

**Mocking Sprite**

<img src="https://cards.scryfall.io/normal/front/d/5/d52d16be-c74b-4e40-94f9-2ffa497b6337.jpg?1787563031" alt="Mocking Sprite" width="200">

{2}{U}, 2/1 flier. Instant and sorcery spells cost {1} less. These are exactly the spells that make Drakes.

**Warden of Evos Isle**

<img src="https://cards.scryfall.io/normal/front/4/0/40d26ee1-5264-4f5a-ac01-8304888589aa.jpg?1783908746" alt="Warden of Evos Isle" width="200">

{2}{U}, 2/2 flier. Creature spells with flying cost {1} less. Helps with almost every creature in this list; it does not help Cynette or Mr. Spock, who do not fly.

### Drake makers and lords

**Faebloom Trick**

<img src="https://cards.scryfall.io/normal/front/0/c/0c3bee8f-f5be-4404-a696-c902637799c3.jpg?1783909118" alt="Faebloom Trick" width="200">

{2}{U} instant. Two 1/1 flying Faeries, and then you tap one of the opponent's creatures. It is also an instant, so Talrand adds a Drake.

**Mischievous Mystic**

<img src="https://cards.scryfall.io/normal/front/2/0/20d89cec-528b-4b2a-87db-e11ce0000622.jpg?1783909116" alt="Mischievous Mystic" width="200">

{1}{U}, 2/1 flier. When you draw your second card in a turn, you get a 1/1 flying Faerie. Cast a cantrip on your own turn to turn this on.

**Windstorm Drake**

<img src="https://cards.scryfall.io/normal/front/c/e/cecdc7e9-4d96-4f9c-b9d7-8c6b9dde5dd3.jpg?1783908743" alt="Windstorm Drake" width="200">

{4}{U}, 3/3 flier and a Drake. Your other fliers get +1/+0.

**Favorable Winds**

<img src="https://cards.scryfall.io/normal/front/1/d/1de89026-13a6-4ae3-9059-460bdd657285.jpg?1783933985" alt="Favorable Winds" width="200">

{1}{U} enchantment. Your fliers get +1/+1. Cheap, and it does not die to a creature sweeper.

**Cynette, Jelly Drover**

<img src="https://cards.scryfall.io/normal/front/8/8/8810b817-7349-468b-bcca-ba0843bbc852.jpg?1783908859" alt="Cynette, Jelly Drover" width="200">

{3}{U}, 2/2, legendary. She makes a 1/1 flying Jellyfish when she enters and another when she dies, and your fliers get +1/+1. She herself has no flying.

**Patchwork Banner**

<img src="https://cards.scryfall.io/normal/front/5/3/537ea7e7-e8e8-4736-bdd9-1085f1a7c259.jpg?1783903215" alt="Patchwork Banner" width="200">

{3} artifact. As it enters you choose a creature type: **name Drake**. Your Drakes get +1/+1 (Talrand's tokens, Thunder Drake, Windstorm Drake). It also taps for one mana of any color.

**Fountainport**

<img src="https://cards.scryfall.io/normal/front/6/5/658cfcb7-81b7-48c6-9dd2-1663d06108cf.jpg?1783910785" alt="Fountainport" width="200">

Land. Taps for {C}. Late game it makes a 1/1 Fish for {3}, {T} and 1 life, a Treasure for {4}, {T}, or draws a card if you sacrifice a token for {2}, {T}.

### Creatures that grow or draw from your spells

**Aven Wind Mage**

<img src="https://cards.scryfall.io/normal/front/2/8/28911e7b-0435-4393-a651-dc6eb53c7d98.jpg?1783931663" alt="Aven Wind Mage" width="200">

{2}{U}, 2/2 flier. Gets +1/+1 until end of turn each time you cast an instant or sorcery. Cast spells during combat to make it bigger.

**Thunder Drake**

<img src="https://cards.scryfall.io/normal/front/e/7/e7ae37f2-37b9-4421-82b1-183a268d8617.jpg?1783912551" alt="Thunder Drake" width="200">

{3}{U}, 2/3 flier and a Drake. When you cast your second spell in a turn it gets a +1/+1 counter, which stays.

**Clinquant Skymage**

<img src="https://cards.scryfall.io/normal/front/3/6/36012810-0e83-4640-8ba7-7262229f1b84.jpg?1783909121" alt="Clinquant Skymage" width="200">

{3}{U}, 1/1 flier. Gets a +1/+1 counter each time you draw a card, so every cantrip grows it for good.

**Ravenhill Flock**

<img src="https://cards.scryfall.io/normal/front/a/c/acbb4d32-2771-469e-a6de-0df15155cc62.jpg?1784714603" alt="Ravenhill Flock" width="200">

{3}{U}, 1/2 flier. The same as Clinquant Skymage: a +1/+1 counter for every card you draw.

**Windreader Sphinx**

<img src="https://cards.scryfall.io/normal/front/1/1/11fac13f-bb14-48d5-90c2-0b70b252287c.jpg?1783908744" alt="Windreader Sphinx" width="200">

{5}{U}{U}, 3/7 flier. Whenever any creature with flying attacks (yours or theirs) you may draw a card. Big and late.

**Curator of Destinies**

<img src="https://cards.scryfall.io/normal/front/9/f/9ff79da7-c3f7-4541-87a0-503544c699b5.jpg?1783909120" alt="Curator of Destinies" width="200">

{4}{U}{U}, 5/5 flier. Cannot be countered. When it enters you look at 5 cards, split them into two piles, the opponent picks one pile for your hand and the other goes to the graveyard.

**Sphinx of False Conclusions**

<img src="https://cards.scryfall.io/normal/front/0/8/08ffbd51-2bd3-4262-8809-09576ce2b6f5.jpg?1789385594" alt="Sphinx of False Conclusions" width="200">

{2}{U}{U}, 4/2 flier with flash. Loots when it attacks. When it dies (and it is not a token), you get a copy.

**Mr. Spock, Science Officer**

<img src="https://cards.scryfall.io/normal/front/d/1/d19fc127-669e-4264-935a-e5991e6c0964.jpg?1792508192" alt="Mr. Spock, Science Officer" width="200">

{2}{U}{U}, 2/4, legendary. If you would draw a card you draw two instead. This doubles every cantrip, and doubles the counters on Skymage and Flock. Watch your library size.

**Cloudkin Seer**

<img src="https://cards.scryfall.io/normal/front/f/2/f2ada531-a5e2-444f-9e08-8aaf1dc8ece9.jpg?1783908775" alt="Cloudkin Seer" width="200">

{2}{U}, 2/1 flier. Draws a card when it enters.

**Mulldrifter**

<img src="https://cards.scryfall.io/normal/front/3/d/3de308cc-14ac-407e-99e7-568572ecd0e7.jpg?1783904564" alt="Mulldrifter" width="200">

{4}{U}, 2/2 flier. Draws two when it enters. Evoke for {2}{U} if you only want the cards.

**Stockman, Mad Fly-entist**

<img src="https://cards.scryfall.io/normal/front/0/1/01ca65e2-898e-4150-a6bf-e61b183fd98a.jpg?1783904110" alt="Stockman, Mad Fly-entist" width="200">

{4}{U}, 3/4 flier, legendary. Loots when it enters. If you need a land early, discard it for {2} to fetch an Island (islandcycling).

**Buzz Bots**

<img src="https://cards.scryfall.io/normal/front/7/c/7c375190-f81b-4ab1-a1b6-fe432796821f.jpg?1783904118" alt="Buzz Bots" width="200">

{1}{U} artifact creature, 1/1 flier with vigilance. Draws a card when it dies.

**Spectral Sailor**

<img src="https://cards.scryfall.io/normal/front/5/e/5ef30b6c-0806-4bf6-9a84-c2aea8d84cf1.jpg?1787563009" alt="Spectral Sailor" width="200">

{U}, 1/1 flier with flash. Cast it at the end of their turn. Later it turns spare mana into cards ({3}{U}: draw).

**Illvoi Galeblade**

<img src="https://cards.scryfall.io/normal/front/7/6/769f7d13-a312-4d79-8639-6ae248452448.jpg?1783905981" alt="Illvoi Galeblade" width="200">

{U}, 1/1 flier with flash. For {2} and a sacrifice it draws a card. A great turn-1 play at their end step.

### Counterspells

**Counterspell**

<img src="https://cards.scryfall.io/normal/front/4/f/4f616706-ec97-4923-bb1e-11a69fbaa1f8.jpg?1783909630" alt="Counterspell" width="200">

{U}{U} instant. Counter target spell. Nothing in it can be reduced.

**Mana Leak**

<img src="https://cards.scryfall.io/normal/front/1/7/179236d9-6fe2-4db6-bdfb-f851e8d531a2.jpg?1783921915" alt="Mana Leak" width="200">

{1}{U} instant. Counter target spell unless its controller pays {3}. Best early or when they are tapped low.

**Don't Make a Sound**

<img src="https://cards.scryfall.io/normal/front/b/5/b5f42e59-7315-41cb-9c41-346e44f0c5fb.jpg?1783909497" alt="Don't Make a Sound" width="200">

{1}{U} instant. Counter unless they pay {2}. If they do pay, you surveil 2.

**Essence Scatter**

<img src="https://cards.scryfall.io/normal/front/3/2/32840097-0531-4c43-b6a8-e76c17420b04.jpg?1783903696" alt="Essence Scatter" width="200">

{1}{U} instant. Counters a creature spell only.

**Negate**

<img src="https://cards.scryfall.io/normal/front/c/5/c57ee875-5ce7-4c47-841c-9639d622fe00.jpg?1793111882" alt="Negate" width="200">

{1}{U} instant. Counters a noncreature spell only (including planeswalkers).

**Swan Song**

<img src="https://cards.scryfall.io/normal/front/8/3/83d0b761-d694-4232-9f40-5bd8c82a05f1.jpg?1783906053" alt="Swan Song" width="200">

{U} instant. Counters an enchantment, instant or sorcery spell, and its controller gets a 2/2 flying Bird. One mana, so you can hold it up almost for free.

**Refute**

<img src="https://cards.scryfall.io/normal/front/b/3/b3ef9271-f16e-4912-9e92-75c3777b4102.jpg?1785981177" alt="Refute" width="200">

{1}{U}{U} instant. Counter target spell, then draw a card and discard a card.

**Three Steps Ahead**

<img src="https://cards.scryfall.io/normal/front/8/f/8fffd839-2337-4a14-9312-cee085a17f4b.jpg?1783911837" alt="Three Steps Ahead" width="200">

{U} instant with spree: pick modes and pay for each. Counter target spell adds {1}{U}, so a counter costs {1}{U}{U} in total. Copy your artifact or creature adds {3}. Draw two then discard one adds {2}.

**Cryptic Command**

<img src="https://cards.scryfall.io/normal/front/9/2/92879924-7e74-4811-9c1b-e9e176ecf9bc.jpg?1793111872" alt="Cryptic Command" width="200">

{1}{U}{U}{U} instant. Pick two: counter a spell, bounce a permanent, tap all their creatures, or draw. Needs three blue sources.

### Removal and bounce (each one that is an instant or sorcery also makes a Drake)

**Pongify**

<img src="https://cards.scryfall.io/normal/front/2/9/299aa687-97a4-4fdd-8e73-2069e20fae43.jpg?1793111884" alt="Pongify" width="200">

{U} instant. Destroy target creature, its controller gets a 3/3 Ape. Best on a big threat or a creature with a nasty ability.

**Rapid Hybridization**

<img src="https://cards.scryfall.io/normal/front/c/c/ccda5bda-5afd-4548-bd48-12c780bfa68b.jpg?1783903791" alt="Rapid Hybridization" width="200">

{U} instant. The same as Pongify, but the replacement is a 3/3 Frog Lizard.

**Resculpt**

<img src="https://cards.scryfall.io/normal/front/5/4/5443f46d-03f9-468e-a78d-a059529b1151.jpg?1783903789" alt="Resculpt" width="200">

{1}{U} instant. Exile target artifact or creature, its controller gets a 4/4 Elemental. Use on indestructible things or things that come back from the graveyard.

**Ravenform**

<img src="https://cards.scryfall.io/normal/front/f/2/f2d5e87b-1ee8-47db-9bc3-f5becfe79b37.jpg?1783913883" alt="Ravenform" width="200">

{2}{U} sorcery. Exile target artifact or creature, its controller gets a 1/1 flying Bird. The best answer to a big threat. Foretell lets you cast it later for {U}.

**Zuko's Exile**

<img src="https://cards.scryfall.io/normal/front/9/0/9090b055-3406-4fed-a8c6-3f6353a9600e.jpg?1783905007" alt="Zuko's Exile" width="200">

{5} instant. Exile target artifact, creature or enchantment, its controller gets a Clue. Colorless, so Geist of Saint Thalia and Mocking Sprite make it cheaper but Sapphire Medallion does not.

**Banishing Betrayal**

<img src="https://cards.scryfall.io/normal/front/1/a/1ae9d2f3-7a9f-433a-aa1f-14337ae6f9d4.jpg?1783903699" alt="Banishing Betrayal" width="200">

{1}{U} instant. Bounce any nonland permanent and surveil 1. Handles planeswalkers, auras and artifacts.

**Geistwave**

<img src="https://cards.scryfall.io/normal/front/f/0/f0e3d1ac-bec2-4bba-a6cf-a823996dde2d.jpg?1783925641" alt="Geistwave" width="200">

{1}{U} instant. Bounce any nonland permanent. If it was yours, draw a card. It saves your creature from removal and refunds itself.

**Repulse**

<img src="https://cards.scryfall.io/normal/front/4/d/4dc7777b-6e9e-4889-91da-fb5283340fa1.jpg?1783937319" alt="Repulse" width="200">

{2}{U} instant. Bounce a creature and draw a card.

**Aetherize**

<img src="https://cards.scryfall.io/normal/front/1/e/1e5530fc-0291-4a17-b048-c5d24e6f51d8.jpg?1783909087" alt="Aetherize" width="200">

{3}{U} instant. Return every attacking creature to its owner's hand. Cast it after attackers are declared. Attacking tokens are gone for good.

**Otawara, Soaring City**

<img src="https://cards.scryfall.io/normal/front/4/8/486d7edc-d983-41f0-8b78-c99aecd72996.jpg?1783923816" alt="Otawara, Soaring City" width="200">

Legendary land. Taps for {U}. Discard it with {3}{U} to bounce an artifact, creature, enchantment or planeswalker. It costs {1} less for each legendary creature you control. A land that is also a spell-speed answer, and it is an ability, so no Drake.

**Frogify**

<img src="https://cards.scryfall.io/normal/front/d/8/d89be5f5-75d4-42a0-81e9-5da5bf868e73.jpg?1783930197" alt="Frogify" width="200">

{1}{U} Aura. The creature loses its abilities and becomes a 1/1 Frog. Not an instant or sorcery, so no Drake. **On the pending cut list.**

### Protection for Talrand

**Lightning Greaves**

<img src="https://cards.scryfall.io/normal/front/6/5/659ef698-96ea-4fa9-b63c-0da93a2d1e78.jpg?1793197566" alt="Lightning Greaves" width="200">

{2} equipment, equip {0}. The creature gets haste and shroud. Shroud means nobody can target it, including your own spells and abilities (Proft's Eidetic Memory, Wizard Class, Geistwave).

**Swiftfoot Boots**

<img src="https://cards.scryfall.io/normal/front/3/b/3b69b12e-ef29-455c-8939-eacf44c6c3f6.jpg?1793021194" alt="Swiftfoot Boots" width="200">

{2} equipment, equip {1}. The creature gets hexproof and haste. Only your opponents are blocked from targeting it, so your own spells still work.

### Card flow and hand size that matter most

**Anthropological Mission**

<img src="https://cards.scryfall.io/normal/front/9/3/93b458aa-a928-48ef-b685-1306cc65ad06.jpg?1793012962" alt="Anthropological Mission" width="200">

{2}{U} enchantment. When you cast a noncreature spell: add a quest counter and draw a card, then discard a card unless it has three or more quest counters. After three spells it is a free draw engine.

**Proft's Eidetic Memory**

<img src="https://cards.scryfall.io/normal/front/a/f/af5b29b3-974c-4200-8df8-b072c11e1600.jpg?1783912906" alt="Proft's Eidetic Memory" width="200">

{1}{U} legendary enchantment. Draws a card when it enters, and you have no maximum hand size. At the start of combat, if you drew more than one card this turn, a creature of yours gets counters (cards drawn minus one).

**Wizard Class**

<img src="https://cards.scryfall.io/normal/front/d/1/d1f629fb-b097-4240-8560-ef47f5678f48.jpg?1783926504" alt="Wizard Class" width="200">

{U} enchantment. No maximum hand size right away. Level 2 for {2}{U} draws two cards. Level 3 for {4}{U} gives your creature a +1/+1 counter each time you draw. Both levels are sorcery speed and are abilities, so no Drake.


### Card flow (no pictures; they all do the same job)

Every card in this table is an instant or sorcery (so a Drake), except Mind Stone, which is an artifact. Cast the instants at the opponent's end step.

| Card | When to use it |
|---|---|
| Opt, Consider, Curate, Deliberate | One- and two-mana digs. Cast them to hit land drops and to keep casting spells in a turn. Consider and Curate surveil, Deliberate scries 2 |
| Ponder, Sleight of Hand | Sorcery speed. Cast them on your own turn. Ponder can shuffle away a bad top card |
| Brainstorm, Brainsurge | Draw three or four, then put two back on top. Best when you have extra lands or uncastable cards to put back. With Mr. Spock they draw double, so check your library first |
| Deduce | Draw a card and make a Clue. The Clue is a sacrifice target for Fountainport and a late draw |
| Think Twice | Flashback {2}{U} from the graveyard gives a second Drake. Do not exile it with Treasure Cruise until you have used the flashback |
| Accumulate Wisdom | Look at three, take one, the rest on the bottom. A Lesson, but you have only two Lessons (it and Zuko's Exile), so it takes one card |
| Chart a Course | Sorcery. Draw two, then discard unless you attacked this turn. Cast it after combat on a turn you attacked |
| Quick Study, Thirst for Discovery | Draw two or three. Thirst discards two cards unless one of them is a basic Island |
| Stock Up | Sorcery. Look at five, take two |
| Behold the Multiverse | Scry 2, draw two. Foretell it early for {2}, then cast it for {1}{U} |
| Tamiyo's Epiphany | Sorcery. Scry 4, draw two |
| Treasure Cruise | Sorcery. Delve: exile cards from your graveyard to pay generic mana, draw three. Late game only |
| Mind Stone | Mana now, a card later for {1}, {T} and a sacrifice |

## Sequencing tips

1. **Cast instants on the opponent's end step, not on your turn.** The Drake can attack on your next turn and can block during theirs. The exceptions are when you need the mana for your own sorcery, when you want to turn on Mischievous Mystic (your second draw in a turn), or when you are going for lethal.
2. **Pass with your counter mana up, then spend what is left at the end step.** If the opponent did not give you a reason to counter, cast your cantrips then.
3. **Protect Talrand before you commit more.** Swiftfoot Boots (equip {1}) or a counter held up is better than a second spell. Lightning Greaves is free to equip but also stops your own targeting, so do not put it on Talrand when you want to bounce him or put counters on him with your own cards.
4. **Cost reducers first.** Geist of Saint Thalia, Sapphire Medallion and Mocking Sprite are worth more than a cantrip the turn you can cast them, but only if you actually have the spells to use them on. With three reducers every spell with 3 or less generic costs {U}.
5. **Equipment is sorcery speed.** You cannot equip in response to removal. Put Boots or Greaves on before the opponent has the mana to kill Talrand.
6. **Use Geistwave, Banishing Betrayal and Repulse as protection too.** Bounce your own Talrand in response to removal if you cannot counter it (Geistwave draws you a card when you do). Choose your hand, not the command zone, so you recast him at his normal cost with no commander tax.
7. **Name Drake with Patchwork Banner.** Talrand's tokens, Thunder Drake and Windstorm Drake all get +1/+1. It also taps for mana, so it is a rock that wins.
8. **Aven Wind Mage and Thunder Drake like spells during combat.** Cast cheap instants after blockers are declared; each one pumps Aven Wind Mage and the second spell of the turn grows Thunder Drake.
9. **Check your library before you draw big.** Mr. Spock doubles every draw. Brainstorm becomes six cards. Do not draw below about 12 cards in your library without a plan.
10. **Counter the right things.** Counter sweepers, commanders at the top of their curve, planeswalkers and engines. Let cheap creatures resolve and answer them with bounce or removal (see the counter rules).
11. **Chart a Course after you attack.** Otherwise it draws two and makes you discard.
12. **Sweepers hit your Drakes.** Keep a counter, or keep cantrips in hand so you can rebuild with an instant-speed Drake chain.

## Threats and how to answer them

| Threat (category) | Answer in this deck |
|---|---|
| Big creature or commander on the stack | Essence Scatter, Counterspell, Refute, Three Steps Ahead, Mana Leak early, Cryptic Command. After it lands: Pongify, Rapid Hybridization (they get a 3/3), Resculpt (4/4), Ravenform (1/1 flier), Zuko's Exile (Clue) |
| Hasty attacker, voltron aura or equipment commander | Counter the aura or equipment, or bounce the creature in response to the aura (Geistwave, Banishing Betrayal, Repulse); Aetherize when they swing |
| Planeswalker | Negate, Counterspell, Refute; Banishing Betrayal, Otawara's channel; attack it with Drakes |
| Board wipe | Counterspell, Refute, Cryptic Command, Negate, Swan Song for instants and sorceries; hold back creature spells and keep cantrips for a rebuild |
| Artifact or enchantment engine | Banishing Betrayal, Zuko's Exile, Resculpt (artifacts), Ravenform (artifacts), Swan Song while it is on the stack |
| Hexproof or shroud creature | Aetherize, Cryptic Command (tap), counter its spells; block with Drakes and race in the air |
| Ward creature | Pay the ward cost on top of your spell, or use Aetherize or Cryptic Command's tap mode, which do not target |
| Graveyard reanimator | Counter the reanimation spell (Counterspell, Negate); the deck has no graveyard hate. Resculpt and Zuko's Exile deal with it after it enters |
| Token swarm or go-wide | Aetherize (tokens cease to exist), Cryptic Command (tap all their creatures), Drakes as blockers |
| Fliers and reach creatures | Pongify, Rapid Hybridization, Resculpt on the blocker before you attack; lords make Drakes bigger than their blockers |
| Counterspell decks (blue mirror) | Cast spells at their end step, bait with a cheap spell, cast Curator of Destinies (cannot be countered) when they tap out, keep Don't Make a Sound for when they are tapped low |

## What the deck is weak to

- **Sorcery-speed removal and sweepers on a board of Drakes.** Tokens do not come back. Counters and instant-speed rebuild are the answer.
- **Fast decks.** The deck plays few creatures early. Counters, flash fliers and Aetherize hold the ground; do not go to turn 4 without a plan.
- **Hexproof, ward and indestructible threats.** The deck has bounce and Resculpt, not hard answers, and no graveyard hate.
- **Talrand dying while you are tapped out.** Equipment protects against targeted removal only, not sweepers, edicts or combat damage.
- **Decking.** Mr. Spock plus Brainstorm, Brainsurge and Treasure Cruise can empty a 99-card library faster than it looks.
- **Colorless lands against UU and UUU costs.** Fountainport and Reliquary Tower make {C}. Counterspell, Refute and Cryptic Command need {U}{U} or {U}{U}{U}.

## Matchup notes (expectations, not data)

<!-- machine: replace "expectation" with logged results once games exist -->
No games are logged yet, and Brawl opponents vary a lot, so these are plans by archetype, not win rates. The overlay should pick the row from the opposing commander's dossier when it can.

| Archetype | Expectation | Plan |
|---|---|---|
| Aggro or voltron (fast attackers, equipment, auras) | Even to unfavored | Counter or bounce the aura or equipment, keep Aetherize and a flash blocker ready, kill the enabler. Do not tap out on your own turn |
| Big ramp or fatties | Favored if you hold counters | Counter the payoff spell (Essence Scatter, Counterspell, Refute). Early Mana Leak and Don't Make a Sound work well while they spend mana |
| Control and sweepers | Even | Do not overcommit creatures. Make Drakes with instants at their end step, counter the wipe, and rebuild with cantrip chains |
| Combo or engine commander | Even | Identify the key piece, keep a counter for it. Banishing Betrayal and Zuko's Exile for engine artifacts and enchantments |
| Graveyard reanimator | Unfavored | You have no graveyard hate. Counter the reanimation spell, then Resculpt or Zuko's Exile the creature |
| Hexproof, ward or protection | Unfavored to even | Race in the air, use Aetherize and Cryptic Command (no targeting), counter their protection spell |
| Fliers or reach decks | Even | Remove the blockers before attacking, grow Drakes with lords, Drakes are also your defense |
| Token swarm and go-wide | Favored with Aetherize | Aetherize when they swing, Cryptic Command tap-all, Drakes block |
| Planeswalker decks | Even to favored | Negate and Counterspell the walker, bounce it with Banishing Betrayal or Otawara, attack it with Drakes |
| Blue mirror or counterspell decks | Even | Cast at their end step, bait with cheap spells, Curator of Destinies cannot be countered |

## Decision rules (play-by-state)

> Written so a person can follow it now and the Field Guide overlay can read it later (smart overlay plan, VER-26). The syntax is the same as `decks/Historic - Nylea's Oracle.md`: one rule per line, `ID`, `IF condition`, `THEN action`, and a tag. Conditions use facts the overlay can read from the game log: turn, mana, hand, opponent board, life totals. Numeric facts are in backticks and use the same names as the Nylea's Oracle guide where they overlap; every new name is marked **new** in the table below.
>
> **Tags:** `[O]` = the rule is card-text arithmetic or a verified card mechanic (checked against Scryfall Oracle text on 2026-12-06). `[H]` = a strategy judgment built on verified card text, not yet tested in logged games. Treat `[H]` rules as defaults to tune once games exist.
>
> **Pending cut:** the list is 102 cards as pasted. Frogify and Quick Study are the suggested cuts and no rule below depends on them. Commit // Memory is not on Arena and is not in the list.

<!-- machine: decision-rules v1. One rule per line, matching: ^- \*\*(ID)\*\* IF (condition) THEN (action) \[(O|H)\]$
     Order inside a list is priority. Run a list top to bottom, do the first rule whose IF is true, recompute the facts, repeat until no rule fires, then pass. -->

### Facts the rules use

| Fact | Meaning |
|---|---|
| `turn` | Your own turn number (your first turn is 1). `on_play` is true if you went first. Same as the Nylea's Oracle guide |
| `lib` | Cards in your library right now. Same name as Nylea's Oracle |
| `gy` | Cards in your graveyard. Same name as Nylea's Oracle |
| `mana` | Mana you can make this turn: untapped lands plus untapped mana rocks (Arcane Signet, Mind Stone, Patchwork Banner). Same name as Nylea's Oracle |
| `my_life`, `opp_life` | Life totals. Same names as Nylea's Oracle |
| `opp_untapped_creatures` | Opponent creatures that can block. Same name as Nylea's Oracle |
| `opp_open_mana` | Total untapped mana the opponent has, with colors. Same name as Nylea's Oracle |
| `u_mana` | **new.** The {U} part of `mana`. Fountainport, Reliquary Tower and Mind Stone make only {C}. Island, Rivendell, Otawara, Arcane Signet and Patchwork Banner make {U} |
| `opp_fliers_or_reach` | **new.** Opponent untapped creatures with flying or reach |
| `hand_size`, `no_max_hand` | **new.** Cards in hand. `no_max_hand` is true if Wizard Class, Proft's Eidetic Memory or Reliquary Tower is on the battlefield; otherwise your maximum hand size is 7 at cleanup |
| `lands_in_hand`, `land_drop` | **new.** Lands in hand, and 1 if you still have a land drop this turn |
| `lands_in_play` | **new.** Lands you control |
| `talrand_zone` | **new.** `command`, `battlefield`, `hand` or `gone`. Normal pre-deploy state is `command` |
| `talrand_cost` | **new.** `4 + 2 * (times Talrand was cast from the command zone)` before reducers |
| `drakes` | **new.** Drake tokens you control. `fliers` = creatures you control with flying. `fliers_ready` = those that are untapped and not summoning sick (or have haste) |
| `ims_in_hand` | **new.** Instants and sorceries in hand. `castable_ims` = those you can pay for this turn after reducers |
| `cheap_plays_in_hand` | **new.** Cards in hand that cost 2 or less before reducers and do something now: cantrips and digging, flash fliers, reducers, rocks, counters, bounce (full list in the mulligan section) |
| `reducers` | **new.** Sapphire Medallion, Geist of Saint Thalia and Mocking Sprite you control. Warden of Evos Isle is counted separately because it only reduces creature spells with flying |
| `spells_cast_this_turn`, `cards_drawn_this_turn` | **new.** Spells you have cast and cards you have drawn this turn |
| `counter_mana` | **new.** Untapped mana you are leaving open for the opponent's turn. A counter is "available" only if its colored cost can be paid from `u_mana` |
| `stack_spell` | **new.** An opponent spell on the stack: `kind` (creature, planeswalker, instant, sorcery, artifact, enchantment, board wipe), `mv` (mana value), `targets` (what it targets) |
| `opp_sweeper_seen` | **new.** True if the opponent has cast a board wipe this game or their commander's dossier lists one |
| `spock_in_play` | **new.** True if Mr. Spock, Science Officer is on the battlefield |
| `opp_attack_power` | **new.** Total power of the opponent creatures that could attack you next turn |

### Pregame, mulligan, and bottoming (11 rules)

- **T0-01** IF `lands_in_hand` is 2 to 4 AND `cheap_plays_in_hand` is 2 or more THEN keep. [H]
- **T0-02** IF `lands_in_hand` is 3 AND `cheap_plays_in_hand` is 1 or more THEN keep. [H]
- **T0-03** IF `lands_in_hand` is 1 AND `on_play` is false AND the hand has a one-mana dig (Opt, Consider, Ponder, Brainstorm, Sleight of Hand) AND `cheap_plays_in_hand` is 3 or more THEN keep. [H]
- **T0-04** IF `lands_in_hand` is 1 AND `on_play` is true AND the hand has two or more one-mana digs AND `cheap_plays_in_hand` is 3 or more THEN keep. [H]
- **T0-05** IF `lands_in_hand` is 0, or is 1 and neither T0-03 nor T0-04 applies THEN mulligan. [H]
- **T0-06** IF `lands_in_hand` is 4 AND `cheap_plays_in_hand` is 0 THEN mulligan. [H]
- **T0-07** IF `lands_in_hand` is 5 AND `cheap_plays_in_hand` is 2 or more THEN keep. [H]
- **T0-08** IF `lands_in_hand` is 5 and `cheap_plays_in_hand` is 1 or fewer, or `lands_in_hand` is 6 or more THEN mulligan. [H]
- **T0-09** IF you already mulliganed AND `lands_in_hand` is 2 or more AND `cheap_plays_in_hand` is 1 or more THEN keep. [H]
- **T0-10** IF the hand holds only lands and expensive spells (Windreader Sphinx, Treasure Cruise, Curator of Destinies, Zuko's Exile, Mulldrifter, Stockman) THEN mulligan. [H]
- **T0-11** IF you must bottom cards after a mulligan THEN bottom in this order: Windreader Sphinx, Treasure Cruise, Curator of Destinies, Zuko's Exile, a fifth land. Keep cheap digs, flash creatures, Geist of Saint Thalia and one counter. [H]

### Turn 1 (7 rules)

- **T1-01** IF you hold a one-mana blue play you will cast this turn THEN play an untapped Island, not Rivendell, Fountainport or Reliquary Tower. [H]
- **T1-02** IF you hold no one-mana play AND you hold Rivendell THEN play Rivendell; it enters tapped unless you control a legendary creature, and tapped costs you nothing now. [O]
- **T1-03** IF you hold Illvoi Galeblade or Spectral Sailor AND `u_mana` is 1 or more THEN pass the turn and cast it at the opponent's end step (flash), so it avoids sorcery-speed removal and can attack on your turn 2. [O]
- **T1-04** IF you hold Ponder or Sleight of Hand AND `u_mana` is 1 AND you cast no flash creature THEN cast it in your main phase (sorcery speed). [O]
- **T1-05** IF you hold Opt, Consider or Brainstorm AND you cast no flash creature THEN cast it at the opponent's end step. [H]
- **T1-06** IF you hold Wizard Class AND `mana` is 1 AND nothing above applies THEN cast it. [H]
- **T1-07** IF nothing above applies THEN play your land and pass without tapping. [H]

### Turn 2 (8 rules)

- **T2-01** IF `land_drop` is 1 AND you hold a land THEN play it: Island first, Rivendell if you control a legendary creature, Otawara after that, and Fountainport or Reliquary Tower only when you hold no spell that needs two or more {U}. [H]
- **T2-02** IF you hold Geist of Saint Thalia AND `u_mana` is 2 or more THEN cast Geist; she makes noncreature spells cheaper, including Sapphire Medallion, rocks and equipment. [H]
- **T2-03** IF you hold Mischievous Mystic AND `u_mana` is 2 or more AND you hold two or more draw spells THEN cast it, then cast one draw spell in your own turn each turn (the second card drawn in a turn makes a Faerie). [H]
- **T2-04** IF you hold Arcane Signet or Mind Stone AND `mana` is 2 AND no play above applies THEN cast it; a rock on turn 2 and a land on turn 3 is four mana on turn 3, enough for Talrand. [O]
- **T2-05** IF you hold Sapphire Medallion AND `mana` is 2 AND you hold three or more blue spells with a generic part of 1 or more THEN cast it. [H]
- **T2-06** IF you hold Buzz Bots AND no play above applies THEN cast it (1/1 flying vigilance, draws a card when it dies). [H]
- **T2-07** IF you hold Favorable Winds AND `fliers` is 2 or more THEN cast it. [H]
- **T2-08** IF nothing above is castable AND you hold a counter you can pay for THEN pass with `counter_mana` up and cast a draw instant at the opponent's end step if nothing needed countering. [H]

### Turn 3 (7 rules)

- **T3-01** IF `talrand_zone` is `command` AND `mana` is at least `talrand_cost` THEN run TD-01. Four mana on turn 3 needs a rock on turn 2. [H]
- **T3-02** IF you hold Mocking Sprite AND `ims_in_hand` is 2 or more THEN cast it. [H]
- **T3-03** IF you hold Patchwork Banner AND (you control a Drake token or Talrand, or you hold a Drake creature) THEN cast it and name Drake. [O]
- **T3-04** IF you hold Aven Wind Mage or Cloudkin Seer AND no play above applies THEN cast it. [H]
- **T3-05** IF you hold Anthropological Mission AND `ims_in_hand` is 3 or more THEN cast it. [H]
- **T3-06** IF you hold no proactive play AND you hold a counter you can pay for THEN pass with `counter_mana` up. [H]
- **T3-07** IF you hold Behold the Multiverse or Ravenform AND at least 2 mana is left after your other plays THEN foretell it ({2}); it is not a cast so it makes no Drake, but it can be cast later for {1}{U} (Behold) or {U} (Ravenform). [O]

### Turn 4 (6 rules)

- **T4-01** IF `talrand_zone` is `command` AND `mana` is at least `talrand_cost` THEN run TD-01. [H]
- **T4-02** IF Talrand is on the battlefield AND you hold two or more cheap instants THEN pass with mana open and cast them at the opponent's end step. [H]
- **T4-03** IF you hold Swiftfoot Boots AND Talrand is on the battlefield AND `mana` is 3 or more THEN cast Boots and equip Talrand ({1}). [H]
- **T4-04** IF you hold Sapphire Medallion, Geist or Mocking Sprite AND `ims_in_hand` is 3 or more THEN cast the cheapest reducer before casting spells. [H]
- **T4-05** IF you hold Favorable Winds or Cynette AND `fliers` is 3 or more THEN cast the lord (LD-02, LD-04). [H]
- **T4-06** IF nothing above applies THEN pass with `counter_mana` up. [H]

### Turn 5 (5 rules)

- **T5-01** IF Talrand is on the battlefield AND `reducers` is 2 or more AND `castable_ims` is 3 or more THEN cast the spells at the opponent's end step in the order given in CR-02. [H]
- **T5-02** IF you hold Windstorm Drake AND `fliers` is 3 or more AND you hold no counter to keep open THEN cast it in your main phase. [H]
- **T5-03** IF you hold Clinquant Skymage or Ravenhill Flock AND you hold two or more draw spells THEN cast the creature first, then the draw spells (each card drawn is a +1/+1 counter). [O]
- **T5-04** IF Wizard Class is not on the battlefield AND you hold it THEN cast it ({U}). [H]
- **T5-05** IF `opp_sweeper_seen` is true THEN hold creature spells (Windstorm Drake, Cynette, big fliers) and keep counter mana up. [H]

### Turn 6 and later (6 rules)

- **T6-01** IF Wizard Class is level 1 AND `mana` is 3 AND you cast nothing else THEN pay {2}{U} to reach level 2 (draw two cards; sorcery speed). [O]
- **T6-02** IF Wizard Class is level 2 AND `mana` is 5 AND no better play exists THEN pay {4}{U} to reach level 3 (a +1/+1 counter on a creature each time you draw; sorcery speed). [O]
- **T6-03** IF `mana` is 7 or more AND you hold Windreader Sphinx THEN cast it (3/7 flier that draws when any flier attacks). [H]
- **T6-04** IF `gy` is 7 or more AND you hold Treasure Cruise AND no Think Twice flashback is waiting in your graveyard THEN cast Cruise and delve. [H]
- **T6-05** IF you control Fountainport AND nothing else is castable AND `my_life` is 10 or more AND it is the opponent's end step THEN pay {3}, tap it and pay 1 life for a 1/1 Fish. [O]
- **T6-06** IF the C-01 check passes THEN attack with every ready flier; otherwise follow C-03. [O]

### Every turn (8 rules)

- **EV-01** IF it is the opponent's end step AND you held up counter mana and cast no counter AND you hold a draw or digging instant THEN cast it (Drake, then draw). [H]
- **EV-02** IF it is your end step AND `hand_size` is above 7 AND `no_max_hand` is false THEN cast your cheapest instants so you do not discard a good card at cleanup. [O]
- **EV-03** IF `lands_in_play` is 5 or more AND you hold Otawara and another land THEN play the other land and keep Otawara as a channel bounce. [H]
- **EV-04** IF you hold Stockman AND `lands_in_hand` is 0 AND `land_drop` is 1 AND `lands_in_play` is 3 or less AND `mana` is 2 or more THEN discard it for {2} (islandcycling) to fetch an Island. [O]
- **EV-05** IF you control Mischievous Mystic AND it is your turn AND `cards_drawn_this_turn` is 1 AND you hold a cheap draw spell THEN cast it in your main phase. [O]
- **EV-06** IF you control Anthropological Mission THEN cast your noncreature spells (including rocks and equipment) rather than holding them, to add quest counters. [O]
- **EV-07** IF Think Twice is in your graveyard AND `mana` is 3 or more AND nothing else is castable THEN flash it back at the opponent's end step (another Drake). [O]
- **EV-08** IF `spock_in_play` is true THEN apply HS-04 before every draw spell. [O]

### Talrand: deploy, hold, protect (10 rules)

- **TD-01** IF `talrand_zone` is `command` AND `mana` is at least `talrand_cost` AND (the opponent is tapped out OR you can still pay for a counter after Talrand OR Swiftfoot Boots is on the battlefield OR you hold Boots and can pay for Talrand plus equip) THEN cast Talrand. [H]
- **TD-02** IF `talrand_zone` is `command` AND the opponent has removal mana open AND you have no counter you can pay for THEN wait and cast cantrips first; do not run Talrand into open mana with nothing behind him. [H]
- **TD-03** IF `talrand_zone` is `command` AND you hold two or more castable instants or sorceries AND the opponent is tapped out THEN cast Talrand before the spells (each spell then makes a Drake). [O]
- **TD-04** IF Talrand is on the battlefield AND you hold Swiftfoot Boots AND `mana` is 3 or more THEN cast Boots and equip Talrand. Boots stop targeted removal and still let your own cards target him. [H]
- **TD-05** IF Talrand is on the battlefield AND you hold Lightning Greaves AND you do not need to target Talrand with your own cards THEN equip Greaves ({0}); shroud and haste. [H]
- **TD-06** IF Lightning Greaves is on Talrand AND you want to put counters on him (Wizard Class level 3, Proft's Eidetic Memory) or bounce him THEN move the equipment first (equip is sorcery speed); shroud stops your own targeting too. [O]
- **TD-07** IF an opponent's removal spell targets Talrand AND you hold a counter AND you can pay for it THEN counter it. [H]
- **TD-08** IF an opponent's removal targets Talrand AND you cannot counter it AND you hold Geistwave THEN bounce Talrand in response and draw a card; choose hand rather than the command zone so there is no commander tax. [O]
- **TD-09** IF Talrand died or was exiled AND `talrand_cost` is 8 or more AND you control two or more Drakes THEN do not recast him; keep casting spells. [H]
- **TD-10** IF Talrand is in the command zone AND `talrand_cost` is 6 or less AND you hold three or more instants or sorceries THEN recast him. [H]

### Counters: hold up or tap out (9 rules)

- **CM-01** IF you hold a counter you can pay for AND the opponent has mana open for their turn THEN leave `counter_mana` up; casting a counter also makes a Drake. [H]
- **CM-02** IF you hold Counterspell AND `u_mana` is below 2 THEN do not count Counterspell as available; {C} sources cannot pay {U}{U}. [O]
- **CM-03** IF you hold Cryptic Command AND `u_mana` is below 3, or you hold Refute AND `u_mana` is below 2 THEN do not count it as available (Cryptic Command is {1}{U}{U}{U}, Refute is {1}{U}{U}). [O]
- **CM-04** IF `counter_mana` is exactly 1 AND you hold Swan Song THEN it is your only counter this turn and answers only an instant, sorcery or enchantment spell. [O]
- **CM-05** IF the opponent has a known sweeper OR a commander that wins if unanswered THEN do not tap out on your turn; keep `counter_mana` up. [H]
- **CM-06** IF the opponent is tapped out THEN tap out too: cast sorceries (Ravenform, Tamiyo's Epiphany, Stock Up, Chart a Course) and creatures. [H]
- **CM-07** IF the opponent has two or more untapped blue sources AND you are about to cast your key spell THEN cast a cheap spell first as bait, then the key spell. [H]
- **CM-08** IF Curator of Destinies is castable THEN cast it even into open counter mana; it cannot be countered. [O]
- **CM-09** IF you hold two counters that can answer the spell THEN use the cheapest that works; use Mana Leak only when the opponent has fewer than 3 untapped mana, and Don't Make a Sound only when they have fewer than 2. [H]

### What to counter and what to let resolve (8 rules)

- **CT-01** IF `stack_spell.kind` is a board wipe or mass bounce THEN counter it. [H]
- **CT-02** IF `stack_spell.kind` is a creature AND `stack_spell.mv` is 5 or more AND you hold Essence Scatter THEN counter it with Essence Scatter. [H]
- **CT-03** IF `stack_spell.kind` is a planeswalker, artifact or enchantment engine AND you hold Negate THEN counter it with Negate. [H]
- **CT-04** IF `stack_spell.kind` is a creature AND `stack_spell.mv` is 3 or less AND it has no strong ability THEN let it resolve; answer it later with bounce, Pongify or Rapid Hybridization. [H]
- **CT-05** IF `stack_spell.kind` is an instant, sorcery or enchantment AND you hold Swan Song AND the spell is a real threat THEN use Swan Song (the opponent gets a 2/2 flying Bird). [O]
- **CT-06** IF `opp_open_mana` after their spell is below 3 AND you hold Mana Leak, or is below 2 AND you hold Don't Make a Sound THEN cast it; they cannot pay. [O]
- **CT-07** IF the spell is the thing their deck needs (the commander, a combo piece, a spell that wins on its own) THEN counter it with your best counter, even Counterspell or Refute. [H]
- **CT-08** IF you must choose between countering a spell and keeping Talrand safe THEN protect Talrand. [H]

### Cost reducers and chaining spells (8 rules)

- **CR-01** IF `reducers` is 1 or more THEN cast the spells whose generic part is 1 first (Deduce, Deliberate, Think Twice, Mana Leak, Essence Scatter): one reducer makes them {U}. [O]
- **CR-02** IF `reducers` is 2 or more THEN cast the spells whose generic part is 2 or 3 first (Brainsurge, Quick Study, Thirst for Discovery, Stock Up, Behold the Multiverse, Tamiyo's Epiphany): a second reducer does nothing for a {1}{U} spell. [O]
- **CR-03** IF you hold Geist of Saint Thalia AND Sapphire Medallion AND `mana` is 3 or more THEN cast Geist first, then Medallion for {1}; either order costs the same 3 mana, but Geist is a flying body. [O]
- **CR-04** IF you hold Mocking Sprite AND `ims_in_hand` is 3 or more THEN cast Sprite before the spells. [H]
- **CR-05** IF you hold Warden of Evos Isle AND you hold two or more fliers whose generic part is 2 or more (Windstorm Drake, Stockman, Mulldrifter, Windreader Sphinx, Curator of Destinies) THEN cast Warden first. [H]
- **CR-06** IF a spell has only colored mana in its cost ({U}, {U}{U}) THEN reducers cannot make it cheaper; do not count it in a reduction plan. [O]
- **CR-07** IF Thunder Drake is on the battlefield AND `spells_cast_this_turn` is 1 AND you hold a castable cheap spell THEN cast it; the second spell puts a +1/+1 counter on Thunder Drake. [O]
- **CR-08** IF you attack with Aven Wind Mage THEN cast instants after blockers are declared, each one is +1/+1 until end of turn. [O]

### Lords and Drakes: sequencing (7 rules)

- **LD-01** IF Patchwork Banner enters THEN name Drake. [O]
- **LD-02** IF `drakes` plus other fliers is 3 or more AND you hold Favorable Winds THEN cast it before you attack; it is cheap and survives a creature wipe. [H]
- **LD-03** IF you hold Windstorm Drake AND you plan to attack this turn THEN cast it before combat; your other fliers get +1/+0. [O]
- **LD-04** IF you hold Cynette, Jelly Drover AND `mana` is 4 or more AND `opp_sweeper_seen` is false THEN cast her; she makes a 1/1 flier on entering and on dying, and your fliers get +1/+1. [O]
- **LD-05** IF Drakes were made this turn THEN do not count them as attackers (summoning sick) unless one carries Lightning Greaves or Swiftfoot Boots. [O]
- **LD-06** IF you hold two lords AND `opp_sweeper_seen` is true THEN cast one and keep the other. [H]
- **LD-07** IF Clinquant Skymage or Ravenhill Flock is on the battlefield AND you hold a draw spell THEN cast it before you attack so the creature grows first. [O]

### Removal and bounce targeting (9 rules)

- **RM-01** IF the target is a creature with an important ability THEN use Pongify or Rapid Hybridization on it (they get a 3/3), not on a small creature. [H]
- **RM-02** IF the target is indestructible, has a "dies" trigger, or can come back from the graveyard THEN use Resculpt (4/4 Elemental) or Zuko's Exile (Clue) instead of a destroy effect. [O]
- **RM-03** IF the target is a big threat AND it is your main phase AND you can pay for it THEN use Ravenform (they get a 1/1 flier). [H]
- **RM-04** IF the target is an aura, an equipment or a token THEN bounce it with Banishing Betrayal; a bounced token is gone for good. [O]
- **RM-05** IF the opponent casts an aura on a creature AND you hold a bounce spell THEN bounce that creature in response; the aura has no legal target and is countered on resolution. [O]
- **RM-06** IF the target is a planeswalker THEN use Banishing Betrayal or Otawara's channel, or counter it on the stack; Repulse and Pongify cannot target it. [O]
- **RM-07** IF a spell targets your creature AND you hold Geistwave THEN bounce your creature in response and draw a card. [O]
- **RM-08** IF the opponent attacks with 2 or more creatures AND you hold Aetherize AND `u_mana` is 4 or more THEN prefer Aetherize over single-target removal (AE-01). [H]
- **RM-09** IF the target is a non-creature engine you want gone for good THEN use Zuko's Exile ({5}, instant) or Resculpt (artifacts); use Banishing Betrayal if they cannot replay it right away. [H]

### Aetherize and instant-speed answers (5 rules)

- **AE-01** IF the opponent declares 2 or more attackers AND you hold Aetherize AND `u_mana` is 4 or more THEN cast it in the declare attackers step; every attacker returns to hand and tokens are gone for good. [O]
- **AE-02** IF a single attacker has power of at least half your `my_life` AND you hold Aetherize AND `u_mana` is 4 or more THEN cast Aetherize. [H]
- **AE-03** IF the opponent's attackers carry auras THEN Aetherize them: the auras fall off and go to the graveyard when the creatures leave. [O]
- **AE-04** IF it is your turn AND you are attacking THEN do not cast Aetherize; it returns your own attackers too. [O]
- **AE-05** IF the opponent attacks with a commander THEN Aetherize returns it to their hand or command zone (their choice), so it costs them mana and tax, not the card. [H]

### Mana and sequencing (8 rules)

- **MS-01** IF you pay for a spell with a generic part THEN pay the generic part with {C} sources (Fountainport, Reliquary Tower, Mind Stone) first and keep Islands for {U}. [O]
- **MS-02** IF you control a legendary creature AND it is the opponent's end step AND you have {1}{U} spare besides Rivendell THEN pay {1}{U} and tap Rivendell to scry 2. [O]
- **MS-03** IF Illvoi Galeblade is targeted by removal or would die AND `mana` is 2 THEN pay {2} and sacrifice it to draw a card. [O]
- **MS-04** IF Spectral Sailor is on the battlefield AND nothing else is castable AND `mana` is 4 or more THEN pay {3}{U} to draw at the opponent's end step. [H]
- **MS-05** IF you hold Mulldrifter AND `mana` is 3 AND you do not need the body THEN evoke it ({2}{U}) for two cards. [H]
- **MS-06** IF `lands_in_play` is 6 or more AND Mind Stone is not needed for mana THEN pay {1}, tap and sacrifice it to draw a card at the opponent's end step. [H]
- **MS-07** IF Arcane Signet is on the battlefield THEN it makes {U} (Talrand's color identity is blue). [O]
- **MS-08** IF you hold Otawara AND `lands_in_play` is 4 or fewer AND no other land is in hand THEN play it as your land drop. [H]

### Hand size and card flow (7 rules)

- **HS-01** IF you control Wizard Class, Proft's Eidetic Memory or Reliquary Tower THEN `no_max_hand` is true; hold counters and cantrips without discarding. [O]
- **HS-02** IF you control Proft's Eidetic Memory AND `cards_drawn_this_turn` is 2 or more THEN at the beginning of combat put its counters on a flier that can attack; Talrand cannot take them if he holds Lightning Greaves. [O]
- **HS-03** IF you hold Thirst for Discovery AND an Island is in your hand THEN discard the Island instead of two cards. [O]
- **HS-04** IF `spock_in_play` is true AND you are about to cast a draw spell AND `lib` is below 20 THEN do not cast it unless it wins the game; below 12 stop drawing. [O]
- **HS-05** IF `spock_in_play` is true AND `lib` is 25 or more THEN count Brainstorm as six cards and Brainsurge as eight before you put two back. [O]
- **HS-06** IF you hold Chart a Course THEN cast it after combat on a turn you attacked. [O]
- **HS-07** IF you must discard to Anthropological Mission or a loot THEN discard a land you do not need, then an uncastable big spell. [H]

### Combat (10 rules)

- **C-01** IF `(sum of the power of your ready fliers) - (sum of the power of the N largest of them)` is `opp_life` or more, where N is `opp_fliers_or_reach` THEN attack with all of them. Fliers are blocked only by fliers and reach creatures. [O]
- **C-02** IF C-01 fails AND `opp_fliers_or_reach` is 0 THEN attack with every ready flier except one you keep as a blocker. [H]
- **C-03** IF C-01 fails AND `opp_fliers_or_reach` is 1 or more THEN attack only with fliers whose toughness is above the biggest power among those blockers. [H]
- **C-04** IF `opp_attack_power` is `my_life` or more THEN keep enough untapped blockers home that the damage you take stays below `my_life`. [H]
- **C-05** IF you attack AND you hold Aven Wind Mage THEN cast instants after blockers are declared (CR-08). [O]
- **C-06** IF Windreader Sphinx is on the battlefield AND any creature with flying attacks (yours or theirs) THEN draw a card (it is a "may"; apply HS-04 first). [O]
- **C-07** IF Sphinx of False Conclusions attacks THEN loot when it attacks (draw, then discard). [O]
- **C-08** IF the opponent has exactly one untapped flier or reach blocker AND you hold Faebloom Trick AND `mana` is 3 THEN cast it before combat and tap that blocker, then attack. [O]
- **C-09** IF C-01 would pass if `opp_untapped_creatures` were 0 AND you hold Cryptic Command AND `u_mana` is 3 or more AND `mana` is 4 or more THEN cast it before combat, choosing "tap all creatures your opponents control" plus a draw, then attack with everything. [O]
- **C-10** IF the opponent will attack next turn AND you hold Aetherize THEN keep four {U} open instead of tapping out. [H]

### Responding to removal and board wipes (7 rules)

- **R-01** IF an opponent's spell targets a creature you control AND you hold Geistwave, Banishing Betrayal or Repulse THEN bounce it in response; Geistwave and Repulse also draw a card. [O]
- **R-02** IF an opponent casts a board wipe AND you hold a counter you can pay for THEN counter it (CT-01). [H]
- **R-03** IF a board wipe will resolve AND you hold flash creatures THEN keep them in hand and cast them at the next end step. [H]
- **R-04** IF `opp_sweeper_seen` is true AND you control three or more creatures THEN stop casting creatures; use instants for Drakes instead. [H]
- **R-05** IF the opponent forces a sacrifice (an edict) AND you control a Drake or a Faerie THEN sacrifice the weakest token, not Talrand. [O]
- **R-06** IF a wipe resolved AND `drakes` is 0 THEN rebuild with your cheapest instants at the opponent's end step (one Drake per instant). [H]
- **R-07** IF the removal is a sweeper or an edict THEN do not spend mana on equipment to save the creature; shroud and hexproof stop only targeting. [O]

### Matchup overrides (17 rules)

These change the defaults above. Each fires once the opponent's cards show it, or from the opposing commander's dossier.

**Aggro or voltron**

- **X-AG-1** IF the opponent is an aggro or voltron deck THEN keep Aetherize, Mana Leak or a flash blocker ready on turns 3 to 5, and do not tap out for Talrand until you can protect him. [H]
- **X-AG-2** IF the opponent casts an aura or equipment on a creature THEN bounce the creature in response (RM-05). [O]
- **X-AG-3** IF the opponent has a haste creature THEN keep `u_mana` of 4 open for Aetherize and a flash blocker. [H]

**Ramp and big creatures**

- **X-RP-1** IF the opponent is a ramp deck THEN keep Essence Scatter, Counterspell and Refute for their first big spell and let their ramp spells resolve. [H]
- **X-RP-2** IF the opponent controls a creature with mana value 5 or more THEN use Pongify, Rapid Hybridization or Ravenform on it. [H]

**Control and sweepers**

- **X-CT-1** IF the opponent is a control deck THEN cast spells at their end step, hold creatures, and cast Curator of Destinies when they tap out. [H]
- **X-CT-2** IF `opp_sweeper_seen` is true THEN follow R-04. [H]

**Combo or engine**

- **X-CB-1** IF the opponent is a combo or engine deck THEN keep your best counter for the key piece and use Banishing Betrayal or Zuko's Exile on the engine. [H]

**Graveyard decks**

- **X-GY-1** IF the opponent is a graveyard or reanimator deck THEN counter the reanimation spell; there is no graveyard hate in this list. [H]
- **X-GY-2** IF a creature came back from the graveyard THEN use Resculpt or Zuko's Exile (exile, not destroy). [O]

**Hexproof or ward**

- **X-HX-1** IF the opponent controls a hexproof or shroud creature THEN use Aetherize, Cryptic Command's tap mode or counters; do not aim bounce or removal at it. [O]
- **X-HX-2** IF the opponent controls a ward creature THEN pay the ward cost on top of your spell, or use Aetherize. [O]

**Fliers and reach**

- **X-FL-1** IF the opponent controls fliers or reach creatures THEN remove them with Pongify, Rapid Hybridization or Resculpt before you attack. [H]

**Tokens and go-wide**

- **X-SW-1** IF the opponent has many tokens THEN save Aetherize and Cryptic Command (tap all their creatures) for their big attack. [O]

**Planeswalkers**

- **X-PW-1** IF the opponent controls a planeswalker THEN use Banishing Betrayal or Otawara's channel, or attack it with Drakes. [O]

**Blue mirror**

- **X-BL-1** IF the opponent has two or more untapped blue sources THEN cast your spells at their end step and use the CM-07 bait. [H]
- **X-BL-2** IF the opponent counters your spell THEN the Drake still arrives; keep casting. [O]

## Decklist (Arena import)
<!-- auto:decklist:start (sync rewrites this block from your Arena deck; paste into Arena > Import) -->
```
About
Name Brawl - Talrand

Commander
1 Talrand, Sky Summoner

Deck
1 Accumulate Wisdom
1 Aetherize
1 Anthropological Mission
1 Arcane Signet
1 Aven Wind Mage
1 Banishing Betrayal
1 Behold the Multiverse
1 Brainstorm
1 Brainsurge
1 Buzz Bots
1 Chart a Course
1 Clinquant Skymage
1 Cloudkin Seer
1 Consider
1 Counterspell
1 Cryptic Command
1 Curate
1 Curator of Destinies
1 Cynette, Jelly Drover
1 Deduce
1 Deliberate
1 Don't Make a Sound
1 Essence Scatter
1 Faebloom Trick
1 Favorable Winds
1 Fountainport
1 Frogify
1 Geist of Saint Thalia
1 Geistwave
1 Illvoi Galeblade
29 Island
1 Lightning Greaves
1 Mana Leak
1 Mind Stone
1 Mischievous Mystic
1 Mocking Sprite
1 Mr. Spock, Science Officer
1 Mulldrifter
1 Negate
1 Opt
1 Otawara, Soaring City
1 Patchwork Banner
1 Ponder
1 Pongify
1 Proft's Eidetic Memory
1 Quick Study
1 Rapid Hybridization
1 Ravenform
1 Ravenhill Flock
1 Refute
1 Reliquary Tower
1 Repulse
1 Resculpt
1 Rivendell
1 Sapphire Medallion
1 Sleight of Hand
1 Spectral Sailor
1 Sphinx of False Conclusions
1 Stock Up
1 Stockman, Mad Fly-entist
1 Swan Song
1 Swiftfoot Boots
1 Tamiyo's Epiphany
1 Think Twice
1 Thirst for Discovery
1 Three Steps Ahead
1 Thunder Drake
1 Treasure Cruise
1 Warden of Evos Isle
1 Windreader Sphinx
1 Windstorm Drake
1 Wizard Class
1 Zuko's Exile
```
<!-- auto:decklist:end -->

## Mana
<!-- auto:mana:start (rebuilt by sync when the list changes; hand notes go below the end marker) -->
**Colors:** blue. **Land drops:** 33 of 101 cards (33 lands).

**Sources per color** (cards that can make it; lands / other). A fetchland counts for every color it can find, including typed duals like Sacred Foundry.

| Color | Lands | Dorks, rocks, other | Total |
|---|---|---|---|
| blue (U) | 31 | 2 | 33 |
| colorless (C) | 2 | 1 | 3 |

**Mana by turn** (if you hit every land drop; ramp columns assume you draw and cast that piece). This deck has no one-mana ramp, so the turn-1 dork column equals lands only.

| Turn | Lands only | + turn-1 dork | + turn-2 ramp | + both | Odds of having hit every land drop (play / draw) |
|---|---|---|---|---|---|
| 1 | 1 | 1 | 1 | 1 | 94% / 96% |
| 2 | 2 | 2 | 2 | 2 | 80% / 86% |
| 3 | 3 | 3 | 4 | 4 | 61% / 70% |
| 4 | 4 | 4 | 5 | 5 | 42% / 51% |
| 5 | 5 | 5 | 6 | 6 | 26% / 34% |

Early ramp: 0 one-mana pieces (chance of one in your opening 7: 0%), 2 pieces at 2 mana or less (chance of one by turn 2 on the play: 15%).

**Every mana source:**

| Card | Qty | Kind | Makes | Amount | Enters | Note |
|---|---|---|---|---|---|---|
| Fountainport | 1 | land | C | 1 | untapped |  |
| Island | 29 | land | U | 1 | untapped |  |
| Otawara, Soaring City | 1 | land | U | 1 | untapped |  |
| Reliquary Tower | 1 | land | C | 1 | untapped |  |
| Rivendell | 1 | land | U | 1 | conditional |  |
| Arcane Signet | 1 | rock | U | 1 | untapped |  |
| Mind Stone | 1 | rock | C | 1 | untapped |  |
| Patchwork Banner | 1 | rock | U | 1 | untapped |  |

<details><summary>Machine data (dashboard)</summary>

```json
{"colors":["U"],"deck_size":101,"lands":33,"land_drops":33,"sources":[{"card":"Fountainport","kind":"land","makes":["C"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1},{"card":"Island","kind":"land","makes":["U"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":29},{"card":"Otawara, Soaring City","kind":"land","makes":["U"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1},{"card":"Reliquary Tower","kind":"land","makes":["C"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1},{"card":"Rivendell","kind":"land","makes":["U"],"amount":1,"enters":"conditional","restricted":false,"note":"","qty":1},{"card":"Arcane Signet","kind":"rock","makes":["U"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1},{"card":"Mind Stone","kind":"rock","makes":["C"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1},{"card":"Patchwork Banner","kind":"rock","makes":["U"],"amount":1,"enters":"untapped","restricted":false,"note":"","qty":1}],"ramp":[],"by_color":{"U":{"lands":31,"other":2},"C":{"lands":2,"other":1}},"combos":{},"odds":{"play":{"1":0.944,"2":0.805,"3":0.614,"4":0.422,"5":0.263},"draw":{"1":0.963,"2":0.86,"3":0.697,"4":0.513,"5":0.343}},"accel":{"one_drop_ramp":0,"two_or_less_ramp":2,"p_one_drop_in_opener":0,"p_two_or_less_by_t2_play":0.153},"turns":[{"turn":1,"lands_only":1,"with_turn1_dork":1,"with_turn2_ramp":1,"with_both":1},{"turn":2,"lands_only":2,"with_turn1_dork":2,"with_turn2_ramp":2,"with_both":2},{"turn":3,"lands_only":3,"with_turn1_dork":3,"with_turn2_ramp":4,"with_both":4},{"turn":4,"lands_only":4,"with_turn1_dork":4,"with_turn2_ramp":5,"with_both":5},{"turn":5,"lands_only":5,"with_turn1_dork":5,"with_turn2_ramp":6,"with_both":6}],"devotion":{"U":31},"specials":[]}
```

</details>
<!-- auto:mana:end -->

Hand-written mana notes (do not put these inside the auto block):

- **This is mono-blue.** 29 Islands plus Rivendell and Otawara make {U}. Fountainport and Reliquary Tower make only {C}, so the auto panel shows 31 blue lands and 2 colorless ones. Counterspell ({U}{U}), Refute ({1}{U}{U}) and Cryptic Command ({1}{U}{U}{U}) need blue mana; do not count the colorless lands for them.
- **Three rocks:** Arcane Signet makes {U} (Talrand's color identity is blue), Mind Stone makes {C}, and Patchwork Banner makes one mana of any color for three mana and also buffs Drakes. A rock on turn 2 means four mana on turn 3, so Talrand can come down a turn early.
- **Rivendell** enters tapped unless you control a legendary creature (Talrand, Geist of Saint Thalia, Mr. Spock, Cynette, Stockman). Play it on turn 1 only when you have nothing to cast. Once you control a legendary creature it can also scry 2 for {1}{U} and tap.
- **Otawara, Soaring City** is a land that can also bounce a permanent ({3}{U}, discard; cheaper for each legendary creature). Hold it when you have enough other lands. It is an ability, so it does not make a Drake.
- **Reliquary Tower** gives you no maximum hand size, which matters with this much card draw. It is colorless, so play it when you do not need {U} that turn.
- **Fountainport** is a late-game mana sink: {3}, {T} and 1 life for a Fish; {4}, {T} for a Treasure; {2}, {T}, sacrifice a token to draw.
- **33 lands plus 3 rocks plus about 25 cantrips** is on the high side of mana. With Thirst for Discovery you can discard a basic Island instead of two cards, and Stockman can cycle for an Island.
- **Cost reducers only remove generic mana.** See the cost table near the top. Counterspell and the one-mana spells cannot be reduced at all.


## Role breakdown
<!-- auto:roles:start (rebuilt by sync when the list changes) -->
Nonland cards: 68. Creatures: 20. Average mana value (nonland): 2.72.

| Role | Count |
|---|---|
| Card draw | 22 |
| Creature | 20 |
| Other | 12 |
| Removal | 6 |
| Ramp | 3 |
| Equipment | 2 |
| Token maker | 1 |
| Enchantment | 1 |
| Artifact | 1 |

**Mana value curve** (nonland; X counted as 0):

| MV | Cards | |
|---|---|---|
| 0 | 0 |  |
| 1 | 12 | ############ |
| 2 | 25 | ######################### |
| 3 | 14 | ############## |
| 4 | 10 | ########## |
| 5 | 4 | #### |
| 6 | 1 | # |
| 7+ | 2 | ## |

| Card | Role | MV | What it does |
|---|---|---|---|
| Sapphire Medallion | Artifact | 2 | Blue spells you cast cost {1} less to cast. |
| Brainstorm | Card draw | 1 | Draw three cards, then put two cards from your hand on top of your library in any order. |
| Consider | Card draw | 1 | Surveil 1. / Draw a card. |
| Opt | Card draw | 1 | Scry 1. / Draw a card. |
| Ponder | Card draw | 1 | Look at the top three cards of your library, then put them back in any order. You may shuffle. / Draw a card. |
| Three Steps Ahead | Card draw | 1 | Spree / + {1}{U} — Counter target spell. / + {3} — Create a token that's a copy of target artifact or creature you control. / + {2} — Draw two cards, then discard a card. |
| Wizard Class | Card draw | 1 | / You have no maximum hand size. / {2}{U}: Level 2 / When this Class becomes level 2, draw two cards. / {4}{U}: Level 3 / Whenever you draw a card, put a +1/+1 counter… |
| Chart a Course | Card draw | 2 | Draw two cards. Then discard a card unless you attacked this turn. |
| Curate | Card draw | 2 | Surveil 2. / Draw a card. |
| Deduce | Card draw | 2 | Draw a card. Investigate. |
| Deliberate | Card draw | 2 | Scry 2, then draw a card. |
| Geistwave | Card draw | 2 | Return target nonland permanent to its owner's hand. If you controlled that permanent, draw a card. |
| Proft's Eidetic Memory | Card draw | 2 | When Proft's Eidetic Memory enters, draw a card. / You have no maximum hand size. / At the beginning of combat on your turn, if you've drawn more than one card this… |
| Think Twice | Card draw | 2 | Draw a card. / Flashback {2}{U} |
| Anthropological Mission | Card draw | 3 | Whenever you cast a noncreature spell, put a quest counter on this enchantment. Draw a card. Then discard a card unless this enchantment has three or more quest… |
| Quick Study | Card draw | 3 | Draw two cards. |
| Refute | Card draw | 3 | Counter target spell. Draw a card, then discard a card. |
| Repulse | Card draw | 3 | Return target creature to its owner's hand. / Draw a card. |
| Thirst for Discovery | Card draw | 3 | Draw three cards. Then discard two cards unless you discard a basic land card. |
| Behold the Multiverse | Card draw | 4 | Scry 2, then draw two cards. / Foretell {1}{U} |
| Cryptic Command | Card draw | 4 | Choose two — / • Counter target spell. / • Return target permanent to its owner's hand. / • Tap all creatures your opponents control. / • Draw a card. |
| Tamiyo's Epiphany | Card draw | 4 | Scry 4, then draw two cards. |
| Treasure Cruise | Card draw | 8 | Delve / Draw three cards. |
| Illvoi Galeblade | Creature | 1 | Flash / Flying / {2}, Sacrifice this creature: Draw a card. |
| Spectral Sailor | Creature | 1 | Flash / Flying / {3}{U}: Draw a card. |
| Buzz Bots | Creature | 2 | Flying, vigilance / When this creature dies, draw a card. |
| Geist of Saint Thalia | Creature | 2 | Flying / Noncreature spells you cast cost {1} less to cast. |
| Mischievous Mystic | Creature | 2 | Flying / Whenever you draw your second card each turn, create a 1/1 blue Faerie creature token with flying. |
| Aven Wind Mage | Creature | 3 | Flying / Whenever you cast an instant or sorcery spell, this creature gets +1/+1 until end of turn. |
| Cloudkin Seer | Creature | 3 | Flying / When this creature enters, draw a card. |
| Mocking Sprite | Creature | 3 | Flying / Instant and sorcery spells you cast cost {1} less to cast. |
| Warden of Evos Isle | Creature | 3 | Flying / Creature spells with flying you cast cost {1} less to cast. |
| Clinquant Skymage | Creature | 4 | Flying / Whenever you draw a card, put a +1/+1 counter on this creature. |
| Cynette, Jelly Drover | Creature | 4 | When Cynette enters or dies, create a 1/1 blue Jellyfish creature token with flying. / Creatures you control with flying get +1/+1. |
| Mr. Spock, Science Officer | Creature | 4 | If you would draw a card, draw two cards instead. |
| Ravenhill Flock | Creature | 4 | Flying / Whenever you draw a card, put a +1/+1 counter on this creature. |
| Sphinx of False Conclusions | Creature | 4 | Flash / Flying / Whenever this creature attacks, draw a card, then discard a card. / When this creature dies, if it isn't a token, create a token that's a copy of it. |
| Thunder Drake | Creature | 4 | Flying / Whenever you cast your second spell each turn, put a +1/+1 counter on this creature. |
| Mulldrifter | Creature | 5 | Flying / When this creature enters, draw two cards. / Evoke {2}{U} |
| Stockman, Mad Fly-entist | Creature | 5 | Flying / When Stockman enters, draw a card, then discard a card. / Islandcycling {2} |
| Windstorm Drake | Creature | 5 | Flying / Other creatures you control with flying get +1/+0. |
| Curator of Destinies | Creature | 6 | This spell can't be countered. / Flying / When this creature enters, look at the top five cards of your library and separate them into a face-down pile and a face-up… |
| Windreader Sphinx | Creature | 7 | Flying / Whenever a creature with flying attacks, you may draw a card. |
| Favorable Winds | Enchantment | 2 | Creatures you control with flying get +1/+1. |
| Lightning Greaves | Equipment | 2 | Equipped creature has haste and shroud. / Equip {0} |
| Swiftfoot Boots | Equipment | 2 | Equipped creature has hexproof and haste. / Equip {1} |
| Sleight of Hand | Other | 1 | Look at the top two cards of your library. Put one of them into your hand and the other on the bottom of your library. |
| Swan Song | Other | 1 | Counter target enchantment, instant, or sorcery spell. Its controller creates a 2/2 blue Bird creature token with flying. |
| Accumulate Wisdom | Other | 2 | Look at the top three cards of your library. Put one of those cards into your hand and the rest on the bottom of your library in any order. Put each of those cards into… |
| Banishing Betrayal | Other | 2 | Return target nonland permanent to its owner's hand. Surveil 1. |
| Counterspell | Other | 2 | Counter target spell. |
| Don't Make a Sound | Other | 2 | Counter target spell unless its controller pays {2}. If they do, surveil 2. |
| Essence Scatter | Other | 2 | Counter target creature spell. |
| Mana Leak | Other | 2 | Counter target spell unless its controller pays {3}. |
| Negate | Other | 2 | Counter target noncreature spell. |
| Brainsurge | Other | 3 | Draw four cards, then put two cards from your hand on top of your library in any order. |
| Stock Up | Other | 3 | Look at the top five cards of your library. Put two of them into your hand and the rest on the bottom of your library in any order. |
| Aetherize | Other | 4 | Return all attacking creatures to their owner's hand. |
| Arcane Signet | Ramp | 2 | {T}: Add one mana of any color in your commander's color identity. |
| Mind Stone | Ramp | 2 | {T}: Add {C}. / {1}, {T}, Sacrifice this artifact: Draw a card. |
| Patchwork Banner | Ramp | 3 | As this artifact enters, choose a creature type. / Creatures you control of the chosen type get +1/+1. / {T}: Add one mana of any color. |
| Pongify | Removal | 1 | Destroy target creature. It can't be regenerated. Its controller creates a 3/3 green Ape creature token. |
| Rapid Hybridization | Removal | 1 | Destroy target creature. It can't be regenerated. That creature's controller creates a 3/3 green Frog Lizard creature token. |
| Frogify | Removal | 2 | Enchant creature / Enchanted creature loses all abilities and is a blue Frog creature with base power and toughness 1/1. |
| Resculpt | Removal | 2 | Exile target artifact or creature. Its controller creates a 4/4 blue and red Elemental creature token. |
| Ravenform | Removal | 3 | Exile target artifact or creature. Its controller creates a 1/1 blue Bird creature token with flying. / Foretell {U} |
| Zuko's Exile | Removal | 5 | Exile target artifact, creature, or enchantment. Its controller creates a Clue token. |
| Faebloom Trick | Token maker | 3 | Create two 1/1 blue Faerie creature tokens with flying. When you do, tap target creature an opponent controls. |
<!-- auto:roles:end -->

## Watchlist

- **Pending cut (list is 102, Brawl is 100):** Frogify (an Aura, so no Drake) and Quick Study (the weakest of the three-mana draw spells) were suggested. Steve has not answered. If he keeps both, Deduce is the next weakest draw spell. Nothing in the rules above depends on those two cards.
- **Commit // Memory** is not on Arena and was removed from the list.
- **Into the Roil and Unsummon** came out earlier. Into the Roil only draws a card if you pay the kicker (4 mana). Steve prefers a one-mana instant bounce, so Unsummon-style cards can come back if a slot opens.
- **Considered, not in the list:** Sprite Noble (3-mana flier that pumps other fliers), Icon of Ancestry (Drake lord that also digs), Folio of Fancies (helps opponents), Triskaidekaphile (13-card-hand win), Eaten by Piranhas (an Aura, no Drake). Coat of Arms is not on Arena. Vanquisher's Banner and Door of Destinies only help spells you cast, not tokens.
- **Mr. Spock decking watch:** with Spock out, every draw is doubled. Count your library before you cast Brainstorm, Brainsurge or Treasure Cruise.

## Change log
<!-- machine: newest first. Sync adds an entry when the Arena list changes; add the reason by hand. -->
### 2026-12-06: full play guide written
- Hand-written sections filled in from the template, following the Historic Nylea's Oracle guide: plan, how Talrand works, mulligan rules that count cheap cantrips and interaction as plays, key cards with pictures, sequencing, threats, matchup priors, and the "Decision rules (play-by-state)" section. Card text checked against Scryfall the same day. Auto blocks left as generated from the imported list.

### 2026-12-06: file created by sync
- Decklist backed up from the Arena log.

## Game log
<!-- machine: append one YAML item per game under `games:`. Keys: see decks/_TEMPLATE.md. -->
```yaml
games: []
```

## Open questions / tuning ideas

- Which two cards leave the list? The suggestion is Frogify and Quick Study; the list is 102 as pasted.
- After 10 to 15 Brawl games in the Field Guide log, revisit the 33 lands plus 3 rocks count against how often the hand has too many or too few lands.
- Does Mr. Spock earn his slot? He doubles draws, but he can deck you. Log how often you stop drawing because of the library count.
- Lightning Greaves versus Swiftfoot Boots on Talrand: which one actually gets used? Greaves stops your own targeting, Boots costs {1} to equip.
- The mulligan rules assume casual Brawl's free first mulligan (from the other Brawl guides in this repo). Confirm for the queue Steve plays.
