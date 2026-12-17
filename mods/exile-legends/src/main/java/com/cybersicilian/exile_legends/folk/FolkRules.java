package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Ageing;
import com.cybersicilian.exile.rules.economy.Provisioning;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.story.Past;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The rules of townsfolk (Living world, idea 3): who they are when they arrive, what their traits, memories and
 * ties do to mood, how ties form in the daily step, what a black mood makes them do, and how they grieve. Pure
 * Java over Commons' pure town types; the world glue calls it from Commons' daily step and event hooks.
 */
public final class FolkRules {
    public static final int TIE_CAP = 4;
    /** Ties together move mood at most this far either way. */
    public static final double TIE_MOOD_CAP = 8;
    /** A black mood acts out at most every this many days. */
    public static final int BLACK_MOOD_EVERY = 3;
    /** Days a black-mood refusal lasts. */
    public static final int REFUSE_DAYS = 3;
    /** Friends this many days may become a couple. */
    public static final int COUPLE_AFTER_DAYS = 10;
    /** Skill levels between two at the same work for one to take the other on. */
    public static final int MENTOR_GAP = 10;
    /** Memory kind for a newcomer's prehistory/realm past (#1721). */
    public static final String MEMORY_PAST = "past";
    /** Lasts a century of server days so its ±3 weight lingers in talk whenever nothing louder speaks. */
    public static final int PAST_FADE_DAYS = 36500;

    static final String[] NEEDS = {"food", "home", "work", "safety", "community"};
    static final double[] BASE = {Needs.W_FOOD, Needs.W_HOME, Needs.W_WORK, Needs.W_SAFETY, Needs.W_COMMUNITY};

    private FolkRules() {}

    // --- who they are ---

    /**
     * A newcomer: a name (the book's namer, Exile Core's townsfolk in play: docs/naming.md), two or three traits that don't clash with each other, and likes. The given name follows the
     * sex Commons draws them as ({@link Looks#female}).
     */
    public static Folk create(UUID id, UUID town, TraitBook book, Random r) {
        return create(id, town, book, r, Looks.female(id));
    }

    /**
     * The sex Commons draws someone as, as its renderer decides it: a body given them fixes it ({@code slim}, a
     * specialist's), else their id ({@link Looks#female}).
     */
    public static boolean drawnFemale(UUID id, Optional<Boolean> slim) {
        return slim.orElseGet(() -> Looks.female(id));
    }

    /** As {@link #create(UUID, UUID, TraitBook, Random)}, for someone whose sex is fixed elsewhere (a specialist's body, #454). */
    public static Folk create(UUID id, UUID town, TraitBook book, Random r, boolean female) {
        com.cybersicilian.exile.rules.names.Peoples.Named n = book.names.named(Sex.of(female), r, java.util.Map.of());
        Folk f = new Folk(id, town, n.name());
        f.family = n.family();
        List<Trait> pool = new ArrayList<>(book.all());
        int want = 2 + r.nextInt(2);
        while (f.traits.size() < want && !pool.isEmpty()) {
            Trait t = pool.remove(r.nextInt(pool.size()));
            boolean clash = f.traits.stream().anyMatch(o -> clashes(book, o, t.id()));
            if (!clash) f.traits.add(t.id());
        }
        Likes.Material mat = book.materials.isEmpty() ? null : book.materials.get(r.nextInt(book.materials.size()));
        Likes.Food food = book.foods.isEmpty() ? null : book.foods.get(r.nextInt(book.foods.size()));
        String room = pick(book.rooms, r, "");
        boolean roomSet = false, matSet = false;
        for (String id2 : f.traits) {
            Optional<Trait> t = book.get(id2);
            if (t.isEmpty()) continue;
            if (!roomSet && !t.get().room().isEmpty()) {
                room = t.get().room();
                roomSet = true;
            }
            if (!matSet && !t.get().material().isEmpty()) {
                Optional<Likes.Material> m = book.material(t.get().material());
                if (m.isPresent()) {
                    mat = m.get();
                    matSet = true;
                }
            }
        }
        f.likes = new Likes(mat == null ? "" : mat.tag(), mat == null ? "" : mat.name(),
                food == null ? "" : food.item(), food == null ? "" : food.name(), food == null ? "" : food.commodity(), room);
        return f;
    }

    /** True when either trait names the other as a clash. */
    public static boolean clashes(TraitBook book, String a, String b) {
        return book.get(a).map(t -> t.clashes().contains(b)).orElse(false)
                || book.get(b).map(t -> t.clashes().contains(a)).orElse(false);
    }

    private static String pick(List<String> from, Random r, String fallback) {
        return from.isEmpty() ? fallback : from.get(r.nextInt(from.size()));
    }

    /** Gives a newcomer the trait lean and lasting memory of their past (#1721). */
    public static void applyPast(Folk f, TraitBook book, Past.Facts past, String line, long day) {
        if (past == null) return;
        f.past = past;
        String lean = past.befell().traitLean();
        if (book.get(lean).isPresent() && !f.has(lean)) {
            List<String> clashing = f.traits.stream().filter(o -> clashes(book, o, lean)).toList();
            if (clashing.isEmpty()) {
                if (f.traits.size() < 3) f.traits.add(lean);
                else f.traits.set(f.traits.size() - 1, lean);
            } else if (clashing.size() == 1) {
                f.traits.set(f.traits.indexOf(clashing.get(0)), lean);
            }
        }
        f.remember(new Memory(MEMORY_PAST, past.befell().memoryWeight(), day, PAST_FADE_DAYS, null, line), day);
    }

    // --- mood ---

    /** This person's own need weights: Commons' weights moved by their traits, never below 0.02, summing to one. */
    public static double[] weights(Folk f, TraitBook book) {
        double[] w = BASE.clone();
        for (String id : f.traits) {
            book.get(id).ifPresent(t -> {
                for (int i = 0; i < NEEDS.length; i++) w[i] += t.weights().getOrDefault(NEEDS[i], 0.0);
            });
        }
        double sum = 0;
        for (int i = 0; i < w.length; i++) {
            w[i] = Math.max(0.02, w[i]);
            sum += w[i];
        }
        for (int i = 0; i < w.length; i++) w[i] /= sum;
        return w;
    }

    static double[] values(Needs n) {
        return new double[] {n.food, n.home, n.work, n.safety, n.community};
    }

    /** How much their own weights move their mood from what Commons' weights give. */
    public static double weightShift(Folk f, TraitBook book, Needs n) {
        double[] w = weights(f, book);
        double[] v = values(n);
        double shift = 0;
        for (int i = 0; i < v.length; i++) shift += (w[i] - BASE[i]) * v[i];
        return shift;
    }

    /** Ties to people living in town: friends and couples lift, rivals drag. */
    public static double tieMood(Folk f, Set<UUID> living) {
        double sum = 0;
        for (Tie t : f.ties.values()) {
            if (living.contains(t.other())) sum += t.kind().mood;
        }
        return Math.max(-TIE_MOOD_CAP, Math.min(TIE_MOOD_CAP, sum));
    }

    /** Everything Legends adds to mood for one person (Commons clamps the total to its own bound). */
    public static double moodOffset(Folk f, TraitBook book, Needs n, long day, Set<UUID> living) {
        return weightShift(f, book, n) + f.memoryMood(day) + tieMood(f, living);
    }

    // --- the daily step ---

    /** What a black mood makes someone do; the last three are {@link Breaks}, which are said a day before. */
    public enum BlackMood {
        REFUSE, SULK, QUARREL, WALK_OUT, COME_TO_BLOWS, DRINK;

        public boolean looms() {
            return this == WALK_OUT || this == COME_TO_BLOWS || this == DRINK;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record TieFormed(UUID a, UUID b, Tie.Kind kind) {}

    /** A black mood acted out: {@code target} is the refused player or the one quarrelled with, else null. */
    public record Black(UUID who, BlackMood what, UUID target) {}

    public record DayResult(List<TieFormed> ties, List<Black> blackMoods, List<Breaks.Event> breaks) {}

    /**
     * One day for a town's folk, after Commons' step: liked dishes and rooms remembered, ties formed, breaks that
     * loomed had ({@link Breaks}), black moods acted out or said. {@code folk} holds every known folk by id (those not
     * living here are left alone).
     */
    public static DayResult day(Settlement s, Map<UUID, Folk> folk, TraitBook book, Map<String, Profession> jobs,
                                long day, Random r, double fedFraction) {
        return day(s, folk, book, jobs, day, r, fedFraction, Breaks.Around.NOWHERE);
    }

    public static DayResult day(Settlement s, Map<UUID, Folk> folk, TraitBook book, Map<String, Profession> jobs,
                                long day, Random r, double fedFraction, Breaks.Around around) {
        List<Townsperson> here = new ArrayList<>();
        for (Townsperson p : s.people) if (folk.containsKey(p.id)) here.add(p);
        here.sort(Comparator.comparing(p -> p.id));
        Set<UUID> living = new HashSet<>();
        here.forEach(p -> living.add(p.id));

        for (Townsperson p : here) {
            Folk f = folk.get(p.id);
            f.forgetFaded(day);
            f.ties.values().removeIf(t -> !folk.containsKey(t.other()));
            if (!f.likes.foodCommodity().isEmpty() && fedFraction >= 0.5 && s.market.stock(f.likes.foodCommodity()) >= 1) {
                f.remember(new Memory("liked_dish", 3, day, 3, null, f.likes.foodName()), day);
            }
            RoomType room = RoomType.byId(f.likes.room());
            if (room != null && s.rooms.getOrDefault(room, 0) > 0) {
                f.remember(new Memory("liked_room", 2, day, 3, null, room.id()), day);
            }
        }

        List<TieFormed> formed = new ArrayList<>();
        for (int i = 0; i < here.size(); i++) {
            for (int j = i + 1; j < here.size(); j++) {
                if (here.get(i).isChild(s.day) || here.get(j).isChild(s.day)) continue; // children make no ties yet (#674)
                boolean home = around.housemates().test(here.get(i).id, here.get(j).id);
                TieFormed t = maybeTie(here.get(i), here.get(j), folk, book, jobs, day, r, home,
                        around.kin().test(here.get(i).id, here.get(j).id));
                if (t != null) formed.add(t);
            }
        }

        List<Breaks.Event> breaks = new ArrayList<>();
        Breaks.dawn(s, here, folk, around, day, r, breaks);
        List<Black> blacks = new ArrayList<>();
        for (Townsperson p : here) {
            if (p.needs.mood() >= Mood.STRIKE_BELOW) continue;
            Folk f = folk.get(p.id);
            if (f.looming != null || f.breaking != null || day - f.lastBlackDay < BLACK_MOOD_EVERY) continue;
            BlackMood what = temper(f, book);
            if (what.looms() && Breaks.able(what, s, p, f, folk, around)) {
                f.lastBlackDay = day;
                Breaks.Looming l = Breaks.sign(what, s, p, f, folk, day);
                breaks.add(Breaks.Event.of(f.id, what, Breaks.Step.SIGN, l.other()));
                continue;
            }
            if (what.looms()) what = what == BlackMood.COME_TO_BLOWS ? BlackMood.QUARREL : BlackMood.SULK;
            blacks.add(blackMood(what, p, f, here, folk, day, r));
        }
        return new DayResult(formed, blacks, breaks);
    }

    /** Forgets folk of this town who went without a word; those on the road or moving have no town ({@link Folk#town}). */
    public static void forgetGone(Map<UUID, Folk> folk, UUID town, Set<UUID> here) {
        folk.values().removeIf(f -> town.equals(f.town) && !here.contains(f.id));
    }

    /** Whether something in one grates on the other. */
    public static boolean clash(Folk a, Folk b, TraitBook book) {
        return a.traits.stream().anyMatch(x -> b.traits.stream().anyMatch(y -> clashes(book, x, y)));
    }

    public static double warmth(Folk f, TraitBook book) {
        return f.traits.stream().mapToDouble(id -> book.get(id).map(Trait::warmth).orElse(0.0)).sum();
    }

    private static TieFormed maybeTie(Townsperson pa, Townsperson pb, Map<UUID, Folk> folk, TraitBook book,
                                      Map<String, Profession> jobs, long day, Random r, boolean home, boolean kin) {
        Folk a = folk.get(pa.id), b = folk.get(pb.id);
        double roll = r.nextDouble();
        Optional<Tie> existing = a.tie(b.id);
        if (existing.isPresent()) {
            Tie t = existing.get();
            if (t.kind() == Tie.Kind.FRIEND && !kin && day - t.since() >= COUPLE_AFTER_DAYS && !hasKind(a, Tie.Kind.COUPLE)
                    && !hasKind(b, Tie.Kind.COUPLE) && warmth(a, book) >= -0.25 && warmth(b, book) >= -0.25
                    && roll < 0.04) {
                return tie(a, b, Tie.Kind.COUPLE, Tie.Kind.COUPLE, day);
            }
            return null;
        }
        if (a.ties.size() >= TIE_CAP || b.ties.size() >= TIE_CAP) return null;
        boolean sameWork = pa.profession != null && pa.profession.equals(pb.profession);
        if (sameWork) {
            Profession job = jobs.get(pa.profession);
            if (job != null) {
                int la = pa.level(job.skill()), lb = pb.level(job.skill());
                int gap = Ageing.mentorGap(MENTOR_GAP, (la > lb ? a : b).age);   // an elder teaches sooner (#1898)
                if (Math.abs(la - lb) >= gap && roll < 0.1) {
                    return la > lb ? tie(a, b, Tie.Kind.MENTOR, Tie.Kind.APPRENTICE, day)
                            : tie(b, a, Tie.Kind.MENTOR, Tie.Kind.APPRENTICE, day);
                }
            }
        }
        boolean together = sameWork || home;   // a shared trade or a shared house: they see each other daily
        String why = sameWork ? "work" : home ? "home" : "town";
        if (clash(a, b, book)) {
            return roll < (together ? 0.06 : 0.015) ? tie(a, b, Tie.Kind.RIVAL, Tie.Kind.RIVAL, day, why) : null;
        }
        double chance = (together ? 0.08 : 0.02) * (1 + warmth(a, book) + warmth(b, book));
        chance = Math.max(0, Math.min(0.3, chance));
        return roll < chance ? tie(a, b, Tie.Kind.FRIEND, Tie.Kind.FRIEND, day, why) : null;
    }

    private static boolean hasKind(Folk f, Tie.Kind kind) {
        return f.ties.values().stream().anyMatch(t -> t.kind() == kind);
    }

    /** Ties a to b ({@code aKind} on a's side, {@code bKind} on b's). */
    public static TieFormed tie(Folk a, Folk b, Tie.Kind aKind, Tie.Kind bKind, long day) {
        return tie(a, b, aKind, bKind, day, "");
    }

    /** As above, with what made it ({@link Tie#why}). */
    public static TieFormed tie(Folk a, Folk b, Tie.Kind aKind, Tie.Kind bKind, long day, String why) {
        a.ties.put(b.id, new Tie(b.id, aKind, day, why));
        b.ties.put(a.id, new Tie(a.id, bKind, day, why));
        return new TieFormed(a.id, b.id, aKind);
    }

    /** What their traits make of a black mood: the first trait that says, else a sulk. */
    static BlackMood temper(Folk f, TraitBook book) {
        for (String id : f.traits) {
            String b = book.get(id).map(Trait::blackMood).orElse("");
            if (!b.isEmpty()) {
                try {
                    return BlackMood.valueOf(b.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                    // an unknown outcome in data: try the next trait
                }
            }
        }
        return BlackMood.SULK;
    }

    private static Black blackMood(BlackMood what, Townsperson p, Folk f, List<Townsperson> here, Map<UUID, Folk> folk,
                                   long day, Random r) {
        f.lastBlackDay = day;
        if (what == BlackMood.REFUSE) {
            Optional<UUID> worst = p.relationships.entrySet().stream()
                    .min(Map.Entry.<UUID, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                    .map(Map.Entry::getKey);
            if (worst.isPresent()) {
                f.refuses = worst.get();
                f.refuseUntil = day + REFUSE_DAYS;
                return new Black(f.id, what, worst.get());
            }
            what = BlackMood.SULK;
        }
        if (what == BlackMood.QUARREL) {
            Optional<Folk> rival = f.ties.values().stream().filter(t -> t.kind() == Tie.Kind.RIVAL)
                    .map(t -> folk.get(t.other())).filter(o -> o != null && here.stream().anyMatch(h -> h.id.equals(o.id)))
                    .findFirst();
            Folk other = rival.orElse(null);
            if (other == null) {
                List<Townsperson> others = here.stream().filter(h -> !h.id.equals(f.id)).toList();
                if (!others.isEmpty()) other = folk.get(others.get(r.nextInt(others.size())).id);
            }
            if (other != null) {
                quarrel(f, other, day);
                return new Black(f.id, what, other.id);
            }
            what = BlackMood.SULK;
        }
        f.sulkUntil = day + 1;
        return new Black(f.id, BlackMood.SULK, null);
    }

    /** A quarrel: a sour memory for both, and rivals if they were nothing to each other and have room. */
    public static void quarrel(Folk a, Folk b, long day) {
        a.remember(new Memory("quarrel", -6, day, 5, b.id, b.name), day);
        b.remember(new Memory("quarrel", -6, day, 5, a.id, a.name), day);
        if (a.tie(b.id).isEmpty() && a.ties.size() < TIE_CAP && b.ties.size() < TIE_CAP) {
            tie(a, b, Tie.Kind.RIVAL, Tie.Kind.RIVAL, day, "quarrel");
        }
    }

    // --- what they say ---

    /** What is on their mind: {@code key} picks the line ("looming.walk_out", "memory.gift", "need.food", "content"). */
    public record Thought(String key, String detail) {}

    /** What is on their mind for anyone to read (the Census Board): their strongest memory, whoever it is about. */
    public static Thought onMind(Folk f, Needs n, long day) {
        return onMind(f, n, day, f.strongest(day));
    }

    /**
     * What they say to one character's face (#1900): a memory about another player's character (their gift, courting,
     * wedding) is not said to this one, and a memory about the asker comes before any other.
     *
     * @param asker the character talking to them
     * @param isPlayer whether an id is a player's character rather than a townsperson
     */
    public static Thought onMind(Folk f, Needs n, long day, UUID asker, java.util.function.Predicate<UUID> isPlayer) {
        Comparator<Memory> strength = Comparator.comparingDouble(m -> Math.abs(m.strength(day)));
        List<Memory> mine = f.memories().stream().filter(m -> !m.faded(day) && Math.abs(m.strength(day)) >= SAID)
                .filter(m -> m.about() == null || m.about().equals(asker) || !isPlayer.test(m.about())).toList();
        Optional<Memory> theirs = mine.stream().filter(m -> asker.equals(m.about())).max(strength);
        return onMind(f, n, day, theirs.isPresent() ? theirs : mine.stream().max(strength));
    }

    /** How strong a memory must be, either way, before they mention it. */
    private static final double SAID = 3;

    private static Thought onMind(Folk f, Needs n, long day, Optional<Memory> m) {
        Optional<Thought> brink = Breaks.said(f);
        if (brink.isPresent()) return brink.get();
        if (m.isPresent() && Math.abs(m.get().strength(day)) >= SAID) {
            return new Thought("memory." + m.get().kind(), m.get().detail());
        }
        if (f.sulking(day)) return new Thought("sulking", "");
        double[] v = values(n);
        int worst = Breaks.worst(v);
        if (v[worst] < Breaks.NEED_MET) return new Thought("need." + NEEDS[worst], "");
        // With nothing pressing, they say what they hope for (#1899).
        if (f.want != null) return new Thought("want." + f.want.kind().id(), f.want.detail());
        return new Thought("content", "");
    }

    // --- gifts ---

    /**
     * A gift of something they like, from a player. Returns false (and changes nothing) when that player already
     * gave them something today: one kindness a day is remembered, the rest is just stuff.
     */
    public static boolean gift(Folk f, UUID player, String what, long day) {
        Optional<Memory> before = f.memory("gift", player);
        if (before.isPresent() && before.get().day() == day) return false;
        f.remember(new Memory("gift", 5, day, 7, player, what), day);
        return true;
    }

    // --- the market and raids ---

    /** Below this share of their wants met at the day's market, a person who wanted things was turned away there. */
    public static final double REFUSED_BELOW = 1.0 / 3;

    /**
     * A day at the market (Commons {@code TownWants}): someone who wanted things and got under a third of them, priced
     * out or the stalls empty, remembers being turned away (#1905). Needs never count: the town covers those.
     */
    public static void marketDay(Folk f, Provisioning.Content c, long day) {
        if (c != null && c.hasWants() && c.wants() < REFUSED_BELOW) f.remember(new Memory("refused_market", -4, day, 4), day);
    }

    /** A raid on their town has ended: everyone in it remembers the night (#1905). */
    public static void raided(Collection<Folk> town, long day) {
        for (Folk f : town) f.remember(new Memory("raid", -6, day, 10), day);
    }

    // --- the dead ---

    /** Someone died: their ties grieve by what they were to each other; everyone else is shaken a little. */
    public static void grieve(UUID dead, String name, Collection<Folk> town, long day) {
        for (Folk f : town) {
            if (f.id.equals(dead)) continue;
            Tie t = f.ties.remove(dead);
            if (t == null) {
                f.remember(new Memory("death_in_town", -2, day, 4, dead, name), day);
                continue;
            }
            Memory m = switch (t.kind()) {
                case COUPLE -> new Memory("grief", -18, day, 30, dead, name);
                case FRIEND -> new Memory("grief", -12, day, 20, dead, name);
                case MENTOR, APPRENTICE -> new Memory("grief", -10, day, 20, dead, name);
                case RIVAL -> new Memory("rival_died", -1, day, 3, dead, name);
            };
            f.remember(m, day);
        }
    }

    /**
     * They were buried. On time (within the grace days) grief halves and fades within six days, and those who
     * grieved remember the burial kindly; late, grief eases by a quarter and fades within ten.
     */
    public static void buried(UUID dead, String name, Collection<Folk> town, long day, boolean onTime) {
        for (Folk f : town) {
            Optional<Memory> grief = f.memory("grief", dead);
            if (grief.isPresent()) {
                ease(f, grief.get(), onTime ? 0.5 : 0.75, onTime ? 6 : 10, day);
                if (onTime) f.remember(new Memory("laid_to_rest", 2, day, 5, dead, name), day);
            }
            f.memory("death_in_town", dead).ifPresent(m -> ease(f, m, 1.0, 2, day));
        }
    }

    /** A headstone carved with their name: grief halves again and the stone is remembered kindly. */
    public static void headstone(UUID dead, String name, Collection<Folk> town, long day) {
        for (Folk f : town) {
            Optional<Memory> grief = f.memory("grief", dead);
            if (grief.isEmpty()) continue;
            ease(f, grief.get(), 0.5, 10, day);
            f.remember(new Memory("headstone", 3, day, 10, dead, name), day);
        }
    }

    private static void ease(Folk f, Memory m, double factor, int maxFade, long day) {
        long left = m.day() + m.fadeDays() - day;
        int fade = (int) Math.max(1, Math.min(left, maxFade));
        f.replace(m, new Memory(m.kind(), (int) Math.round(m.strength(day) * factor), day, fade, m.about(), m.detail()));
    }

    /** While a shade walks, everyone in town carries a small dread, refreshed each day. */
    public static void dread(Collection<Folk> town, String name, long day) {
        for (Folk f : town) f.remember(new Memory("shade", -2, day, 2, null, name), day);
    }
}
