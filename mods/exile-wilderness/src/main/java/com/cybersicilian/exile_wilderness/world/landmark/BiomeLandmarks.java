package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One small, verb-grounded landmark per Exile Wilderness land biome (#3402; docs/biome-audit.md). Every structure
 * follows the pack's wayside styling and uses {@link Placer#loot} so every loot holder becomes a take-only Find
 * (crate, sack, urn, or coffer — never a vanilla storage chest).
 */
final class BiomeLandmarks {
    private BiomeLandmarks() {}

    private static ResourceKey<LootTable> loot(String id) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/biome_" + id));
    }

    private static BlockState barrelUp() {
        return Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
    }

    private static BlockState chestSouth(Placer pl) {
        return Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, pl.turn(Direction.SOUTH));
    }

    private static BlockState logAxis(Placer pl, Block log, Direction local) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(local).getAxis());
    }

    /** 1. Chalk Downs: stepped flint-knapper's pit with exposed flint gravel, knapping stump, chalk cairn, and sack. */
    static void flintKnappersPit(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 4, 4);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int d2 = x * x + z * z;
                if (d2 <= 10) {
                    pl.set(x, -1, z, d2 <= 4 ? Blocks.GRAVEL.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
                    if (d2 <= 4) pl.set(x, -2, z, Blocks.CALCITE.defaultBlockState());
                }
            }
        }
        // Knapping stump, wool pad for hide-sack find, and a standing chalk marker.
        pl.set(0, -1, 0, Blocks.OAK_LOG.defaultBlockState());
        pl.set(1, -1, 0, Blocks.GRAVEL.defaultBlockState());
        pl.set(-2, 0, -2, Blocks.CALCITE.defaultBlockState());
        pl.set(-2, 1, -2, Blocks.CALCITE.defaultBlockState());
        pl.set(-2, 2, -2, Blocks.DIORITE_WALL.defaultBlockState());
        pl.set(2, 0, 1, Blocks.BROWN_WOOL.defaultBlockState());
        pl.loot(2, 0, 2, barrelUp(), loot("flint_knappers_pit"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, -1, -4, 4, 3, 4, 0.03f, 0.02f, (x, z) -> false);
    }

    /** 2. Loess Bluffs: yellow-silt dugout shelter with timber lintel, cold hearth, shelf, and clay urn find. */
    static void loessDugout(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 4, 3);
        BlockState silt = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
        BlockState trim = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        Ruin.floor(pl, -3, -3, 3, 2, -1, Blocks.PACKED_MUD.defaultBlockState(), silt, 4);
        Ruin.fill(pl, -3, 0, -3, 3, 2, -3, silt);
        Ruin.fill(pl, -3, 0, -2, -3, 2, 2, silt);
        Ruin.fill(pl, 3, 0, -2, 3, 2, 2, silt);
        Ruin.fill(pl, -3, 3, -3, 3, 3, 2, trim);
        // Timber lintel over the +z doorway.
        BlockState beam = logAxis(pl, Blocks.OAK_LOG, Direction.EAST);
        Ruin.fill(pl, -2, 2, 2, 2, 2, 2, beam);
        pl.set(-2, 0, 2, Blocks.OAK_LOG.defaultBlockState());
        pl.set(-2, 1, 2, Blocks.OAK_LOG.defaultBlockState());
        pl.set(2, 0, 2, Blocks.OAK_LOG.defaultBlockState());
        pl.set(2, 1, 2, Blocks.OAK_LOG.defaultBlockState());
        pl.set(0, 0, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-2, 0, -2, Blocks.DECORATED_POT.defaultBlockState());
        pl.loot(2, 0, -2, Blocks.DECORATED_POT.defaultBlockState(), loot("loess_dugout"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 3, 3, 0.02f, 0.03f, (x, z) -> Math.abs(x) <= 2 && z <= 1);
    }

    /** 3. Tusk Steppe: curved mammoth-bone rib arch draped in hides over a cold fire and hide sack find. */
    static void mammothShelter(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 5, 4);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 3);
        BlockState boneV = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState boneX = logAxis(pl, Blocks.BONE_BLOCK, Direction.EAST);
        for (int z : new int[] {-2, 0, 2}) {
            pl.set(-3, 0, z, boneV);
            pl.set(-3, 1, z, boneV);
            pl.set(-2, 2, z, boneV);
            pl.set(3, 0, z, boneV);
            pl.set(3, 1, z, boneV);
            pl.set(2, 2, z, boneV);
            Ruin.fill(pl, -1, 3, z, 1, 3, z, boneX);
        }
        // Hide roof draped between ribs.
        for (int z = -2; z <= 2; z++) {
            BlockState hide = (z & 1) == 0 ? Blocks.BROWN_WOOL.defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState();
            pl.set(-2, 1, z, hide);
            pl.set(2, 1, z, hide);
            pl.set(-1, 2, z, hide);
            pl.set(1, 2, z, hide);
        }
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-1, 0, -2, Blocks.BROWN_WOOL.defaultBlockState());
        pl.loot(0, 0, -2, barrelUp(), loot("mammoth_shelter"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 4, 4, 0.02f, 0.04f, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
    }

    /** 4. Saltcrust Flats: stepped brine evaporation pans beside a salt-boiler's shed with cauldrons and crate find. */
    static void saltBoilerShed(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -5, 0, -4, 5, 4, 4);
        // Three shallow evaporation pans on the -x side.
        Ruin.floor(pl, -5, -3, -1, 3, -1, Blocks.CALCITE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 3);
        for (int z : new int[] {-2, 0, 2}) {
            pl.set(-4, 0, z, Blocks.WATER.defaultBlockState());
            pl.set(-3, 0, z, Blocks.WATER.defaultBlockState());
            pl.set(-2, 0, z, Blocks.CALCITE.defaultBlockState());
            pl.set(-5, 0, z, Blocks.CALCITE.defaultBlockState());
        }
        Ruin.fill(pl, -5, 0, -3, -2, 0, -3, Blocks.CALCITE.defaultBlockState());
        Ruin.fill(pl, -5, 0, 3, -2, 0, 3, Blocks.CALCITE.defaultBlockState());
        // Open boiler shed on the +x side.
        shedFrame(pl, 1, 4, -2, 2, Blocks.ACACIA_PLANKS.defaultBlockState(), Blocks.ACACIA_FENCE.defaultBlockState(),
                Blocks.ACACIA_SLAB.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState());
        pl.set(2, 0, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(2, 1, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        pl.set(3, 0, 0, Blocks.CALCITE.defaultBlockState());
        pl.loot(3, 0, 1, barrelUp(), loot("salt_boiler_shed"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -5, 0, -4, 5, 3, 4, 0.01f, 0.01f, (x, z) -> x >= 1 && Math.abs(z) <= 2);
    }

    /** 5. Burnt Wood: domed charcoal clamp, charred log stack, lean-to, and crate find. */
    static void charcoalHearth(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 4, 4);
        Ruin.floor(pl, -4, -4, 4, 4, -1, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 3);
        // Domed charcoal clamp at (-1, 0, -1).
        for (int x = -2; x <= 0; x++) {
            for (int z = -2; z <= 0; z++) {
                pl.set(x, 0, z, (x == -1 && z == -1) ? Blocks.COAL_BLOCK.defaultBlockState() : Blocks.SPRUCE_LOG.defaultBlockState());
                pl.set(x, 1, z, (Math.abs(x + 1) + Math.abs(z + 1) <= 1) ? Blocks.DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
            }
        }
        pl.set(-1, 2, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        // Timber lean-to on +x side.
        shedFrame(pl, 2, 4, -2, 2, Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.SPRUCE_FENCE.defaultBlockState(),
                Blocks.SPRUCE_SLAB.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        pl.loot(3, 0, 0, barrelUp(), loot("charcoal_hearth"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 3, 4, 0.02f, 0.02f, (x, z) -> x >= 2);
    }

    /** 6. Alpine Tundra: low dry-stone mountain bothy with slate roof, cold hearth, and mountain sack find. */
    static void alpineBothy(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 4, 3);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.COBBLESTONE.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 5);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) == 3 || Math.abs(z) == 3) {
                    if (z == 3 && x == 0) continue;
                    pl.set(x, 0, z, Ruin.stoneBrick(rnd));
                    pl.set(x, 1, z, Ruin.stoneBrick(rnd));
                }
            }
        }
        Ruin.fill(pl, -3, 2, -3, 3, 2, 3, Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState());
        pl.set(0, 0, -1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-2, 0, -2, Blocks.GRAY_WOOL.defaultBlockState());
        pl.loot(-1, 0, -2, barrelUp(), loot("alpine_bothy"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 3, 3, 0.04f, 0.08f, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
    }

    /** 7. Bluebell Wood: birch pergola arbour over mossy stone benches, lantern, and herb sack find. */
    static void bluebellArbour(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 4, 3);
        Ruin.floor(pl, -2, -2, 2, 2, -1, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 3);
        BlockState post = Ruin.joined(pl, Blocks.BIRCH_FENCE.defaultBlockState());
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                Ruin.post(pl, x, 0, z, post, 3);
                pl.set(x, 1, z, post);
                pl.set(x, 2, z, post);
            }
        }
        for (int x = -2; x <= 2; x++) {
            pl.set(x, 3, -2, Blocks.BIRCH_SLAB.defaultBlockState());
            pl.set(x, 3, 0, Blocks.BIRCH_SLAB.defaultBlockState());
            pl.set(x, 3, 2, Blocks.BIRCH_SLAB.defaultBlockState());
        }
        pl.set(0, 2, 0, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        pl.set(-1, 0, -1, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        pl.set(1, 0, -1, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        pl.set(1, 0, 1, Blocks.LIGHT_BLUE_WOOL.defaultBlockState());
        pl.loot(0, 0, 1, barrelUp(), loot("bluebell_arbour"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 4, 3, 0.05f, 0.04f, (x, z) -> false);
    }

    /** 8. Gall Oak Pasture: oak inkmaker's bench beside an oak stump, ink cauldron, and the inkmaker's things left on the bench. */
    static void inkmakersBench(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        shedFrame(pl, -3, 1, -2, 2, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(),
                Blocks.OAK_SLAB.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        pl.set(-2, 0, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        pl.set(0, 0, -1, Blocks.CRAFTING_TABLE.defaultBlockState());
        pl.spread(0, 1, -1, loot("inkmakers_bench"), RandomSource.create(piece.seed));   // laid out on the bench (#3324)
        // Wide oak stump outside the bench.
        for (int x = 2; x <= 3; x++) for (int z = -1; z <= 0; z++) pl.set(x, 0, z, Blocks.OAK_LOG.defaultBlockState());
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.03f, 0.02f, (x, z) -> x <= 1 && Math.abs(z) <= 2);
    }

    /** 9. Hedgerow Country: dry-stone gateway through a clipped leaf hedge with wooden stile and crate find. */
    static void hedgersStile(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -2, 4, 4, 2);
        BlockState hedge = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int x = -4; x <= 4; x++) {
            if (Math.abs(x) <= 1) continue;
            pl.set(x, 0, 0, Blocks.COBBLESTONE_WALL.defaultBlockState());
            pl.set(x, 1, 0, hedge);
            pl.set(x, 2, 0, hedge);
        }
        // Stone gate piers and stepped wooden stile across the opening.
        for (int x : new int[] {-1, 1}) {
            Ruin.post(pl, x, 0, 0, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
            pl.set(x, 1, 0, Blocks.COBBLESTONE.defaultBlockState());
            pl.set(x, 2, 0, Blocks.COBBLESTONE_SLAB.defaultBlockState());
        }
        pl.set(0, 0, -1, Blocks.OAK_SLAB.defaultBlockState());
        pl.set(0, 0, 0, Blocks.OAK_PLANKS.defaultBlockState());
        pl.set(0, 0, 1, Blocks.OAK_SLAB.defaultBlockState());
        pl.loot(2, 0, 1, barrelUp(), loot("hedgers_stile"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -2, 4, 3, 2, 0.04f, 0.02f, (x, z) -> false);
    }

    /** 10. Pinewood Barrens: tapped pine trunks with drip cauldrons, pitch fire, and resin crate find. */
    static void resinTappersCamp(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 5, 4);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.PODZOL.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 3);
        for (int[] p : new int[][] {{-2, -2}, {2, -2}}) {
            for (int y = 0; y <= 3; y++) {
                pl.set(p[0], y, p[1], y == 1 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState() : Blocks.SPRUCE_LOG.defaultBlockState());
            }
            pl.set(p[0], 0, p[1] + 1, Blocks.CAULDRON.defaultBlockState());
        }
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(0, 0, 2, logAxis(pl, Blocks.STRIPPED_SPRUCE_LOG, Direction.EAST));
        pl.loot(2, 0, 2, barrelUp(), loot("resin_tappers_camp"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 4, 4, 0.03f, 0.02f, (x, z) -> false);
    }

    /** 11. Sphagnum Hollow: bog boardwalk to a roofed drying stack of peat blocks and crate find. */
    static void peatStack(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 4, 4);
        // Slatted boardwalk approaching from +z.
        for (int z = 1; z <= 4; z++) {
            pl.set(0, 0, z, Blocks.SPRUCE_SLAB.defaultBlockState());
            pl.footing(0, 0, z, Blocks.SPRUCE_FENCE.defaultBlockState(), 4);
        }
        shedFrame(pl, -3, 2, -3, 0, Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.SPRUCE_FENCE.defaultBlockState(),
                Blocks.SPRUCE_SLAB.defaultBlockState(), Blocks.MUD.defaultBlockState());
        // Stacked drying peat (mud & packed mud).
        for (int x = -2; x <= 0; x++) {
            pl.set(x, 0, -2, Blocks.MUD.defaultBlockState());
            pl.set(x, 1, -2, Blocks.PACKED_MUD.defaultBlockState());
        }
        pl.loot(1, 0, -1, barrelUp(), loot("peat_stack"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 3, 4, 0.05f, 0.03f, (x, z) -> x >= -3 && x <= 2 && z <= 0);
    }

    /** 12. Summit Scree: frost-split dry-stone windbreak ring with signal brazier and climber's sack find. */
    static void screeCairnShelter(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 4, 3);
        Ruin.floor(pl, -2, -2, 2, 2, -1, Blocks.TUFF.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 5);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                    if (z == 2 && x == 0) continue;
                    pl.set(x, 0, z, Blocks.TUFF.defaultBlockState());
                    pl.set(x, 1, z, (x + z) % 2 == 0 ? Blocks.COBBLESTONE_WALL.defaultBlockState() : Blocks.TUFF.defaultBlockState());
                }
            }
        }
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-1, 0, -1, Blocks.WHITE_WOOL.defaultBlockState());
        pl.loot(1, 0, -1, barrelUp(), loot("scree_cairn_shelter"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 3, 3, 0.02f, 0.12f, (x, z) -> false);
    }

    /** 13. Wildflower Sward: timber A-frame drying racks with hanging lanterns and herbalist's sack find. */
    static void herbalistsDryingFrame(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        BlockState post = Ruin.joined(pl, Blocks.OAK_FENCE.defaultBlockState());
        for (int z : new int[] {-2, 2}) {
            for (int x : new int[] {-3, 3}) {
                Ruin.post(pl, x, 0, z, post, 3);
                pl.set(x, 1, z, post);
            }
            for (int x = -3; x <= 3; x++) pl.set(x, 2, z, Blocks.OAK_SLAB.defaultBlockState());
            pl.set(0, 1, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        }
        pl.set(-2, 0, 0, Blocks.COMPOSTER.defaultBlockState());
        pl.set(1, 0, 0, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(2, 0, 0, barrelUp(), loot("herbalists_drying_frame"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.03f, 0.02f, (x, z) -> false);
    }

    /** 14. Windthrow: sunken timber sawpit bridged by a felled trunk on sawhorses and logger's crate find. */
    static void loggersSawpit(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        // Sunken pit (-2..2, -1..1).
        for (int x = -2; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                pl.set(x, -1, z, Placer.air());
                pl.set(x, -2, z, Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        // Felled oak trunk spanning the pit along x.
        BlockState trunk = logAxis(pl, Blocks.STRIPPED_OAK_LOG, Direction.EAST);
        for (int x = -3; x <= 3; x++) pl.set(x, 0, 0, trunk);
        pl.set(-3, 0, -1, Blocks.OAK_FENCE.defaultBlockState());
        pl.set(-3, 0, 1, Blocks.OAK_FENCE.defaultBlockState());
        pl.set(3, 0, -1, Blocks.OAK_FENCE.defaultBlockState());
        pl.set(3, 0, 1, Blocks.OAK_FENCE.defaultBlockState());
        pl.loot(2, 0, 2, barrelUp(), loot("loggers_sawpit"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, -1, -3, 4, 3, 3, 0.04f, 0.02f, (x, z) -> false);
    }

    /** 15. Berry Heath: thatched open berry-presser's shed with vat, bushes, and crate find. */
    static void berryPressShed(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        shedFrame(pl, -2, 2, -2, 2, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(),
                Blocks.HAY_BLOCK.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        pl.set(-1, 0, 0, Blocks.COMPOSTER.defaultBlockState());
        pl.set(0, 0, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        pl.loot(1, 0, 0, barrelUp(), loot("berry_press_shed"), RandomSource.create(piece.seed));
        for (int x : new int[] {-3, 3}) {
            pl.set(x, -1, 1, Blocks.GRASS_BLOCK.defaultBlockState());
            pl.set(x, 0, 1, Blocks.SWEET_BERRY_BUSH.defaultBlockState());
        }
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.03f, 0.02f, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
    }

    /** 16. Grove of Einhar: mossy standing moot stone ringed by oak benches, cold fire pit, and starter sack find. */
    static void einharsMootStone(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 5, 4);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 3);
        // Standing moot stone at (0, 0..3, -2).
        Ruin.post(pl, 0, 0, -2, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        pl.set(0, 1, -2, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        pl.set(0, 2, -2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        pl.set(0, 3, -2, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        BlockState bench = logAxis(pl, Blocks.STRIPPED_OAK_LOG, Direction.EAST);
        pl.set(-1, 0, 2, bench);
        pl.set(0, 0, 2, bench);
        pl.set(1, 0, 2, bench);
        pl.set(-2, 0, -1, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(-2, 0, 0, barrelUp(), loot("einhars_moot_stone"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 4, 4, 0.05f, 0.02f, (x, z) -> false);
    }

    /** 17. Hay Meads: four-post pitched hay-rick packed with hay bales and meadow sack find. */
    static void hayRick(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 5, 4);
        BlockState post = Blocks.OAK_LOG.defaultBlockState();
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                Ruin.post(pl, x, 0, z, post, 3);
                pl.set(x, 1, z, post);
                pl.set(x, 2, z, post);
            }
        }
        Ruin.fill(pl, -1, 0, -1, 1, 1, 1, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(0, 2, 0, Blocks.HAY_BLOCK.defaultBlockState());
        Ruin.fill(pl, -2, 3, -2, 2, 3, 2, Blocks.OAK_SLAB.defaultBlockState());
        pl.loot(2, 0, 0, barrelUp(), loot("hay_rick"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 4, 4, 0.02f, 0.02f, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
    }

    /** 18. Krummholz: bent-spruce windbreak wedged against cobble boulders with snow bedroll and sack find. */
    static void windbreakBivouac(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 4, 3);
        Ruin.floor(pl, -3, -3, 3, 2, -1, Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 4);
        // Windward boulder & log wall on -z and -x.
        Ruin.fill(pl, -3, 0, -3, 2, 1, -3, Ruin::stoneBrick, rnd);
        Ruin.fill(pl, -3, 0, -2, -3, 1, 1, Blocks.SPRUCE_LOG.defaultBlockState());
        Ruin.fill(pl, -3, 2, -3, 1, 2, -1, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-2, 0, -2, Blocks.BROWN_WOOL.defaultBlockState());
        pl.loot(-1, 0, -2, barrelUp(), loot("windbreak_bivouac"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 3, 3, 0.02f, 0.14f, (x, z) -> x <= 1 && z <= -1);
    }

    /** 19. Lichen Woodland: spruce-rail reindeer corral with feed trough, snow lean-to, and herder's sack find. */
    static void herdersCorral(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -5, 0, -4, 5, 4, 4);
        BlockState rail = Blocks.SPRUCE_FENCE.defaultBlockState();
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(x) != 4 && Math.abs(z) != 3) continue;
                if (z == 3 && x == 0) {
                    pl.set(x, 0, z, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, pl.turn(Direction.SOUTH)));
                } else {
                    Ruin.post(pl, x, 0, z, rail, 3);
                }
            }
        }
        pl.set(-2, 0, -1, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(-1, 0, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        pl.set(2, 0, -2, Blocks.WHITE_WOOL.defaultBlockState());
        pl.loot(3, 0, -2, barrelUp(), loot("herders_corral"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -5, 0, -4, 5, 3, 4, 0.02f, 0.10f, (x, z) -> false);
    }

    /** 20. Outwash Plain: stepped wooden riffle sluice over a gravel bar with settling basin and crate find. */
    static void sluiceRocker(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        Ruin.floor(pl, -4, -2, 4, 2, -1, Blocks.GRAVEL.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 3);
        // Stepped sluice box running -x to +x.
        for (int x = -3; x <= 2; x++) {
            int y = x < -1 ? 1 : 0;
            pl.set(x, y, -1, Blocks.SPRUCE_PLANKS.defaultBlockState());
            pl.set(x, y, 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
            pl.set(x, y, 0, x == -3 ? Blocks.WATER.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        pl.set(3, 0, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        pl.loot(2, 0, 2, barrelUp(), loot("sluice_rocker"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.02f, 0.05f, (x, z) -> false);
    }

    /** 21. Polygon Tundra: elevated four-post timber meat cache above a cairn with ladder and cold-store sack find. */
    static void permafrostCache(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 6, 3);
        BlockState post = Blocks.SPRUCE_LOG.defaultBlockState();
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                Ruin.post(pl, x, 0, z, post, 3);
                pl.set(x, 1, z, post);
                pl.set(x, 2, z, post);
            }
        }
        Ruin.fill(pl, -2, 3, -2, 2, 3, 2, Blocks.SPRUCE_PLANKS.defaultBlockState());
        Ruin.fill(pl, -1, 4, -1, 1, 4, 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        pl.set(0, 4, 0, Placer.air());
        pl.set(0, 4, 1, Placer.air());
        Ruin.fill(pl, -2, 5, -2, 2, 5, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
        for (int y = 0; y <= 3; y++) {
            pl.set(0, y, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH)));
        }
        pl.set(-1, 4, 0, Blocks.WHITE_WOOL.defaultBlockState());
        pl.loot(0, 4, 0, barrelUp(), loot("permafrost_cache"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 5, 3, 0.01f, 0.14f, (x, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
    }

    /** 22. Redwood Grove: broad carved hollow-stump shelter with mossy floor, lantern beam, and crate find. */
    static void stumpHall(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 5, 4);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.PODZOL.defaultBlockState(), 3);
        BlockState bark = Blocks.SPRUCE_WOOD.defaultBlockState();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int d2 = x * x + z * z;
                if (d2 >= 7 && d2 <= 13) {
                    if (z >= 2 && Math.abs(x) <= 1) continue;
                    Ruin.post(pl, x, 0, z, bark, 3);
                    pl.set(x, 1, z, bark);
                    pl.set(x, 2, z, bark);
                    if ((x + z) % 2 == 0) pl.set(x, 3, z, bark);
                }
            }
        }
        Ruin.fill(pl, -2, 3, 0, 2, 3, 0, logAxis(pl, Blocks.STRIPPED_SPRUCE_LOG, Direction.EAST));
        pl.set(0, 2, 0, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        pl.loot(-1, 0, -2, barrelUp(), loot("stump_hall"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 4, 4, 0.06f, 0.02f, (x, z) -> false);
    }

    /** 23. Smokewater Hollows: sunken stone thermal pool steaming over magma with spruce decking and crate find. */
    static void hotSpringBathhouse(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 4, 4);
        Ruin.floor(pl, -3, -3, 3, 3, -1, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 4);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pl.set(x, -2, z, (x == 0 && z == 0) ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                pl.set(x, -1, z, Blocks.WATER.defaultBlockState());
            }
        }
        Ruin.fill(pl, -3, 0, -3, 3, 0, -3, Blocks.SPRUCE_PLANKS.defaultBlockState());
        pl.set(-3, 1, -3, Blocks.LANTERN.defaultBlockState());
        pl.set(3, 1, -3, Blocks.LANTERN.defaultBlockState());
        pl.loot(2, 0, -2, barrelUp(), loot("hot_spring_bathhouse"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 3, 4, 0.04f, 0.06f, (x, z) -> false);
    }

    /** 24. Stormglass Erg: copper lightning rod anchored in a sandstone cairn over vitrified glass sand and coffer find. */
    static void fulguriteRod(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 7, 3);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (x * x + z * z <= 5) {
                    pl.set(x, -1, z, (x + z) % 2 == 0 ? Blocks.TINTED_GLASS.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                }
            }
        }
        Ruin.fill(pl, -1, 0, -1, 1, 0, 1, Blocks.CUT_SANDSTONE.defaultBlockState());
        pl.set(0, 1, 0, Blocks.WAXED_COPPER_BLOCK.defaultBlockState());
        pl.set(0, 2, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        pl.set(0, 3, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        pl.set(1, 0, 1, Blocks.STONE_BRICKS.defaultBlockState());
        pl.loot(1, 1, 1, chestSouth(pl), loot("fulgurite_rod"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 5, 3, 0.01f, 0.0f, (x, z) -> false);
    }

    /** 25. Titans' Rest: bone-scavenger's lookout blind lashed between two rib arches with relic coffer find. */
    static void boneScavengersBlind(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -4, 4, 6, 4);
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        for (int x : new int[] {-3, 3}) {
            for (int y = 0; y <= 4; y++) pl.set(x, y, -1, bone);
        }
        Ruin.fill(pl, -2, 3, -2, 2, 3, 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x = -2; x <= 2; x++) pl.set(x, 4, -2, Blocks.SPRUCE_FENCE.defaultBlockState());
        for (int y = 0; y <= 3; y++) {
            pl.set(0, y, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH)));
        }
        pl.set(1, 3, 0, Blocks.STONE_BRICKS.defaultBlockState());
        pl.loot(1, 4, 0, chestSouth(pl), loot("bone_scavengers_blind"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -4, 4, 5, 4, 0.02f, 0.02f, (x, z) -> false);
    }

    /** 26. Cactus Forest: acacia shade trellis over dye vats, drying racks, and terracotta urn find. */
    static void cochinealArbour(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        shedFrame(pl, -3, 3, -2, 2, Blocks.ACACIA_PLANKS.defaultBlockState(), Blocks.ACACIA_FENCE.defaultBlockState(),
                Blocks.ACACIA_SLAB.defaultBlockState(), Blocks.TERRACOTTA.defaultBlockState());
        pl.set(-2, 0, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        pl.set(0, 0, -1, Blocks.RED_TERRACOTTA.defaultBlockState());
        pl.set(1, 0, -1, Blocks.PINK_TERRACOTTA.defaultBlockState());
        pl.loot(2, 0, 1, Blocks.DECORATED_POT.defaultBlockState(), loot("cochineal_arbour"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.01f, 0.0f, (x, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 2);
    }

    /** 27. Fogwood: tall dark-oak lantern waypost over a mossy stone bench and mushroom-picker's sack find. */
    static void fogLanternPost(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -3, 3, 6, 3);
        Ruin.floor(pl, -2, -2, 2, 2, -1, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 3);
        Ruin.post(pl, 0, 0, -1, Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
        for (int y = 1; y <= 4; y++) pl.set(0, y, -1, Blocks.DARK_OAK_FENCE.defaultBlockState());
        pl.set(0, 5, -1, Blocks.DARK_OAK_SLAB.defaultBlockState());
        pl.set(1, 4, -1, Blocks.DARK_OAK_FENCE.defaultBlockState());
        pl.set(1, 3, -1, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        pl.set(-1, 0, 1, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        pl.set(0, 0, 1, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        pl.set(1, 0, 1, Blocks.BROWN_WOOL.defaultBlockState());
        pl.loot(2, 0, 1, barrelUp(), loot("fog_lantern_post"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 5, 3, 0.06f, 0.02f, (x, z) -> false);
    }

    /** 28. Gorse Common: low domed brick field kiln with brushwood stack, ash bed, and ceramic urn find. */
    static void gorseKiln(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        Ruin.floor(pl, -3, -2, 3, 2, -1, Blocks.COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), 3);
        // Brick dome kiln at (-1, 0..2, 0).
        Ruin.fill(pl, -2, 0, -1, 0, 1, 1, Blocks.BRICKS.defaultBlockState());
        pl.set(-1, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        pl.set(-1, 0, 1, Placer.air());
        pl.set(-1, 2, 0, Blocks.BRICK_SLAB.defaultBlockState());
        // Stacked brushwood & ceramic urn find.
        pl.set(2, 0, -1, Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
        pl.set(2, 0, 0, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(2, 0, 1, Blocks.DECORATED_POT.defaultBlockState(), loot("gorse_kiln"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.03f, 0.02f, (x, z) -> false);
    }

    /** 29. Hazel Coppice: hurdle-maker's yard with pole racks, woven oak hurdles, chopping block, and crate find. */
    static void hurdleMakersYard(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        Ruin.floor(pl, -3, -2, 3, 2, -1, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 3);
        // Hurdle rack along -z.
        BlockState fence = Ruin.joined(pl, Blocks.OAK_FENCE.defaultBlockState(), Direction.EAST, Direction.WEST);
        for (int x = -2; x <= 2; x++) {
            pl.set(x, 0, -2, fence);
            pl.set(x, 1, -2, fence);
        }
        // Stacked coppice poles and chopping block.
        BlockState pole = logAxis(pl, Blocks.OAK_LOG, Direction.EAST);
        pl.set(-2, 0, 1, pole);
        pl.set(-1, 0, 1, pole);
        pl.set(0, 0, 0, Blocks.STRIPPED_OAK_LOG.defaultBlockState());
        pl.loot(2, 0, 1, barrelUp(), loot("hurdle_makers_yard"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.04f, 0.02f, (x, z) -> false);
    }

    /** 30. Obsidian Flows: blackstone assay shelter beside a cooled obsidian vent with crucible stand and coffer find. */
    static void basaltAssayCamp(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        Ruin.floor(pl, -3, -2, 3, 2, -1, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.BASALT.defaultBlockState(), 4);
        Ruin.fill(pl, -3, 0, -2, -3, 2, 2, Blocks.BLACKSTONE.defaultBlockState());
        Ruin.fill(pl, -2, 0, -2, 2, 2, -2, Blocks.BLACKSTONE.defaultBlockState());
        Ruin.fill(pl, -3, 3, -2, 2, 3, 1, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        pl.set(0, 0, 0, Blocks.CAULDRON.defaultBlockState());
        pl.set(2, 0, 1, Blocks.OBSIDIAN.defaultBlockState());
        pl.set(2, 1, 1, Blocks.LANTERN.defaultBlockState());
        pl.loot(-2, 0, -1, chestSouth(pl), loot("basalt_assay_camp"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.01f, 0.0f, (x, z) -> x <= 2 && z <= 1);
    }

    /** 31. Orchard Vale: timber cider beam-press over an oak vat, bench, and crate find. */
    static void ciderPress(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -4, 0, -3, 4, 4, 3);
        shedFrame(pl, -3, 2, -2, 2, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(),
                Blocks.OAK_SLAB.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        // Timber press beam over composter vat.
        pl.set(-1, 0, 0, Blocks.COMPOSTER.defaultBlockState());
        pl.set(-1, 1, 0, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        BlockState beam = logAxis(pl, Blocks.STRIPPED_OAK_LOG, Direction.EAST);
        Ruin.fill(pl, -2, 2, 0, 1, 2, 0, beam);
        pl.loot(1, 0, 1, barrelUp(), loot("cider_press"), RandomSource.create(piece.seed));
        pl.decor(DecorStyles.RUSTIC, "lamp_table", 1, 1, -1, null, rnd, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, false));
        Ruin.weather(pl, rnd, -4, 0, -3, 4, 3, 3, 0.03f, 0.02f, (x, z) -> x >= -3 && x <= 2 && Math.abs(z) <= 2);
    }

    /** 32. Sedgemere: low plank reed-cutter's jetty jutting into sedge shallows with stacked thatch and crate find. */
    static void reedCuttersJetty(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -3, 0, -4, 3, 4, 4);
        BlockState post = Blocks.OAK_FENCE.defaultBlockState();
        for (int z = -3; z <= 3; z++) {
            for (int x = -1; x <= 1; x++) {
                pl.set(x, 0, z, Blocks.OAK_PLANKS.defaultBlockState());
                if (Math.abs(x) == 1 && (z == -3 || z == 0 || z == 3)) {
                    pl.footing(x, 0, z, post, 5);
                }
            }
        }
        pl.set(-1, 1, 3, post);
        pl.set(1, 1, 3, post);
        pl.set(1, 2, 3, Blocks.LANTERN.defaultBlockState());
        pl.set(-1, 1, -2, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(1, 1, -2, barrelUp(), loot("reed_cutters_jetty"), RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -4, 3, 3, 4, 0.04f, 0.02f, (x, z) -> false);
    }

    /** 33. Sargasso: sunken drift hull pinned into reef ballast with prismarine encrustation and diver barrel find. */
    static void sargassoDriftWreck(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState hull = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState keel = logAxis(pl, Blocks.DARK_OAK_LOG, Direction.SOUTH);
        BlockState ballast = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        Ruin.floor(pl, -2, -3, 2, 3, -1, Blocks.PRISMARINE.defaultBlockState(), ballast, 4);
        Ruin.fill(pl, -2, 0, -3, 2, 0, 3, hull);
        Ruin.fill(pl, 0, 0, -3, 0, 0, 3, keel);
        for (int z : new int[] {-2, 0, 2}) {
            pl.set(-2, 1, z, hull);
            pl.set(2, 1, z, hull);
        }
        pl.set(0, 1, -2, Blocks.PRISMARINE_BRICKS.defaultBlockState());
        pl.set(-1, 1, 2, Blocks.COPPER_BLOCK.defaultBlockState());
        pl.set(1, 1, 0, Blocks.SEA_LANTERN.defaultBlockState());
        pl.loot(0, 1, 1, barrelUp(), loot("sargasso_drift_wreck"), RandomSource.create(piece.seed));
        // The salvors' marker: a chain from the keel up to a float in the weed (docs/oceans.md).
        SeaLandmarks.markerFloat(pl, 0, 1, 0);
    }

    /** 34. Trench: deep-water whale-fall bone arches over basalt/deepslate seep with gilded blackstone and cache barrel. */
    static void trenchWhaleCache(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState floor = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        Ruin.floor(pl, -3, -3, 3, 3, -1, floor, Blocks.BASALT.defaultBlockState(), 5);
        for (int z : new int[] {-2, 0, 2}) {
            for (int y = 0; y <= 2; y++) {
                pl.set(-3, y, z, bone);
                pl.set(3, y, z, bone);
            }
            pl.set(-2, 3, z, bone);
            pl.set(2, 3, z, bone);
            Ruin.fill(pl, -1, 4, z, 1, 4, z, bone);
        }
        pl.set(-1, 0, -1, Blocks.MAGMA_BLOCK.defaultBlockState());
        pl.set(1, 0, 1, Blocks.GILDED_BLACKSTONE.defaultBlockState());
        pl.set(0, 1, -2, Blocks.SEA_LANTERN.defaultBlockState());
        pl.loot(0, 0, 0, barrelUp(), loot("trench_whale_cache"), RandomSource.create(piece.seed));
    }

    /** Shared open-sided wayside shed: four posts, plank floor with stone footing, slab roof. */
    private static void shedFrame(Placer pl, int x0, int x1, int z0, int z1, BlockState floor, BlockState post,
                                  BlockState roof, BlockState footing) {
        Ruin.floor(pl, x0, z0, x1, z1, -1, floor, footing, 4);
        for (int x : new int[] {x0, x1}) {
            for (int z : new int[] {z0, z1}) {
                Ruin.post(pl, x, 0, z, post, 3);
                pl.set(x, 1, z, post);
            }
        }
        Ruin.fill(pl, x0, 2, z0, x1, 2, z1, roof);
    }
}
