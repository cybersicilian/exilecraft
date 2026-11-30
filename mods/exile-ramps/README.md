# Exile Ramps

Eco-style ramps for the Friendsgiving 2027 pack (NeoForge 21.1, Minecraft 1.21.1): four-block slopes that mounts,
carts and walkers ride up without jumping. Stands alone; needs no other Exile mod.

- **Any stairs makes a ramp.** One block and item, `exile_ramps:ramp`, whose material is the stairs it was made from
  (data component `exile_ramps:material`, kept in the block entity). Two matching stairs from `#minecraft:stairs`
  craft one (`RampRecipe`), so every stairs, vanilla or modded, has a ramp and nothing else does. A ramp sounds,
  breaks, resists blasts and burns like its stairs' base block (`RampMaterial`); the client re-skins the meshes with
  that block's textures (`client/RampModels`). The creative "Ramps" tab lists one per stairs.
- **One placement lays a unit** (`RampUnit`): a straight ramp (the clicked spot is the top, against the step; three
  more run back toward you), or a 4x4 corner where the new ramp meets the side of a crossing one: its top against
  it lays an outer corner (a hip), its foot against it an inner corner (a valley). Breaking any cell removes the unit
  and drops one ramp.
- **Smooth.** Each cell is an OBJ mesh over a collision staircase of 1/16-block risers (`RampShapes`), so anything
  with a step height of at least 1/16 rides up.

`python3 tools/gen_ramps.py [--check]` writes the meshes, models, blockstate, loot table, recipe and names.
`../../gradlew runGameTestServer` runs `RampGameTest` and `RampCornerGameTest`; `../../gradlew build` copies the jar to
`dist/exile_ramps.jar`. `../../gradlew runClient -PlensTour=ramps` (after `jar` in `mods/exile-lens`) builds the
showcase in `tours/ramps.json` and screenshots it into `run/screenshots/`.

Open: riding a horse and a cart up it by hand (#375); EMI and the Recipe Rack can't see the custom recipe (#398).
