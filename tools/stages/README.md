# Test stages and the progression map

Every progression step a player takes, from the pod in the Wake Hall to the end goal, with a one-line command that
stages it in a test world. Built from the advancement tabs (`tools/advancements/tabs/*.json`) plus `extras.json`
(side bosses, the Selenarch, Act 10's planned pieces, the end goal options and the dev gaps).

```
python3 tools/stages/build.py           # writes datapack/, out/graph.json, out/index.html
python3 tools/stages/build.py --check   # exit 1 when any of them is stale
```

- **The map:** `out/index.html`, published as the artifact "Exilecraft progression map"
  (https://claude.ai/artifact/DDUXjknBdVWqUE8hMHpN3S, slug `62eb8e1a-b358-4d40-a5a4-7976bf1239d9`). Republish it with
  `publish_files` (index.html from `out/`) after a rebuild. Pass/fail marks are kept in the artifact's db
  (`checks/<step id>`), with this browser's storage as a fallback.
- **The stages:** copy `datapack/` into a test world's `datapacks/` folder as `exile_stage`, then `/reload`. As op:
  `/function exile_stage:<tab>/<node>` stages one step; `/function exile_stage:act/<n>` stands you at the start of
  act n; `/function exile_stage:extra/<name>` stages the steps not on the tree yet.
- **What a stage does:** sets the flags of the bosses that fell before the step's act (`/exile flag set boss/<id>`,
  Exile Frontier's `stage/FlagCommand`), grants the advancements before it, sets every skill to the act's band
  (`/exile trial skill all <n>`), gives the items its prerequisites hold, and calls its boss
  (`/exile boss <id> trial`), summons its mob, or sends you to its biome or dimension.
- **Limits:** a flag does not replay what a boss's death does to the world; the kit is the prerequisites' named items,
  not every recipe input; the Warden, Wither, Dragon, Prism Choir, Hollow Star and Archon are summoned or reached, not
  called with their arena rules. When a step lands on the tree, delete its `extras.json` entry.
