# Moondrill Cannon & Battery (S1b)

Reference spec read from `terramity-0.9.8-forge-1.20.1.jar` (`MoondrillCannonBlock`, `MoondrillCannonRedstoneOnProcedure`,
`MoondrillCannonUpdateTickProcedure`, `MoonExplosionProcedure`, `BatteryBlock`, and the Patchouli entry
`entries/misc/moondrill_cannon.json`).

## 1. Name clash: Battery

Upstream has **one** `terramity:battery` block (`BatteryBlock`). S5 already ported it in `block/SpireBlocks.java`
(`SpireBlocks.BATTERY`, strength 1.5/6.0, metal sound, emits full redstone signal 15 on every side and charges
`terramity:spikes` placed above it). The Moondrill Cannon consumes that same `terramity:battery` block directly
underneath it — no second battery block is registered.

## 2. Block properties & states (`terramity:moondrill_cannon`)

- Strength `15.0F`, blast resistance `50.0F`, `SoundType.METAL`, `NoteBlockInstrument.BASEDRUM`,
  `requiresCorrectToolForDrops()`, `minecraft:mineable/pickaxe`.
- Property `blockstate` (`IntegerProperty`, `0..2`):
  - `0` — Uncharged (`lightLevel = 0`, `moondrill_cannon_side_off`).
  - `1` — Charged (`lightLevel = 10`, `moondrill_cannon_side`, glowing yellow).
  - `2` — Cooling down (`lightLevel = 5`, `moondrill_cannon_side_cool`).
- Bottom and particle texture: `terramity:block/conductite_block` (copied automatically through `port_assets.py`
  model traversal).

## 3. Charging & firing

On placement or a redstone rising edge (tracked by the `powered` block state):

1. **Charge (`blockstate == 0`):** If `pos.below()` is `terramity:battery`, set `blockstate = 1` before removing the battery block (playing block
   break particles `LevelEvent.PARTICLES_DESTROY_BLOCK`). The battery itself supplies power; its removal resets the
   powered state unless another source remains on, so firing requires a subsequent rising edge.
2. **Fire (`blockstate == 1`):**
   - Set `blockstate = 2` and schedule cooldown (`1200` ticks = 60 seconds, matching upstream's 60 × 20-tick counter).
     When the scheduled tick fires, return to `blockstate = 0` and play `SoundEvents.NOTE_BLOCK_GUITAR` (vol 2, pitch 1).
   - Play `terramity:moondrill_cannon` (vol 12, pitch 1).
   - Spawn muzzle smoke and 35 `terramity:electric_shock_particle` (speed 0.225) at `pos.above()`.
   - Fire a vertical beam upward (`dy = 1..250`, capped at `level.getMaxBuildHeight()`):
     - Spawn `ParticleTypes.FIREWORK` and `terramity:electric_shock_particle` along the column.
     - Damage entities in the beam (`50.0F`, `terramity:electric_shock`) and apply `terramity:electric_shock_effect`
       for 60 ticks.
     - Clear a radius-2 cylinder (`dx*dx + dz*dz <= 4`) above the muzzle.
   - Queue moonfall `70` ticks later (`util/Delayed.after`):
     - Fires only in `Level.OVERWORLD` during midnight (`17500 < dayTime % 24000 < 18500`).
     - Play `terramity:moon_exploding` (vol 12, pitch 1) and apply `terramity:trembling` (60 ticks) to living entities
       within 40 blocks.
     - Rain `30..40` falling `terramity:moonstone` blocks and `60..90` `terramity:moonstone_rock` items from sky height
       scattered within `±55` blocks horizontally.

## 4. Fixes & pack changes from upstream

- **No MCreator `/summon` commands:** Spawns `FallingBlockEntity` and `ItemEntity` directly on `ServerLevel`.
- **Safe beam clearing:** Respects `GameRules.RULE_MOBGRIEFING` and skips unbreakable blocks (`destroySpeed < 0`) and
  block entities (same policy as S4 Gob and S5 Trial Spire).
- **Safe falling-block spawn:** Skip occupied or unloaded sky positions so moonfall does not erase existing blocks.
- **No BlockEntity overhead:** Uses Minecraft's persistent `scheduleTick(pos, this, 1200)` for the 60-second cooldown
  instead of a ticking BlockEntity storing `double timer`.
- **Cut gem omitted:** `terramity:opaline_moonstone` is cut with Terramity's gems (`FORK.md` § What is cut).
  `terramity:moonstone_rock` is kept as the cannon's shard drop and crafts 4 → 4 `terramity:moonstone` (upstream's
  `moonstone_recipe.json`), which feeds the masonry table for the Moonstone family (Act 3, `construction` level 15).
- **Pack recipes:** Upstream `battery_recipe` and `moondrill_cannon_recipe` referenced cut items (`electronic_scrap`,
  `circuit_board`, `conductite`, `profanum`). Replaced in `datapacks/exile-progression` with Act 3 `#c:` tag recipes
  (`#c:ingots/copper`, `#c:ingots/iron`, `#c:dusts/redstone`, `#c:storage_blocks/redstone` for Battery;
  `#c:ingots/bronze`, `#c:ingots/brass`, `#c:gems/amethyst`, `#c:storage_blocks/copper` for Moondrill Cannon).
