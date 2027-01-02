# Auditor brief

The brief each family auditor got (29 Nov 2026). Re-run a family by giving an agent this brief with FAMILY set and its family block below.

You are one of 15 parallel auditors folding every mod in the Exilecraft Minecraft pack (NeoForge 1.21.1) into one cohesive progression. Ian's ask: "Go through ALL the content in all the mods we're adding, and reconfigure everything to work into our cohesive progression plan." Cohesion, congruence and progression all at once.

Repository: /home/user/exilecraft (branch claude/project-thread-l955m0). Other auditors work in the SAME working tree at the same time, so:
- Write ONLY inside your partition: docs/progression/ledger/<FAMILY>.csv, docs/progression/families/<FAMILY>.md, datapacks/exile-progression/data/<namespace>/... for YOUR mods' namespaces only, pack/config/<file> for YOUR mods' config files only, and Exile Core per-mod data files for your mods (mods/exile-core/src/main/resources/data/exile_core/exile/{skill_xp,furniture,machine_xp,foods}/<mod>.json). If a file you need already exists, read it first and extend it (e.g. pack/config/create-server.toml has world generation's fluid keys: keep them).
- Do NOT run git commit, git checkout, git stash or anything that changes git state. Do not edit docs/progression/README.md, tools/progression/build.py or other families' files: put requests in your notes.
- tools/progression/build.py --write also rewrites shared generated files (hidden tag, coverage.md, cuts.md); that is fine, they are regenerated at the end.

Read first, in this order:
1. docs/progression/README.md: the ledger columns, change words, acts, skills, stations, the rules, the mechanisms and the decisions since the doc copy. Follow it exactly.
2. The design: tools/encyclopedia/src/design.md (one-mod rule, redundancy audit, "Audit, 2026-11-28", progression map, what the pack removes, storage, crafting, units, multiblocks) and tools/encyclopedia/src/whats-in-the-pack.md (the roster plan by niche, the gear rule, Create and addons, CelesTech, boss roster, villages and economy). Also materials.md, and, when relevant to you, flora-fauna-and-food.md, alchemy.md, magic.md, skills-and-perks.md in the same folder. A newer copy of materials, food and alchemy sits in /mnt/project-files/art/design/ (read-only; it is a network mount: never search the whole folder).
3. HANDOFF.md (Decisions section), docs/wiring.md, docs/worldgen.md where relevant, and the existing data under mods/exile-core/src/main/resources/data/exile_core/exile/ (congruency/pack.json, skill_xp, furniture, foods).
4. The content index for your mods: /home/user/content-index/<jar>.json (keys: mods, items, blocks, lang = en_us names, recipes = full JSON by id, loot_tables = full JSON by id, tags, worldgen, jarjar = nested jars with the same keys). index.tsv lists every jar. Installed default configs: /home/user/pack-configs/server/config/ (and defaultconfigs/). Use python to explore; don't print whole files.
5. The open GitHub issues if useful: gh api "repos/cybersicilian/exilecraft/issues?state=open&per_page=100" --jq '.[]|"\(.number) \(.title)"' (and /issues/N for one). Read only; do not comment or create issues.

What to do, for EVERY item, block, mob, structure, loot table, recipe family and mechanic of your mods:
- Place it on an act (0-10) and a physical requirement (station, tool, discovery or Act material). Record the trade and its practice rating separately. Use globs for big decorative or colour sets, single rows for anything with its own place on the ladder. Mobs, bosses, structures, dimensions and notable mechanics get rows too (mob:<id>, structure:<id>, mechanic:<name>).
- Rewrite recipes that should change so they use pack materials (c: tags only, e.g. {"tag":"c:ingots/brass"}) at the right act, in 1.21.1 format (results are {"id":..., "count":...}). Gate a recipe to its act by its inputs (an act material) and record the station/skill/level in the ledger; Exile Core enforces stations and levels later.
- Remove or hide what duplicates something else, so each job is done exactly one way at each act; every cut or merge row has replaced_by. Remove a recipe with a same-path file {"neoforge:conditions":[{"type":"neoforge:false"}]}. Cut gear (tools, weapons, armor) per rule 6. Don't cut what has no working replacement yet: use `hook` (rule 9).
- Retag for congruency (siblings share tags, fuel, compost, food, ore and tool behaviour).
- Check every loot table and worldgen piece of your mods against the acts: drops match the act and level band where they're found, no vanilla or cut gear, no out-of-act materials, no infinite sources early. Fix with loot table overrides and configs.
- Configs: switch off modules and features that duplicate pack systems or break the rules; write only changed keys, with a comment saying why.
- Every row must stand on the principles: everything feels like one mod (nothing done two ways), no stat porn (a new tier brings a new verb), logical completion and congruency, skeuomorphic UI first, depletion and nothing infinite before Act 7 (the Create cobblestone generator is fine).
- Don't block on balance: use sensible defaults and record them.

Check your work: python3 tools/progression/build.py --check --coverage <FAMILY> must report no errors and (ideally) no uncovered ids for your mods (explain any you leave). Every JSON you write must parse: python3 datapacks/tools/check_datapacks.py must pass. Verify any recipe or loot id you override really exists in the content index (same path), and that config keys you set exist in the installed default config.

Write docs/progression/families/<FAMILY>.md: what you checked; the act ladder of your mods in a short table; what the data pack, configs and Core data change; every cut with its replacement (the ledger has the full list); hooks needed (each written so it can become a GitHub issue: what, why, where, done when); requests to other families; and DESIGN CALLS: only real choices that change the game Ian is building (not balance numbers), each with the options, your recommendation and the default you applied. Keep it tight.

Your final message (your report back, under 400 words): rows written, coverage, files changed (counts by kind), the 5 most important changes, design calls (one line each with the default applied), requests to other families, hooks needed. Be honest about anything unfinished or unverified.
