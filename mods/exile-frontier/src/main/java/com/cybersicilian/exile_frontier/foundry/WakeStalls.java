package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.foundry.WakeLibrary.Spot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The library's insides ({@link WakeLibrary}), an old reading room: presses of bookcases stand out from both side
 * walls and make three stalls a side, two deep, off an open aisle with a worn runner. Four stalls hold a nook each,
 * dealt by the world's seed (a writing desk, a reading seat, charts, relics); of the two under the loft one is the
 * card drawers and the other never got shelved. A ladder goes up the last west press to a loft over the door, with a
 * desk under the gable window. Cases are gapped, webbed or curious by their place, so no two run alike.
 */
final class WakeStalls {
    private static final int FIRST = WakeLibrary.HALLS_OWN + 1; // the north row of the first stall
    private static final int STALL = 3;  // two rows and a press
    private static final int STALLS = 3;
    private static final int LAST = WakeLibrary.SOUTH - 1;
    private static final int WALL = WakeLibrary.HALF - 1; // the wall cases' column
    private static final int[] SHELVES = {2, 4}; // the piles' heights over the floor
    private static final int LOFT = 5; // the loft's floor, over the library's
    private static final int LOFT_EDGE = FIRST + 2 * STALL - 1; // the last press, whose end posts carry the loft
    private static final int LADDER_X = -3;

    private enum Nook { WRITING, READING, CHARTS, RELICS }

    private final FoundryBuilder b;
    private final WakeFittings fit;
    private final int unshelved; // the side (-1 or 1) of the stall whose books were never put up

    WakeStalls(FoundryBuilder b) {
        this.b = b;
        this.fit = new WakeFittings(b);
        this.unshelved = b.chance(0, 1, LAST, 2) ? -1 : 1;
    }

    /** Every place a pile can stand, stall by stall from the hall's door, then the loft. */
    static List<Spot> spots(int y) {
        List<Spot> out = new ArrayList<>();
        for (int k = 0; k < STALLS; k++) {
            int z = FIRST + k * STALL;
            for (int side : new int[]{-1, 1}) {
                for (int shelf : SHELVES) {
                    out.add(spot(side * WALL, y + shelf, z, in(side)));
                    if (k < STALLS - 1) {
                        out.add(spot(side * WALL, y + shelf, z + 1, in(side)));
                        out.add(spot(side * 4, y + shelf, z + 2, shelf == 2 ? Direction.NORTH : Direction.SOUTH));
                    } else {
                        for (int x = 4; x >= 2; x--) {
                            out.add(spot(side * x, y + shelf, LAST, Direction.NORTH));
                        }
                    }
                    if (k == 0) {
                        out.add(spot(side * 3, y + shelf, z + 2, shelf == 2 ? Direction.SOUTH : Direction.NORTH));
                    }
                }
            }
        }
        for (int z = LOFT_EDGE + 1; z <= LAST; z++) {
            out.add(spot(-4, y + LOFT + 1, z, Direction.EAST));
            out.add(spot(4, y + LOFT + 1, z, Direction.WEST));
        }
        return out;
    }

    private static Spot spot(int x, int y, int z, Direction facing) {
        return new Spot(new BlockPos(x, y, z), facing);
    }

    /** From a side's wall into the room. */
    private static Direction in(int side) {
        return side < 0 ? Direction.EAST : Direction.WEST;
    }

    /** Everything but the books and the cases they stand in ({@link #seat}). */
    void build(int y) {
        solidCases(y);
        truss(y);
        runner(y);
        List<Nook> nooks = new ArrayList<>(Arrays.asList(Nook.values()));
        Collections.shuffle(nooks, new Random(FoundryBuilder.labyrinthSeed(b.level().getSeed())));
        for (int i = 0; i < nooks.size(); i++) {
            nook(nooks.get(i), y + 1, i % 2 == 0 ? -1 : 1, FIRST + i / 2 * STALL);
        }
        underLoft(y + 1);
        loft(y);
        for (int side : new int[]{-1, 1}) {
            for (int z = FIRST; z < LOFT_EDGE; z++) {
                if (b.chance(side * WALL, y + 5, z, 5)) {
                    b.set(side * WALL, y + 5, z, Blocks.COBWEB);
                }
            }
        }
    }

    /** The case under (and, at the lower shelf, over) one place, and what stands there when no books do. */
    void seat(int y, Spot spot, boolean books) {
        int x = spot.at().getX();
        int py = spot.at().getY();
        int z = spot.at().getZ();
        if (py > y + LOFT) { // the loft's books stand on its floor
            if (!books && b.chance(x, py, z, 2)) {
                fit.oddment(x, py, z);
            }
        } else if (py == y + SHELVES[0]) {
            bookcase(x, y + 1, z);
            if (b.chance(x, y + 3, z, 3)) {
                bookcase(x, y + 3, z);
            } else {
                b.set(x, y + 3, z, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            if (!books && b.chance(x, py, z, 2)) {
                fit.oddment(x, py, z);
            } else if (!books) {
                bookcase(x, py, z);
            }
        } else if (!books && b.chance(x, py, z, 2)) {
            fit.oddment(x, py, z);
        }
    }

    /** One bookcase: mostly read from, some emptied, a few with curios; the unshelved stall's are mostly emptied. */
    private void bookcase(int x, int y, int z) {
        boolean bare = z > LOFT_EDGE && Integer.signum(x) == unshelved;
        int roll = b.roll(x, y + 9, z, 8);
        fit.put(roll == 0 ? "case_curious" : roll <= (bare ? 5 : 2) ? "case_emptied" : "case_read", x, y, z);
    }

    /** The cases no pile shows in: the presses' wall ends and the south corners, and the posts that carry the loft. */
    private void solidCases(int y) {
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{FIRST + 2, LOFT_EDGE, LAST}) {
                for (int dy = 1; dy <= 3; dy++) {
                    bookcase(side * WALL, y + dy, z);
                }
                if (z < LOFT_EDGE) {
                    fit.looseBooks(side * WALL, y + 4, z);
                }
            }
            for (int dy = 1; dy < LOFT; dy++) {
                b.set(side * 3, y + dy, LOFT_EDGE, Blocks.STRIPPED_DARK_OAK_LOG);
            }
        }
        for (int dy = 1; dy <= LOFT; dy++) {
            b.set(LADDER_X, y + dy, LOFT_EDGE - 1,
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
    }

    /** One truss over the first presses: a tie beam, a king post to the ridge, and a lantern either side of it. */
    private void truss(int y) {
        int z = FIRST + 2;
        for (int x = -4; x <= 4; x++) {
            b.set(x, y + 6, z, log(Direction.Axis.X));
        }
        for (int dy = 7; dy <= 10; dy++) {
            b.set(0, y + dy, z, log(Direction.Axis.Y));
        }
        FoundryDecor.chainDown(b, -2, y + 6, z, 1, Blocks.LANTERN);
        FoundryDecor.chainDown(b, 2, y + 6, z, 1, Blocks.LANTERN);
    }

    private static BlockState log(Direction.Axis axis) {
        return Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** A runner down the aisle, worn through in places. */
    private void runner(int y) {
        for (int x = -1; x <= 1; x++) {
            for (int z = FIRST; z <= LAST; z++) {
                if (!b.chance(x, y + 1, z, 5)) {
                    b.set(x, y + 1, z, x == 0 ? Blocks.RED_CARPET : Blocks.BROWN_CARPET);
                }
            }
        }
    }

    /** A stall's nook, from its north row: two pieces against the wall cases and one by the aisle, clear to walk. */
    private void nook(Nook nook, int y, int side, int z) {
        int back = side * 4;
        Direction in = in(side);
        switch (nook) {
            case WRITING -> {
                fit.put("desk", back, y, z, in);
                fit.put("ink", back, y + 1, z, in);
                fit.put("chair", side * 3, y, z, in.getOpposite());
                fit.looseBooks(back, y, z + 1);
            }
            case READING -> {
                fit.put("couch", back, y, z, in);
                fit.put("side_table", back, y, z + 1);
                b.set(back, y + 1, z + 1, FoundryBuilder.candles(3));
                b.set(side * 3, y, z, Blocks.RED_CARPET);
            }
            case CHARTS -> {
                fit.put("side_table", back, y, z);
                fit.put("globe", back, y + 1, z, in);
                fit.put("drawers", back, y, z + 1, in);
                fit.looseBooks(back, y + 1, z + 1);
            }
            case RELICS -> {
                fit.put("pedestal", back, y, z);
                FoundryDecor.skull(b, back, y + 1, z);
                fit.put("pot", back, y, z + 1);
                FoundryDecor.candleCluster(b, side * 3, y, z);
            }
        }
    }

    /** Under the loft: the card drawers on one side, on the other the heap that never got shelved. */
    private void underLoft(int y) {
        int z = LOFT_EDGE + 1;
        fit.put("drawers", -unshelved * 4, y, z, in(-unshelved));
        FoundryDecor.candleCluster(b, -unshelved * 4, y + 1, z);
        fit.looseBooks(unshelved * 4, y, z);
        fit.looseBooks(unshelved * 3, y, z);
        FoundryDecor.chainDown(b, 0, y + LOFT - 1, z, 0, Blocks.LANTERN);
    }

    /** The loft over the door: a boarded floor on a beam, a rail with a gap for the ladder, and a desk at the window. */
    private void loft(int y) {
        int fy = y + LOFT;
        for (int x = -WALL; x <= WALL; x++) {
            b.set(x, fy, LOFT_EDGE, log(Direction.Axis.X));
            for (int z = LOFT_EDGE + 1; z <= LAST; z++) {
                b.set(x, fy, z, Blocks.DARK_OAK_PLANKS);
            }
        }
        fit.put("desk", 0, fy + 1, LAST, Direction.NORTH);
        fit.put("ink", 0, fy + 2, LAST, Direction.NORTH);
        fit.put("chair", 0, fy + 1, LAST - 1, Direction.SOUTH);
        fit.looseBooks(-1, fy + 1, LAST);
        FoundryDecor.candleCluster(b, 1, fy + 1, LAST);
        fit.looseBooks(2, fy + 1, LAST);
        FoundryDecor.chainDown(b, 0, y + 11, LAST - 1, 2, Blocks.LANTERN);
        for (int x = -4; x <= 4; x++) {
            if (x != LADDER_X) {
                b.set(x, fy + 1, LOFT_EDGE, Blocks.DARK_OAK_FENCE);
            }
        }
        for (int x = -4; x <= 4; x++) {
            if (x != LADDER_X) {
                fit.join(x, fy + 1, LOFT_EDGE);
            }
        }
    }
}
