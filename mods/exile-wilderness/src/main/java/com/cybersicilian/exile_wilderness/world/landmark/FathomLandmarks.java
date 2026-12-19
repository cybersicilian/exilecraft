package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The places of the Fathom's floor (docs/fathom.md, "Structures"): what the Holds and the Tread left on the abyssal
 * plain, what the Deep Ones keep in the trench, and what fell from above. The Holds grow their walls instead of
 * building them, so their places are shells: domes of pale shell, lit by lamp polyps, a breath of air held under the
 * dome and entered from below through a pool. The shell and the polyps stand in as calcite and froglights until they
 * are their own blocks (#3617). Everything here lies on the sea floor ({@link LandmarkKind#seabed}).
 */
final class FathomLandmarks {
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState SHELL = Blocks.CALCITE.defaultBlockState();
    private static final BlockState LAMP = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
    private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();

    private FathomLandmarks() {
    }

    private static ResourceKey<LootTable> loot(String id) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/biome_" + id));
    }

    private static BlockState barrelUp() {
        return Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
    }

    private static ResourceLocation caves(String path) {
        return ResourceLocation.fromNamespaceAndPath("alexscaves", path);
    }

    /** Living shell: pale, with the odd ridge of old growth. */
    static BlockState shell(RandomSource rnd) {
        int r = rnd.nextInt(10);
        return (r < 6 ? Blocks.CALCITE : r < 9 ? Blocks.SMOOTH_QUARTZ : Blocks.DEAD_HORN_CORAL_BLOCK).defaultBlockState();
    }

    /** Dead shell: greyed, and holed where the sea came in. */
    static BlockState deadShell(RandomSource rnd) {
        int r = rnd.nextInt(10);
        return r < 5 ? SHELL : r < 8 ? Blocks.DEAD_HORN_CORAL_BLOCK.defaultBlockState() : WATER;
    }

    /** A half shell of radius r standing on (cx, cy, cz): its wall drawn per block, everything under it {@code inside}. */
    private static void dome(Placer pl, int cx, int cy, int cz, int r, Function<RandomSource, BlockState> wall, BlockState inside,
                             RandomSource rnd) {
        for (int x = -r; x <= r; x++) {
            for (int y = 0; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d <= r + 0.3) {
                        // A wall over a block thick, so no face of the inside touches the sea.
                        pl.set(cx + x, cy + y, cz + z, d > r - 1.0 ? wall.apply(rnd) : inside);
                    }
                }
            }
        }
    }

    /** A round pad of shell at y with footings, for a dome to stand on. */
    private static void pad(Placer pl, int cx, int y, int cz, int r, RandomSource rnd) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= r * r + 2) {
                    pl.set(cx + x, y, cz + z, shell(rnd));
                    pl.footing(cx + x, y, cz + z, SHELL, 6);
                }
            }
        }
    }

    /** A lamp polyp on its stalk: the deep's wet light. */
    private static void lampPost(Placer pl, int x, int z, int height, BlockState lamp) {
        for (int y = 0; y < height; y++) {
            pl.set(x, y, z, SHELL);
        }
        pl.footing(x, 0, z, SHELL, 6);
        pl.set(x, height, z, lamp);
    }

    /**
     * Abyssal plain: a Tread waystation. A shell dome on four legs holding a breath of air, entered from below through
     * the pool in its deck; a bed, the keeper's stores and tally; and the way-lamps of the caravan road running off
     * either way.
     */
    static void treadWaystation(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        for (int[] c : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            pl.set(c[0], 0, c[1], SHELL);
            pl.set(c[0], 1, c[1], SHELL);
            pl.footing(c[0], 0, c[1], SHELL, 6);
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (x * x + z * z <= 18) {
                    pl.set(x, 2, z, shell(rnd));
                }
            }
        }
        dome(pl, 0, 3, 0, 4, FathomLandmarks::shell, Placer.air(), rnd);
        pl.set(0, 2, 0, WATER); // the pool: the way in, and what keeps the air
        pl.set(0, 6, 0, LAMP);
        Ruin.bed(pl, DecorStyles.RUSTIC, -2, 3, -1, Direction.EAST, rnd, Blocks.WHITE_BED);
        Ruin.lectern(pl, 0, 3, 2, Direction.NORTH, FathomPages.waykeepersTally(piece));
        pl.loot(2, 3, 0, barrelUp(), loot("tread_waystation"), RandomSource.create(piece.seed));
        for (int z : new int[] {-14, -9, 9, 14}) {
            lampPost(pl, 0, z, 3, LAMP);
        }
    }

    /** Abyssal plain: a lamp garden. Rows of lamp polyps grown on their stalks for the road, and the tender's basket. */
    static void lampGarden(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState green = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
        for (int x = -6; x <= 6; x += 3) {
            for (int z = -3; z <= 3; z += 3) {
                lampPost(pl, x, z, 2 + rnd.nextInt(4), rnd.nextInt(10) < 7 ? LAMP : green);
                // Young polyps set out between the stalks, on a bed of shell.
                pl.set(x + 1, 0, z + 1, SHELL);
                pl.footing(x + 1, 0, z + 1, SHELL, 6);
                pl.set(x + 1, 1, z + 1, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + rnd.nextInt(4)));
            }
        }
        pl.set(0, 0, -5, SHELL);
        pl.footing(0, 0, -5, SHELL, 6);
        pl.loot(0, 1, -5, barrelUp(), loot("lamp_garden"), RandomSource.create(piece.seed));
    }

    /**
     * Abyssal plain: a dead hold, the deep's dungeon. Three chambers of shell joined by tube-ways, their air long
     * gone: the shell holed, the polyps dark, the stores still in the side chambers and something living in the court.
     */
    static void deadHold(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int[][] chambers = {{0, 0, 6}, {-12, 4, 4}, {11, -7, 4}}; // x, z, radius
        // The tube-ways first, as solid runs of shell; the chambers are laid over their ends and the bore cut last.
        for (int i = 1; i < chambers.length; i++) {
            tube(pl, chambers[i][0], chambers[i][1], rnd, false);
        }
        for (int[] c : chambers) {
            pad(pl, c[0], -1, c[1], c[2], rnd);
            dome(pl, c[0], 0, c[1], c[2], FathomLandmarks::deadShell, WATER, rnd);
        }
        for (int i = 1; i < chambers.length; i++) {
            tube(pl, chambers[i][0], chambers[i][1], rnd, true);
        }
        // The court: dark polyps, the warden's count, the hold's chest.
        BlockState dark = Blocks.DEAD_BUBBLE_CORAL_BLOCK.defaultBlockState();
        for (int[] p : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            pl.set(p[0], 0, p[1], SHELL);
            pl.set(p[0], 1, p[1], dark);
        }
        Ruin.lectern(pl, 2, 0, 0, Direction.WEST, FathomPages.airWardensCount(piece));
        pl.loot(0, 0, -4, barrelUp(), loot("dead_hold"), RandomSource.create(piece.seed));
        for (int i = 1; i < chambers.length; i++) {
            pl.loot(chambers[i][0], 0, chambers[i][1], barrelUp(), loot("dead_hold_stores"), RandomSource.create(piece.seed + i));
        }
        // What lives in it: the Holds' own mine, still armed, or the drowned where that mod is absent.
        if (pl.spawn(caves("mine_guardian"), 0, 3, 0, rnd) == null) {
            pl.spawn(EntityType.DROWNED, 1, 0, 1, rnd);
            pl.spawn(EntityType.DROWNED, -1, 0, -2, rnd);
        }
        pl.spawn(EntityType.GUARDIAN, chambers[1][0], 2, chambers[1][1], rnd);
    }

    /** A tube-way from the court at (0, 0) to a chamber at (tx, tz): its shell, or (bore) the water through it. */
    private static void tube(Placer pl, int tx, int tz, RandomSource rnd, boolean bore) {
        int steps = Math.max(Math.abs(tx), Math.abs(tz));
        for (int s = 0; s <= steps; s++) {
            int x = Math.round(tx * (float) s / steps);
            int z = Math.round(tz * (float) s / steps);
            if (bore) {
                pl.set(x, 0, z, WATER);
                pl.set(x, 1, z, WATER);
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = -1; y <= 2; y++) {
                        pl.set(x + dx, y, z + dz, deadShell(rnd));
                    }
                }
            }
        }
    }

    /**
     * Hadal trench: a Deep One warren. A ring of pillars round a sunken pit and its altar, older than any hold, and
     * outside the ring the marker where the Holds' scouts turn back.
     */
    static void deepOneWarren(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState brick = Placer.modBlock("alexscaves:abyssmarine_bricks", Blocks.POLISHED_BLACKSTONE_BRICKS);
        BlockState pillar = Placer.modBlock("alexscaves:abyssmarine_pillar", Blocks.POLISHED_BLACKSTONE);
        BlockState altar = Placer.modBlock("alexscaves:abyssal_altar", Blocks.CHISELED_POLISHED_BLACKSTONE);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                int d = x * x + z * z;
                if (d <= 16) {
                    pl.set(x, -3, z, brick);
                    pl.footing(x, -3, z, brick, 4);
                    for (int y = -2; y <= 0; y++) {
                        pl.set(x, y, z, WATER);
                    }
                } else if (d <= 30) {
                    pl.set(x, -1, z, brick);
                    pl.footing(x, -1, z, brick, 6);
                    for (int y = -2; y >= -3 && d <= 20; y--) {
                        pl.set(x, y, z, brick); // the pit's wall
                    }
                }
            }
        }
        for (int k = 0; k < 6; k++) {
            int x = (int) Math.round(6 * Math.cos(k * Math.PI / 3));
            int z = (int) Math.round(6 * Math.sin(k * Math.PI / 3));
            int h = 4 + rnd.nextInt(3);
            for (int y = 0; y < h; y++) {
                pl.set(x, y, z, pillar);
            }
            pl.footing(x, 0, z, brick, 6);
            if (rnd.nextBoolean()) {
                pl.set(x, h, z, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            }
        }
        pl.set(0, -2, 0, altar);
        pl.loot(2, -2, 0, barrelUp(), loot("deep_one_warren"), RandomSource.create(piece.seed));
        pl.spawn(caves("deep_one"), -2, -2, -2, rnd);
        pl.spawn(caves("deep_one"), 2, -2, 2, rnd);
        pl.spawn(caves("deep_one_knight"), 0, -2, 3, rnd);
        pl.spawn(caves("deep_one_mage"), 0, 1, -3, rnd);
        // The Holds' marker, one lamp and the scout's words.
        lampPost(pl, 8, 1, 2, LAMP);
        pl.set(8, 0, 0, SHELL);
        pl.footing(8, 0, 0, SHELL, 6);
        Ruin.lectern(pl, 8, 1, 0, Direction.WEST, FathomPages.scoutsWarning(piece));
    }

    /**
     * Abyssal plain: a leviathan fall. The spine and ribs of something that sank from the midnight water, the muck
     * that gathers under it, the sea pigs that work it over, and what it had swallowed.
     */
    static void leviathanFall(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState spine = BONE.setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.SOUTH).getAxis());
        BlockState muck = Placer.modBlock("alexscaves:muck", Blocks.MUD);
        for (int z = -12; z <= 12; z++) {
            pl.set(0, 4, z, spine);
        }
        for (int z = -9; z <= 9; z += 3) {
            int span = 5 - Math.abs(z) / 3;
            for (int side = -1; side <= 1; side += 2) {
                int last = 4;
                for (int k = 1; k <= span; k++) {
                    int y = (int) Math.round(4 * Math.cos(k / (double) span * Math.PI / 2));
                    for (int fill = Math.min(last, y); fill <= Math.max(last, y); fill++) {
                        pl.set(side * k, fill, z, BONE);
                    }
                    last = y;
                }
                pl.footing(side * span, 0, z, BONE, 4);
            }
        }
        // The skull at the head: a box of bone, open at the jaw, the eye sockets through its sides.
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 4; y++) {
                for (int z = -17; z <= -13; z++) {
                    boolean wall = Math.abs(x) == 2 || y == 4 || z == -13;
                    pl.set(x, y, z, wall ? BONE : WATER);
                }
            }
        }
        pl.set(-2, 2, -15, WATER);
        pl.set(2, 2, -15, WATER);
        for (int[] p : new int[][] {{0, 0}, {-3, 5}, {4, -6}, {2, 8}}) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x * x + z * z <= 5) {
                        pl.set(p[0] + x, -1, p[1] + z, muck);
                    }
                }
            }
        }
        pl.loot(0, 0, -15, barrelUp(), loot("leviathan_fall"), RandomSource.create(piece.seed));
        for (int[] p : new int[][] {{-2, 3}, {3, -4}, {1, 9}}) {
            pl.spawn(caves("sea_pig"), p[0], 0, p[1], rnd);
        }
    }

    /**
     * Abyssal plain: a barge from the surface that fell the whole way. The settlers' barge as it lies on any coast,
     * its master's ledger still in it: the one book down here a land-dweller can read.
     */
    static void longFallWreck(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        SeaAndBuriedBuilders.founderedBarge(piece, pl, rnd);
        Ruin.lectern(pl, -1, 0, 0, Direction.EAST, FathomPages.bargeLedger(piece));
        pl.loot(1, 0, -2, barrelUp(), loot("long_fall_wreck"), RandomSource.create(piece.seed));
    }
}
