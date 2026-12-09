# Body animation: Punchy! and Punchy! Moves

Ian, 2026-12-08: "With punchy, we'll need to fan out and season the animation improvements across all systems."

Two client mods animate the player: **Punchy!** (first person: hands, held items) and **Punchy! Moves** (third person:
whole body, a framing camera, emotes, faces). Moves ships no clips; **Fluid & Foolish** (a resource pack) is its
base set. Ours season every Exile system on top of that base, so a forge strike, a reload, a ladle stir or a
vampire's feed reads on the body.

## How a system asks for animation

Systems never name an animation mod. They call `com.cybersicilian.exile_core.anim.Moves` (Exile Core, client side):

- `Moves.moment("forge/hammer_strike")`: a one-off beat of an action.
- `Moves.condition("station/at_anvil", true)` ... `false`: a state that holds (working a station, carrying, a form).
- `Moves.play("emote/bow")`: a named clip, for actions with no moment of their own.

Names are `exile:<system>/<beat>`. A clip asked for by `Moves.play("hands/ledger_shut")` is the clip named
`exile.hands.ledger_shut` (namespace, then the path with `/` as `.`); clip names are global text in Punchy!, so
every lane names its clips `exile.<lane>.<beat>`. With no adapter installed every call does nothing. The Punchy adapter
(`compat/punchy`, lane 1 below) installs the sink and forwards to `punchy.api.PunchyApi` (moments, conditions,
`playClip`; Moves' third-person clip call where the API offers one). Server-side actions reach the client by the
feedback packet the system already sends (sound, particles, a panel update); add the `Moves` call there.

## Where clips and rules live

Everything is in Exile Core's resources (a mod jar is a resource pack), one folder and one rule file per lane,
so lanes never edit each other's files:

| What | Path |
|---|---|
| First-person clips | `assets/exile/punchy/animations/<lane>/*.json` |
| First-person rules | `assets/exile/punchy_rules/<lane>.json` (`{"rules": [...]}`: `kind`, `conditions`, `moments`, `camera_kicks`; rules cannot bind clips) |
| First-person compat | `assets/punchy/compat/exile_<lane>.json`: item groups (`match` by `tags`/`items`), `customAnimation` (attack, mining, useItem, eating, drinking, `triggerable` with `"on": "exile:..."`), `betterCombat` `melee_combo`. Punchy! reads compat only under `assets/punchy/` or `assets/minecraft/`, never the `exile` namespace |
| Third-person clips | `assets/punchy_moves/animations/exile/<lane>/*.json` (later path wins over Fluid & Foolish's same-named clip) |
| Third-person compat | `assets/punchy_moves/compat/exile_<lane>.json` (`"format_version": 2`; one error drops the whole file). Groups are Moves' fixed names (PICKAXE, SWORD, CONSUMABLE, ...) chosen by vanilla tags; anything else goes under `items` by exact id. Moves cannot hear `exile:` moments or conditions |
| Faces | `assets/punchy_moves/faces/looks/exile_*`, `shapes/exile_*` |

Clips are Bedrock `"format_version": "1.8.0"` keyframes; Punchy! Studio (F6, Ctrl+E) exports them, and its
Blockbench rig export takes the look kit's species bodies.

## Rules every clip follows

- **Verbs, readable from afar:** the clip shows the action's own motion (strike, stir, crank, chamber), with a
  wind-up before any blow, as the boss rule asks of bosses.
- **Body follows species:** third-person clips play on the species' body (`Wearer`, the look kit); a clip that
  only fits a human proportion is wrong. Check tall, short and tailed bodies.
- **Diegetic:** no clip replaces a panel or tell; it adds weight to one.
- **Seasoned, not loud:** short clips, small sway; Fluid & Foolish's idles stay the base.
- **Cheap:** no per-tick allocation in callers; a moment is one call at the beat.
- **Multiplayer:** see "Who sees what" below: a clip others should see must ride state the server already shares.

## Who sees what (#2883, from the Punchy! wiki, 2026-12-09)

- **First person (Punchy!)** is only ever your own view. Nothing is sent to the server.
- **Third person (Moves)** is a client mod and sends nothing either. Each client poses every player it can see, with
  its own packs, from what the game already shares: the held item, swinging, using an item (eating, drinking, a bow
  drawn), sneaking, swimming, riding. The pack ships Moves and Exile Core to everyone, so all players see each
  other's held-item clips (our `items` entries: Tinkers mining, flask swigs) and Better Combat attacks mapped in
  `better_combat.animations`. Moves' own `attack` list and hurt clips play on your own player only; emotes are
  never sent.
- **`Moves.moment`, `condition` and `play` are local.** They animate your own first-person hands; other players
  never see them, and Moves (third person) cannot hear them. A beat others must see (a forge strike, a ladle stir)
  has to show as shared state (a swing, item use, a pose) or come from a server packet to watchers; the gap is
  [#2893](https://github.com/cybersicilian/exilecraft/issues/2893).

## Lane 1: hands (done unbuilt, 2026-12-09)

| Held | First person (`exile.hands.*`) | Third person (Moves) |
|---|---|---|
| Pickaxes (`#minecraft:pickaxes`, Tinkers pickaxe, sledge, vein hammer, pickadze, war pick) | overhand strikes `pick_swing_1/2`, mining `pick_mine` | `pick_mine` (Tinkers ids) |
| Axes (`#minecraft:axes`, hand axe, broad axe, minotaur axe) | `axe_chop`, felling `axe_fell` | `axe_fell` |
| Shovels (`#minecraft:shovels`, mattock, excavator, melting pan) | two-hand `shovel_dig` | `shovel_dig` |
| Hoes (`#minecraft:hoes`, kama, scythe) | `hoe_till` on use | Fluid & Foolish |
| Blades (`#minecraft:swords`, sword, dagger, cleaver, swasher) | `blade_cut_1/2`, `blade_thrust`; Better Combat `melee_combo` | Better Combat's own |
| Flasks and draughts | `flask_raise`, `flask_swig`, `flask_lower` | `flask_swig` |
| Coatings | `coat_rub` (on the blade in the other hand) | Fluid & Foolish |
| Drinks (`#c:drinks`) | `flask_raise`, `sip`, `flask_lower` | Fluid & Foolish |
| The Ledger (a screen, not an item) | condition `exile:ledger/open`; `ledger_shut` on close (`compat/punchy/LedgerHands`) | none |

Code: `compat/punchy/PunchySetup` (client setup, behind `ModList`), `PunchySink` (the API calls). Rules give
Tinkers tools, brews, `#c:foods` and `#c:drinks` their Punchy! kinds. Not Enough Animations is cut: Moves poses
the same arms (DESIGN-CALLS, "Not Enough Animations cut").

## Lanes

| Lane | Owns | Issue |
|---|---|---|
| 1. Adapter and hands | `compat/punchy/` (Java adapter, `compileOnly` Punchy API), `punchy_rules/hands.json`, first-person rules for Tinkers tools and weapons (Better Combat `melee_combo`), food, drink, alchemy flasks; Not Enough Animations' overlap | [#2883](https://github.com/cybersicilian/exilecraft/issues/2883) |
| 2. Work and crafting | stations, multiblock control plates, kitchen, chemistry bench, gem cutting, smithing, farming and husbandry verbs, NPC artisans (same clips on folk) | [#2884](https://github.com/cybersicilian/exilecraft/issues/2884) |
| 3. Combat and magic | guns (aim by skill, recoil, reload, chamber), bows and throws, spells, shields, Vampirism and Werewolves forms and feeds | [#2885](https://github.com/cybersicilian/exilecraft/issues/2885) |
| 4. Moving and living | vehicles, riding, climbing, swimming, carrying, sleeping, sitting, emotes and faces by species, Companies' greetings | [#2886](https://github.com/cybersicilian/exilecraft/issues/2886) |
