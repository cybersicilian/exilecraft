package com.cybersicilian.exile_frontier.foundry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the years did to the Wake Hall's cryopods and corners, so no two bays of it read alike. Each pod gets a
 * {@link Fate} from a deck shuffled by the world's seed (every fate once, the rest of the pods plain): its copper
 * ages to its own green, and its jambs, the lamp over it and the floor either side are dressed for what happened
 * there. Two of the three corner scenes stand in the north corners.
 *
 * <p>A pod's mouth and the cell before it are never blocked: anyone may wake in any of them.
 */
final class WakeBays {
    private static final int R = WakeHall.R;

    enum Fate {
        PLAIN,
        /** Somebody keeps it: candles, a warm lamp, a plant. */
        TENDED,
        /** Still running cold: ice through the stone and drifted snow. */
        FROZEN,
        /** The barrow's roots came through the wall. */
        ROOTED,
        /** Water gets in: stone grown down the years, and a pan set under the drip. */
        SEEPING,
        /** Its sleeper never woke. */
        SPENT,
        /** The crew patched it with what copper they had left. */
        MENDED,
        /** The dead are set to watch it. */
        WATCHED
    }

    private enum Corner { VIGIL, CAMP, EARTHFALL }

    private static final FoundryPalette.Mix ROOTY = new FoundryPalette.Mix()
            .add(Blocks.ROOTED_DIRT, 3).add(Blocks.MOSS_BLOCK, 2).add(Blocks.MOSSY_COBBLESTONE, 2);
    private static final FoundryPalette.Mix ICY = new FoundryPalette.Mix()
            .add(Blocks.PACKED_ICE, 3).add(Blocks.BLUE_ICE, 1);
    private static final FoundryPalette.Mix SEEPED = new FoundryPalette.Mix()
            .add(Blocks.DRIPSTONE_BLOCK, 3).add(Blocks.MOSSY_STONE_BRICKS, 2).add(Blocks.TUFF, 1);
    private static final FoundryPalette.Mix PATCHED = new FoundryPalette.Mix()
            .add(Blocks.WAXED_CUT_COPPER, 2).add(Blocks.WAXED_EXPOSED_CUT_COPPER, 2).add(Blocks.WAXED_COPPER_GRATE, 1);
    /** The barrow's piers: the same stone, some of it split and some gone green. */
    private static final FoundryPalette.Mix PIER = new FoundryPalette.Mix()
            .add(Blocks.DEEPSLATE_BRICKS, 5).add(Blocks.CRACKED_DEEPSLATE_BRICKS, 3).add(Blocks.DEEPSLATE_TILES, 1)
            .add(Blocks.MOSSY_STONE_BRICKS, 1);

    private final FoundryBuilder b;
    private final WakeFittings fit;
    private final Random deck;

    WakeBays(FoundryBuilder b) {
        this.b = b;
        this.fit = new WakeFittings(b);
        this.deck = new Random(FoundryBuilder.labyrinthSeed(b.level().getSeed()));
    }

    /** How far a pod's copper has greened, from 0 (bright) to 1: its own, by where it stands. */
    static double age(FoundryBuilder b, BlockPos pod) {
        return 0.3 * b.roll(pod.getX(), pod.getY() + 11, pod.getZ(), 4);
    }

    static void pier(FoundryBuilder b, int x, int y, int z) {
        b.set(x, y + 1, z, Blocks.CHISELED_DEEPSLATE);
        for (int dy = 2; dy <= 5; dy++) {
            b.mix(x, y + dy, z, PIER);
        }
    }

    void dress(int y, List<CryoData.Pod> pods) {
        List<Fate> fates = new ArrayList<>(Arrays.asList(Fate.values()));
        while (fates.size() < pods.size()) {
            fates.add(Fate.PLAIN);
        }
        Collections.shuffle(fates, deck);
        for (int i = 0; i < pods.size(); i++) {
            bay(pods.get(i), fates.get(i));
        }
        List<Corner> corners = new ArrayList<>(Arrays.asList(Corner.values()));
        Collections.shuffle(corners, deck);
        corner(corners.get(0), y, -1);
        corner(corners.get(1), y, 1);
        sconces(y);
    }

    private void bay(CryoData.Pod pod, Fate fate) {
        Direction out = pod.out();
        Direction along = out.getClockWise();
        BlockPos foot = pod.at().relative(out, 2); // the cell before the pod's mouth, between its piers
        BlockPos left = foot.relative(along, -1);
        BlockPos right = foot.relative(along);
        BlockPos lamp = pod.at().above(2);
        switch (fate) {
            case PLAIN -> {
                if (b.chance(foot.getX(), foot.getY(), foot.getZ(), 2)) {
                    put(b.chance(foot.getX(), foot.getY() + 1, foot.getZ(), 2) ? left : right,
                            Blocks.SNOW.defaultBlockState());
                }
            }
            case TENDED -> {
                put(lamp, FoundryBuilder.hanging(Blocks.LANTERN));
                FoundryDecor.candleCluster(b, left.getX(), left.getY(), left.getZ());
                put(right, Blocks.POTTED_FLOWERING_AZALEA.defaultBlockState());
            }
            case FROZEN -> {
                jambs(pod, ICY, 2);
                put(left, snow(3));
                put(right, snow(1));
                put(foot, snow(1));
                put(left.below(), Blocks.PACKED_ICE.defaultBlockState());
            }
            case ROOTED -> {
                jambs(pod, ROOTY, 2);
                for (BlockPos side : new BlockPos[]{left, right}) {
                    put(side.below(), Blocks.MOSS_BLOCK.defaultBlockState());
                }
                put(left, Blocks.FERN.defaultBlockState());
                put(right, Blocks.MOSS_CARPET.defaultBlockState());
                put(foot, Blocks.MOSS_CARPET.defaultBlockState());
            }
            case SEEPING -> {
                jambs(pod, SEEPED, 2);
                put(left.below(), Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                put(left, Blocks.POINTED_DRIPSTONE.defaultBlockState());
                put(right, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
            }
            case SPENT -> {
                put(lamp, Blocks.COBWEB.defaultBlockState());
                FoundryDecor.remains(b, left.getX(), left.getY(), left.getZ());
                put(right.above(2), Blocks.COBWEB.defaultBlockState());
            }
            case MENDED -> {
                jambs(pod, PATCHED, 2);
                put(jamb(pod, 1).above(), Blocks.WAXED_EXPOSED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true));
                for (int dy = 0; dy < 3; dy++) {
                    put(left.above(dy), Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
                }
                put(right, Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState());
            }
            case WATCHED -> {
                for (BlockPos side : new BlockPos[]{left, right}) {
                    FoundryDecor.wallSkull(b, side.getX(), side.getY() + 2, side.getZ(), out);
                    FoundryDecor.candleCluster(b, side.getX(), side.getY(), side.getZ());
                }
            }
        }
    }

    /** The foot of a pod's door jamb, in the wall: side -1 or 1. */
    private static BlockPos jamb(CryoData.Pod pod, int side) {
        return pod.at().relative(pod.out()).relative(pod.out().getClockWise(), side);
    }

    /** Replaces about one block in {@code inN} of a pod's two door jambs. */
    private void jambs(CryoData.Pod pod, FoundryPalette.Mix mix, int inN) {
        for (int side = -1; side <= 1; side += 2) {
            for (int dy = 0; dy < 3; dy++) {
                BlockPos p = jamb(pod, side).above(dy);
                if (b.chance(p.getX(), p.getY(), p.getZ(), inN)) {
                    b.mix(p.getX(), p.getY(), p.getZ(), mix);
                }
            }
        }
    }

    private void put(BlockPos p, BlockState state) {
        b.set(p.getX(), p.getY(), p.getZ(), state);
    }

    private static BlockState snow(int layers) {
        return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
    }

    /** One scene in a north corner (side -1 west, 1 east): the corner cell and the two beside it. */
    private void corner(Corner scene, int y, int side) {
        int cx = side * (R - 2);
        int cz = -(R - 2);
        int ax = side * (R - 3); // along the north wall
        int bz = -(R - 3);       // along the side wall
        switch (scene) {
            case VIGIL -> { // whoever waited up for the sleepers
                b.set(cx, y + 1, cz, Blocks.CHISELED_DEEPSLATE);
                b.set(cx, y + 2, cz, FoundryBuilder.candles(4));
                FoundryDecor.candleCluster(b, ax, y + 1, cz);
                FoundryDecor.skull(b, cx, y + 1, bz);
            }
            case CAMP -> { // one of the crew never reached a pod
                FoundryDecor.remains(b, cx, y + 1, cz);
                b.set(ax, y + 1, cz, Blocks.BROWN_CARPET);
                fit.put("pot", cx, y + 1, bz);
                b.set(cx, y + 5, cz, Blocks.COBWEB);
            }
            case EARTHFALL -> { // the vault let go here
                b.set(cx, y + 1, cz, Blocks.COARSE_DIRT);
                b.set(cx, y + 2, cz, Blocks.MOSSY_COBBLESTONE_SLAB);
                b.set(ax, y + 1, cz, Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState());
                b.set(cx, y, bz, Blocks.MOSS_BLOCK);
                b.set(cx, y + 1, bz, Blocks.FERN);
                for (int[] c : new int[][]{{cx, cz}, {ax, cz}, {cx, bz}, {ax, bz}}) {
                    b.set(c[0], y + 6, c[1], Blocks.ROOTED_DIRT);
                    b.set(c[0], y + 5, c[1], Blocks.HANGING_ROOTS);
                }
            }
        }
    }

    /** A cold sconce on some of the piers between the pods. */
    private void sconces(int y) {
        for (Direction side : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST}) {
            Direction along = side.getClockWise();
            Direction in = side.getOpposite();
            for (int t : new int[]{-2, 2}) {
                int x = side.getStepX() * (R - 2) + along.getStepX() * t;
                int z = side.getStepZ() * (R - 2) + along.getStepZ() * t;
                if (b.chance(x, y + 3, z, 2)) {
                    fit.put("sconce_cold", x, y + 3, z, in);
                }
            }
        }
    }
}
