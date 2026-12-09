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

Names are `exile:<system>/<beat>`. With no adapter installed every call does nothing. The Punchy adapter
(`compat/punchy`, lane 1 below) installs the sink and forwards to `punchy.api.PunchyApi` (moments, conditions,
`playClip`; Moves' third-person clip call where the API offers one). Server-side actions reach the client by the
feedback packet the system already sends (sound, particles, a panel update); add the `Moves` call there.

## Where clips and rules live

Everything is in Exile Core's resources (a mod jar is a resource pack), one folder and one rule file per lane,
so lanes never edit each other's files:

| What | Path |
|---|---|
| First-person clips | `assets/exile/punchy/animations/<lane>/*.json` |
| First-person rules | `assets/exile/punchy_rules/<lane>.json` (selectors, `when`, `on: exile:...` moments) |
| Third-person clips | `assets/punchy_moves/animations/exile/<lane>/*.json` (later path wins over Fluid & Foolish's same-named clip) |
| Third-person compat | `assets/punchy_moves/compat/exile_<lane>.json` (`"format_version": 2`; one error drops the whole file) |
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
- **Multiplayer:** Moves computes poses on each client; what others see is the open question in lane 1's issue.

## Lanes

| Lane | Owns | Issue |
|---|---|---|
| 1. Adapter and hands | `compat/punchy/` (Java adapter, `compileOnly` Punchy API), `punchy_rules/hands.json`, first-person rules for Tinkers tools and weapons (Better Combat `melee_combo`), food, drink, alchemy flasks; Not Enough Animations' overlap | [#2883](https://github.com/cybersicilian/exilecraft/issues/2883) |
| 2. Work and crafting | stations, multiblock control plates, kitchen, chemistry bench, gem cutting, smithing, farming and husbandry verbs, NPC artisans (same clips on folk) | [#2884](https://github.com/cybersicilian/exilecraft/issues/2884) |
| 3. Combat and magic | guns (aim by skill, recoil, reload, chamber), bows and throws, spells, shields, Vampirism and Werewolves forms and feeds | [#2885](https://github.com/cybersicilian/exilecraft/issues/2885) |
| 4. Moving and living | vehicles, riding, climbing, swimming, carrying, sleeping, sitting, emotes and faces by species, Companies' greetings | [#2886](https://github.com/cybersicilian/exilecraft/issues/2886) |
