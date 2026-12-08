# Creature remodels

Ian, 2026-12-07: "Mobs like rats need new models as well, chatgpt that sucker". Another mod's mob whose look falls
short keeps its behaviour, sounds and drops, and is drawn with a GeckoLib model of ours in place of its own. The rat
(Naturalist) is the first; the rest are listed in [#2710](https://github.com/cybersicilian/exilecraft/issues/2710).

## The look

Vanilla's own style, judged beside a vanilla fox: boxes on whole pixels, one texel a model pixel (bosses are 2×; a
small mob is not), skins painted from the shared ramps in `tools/textures/palette.json` (`rat_fur`, `rat_belly`,
`rat_skin`, `rat_tooth`, and the variants' `rat_fur_black`, `rat_fur_white`, `rat_eye_albino`). More articulation than
the mob it replaces: a tail in four segments, ears, nose and paws that move on their own.

## Pipeline

1. **Concept** (ChatGPT image generation through `codex exec`): `tools/textures/creature_drafts/<model>_prompt.txt`
   draws `<model>_raw.png`, a sheet of side, front, three-quarter back and one characteristic pose, on magenta.
2. **Model and clips** (the same Codex run carries on with `<model>_model_prompt.txt`): `<model>.geo.json` (shape
   only, UVs repacked later), `<model>.materials.json` (a ramp per bone), `<model>.animation.json` (looping clips
   named for the states below) and `<model>_build.py`, the generator it wrote, with checks (mirrored twins, feet on the
   ground in every frame of the grounded clips).
   Run from the drafts folder with the command sandbox off:
   `codex exec -m gpt-6.1-sol -c service_tier=default -s workspace-write "$(cat <model>_prompt.txt)"`.
3. **Write**: `python3 tools/textures/creatures.py` paints a skin per variant (`VARIANTS`: ramps swapped on the same
   UVs), stands flush faces apart, unclips the clips and writes `geo/`, `animations/` and `textures/entity/remodel/`
   under Exile Core. `--check` exits 1 when anything on disk is stale. The geo viewer
   (`tools/textures/geo_viewer/`) plays the files.
4. **Wire**: one row in `remodel/Remodel.ALL` (entity id, model, shadow, fallback variant, clips in precedence).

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

The rat's clips are Naturalist's states: `idle`, `walk`, `run`, `swim`, `standing` (rears up to beg when you hold its
food), `sit` (tamed and told to sit), `sleep`.
