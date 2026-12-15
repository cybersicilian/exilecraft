# Structures from models: concept art to 3D to blocks

Ian, 2026-12-04: "we need to build out more structures and structure diversity. could we do 3d modelling with chatgpt
and then convert those into structural analogues and create that into a workflow?"

Our structures are built in code (landmarks, capitals, the Grove, Kaplan's keep) or come as other mods' templates. Code
builders are good at towns and rooms and poor at one-off hero shapes: a sea-stack citadel, a domed basilica, a
forge-hall under an aqueduct. This workflow makes those shapes from a model and turns the model into a block
**analogue**: the same silhouette and massing, in our palette, with slopes as stairs and ledges as slabs.

ChatGPT does not make meshes. It makes the look (a concept painting, an elevation, then an architect's sheet of
front, side and plan); Claude models the building in Blender from those drawings with a kit of parts; Python makes
the blocks. Ian, 2026-12-04: "use ChatGPT and you start modelling it yourself". Image-to-3D (the Blender MCP's
`generate_3d`) stays possible for rough masses, but every generator is off in our add-on, and it would bill the
account set up there.

## The steps

| # | Step | Tool | Out | Judged by |
|---|---|---|---|---|
| 1 | **Concept**: an establishing painting, a clean three-quarter view of one building on flat grey, then an orthographic sheet of the same building (front, side, plan, one scale) | ChatGPT image generation through `codex exec` ([chatgpt-art](handoff/memory/art-pipeline.md); prompts kept beside the images) | `tools/structures/models/<site>/concept.jpg`, `elevation.jpg`, `orthographic.jpg`, the prompts | Ian, on the concept |
| 2 | **Mesh**: Claude builds the building in Blender from the sheet, a script of kit parts (`tools/blender/kit.py`: boxes, gables, lean-tos, columns, drums, domes, apses, cones, discs, arch panels), one unit a block | Blender 5.2 with MCP for Blender | `<piece>.py` (the script, the source of truth) and `<piece>.glb` | a Blender `look` against the sheet |
| 3 | **Blocks**: cells tested against the solid, shapes from the cells, materials from the surface colour matched to the site's palette | `tools/structures/mesh_to_blocks.py` | `<piece>.nbt` (a vanilla structure template) and `<piece>.png` (front, side, top) | the preview, then the blocks themselves in Blender: `tools/structures/blocks_obj.py` writes the template as an OBJ of cubes, slabs, stairs and posts to import |
| 4 | **Detail**: doors, windows, stairs inside, floors, lights, furniture, loot; the parts a model never has | the capitals' `BuildingPlanner`/`Furnisher` for rooms, by hand for the rest | the finished template | in game |
| 5 | **Place**: the template laid per chunk at its site, levelled or embedded, rewritten through `StructureRewrites` like every structure | Exile Wilderness (template sites, [#2262](https://github.com/cybersicilian/exilecraft/issues/2262)) | the site in the world | Ian, in game |

**Modelling for blocks.** Build at the block grid: whole units on faces where you can, walls at least one block
thick, details that should read at least a block across. Windows, doors and gilt lines are thin **painted** panels on
the wall in their own materials (`window`, `door`, `trim`), passed to the converter with `--paint`: they turn the
wall's own blocks to glass or gold instead of jutting out a block. Every part is a closed solid wound one way (the
kit does both), so overlapping parts simply join. Rough masses (a sea-stack, a cavern spur) are lofts of rings in the
same kit, or a mesh brought in from elsewhere and converted with `--inside flood`.

## The converter

`python3 -I tools/structures/mesh_to_blocks.py model.glb --palette tools/structures/palettes/<site>.json --height 96 --fill shell --carve --out build/x.nbt --preview build/x.png`

- **Input**: OBJ (with its MTL) or GLB, the formats image-to-3D services and Blender export. Textured models are
  coloured from the texture at each point; flat ones from their material colour (`mesh_io.py`).
- **Size**: `--height` in blocks, or `--scale` blocks per mesh unit. Y is up (glTF's frame is the game's: +x east,
  +z south); an OBJ from a Z-up tool takes `--up z`.
- **Solid** (`voxel.py`): with `--inside parity` (the default, for built models) each block is split into 2x2x2
  cells, and a cell is filled when at least half its volume is inside the model, found by counting, up each column,
  the surfaces a ray enters and leaves (non-zero winding, at quarter-block resolution). Faces on block boundaries
  stay on them, and a 45-degree roof's diagonal blocks come out six cells full: stairs. `--inside flood` floods the
  outside round the sampled surface instead, for generated meshes full of holes.
- **Shapes**: all eight cells filled is a full block; the bottom or top four a slab; four plus two on one side a stair
  whose high step faces that side; a thin upright run a wall post; anything mostly filled a full block. The table is
  `SHAPES`, and `test_mesh_to_blocks.py` checks it.
- **Inside**: `--fill solid` fills the inside with the palette's `core`; `shell` keeps walls `--shell` blocks thick
  and leaves the inside empty, written as air with `--carve` so placing the template clears land or water there;
  `surface` keeps only what the mesh's skin passes through.
- **Materials**: the surface colour per block, matched in CIELAB to the nearest **family** of the palette, then a
  majority vote over each block's neighbours (`--smooth`) so a noisy texture reads as courses, not confetti. A
  family names its `full` block and, where it has them, `slab`, `stairs` and `wall`.
- **Palettes** (`tools/structures/palettes/`): one per site, five to eight families, vanilla blocks so the
  structure rewrites and the decor motifs see them as they see any template. Colours are each block's average
  texture colour.
- **Out**: a structure template (`nbt_write.py`, DataVersion 3955 for 1.21.1) and a preview sheet. The template is
  cropped to its blocks, so its base (where it meets the ground) is y 0. It loads with `/place template` (vanilla)
  for a look in game.
- **Judging as blocks**: `python3 -I tools/structures/blocks_obj.py x.nbt --palette <palette> --out x_blocks.obj`
  writes the template's blocks in their shapes (faces between full blocks dropped), and Blender imports it
  (`bpy.ops.wm.obj_import`, Z up) for a look from any side. Build that geometry outside Blender: building it
  face by face inside Blender's Python got Blender killed on a loaded machine.

Tested: `python3 -I tools/structures/test_mesh_to_blocks.py` (the shape table; a tower with a pyramid roof whose four
slopes come out as stairs facing the peak, its walls as full blocks, its inside carved). First real piece: the
Basilica of the Lens ([#2263](https://github.com/cybersicilian/exilecraft/issues/2263)): `basilica.py` (158 kit parts)
to `basilica.glb` to `basilica.nbt`, 84 x 99 x 106 blocks, 29,170 blocks (smooth quartz, polished diorite, gold,
light blue glass; 2,512 stairs and 4,349 slabs, mostly roofs and the dome); `basilica_blocks.jpg` is the block
render. As a site it is converted without `--carve` (80 x 92 x 104 cropped, no air entries) and placed as
`exile_wilderness:basilica_of_the_lens`; not yet furnished ([#2266](https://github.com/cybersicilian/exilecraft/issues/2266)).
The carved conversion (84 x 99 x 106, with its air) is also Grand Aester's seat: a capital building kind with a
`template` field is placed whole on the plot the city planner reserves for it
([#3415](https://github.com/cybersicilian/exilecraft/issues/3415), [capitals.md](capitals.md)).

## Placing a template site

Exile Wilderness's `template_site` structure type (`world/site/`, [#2262](https://github.com/cybersicilian/exilecraft/issues/2262))
places any template whole. Put the `.nbt` in `data/<ns>/structure/sites/<site>.nbt` and a structure beside it:

```json
{"type": "exile_wilderness:template_site", "template": "exile_wilderness:sites/basilica_of_the_lens",
 "ground": "surface", "sink": 0, "clear": true, "foundation": {"Name": "minecraft:polished_diorite"}, "apron": 0,
 "biomes": "#minecraft:is_overworld", "step": "surface_structures", "spawn_overrides": {}, "terrain_adaptation": "none"}
```

- **Where**: centred on the start chunk, turned a random quarter about its own centre, its base on the median ground
  under its footprint (`ground`: `surface`, where water's top counts, or `ocean_floor`), less `sink` blocks.
- **How**: one piece, which vanilla's template piece lays one chunk at a time (each pass clipped to its chunk), so
  there are no seams and no chunk holds more than its share. Each pass first clears the plot (the template's box from
  its base up) in its chunk when `clear` is on, so templates carry no air; then, with a `foundation` block, fills
  down under every column the base fills, to the ground or 48 blocks.
- **Approaches** (`apron`, 0 to 48 blocks, default 0; [#3446](https://github.com/cybersicilian/exilecraft/issues/3446)):
  `SiteApron` grades a band that wide round the footprint, so the plot's edges meet the land as walkable slopes and
  never as a wall or a drop. d blocks out, the ground's top stands at most (d + 1) / 2 blocks above or below the base
  (one step every two blocks): higher ground is cut back and its own top block laid on the cut, lower ground is built
  up with the foundation block (stone without one) under the same top, and nothing is left over the graded top. Columns
  holding water, columns inside another structure's piece, and ground taller than the scan (the slope's top plus 16)
  are left as they stand. The piece's box reaches over the apron so every chunk it touches gets the pass; the width is
  saved in the piece (`Apron`), and pieces saved before it have none. The Wayworks market uses 24 blocks
  (`MarketQuarter.APPROACH`), enough for twelve blocks of difference.
- **Limits**: a template may reach 120 blocks from its centre (a start's pieces stay within eight chunks of it). The
  plot is a box: on steep land it leaves a cut; terraced plots are [#2264](https://github.com/cybersicilian/exilecraft/issues/2264).
  No structure set yet: a site comes in with `/place structure exile_wilderness:<site>` until its place in the world
  is decided (Grand Aester [#2266](https://github.com/cybersicilian/exilecraft/issues/2266)).
- **Tested**: `TemplateSiteGameTest` (batch `template_site`) lays `sites/test_site` (`tools/structures/test_site.py`)
  across four chunks in every quarter turn and checks it block for block against the template laid whole, the cleared
  mound, the foundation and the open bay, and a save and load of the piece. `SiteApronGameTest` (same batch) grades
  a bank, a ditch and a pool round it and checks every apron column's slope and headroom, the untouched pool and ground
  past the apron, and the apron kept through a save.

## Rules it keeps

- **It has to look good** (`docs/worldgen.md`). The preview is a gate, not a formality: a blobby generated mesh is
  redone or rebuilt from the kit, never shipped because it converted.
- **Block art in the vanilla style, never recolours** (block-art memory): palettes pick existing blocks, and
  detail is added by hand or by the furnisher, not by inventing a block per colour.
- **No mod names to the player; sites from the ledger.** A model-made site is still a site the history makes
  ([lore-generation.md](lore-generation.md)): it stands where its feature is, and its names and book come from the
  site ledger.
- **Memory.** Big templates are placed per chunk, never loaded whole into one piece (the capitals' rule).
