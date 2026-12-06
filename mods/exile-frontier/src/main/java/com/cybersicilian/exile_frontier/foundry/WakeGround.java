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

    /** Whether the hall, its library or its lodge stands on (x, z): their plots, with the aprons and banked earth. */
    static boolean founded(int x, int z) {
        boolean hall = Math.abs(x) <= -WEST && z >= NORTH && z <= -NORTH;
        boolean library = Math.abs(x) <= WakeLibrary.HALF + 3 && z >= WakeLibrary.NORTH && z <= SOUTH;
        return hall || library || WakeLodge.founded(x, z);
    }
}
