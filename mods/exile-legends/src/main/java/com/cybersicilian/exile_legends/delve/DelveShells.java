package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What stands above ground round a delve's doorway (#2344): the shell. A keep's broken curtain, a tower's stump, a
 * village's low walls, a crypt's roofed house, a barrow's mound, a den's rocks, each in the delve's own masonry
 * ({@link DelvePalette}, so by shell and by the people who built it) and worn by its {@link Delve.Decay}. The doorway
 * arch ({@link DelveWindows}) is the door in its north wall, and the shell runs south from it over the hatch, which
 * stays the other way in.
 *
 * <p>These are built in code and stand in for the authored templates the design asks for (one per shell and culture,
 * docs/emergent-dungeons.md § Calls 3): the same site always raises the same shell, it follows the ground, and it sets
 * blocks only where nothing stands, so it never cuts into a hill, a tree or a building already there.
 */
final class DelveShells {
    /** The shell's half-width east and west of the doorway, and its depth south of it. */
    private static final int HALF = 3, DEPTH = 6;
    /** A column whose ground lies further than this above or below the doorway's is left alone (a cliff, a pit). */
    private static final int STEP = 3;

    private DelveShells() {}

    /**
     * Raises the shell round a doorway whose opening's lower cell is {@code door}. Called once, when the doorway is
     * first raised.
     */
    static void raise(ServerLevel level, BlockPos door, DelvePlanned planned, DelvePalette palette) {
        Delve delve = planned.delve();
        int site = planned.site();
        switch (delve.shell()) {
            case BARROW -> mound(level, door, site);
            case DEN -> rocks(level, door, site, palette);
            case CRYPT -> house(level, door, site, palette, delve.decay());
            default -> walls(level, door, site, palette, delve.shell(), delve.decay());
        }
    }

    /** How tall a shell's walls were raised, before the years took them down. */
    private static int height(Delve.Shell shell) {
        return switch (shell) {
            case TOWER -> 5;
            case KEEP -> 4;
            case VILLAGE, CLOISTER, SHRINE -> 3;
            default -> 2;   // a vault's kerb, a camp's fence, the lip of old workings
        };
    }

    /** How many courses the years may have taken off a wall. */
    private static int loss(Delve.Decay decay) {
        return switch (decay) {
            case FRESH -> 1;
            case WORN -> 2;
            case OLD -> 3;
            case ANCIENT -> 4;
        };
    }

    /** A broken ring of wall: corners in the pillar block and standing tallest, the courses between fallen by the dice. */
    private static void walls(ServerLevel level, BlockPos door, int site, DelvePalette palette, Delve.Shell shell,
                              Delve.Decay decay) {
        int tall = height(shell), loss = loss(decay);
        boolean old = decay == Delve.Decay.OLD || decay == Delve.Decay.ANCIENT;
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = 0; dz <= DEPTH; dz++) {
                if (reserved(dx, dz)) continue;
                boolean edge = Math.abs(dx) == HALF || dz == 0 || dz == DEPTH;
                BlockPos ground = ground(level, door, dx, dz);
                if (ground == null) continue;
                if (!edge) {
                    // fallen stone on the floor inside
                    if (roll(site, ground, 3) < 0.12) set(level, ground, palette.rubble().defaultBlockState());
                    continue;
                }
                boolean corner = Math.abs(dx) == HALF && (dz == 0 || dz == DEPTH);
                int h = tall - (int) (roll(site, ground, 1) * (loss + 1));
                if (corner) h = Math.max(h, 1);
                for (int dy = 0; dy < h; dy++) {
                    Block b = corner ? palette.pillar() : dy == 0 ? palette.wall() : palette.upper();
                    if (!corner && old && dy == h - 1) {
                        double worn = roll(site, ground.above(dy), 2);
                        b = worn < 0.35 ? DelvePalette.mossy(b) : worn < 0.7 ? DelvePalette.cracked(b) : b;
                    }
                    set(level, ground.above(dy), b.defaultBlockState());
                }
            }
        }
    }

    /** A crypt's house: whole walls and a roof, a course lower and narrower than a keep's ring; the years crack it. */
    private static void house(ServerLevel level, BlockPos door, int site, DelvePalette palette, Delve.Decay decay) {
        int half = HALF - 1, depth = DEPTH - 2, tall = 3;
        boolean old = decay == Delve.Decay.OLD || decay == Delve.Decay.ANCIENT;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = 0; dz <= depth; dz++) {
                // the roof lies a course over the doorway's lintel, over the hatch too; an ancient one has holes
                BlockPos roof = new BlockPos(door.getX() + dx, door.getY() + tall, door.getZ() + dz);
                if (decay != Delve.Decay.ANCIENT || roll(site, roof, 4) >= 0.2) {
                    set(level, roof, palette.ceiling().defaultBlockState());
                }
                if (reserved(dx, dz)) continue;
                boolean edge = Math.abs(dx) == half || dz == 0 || dz == depth;
                BlockPos ground = ground(level, door, dx, dz);
                if (ground == null || !edge) continue;
                for (int dy = 0; ground.getY() + dy < roof.getY(); dy++) {
                    Block b = dy == 0 ? palette.wall() : palette.upper();
                    if (old && roll(site, ground.above(dy), 2) < 0.3) b = DelvePalette.cracked(b);
                    set(level, ground.above(dy), b.defaultBlockState());
                }
            }
        }
    }

    /** A barrow: an earth mound heaped south of the doorway, grassed over, the hatch left clear. */
    private static void mound(ServerLevel level, BlockPos door, int site) {
        int centre = DEPTH / 2;
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = 0; dz <= DEPTH; dz++) {
                if (reserved(dx, dz)) continue;
                BlockPos ground = ground(level, door, dx, dz);
                if (ground == null) continue;
                int far = Math.max(Math.abs(dx), Math.abs(dz - centre));
                int h = HALF - far + (roll(site, ground, 1) < 0.3 ? 1 : 0);
                for (int dy = 0; dy < h; dy++) {
                    Block b = dy == h - 1 ? Blocks.GRASS_BLOCK : Blocks.COARSE_DIRT;
                    set(level, ground.above(dy), b.defaultBlockState());
                }
            }
        }
    }

    /** A den: rocks heaped round the mouth, most of them at the edge. */
    private static void rocks(ServerLevel level, BlockPos door, int site, DelvePalette palette) {
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = 0; dz <= DEPTH; dz++) {
                if (reserved(dx, dz)) continue;
                boolean edge = Math.abs(dx) == HALF || dz == 0 || dz == DEPTH;
                BlockPos ground = ground(level, door, dx, dz);
                if (ground == null) continue;
                double r = roll(site, ground, 1);
                if (r >= (edge ? 0.65 : 0.15)) continue;
                int h = 1 + (int) (roll(site, ground, 2) * (edge ? 3 : 1));
                for (int dy = 0; dy < h; dy++) {
                    Block b = roll(site, ground.above(dy), 3) < 0.5 ? palette.wall() : palette.upper();
                    set(level, ground.above(dy), DelvePalette.mossy(b).defaultBlockState());
                }
            }
        }
    }

    /**
     * The cells the shell leaves alone: the doorway's own three columns (its posts, opening and lintel) and the hatch's
     * column {@code DelveWindows.AHEAD} south of it with the cells beside it, so the other way in is never buried.
     */
    private static boolean reserved(int dx, int dz) {
        if (dz == 0 && Math.abs(dx) <= 1) return true;
        return Math.abs(dx) <= 1 && Math.abs(dz - DelveWindows.AHEAD) <= 1;
    }

    /** The first open cell over the ground of a column, or null when the ground there is a cliff, a pit or water. */
    private static BlockPos ground(ServerLevel level, BlockPos door, int dx, int dz) {
        BlockPos air = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                new BlockPos(door.getX() + dx, 0, door.getZ() + dz));
        if (Math.abs(air.getY() - door.getY()) > STEP) return null;
        if (!level.getFluidState(air.below()).isEmpty()) return null;
        return air;
    }

    /** Sets a block only where nothing stands (air, grass, snow), without waking the neighbours. */
    private static void set(ServerLevel level, BlockPos p, BlockState state) {
        BlockState there = level.getBlockState(p);
        if (!there.isAir() && !there.canBeReplaced()) return;
        if (!level.getFluidState(p).isEmpty()) return;
        level.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    /** A number in [0, 1) that is the same for the same site, block and {@code salt}. */
    private static double roll(int site, BlockPos p, int salt) {
        long h = site * 0x9E3779B97F4A7C15L ^ p.asLong() * 0xBF58476D1CE4E5B9L ^ salt * 0x94D049BB133111EBL;
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }
}
