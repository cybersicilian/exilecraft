package com.cybersicilian.exile.rules.defence;

import java.util.List;

/**
 * Where a town's edge fails each role (docs/invasions-and-defense.md, the weak points): a pull from 0 (this stretch
 * answers the role) to 1 (wide open to it). A wave strikes where its roles pull hardest ({@link Approach}), a muster
 * brings more of a specialist the more open the town is to it ({@link Muster}), and the Command Post's weak points layer
 * is meant to draw the same numbers, so what the defenders see is what the raiders read.
 *
 * <p>Roles whose answer isn't on the wall (thieves: strongboxes; arsonists: roofs; landers: the shore; erupters:
 * floors; bombards: reach) pull {@link #UNREAD} everywhere until their answer is read, so they neither seek nor shun a
 * stretch. No Minecraft types.
 */
public final class WeakPoints {
    /** The pull of a role the walls don't answer, and of an empty reading. */
    public static final double UNREAD = 0.5;
    /** How much one covering gun weighs against those who must come into its reach. */
    public static final double PER_GUN = 0.5;
    /** How much one trap on the way in weighs against fighters, who must walk through it: half a gun (#1912). */
    public static final double PER_TRAP = 0.25;
    /** A specialist where there's no wall for it to work on: as open as any fighter's ground, no more. */
    static final double NOTHING_TO_WORK = 0.5;
    /** Fighters at a wall they can't pass, beside one they can. */
    static final double WALLED_FIGHTERS = 0.3;

    private WeakPoints() {
    }

    /** How hard {@code role} pulls toward stretch {@code f}, 0 to 1. */
    public static double pull(RaidRole role, Front f) {
        return switch (role) {
            // The body of the force goes where it can walk in, the fewest guns reach and the fewest traps lie (#1912).
            case FIGHTER -> (f.walled() ? WALLED_FIGHTERS : 1.0) * exposed(f) * snared(f);
            // Archers and fliers pass over walls; only guns hold them off.
            case RANGED, FLIER -> exposed(f);
            // Shields are raised where the guns are thick.
            case SHIELD -> 1 - exposed(f);
            case BREACHER -> !f.walled() ? NOTHING_TO_WORK : f.hard() ? 0 : 1;
            case CLIMBER -> !f.walled() ? NOTHING_TO_WORK : f.lip() ? 0 : 1;
            // A sapper shuns a stretch a listening drum hears: it would be met in its own tunnel (#1946).
            case SAPPER -> !f.walled() ? NOTHING_TO_WORK : f.heard() ? 0 : 1 - (double) f.footing() / Front.DEEP;
            case THIEF, ARSONIST, LANDER, ERUPTER, BOMBARD -> UNREAD;
        };
    }

    /** 1 with no gun on a stretch, falling as guns are added: 1 / (1 + {@link #PER_GUN} x guns). */
    static double exposed(Front f) {
        return 1 / (1 + PER_GUN * f.guns());
    }

    /** 1 with no trap before a stretch, falling as traps are laid: 1 / (1 + {@link #PER_TRAP} x traps). */
    static double snared(Front f) {
        return 1 / (1 + PER_TRAP * f.traps());
    }

    /**
     * How open the whole town is to {@code role}: its weakest stretch's pull (one lipless stretch lets climbers in),
     * {@link #UNREAD} when the edge wasn't read.
     */
    public static double openness(RaidRole role, List<Front> fronts) {
        if (fronts.isEmpty()) return UNREAD;
        double most = 0;
        for (Front f : fronts) most = Math.max(most, pull(role, f));
        return most;
    }

    /** The stretch {@code role} pulls hardest toward (the first of equals), or -1 for an unread edge. */
    public static int worst(RaidRole role, List<Front> fronts) {
        int best = -1;
        for (int i = 0; i < fronts.size(); i++) {
            if (best < 0 || pull(role, fronts.get(i)) > pull(role, fronts.get(best))) best = i;
        }
        return best;
    }
}
