package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_legends.folk.FolkRules.BlackMood;
import com.cybersicilian.exile_legends.folk.FolkRules.Thought;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The three breaks that come with a sign first (#1720): walking out, coming to blows, drinking the stores. A black
 * mood sets what {@link Looming looms}; they say so for a day; at a later dawn, if nothing headed it off, it happens,
 * at most one a town a day. Nobody dies of one and no block is touched. Pure Java over Commons' pure town types.
 */
public final class Breaks {
    /** The stores the drinker empties, and how much an hour goes. */
    public static final String DRINK = "drink";
    public static final double DRINK_AN_HOUR = 2;
    /** They never take the stores under this share of what there was when they sat down. */
    public static final double DRINK_LEFT = 0.5;
    /** Chance each guard on the watch steps in, at a fight or in an hour of drinking, and the most the watch makes of it. */
    public static final double GUARD_SEES = 0.15;
    public static final double WATCH_CAP = 0.6;
    /** Chance in an hour that each friend in a fair mood comes to sit with a drinker. */
    public static final double FRIEND_COMES = 0.08;
    /** Seconds a player sits with a drinker before it is company. */
    public static final int COMPANY_SECONDS = 30;
    /** Chance each of the loser's kin takes their side. */
    public static final double KIN_SIDES = 0.5;
    /** Seconds of fists when the fight is seen, what a blow takes, and the health blows never take anyone under. */
    public static final int ROUNDS = 8;
    public static final float BLOW = 2;
    public static final float SAFE_HEALTH = 20;
    /** A need at least this well met is no longer why they would go. */
    public static final double NEED_MET = 45;
    /** Days a letter stays on the Census Board. */
    public static final int LETTER_DAYS = 8;

    private Breaks() {}

    /** What can head a break off. */
    public enum How { TALK, GIFT, ROOM, NEED, MOOD, HIT, GUARD, FOOD, COMPANY }

    /**
     * What someone has half a mind to do, said for a day before they do it.
     *
     * @param other the rival they would fight, else null
     * @param need  the need that drives them ("food"...), "" when none is short
     * @param room  their liked room stood when they said it
     */
    public record Looming(BlackMood what, long signed, UUID other, String need, boolean room) {}

    /** A fight or a bout of drinking under way. */
    public static final class Breaking {
        public final BlackMood what;
        public final long since;
        /** Who they are fighting, else null. */
        public final UUID other;
        /** The stock a drinker leaves. */
        public final double floor;
        /** Seconds of fists seen so far, and of a player's company (neither is saved: a reload begins them again). */
        public int rounds, company;
        /** The last hour drunk through (world hours). */
        public long hour;

        public Breaking(BlackMood what, long since, UUID other, double floor, long hour) {
            this.what = what;
            this.since = since;
            this.other = other;
            this.floor = floor;
            this.hour = hour;
        }
    }

    /**
     * What the rules ask of the world: where someone could go (empty: nowhere, or they may not), who is kin, and who
     * shares a home (their beds in one house), which makes ties as shared work does.
     */
    public record Around(Function<Townsperson, Optional<UUID>> road, BiPredicate<UUID, UUID> kin,
                         BiPredicate<UUID, UUID> housemates) {
        public static final Around NOWHERE = new Around(p -> Optional.empty(), (a, b) -> false);

        public Around(Function<Townsperson, Optional<UUID>> road, BiPredicate<UUID, UUID> kin) {
            this(road, kin, (a, b) -> false);
        }
    }

    public enum Step { SIGN, BREAK, FOUGHT, HEADED_OFF }

    /**
     * One thing that happened: {@code other} is the town they left for, or whoever they fought; {@code how} is set for
     * HEADED_OFF, {@code why} for a walk out, {@code blows} for FOUGHT.
     */
    public record Event(UUID who, BlackMood what, Step step, How how, UUID other, Thought why, Blows blows) {
        static Event of(UUID who, BlackMood what, Step step, UUID other) {
            return new Event(who, what, step, null, other, null, null);
        }

        static Event off(UUID who, BlackMood what, How how, UUID other) {
            return new Event(who, what, Step.HEADED_OFF, how, other, null, null);
        }
    }

    /** How a fight came out; {@code sides} are the loser's kin who hold it against the winner. */
    public record Blows(UUID winner, UUID loser, List<UUID> sides) {}

    /** The word someone left when they went, posted on the Census Board. */
    public record Letter(UUID town, UUID who, String name, String toName, Thought why, long day) {
        public boolean posted(long today) {
            return today - day < LETTER_DAYS;
        }
    }

    // --- the sign ---

    /** Whether someone could come to this now; what they can't do turns into a quarrel or a sulk. */
    static boolean able(BlackMood what, Settlement s, Townsperson p, Folk f, Map<UUID, Folk> folk, Around around) {
        if (p.isChild(s.day)) return false;
        return switch (what) {
            case WALK_OUT -> s.population() >= 2 && around.road().apply(p).isPresent();
            case COME_TO_BLOWS -> rival(s, f, folk).isPresent();
            case DRINK -> tavern(s) && s.market.stock(DRINK) >= DRINK_AN_HOUR;
            default -> true;
        };
    }

    /** They say what they have half a mind to do. */
    static Looming sign(BlackMood what, Settlement s, Townsperson p, Folk f, Map<UUID, Folk> folk, long day) {
        double[] v = FolkRules.values(p.needs);
        int worst = worst(v);
        f.looming = new Looming(what, day,
                what == BlackMood.COME_TO_BLOWS ? rival(s, f, folk).map(o -> o.id).orElse(null) : null,
                v[worst] < NEED_MET ? FolkRules.NEEDS[worst] : "", likedRoom(s, f));
        return f.looming;
    }

    /**
     * Commons' clock would move its unhappiest on today. Someone Legends knows isn't moved: they say they have half a
     * mind to go, and walk out a day later unless headed off. True when Legends answers for them.
     */
    public static boolean clock(Settlement s, Townsperson p, Map<UUID, Folk> folk, Around around, long day) {
        Folk f = folk.get(p.id);
        if (f == null) return false;
        if (f.looming == null && f.breaking == null && able(BlackMood.WALK_OUT, s, p, f, folk, around)) {
            sign(BlackMood.WALK_OUT, s, p, f, folk, day);
        }
        return true;
    }

    // --- dawn ---

    /** Yesterday's breaks end, then one of those that loomed happens unless it was headed off. */
    static void dawn(Settlement s, List<Townsperson> here, Map<UUID, Folk> folk, Around around, long day, Random r,
                     List<Event> out) {
        for (Townsperson p : here) {
            Folk f = folk.get(p.id);
            if (f.breaking == null || f.breaking.since >= day) continue;
            if (f.breaking.what == BlackMood.COME_TO_BLOWS) unseenFight(s, f, folk, around, day, r, out);
            else if (p.needs.mood() >= lifted(f.breaking.what)) {
                out.add(Event.off(f.id, f.breaking.what, How.MOOD, null));
                f.breaking = null;
            }
        }
        List<Townsperson> due = new ArrayList<>(here.stream()
                .filter(p -> folk.get(p.id).looming != null && day > folk.get(p.id).looming.signed()).toList());
        due.sort(Comparator.comparingLong((Townsperson p) -> folk.get(p.id).looming.signed()).thenComparing(p -> p.id));
        boolean broke = false;
        for (Townsperson p : due) {
            Folk f = folk.get(p.id);
            Looming l = f.looming;
            Optional<How> off = eased(s, p, f, l);
            if (off.isPresent()) {
                f.looming = null;
                out.add(Event.off(f.id, l.what(), off.get(), l.other()));
                continue;
            }
            if (broke) continue; // one a town a day: they wait
            f.looming = null;
            if (!able(l.what(), s, p, f, folk, around)) {
                f.sulkUntil = day + 1;
                continue;
            }
            f.lastBlackDay = day;
            broke = true;
            switch (l.what()) {
                case WALK_OUT -> out.add(new Event(f.id, l.what(), Step.BREAK, null, around.road().apply(p).orElseThrow(),
                        why(f, p.needs, day), null));
                case COME_TO_BLOWS -> {
                    UUID other = rival(s, f, folk).orElseThrow().id;
                    f.breaking = new Breaking(l.what(), day, other, 0, 0);
                    out.add(Event.of(f.id, l.what(), Step.BREAK, other));
                }
                default -> {
                    f.breaking = new Breaking(l.what(), day, null, s.market.stock(DRINK) * DRINK_LEFT, day * 24);
                    out.add(Event.of(f.id, l.what(), Step.BREAK, null));
                }
            }
        }
    }

    /** What took the edge off before dawn: the mood lifted, the need was met, the room they like was built. */
    private static Optional<How> eased(Settlement s, Townsperson p, Folk f, Looming l) {
        if (p.needs.mood() >= lifted(l.what())) return Optional.of(How.MOOD);
        if (l.what() != BlackMood.WALK_OUT) return Optional.empty();
        if (!l.room() && likedRoom(s, f)) return Optional.of(How.ROOM);
        if (!l.need().isEmpty() && need(p.needs, l.need()) >= NEED_MET) return Optional.of(How.NEED);
        return Optional.empty();
    }

    /** The mood that ends it: Commons' own line for leaving, or for a black mood. */
    static double lifted(BlackMood what) {
        return what == BlackMood.WALK_OUT ? Mood.LEAVE_BELOW : Mood.STRIKE_BELOW;
    }

    /** A fight nobody was there to see comes out by itself, unless the watch saw it. */
    private static void unseenFight(Settlement s, Folk f, Map<UUID, Folk> folk, Around around, long day, Random r,
                                    List<Event> out) {
        Folk other = folk.get(f.breaking.other);
        f.breaking = null;
        if (other == null || s.person(other.id).isEmpty()) return;
        if (watchSteps(watch(s, f.id, other.id), r)) {
            out.add(Event.off(f.id, BlackMood.COME_TO_BLOWS, How.GUARD, other.id));
            return;
        }
        boolean wins = r.nextBoolean();
        Blows b = blows(wins ? f : other, wins ? other : f, inTown(s, folk), around.kin(), day, r);
        out.add(new Event(f.id, BlackMood.COME_TO_BLOWS, Step.FOUGHT, null, other.id, null, b));
    }

    // --- heading off ---

    /** Whether this can stop that: before it starts, or (a hit between two fighting) only once it has. */
    static boolean stops(BlackMood what, boolean started, How how) {
        if (how == How.MOOD) return true;
        return switch (what) {
            case WALK_OUT -> how == How.TALK || how == How.GIFT || how == How.ROOM || how == How.NEED;
            case COME_TO_BLOWS -> how == How.TALK || how == How.GUARD || started && how == How.HIT;
            case DRINK -> how == How.TALK || how == How.FOOD || how == How.COMPANY || how == How.GUARD;
            default -> false;
        };
    }

    /**
     * Stops what looms over someone, or what they are in the middle of. A player who talked, fed or sat with them is
     * remembered for it.
     *
     * @param by the player who did it, or null (a guard, a friend)
     * @return what was stopped, empty when {@code how} doesn't stop it (or there was nothing to stop)
     */
    public static Optional<BlackMood> headOff(Folk f, How how, UUID by, String byName, long day) {
        BlackMood what = f.breaking != null ? f.breaking.what : f.looming != null ? f.looming.what() : null;
        if (what == null || !stops(what, f.breaking != null, how)) return Optional.empty();
        f.looming = null;
        f.breaking = null;
        if (by != null && (how == How.TALK || how == How.FOOD || how == How.COMPANY)) {
            f.remember(new Memory("heard_out", 4, day, 6, by, byName), day);
        }
        return Optional.of(what);
    }

    /** Whoever started the fight {@code who} is in: themselves, or the one coming for them. */
    public static Optional<Folk> fight(Collection<Folk> folk, UUID who) {
        return folk.stream().filter(f -> f.breaking != null && f.breaking.what == BlackMood.COME_TO_BLOWS
                && (f.id.equals(who) || who.equals(f.breaking.other))).findFirst();
    }

    /** Someone's own break if they have one, else the fight they are in. */
    public static Optional<Folk> over(Map<UUID, Folk> folk, UUID who) {
        Folk f = folk.get(who);
        if (f != null && (f.looming != null || f.breaking != null)) return Optional.of(f);
        return fight(folk.values(), who);
    }

    /** True when the watch steps in. */
    static boolean watchSteps(int guards, Random r) {
        return r.nextDouble() < Math.min(WATCH_CAP, guards * GUARD_SEES);
    }

    /** Guards in town, leaving out those in it themselves. */
    static int watch(Settlement s, UUID... but) {
        List<UUID> out = List.of(but);
        return (int) s.people.stream().filter(p -> Duties.watches(p.profession) && !out.contains(p.id)).count();
    }

    // --- blows ---

    /**
     * A fight came out: the loser smarts, the winner is not proud of it, and the loser's kin in town may take their
     * side against the winner.
     */
    public static Blows blows(Folk winner, Folk loser, Collection<Folk> town, BiPredicate<UUID, UUID> kin, long day,
                              Random r) {
        loser.remember(new Memory("beaten", -7, day, 8, winner.id, winner.name), day);
        winner.remember(new Memory("fist_fight", -3, day, 5, loser.id, loser.name), day);
        List<UUID> sides = new ArrayList<>();
        List<Folk> order = new ArrayList<>(town);
        order.sort(Comparator.comparing(f -> f.id));
        for (Folk f : order) {
            if (f.id.equals(winner.id) || f.id.equals(loser.id) || !kin.test(loser.id, f.id)) continue;
            if (kin.test(winner.id, f.id) || r.nextDouble() >= KIN_SIDES) continue; // kin to both keep out of it
            f.remember(new Memory("kin_beaten", -4, day, 6, winner.id, winner.name), day);
            if (f.tie(winner.id).isEmpty() && f.ties.size() < FolkRules.TIE_CAP && winner.ties.size() < FolkRules.TIE_CAP) {
                FolkRules.tie(f, winner, Tie.Kind.RIVAL, Tie.Kind.RIVAL, day);
            }
            sides.add(f.id);
        }
        return new Blows(winner.id, loser.id, List.copyOf(sides));
    }

    /** Health after a blow: it hurts, and never takes anyone under {@link #SAFE_HEALTH} (nor heals who is under it). */
    public static float wounded(float health) {
        return health <= SAFE_HEALTH ? health : Math.max(SAFE_HEALTH, health - BLOW);
    }

    // --- drink ---

    /** An hour at the tavern: what was drunk, and what stopped it, if anything did. */
    public record Hour(double drunk, Optional<How> stopped) {}

    /** One hour: the watch may step in or a friend come to sit with them; else they drink, never past the floor. */
    public static Hour drinkHour(Settlement s, Folk f, Map<UUID, Folk> folk, Random r) {
        if (watchSteps(watch(s, f.id), r)) return new Hour(0, Optional.of(How.GUARD));
        if (r.nextDouble() < friends(s, f, folk) * FRIEND_COMES) return new Hour(0, Optional.of(How.COMPANY));
        double took = Math.max(0, Math.min(DRINK_AN_HOUR, s.market.stock(DRINK) - f.breaking.floor));
        if (took > 0) s.market.addStock(DRINK, -took);
        return new Hour(took, Optional.empty());
    }

    /** Friends and loves living here in a fair mood, not in a bad way themselves. */
    private static long friends(Settlement s, Folk f, Map<UUID, Folk> folk) {
        return f.ties.values().stream().filter(t -> t.kind() == Tie.Kind.FRIEND || t.kind() == Tie.Kind.COUPLE)
                .filter(t -> folk.containsKey(t.other()) && folk.get(t.other()).breaking == null)
                .filter(t -> s.person(t.other()).filter(p -> p.needs.mood() >= Mood.GROW_AT_LEAST).isPresent()).count();
    }

    // --- why ---

    /** What drove them: the strongest bad memory, else the need that is worst met. */
    public static Thought why(Folk f, Needs n, long day) {
        return f.memories().stream().filter(m -> m.strength(day) <= -3)
                .min(Comparator.comparingDouble(m -> m.strength(day)))
                .map(m -> new Thought("memory." + m.kind(), m.detail()))
                .orElseGet(() -> new Thought("need." + FolkRules.NEEDS[worst(FolkRules.values(n))], ""));
    }

    /** What is said of it by the one it is over: the sign, or what they are in the middle of. */
    static Optional<Thought> said(Folk f) {
        if (f.breaking != null) return Optional.of(new Thought("breaking." + f.breaking.what.id(), ""));
        return Optional.ofNullable(f.looming).map(l -> new Thought("looming." + l.what().id(), ""));
    }

    // --- helpers ---

    private static Optional<Folk> rival(Settlement s, Folk f, Map<UUID, Folk> folk) {
        return f.ties.values().stream().filter(t -> t.kind() == Tie.Kind.RIVAL).map(t -> folk.get(t.other()))
                .filter(Objects::nonNull)
                .filter(o -> s.person(o.id).filter(p -> !p.isChild(s.day)).isPresent()).findFirst();
    }

    static boolean tavern(Settlement s) {
        return s.rooms.getOrDefault(RoomType.TAVERN, 0) > 0;
    }

    static boolean likedRoom(Settlement s, Folk f) {
        RoomType room = RoomType.byId(f.likes.room());
        return room != null && s.rooms.getOrDefault(room, 0) > 0;
    }

    private static double need(Needs n, String name) {
        double[] v = FolkRules.values(n);
        for (int i = 0; i < v.length; i++) if (FolkRules.NEEDS[i].equals(name)) return v[i];
        return 0;
    }

    static int worst(double[] v) {
        int worst = 0;
        for (int i = 1; i < v.length; i++) if (v[i] < v[worst]) worst = i;
        return worst;
    }

    private static List<Folk> inTown(Settlement s, Map<UUID, Folk> folk) {
        return s.people.stream().map(p -> folk.get(p.id)).filter(Objects::nonNull).toList();
    }
}
