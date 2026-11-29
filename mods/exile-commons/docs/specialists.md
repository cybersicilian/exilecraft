# Specialists as data (one townsperson entity, #25)

Every person in a town is the one Commons `townsperson` entity. A **specialist** is a named townsperson whose definition is data. Exile Frontier, and any other mod or datapack, ships definitions at:

```
data/<namespace>/exile/townsfolk/<id>.json
```

Commons loads them on reload. It runs one arrival check at dawn per town (inside `Settlement.step`), and moves the specialist in when the arrival condition holds and a valid room is free. Commons owns all town state: ledger, mood, relationships, refusals and trades. Specialist files hold no state.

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
| `arrival` | yes | `{"kind":"always"}`, or `{"kind":"flag","flag":"boss/foundry_keeper"}` (a world flag Frontier sets), or `{"kind":"holding","items":["minecraft:compass"]}` (an online player standing inside the town holds one at dawn). |
| `service` | no | `ServiceGate` conditions; all must hold for them to trade or serve. Kinds: `min_relationship` (`level`), `ledger_objective` (`objective`), `town_stock` (`commodity`, `amount`), `not_hostile`. |
| `goods` | no | Commodity ids they sell over the shop counter (#26). There are no merchant offers. |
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
