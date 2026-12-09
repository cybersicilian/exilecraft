package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The summits' landmarks (docs/welkin.md, "Summits"), each on the top block of a great peak above the clouds with
 * the peak's own name: a climbers' cairn on most, and the Artificers' storm-watch on a summit broad enough to hold
 * the Gale Orrery. Local frame: y 0 is the first free block over the summit, the front faces south.
 */
final class SummitBuilders {
    private SummitBuilders() {
    }

    /** A writable book in the cairn's barrel: the summit register a party signs. */
    static final ResourceKey<LootTable> REGISTER = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/summit_register"));

    /** How far out the storm pins strike (the Gale Orrery's, docs/bosses/08-gale-orrery.md). */
    static final int PIN_RADIUS = 7;
    /** Blocks over its rod at which the Storm Lens raises the Gale Orrery (exile-frontier's {@code StormLensItem}). */
    static final int ORRERY_RISE = 14;

    /**
     * A climbers' cairn: dry stone heaped in a tapering cone (stairs round each course, so it reads as a heap and not
     * a box), a pole with a white flag out of its top, the register in a barrel at its foot and a sign on its face with
     * the peak's name and height. Verb: summit (find it, name it, sign the register).
     */
    static void cairn(LandmarkPiece piece, Placer p, RandomSource rnd) {
        Block[] stones = {Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF};
        Block[] steps = {Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_STAIRS, Blocks.ANDESITE_STAIRS, Blocks.STONE_STAIRS};
        // The base, five across with its corners off: a full middle, a ring of steps facing in, on its own footing.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (x * x + z * z > 5) {
                    continue;
                }
                BlockState s = Math.max(Math.abs(x), Math.abs(z)) <= 1 ? pick(stones, rnd).defaultBlockState()
                        : stair(p, pick(steps, rnd), inward(x, z));
                p.footing(x, 0, z, pick(stones, rnd).defaultBlockState(), 8);
                p.set(x, 0, z, s);
            }
        }
        // The next course three across, its corners slabs; then a cross of steps round the middle, and the cap.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean corner = x != 0 && z != 0;
                p.set(x, 1, z, corner ? slab(Blocks.COBBLESTONE_SLAB) : pick(stones, rnd).defaultBlockState());
                if (!corner && (x != 0 || z != 0)) {
                    p.set(x, 2, z, stair(p, pick(steps, rnd), inward(x, z)));
                }
            }
        }
        p.set(0, 2, 0, pick(stones, rnd).defaultBlockState());
        p.set(0, 3, 0, Blocks.COBBLESTONE.defaultBlockState());
        p.set(0, 4, 0, Blocks.COBBLESTONE_WALL.defaultBlockState());
        for (int y = 5; y <= 7; y++) {
            p.set(0, y, 0, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        p.set(0, 8, 0, Blocks.WHITE_BANNER.defaultBlockState().setValue(BannerBlock.ROTATION, rnd.nextInt(16)));
        // Loose stones about the top, as climbers leave them.
        for (int i = 0; i < 4; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            int x = (int) Math.round(Math.cos(a) * (3.5 + rnd.nextDouble() * 2));
            int z = (int) Math.round(Math.sin(a) * (3.5 + rnd.nextDouble() * 2));
            int y = p.groundY(x, z) - piece.origin().getY();
            p.set(x, y, z, i % 2 == 0 ? slab(Blocks.COBBLESTONE_SLAB) : slab(Blocks.ANDESITE_SLAB));
        }
        // The register at the cairn's foot, its lid up, and the sign over it on the cairn's face. Last: the loot
        // draws from the random only in the barrel's own chunk, so nothing may draw after it.
        p.footing(0, 0, 3, Blocks.COBBLESTONE.defaultBlockState(), 8);
        p.loot(0, 0, 3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), REGISTER, rnd);
        p.sign(0, 1, 2, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, p.turn(Direction.SOUTH)),
                SignLines.of(piece.name(), String.format(Locale.ROOT, "Height %,d", piece.origin().getY() - 1)));
    }

    /**
     * The Artificers' storm-watch, where they read the sky from a broad summit: a stepped dais with a copper post and
     * the lightning rod (held 3 over the summit's top, as the siting's breadth test assumes); paving laid out to the
     * three pin footings 7 blocks off at 120 degrees, where the Orrery's storm pins strike; one ring of its old
     * armillary standing broken and half buried; and two stretches of wind-break wall, which give lee in the fight.
     * Verb: call (hold a Storm Lens to the rod in a thunderstorm).
     */
    static void stormWatch(LandmarkPiece piece, Placer p, RandomSource rnd) {
        int base = piece.origin().getY();
        Block[] bricks = {Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS};
        // The dais: a full middle on a socket of chiseled copper, steps round it, chiseled corners.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 2;
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                BlockState s;
                if (x == 0 && z == 0) {
                    s = Blocks.WEATHERED_CHISELED_COPPER.defaultBlockState();
                } else if (corner) {
                    s = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                } else if (edge) {
                    s = stair(p, Blocks.STONE_BRICK_STAIRS, inward(x, z));
                } else {
                    s = pick(bricks, rnd).defaultBlockState();
                }
                p.footing(x, 0, z, pick(bricks, rnd).defaultBlockState(), 10);
                p.set(x, 0, z, s);
            }
        }
        p.set(0, 1, 0, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
        p.set(0, 2, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        orreryOmen(p);
        // The pin footings and the paving out to them, laid flush in the summit.
        double start = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 3; i++) {
            double a = start + i * (Math.PI * 2 / 3);
            for (double r = 3; r < PIN_RADIUS - 0.5; r += 0.5) {
                int x = (int) Math.round(Math.cos(a) * r);
                int z = (int) Math.round(Math.sin(a) * r);
                p.set(x, p.groundY(x, z) - base - 1, z, pick(bricks, rnd).defaultBlockState());
            }
            int px = (int) Math.round(Math.cos(a) * PIN_RADIUS);
            int pz = (int) Math.round(Math.sin(a) * PIN_RADIUS);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int x = px + d.getStepX();
                int z = pz + d.getStepZ();
                p.set(x, p.groundY(x, z) - base - 1, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            }
            int y = p.groundY(px, pz) - base;
            p.set(px, y - 1, pz, Blocks.OXIDIZED_CHISELED_COPPER.defaultBlockState());
            p.set(px, y, pz, Blocks.WEATHERED_COPPER_GRATE.defaultBlockState());
        }
        // One ring of the armillary, fallen and standing on edge between two pins, broken off on one side.
        double ringAt = start + Math.PI / 3;
        ring(piece, p, rnd, Math.cos(ringAt) * 11, Math.sin(ringAt) * 11, ringAt + Math.PI / 2, 4);
        // Two stretches of wind-break, a little lower each end, on the far side of the summit from the ring.
        for (int w = 0; w < 2; w++) {
            double a = ringAt + Math.PI * (0.75 + 0.5 * w) + (rnd.nextDouble() - 0.5) * 0.3;
            windbreak(piece, p, rnd, a, 13 + rnd.nextInt(2));
        }
    }

    /**
     * The Gale Orrery's omen (exile-frontier's {@code boss_omen}, placed by id and its data contract, so only when that
     * mod is installed): the Orrery shown {@link #ORRERY_RISE} blocks over the rod, where a Storm Lens raises it. The
     * block itself is set on the dais beside the socket, since anything in the rod's column would keep the lightning
     * off it.
     */
    private static void orreryOmen(Placer p) {
        BlockState omen = Placer.modBlock("exile_frontier:boss_omen", Blocks.AIR);
        if (omen.isAir()) {
            return;
        }
        if (omen.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            omen = omen.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH); // as the Lens turns it
        }
        p.set(0, 1, 1, omen);
        BlockPos from = p.world(0, 1, 1);
        BlockPos to = p.world(0, 2 + ORRERY_RISE, 0);
        CompoundTag data = new CompoundTag();
        data.putString("boss", "exile_frontier:gale_orrery");
        data.putIntArray("stand", new int[]{to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ()});
        p.data(0, 1, 1, data);
    }

    /** A broken copper ring standing on edge, its plane turned to {@code bearing}, its centre a block underground. */
    private static void ring(LandmarkPiece piece, Placer p, RandomSource rnd, double cx, double cz, double bearing, int radius) {
        int base = piece.origin().getY();
        int ground = p.groundY((int) Math.round(cx), (int) Math.round(cz)) - base - 1;
        double ux = Math.cos(bearing);
        double uz = Math.sin(bearing);
        double from = Math.toRadians(-10);
        double to = Math.toRadians(120 + rnd.nextInt(30));
        int i = 0;
        for (double t = from; t <= to; t += 0.5 / radius) {
            int x = (int) Math.round(cx + ux * Math.cos(t) * radius);
            int z = (int) Math.round(cz + uz * Math.cos(t) * radius);
            int y = ground + (int) Math.round(Math.sin(t) * radius);
            Block b = i++ % 5 == 2 ? Blocks.WEATHERED_COPPER_GRATE : Blocks.OXIDIZED_CUT_COPPER;
            p.set(x, y, z, b.defaultBlockState());
        }
    }

    /** A run of dry wind-break wall across a bearing, waist high in the middle and lower at its broken ends. */
    private static void windbreak(LandmarkPiece piece, Placer p, RandomSource rnd, double bearing, int radius) {
        int base = piece.origin().getY();
        Block[] bricks = {Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE};
        int half = 3;
        for (int i = -half; i <= half; i++) {
            double a = bearing + (double) i / radius;
            int x = (int) Math.round(Math.cos(a) * radius);
            int z = (int) Math.round(Math.sin(a) * radius);
            int y = p.groundY(x, z) - base;
            int height = Math.max(1, 3 - Math.abs(i) / 2 - rnd.nextInt(2));
            for (int h = 0; h < height; h++) {
                p.set(x, y + h, z, pick(bricks, rnd).defaultBlockState());
            }
            if (rnd.nextInt(3) == 0) {
                p.set(x, y + height, z, slab(Blocks.STONE_BRICK_SLAB));
            }
        }
    }

    /** The direction from a column of a square course towards its middle (local; the stair's high side). */
    static Direction inward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x > 0 ? Direction.WEST : Direction.EAST;
        }
        return z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    static BlockState stair(Placer p, Block stairs, Direction localFacing) {
        return stairs.defaultBlockState().setValue(StairBlock.FACING, p.turn(localFacing));
    }

    static BlockState slab(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    private static Block pick(Block[] blocks, RandomSource rnd) {
        return blocks[rnd.nextInt(blocks.length)];
    }
}
