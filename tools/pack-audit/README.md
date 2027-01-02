# Pack Audits

Run `python3 tools/pack-audit/check.py` from the repository, and `python3 -m unittest discover -s tools/pack-audit -v` for its regression tests.

## Offhand Field Notes

Run `python3 tools/pack-audit/offhand_notes.py` from the checkout. Checks runs it on every push and pull request.
The audit finds item use methods, direct offhand checks, helper calls and hand recipes in Exile Java sources.
It checks English wording, known gameplay registrations and the Field Notes display path.

- For a new tool, implement `OffhandUse.Tool` or list each registered ID in `exile_core:offhand_tools`.
- For a contextual action, register the gameplay predicate with `OffhandUse.register`. Map its operand to the note in `CONTEXT` or the item class in `EXTERNAL`. Add passive actions to `ACTIONS` when no direct operand identifies them.
- Check a flagged use in gameplay before classifying a supply or non-tool. Keep exceptions narrow. A main-hand-only early return is recognized automatically.
- Source matching cannot resolve arbitrary Java, inherited behavior, nested tags or external jars. Check changed mods in the combined pack, run `offhandNotesFollowTools` and inspect the hovered stack. Include Left Handed when a main-hand action takes priority.

## Redstone References

Service arms use a **Smart Observer** aimed horizontally into the machine. Rail sensing uses a **Train Observer**. The vanilla Observer is retired. Keep the ingredient swap and the structure-only Warding Eye conversion. After a build is authorized, check placement, creative search, legacy signal output and service links with the power and service GameTests and a client.

The default pack audit and the independent **Redstone References** job in **Checks** flag retired player wording and readout icons (#3427). Run the same source check before committing new content. It needs Python 3.11 or newer and the checkout alone.

```sh
python3 tools/lang/power_words.py --check-owned
python3 -m unittest discover -s tools/lang -p 'test_power*.py'
```

Check each reported file and key. Use **Signal Wire** for controls, **Energy Wire** for FE and **Cinnabar Dust** for the material. Keep registry IDs, translation keys and link targets intact. For example, `create:redstone_link` has the displayed name **Signal Link**. Fix authored text or the generator that supplies it so the next refresh keeps the correction.

- The source check reads English translations and manuals, built-in packs, direct Java labels, active progression names and gates, guides and machine controls. It checks each file before another translation can mask the same key.
- `tools/progression/regen.sh --check` also runs `python3 tools/lang/power_words.py --check-pack` for both generated translation packs and `python3 tools/progression/test_wiring_routes.py --index DIR` for the effective recipes and stock. The translation check matches every packwiz pin by hash in the installed client and server folders. Pass `--mods DIR` to that check for an additional local copy. Old unlisted jars are ignored.
- Before wiki upload, `python3 tools/lang/power_audit.py --site tools/wiki/dist` checks rendered pages, accessibility labels and search results. Run it against existing output to inspect a site without regenerating it.

## Family Inventory

For metals, run `python3 tools/textures/metal_family.py --check`. The registered forms in `METALS` determine which variants require foil and springs. The audit checks their item and tag proofs alongside the other members, including the metals that supply fittings alone.

**The family audit (#90).** `exile/families/pack.json` (Exile Core) lists each family's required members and every variant (design: "Logical completion: the families"; rules 5 and 6). Each required member of a variant is one of:

- **filled**: `{"item": id}` (with `tags` the item must carry), or a non-item proof: `{"data": id}` (a data file the content index lists, such as a Tinkers material definition), `{"recipe": id}` or `{"source": path}` (one of our files that holds the rule, such as the gamerules that make water and lava sources finite);
- **cut**: `{"cut": "reason"}`, when the member does not fit the variant (no boats for nether woods, no ore for an alloy); a whole variant or family can be cut the same way;
- **open**: `{"open": "#N"}`, missing content tracked by issue N.

A member with none of these is a gap. `check.py` exits 1 on any gap and lists the open members by issue; `--strict` fails on open members too (the family is complete when that passes). `--index PACK_RUN/content-index` also proves each listed member against the pack: the item exists and is not in `c:hidden_from_recipe_viewers` (a hidden item does not complete a family), and each data file and recipe exists. Every Compat's items (`everycomp:<module>/<wood mod>/<wood>_<piece>`) are made at runtime and only FamilyGameTest sees them. A variant may carry its own `required` list, replacing the family's, when it has only some of the members (the pack's third-party woods, written by `mods/exile-core/tools/gen_wood_family.py`, #1253; a rubber log is a jungle log). Local item tags are checked through source tag references.

`python3 tools/pack-audit/family_fill.py [--index DIR] [--write]` fills unlisted members from the content index by each family's naming rules (in the script; `{v}` is the variant, `#tag`, `@data`, `%recipe` and `ec:` rules are described in its docstring), skipping hidden items and never touching a member that is already filled, cut or open. After adding a variant or after new content lands, run it, then `check.py --index`, and decide what is left: cut it with a reason (and a line in `docs/progression/DESIGN-CALLS.md` when it is a real choice) or open it on an issue. Do not invent item ids to turn the audit green.

FamilyGameTest (`./gradlew :exile-core:runGameTestServer`, full pack for full proof) checks the listed items and tags of loaded mods in the real registries after reload (a member with `"requires": "<modid>"`, such as a Dynamic Trees seed whose family is `only_if_loaded` that mod, is skipped when the mod is absent); cut, open and non-item members have nothing to check there. The source audit also checks a small set of known forbidden whole-mod alternatives and the Frontier/Commons duplication; it does not prove recipes, reachable items or every redundancy row.

## Source Audits

- `python3 tools/pack-audit/check.py --redundancy` (#31): the design doc's redundancy audit as data (`FORBIDDEN`, per
  job, the packwiz mods the pack does not keep beside its one choice) over `pack/mods`, plus competing source
  implementations of one job in our mods. Runs in CI. A removed system's items and recipes are held out elsewhere:
  the ledger's cuts drop their recipes by output (`recipe_rules/ledger_cuts.json`, #607), `check_datapacks.py`
  refuses our own recipe for a cut item (#922), `check_holes.py` lists `cut-made`, and `no_vanilla_gear.py` covers
  gear. Without `--redundancy` it also checks the family inventory (#90) and redstone references (#3427).

- `python3 tools/pack-audit/action_bar.py` (#518): fails on any action-bar or title-card call (`displayClientMessage`, `setOverlayMessage`, `ClientboundSetActionBarTextPacket`, title packets) and any chat to a player (`.sendSystemMessage(`, #665) in `mods/exile-*` Java outside the allow-list in the script, each entry with its reason, and on allow-list entries that no longer match anything. Feedback goes through Exile Core's Cue kit (`docs/feedback.md`). Runs in CI (`.github/workflows/checks.yml`) with the unit tests above.
- `python3 tools/pack-audit/howto_coverage.py [--report]`: every block of ours worked by hand (its class overrides
  `useWithoutItem` or `useItemOn`) has a how-to card: a hint with `"tooltip": true` whose `match` names it (an id, a
  glob, or a tag our sources fill; a bare `*` is no card), so it stands by the block the first time and H calls it
  back. Blocks that need none (a plain chest, an item-frame rack) are in its `EXEMPT` with their reason. `--report`
  also lists blocks registered in loops it can't map to an id; give those cards by hand. Runs in CI.
- `python3 tools/pack-audit/keeps_state.py`: every block entity keeps its state on the item or is `@KeepsState.Exempt`. A mod that doesn't depend on Exile Core (Ramps, the Tide fork) can't name the annotation, so its exemptions and reasons sit in the script's `EXEMPT`. Runs in CI (`.github/workflows/checks.yml`).
- `python3 tools/pack-audit/mixin_statics.py` (#2283): fails on any non-private static field or method in one of our mixin classes that isn't `@Shadow` or `@Overwrite` (mixin interfaces and nested types are exempt). Mixin refuses such a class at load, its mod's construction fails, and no mod gets its registry events, so the crash lands somewhere unrelated (Immersive Armors' "Registry is already frozen", 5 Dec). Shared constants go in a plain class outside the mixin package. Runs in CI.
- `python3 tools/pack-audit/zfight.py [--run INSTANCE] [--all] [--fix] [--override ID...]`: z-fighting in block and item models (2026-12-10, Ian's cowhide rug). Reads every model the pack loads (vanilla's jar, the instance's jars and resource packs, then our mods, data packs and resource packs) and reports faces of one model that share a plane and overlap (`coplanar`), faces lying on a block boundary facing into the block, on the neighbour's face (`boundary`: a carpet plane at y=0), and flat elements that meet the same face of a copy of the block next door (`spill`: a rug two blocks wide). Exit 1 on any hit in our models; `--all` lists third-party ones too (about 9,500, mostly small details in Handcrafted and Create addons). `--fix` separates our hits in place (the smaller face lifted 0.05 px, a boundary face moved 0.05 px into its block); the generators `works_kit.model`, `gen_act0.py` and `gen_snuffed.py` separate what they write with the same code (`tools/model-preview/coplanar.py`). `--override` writes separated copies of third-party models into Exile Core, which must load after their mod (Immersive Weathering's leaf piles and Quark's flowerbeds so far). Wide rugs are staggered by `tools/decor/stagger_rug.py` (quarters at heights by world side, so neighbours never share a plane). Not in CI: it needs an instance's jars for parents. Tests: `test_zfight.py`.
- `python3 tools/pack-audit/lang_keys.py` (#536): fails when any of our lang JSONs (mods/, datapacks/, resourcepacks/) names a key twice: the JSON still parses, but the game keeps only the last text. Runs in CI with the others.
- `python3 tools/pack-audit/alchemy_lang.py` (#1111): fails when an alchemy effect (name or description) or ingredient in a mod's rosters has no key in its en_us.json, which recipe cards and recipe pages would show raw. `mods/exile-core/tools/gen_alchemy.py src/main/resources` merges the names in. Runs in CI.
- `python3 tools/pack-audit/static_trees.py [--run PACK_RUN] [--report]` (#1235, #812): lists everything that still places a static tree: biome features after the biome modifiers and Dynamic Trees' cancellers (its own, dtterralith's and Exile Core's `trees/exile_core`, with the decoration stages each works in and the trees a patch hides from them), template pool elements, and our Java that names vanilla's trees. It reads vanilla's and NeoForge's jars, the pack's jars (`pack-run`, or an instance folder with `--run`; run it on the newest) and our mods and data packs; kept static trees are `#dynamictrees:feature_canceller_exclusions` and the script's `EXCEPTIONS`, each with its reason. Exit 1 on any. Trees built into structure templates are not read: Exile Core's `compat.StructureTrees` piece stage turns them into Dynamic Trees saplings as each piece is placed (Ian, 14 Dec 2026). `StaticTreesGameTest` (exile-core, `-PwithDynamicTrees`) is its in-game twin. Runs in CI when `EXILE_PACK_RUN` points at a pack-run.
- `python3 tools/pack-audit/no_vanilla_gear.py --index DIR [--run PACK_RUN] [--report]` (#145): lists every effective recipe and every loot table (the jars' in `pack-run`, the data pack's over them) that can still hand out vanilla gear the ledger cuts (rule 6; mount and pet armour are kept, and so are the bows, crossbows and tridents of mob-equipment tables, which the mobs' AI needs). `tools/progression/scrub_gear_loot.py` (run by `regen.sh`) rebuilds the loot leaks as Tinkers gear. Needs the content index (`tools/progression/index_pack.sh`) and `pack-run`; it exits 1 on any leak. `regen.sh` runs it (and `--check` fails on it), and CI runs it when `EXILE_INDEX` and `EXILE_PACK_RUN` point at both (skipped otherwise, #844). `test_no_vanilla_gear.py` covers the scrub and the worn-ranged exemption.
