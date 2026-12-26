package com.cybersicilian.exile.rules.ask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A townsperson's everyday errand (#2279), adapted from Millénaire's quest steps (with Kinniken's permission, #2495):
 * a step binds a role (the giver, or someone in a nearby town), stands for a time, wants something, pays and moves regard
 * when met and costs regard when a promise lapses, and sets or needs tags on the player. Here a step is a data
 * {@link Template} whose slot is filled from something true in the world, as Skyrim's radiant quests fill their aliases
 * (#2726): a town's {@link Shortage}, a pest that comes up where the town stands, or a {@link Place} near it (a raid
 * chief's camp, a delve the history left), compiled into an {@link Ask} (DELIVERY, ERRAND, HUNT or CLEAR) the board and
 * the giver's mark read like every other ask. An errand of {@link #LEAD_STARS} or more may carry a {@code lead}: a
 * pointer the giver passes on to a generated questline or place, so the everyday layer leads into the authored one. Every errand is rated in {@link Stars} from what it asks, and its stars pick the reward's step: pay and
 * regard grow with them, and from three stars the giver adds a gift of their own goods and their town warms to you.
 * Coin comes from the giver's own purse and gifts from goods the town holds, never made from nothing; regard is the
 * bounded rule's ({@code regard.Regard}). Pure: no Minecraft types.
 *
 * @param ask        what the board shows: what is wanted, how many, until when, and its stars
 * @param from       ERRAND: the nearby town that has the good to spare; a carry: the town it is carried to; else null
 * @param to         a carry only: the townsperson in {@code from} it is carried to (who takes it and pays); else null
 * @param pay        copper the giver pays on hand-in, already within their purse
 * @param regard     regard the giver gains for the player on hand-in
 * @param penalty    regard lost when a promised errand lapses
 * @param gift       copper's worth of the giver's own goods given on top (0 for none), found at hand-in
 * @param townRegard regard every other townsperson of the giver's town gains for the player on hand-in (0 for none)
 * @param lead       the id of what the giver points to on hand-in (a questline's lead, a delve), or null
 * @param onDone     player tags set when it is met
 * @param onFailed   player tags set when a promise lapses
 */
public record Errand(Ask ask, UUID from, UUID to, long pay, int regard, int penalty, long gift, int townRegard, String lead,
                     List<String> onDone, List<String> onFailed) {
    /** The fewest stars an errand needs to carry a lead to a questline. */
    public static final int LEAD_STARS = 4;

    public Errand {
        onDone = List.copyOf(onDone);
        onFailed = List.copyOf(onFailed);
    }

    /** The same errand with {@code n} come in so far. */
    public Errand withDone(int n) {
        return new Errand(ask.withDone(n), from, to, pay, regard, penalty, gift, townRegard, lead, onDone, onFailed);
    }

    /** The same errand pointing to {@code target}, when it has the stars for a lead; else unchanged. */
    public Errand withLead(String target) {
        return stars() < LEAD_STARS || target == null ? this
                : new Errand(ask, from, to, pay, regard, penalty, gift, townRegard, target, onDone, onFailed);
    }

    public int stars() {
        return ask.stars();
    }

    /** Who or where a template's step is with: the giver, a nearby town with the good to spare, or a place near the town. */
    public enum Binding { GIVER, NEARBY_TOWN, PLACE, PERSON }

    /**
     * A place a CLEAR errand sends the player to, filled from the world (#2726): its id (as the mod that knows it names
     * it, {@code lair:<uuid>} or {@code delve:<site>}), its kind, a name to say, and where it stands.
     */
    public record Place(String id, String kind, String name, String dimension, int x, int z) {
    }

    /**
     * One errand form, as data.
     *
     * @param kind      {@link Ask.Kind#DELIVERY} (bring it to the giver), {@link Ask.Kind#ERRAND} (fetch it from a
     *                  nearby town) or {@link Ask.Kind#HUNT} (clear a pest near the giver's town); any other is refused
     * @param days      how long it stands from posting
     * @param daysOfUse how much is wanted: this many days of the town's use of the good (at least one unit)
     * @param below     posted only while the town's last day met less than this share of the good (0..1)
     * @param minRegard the giver offers it only to a player they regard at least this much
     * @param payShare  pay as a share of the goods' worth at today's price
     * @param requires  player tags the player must hold
     * @param forbids   player tags the player must not hold
     * @param hunt      HUNT and CLEAR: how many heads and the bounty on each (a clear has one: the place's holder);
     *                  null for goods
     * @param months    calendar month ids ({@code calendar.Month#id}) in which the form is posted, as the town's own
     *                  season has them (docs/seasons.md N6, #2241: seed grain in Thaw, salt in Leaffall); empty: all year
     * @param goods     goods forms only: the goods it may ask for; empty: any the town is short of
     */
    public record Template(String id, Ask.Kind kind, Binding to, int days, double daysOfUse, double below, int minRegard,
                           double payShare, int regard, int penalty, List<String> requires, List<String> forbids,
                           List<String> onDone, List<String> onFailed, Hunt hunt, List<String> months,
                           List<String> goods) {
        /** A form posted all year for any good. */
        public Template(String id, Ask.Kind kind, Binding to, int days, double daysOfUse, double below, int minRegard,
                        double payShare, int regard, int penalty, List<String> requires, List<String> forbids,
                        List<String> onDone, List<String> onFailed, Hunt hunt) {
            this(id, kind, to, days, daysOfUse, below, minRegard, payShare, regard, penalty, requires, forbids, onDone,
                    onFailed, hunt, List.of(), List.of());
        }

        public Template {
            if (kind != Ask.Kind.DELIVERY && kind != Ask.Kind.ERRAND && kind != Ask.Kind.HUNT && kind != Ask.Kind.CLEAR) {
                throw new IllegalArgumentException("errand kind " + kind);
            }
            if (days < 1) throw new IllegalArgumentException("errand days " + days);
            boolean heads = kind == Ask.Kind.HUNT || kind == Ask.Kind.CLEAR;
            if (heads != (hunt != null)) throw new IllegalArgumentException("hunt and clear forms, and only they, have heads");
            if (kind == Ask.Kind.HUNT && to != Binding.GIVER) throw new IllegalArgumentException("a hunt is near the giver");
            if ((kind == Ask.Kind.CLEAR) != (to == Binding.PLACE)) throw new IllegalArgumentException("a clear, and only a clear, is at a place");
            if (to == Binding.PERSON && kind != Ask.Kind.DELIVERY) throw new IllegalArgumentException("a carry is a delivery");
            requires = List.copyOf(requires);
            forbids = List.copyOf(forbids);
            onDone = List.copyOf(onDone);
            onFailed = List.copyOf(onFailed);
            months = List.copyOf(months);
            goods = List.copyOf(goods);
            if (!goods.isEmpty() && (kind == Ask.Kind.HUNT || kind == Ask.Kind.CLEAR)) {
                throw new IllegalArgumentException("only goods forms name goods");
            }
        }

        /** Whether the form is posted in this month ({@code null}: the month is unknown, so only all-year forms). */
        public boolean inMonth(String month) {
            return months.isEmpty() || (month != null && months.contains(month));
        }

        /** The shortages this form may ask for, worst first: below its share, and among its goods when it names any. */
        public List<Shortage> lacking(List<Shortage> all) {
            List<Shortage> out = worst(all, below);
            if (!goods.isEmpty()) out.removeIf(s -> !goods.contains(s.good()));
            return out;
        }

        /** Whether a player with these tags and this regard from the giver may be offered it. */
        public boolean open(Set<String> tags, int regardOfGiver) {
            return regardOfGiver >= minRegard && tags.containsAll(requires) && forbids.stream().noneMatch(tags::contains);
        }
    }

    /** A hunt form's ask: {@code heads} of the pest killed near the town, {@code perHead} copper of bounty on each. */
    public record Hunt(int heads, long perHead) {
        public Hunt {
            if (heads < 1 || perHead < 0) throw new IllegalArgumentException("hunt " + heads + " x " + perHead);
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

    /** Pay for a job worth {@code worth}: times {@code share}, never more than the giver holds. */
    public static long pay(long worth, double share, long purse) {
        return Math.max(0, Math.min(Math.round(worth * share), purse));
    }

    /**
     * The goods errand a giver asks from a template and a shortage, or empty when the template won't fit: a hunt form, an
     * ERRAND with no nearby town to send the player to, or a template not open to them. {@code from} is the town to fetch
     * from and {@code travel} how far it is in blocks (0 for none); {@code purse} is the giver's coin now.
     */
    public static Optional<Errand> compile(Template t, Shortage s, UUID giver, UUID town, UUID from, double travel,
                                           long purse, long today, Set<String> tags, int regardOfGiver, Stars.Table stars) {
        if (t.kind() == Ask.Kind.HUNT || t.to() == Binding.PERSON || !t.open(tags, regardOfGiver)
                || (t.to() == Binding.NEARBY_TOWN) != (from != null)) {
            return Optional.empty();
        }
        int units = units(t, s);
        long worth = units * s.unitCopper();
        return Optional.of(make(t, s.good(), units, worth, Math.round(worth * t.payShare()), giver, town, from,
                from == null ? 0 : travel, purse, today, stars));
    }

    /**
     * The hunt a giver asks from a hunt form and a pest (an entity type's id) that comes up near their town, or empty
     * when the form isn't a hunt or isn't open to the player. The bounty is its heads at their price, times the form's pay.
     */
    public static Optional<Errand> compileHunt(Template t, String pest, UUID giver, UUID town, long purse, long today,
                                               Set<String> tags, int regardOfGiver, Stars.Table stars) {
        if (t.kind() != Ask.Kind.HUNT || !t.open(tags, regardOfGiver)) return Optional.empty();
        long worth = t.hunt().heads() * t.hunt().perHead();
        return Optional.of(make(t, pest, t.hunt().heads(), worth, Math.round(worth * t.payShare()), giver, town, null, 0,
                purse, today, stars));
    }

    /**
     * A carry (#2726): the giver sends their town's spare goods to a named townsperson in a nearby town that is short of
     * them ({@code s} is that town's shortage). The player is handed the goods, carries them, and hands them to
     * {@code toPerson}, who pays from their own purse ({@code purse}). Empty when the form isn't a carry or isn't open.
     */
    public static Optional<Errand> compileCarry(Template t, Shortage s, UUID giver, UUID town, UUID toTown, UUID toPerson,
                                                double travel, long purse, long today, Set<String> tags, int regardOfGiver,
                                                Stars.Table stars) {
        return compileCarry(t, s, giver, town, toTown, toPerson, travel, purse, today, tags, regardOfGiver, stars, units(t, s));
    }

    /** A measured shortage may be smaller or larger than the default days of use. Price exactly those units. */
    public static Optional<Errand> compileCarry(Template t, Shortage s, UUID giver, UUID town, UUID toTown, UUID toPerson,
                                                double travel, long purse, long today, Set<String> tags, int regardOfGiver,
                                                Stars.Table stars, int units) {
        if (t.to() != Binding.PERSON || toTown == null || toPerson == null || !t.open(tags, regardOfGiver)
                || units <= 0 || s.unitCopper() < 0 || s.unitCopper() > Long.MAX_VALUE / units) return Optional.empty();
        long worth = units * s.unitCopper();
        Errand e = make(t, s.good(), units, worth, Math.round(worth * t.payShare()), giver, town, toTown, travel, purse,
                today, stars);
        return Optional.of(new Errand(e.ask(), toTown, toPerson, e.pay(), e.regard(), e.penalty(), e.gift(), e.townRegard(),
                null, e.onDone(), e.onFailed()));
    }

    /**
     * The clear a giver asks of a place near their town (a raid chief's camp, a delve's heart), or empty when the form
     * isn't a clear or isn't open to the player. {@code travel} is how far the place is from the town in blocks.
     */
    public static Optional<Errand> compilePlace(Template t, Place place, UUID giver, UUID town, double travel, long purse,
                                                long today, Set<String> tags, int regardOfGiver, Stars.Table stars) {
        if (t.kind() != Ask.Kind.CLEAR || !t.open(tags, regardOfGiver)) return Optional.empty();
        long worth = t.hunt().heads() * t.hunt().perHead();
        return Optional.of(make(t, place.id(), 1, worth, Math.round(worth * t.payShare()), giver, town, null, travel,
                purse, today, stars));
    }

    /** Rates the errand, then pays by its step: coin within the purse, regard, a gift and the town's regard. */
    private static Errand make(Template t, String want, int units, long worth, long basePay, UUID giver, UUID town,
                               UUID from, double travel, long purse, long today, Stars.Table stars) {
        long start = posted(today, t.days());
        String id = t.id() + ":" + want + ":" + giver + ":" + start;
        int rated = stars.rate(new Stars.Effort(t.kind(), travel, worth, t.days()));
        Stars.Step step = stars.step(rated);
        Ask ask = new Ask(t.kind(), id, giver, town, want, units, 0, start + t.days() - 1, rated);
        long pay = pay(basePay, step.pay(), purse);
        long gift = Math.round(basePay * step.gift());
        return new Errand(ask, from, null, pay, (int) Math.round(t.regard() * step.regard()), t.penalty(), gift,
                step.townRegard(), null, t.onDone(), t.onFailed());
    }

    /**
     * Which shortage (or pest) a giver asks about: spread over the first few by the giver, so neighbours ask different
     * things, and turned over when the form posts again.
     */
    public static <T> Optional<T> pick(List<T> worst, UUID giver, long posted, int spread) {
        if (worst.isEmpty()) return Optional.empty();
        int n = Math.min(spread, worst.size());
        return Optional.of(worst.get(Math.floorMod(giver.hashCode() * 31 + Long.hashCode(posted), n)));
    }
}
