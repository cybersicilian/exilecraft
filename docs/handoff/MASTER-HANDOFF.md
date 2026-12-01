# Master handoff: every chat, 30 Nov 2026 (night)

One page for all of the night's chats. `HANDOFF.md` stays the entry point and links here. The paste-ready prompt for
the next agent is [MASTER-PROMPT.md](MASTER-PROMPT.md).

**Snapshot:** `main` at `811767f8` plus whatever landed after it (`git log`), 30 Nov 2026, about 20:40 MST. The pack is now branded **Exilecraft** (title and loading screens); the GitHub repository is `cybersicilian/exilecraft` (old links redirect; wiki at cybersicilian.github.io/exilecraft/), the checkout is `~/Documents/Projects/exilecraft` (`friendsgiving-mc-27` is a symlink to it), and the journal project keeps the id friendsgiving-mc-27 with aliases @exilecraft and @bc27. Every SHA
the night's chats reported (about 40) was checked with `git merge-base --is-ancestor` and is on `origin/main`.

## Ian's goals tonight

1. One master handoff and one master prompt (this file and [MASTER-PROMPT.md](MASTER-PROMPT.md)).
2. Drop the Factorio mod. **Superseded by Ian in the "Drop MineTorio and re-point the biter raids" chat:** keep
   MineTorio, narrowed. Bring back the bot network and the defences (turrets; walls, gates and mines; radar;
   artillery). Play the biters up for horror: night waves, creeping nests, burrowers erupting, a dread dimension.
   **Cut Resource Nodes.** Keep Satiscraftory, with its infinite ore patches tweaked. That chat owns the work and is
   waiting on Ian's answer about Satiscraftory's nodes (finite, nest-guarded, real ore under the miner, or infinite
   but slow) and the pressurizer (move it to Satiscraftory, or cut it).
3. Optimise FPS substantially. Three fixes landed (`a0c2954f`), compiled but **not measured**, because the game-slot
   hold went on during the baseline run (checkpoint `h-0fea2d`; numbers and the steps to measure are in
   [performance.md](../performance.md) § Results):
   - Create Cosmonautics' sun texture redraws five times a second, not every tick (22% of the render thread).
   - Resting butterflies search for a perch once a second, not every tick (8% of the server tick).
   - Contextual keys compile each pattern once (1.6% of the render thread).
   The biggest lever left: Auto gives M-series Max Macs Ultra with shaders at full Retina resolution (`ultra_max_pixels`
   is 0). `/graphics high` in game is the quick fix; a cap in `profiles.json` is the lasting one. Server costs left:
   Snow Under Trees (4.8%), Enhanced Celestials' spawn hooks (3.4%), Sable (6.1%). #1317 (serial world generation) is
   untouched. Follow-ups: [#1332](https://github.com/cybersicilian/exilecraft/issues/1332) (measure, cap Ultra) and
   [#1333](https://github.com/cybersicilian/exilecraft/issues/1333) (remaining tick costs).
4. Put everything together so Ian can play and playtest: `pack/tools/install-instance.sh` refreshes the
   "Friendsgiving 2027 · everything (test)" launcher profile from `main`. Done, and rerun after each landing.

## Play and playtest

- Close Minecraft, then run `pack/tools/install-instance.sh ~/Documents/Projects/fg27-build/instances/fg27-test-all`.
  It builds our mods, syncs the pinned mods, configs and shaders, and copies in our jars. It backs up `mods/` and
  `config/` to `backups/` first and stamps `VERSION.txt`. Then start the "Friendsgiving 2027 · everything (test)"
  profile in the Minecraft launcher, which has an 8 GB heap with G1.
- **Cut-id pruning is off** (`unload.json` `enabled: []`, 521b92d1). With all 120 mods' cut ids pruned, main failed
  to load ([#1297](https://github.com/cybersicilian/exilecraft/issues/1297)). Cut ids stay out of recipes and
  hidden; only their registration came back. This is the state every 8 GB measurement ran on.
- What to look at in play is listed per issue: [sweep-1130-for-ian.md](sweep-1130-for-ian.md) has the unrun GameTests
  and the calls. The client checks waiting on a playtest are #1251 (the advancement tree and the new tab grounds),
  #1261 (EMI Ores biome icons), #1241 (HUD), #1235 (no static trees), #1259 (title screen), #1228 (no Immersive
  Portals), #1138 (accessory slots), #1273 and #1225 (factory engine), #1141 (crafted engine buildings and the build
  gun), #1252 (energy wires), #1249 (lasers) and #632 (full-pack boot).

## Chats

"Landed" means on `origin/main`. Chats with nothing left are listed together at the end.

| Chat | State | Left / waiting |
|---|---|---|
| Drop MineTorio and re-point the biter raids | Running; nothing landed yet | **Ian:** Satiscraftory node model and the pressurizer (see goal 2). Then it narrows MineTorio as Ian chose and cuts Resource Nodes. |
| Block lag performance optimization | Landed: More Culling lazy shapes, TemplateExpiry and the DFU trim (0 full GCs at join, was 40-104; idle live set 7.40 → 5.78 GB), #1319 and #1320 fixes (`bd1bc15d`). Checkpoint `h-cf3a10` | [#1317](https://github.com/cybersicilian/exilecraft/issues/1317): world generation is serial, so flight over new terrain stalls. The FPS goal moved to an agent lane (goal 3). |
| Dynamic trees everywhere | Landed (`8771d8ea`, `811767f8`); dt-orchard, dt-overworld and dt-otherworlds merged in, worktrees removed; `h-82995c` | Not booted. #1305-#1308, #1311-#1314, #1316 open; #1023, #1235, #1315 closed. |
| Open GitHub issues (issue sweep) | About 40 lanes landed, compile-only; `h-3fa9ae` | Lanes herbs75 (#1310), vessels76 (#1097), rooms77 (#1187, #1188) and ledger78 (#1318) may still run in `fg27-build/issue-sweep/`. Ian's list: [sweep-1130-for-ian.md](sweep-1130-for-ian.md). |
| Cryochamber ancient devices | Landed: the Specimen Glass shows and opens the Bestiary, and the Reckoning Board lights a tube per act as bosses fall (#1323) | Client look. |
| Act 0 node map and capstone | Landed: Landfall ends on its capstone, amethyst comes from Act 0 by three roads, acts end on their bosses (`9433130e`, `65100d6d`, #1321); `h-150f2a`, `h-252a0a` | #1326 (act tabs 2-10 end on their bosses), #1331 (optional content for empty Act 0 stages and Acts 1-2). **Ian:** what "a proper node sequence in Minecraft" should change in the in-game Landfall tree. |
| Exilecraft rebrand | Landed: rebrand `0935df88`, animated logo `85d5e5f9`; `h-36ab07` | **Ian:** check the title and loading screens (APNG logo), and decide whether to rename the repository, folder and journal project too. |
| Launcher version update and testing | No changes; installed the test profile from `9433130e` | Nothing. |
| Map view design feedback | Landed: the atlas opens as a stitched map book (#520), the typewriter slot and Create Aeronautics: Curios Compat cut (`3eadee26`, `2d0c6f43`); `h-502c9d` | #1330 client check; #520 still needs cartography-table merging and drawing by skill. |
| Alchemy map | Republished the private Exile Alchemy Map artifact; no repo changes | [#1334](https://github.com/cybersicilian/exilecraft/issues/1334): put the map's build script in `tools/alchemy-map/` (default yes: the handoff policy wants everything rebuildable from the repo). |
| Glowing mushroom biome | Landed: Foxfire Hollows, a deep glowing-mushroom cave biome that replaces mushroom fields; mooshrooms become Spore Cows; glowworms, spore air, foxfire as an alchemy ingredient (`42967fdd`, `36d99490`, `9339a982`) | [#1342](https://github.com/cybersicilian/exilecraft/issues/1342) boot check. Its handoff `h-f689b5` is shared with the two rows below and stays open until alchemy fields land. |
| Power tiers (Create automation upgraded in place through electricity and lasers) | Design landed (`aadbefc4`, `5d855fe0`: Ian keeps Immersive Engineering's multiblocks cut) | Its new-piece issues (Electric Heater, Superheated beam, beam processing, wiring-switched mirror, Oritech I/O audit), if not filed yet. |
| Alchemy 3D fields (Ian, 1 Dec: any reagent route reaches a node; nodes blend as influence fields; rebalance brews) | In progress, uncommitted in `~/Documents/Projects/exilecraft-wt-alchemy-fields` (`claude/alchemy-fields`) | Land, republish the Exile Alchemy Map, comment on #1219, then merge `h-f689b5` for all three rows. |
| Game performance profiling and auto-detect | Stopped mid-loop; found #1297 | The keep-list fix for #1297 sits uncommitted in `fg27-build/fps-tour` (CutIds `keep`, unload.py, a partly bisected `enabled` list). Resume: boot until pruning loads, then restore `enabled`. |
| Progression system rework | Stopped mid-task; seven triggers landed (#907) | Ordeals `03ec5ee3` unmerged on `claude/progression-systems`, plus 22 uncommitted files (salting, tree nodes) in `fg27-build/progression-systems`. #907 open. |
| Modpack progression cleanup | Cut-id filter landed (`aa4daead`, `186df285`, `b724798d`) | Its "enable all 120" caused #1297 (see above). |
| Factorio crafting integration | Landed: engine buildings crafted at the bench, the build gun places them (`e3129bc6`, `h-7e5112`) | Boot checks are a comment on #1141. |
| Missing icons (both chats) | Landed: biome icons (`b0e68978`, `a6b96af8`, `dd963dd5`) | #1261 client check. |
| Advancement composition color pairing | Landed: tab grounds (`3b1bcb97`, `h-cc596d`) | Look at it under #1251. |
| Suno music track list | Scene player landed (`930adf7b`); five anchor tracks generated in PixelLab | **Ian:** pick a take of each of the five anchors, then the other 90 get generated (#1245). |
| Spacing fix | Diagnosis only | **Ian:** the tooltip text on the left-column inventory tab, and whether E opened vanilla's inventory. |
| Chemistry system integration (fork) | Six workshop changes landed (`46c6ab50`) | **Ian:** keep or drop the smithy ([#1186](https://github.com/cybersicilian/exilecraft/issues/1186)). |
| Pangeo content integration | Couldn't find Pangeo | **Ian:** what or where "Pangeo" is. |
| Create mod compatibility review | `ac0c16a1` landed (#1054) | Unfinished: the Infinite Railways trial and Ian's "ditch vanilla villages, use Commons settlements" ([#1322](https://github.com/cybersicilian/exilecraft/issues/1322)). |
| Satisfactory/Factorio progression integration | Factory engine landed | #1273 tests to run; #1141, #1144, #1146, #1221 and #1271 close after a boot. Resource Nodes now leaves (goal 2). |
| Terraria content audit (both chats) | Audit and structures slice landed | #1163+ and #1196-#1198 unbuilt. |
| Purpose audit, #1133, #1136, #347 | Landed | #1234, #1236-#1240 unbuilt. |
| Merge PRs and distribute issues | Lanes landed | Possibly stale question: a player edition of the Compendium and who republishes it. Its WIP branches are listed below. |
| Consolidate for testing (fork) | 8 GB cuts landed | Possibly stale question: limit diagonal fences to vanilla fences (about 226K states). |

Done, nothing left: Factorio crafting, Compilation and optimization upgrades, Immersive Portals profiling (#1228
client check only), energy wires (#1230), laser power (#1104), Streamline checks, Age names, worn tools (#1229),
crafting mat (#1243 flaky tests), non-dynamic trees (#1235), Player HUD (#1241), Chemistry lab, Performance
optimizations, alchemy map (#1219), accessory slots (#1138), many roads (#1155), Merge cleanup (#632), CI green
(#1112), progression map, transformation perk trees, Avaritia (#1114), the Curios crash, Create Harmonics, Distant
Horizons, FFAPI, Krypton Reno, Fast Item Frames, the registry crash and the title-screen assets (#1259).

## Branches not on main

| Branch | Verdict |
|---|---|
| `claude/progression-systems` | WIP (Ordeals, #907); land after review and a compile. |
| `perf/fps-tour` (dirty, 0 ahead) | Holds #1297's uncommitted keep-list fix. |
| `sweep/herbs75` and the other `sweep/*` lanes | Issue-sweep lanes, possibly live. |
| `claude/jars-697`, `worktree-agent-a1f8396a8f8486c49`, `worktree-agent-adcc4457956c812fe` | Codex-preserved WIP marked "not for landing" (#697, compression audit, storehouse test); checkpoints h-52d7d6, h-c32bcf, h-41382d. |
| `fix/client-heap-8g`, `claude/gun-forms`, `alchemy-scatter-wip`, `wip/spellcraft-528`, `wip/lensclient-rename-old`, `rung5-fix` | Superseded: the same work is on main under other SHAs. Safe to delete once Ian agrees. |
| `claude/frontier-screens` | Screenshot artifacts with no merge base; not for main. |

The Composite checkpoints listed by `get_handoff checkpoints=true` from 28-29 Nov (about 30) are mostly superseded by
the 30 Nov landings. Check before resuming one.

## Questions only Ian can answer

1. Satiscraftory's node model and the pressurizer (the MineTorio chat is waiting).
2. The five anchor music takes (#1245).
3. The spacing fix: the tooltip text and the E key.
4. Keep or drop the smithy (#1186).
5. What "Pangeo" is.
6. The calls with no default in [sweep-1130-for-ian.md](sweep-1130-for-ian.md) (#1278, #1274, #1280, #1285).
7. Possibly stale: the Compendium player edition, and diagonal fences limited to vanilla.
8. The Act 0 chat's question (possibly answered: f8d53120 "Landfall is a proper node sequence in game" is on main): what "a proper node sequence in Minecraft" should change in the in-game Landfall tree.
9. Lift the game-slot hold (`~/.cache/exile-game-slot.hold`) when agents may boot again: the FPS measurement, #1297's
   keep list and the unbooted landings all wait on it.
