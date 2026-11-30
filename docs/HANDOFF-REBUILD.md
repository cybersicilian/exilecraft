# Rebuild the Friendsgiving 2027 project in a new Claude account

Written 2026-11-29 for Ian. This file holds everything needed to rebuild the Friendsgiving 2027 Claude project in another claude.ai account: the setup steps, every link, every design rule and decision, the mods, the build and art pipelines, open work, the state of every thread, and text ready to paste into the new project.

It sits beside the repo's working handoff, [`HANDOFF.md`](../HANDOFF.md). That file is the day-to-day entry point for any agent (current state, triage, setup, decisions, deltas). This file covers what the repo alone can't carry: the claude.ai project around it.

**No secrets are in this file or this repo.** Where a secret is needed, the file says where it lives.

## 0. What moves and what doesn't

| Thing | Where it lives | Moves with the account? |
|---|---|---|
| Code, data packs, configs, docs, tools | GitHub `cybersicilian/friendsgiving-mc-27` (public), branch `user/Ian` | Yes. It's on GitHub. |
| Design document (9 tabs) | Old artifact `Ujt8iJHEGp1DKJyh1uttep` (old account) | **No.** Archived in [`docs/handoff/design-doc/`](handoff/design-doc/) and rebuilt on 2026-11-29 as a Claude Doc in the new account: https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm |
| Project memory (17 files) | claude.ai project memory | **No.** Copied verbatim: [`docs/handoff/memory/`](handoff/memory/) |
| Project files (`/mnt/project-files`: art, gallery, act0 notes, alchemy handoff, wiki drafts) | claude.ai project files | **No.** Tarball copied to the Mac: `~/Documents/Projects/fg27-project-files-backup/project-files-2026-11-29.tgz` |
| Art Gallery, Compendium, Starfall Wiki artifact, old plan doc | claude.ai artifacts | **No.** The sources are in the repo and the tarball. The wiki is also live on GitHub Pages. |
| Art workspace `fg27-art`, build worktrees, the game instance | Ian's Mac, `~/Documents/Projects/` | Yes. They're on disk. |
| Engineering Journal (eng-journal MCP, Composite) | Ian's Mac | Yes. It's local to the Mac. |
| Jev API key | Ian's Google Cloud Secret Manager, name `TYPESAFE_API_KEY` | Yes. It's never in the repo. |
| PixelLab, Codex accounts (`codex-df`, `codex-tpd`) | Composite config on the Mac | Yes. |

## 1. Set up the new account (in order)

1. **Create a claude.ai project** named "Friendsgiving 2027". Paste the project instructions from section 11.
2. **Connect GitHub**: https://claude.ai/connect-github, then install the Claude GitHub App on `cybersicilian/friendsgiving-mc-27` (https://github.com/apps/claude/installations/select_target). Add the repo under Project settings → resources.
3. **Link the Mac.** Install the Claude desktop app signed in to the new account. In a thread, approve folder access to `~/Documents/Projects`. Approve Remote Control there too. Builds run through it.
4. **Engineering Journal.** Make sure the eng-journal MCP (Composite, `~/Documents/Projects/composite`) is reachable from the desktop app. Journal project `friendsgiving-mc-27` (alias `@friendsgiving2027`), page "Friendsgiving 2027 design log". Without the MCP, the same commands are `uv run --project ~/Documents/Projects/composite ej ...`.
5. **Seed memory.** Paste section 12's index as the memory index. Then ask the first thread to write each file in `docs/handoff/memory/` into project memory verbatim (one file per subject; keep the `name:` slugs, since files link with `[[name]]`).
6. **Done 2026-11-29:** https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm. **Rebuild the design document** as a Claude Doc with the same 9 tabs, from `docs/handoff/design-doc/`. `01-design.md`, `02-whats-in-the-pack.md` and `04-skills-and-perks.md` are clean Markdown. The other six are PDFs, each with a `.txt` text extraction beside it. Then apply the one known stale line: the Design tab still says "level bands 1-100". The character level has **no cap** (PR #237).
7. **Restore project files.** Unpack the tarball from the Mac into the new project's files (`art/`, `act0/`, `handoff/` ...). The Art Gallery page source is `art/gallery/index.html`.
8. **Republish pages** if you want them back as artifacts: the Art Gallery (from the tarball), The Artificer's Compendium (`tools/encyclopedia/`, PR #70), and the Starfall Wiki (`wiki/`; already live at https://cybersicilian.github.io/friendsgiving-mc-27/).
9. **Open threads** using the starter prompts in section 13.

## 2. Links

- Repo: https://github.com/cybersicilian/friendsgiving-mc-27. Public since 2026-11-29. Working branch `user/Ian`; agents branch `claude/...` and merge into `user/Ian`.
- Wiki (GitHub Pages): https://cybersicilian.github.io/friendsgiving-mc-27/
- Design document (rebuilt in the new account, 2026-11-29): https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm (tabs: Design, What's in the pack, Materials, Skills and perks, Flora fauna and food, Alchemy, Magic, Living world, By hand)
- Old account's artifacts. They stop being reachable once that account goes. All have sources in the repo or the tarball.
  - Old design document: https://claude.ai/artifact/Ujt8iJHEGp1DKJyh1uttep (archived in `docs/handoff/design-doc/`)
  - Art Gallery: https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7
  - The Artificer's Compendium (book site): https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m
  - Starfall Wiki artifact: https://claude.ai/artifact/1sJisFTpNyRpw1MKppP9h4
  - Old pack plan (frozen): https://claude.ai/artifact/7JJigxn1maUtEEhHH4Jtmo
- Composite (Modlab Minecraft support): `tenpointdata/composite` PR #2760 (merged into `user/Ian`); PixelLab account-login sync gap is composite#2777.

## 3. The pack in one page

Friendsgiving 2027 is a NeoForge 1.21.1 (NeoForge 21.1.267, Java 21) mod pack for a group of about four friends. The group hosts from a client over e4mc. The heart is our own ARPG/skills core mod. Around it are Create and all its addons, AE2, Neo Tinkers' with Apotheosis, Iron's Spells, a Terraria-style boss ladder, and a Dwarf Fortress-style living world, all reshaped to feel like **one mod**.

Progression runs in 12 acts. Act 0 is by hand (knapping, clay, pit kiln). Acts 1-9 cover the tech and boss tiers. Act 10 is the four Reaches, which give keys. Act 11 is the Dark Realm and the final boss, the Hollow Star. Every mod's content is placed on an act in the progression ledger (`docs/progression/ledger/*.csv`, 8,430 rows).

### Custom mods (repo `mods/`, Gradle composite build)

| Mod | Job |
|---|---|
| `exile-core` | Skills (21 in Settle/Make/Fight), uncapped character level, perks, feats, Resonance (replaces vanilla XP), calories/meals, per-limb body, stockpiles, purse, Ledger UI (J), alchemy cauldron, fuel energy, campfire stages, Act 0 by hand, `KeepsState`, Cue kit (diegetic feedback), Jev room judging |
| `exile-tinkers` | Tinkers + Apotheosis bridge (enchantment→modifier, affix→rarity, gem→socket), tactile forging, spear/hammer/wings |
| `exile-frontier` | Bosses, custom biomes, town folk, boss ladder (Calamity/Thorium-inspired, original content) |
| `exile-commons` | Villages, economy, coins (one per metal), Charter, town hall |
| `exile-legends` | Living world: Dwarf Fortress-style simulation (PR #154) |
| `exile-wilderness` | World generation, landmarks, redwoods |
| `exile-lens` | Dev-only screenshot tours (`survey`, `redwoods`) |
| `exile-compat` | Compat glue (Immersive Portals hooks etc.) |
| `oritech` (fork) | Multiblock tier (#8). Also planned forks: CelesTech (endgame space, implants kept), Complicated Bees (#54). Forks may be public. |
| `libs/exile-rules` | Pure-Java rules and tests. It's the only part that builds in the cloud. |

Data packs: `datapacks/exile-progression` (all ledger changes; no KubeJS) and `datapacks/exile-ores`. Shader pack: Exile Lantern in `shaders/` (PR #235). Roster: [`pack/ROSTER.md`](../pack/ROSTER.md) (163 Modrinth mods pinned plus CurseForge via packwiz). Mod verdicts are in `docs/handoff/memory/pack-manifest.md`.

## 4. Design principles (Ian's rules, highest first)

1. **One mod.** Everything must feel like one mod: UI, content, art, naming. Aesthetics, cohesion and no visible redundancy come first. Every system has a place on a clear progression.
2. **Verbs, not numbers.** No "stat porn." Every perk, feat, flask property, dish effect, accessory and tier gives a new verb, trait, place or automation. Numbers grow only through flat skill-level bonuses, the Vitality/Stamina/Focus pick each level, and act scaling.
3. **Logical completion.** Any new variant (wood, stone, metal, food, school) exists across every family it belongs to, in vanilla and in every mod's sets. This is checked by the `exile/families` manifest and pack test (#90).
4. **Decor is welcome.** Full decorative families per material. Redundancy is about jobs, not looks. Chipped is the decor-variant mod.
5. **Skeuomorphic first.** In-world surfaces wherever they work. Menus are allowed with a reason: inventory, typing, EMI, deep AE2/Tinkers/Apotheosis screens, Chipped benches.
6. **No expository on-screen text.** Feedback is diegetic: sounds, particles, ghosts of what's needed, the brass glance dial, block states, item wear. Detail lives in the Ledger and tooltips. No text above the hotbar.
7. **Blocks keep their state.** Any of our blocks that holds state or upgrades drops itself when broken, even in creative, and keeps the state on the item. Contents still spill. This is one mechanism (`KeepsState`) plus an audit check. In-world worksites are exempt.
8. **Original content only.** Mechanics may be inspired by Terraria, Vintage Story, Eco, Potion Craft, Dwarf Fortress and Skyrim. Names, art and content are ours. No recreating existing games.
9. **Names in Title Case.**
10. **Never cut what has no working replacement yet.** Use a ledger `hook` row until it lands.

## 5. Decisions (complete list)

Full wording is in `docs/handoff/memory/*.md` and in the root `HANDOFF.md` Decisions section. These are the load-bearing ones.

**Platform and gear**
- NeoForge 1.21.1 (not 26.3).
- Our own ARPG core (Craft to Exile 2 style, not a quest book).
- No vanilla tools, weapons or armor. All gear is Tinkers (Neo Tinkers') with Apotheosis affixes and gems, unified by Exile Tinkers.
- One handle part: tools that need more say "takes 2 handles".
- Elytra, trident and mace are Tinkers-built.

**Skills and leveling**
- 21 skills in three areas of seven.
  - Settle: Mining, Logging, Farming, Fishing, Exploration, Trade, Agility.
  - Make: Smithing, Engineering, Arcana, Alchemy, Cooking, Construction, Tailoring.
  - Fight: Blades, Blunt, Polearms, Archery, Channeling, Summoning, Defense.
- Skills cap at 99. The **character level has no cap** (all 99 = level 124; Legendary resets keep climbing; PR #237).
- Each level gives one perk point and a Vitality/Stamina/Focus pick. Every 10th level gives a feat.
- Vanilla XP is removed; Resonance replaces it.

**Food and body**
- Eco-style calories replace hunger.
- Meals, multiplied by the home score, set an XP multiplier.
- Per-limb damage and sickness.
- Four food tiers: raw, campfire, cooked, complex. A Cooking for Blockheads-style kitchen around a Cook's Table, built by us.

**Act 0 is by hand** (#156, PR #174)
- Knapping on the ground into Tinkers heads, clay forming, pit kiln, charcoal pit, crucible with one-use moulds.
- Bow drill lights campfires, which are placed unlit. Rain douses open fires.
- 1x1 inventory grid. The crafting stump is the first station; the vanilla crafting table is removed.
- The Tinkers part builder comes in Act 1.

**Fuel and fire**
- **Fuel is energy.** Fuelled blocks count any burnable by burn value against an energy threshold. Kindling only ignites.
- **Campfires burn down** in seven visible stages, go out unless refuelled, and are doused by rain.
- **Loose stones and bow drills have durability.** Skeuomorphic actions are animated.

**Storage is a premium**
- Basket: 3 slots.
- Hide sack: 4, carried with its contents.
- Crate: 6 (3 planks + cordage).
- Crock: 4, and storage jar: 6, where food keeps.
- **Stockpiles are roped posts.** Plant 4 sticks and rope the corners with cordage into a quadrilateral. Cordage cost scales with rope length. Size is limited by cordage and Construction, starting at 3x3x2.
  - Piles of 8 blocks per cell, shown visually, on a slate/floor.
  - Tally on a corner post; right-click to view; height resizes live.
- Storage Drawers come at Act 3, made with Resonium. AE2 cells may hold blocks from Act 7. Sophisticated Backpacks are worn (Curios) and are the inventory-growth path.

**Coins**
- One coin per metal (copper/silver/gold/diamond chip and others from Commons).
- **Coins can't be made.** No recipe, press, cast, mint or melt. They come only from loot, drops, trade and bounties.
- Coins live in a player purse that auto-converts.
- On death you drop half the purse (rounded up) plus your full inventory into a GraveStone grave.

**Alchemy and magic**
- **One cauldron family in two tiers.** The Clay Cauldron (Act 0, campfire, water only) and the iron Cauldron. Vanilla and Iron's cauldrons are hidden (PR #194).
- Alchemy uses a Potion Craft-style in-world map.
- A Terraria potion roster is adapted into flasks, draughts and coatings.
- Chemistry uses one periodic table via ChemLib, with six fantasy elements: Resonium, Tensium, Pyrrhium, Fulgurium, Prismium, Nullium.
- One magic system: Iron's Spells, with Tinkers foci. Ars Nouveau is out.

**Shaders**
- **Bespoke shaders.** Exile Lantern, handmade. Never ship Complementary, MakeUp or BSL.
- LabPBR 1.3 `_n`/`_s` maps on our blocks.

**Fluids, colour and power**
- Fluids and gases are one framework: Create pipes, mB, `#c:` tags.
- Colour is consistent across all mods or not at all: 16 dyes as crafted variants, no painting.
- Fission is the Oritech uranium reactor. Titanium is Act 8.

**World and structures**
- Vanilla structures are disabled and rebuilt via the landmark system, with their loot remapped.
- Sunken Foundry: a cryopod Wake Hall at spawn and an irregular 3D labyrinth. Foundry stone is broken only by the first Nether-side Tinkers metal. The Foundry is the only way into the reworked Nether.
- Redwoods grow from 7x7 saplings.
- Finite world before Act 7: depletion, pollution, garbage, no infinite fluids.
- Chunk loading via Outpost Deeds.

**Bosses and endgame**
- The ladder draws on Terraria's **Calamity and Thorium** mods for scale. This is not L_Ender's Cataclysm, which was removed and must never be re-added.
- Dragon, Wither and Warden are rungs.
- Final boss is the Hollow Star.

**Towns**
- Freeform towns; rooms are judged by rules.
- Jev is the tiebreaker. Jev is Ian's TypeSafe model `jev-latest`, server-only. Its key is `TYPESAFE_API_KEY` in Ian's gcloud Secret Manager.
- Villagers are town NPCs with relationships and service refusal.

**Removed (lag or redundancy)**
- Create Aeronautics, Sable, Cosmonautics, Railways Untold, Rechiseled, Silent Gear.
- Immersive Portals is pending (#150, #178).

**Repo**
- Public. Forks may be public. No history rewrite.
- Git: pull and merge into `user/Ian` unless told otherwise.

## 6. Build and install on Ian's Mac

The cloud can't reach maven.neoforged.net, Modrinth or CurseForge. Everything except `libs/exile-rules` tests is built **on the Mac through a Remote Control session**.

- **Layout** (`~/Documents/Projects`):
  - `friendsgiving-mc-27`: main checkout.
  - `fg27-build/`: build worktrees, one per branch, plus `WORKER-BRIEF.md` for build workers.
  - `fg27-build/instances/fg27-first-look`: **the game instance**, shown in the launcher as "Friendsgiving 2027". The world is "Zazzle".
  - `friendsgiving-mc-27-pack/pack-run/`: used by the boot test.
  - `friendsgiving-mc-27-screens`: screenshots.
  - `fg27-art`: the art workspace.
  - `fg27-act0`, `fg-legends`, `fg-worldgen`, `fg-worldgen-105`, `fg-vllzhc`: older worktrees.
  - `composite`: Engineering Journal and Modlab.
  - `modlab`.
- **Build:** in a worktree, run `./gradlew buildMods`. A dev server uses port 25599. Commands for the rules tests, `check_datapacks`, the Exile Lens tour, packwiz export and `pack/tools/boot-test.sh` are in the root `HANDOFF.md` "Set up/run/test/deploy" section.
- **Install into the instance:**
  - Back up `mods/` first, as `mods-backup-YYYY-MM-DD`. Existing backups: `mods-backup-2026-11-28`, `mods-backup-2026-11-29`, `mods-old-exile`, `mods-disabled` (the Sable stack), `moonlight-global-datapacks-backup`, `config-backup-boot-latest` and `datapack-disabled-sable`.
  - Copy the built Exile jars into `mods/`.
  - The instance was last rebuilt from `9c296837`, with Exile jars refreshed by the Act 0 thread.
- **Never launch a second game client while Ian is playing.** Edit `options.txt` or `config/iris.properties` only when the game is closed, and back them up first.
- **Shaders:** `python3 shaders/build.py all` writes `pack/shaderpacks/ExileLantern.zip`. Copy it to the instance's `shaderpacks/` and set `shaderPack` in `config/iris.properties`.
- **Keybinds:**
  - J: Ledger.
  - F8: shader toggle. F7: shader picker. Ctrl+F8: shader reload.
  - X: dodge. V: cast. R: spell wheel. Y: chisel.
  - They ship through Default Options `keybindings.txt`, generated by `pack/tools/keybinds/keybinds.py`, which fails on any clash.
- **Content index:** run `tools/progression/index_jars.py` on the Mac over `pack-run/client/mods` in the foreground; it takes about 11 s. After any generator re-run, run `fixup_datapack.py`, then `check_datapacks`, `check_merges --check` and `check_holes`.
- **Hosting:** e4mc from a client, with ZGC JVM flags.

## 7. Art pipeline

- **Workspace:** `~/Documents/Projects/fg27-art`, not a git repo.
  - Style rules: `STYLE_BRIEF.md`, `METHOD_V2.md`, and `palette.json` (shared ramps).
  - Tools: `tools/check.py`, `quantize.py`, `preview.py`.
  - Work: `batches/` and `out/`.
  - Its own `HANDOFF.md`.
- **Dispatch:**
  - Codex through eng-journal `call_tool start_agent` with harness `codex`, account `codex-df`, access `edit`, and cwd `fg27-art`.
  - Every prompt starts "Read batches/KEEP_GOING.md and obey it". Codex runs end when the model ends its turn.
  - Set `mcp_optional_startup_grace_ms = 15000` in `~/.codex` and in the `accounts/codex-df` and `codex-tpd` `config.toml`.
- **History of methods:**
  1. PixelLab (HTTP MCP `pixellab`, Ian's credits). Ian judged it bad in game on 2026-11-29.
  2. Now: ChatGPT image generation (Codex `image_gen`) per `batches/G1-gpt-image.md`. It drafts at 1024px, area-downscales, uses an adaptive 6-12 colour palette, and adds an outline. Output goes to `out/G1/`.
  3. Surfaces are hand-painted with PIL from `palette.json`.
  4. LabPBR 1.3 `_n`/`_s` maps per `batches/P1-pbr-maps.md`, output to `out/P1/`. Normals are DirectX. Height goes in the `_n` alpha (never 0). F0 is 255 for alloys and coins. Emission goes in the `_s` alpha.
- **Ian's art rules:**
  - Art is top priority: "make it pretty before we do more".
  - Original iterations in vanilla style, 3 per asset, best one chosen. Not recolors.
  - 3D models are Minecraft style: boxes, Box UV, 1/16 texel, no mixels.
  - Machine panels are dynamic.
  - Coins grow in size and ornateness with value.
  - Herbs need crop growth-stage tiles.
  - Judge art in game beside vanilla.
  - Don't wait for Ian's review. The gallery is for visibility, not a gate.
  - Brick B (`out/S2b/foundry_bricks_FINAL.png`) is the style anchor.

## 8. Open pull requests (2026-11-29)

| PR | Branch | State |
|---|---|---|
| #248 | `claude/project-thread-vllzhc` | Draft. Diegetic cues replace hotbar text. Compiling on the Mac. Follow-ups #244-#247. Ian owes a call on #247 (title cards). |
| #235 | `claude/project-thread-ja2kti` | Draft. Exile Lantern shader pack. Not yet run in game (#231-#234). |
| (this PR) | `claude/project-thread-dkp0uq` | This rebuild handoff. |

Also in flight without a PR:
- `claude/project-thread-kd8ril`: EMI pages for every hand process.
- `claude/project-thread-fv1hee`: planned for the ChatGPT art and PBR results.

## 9. Open issues

There are 164 open issues. All of them, with links, are in [`docs/handoff/open-issues.md`](handoff/open-issues.md). Ranking is in the root [`HANDOFF.md`](../HANDOFF.md) Triage section.

By area:
- **Act 0 follow-ups:** #164-#170, #215, #221, #228, #229.
- **Progression hooks:** #114-#128 and #139. Start with #122 (Resonium, Starglass, Shardglass) and #119 (the Tinkers bridge).
- **Exile Core systems:** #16 (world), #19 (combat and body), #20 (crafting), #37 (broken gear), #57 (skills rework hooks), #79-#86 (Jev, body, wiring, food, alchemy).
- **Gear:** #6, #141 (forging), #145 (gear removal), #146 (bridge test), #209 (one handle).
- **UI:** #217 (purse on the Ledger), #219 (Ian plays the Ledger), #226 (ghost icons), #244-#247 (diegetic cues).
- **Shaders:** #231-#234.
- **World generation:** #7, #40-#45, #71, #157, #158.
- **Towns and economy:** #24, #26, #27, #28.
- **Living world:** #153, #171-#177.
- **Frontier and bosses:** #9-#15, #53, #55.
- **Tech:** #8 (Oritech), #54 (bees), #72, #73.
- **Completion:** #90, #52 (materials), #59 (Abiotic Factor verdicts).
- **Pack and boot:** #3, #4, #149, #150, #178, #179.
- **Docs and wiki:** #68, #69, #111.
- **Reviews Ian owes:** #58, #63, #89, #170, #247.

## 10. State of every thread (2026-11-29)

| Thread | State | Where it stands | Pick up with |
|---|---|---|---|
| Show every crafting process in EMI | review_ready | EMI pages for all hand processes, compiling on the Mac in `fg27-build/emi`, branch `claude/project-thread-kd8ril`. No PR yet. | Prompt A |
| Flesh out Act 0 content | working | Rebuilt and installed all Exile jars into the instance. Fixed redwood sign and Cracked Tuning Fork textures (PR #249 merged). | Prompt B |
| Make pack art that looks good in game | working | Checking the ChatGPT art and PBR runs in `fg27-art` (`out/G1`, `out/P1`). | Prompt C |
| Replace hotbar text with in-world cues | blocked on Ian (#247) | PR #248 draft, compiling. | Prompt D |
| Build house detection and rooms UI | working (just started) | Rooms, house detection, Jev tiebreaker. | Prompt E |
| Write a bespoke shader pack | done, untested | PR #235 draft; needs an in-game run while Ian isn't playing. | Prompt F |
| Implement and wire the pack's core systems | done | Uncapped level (PR #237). The design doc still says 1-100. | (none) |
| Clear all open issues and merge open PRs | done | Instance rebuilt to `9c296837`. Aeronautics dropped (#203/#204). | Prompt G |
| Build a Terraria-wiki-style pack wiki | done | Live on GitHub Pages; coins page PR #227. | (none) |
| Build world generation, structures and villages | done | PR #105; landmarks #157/#158; screenshot tour pending (#71). | Prompt H |
| Pull in all pack mods for compat work | review_ready | Immersive Portals fix PR #180; IP left out of the instance. | #150, #178, #179 |
| Bring Dwarf Fortress-style simulation to the world | done | PR #154, Exile Legends; follow-ups #153, #171-#177. | Prompt I |
| Turn the design doc into a book-style encyclopedia site | done | Compendium, PR #70; regenerate after doc changes (#68). | (none) |
| Continue mod pack work from Engineering Journal | review_ready | Origin thread. | (none) |
| Fold every mod's content into the progression | resolved | Ledger waves 1-3b. | (none) |
| Build skills menu and Eco-style HUD | resolved | Ledger UI, PR #222. | (none) |
| Rebuild boss ladder on Calamity and Thorium | resolved | See `terraria-track.md`. | (none) |
| Set up PixelLab across Composite MCPs | resolved | composite#2777 open. | (none) |
| Overhaul villages and the economy | resolved | See `villages-economy.md`. | (none) |
| Hand off to the next agent | this thread | This file. | (none) |

## 11. Project instructions (paste into the new project)

```
Friendsgiving 2027 is a NeoForge 1.21.1 Minecraft mod pack for Ian's friend group. Repo: cybersicilian/friendsgiving-mc-27 (public). Always pull and merge into user/Ian unless told otherwise; agents work on claude/... branches.

Read HANDOFF.md at the repo root first and follow its handoff policy (AGENTS.md): keep HANDOFF.md current, every open piece of work gets a GitHub issue, use eng-journal fork_handoff / merge_handoff.

Top rule: everything must feel like one mod (UI, content, art, naming). Also: verbs not numbers; logical completion; skeuomorphic first; no expository on-screen text (feedback is diegetic); blocks keep their state; original content only; names in Title Case. Full rules: docs/HANDOFF-REBUILD.md sections 4 and 5.

Builds and the game run on Ian's Mac through Remote Control in worktrees under ~/Documents/Projects/fg27-build/. The cloud can only run libs/exile-rules tests. Never launch a second game client while Ian is playing; edit the instance's options.txt only when the game is closed, with a backup.

Art goes through fg27-art on the Mac (Codex via eng-journal start_agent, account codex-df, prompts start "Read batches/KEEP_GOING.md and obey it"). Ian doesn't gate art reviews; ship what looks right in game.

Never commit secrets. The Jev key is TYPESAFE_API_KEY in Ian's gcloud Secret Manager, server-only.

The design document is the source of truth for design: https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm (rebuilt 2026-11-29 from the archive in docs/handoff/design-doc/).
```

## 12. Project memory (paste as the memory index)

Seed each file in [`docs/handoff/memory/`](handoff/memory/) as its own memory, verbatim. The index file is [`docs/handoff/memory/MEMORY.md`](handoff/memory/MEMORY.md). Paste its contents as the memory index. In the new project, update these lines:
- the design doc, gallery and compendium links, to the new artifacts;
- the line about the character level in `friendsgiving-mc-27.md` (already updated to no cap, 2026-11-29);
- add a line: "Rebuild handoff: docs/HANDOFF-REBUILD.md (2026-11-29)."

Files: `MEMORY.md`, `art-pipeline.md`, `art-pipeline-history.md`, `design-principles.md`, `design-rulings.md`, `diegetic-feedback.md`, `exile-core-implementation.md`, `friendsgiving-mc-27.md`, `ledger-ui.md`, `living-world.md`, `pack-manifest.md`, `progression-ledger.md`, `repo-visibility.md`, `shaders.md`, `terraria-track.md`, `villages-economy.md`, `worldgen.md`.

Some memory lines name old-account thread ids (`cmsg_...`). They are history only, and those threads won't exist in the new account.

## 13. Starter prompts (one per open workstream)

Every prompt assumes the thread reads `HANDOFF.md` and this file first.

**A. EMI for every hand process**
> Finish "Show every crafting process in EMI". Branch `claude/project-thread-kd8ril` has EMI pages for every by-hand process (knapping, clay forming, pit kiln, charcoal pit, crucible, stump). It was compiling on my Mac in `~/Documents/Projects/fg27-build/emi`. Get it to build, check each page in a dev client while I'm not playing, open a draft PR into user/Ian, and merge when it's clean.

**B. Act 0 content**
> Continue "Flesh out Act 0 content". Work the Act 0 triage in HANDOFF.md, in order: #228 (roped stockpiles playtest), #229 (campfire stages), #221 (fuel energy), #215 (animations), #164 (full by-hand path), then #165-#170. Build on my Mac through Remote Control; install jars into the fg27-first-look instance only after backing up mods/.

**C. Pack art in game**
> Continue "Make pack art that looks good in game". The pipeline is in docs/HANDOFF-REBUILD.md section 7 (ChatGPT image gen per batches/G1-gpt-image.md, LabPBR maps per batches/P1-pbr-maps.md, in ~/Documents/Projects/fg27-art). Review out/G1 and out/P1 in game beside vanilla, ship the good ones on a branch into user/Ian, and keep filling in known content with as many parallel Codex jobs as work.

**D. Diegetic cues**
> Continue "Replace hotbar text with in-world cues". PR #248 (branch claude/project-thread-vllzhc) replaces hotbar text with the Cue kit. Get it compiling on my Mac, play each cue once, and work #244-#246. Ask me once about #247 (title cards) with a decision card.

**E. Rooms and houses**
> Continue "Build house detection and rooms UI": Exile Core's room scanner (door flood fill, furniture value table, diminishing returns), house detection shared with Exile Commons and Frontier NPC housing, a skeuomorphic rooms view, and Jev (TYPESAFE_API_KEY from my gcloud Secret Manager, server-only) as a sparing tiebreaker fed by silent room screenshots. See #27 and the villages-economy memory.

**F. Shader pack in game**
> Finish "Write a bespoke shader pack". PR #235 (branch claude/project-thread-ja2kti) has Exile Lantern. When I'm not playing, back up and edit the fg27-first-look instance's options.txt and config/iris.properties (keys in docs/HANDOFF-REBUILD.md section 6), install the zip, run it, and work #231-#234.

**G. Issue sweep**
> Take the top unclaimed item in HANDOFF.md's agents' lane, claim it, and work down the triage. Merge finished PRs into user/Ian.

**H. World generation looks pass**
> Continue world generation. Build exile-wilderness on my Mac, run the Exile Lens `survey` and `redwoods` tours, judge the screenshots (#71), then work #40-#45 and the landmarks #157/#158.

**I. Living world**
> Continue Exile Legends (#153): compile the whole mod on my Mac, play each feature once in a dev client (commands in its README), then work #171-#177.

**J. Design doc rebuild** (done 2026-11-29: https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm)
> Rebuild the Friendsgiving 2027 design document as a Claude Doc with 9 tabs from docs/handoff/design-doc/ in the repo (Design, What's in the pack, Materials, Skills and perks, Flora fauna and food, Alchemy, Magic, Living world, By hand). Keep the content verbatim, fix the level cap line (no cap, PR #237), then update project memory with the new link.

## 14. What's archived in this PR

- `docs/handoff/design-doc/`: all 9 design document tabs as exported on 2026-11-29. Three are Markdown. Six are PDF, each with a `.txt` text extraction beside it.
- `docs/handoff/memory/`: the 17 project memory files, verbatim.
- `docs/handoff/open-issues.md`: every open issue.
- Older Nov-28 Markdown exports of some tabs also live in `tools/encyclopedia/src/`. The 2026-11-29 archive above is newer.
