---
name: pack-manifest
description: Friendsgiving 2027 packwiz manifest state, roster resolution, boot test and Ian's verdicts on rule-clashing mods
metadata:
  type: project
---

- 2026-11-28: thread "Pull in all pack mods for compat work" pinned 163 Modrinth mods (135 roster + 28 libs) to NeoForge 1.21.1 in pack/mods; pack/ROSTER.md lists them. PR #64 (claude/project-thread-mkyg29 -> user/Ian).
- Cloud container and the device VM can't reach Modrinth/CurseForge; resolution ran through the Mac's built-in browser (Modrinth API fetch). CurseForge internal API scraping was refused; CurseForge mods go via packwiz on the Mac (pack/tools/add-curseforge.sh). Install + boot test: pack/tools/boot-test.sh into pack-run/ (gitignored), run in worktree ~/Documents/Projects/friendsgiving-mc-27-pack via Remote Control.
- Sides: server-only mods are side "both" because the group hosts from a client over e4mc.
- Ian 2026-11-28: Create Cobblestone is fine (keep). Create: Power Loader only if needed, with access limited (#72). Contraption Terminals stays but must be retooled off Tom's Simple Storage onto our storage (#73); done 2 Dec 2026 by cutting both and counting a contraption's storage as nearby storage.
- No 1.21.1 build: Create: Protection Pixel, Create: Overdrive (only modpacks by that name).
- Ian 2026-11-28: Storage Drawers in (#76). Compacting drawers, conversion and void upgrades all stay. Drawers and upgrades are gated by resonance crystals or another Resonance (Resonium) material. At higher tiers, blocks may go in AE2 storage cells too (relaxes the stockpile rule). Creative and vending upgrades cut.
- Ian 2026-11-28: Chipped is the basis for chisel decoration; Rechiseled removed; Chisels & Bits for micro-blocks only. Chipped's bench screens are OK (a fifth allowed menu beside #38's four). Coverage of our woods/stones: #91. Every Compat added for wood completion (#88).
- Ian 2026-11-28: Sophisticated Backpacks IN (reverses skip-and-borrow), worn as an accessory (Curios); it becomes the inventory-growth path; upgrades to rule on in #95.
- Ian 2026-11-28 (#95): backpack smelting upgrades use the one fuels table, feeding upgrade picks varied meals (respects calories/variety); crafting upgrade starts 2x2, upgradable to 4x4 (via Exile Core CraftGrid, #20); void and compacting kept; backpacks replace pack frames as act-gated inventory growth.
- Ian 2026-11-28: RightClickHarvest in (#101); Quark Simple Harvest module off; must award Farming XP and respect soil.
- Ian 2026-11-28: RightClickHarvest must work with EVERY crop in the pack (vanilla, FD, Create food addons, Supplementaries, Ars, TF, Dynamic Trees fruit, our own crops); enforce with a pack test (#31, #101).
- Ars Nouveau removed from manifest (Magic tab: Iron's Spells is the one magic system).
- Ian (Nov 29): "Cataclysm and Thorium" means the Terraria Calamity and Thorium mods, NOT L_Ender's Cataclysm. L_Ender's Cataclysm + Lionfish API removed (PR #186); never re-add. tools/progression/generators/bosses still emits Cataclysm rows: do not rerun.
