# Structure mods (bosses family)

Dungeons and Taverns (`nova_structures`), Explorify, Trek and Moog's Voyager Structures (`mvs`), woven into the rings
and the loot rules on 2026-11-29 (#569, #573). Notes and calls: `docs/progression/families/bosses.md`.

    export PACK_JARS=<installed pack jars> PACK_INDEX=<tools/progression/index_pack.sh output>
    python3 scan_nbt.py        # templates' loot tables, pools, entities, fixed items -> nbt.json
    python3 inventory.py       # every structure: set, spacing, biomes, earliest ring -> inventory.json
    python3 gen_structs.py --index "$PACK_INDEX" --repo ../../../../..   # data pack files + rows.csv
    python3 extra_rows.py      # mechanic and enchantment rows, appended to rows.csv
    python3 collisions.py      # every minecraft: path these mods override, and who wins by load order

Then replace the four mods' rows in `docs/progression/ledger/bosses.csv` with `rows.csv`. `nbt.json` and
`inventory.json` are kept so `gen_structs.py` runs without the jars. `request_minecraft_loot/` holds the loot rewrites
for the 17 `minecraft:` tables D&T replaces; they belong to the vanilla family (#618).
