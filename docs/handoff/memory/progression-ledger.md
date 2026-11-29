---
name: progression-ledger
description: Friendsgiving 2027 progression ledger: where every mod's content is placed on the acts, how changes ship, and how to re-index jars
metadata:
  type: project
  modified: 2026-11-29T00:18:47.844Z
---

- 2026-11-29: thread "Fold every mod's content into the progression" (Ian: reconfigure ALL content of ALL mods into the progression; fan out subagents). Branch claude/project-thread-l955m0 -> user/Ian.
- Ledger: docs/progression/ledger/<family>.csv (15 families, table in docs/progression/README.md), columns mod,item,name,kind,act,gate,station,skill,level,change,mechanism,replaced_by,notes. Change words: keep/gate/recipe/retag/config/loot/worldgen/merge/hide/cut/hook. Brief for auditors: docs/progression/BRIEF.md.
- Changes ship as data pack datapacks/exile-progression (per-mod namespace dirs; recipe removal = file with neoforge:false condition), configs in pack/config and pack/defaultconfigs (changed keys only), Core per-mod data. No KubeJS (roster rule).
- tools/progression/build.py validates rows and generates c:hidden_from_recipe_viewers, Core's exile/progression/<family>.json, cuts.md, coverage.md. Needs the content index.
- Content index: tools/progression/index_jars.py run on the Mac VM over ~/Documents/Projects/friendsgiving-mc-27-pack/pack-run/client/mods (plus the vanilla server-extra jar) takes ~11 s; device_bash background jobs die when the call ends, so run it in the foreground. pack-run still had ars_nouveau and two createbb jars on 2026-11-29.
- Wiki thread (Build a Terraria-wiki-style pack wiki) reads the ledger CSVs. World gen asked for act-ring review (#106); answer goes in one batch.
- Rule added: never cut what has no working replacement yet; use `hook` until it lands.

Related: [[pack-manifest]], [[design-principles]]
- 2026-11-29 wave 2 done: 7,944 rows, full coverage, holes zero. Rulings R1-R12 in docs/progression/WAVE2.md; all design calls with defaults in docs/progression/DESIGN-CALLS.md; hooks filed as issues #114-#128 (one per family). Fission: Oritech uranium reactor (Ian 2026-11-29); New Age thorium reactor cut. Titanium = Act 8.
- 2026-11-29 waves 3/3b done: 8,430 rows, 16 families (frameworks owns fluids/gases/colour). Ian: all tools are Tinkers; fluids and gases one framework (Create pipes, mB, #c: fluid tags, gases #c:gaseous); colour consistent across all mods or not at all (16 dyes as crafted variants via grid/cauldron/fan dye blowing, soap/splash undye, no painting). Survivor order in WAVE3.md. After any generator re-run, run tools/progression/fixup_datapack.py (generators bring back 1.20 loot functions etc.), then check_datapacks, check_merges --check, check_holes.
- 2026-11-29 coins (Ian): one coin per metal (Commons'); Deco coins merged/cut, Deco coin stacks -> Commons coin piles; coins cannot be crafted at all. Purse on the player (Core purse/Purse.java): pickups go in, auto-convert, shown on container screens; trades and stump pay from it; death drops half (rounded up) + full inventory into GraveStone Mod's grave.
