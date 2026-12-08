package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.Grading;

/**
 * The ground round the Wake Hall, graded to the land (Ian, 2026-12-02). The hall and its library take the height of
 * the one column at the centre, so on a knoll their rubble foundation stood as a sheer pillar, and in a hillside their
 * plots were cut sheer, 24 blocks up. {@link Earthworks} banks the land up or cuts it back on a slope of a block for
 * each block out, up to {@link #REACH}, and the plots are opened to the sky where land stood over their clearing.
 */
final class WakeGround {
    /** How far out the grading may run from the footing: well inside the chunks the Foundry's build loads. */
    static final int REACH = 24;
    /** Earth heaped over the labyrinth's roof when the Foundry is buried: grass on three of the land's soil. */
    private static final int COVER = 4;
    private static final int WEST = -WakeHall.R - 3;
    private static final int NORTH = -WakeHall.R - 3;
    static final int SOUTH = WakeLibrary.SOUTH + WakeLibrary.APRON;

    private WakeGround() {
    }

    /** Grades the land round the hall and its library, whose floor is at {@code y}. */
    static void grade(FoundryBuilder b, int y) {
        Earthworks.grade(b, WEST - REACH, NORTH - REACH, WakeLodge.EAST + 3 + REACH, SOUTH + REACH,
                (x, z) -> founded(x, z) ? y : Grading.NONE, REACH);
        for (int x = WEST; x <= WakeLodge.EAST + 3; x++) {
            for (int z = NORTH; z <= SOUTH; z++) {
                if (founded(x, z)) {
                    Earthworks.clear(b, x, z, y + WakeHall.CLEARED + 1); // land standing over the plot's clearing
                }
            }
        }
    }

    /**
     * Heaps the Foundry into a hill where the land lies far under the hall, whose floor is at {@code y} (a superflat
     * world, #1889): the bank the hall's grading starts, run out until it meets the land at {@code ground}, over the
     * Archive's shell and the labyrinth's roof; then the labyrinth's stone block, whose top is {@code mazeTop}, roofed
     * in earth and banked down to the land on every side. On a noise world the land is near and this never runs.
     * It writes past the chunks {@code FoundryWorld} loads ahead; a flat world's chunks generate at once.
     */
    static void bury(FoundryBuilder b, int y, int mazeTop, int ground) {
        int reach = y - ground + 1;
        Earthworks.grade(b, WEST - reach, NORTH - reach, WakeLodge.EAST + 3 + reach, SOUTH + reach,
                (x, z) -> founded(x, z) ? y : Grading.NONE, reach);
        int span = FoundryLabyrinth.SPAN;
        int cap = mazeTop + COVER;
        int high = cap;
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                if (founded(x, z)) {
                    continue;
                }
                Earthworks.found(b, x, z, cap + 1); // earth over the roof where the hall's bank left it bare
                if (Math.max(Math.abs(x), Math.abs(z)) == span) {
                    high = Math.max(high, Earthworks.bed(b.level(), x, z));
                }
            }
        }
        int out = high - ground + 1;
        Earthworks.grade(b, -span - out, -span - out, span + out, span + out,
                (x, z) -> founded(x, z) ? y
                        : Math.max(Math.abs(x), Math.abs(z)) <= span ? Earthworks.bed(b.level(), x, z) : Grading.NONE,
                out);
    }

    /** Whether the hall, its library or its lodge stands on (x, z): their plots, with the aprons and banked earth. */
    static boolean founded(int x, int z) {
        boolean hall = Math.abs(x) <= -WEST && z >= NORTH && z <= -NORTH;
        boolean library = Math.abs(x) <= WakeLibrary.HALF + 3 && z >= WakeLibrary.NORTH && z <= SOUTH;
        return hall || library || WakeLodge.founded(x, z);
    }
}
