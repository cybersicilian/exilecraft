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
  "skin": "exile_frontier:textures/entity/resident/wayfinder.png",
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
| `order` | no | Arrival priority, default 100. At dawn the lowest `order` whose condition holds moves in; one specialist per town per dawn. Frontier: Wayfinder 0, Peddler 10, Mender 20, Archivist 30, Mechanist 40. |
| `skin` | no | A 64×64 player-layout texture, e.g. `exile_frontier:textures/entity/resident/wayfinder.png`. Without one they wear the layered townsfolk look. |
| `slim` | no | `true` draws the skin with slim (Alex) arms. Default `false`. |
| `profession` | no | A Commons profession id. It sets what they produce and which skill they level. If it's missing, they don't work a job and only provide service. |
| `room` | no | The room type they need, default `bedroom`. Any other value is a Commons `RoomType` id the town must have. |
| `work_block` | no | A block that must be in that room. It must have a block entity, because Core's `RoomSummaries` only reports those (for example a lectern or a crafter, not a smithing table). |
| `arrival` | yes | `{"kind":"always"}`, or `{"kind":"flag","flag":"boss/foundry_keeper"}` (a world flag: Frontier's own, or Commons' `killed/<mod>` and `killed/<mod>:<creature>`, set when a player kills a `#c:bosses` creature), or `{"kind":"holding","items":["minecraft:compass"]}` (an online player standing inside the town holds one at dawn). Add `"with": ["exile_frontier:peddler"]` for specialists who must already live there. |
| `service` | no | `ServiceGate` conditions; all must hold for them to trade or serve. Kinds: `min_relationship` (`level`), `ledger_objective` (`objective`), `town_stock` (`commodity`, `amount`), `not_hostile`. |
| `goods` | no | Commodity ids they sell from the town's stock in their own trade window, at the market's price. |
| `wares` | no | Their own stock, Terraria style: `item`, `count` (default 1), `copper` (base price, before the price level and their mood), `after` (a progression flag that opens it; none means from the start), `per_day` (sales a day per town, default 4). Coins paid go to the town's treasury. |
| `likes`, `dislikes` | no | Neighbour kinds and `#biome` tags, as above. |
| `dialogue` | no | Lang keys per situation: `greet`, `refuse`, `bound`. A random line is picked. |
| `bound` | no | See below. |

## Bound specialists

```json
"bound": { "structure": "exile_frontier:sunken_foundry", "hook": "exile_frontier:free_captive" }
```

A bound specialist is placed by its structure, not by the dawn arrival check. They stand chained and don't join a town. Using them calls the hook registered under `hook`:

```java
CommonsHooks.registerBound(ResourceLocation id, BoundHook hook);   // hook.use(ServerPlayer player, Townsperson who) -> FREE | STAY
```

The hook returns FREE when it frees them; Frontier might summon the Keeper first. From then on they're an ordinary specialist and arrive at the next dawn in any town with a valid room. "Freed" is stored per world in Commons' saved data.
