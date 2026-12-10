package com.cybersicilian.exile.rules.defence;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Command Post's prep list and weak points layer (docs/plans/command-post-rts.md §3 and phase 5, #1908): what the
 * raiders read, turned into what the town still lacks. Each role has one answer a town builds ({@link Answer}); the
 * walls' answers are read off the eight {@link Front}s the muster reads, the rest from counts the post takes. Lines come
 * ranked: what is open on the side the next wave strikes, then turrets with nothing to fire, then what is open
 * elsewhere, then repairs, guards and the rally point; answers already met come last, ticked. No Minecraft types.
 */
public final class Readiness {
    /** A role pulls this hard toward a stretch ({@link WeakPoints#pull}) or more: the layer marks it open to that role. */
    public static final double OPEN = 0.75;
    /** A count nothing has read yet. */
    public static final int UNREAD = -1;

    private Readiness() {
    }

    /** What a town builds against a role (docs/invasions-and-defense.md, the answers table). */
    public enum Answer {
        /** Turrets covering the stretch: the line (fighters, archers, shields) and fliers. */
        GUNS,
        /** Stone a breacher can't break. */
        HARD_WALL,
        /** A lip at the wall's top (barbed coping): climbers. */
        LIP,
        /** Three blocks of tough footing, or a listening drum: sappers. */
        FOOTING,
        /** Stores kept in strongboxes: thieves. */
        STRONGBOX,
        /** Roofs that don't burn: fire-throwers. */
        STONE_ROOF,
        /** A sea wall or a harbour boom: landers. Counted as the landing points still open on the shore. */
        SEA_WALL,
        /** A built floor: erupters. Counted as the bare ground an eruption can come up through. */
        FLOOR,
        /** A sortie or counter-fire: bombards. Counted as the sides whose stand-off no gun reaches. */
        SORTIE;

        /** Whether this answer is read off the eight stretches. */
        public boolean onWall() {
            return this == GUNS || this == HARD_WALL || this == LIP || this == FOOTING;
        }
    }

    /** The answer to {@code role}. */
    public static Answer answer(RaidRole role) {
        return switch (role) {
            case FIGHTER, RANGED, SHIELD, FLIER -> Answer.GUNS;
            case BREACHER -> Answer.HARD_WALL;
            case CLIMBER -> Answer.LIP;
            case SAPPER -> Answer.FOOTING;
            case THIEF -> Answer.STRONGBOX;
            case ARSONIST -> Answer.STONE_ROOF;
            case LANDER -> Answer.SEA_WALL;
            case ERUPTER -> Answer.FLOOR;
            case BOMBARD -> Answer.SORTIE;
        };
    }

    /** Whether stretch {@code f} lacks wall answer {@code a} (an answer off the wall is never lacking here). */
    public static boolean lacks(Answer a, Front f) {
        return switch (a) {
            case GUNS -> f.guns() == 0;
            case HARD_WALL -> f.walled() && !f.hard();
            case LIP -> f.walled() && !f.lip();
            case FOOTING -> f.walled() && !f.sapperAnswered();
            default -> false;
        };
    }

    /** The roles among {@code roles} that pull toward {@code f} at least {@link #OPEN}, in the order given. */
    public static List<RaidRole> open(Front f, Collection<RaidRole> roles) {
        List<RaidRole> out = new ArrayList<>();
        for (RaidRole r : roles) if (WeakPoints.pull(r, f) >= OPEN) out.add(r);
        return out;
    }

    /**
     * What the post knows of a town.
     *
     * @param fronts       the eight stretches, side 0 at the herald's side (any other count is unread)
     * @param side         the stretch the next wave strikes, or -1 when none is coming
     * @param named        the roles the herald named; empty before a herald, when every wall answer is listed
     * @param openStores   stores holding something outside a strongbox, or {@link #UNREAD}
     * @param burningRoofs roof blocks that burn, or {@link #UNREAD}
     * @param landings     landing points open on the shore (no harbour boom closes them), or {@link #UNREAD}
     * @param bareGround   columns of bare ground an erupter can burst up through, or {@link #UNREAD}
     * @param outranged    sides whose bombard stand-off no gun reaches, or {@link #UNREAD}
     * @param dryTurrets   turrets with nothing to fire
     * @param repairs      gaps waiting for a mender
     * @param guards       units on guard
     * @param guardsWanted guards the town's books want on watch
     * @param rally        whether the rally point is set
     */
    public record Town(List<Front> fronts, int side, Set<RaidRole> named, int openStores, int burningRoofs,
                       int landings, int bareGround, int outranged,
                       int dryTurrets, int repairs, int guards, int guardsWanted, boolean rally) {
        public Town {
            fronts = List.copyOf(fronts);
            named = named.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(named));
        }

        /** A town whose shore, ground and stand-offs nothing has read. */
        public Town(List<Front> fronts, int side, Set<RaidRole> named, int openStores, int burningRoofs,
                    int dryTurrets, int repairs, int guards, int guardsWanted, boolean rally) {
            this(fronts, side, named, openStores, burningRoofs, UNREAD, UNREAD, UNREAD, dryTurrets, repairs, guards,
                    guardsWanted, rally);
        }
    }

    /** What a line is about. */
    public enum Need { ANSWER, DRY_TURRETS, REPAIRS, GUARDS, POSTS, RALLY }

    /**
     * One line of the prep list.
     *
     * @param answer  the answer lacking ({@link Need#ANSWER} only)
     * @param roles   the roles it answers, in {@link RaidRole} order ({@link Need#ANSWER} only)
     * @param count   how many lack it (stretches, stores, roofs, turrets, gaps, guards short), or {@link #UNREAD}
     * @param stretch the stretch to look at, or -1
     * @param met     the answer is already there: shown ticked, last
     */
    public record Line(Need need, Answer answer, List<RaidRole> roles, int count, int stretch, boolean met) {
        public Line {
            roles = List.copyOf(roles);
        }
    }

    /** The prep list for {@code t}, ranked (see the class comment). */
    public static List<Line> lines(Town t) {
        return lines(t, 0);
    }

    /** The prep list for {@code t} with {@code unmannedPosts} guard posts (#1923) standing empty, ranked. */
    public static List<Line> lines(Town t, int unmannedPosts) {
        List<Line> out = new ArrayList<>();
        Map<Answer, List<RaidRole>> wanted = new EnumMap<>(Answer.class);
        for (RaidRole r : RaidRole.values()) {
            Answer a = answer(r);
            if (t.named().isEmpty() ? a.onWall() : t.named().contains(r)) wanted.computeIfAbsent(a, k -> new ArrayList<>()).add(r);
        }
        boolean read = t.fronts().size() == Approach.SIDES;
        wanted.forEach((a, roles) -> {
            int count = switch (a) {
                case GUNS, HARD_WALL, LIP, FOOTING -> read ? lacking(a, t.fronts()) : UNREAD;
                case STRONGBOX -> t.openStores();
                case STONE_ROOF -> t.burningRoofs();
                case SEA_WALL -> t.landings();
                case FLOOR -> t.bareGround();
                case SORTIE -> t.outranged();
            };
            int stretch = a.onWall() && read ? worst(a, roles, t.fronts(), t.side()) : -1;
            out.add(new Line(Need.ANSWER, a, roles, count, stretch, count == 0));
        });
        if (t.dryTurrets() > 0) out.add(new Line(Need.DRY_TURRETS, null, List.of(), t.dryTurrets(), -1, false));
        if (t.repairs() > 0) out.add(new Line(Need.REPAIRS, null, List.of(), t.repairs(), -1, false));
        if (t.guards() < t.guardsWanted()) out.add(new Line(Need.GUARDS, null, List.of(), t.guardsWanted() - t.guards(), -1, false));
        if (unmannedPosts > 0) out.add(new Line(Need.POSTS, null, List.of(), unmannedPosts, -1, false));
        if (!t.rally()) out.add(new Line(Need.RALLY, null, List.of(), 1, -1, false));
        out.sort(Comparator.comparingInt((Line l) -> tier(l, t.side())).thenComparingInt(l -> -l.count()));
        return List.copyOf(out);
    }

    /** How many of the stretches lack wall answer {@code a}. */
    public static int lacking(Answer a, List<Front> fronts) {
        int n = 0;
        for (Front f : fronts) if (lacks(a, f)) n++;
        return n;
    }

    /**
     * The stretch to look at for {@code a}: the strike side if it lacks it, else the lacking stretch its roles pull
     * hardest toward (the first of equals), else -1.
     */
    static int worst(Answer a, List<RaidRole> roles, List<Front> fronts, int side) {
        if (side >= 0 && side < fronts.size() && lacks(a, fronts.get(side))) return side;
        int best = -1;
        double most = -1;
        for (int i = 0; i < fronts.size(); i++) {
            if (!lacks(a, fronts.get(i))) continue;
            double p = 0;
            for (RaidRole r : roles) p = Math.max(p, WeakPoints.pull(r, fronts.get(i)));
            if (p > most) {
                best = i;
                most = p;
            }
        }
        return best;
    }

    /** A line's rank, lowest first. */
    private static int tier(Line l, int side) {
        if (l.met()) return 6;
        return switch (l.need()) {
            case ANSWER -> side >= 0 && l.stretch() == side ? 0 : 2;
            case DRY_TURRETS -> 1;
            case REPAIRS -> 3;
            case GUARDS, POSTS -> 4;
            case RALLY -> 5;
        };
    }
}
