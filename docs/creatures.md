# Creature remodels

Ian, 2026-12-07: "Mobs like rats need new models as well, chatgpt that sucker". Another mod's mob whose look falls
short keeps its behaviour, sounds and drops, and is drawn with a GeckoLib model of ours in place of its own. The rat
(Naturalist) is the first; the rest are listed in [#2710](https://github.com/cybersicilian/exilecraft/issues/2710).
Ian chose the order by card on 2026-12-07: **critters first** (the small animals you catch, keep and look at up
close: Naturalist's butterfly, caterpillar, firefly, clam, starfish, ant, mole, hedgehog and lizard with its dropped
tail), then the animals two or three mods each add (crab, turkey, deer and others: one canonical look, the doubles
hidden), then large fauna.

## The look

Vanilla's own style, judged beside a vanilla fox: boxes on whole pixels, one texel a model pixel (bosses are 2×; a
small mob is not), skins painted from the shared ramps in `tools/textures/palette.json` (`rat_fur`, `rat_belly`,
`rat_skin`, `rat_tooth`, and the variants' `rat_fur_black`, `rat_fur_white`, `rat_eye_albino`). More articulation than
the mob it replaces: a tail in four segments, ears, nose and paws that move on their own.

## Pipeline

0. **Briefs**: one row per creature in `tools/textures/creature_drafts/briefs.py` (look, size, hook bones, clips,
   variants, extra rules), `python3 briefs.py write` turns it into the two prompts below. The rat's were written by
   hand first and are the worked example the others are told to read.
1. **Concept** (ChatGPT image generation through `codex exec`): `<model>_prompt.txt` draws `<model>_raw.png`, a sheet
   of side, front, three-quarter back and one characteristic pose, on magenta (the butterflies also draw a sheet of
   their seven species' wings).
2. **Model and clips** (the same Codex run carries on with `<model>_model_prompt.txt`): `<model>.geo.json` (shape
   only, UVs repacked later), `<model>.materials.json` (a ramp per bone), `<model>.ramps.json` (ramps sampled from its
   own sheet), `<model>.variants.json` (ramp swaps and decals per variant), `<model>.animation.json` (clips named for
   the states below) and `<model>_build.py`, the generator it wrote, with checks (mirrored twins, feet on the ground
   in every frame of the grounded clips). `creature_drafts/draft.sh NAME ...` runs a few at a time; run it with the
   command sandbox off (inside it Codex can't reach chatgpt.com).
3. **Write**: `python3 tools/textures/creatures.py` merges the drafts' ramps into `palette.json`, paints a skin per
   variant (ramps swapped on the same UVs, decals pasted: a drawn picture fitted onto a bone's face, its background
   cut out so a flat wing takes its outline), a `_glowmask` where a bone glows, stands flush faces apart, thins and
   unclips the clips and writes `geo/`, `animations/` and `textures/entity/remodel/` under Exile Core. `--check`
   exits 1 when anything on disk is stale. The geo viewer (`tools/textures/geo_viewer/`) plays the files.
4. **Wire**: one row in `remodel/Remodel.ALL` (`Remodel.of(id, shadow, fallback, clips...)` and `.once`, `.hold`,
   `.show`, `.glow`). A row whose model is not in the jar is skipped, so a mob keeps its own look until its draft is
   built.

## In game (`exile_core/remodel/`)

- `RemodelClient` registers `RemodelRenderer` for each row whose mob exists, at the lowest priority (and Exile Core
  loads after Naturalist), so ours replaces the mod's renderer. Only with GeckoLib loaded.
- `ClipStates.pick` plays the first clip whose state holds. A clip named `walk` follows the mob's own
  `walkAnimationState` field when it has one (vanilla's `AnimationState`, which most mods animate by), so the remodel
  sits, rears and sleeps exactly when the mob thinks it does; without one it reads `sleep`, `sit`, `swim`, `run`,
  `walk` from vanilla state, and `idle` always. Clips blend over 4 ticks.
- The skin is `<model>_<variant>.png` for the mob's variant (vanilla `VariantHolder`, or Naturalist's
  `getVariantString()`), falling back to the row's fallback for a variant we drew no skin for.
- The head turns to where the mob looks, over the clip (not asleep); babies are drawn at half size.
- A `once` clip (the clam opening, the mole digging down) plays and gives way when its length has run since its state
  started; a `hold` clip (the hedgehog curling up) keeps its last frame while its state lasts. Ours advances the
  states' clocks, as the mod's own renderer did.
- Bones by name: `dye...` bones show only while the mob is dyed and take the dye's colour (Naturalist's hats);
  `only_<variant>...` bones only on that variant (the bearded dragon's beard); a row's `.show(bone, flag)` shows a
  bone while the mob's boolean method holds (the lizard's tail, `hasTail`; the clam's pearl, `hasTreasure`).
- `.glow(flag)` lights the `_glowmask` while the flag holds (the firefly's lantern, `isGlowing`).

The rat's clips are Naturalist's states: `idle`, `walk`, `run`, `swim`, `standing` (rears up to beg when you hold its
food), `sit` (tamed and told to sit), `sleep`.

## Our own mobs (2026-12-16)

Ian, 2026-12-17 UTC, of the boss repaint: "Not just bosses, but the mobs, etc." Every mob of Exile Frontier that stood
on a striped-box stand-in has its own model and skin, built in code rather than drafted:

- `tools/textures/fauna/`: one module a group (hounds, grazers, crawlers, diggers, flyers, shells, walkers, castings,
  moon), each listing its `FAMILIES`. A family gives `build(m, form)`, its `FORMS` (a colour, grain and finish per role)
  and its `CLIPS`; `kit.py` holds the shared limbs, wings and gaits.
- `python3 tools/textures/mobs.py` writes a model, clips and skin per form, all under the entity type's name, which is
  what the renderer and the hitboxes (the `*Parts` classes) load. `--check` finds stale files, `--only FAMILY` and
  `--sheet OUT.png` draw without writing, `--pose CLIP:T` draws a moment of a clip.
- `python3 tools/textures/mob_checks.py` poses every form through every clip and reports limbs that cross or sink into
  the ground; `minecrafty.py --check` holds them to docs/plans/mob-rosters.md, "Mobs feel like Minecraft".

A breakable zone is a bone of the zone's name, with `<zone>_stump` beside it for what is left. Clip names and lengths
belong to the Java entities. The gale rider's clips are kept by hand. Not compiled or seen in game yet.

## Where it stands (2026-12-08)

All ten critters are built and wired, not yet compiled or seen in game: rat, lizard and its tail, butterfly (seven
species by wing decal, 6×9 wings drawn from above, head up; see `creatures.py` on decals), hedgehog, clam, firefly,
mole, caterpillar, starfish (orange, red, blue, purple), ant. The last three were drafted on the `codex-tpd` login
(`CODEX_HOME=~/.eng-journal/accounts/codex-tpd draft.sh ...`) while the default one's quota was spent. To look at: the
lizard is lumpy at a distance and the bearded dragon's beard barely reads. Next tier: crab, turkey, deer and the other
animals several mods add (#2710).
