# Specialists as data (one townsperson entity, #25)

Every person in a town is the one Commons `townsperson` entity. A **specialist** is a named townsperson whose definition is data. Exile Frontier, and any other mod or datapack, ships definitions at:

```
data/<namespace>/exile/townsfolk/<id>.json
```

Commons loads them on reload. It runs one arrival check at dawn per town (inside `Settlement.step`), and moves the specialist in when the arrival condition holds and a bedroom is free, fed town or not, as in Terraria. Commons owns all town state: ledger, mood, relationships, refusals and trades. Specialist files hold no state.

## Core trades (no specialist file)

Minecraft's base professions are the town's core: farmer, shepherd, fisher, butcher, mason, toolsmith, armorer, weaponsmith, tailor, fletcher, scribe, cartographer and cleric. They need no definition and no progress. When a town has a free bedroom and a trade's work site (its job block, a point of interest, within the town) and nobody there works that trade, a **founder** of it moves in at dawn, after any specialist that is ready. A founder keeps the trade for good: the job market, the watch and migration leave them alone. More hands for a trade still come the Eco way, to a fed, content town, and pick their job by pay.

The set is data: `"core": true` on a profession in `data/<ns>/exile/workplaces/*.json`. The armorer, tailor and cleric work at Exile Core's blast furnace, cauldron and alchemy bench (`exile_commons:armorer`, `tailor`, `cleric` points of interest), because the pack cut the vanilla blocks. The Census Board lists every trade not yet in town with a tick or a cross for the bedroom and the work site.

## Likes (Terraria happiness)

Every kind of townsperson may like or dislike neighbours and land: `"likes"` and `"dislikes"` on a specialist file or a workplaces entry. An entry is a specialist id (`exile_frontier:peddler`), a trade (`fisher`), or a biome tag at the town centre with a leading `#` (`#minecraft:is_ocean`). Each liked kind living in town adds 4 mood (two counted), each disliked one takes 4, and a liked or disliked biome is 6 either way (`town/Affinities`). Mood sets prices, so a happy specialist sells cheaper. These are kinds, not people; Exile Legends' personal traits stack on top.

## Schema

```json
{
  "name": "The Wayfinder",
  "order": 0,
  "slim": true,
  "profession": "scribe",
  "room": "study",
  "work_block": "minecraft:lectern",
  "arrival": { "kind": "always" },
  "service": [
    { "kind": "min_relationship", "level": "friendly" },
    { "kind": "ledger_objective", "objective": "exile_frontier:map_the_reach" }
  ],
  "goods": ["maps", "paper"],
  "wares": [
    { "item": "minecraft:compass", "copper": 60 },
    { "item": "minecraft:spyglass", "copper": 900, "after": "boss/tolling_ring", "per_day": 1 }
  ],
  "likes": ["exile_frontier:peddler", "#minecraft:is_forest"],
  "dislikes": ["#c:is_underground"],
  "dialogue": {
    "greet": ["exile_frontier.wayfinder.greet.1", "exile_frontier.wayfinder.greet.2"],
    "refuse": ["exile_frontier.wayfinder.refuse.1"],
    "bound": ["exile_frontier.wayfinder.bound.1"]
  },
  "bound": null
}
```

The id is the file path: `exile_frontier:wayfinder`.

| Field | Required | Meaning |
|---|---|---|
| `name` | yes | Display name. A lang key also works. |
| `order` | no | Arrival priority, default 100. At dawn the lowest `order` whose condition holds moves in; one specialist per town per dawn. Frontier: Wayfinder 0, Peddler 10, Realtor 12, Mender 20, Archivist 30, Mechanist 40. |
| `slim` | no | `true` gives them the slender body, `false` the broad one; without it, whichever their id says. Their look and clothes are `people` in `assets/<ns>/exile_looks/*.json`, by this id (docs/townsfolk-and-merchants.md, Looks); without one they look like anyone of their trade. |
| `profession` | no | A Commons profession id. It sets what they produce and which skill they level. If it's missing, they don't work a job and only provide service. |
| `room` | no | The room type they need, default `bedroom`. Any other value is a Commons `RoomType` id the town must have. |
| `work_block` | no | A block that must be in that room. It must have a block entity, because Core's `RoomSummaries` only reports those (for example a lectern or a crafter, not a smithing table). |
| `arrival` | yes | `{"kind":"always"}`, or `{"kind":"flag","flag":"boss/foundry_keeper"}` (a world flag: Frontier's own, or Commons' `killed/<mod>` and `killed/<mod>:<creature>`, set when a player kills a `#c:bosses` creature), or `{"kind":"holding","items":["minecraft:compass"]}` (an online player standing inside the town holds one at dawn). Add `"with": ["exile_frontier:peddler"]` for specialists who must already live there. |
| `service` | no | `ServiceGate` conditions; all must hold for them to trade or serve. Kinds: `min_relationship` (`level`), `ledger_objective` (`objective`), `town_stock` (`commodity`, `amount`), `not_hostile`. |
| `goods` | no | Commodity ids they sell from the town's stock in their own trade window, at the market's price. |
| `wares` | no | Their own stock, Terraria style: `item`, `count` (default 1), `copper` (base price, before the price level and their mood), `after` (a progression flag that opens it; none means from the start), `per_day` (sales a day per town, default 4), `components` (item components as JSON, e.g. `{"enderio:conduit": "exile_core:red_wire"}`), `native` (a `#biome` tag where it grows wild: not sold in a town there). Coins paid go to the town's treasury. |
| `verb` | no | Their one verb besides keeping shop, by `id` (below), with its settings: `tag`, `exclude`, `items`, `copper`, `per_day`, `rewards` (wares). |
| `likes`, `dislikes` | no | Neighbour kinds and `#biome` tags, as above. |
| `dialogue` | no | Lang keys per situation: `greet`, `refuse`, `bound`. A random line is picked. |
| `bound` | no | See below. |
| `needs` | no | How much each need counts toward their mood, as a multiplier on everyone's weights: `{"safety": 2, "food": 0.5}`. Keys `food`, `home`, `work`, `safety`, `community`, each 0 to 10, default 1. The weights are normalised, so mood stays 0 to 100; a weighted need drags mood (and so staying or leaving) more. |

## Talking (Terraria's talk box)

Right-clicking a townsperson opens a box at the top of the screen with their line (a specialist's `greet` lines,
else a townsperson's) and a row of buttons: **Shop** (when they have offers), their verb's button (a specialist with
a `verb`), **Happiness** (their mood, the neighbour they like or dislike most, and the land) and **Close**. Number keys
press buttons. They stand still and face you while you talk. The box is Exile Core's `Talk` (any entity implementing
`Talker` can use it); Commons' side is `world/TownTalk`.

## Moving town

A specialist living in a town has a **Move to another town** button for a member of that town (`Town.member`) or
anyone at `friendly` or better with them. It sends the lodge's board (`LodgingNetwork.Board`, `Lodgings.choices`);
the pick comes back on `LodgingNetwork.Place`, which `world/Relocations.place` answers first and `Lodgings.place`
otherwise. The same `Townsperson` record moves (its id, skills, purse and relationships), the old town's
`specialistReturnDay` is set `Relocations.AWAY_DAYS` (30) ahead, and their body is respawned at the new town by the
daily step. A keeper at a post is never offered the button.

## Verbs

A verb is one button in the talk box. Pressing it does the verb and their answer replaces the line. Other mods add
verbs with `Verbs.register(id, verb)`.

| Verb | Who | Button | What it does | Settings |
|---|---|---|---|---|
| `exile_commons:guide` | Wayfinder | Help | Names the pinned lead, else the earliest open one (act, then order), and its first step not done, holding up the step's sketch. | none |
| `exile_commons:mend` | Mender | Heal | The button shows the fee in coins; pressing it pays and heals every part in full, curing what a town healer cures (Exile Core `ExileBody.mend`). | `copper` a point of missing health (default 2); a sickness costs ten times that |
| `exile_commons:study` | Archivist | Study | Takes a creature's drop you hold and adds a study of that creature to your bestiary (the page with fewest studies when several share it). Drops come from each page's `drops` loot table. | none |
| `exile_commons:fish_request` | Angler | Quest | One fish a day per town from `tag` (its `tag/<region>` where the town lies in a fishing region, #1182) less `exclude` and fish out of season there, never yesterday's; the Ledger's Fish page shows the nearest town's. Bring it once a day for `copper` from the treasury and the day's `rewards` item. | `tag`, `exclude`, `copper`, `rewards` |
| `exile_commons:read_air` | Herbalist | Status | Says how polluted the air around the town is, in four bands. | none |
| `exile_commons:buy_critters` | Zoologist | Sell critter | Buys a creature in one of `items` (its item component names a mob or entity), returns the empty container, pays `copper` from the treasury, `per_day` a day per town. | `items`, `copper`, `per_day` |
| `exile_commons:appraise` | Realtor | Show my home | They follow you home and assess how each room you stand in with them looks (`room/RoomAppraiser` asks the judge, with pictures of the room), for a fee a room. Pressing it again sends them back. Ends after ten minutes or when every room is seen. | `copper` a room (default 20) |
| `exile_commons:buy_items` | Trapper, Apothecary, Prospector, Fossil Hunter, Photographer | Sell | Buys one of what you hold that `items` or `tag` names, for `copper` from the treasury, `per_day` a day per town. | `items`, `tag`, `copper`, `per_day` |
| `exile_commons:rework` | Potter, Brewer | Work this | Takes one of `items` from your hand and gives the `rewards` entry at the same place in its list, for a fee of `copper`. | `items`, `rewards`, `copper` |
| `exile_commons:repair` | Aeronaut | Repair | Mends the damaged thing you hold in full; the fee is `copper` scaled by wear, a quarter at least. Only `items` or `tag` when set. | `items`, `tag`, `copper` |
| `exile_commons:read_table` | Cook | The table | The town's average kinds of food a day, in four bands. | none |
| `exile_commons:read_hives` | Beekeeper | The hives | Counts bee homes (points of interest) within the town. | none |
| `exile_commons:nearest_port` | Shipwright | Nearest port | The nearest other town in this dimension with a quay house: name, blocks, compass point. | none |
| `exile_commons:town_record` | Chronicler | The record | The town's day count, people and treasury. | none |
| `exile_commons:last_fall` | Sexton | Where I fell | Blocks and compass point to where you last died. | none |
| `exile_commons:tend` | Stablemaster | Tend my animals | Heals every hurt animal you own or lead within 12 blocks. | `copper` a point of health (default 2) |
| `exile_commons:drill` | Marshal | Drill the watch | Everyone on the watch gains 50 XP in their duty's skill. | `copper` (default 200), `per_day` |
| `exile_commons:lift_implant` | Chirurgeon | Take one out | Removes the implant fitted last in the first body part that has one, and hands it back. | `copper` (default 300) |
| `exile_commons:restyle` | Barber | Change my look | Opens the look editor where you stand and lets you save a look for five minutes (Exile Core `Characters.openLook`). | `copper` (default 100) |
| `exile_commons:dye` | Dyer | Dye this | Puts the dye in one hand on the `exile_core:takes_dye` piece in the other; the dye is used. | `copper` (default 20) |
| `exile_commons:launder` | Clothier | Wash the dye out | Takes the carried dye off the piece you hold. | `copper` (default 10) |

Fees and pay go through the price level and the speaker's mood, like wares. Pay comes out of the town's treasury and
fees go into it, so the verbs make no coins.

## Bound specialists

```json
"bound": { "structure": "exile_frontier:sunken_foundry", "hook": "exile_frontier:free_captive" }
```

A bound specialist is placed by its structure, not by the dawn arrival check. They stand chained and don't join a town. Using them calls the hook registered under `hook`:

```java
CommonsHooks.registerBound(ResourceLocation id, BoundHook hook);   // hook.use(ServerPlayer player, Townsperson who) -> FREE | STAY
```

The hook returns FREE when it frees them; Frontier might summon the Keeper first. From then on they're an ordinary specialist and arrive at the next dawn in any town with a valid room. "Freed" is stored per world in Commons' saved data.
