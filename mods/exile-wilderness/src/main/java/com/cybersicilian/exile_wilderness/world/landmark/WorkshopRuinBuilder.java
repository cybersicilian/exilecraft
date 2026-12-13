package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_core.world.decor.DecorPalettes;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * An Artificer workshop gone to ruin (docs/worldgen.md, "Artificer ruins"; Acts 2 to 3): a roofless stone room, its
 * walls broken to stumps, with the work still in it. A brick kiln in the back corner, cracked and cold. A bench of
 * andesite casing with a cog and its shaft laid on it mid-fit, and a great cogwheel seized on its axle in the back
 * wall. The workshop log lies open on a lectern and stops mid-sentence; the barrel holds the parts the order left.
 * Create's blocks are placed by id with plain stand-ins, so it reads without Create too.
 *
 * <p>Local frame: origin on the ground at the room's centre; the wide door faces +z.
 */
final class WorkshopRuinBuilder {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/workshop_ruin"));
    static final int RX = 4;
    static final int RZ = 3;

    private WorkshopRuinBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -RX - 1, 0, -RZ - 1, RX + 1, 6, RZ + 1);
        // The floor: flags and cobble, earth come through where it broke up.
        for (int x = -RX; x <= RX; x++) {
            for (int z = -RZ; z <= RZ; z++) {
                float f = rnd.nextFloat();
                BlockState s = f < 0.5f ? Blocks.STONE_BRICKS.defaultBlockState() : f < 0.8f ? Blocks.COBBLESTONE.defaultBlockState()
                        : Blocks.COARSE_DIRT.defaultBlockState();
                pl.set(x, -1, z, s);
                pl.footing(x, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 5);
            }
        }
        walls(pl, rnd);
        kiln(pl, rnd);
        gearwork(pl);
        // The log, the barrel, a chair pushed back from the bench, a pot by the door.
        Ruin.lectern(pl, 0, 0, -RZ + 1, Direction.SOUTH, WaysideLore.workshopLog(piece, RandomSource.create(piece.seed)));
        pl.loot(RX - 1, 0, RZ - 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), LOOT,
                RandomSource.create(piece.seed ^ 0x3047L));
        // Furnishing draws only in the chunk that holds it, so it has its own random source.
        pl.furnish(DecorStyles.RUSTIC, "chair", 2, 0, -RZ + 2, Direction.NORTH, RandomSource.create(piece.seed ^ 0xC4A1L));
        pl.furnish(DecorStyles.RUIN, "pot", -RX + 1, 0, RZ - 1, Direction.SOUTH, RandomSource.create(piece.seed ^ 0x9071L));
        // What came down of the roof: a few slabs and stones on the open floor (every draw made before any skip).
        for (int i = 0; i < 4; i++) {
            int x = rnd.nextInt(2 * RX - 1) - RX + 1;
            int z = rnd.nextInt(2 * RZ - 1) - RZ + 1;
            BlockState fall = rnd.nextBoolean() ? Blocks.SPRUCE_SLAB.defaultBlockState() : Ruin.stoneBrick(rnd);
            if (z >= 1 && pl.inside(pl.world(x, 0, z)) && pl.get(x, 0, z).isAir()) {
                pl.set(x, 0, z, fall);
            }
        }
        Ruin.weather(pl, rnd, -RX - 1, -1, -RZ - 1, RX + 1, 6, RZ + 1, 0.12f, 0.10f, (x, z) -> false);
        // Two spots of the broken floor, silted over things worth brushing: the region's finds (#1478). Workshop
        // ruins stand in every ring, so every region has a place to dig. Drawn from their own source, after the rest.
        RandomSource digs = RandomSource.create(piece.seed ^ 0xD165L);
        for (int i = 0; i < 2; i++) {
            int x = digs.nextInt(2 * RX - 1) - RX + 1;
            int z = 1 + digs.nextInt(RZ - 1);
            if (pl.inside(pl.world(x, -1, z)) && pl.get(x, 0, z).isAir()) {
                Archaeology.brushable(pl, piece, x, -1, z, Blocks.SUSPICIOUS_GRAVEL);
            }
        }
    }

    /** The walls, broken to stumps: the corners stand highest, the back wall holds the great cog's axle. */
    private static void walls(Placer pl, RandomSource rnd) {
        for (int x = -RX; x <= RX; x++) {
            for (int z = -RZ; z <= RZ; z++) {
                boolean ex = Math.abs(x) == RX;
                boolean ez = Math.abs(z) == RZ;
                if (!ex && !ez) {
                    continue;
                }
                int h = ex && ez ? 4 + rnd.nextInt(2) : 1 + rnd.nextInt(4);
                if (z == -RZ && x >= 1 && x <= 3) {
                    h = 5 + rnd.nextInt(2); // the back wall stands where the axle holds it
                }
                if (z == RZ && Math.abs(x) <= 1) {
                    h = 0; // the cart door
                }
                for (int y = 0; y < h; y++) {
                    pl.set(x, y, z, y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Ruin.stoneBrick(rnd));
                }
            }
        }
    }

    /** The kiln in the back corner: a brick chamber with its mouth to the room, a cold hearth, a crack, a stub of flue. */
    private static void kiln(Placer pl, RandomSource rnd) {
        int cx = -RX + 2;
        int cz = -RZ + 2;
        BlockState brick = Blocks.BRICKS.defaultBlockState();
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                for (int y = 0; y <= 2; y++) {
                    boolean chamber = x == cx && z == cz && y <= 1;
                    boolean mouth = x == cx && z == cz + 1 && y == 0;
                    pl.set(x, y, z, chamber || mouth ? Placer.air() : brick);
                }
            }
        }
        pl.set(cx, 0, cz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        // The crack: a brick gone from a side, and the bricks of the flue's top on the floor.
        Direction side = rnd.nextBoolean() ? Direction.EAST : Direction.NORTH;
        pl.set(cx + side.getStepX(), 1, cz + side.getStepZ(), Placer.air());
        pl.set(cx, 3, cz, brick);
        pl.set(cx + 2, 0, cz + 2, Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
    }

    /**
     * The gearwork: a bench of andesite casing along the back wall with a cog laid flat and a shaft beside it, and a
     * great cogwheel seized on an axle set through the wall above.
     */
    private static void gearwork(Placer pl) {
        BlockState casing = Placer.modBlock("create:andesite_casing", Blocks.POLISHED_ANDESITE);
        int bz = -RZ + 1;
        for (int x = 1; x <= 3; x++) {
            pl.set(x, 0, bz, casing);
        }
        pl.set(1, 1, bz, axis(pl, Placer.modBlock("create:cogwheel", Blocks.AIR), Direction.UP));
        pl.set(2, 1, bz, axis(pl, Placer.modBlock("create:shaft", Blocks.AIR), Direction.EAST));
        pl.set(2, 4, -RZ, axis(pl, Placer.modBlock("create:shaft", Blocks.CHAIN), Direction.SOUTH));
        pl.set(2, 4, bz, axis(pl, Placer.modBlock("create:large_cogwheel", Blocks.AIR), Direction.SOUTH));
    }

    /** A rotating part turned to lie along a local direction's axis (a block without an axis is left as it is). */
    private static BlockState axis(Placer pl, BlockState s, Direction local) {
        return DecorPalettes.with(s, "axis", pl.turn(local).getAxis().getName());
    }
}
