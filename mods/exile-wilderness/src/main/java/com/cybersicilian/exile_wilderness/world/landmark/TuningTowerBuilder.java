package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One of the Artificers' tuning towers (docs/worldgen.md, "Artificer ruins"; the Tolling Ring's lore,
 * docs/bosses/01-tolling-ring.md): a square stone tower on the high ground, sunk to the knees in its own rubble, its
 * top broken off on a slant. The timber bell frame still stands on the high corner with a chain hanging empty; the
 * crown of bells that hung there is the Ring. Bells it dropped lie in the grass, a run of its copper hoop with them.
 * Inside, the tuner's log on a lectern and the tuner's barrel. The Ring's omen hangs over the broken top
 * (exile-frontier's {@code boss_omen}, placed by id, so only when that mod is installed).
 *
 * <p>Local frame: origin on the ground at the tower's centre; the door faces +z.
 */
final class TuningTowerBuilder {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/tuning_tower"));
    static final int R = 2;
    /** How far the walls are sunk below the ground: the rubble the tower stands in. */
    static final int SUNK = 3;
    /** Blocks over the tallest wall at which the omen hangs the Ring. */
    static final int HANG = 4;

    private TuningTowerBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // Every draw comes first, so each chunk replays the same tower.
        int height = 9 + rnd.nextInt(4);
        int highX = rnd.nextBoolean() ? R : -R;
        int highZ = -R; // the high corner is at the back, away from the door
        int bells = 1 + rnd.nextInt(3);
        long fallSeed = rnd.nextLong();
        long wallSeed = rnd.nextLong();
        long weatherSeed = rnd.nextLong();

        RandomSource wr = RandomSource.create(wallSeed);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean wall = Math.abs(x) == R || Math.abs(z) == R;
                // The broken top falls away from the high corner: full height there, about half at the far one.
                int drop = (Math.abs(x - highX) + Math.abs(z - highZ)) * height / (8 * R);
                int top = height - drop - wr.nextInt(2);
                if (!wall) {
                    // The rubble it stands in: fallen masonry under a skin of earth (no gravel, which would slide).
                    for (int y = -SUNK; y < 0; y++) {
                        pl.set(x, y, z, y == -1 && wr.nextInt(3) != 0 ? Blocks.COARSE_DIRT.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
                    }
                    for (int y = 0; y <= height; y++) {
                        pl.set(x, y, z, Placer.air());
                    }
                    continue;
                }
                pl.footing(x, -SUNK, z, Blocks.COBBLESTONE.defaultBlockState(), 6);
                for (int y = -SUNK; y <= top; y++) {
                    if (z == R && x == 0 && (y == 0 || y == 1)) {
                        pl.set(x, y, z, Placer.air()); // the door
                        continue;
                    }
                    if ((y == 4 || y == 7) && (x == 0 || z == 0)) {
                        pl.set(x, y, z, Placer.air()); // the slits the tuners listened at
                        continue;
                    }
                    pl.set(x, y, z, Ruin.stoneBrick(wr));
                }
                for (int y = top + 1; y <= height; y++) {
                    pl.set(x, y, z, Placer.air());
                }
            }
        }
        frame(pl, height, highX, highZ);
        omen(pl, height);
        // The tuner's log and barrel, on the rubble floor.
        Ruin.lectern(pl, -highX / R, 0, 1, Direction.SOUTH, WaysideLore.tunerLog(piece, RandomSource.create(piece.seed)));
        pl.loot(highX / R, 0, -1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), LOOT,
                RandomSource.create(piece.seed ^ 0x70117L));
        fallen(pl, bells, RandomSource.create(fallSeed));
        Ruin.weather(pl, RandomSource.create(weatherSeed), -R - 4, -1, -R - 4, R + 4, height + 3, R + 4, 0.12f, 0.08f,
                (x, z) -> false);
    }

    /**
     * The bell frame along the back wall: two spruce posts set into the masonry, one at the high corner and one at the
     * wall's middle, a beam across them, and a chain hanging empty between where the crown hung.
     */
    private static void frame(Placer pl, int height, int highX, int highZ) {
        BlockState post = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        for (int y = height - 2; y <= height + 3; y++) {
            pl.set(highX, y, highZ, post);
            pl.set(0, y, highZ, post);
        }
        BlockState beam = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.EAST).getAxis());
        int mid = highX / 2;
        for (int x = Math.min(0, highX); x <= Math.max(0, highX); x++) {
            pl.set(x, height + 4, highZ, beam);
        }
        pl.set(mid, height + 3, highZ, Blocks.CHAIN.defaultBlockState());
        pl.set(mid, height + 2, highZ, Blocks.CHAIN.defaultBlockState());
    }

    /** The bells that fell with the crown, lying in the grass about the tower, and a run of its copper hoop. */
    private static void fallen(Placer pl, int bells, RandomSource r) {
        Direction[] sides = {Direction.EAST, Direction.WEST, Direction.NORTH};
        for (int i = 0; i < bells; i++) {
            Direction side = sides[r.nextInt(sides.length)];
            int out = R + 2 + r.nextInt(3);
            int along = r.nextInt(2 * R + 1) - R;
            int x = side.getStepX() * out + (side.getStepX() == 0 ? along : 0);
            int z = side.getStepZ() * out + (side.getStepZ() == 0 ? along : 0);
            int y = pl.groundY(x, z) - pl.origin.getY();
            BlockState bell = Blocks.BELL.defaultBlockState()
                    .setValue(BellBlock.FACING, pl.turn(Direction.Plane.HORIZONTAL.getRandomDirection(r)))
                    .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR);
            pl.set(x, y, z, bell);
            pl.set(x + 1, y, z, Ruin.stoneBrick(r));
        }
        // The hoop: a curved run of verdigris slabs and grate lying in the grass to one side of the door.
        int hx = r.nextBoolean() ? 3 : -3;
        for (int k = 0; k < 5; k++) {
            int x = hx + (k < 2 ? 0 : Integer.signum(hx) * (k - 1) / 2);
            int z = R + 1 + k;
            int y = pl.groundY(x, z) - pl.origin.getY();
            pl.set(x, y, z, k % 3 == 1 ? Blocks.WEATHERED_COPPER_GRATE.defaultBlockState()
                    : Blocks.OXIDIZED_CUT_COPPER_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
    }

    /**
     * The Tolling Ring's omen: the block on the rubble at the tower's heart, the Ring drawn {@link #HANG} blocks over
     * the tallest wall, where the crown hung. Asleep it is sunk below its hang; a player close by sees it rise.
     */
    private static void omen(Placer pl, int height) {
        BlockState omen = Placer.modBlock("exile_frontier:boss_omen", Blocks.AIR);
        if (omen.isAir()) {
            return;
        }
        if (omen.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            omen = omen.setValue(BlockStateProperties.HORIZONTAL_FACING, pl.turn(Direction.SOUTH)); // toward the door
        }
        pl.set(0, 0, 0, omen);
        BlockPos from = pl.world(0, 0, 0);
        BlockPos to = pl.world(0, height + HANG, 0);
        CompoundTag data = new CompoundTag();
        data.putString("boss", "exile_frontier:tolling_ring");
        data.putIntArray("stand", new int[]{to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ()});
        pl.data(0, 0, 0, data);
    }
}
