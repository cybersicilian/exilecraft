# The compatibility matrix

Every mod that adds content, broken into its subsystems, each with a place (pillar and act), a role (the one job it
does in this pack) and its links to the rest. Not everything connects to everything; everything has a place, takes
from something and feeds something, or says why it doesn't.

- `<family>.json`: one file per ledger family (the same families as `../ledger/`), plus `exile.json` for our mods.
- `tools/progression/check_matrix.py --index DIR` checks them against the pack's effective recipes and writes
  `../matrix.md` (do not edit that file; past the size limit it writes the report's sections as parts in this folder,
  `tools/progression/split_report.py`). It exits 1 on any problem below, so run it before committing a change here;
  `--check` reports without writing anything.
- `../weave.json` stays the detailed part-by-part spine of the tech mods; this matrix is the whole pack at
  subsystem level and links to it.

## Schema

```json
{
  "family": "botania",
  "mods": {
    "botania": {
      "name": "Botania",
      "subsystems": {
        "mana": {
          "name": "Mana generation and the mana network",
          "pillar": "magic",
          "act": 3,
          "role": "One sentence: the job it does here and its signature verb, the thing no other subsystem does.",
          "takes": [
            {"from": "exile_core:skills", "via": "hook", "what": "Arcana practice at the bench"},
            {"from": "create:processing", "via": "part", "what": "a Create-pressed livingrock plate", "items": ["create:x", "botania:y"]}
          ],
          "root": "only when it needs nothing: why",
          "leaf": "only when nothing should take from it: why (a sink, a view, a rule)",
          "gap": "#123 when it is an orphan today and an issue owns the fix"
        }
      }
    }
  },
  "excluded": {"modonomicon": "Library for Neo Vitae's guide book; hidden (the Ledger replaces it)."}
}
```

- **Subsystem**: a part of a mod a player would name as one thing (Botania's mana network, its functional flowers,
  its runic altar). Cut subsystems are not listed: the ledger records cuts. A mod whose content is all cut, a library,
  a client-only or performance mod, or a mod no longer in the pack goes under `excluded` with why.
- **pillar**: `survive` (body, food, climate, health), `settle` (homes, towns, trade, farms as places), `build`
  (blocks, decor, furniture), `make` (materials, processing, crafting), `power` (rotation, FE, heat, fuel),
  `store` (storage, logistics), `move` (vehicles, travel, traversal), `magic`, `fight` (gear, combat, mobs, bosses),
  `explore` (terrain, biomes, structures, dimensions).
- **act**: 0 to 10, the act it first becomes reachable (the ledger's act).
- **takes**: what it needs from elsewhere. `from` is `mod:subsystem`, or a bare mod id when that mod has exactly one
  subsystem. Declare a link once, on the consumer; the checker works out what each subsystem feeds.
- **via** (the carrier): `part` (a part the supplier makes goes into the consumer's recipes; checked against
  recipes), `material` (a shared `#c:` material), `fluid`, `power` (rotation, FE, heat, mana, Source, LP), `gate`
  (the required station, Act or other prerequisite), `drop` (loot or a mob or boss drop), `place` (where it is found or what it is
  placed into: a structure, biome or dimension), `carry` (storage or logistics moves its things), `host` (it holds,
  shows or counts the other's blocks: shelves, jars, rooms), `hook` (our mods' code joins them), `trade` (coins and
  the market).
- Link production to `exile_core:skills` with `hook` for training or bonuses. Put actual
  ingredients, station, tools, power and world requirements on their own links. Check
  [Production and Practice](../README.md#production-and-practice) before adding a craft or machine.
- A `part`, `material`, `fluid` or `power` link from a later act than the consumer's is an error, unless the link has
  `"optional": true`: a later source feeding something that already works without it (drilled ore into Act 1 crushing).

- On a part link, use "recipe" with "items" set to [input ID, result ID] when the exact recipe matters.
  This checks both ends even when a worktable applies a modifier instead of producing another item.
  For an assembly plan or clay casting table, use "prefab" or "mould" with the data filename without its
  extension. In-house parts need an explicit route or an item pair to avoid matching an unrelated recipe.

## Canonical subsystem ids

Use these when you link to a hub; the family that owns the mod uses the same ids.

| Mod | Subsystems |
| --- | --- |
| `minecraft` | `terrain` (stone, clay, sand, flint, ores in the world), `wood`, `farming` (crops, animals), `mobs`, `nether`, `end` |
| `exile_core` | `skills`, `stations`, `body`, `food`, `fire`, `pottery`, `alchemy`, `chemistry`, `taxonomy`, `stockpiles`, `ledger`, `hints`, `wiring`, `congruency`, `finite`, `home`, `kits`, `climate` |
| `exile_commons` | `towns`, `market`, `keeping` |
| `exile_frontier` | `bosses`, `foundry`, `biomes`, `residents`, `bestiary` |
| `exile_legends` | `chronicle`, `folk`, `raids`, `roads`, `hazards`, `calling` |
| `exile_tinkers` | `bridge`, `modifiers`, `act0_tools`, `assembly`, `molten` |
| `create` | `kinetics`, `processing`, `fluids`, `logistics`, `trains` |
| `createaddition` | `power` |
| `tconstruct` | `smeltery`, `tools` |
| `apotheosis` | `affixes` |
| `ae2` | `network` |
| `oritech` | `machines`, `power` |
| `chemlib` | `elements` |
| `tfmg` | `industry` |
| `irons_spellbooks` | `spells` |
| `botania` | `mana` |
| `ars_nouveau` | `glyphs`, `source` |
| `neovitae` | `blood` |
| `farmersdelight` | `kitchen` |
| `twilightforest` | `dimension`, `bosses` |
| `mowziesmobs` | `bosses` |
| `chipped` | `variants` |
| `storagedrawers` | `drawers` |
| `sereneseasons` | `seasons` |
| `dynamictrees` | `trees` |
| `complicated_bees` | `bees` |
| `terralith` | `biomes` |
| `celestech` | `space` |
