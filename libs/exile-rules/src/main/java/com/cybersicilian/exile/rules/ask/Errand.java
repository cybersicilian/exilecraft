package com.cybersicilian.exile.rules.ask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A townsperson's everyday errand (#2279), adapted from Millénaire's quest steps (with Kinniken's permission, #2495):
 * a step binds a role (the giver, or someone in a nearby town), stands for a time, wants goods, pays and moves regard
 * when met and costs regard when a promise lapses, and sets or needs tags on the player. Here a step is a data
 * {@link Template} filled from something true in the sim, a town's {@link Shortage}, and compiled into an {@link Ask}
 * (DELIVERY or ERRAND) the board and the giver's mark read like every other ask. Rewards are coin from the giver's own
 * purse, never made from nothing; regard is the bounded rule's ({@code regard.Regard}). Pure: no Minecraft types.
 *
 * @param ask      what the board shows: the good wanted, how many, until when
 * @param from     ERRAND only: the nearby town that has the good to spare (where the player is sent); else null
 * @param pay      copper the giver pays on hand-in, already within their purse
 * @param regard   regard the giver gains for the player on hand-in
 * @param penalty  regard lost when a promised errand lapses
 * @param onDone   player tags set when it is met
 * @param onFailed player tags set when a promise lapses
 */
public record Errand(Ask ask, UUID from, long pay, int regard, int penalty, List<String> onDone, List<String> onFailed) {
    public Errand {
        onDone = List.copyOf(onDone);
        onFailed = List.copyOf(onFailed);
    }

    /** Who a template's step is with: the giver's own town, or a nearby town with the good to spare. */
    public enum Binding { GIVER, NEARBY_TOWN }

    /**
     * One errand form, as data.
     *
     * @param kind      {@link Ask.Kind#DELIVERY} (bring it to the giver) or {@link Ask.Kind#ERRAND} (fetch it from a
     *                  nearby town); any other kind is refused
     * @param days      how long it stands from posting
     * @param daysOfUse how much is wanted: this many days of the town's use of the good (at least one unit)
     * @param below     posted only while the town's last day met less than this share of the good (0..1)
     * @param minRegard the giver offers it only to a player they regard at least this much
     * @param payShare  pay as a share of the goods' worth at today's price
     * @param requires  player tags the player must hold
     * @param forbids   player tags the player must not hold
     */
    public record Template(String id, Ask.Kind kind, Binding to, int days, double daysOfUse, double below, int minRegard,
                           double payShare, int regard, int penalty, List<String> requires, List<String> forbids,
                           List<String> onDone, List<String> onFailed) {
        public Template {
            if (kind != Ask.Kind.DELIVERY && kind != Ask.Kind.ERRAND) throw new IllegalArgumentException("errand kind " + kind);
            if (days < 1) throw new IllegalArgumentException("errand days " + days);
            requires = List.copyOf(requires);
            forbids = List.copyOf(forbids);
            onDone = List.copyOf(onDone);
            onFailed = List.copyOf(onFailed);
        }

        /** Whether a player with these tags and this regard from the giver may be offered it. */
        public boolean open(Set<String> tags, int regardOfGiver) {
            return regardOfGiver >= minRegard && tags.containsAll(requires) && forbids.stream().noneMatch(tags::contains);
        }
    }

    /** A good a town ran short of: the share its last day met, its daily use and today's unit price in copper. */
    public record Shortage(String good, double met, double perDay, long unitCopper) {
    }

    /** The shortages worth asking about, worst first: met below {@code below}, used at all, priced. */
    public static List<Shortage> worst(List<Shortage> all, double below) {
        List<Shortage> out = new ArrayList<>();
        for (Shortage s : all) if (s.met() < below && s.perDay() > 0 && s.unitCopper() > 0) out.add(s);
        out.sort(Comparator.comparingDouble(Shortage::met).thenComparing(Shortage::good));
        return out;
    }

    /** The day a step posted on or before {@code today} went up: errands keep one id through their whole stand. */
    public static long posted(long today, int days) {
        return today - Math.floorMod(today, days);
    }

    /** Units a template wants of a shortage: its days of the town's use, at least one. */
    public static int units(Template t, Shortage s) {
        return Math.max(1, (int) Math.ceil(t.daysOfUse() * s.perDay()));
    }

    /** Pay for goods worth {@code worth}: the template's share, never more than the giver holds. */
    public static long pay(long worth, double share, long purse) {
        return Math.max(0, Math.min(Math.round(worth * share), purse));
    }

    /**
     * The errand a giver asks from a template and a shortage, or empty when the template won't fit: an ERRAND with no
     * nearby town to send the player to, or a template not open to them. {@code purse} is the giver's coin now.
     */
    public static Optional<Errand> compile(Template t, Shortage s, UUID giver, UUID town, UUID from, long purse,
                                           long today, Set<String> tags, int regardOfGiver) {
        if (!t.open(tags, regardOfGiver) || (t.to() == Binding.NEARBY_TOWN) != (from != null)) return Optional.empty();
        int units = units(t, s);
        long start = posted(today, t.days());
        String id = t.id() + ":" + s.good() + ":" + giver + ":" + start;
        Ask ask = new Ask(t.kind(), id, giver, town, s.good(), units, 0, start + t.days() - 1);
        return Optional.of(new Errand(ask, from, pay(units * s.unitCopper(), t.payShare(), purse), t.regard(),
                t.penalty(), t.onDone(), t.onFailed()));
    }

    /** Which shortage a giver asks about: spread over the worst few by the giver, so neighbours ask different things. */
    public static Optional<Shortage> pick(List<Shortage> worst, UUID giver, long posted, int spread) {
        if (worst.isEmpty()) return Optional.empty();
        int n = Math.min(spread, worst.size());
        return Optional.of(worst.get(Math.floorMod(giver.hashCode() * 31 + Long.hashCode(posted), n)));
    }
}
