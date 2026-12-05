package com.cybersicilian.exile.rules;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * How a room looks, as someone with an eye for it judges (docs/houses.md, The Realtor): a {@link Grade}, what does the
 * room most credit and what lets it down. {@link RoomScore#looks()}, the count of what decorates a room, is only the
 * guide: it caps how high a judge may go, stands in when there is no judge, and takes an assessment down with it when
 * the decoration is taken away.
 */
public final class Aesthetics {
    private Aesthetics() {}

    /** How far above the counted grade a judge may go: a plain, well-made room can be handsome, never splendid. */
    public static final int HEADROOM = 3;

    /** A room's grade and the points it adds to the room's score. */
    public enum Grade {
        BARE(0), PLAIN(3), PLEASANT(6), HANDSOME(10), BEAUTIFUL(15), SPLENDID(20);

        private final double points;

        Grade(double points) { this.points = points; }

        public double points() { return points; }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Grade> byId(String id) { return Arrays.stream(values()).filter(g -> g.id().equals(id)).findFirst(); }
    }

    /** What a verdict praises or faults. */
    public enum Aspect {
        WALLS, LIGHT, DECORATION, FURNITURE, SPACE, COLOUR, TIDINESS, NONE;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Aspect> byId(String id) { return Arrays.stream(values()).filter(a -> a.id().equals(id)).findFirst(); }
    }

    public record Verdict(Grade grade, Aspect praise, Aspect fault) {}

    /** The grade a room's decoration alone comes to: the best whose points it reaches. */
    public static Grade counted(double looks) {
        Grade best = Grade.BARE;
        for (Grade g : Grade.values()) if (looks >= g.points()) best = g;
        return best;
    }

    /** The grades a judge may give a room with this much decoration. */
    public static Set<Grade> allowed(double looks) {
        int top = counted(looks).ordinal() + HEADROOM;
        return Arrays.stream(Grade.values()).filter(g -> g.ordinal() <= top).collect(Collectors.toUnmodifiableSet());
    }

    /** What an assessment is worth now: less in proportion once what decorated the room is taken away. */
    public static double worth(Grade grade, double looksThen, double looksNow) {
        return grade.points() * (looksThen <= 0 ? 1 : Math.min(1, Math.max(0, looksNow) / looksThen));
    }

    /** The verdict without a judge: the counted grade, the room's strongest side and its weakest. */
    public static Verdict byRule(RoomScore room) {
        record Side(Aspect aspect, double share) {}
        List<Side> sides = List.of(
                new Side(Aspect.TIDINESS, room.litter() > 0 ? 0 : 0.6),
                new Side(Aspect.WALLS, (room.finish() - RoomScore.BARE_FINISH) / (1 - RoomScore.BARE_FINISH) * 0.8),
                new Side(Aspect.LIGHT, (room.light() - 0.6) / 0.4 * 0.9),
                new Side(Aspect.DECORATION, Math.min(1, room.looks() / Grade.BEAUTIFUL.points())),
                new Side(Aspect.SPACE, (room.size() - 0.5) / 0.75),
                new Side(Aspect.FURNITURE, Math.min(1, room.furnishing() / 30)));
        Side best = sides.get(0), worst = sides.get(0);
        for (Side s : sides) {
            if (s.share() > best.share()) best = s;
            if (s.share() < worst.share()) worst = s;
        }
        Grade grade = counted(room.looks());
        return new Verdict(grade, best.share() < 0.5 ? Aspect.NONE : best.aspect(),
                worst.share() >= 0.75 || worst.aspect() == best.aspect() ? Aspect.NONE : worst.aspect());
    }
}
