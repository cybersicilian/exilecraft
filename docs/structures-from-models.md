# Structures from models: concept art to 3D to blocks

Ian, 2026-12-04: "we need to build out more structures and structure diversity. could we do 3d modelling with chatgpt
and then convert those into structural analogues and create that into a workflow?"

Our structures are built in code (landmarks, capitals, the Grove, Kaplan's keep) or come as other mods' templates. Code
builders are good at towns and rooms and poor at one-off hero shapes: a sea-stack citadel, a domed basilica, a
forge-hall under an aqueduct. This workflow makes those shapes from a model and turns the model into a block
**analogue**: the same silhouette and massing, in our palette, with slopes as stairs and ledges as slabs.

ChatGPT does not make meshes. It makes the look (concept and an orthographic view); an image-to-3D model makes the
mesh; Python makes the blocks. Claude can also build a mesh by hand in Blender from the concept, which is the better
road for crisp, regular architecture.

## The steps

| # | Step | Tool | Out | Judged by |
|---|---|---|---|---|
| 1 | **Concept**: an establishing painting and a clean orthographic or three-quarter view of one building on flat grey | ChatGPT image generation through `codex exec` ([chatgpt-art](handoff/memory/art-pipeline.md); prompts kept beside the images) | `tools/structures/models/<site>/concept.jpg`, `elevation.jpg`, `prompt.txt` | Ian, on the concept |
| 2 | **Mesh**, one of two roads: (a) image-to-3D from `elevation.jpg` (Blender MCP `generate_3d`: Tripo, Hunyuan3D or Rodin; costs a credit per model); (b) built in Blender by Claude from primitives and the concept (walls, arches, domes, towers as a kit) | Blender 5.2 with MCP for Blender | `model.glb` | a Blender `look` from four sides |
| 3 | **Blocks**: voxelise at half-block cells, shapes from the cells, materials from the surface colour matched to the site's palette | `tools/structures/mesh_to_blocks.py` | `<piece>.nbt` (a vanilla structure template) and `<piece>.png` (front, side, top) | the preview, then a Jev or vision pass |
| 4 | **Detail**: doors, windows, stairs inside, floors, lights, furniture, loot; the parts a model never has | the capitals' `BuildingPlanner`/`Furnisher` for rooms, by hand for the rest | the finished template | in game |
| 5 | **Place**: the template laid per chunk at its site, levelled or embedded, rewritten through `StructureRewrites` like every structure | Exile Wilderness (template sites, [#2262](https://github.com/cybersicilian/exilecraft/issues/2262)) | the site in the world | Ian, in game |

Which road for the mesh: organic and rough masses (a sea-stack, a cavern spur, a ruin, a statue) come out well from
image-to-3D, which smooths and blobs; regular architecture (colonnades, domes, buttresses) comes out better built
from a kit in Blender, where every column is straight and the proportions are ours. A site usually mixes both: the
stack from a generated model, the towers on it from the kit.

## The converter

`python3 -I tools/structures/mesh_to_blocks.py model.glb --palette tools/structures/palettes/<site>.json --height 96 --fill shell --carve --out build/x.nbt --preview build/x.png`

- **Input**: OBJ (with its MTL) or GLB, the formats image-to-3D services and Blender export. Textured models are
  coloured from the texture at each point; flat ones from their material colour (`mesh_io.py`).
- **Size**: `--height` in blocks, or `--scale` blocks per mesh unit. Y is up (glTF's frame is the game's: +x east,
  +z south); an OBJ from a Z-up tool takes `--up z`.
- **Shapes** (`voxel.py`): each block is split into 2x2x2 cells. All eight filled is a full block; the bottom or top
  four a slab; four plus two on one side a stair whose high step faces that side; a thin upright run a wall post;
  anything mostly filled a full block. The table is `SHAPES`, and `test_mesh_to_blocks.py` checks it.
- **Inside**: `--fill solid` fills the inside with the palette's `core`; `shell` keeps walls `--shell` blocks thick
  and leaves the inside empty, written as air with `--carve` so placing the template clears land or water there;
  `surface` keeps only what the mesh's skin passes through.
- **Materials**: the surface colour per block, matched in CIELAB to the nearest **family** of the palette, then a
  majority vote over each block's neighbours (`--smooth`) so a noisy texture reads as courses, not confetti. A
  family names its `full` block and, where it has them, `slab`, `stairs` and `wall`.
- **Palettes** (`tools/structures/palettes/`): one per site, five to eight families, vanilla blocks so the
  structure rewrites and the decor motifs see them as they see any template. Colours are each block's average
  texture colour.
- **Out**: a structure template (`nbt_write.py`, DataVersion 3955 for 1.21.1) and a preview sheet. The template
  loads with `/place template` (vanilla) for a look in game.

Tested: `python3 -I tools/structures/test_mesh_to_blocks.py` (the shape table; a tower with a pyramid roof whose four
slopes come out as stairs facing the peak, its walls as full blocks, its inside carved). Not yet run on a generated
model: that is the first job of [#2263](https://github.com/cybersicilian/exilecraft/issues/2263).

## Rules it keeps

- **It has to look good** (`docs/worldgen.md`). The preview is a gate, not a formality: a blobby generated mesh is
  redone or rebuilt from the kit, never shipped because it converted.
- **Block art in the vanilla style, never recolours** (block-art memory): palettes pick existing blocks, and
  detail is added by hand or by the furnisher, not by inventing a block per colour.
- **No mod names to the player; sites from the ledger.** A model-made site is still a site the history makes
  ([lore-generation.md](lore-generation.md)): it stands where its feature is, and its names and book come from the
  site ledger.
- **Memory.** Big templates are placed per chunk, never loaded whole into one piece (the capitals' rule).
