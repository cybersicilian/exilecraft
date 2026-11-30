# Shared tags

The pack has no KubeJS (ROSTER.md). Tags come from data packs, so this folder holds the check that every mod's items
sit in the shared tags they belong in, and the generator for the gap-fill pack `datapacks/exile-tags/`.

```bash
tools/progression/index_pack.sh /tmp/idx            # or reuse regen.sh's PACK_RUN/content-index
python3 tools/tags/audit_tags.py --index /tmp/idx --report /tmp/tag-gaps.tsv   # read-only
python3 tools/tags/audit_tags.py --index /tmp/idx --write                      # regenerate datapacks/exile-tags
python3 tools/tags/audit_tags.py --index /tmp/idx --check                      # exit 1 if the pack is stale
python3 -m unittest discover tools/tags
```

`regen.sh` runs `--write` (and `--check` under `--check`), so the pack follows the index like the hidden tag does.

## Rules

The effective tags are every indexed jar's tags plus every data pack under `datapacks/` (except `exile-tags`), with
`replace` and `remove` applied. Hidden (cut) items are skipped.

| rule | what it adds | example |
|---|---|---|
| sibling | an item with the same path as a member of a `c:` material or food subtag joins it | `farm_and_charm:strawberry` into `c:foods/strawberry` |
| shape | a name that states its shape joins that material's existing subtag; ores, raw ores and storage blocks of a known metal or gem may open one | `expandeddelight:salt_ore` into `c:ores/salt` (item and block) |
| parent | `c:<family>/<x>` goes inside `c:<family>` (NeoForge's convention) | `#c:ingots/tin` into `c:ingots` |
| wood | logs, wood, planks, saplings and leaves into `minecraft:` tags, only in a mod that has that tree's `_log` | `meadow:pine_leaves` into `minecraft:leaves` |
| adopt | a new material a person judged real opens its own subtag (`ADOPT` in the script) | `exile_frontier:cinderite_ingot` into `c:ingots/cinderite` |

`DENY` lists the names that lie (each checked by hand). Quartz and amethyst blocks are 4:1, not 9:1 storage blocks, so
an unpacking recipe would dupe them. Simple Hats' apple is a hat. Tinkers' bacon is cooked. The report's
`new-material` lines are shaped names whose material no tag names yet. Judge each one: real materials go into
`ADOPT`, the rest stay out (Oritech's `*_gem` items are ore-processing steps, not gems).

## Limits

- Names only: an edible item with an unusual name is not found. A food-component pass needs the index to record
  each item's food data.
- Mods missing from `pack-run` are not audited; `index_pack.sh` warns about them.
- The files are generated. Never edit `datapacks/exile-tags` by hand: change the rules, `DENY` or `ADOPT` and
  regenerate.
