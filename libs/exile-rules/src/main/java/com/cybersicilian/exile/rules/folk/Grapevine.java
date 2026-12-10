package com.cybersicilian.exile.rules.folk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Word gets around (docs/townsfolk-and-merchants.md § Word gets around): what a player's character did to one
 * townsperson, or to a whole town, is told to that person's kin and friends the next day, and by them to theirs the
 * day after. Each who hears it warms or cools toward the character by a share of what the deed did to the one it was
 * done to, and says it to the character when they next talk. Rivals tell each other nothing. Pure: the world glue
 * keeps the words ({@link #remember}), moves regard ({@link #hearsay}) and picks what is said ({@link #toSay}).
 */
public final class Grapevine {
    /** A deed that moved regard by less than this (a sale, the daily fade) isn't worth telling. */
    public static final int MIN_TOLD = 3;
    /** Days after the deed it is still passed on. */
    public static final int FRESH_DAYS = 7;
    /** Days after the deed it is still known; then it is forgotten. */
    public static final int KEEP_DAYS = 28;
    /** Word of word of a deed goes no further. */
    public static final int MAX_HOPS = 2;
    /** Words one person holds at once; the oldest go first. */
    public static final int HELD = 16;
    /** Hearsay alone never moves regard further than this from the first impression. */
    public static final int HEARSAY_CAP = 25;
    /** Words a merchant carries from one town to the next. */
    public static final int CARRIED = 8;

    private Grapevine() {
    }

    /** What a teller is to the one they tell, and how much of a deed's regard their word carries. */
    public enum Closeness {
        /** A spouse or partner, a parent, a child, a brother or sister. */
        KIN(0.5),
        /** A friend, a mentor or an apprentice. */
        FRIEND(1.0 / 3),
        /** Rivals pass nothing to each other and believe nothing of each other. */
        RIVAL(0);

        public final double share;

        Closeness(double share) {
            this.share = share;
        }

        /** Two links between the same pair: a rivalry wins over everything, else the closer one. */
        public static Closeness of(Closeness a, Closeness b) {
            if (a == RIVAL || b == RIVAL) return RIVAL;
            return a.ordinal() <= b.ordinal() ? a : b;
        }
    }

    /** One of a teller's people: who, and what they are to the teller. */
    public record Link(UUID other, Closeness closeness) {
    }

    /** A word that reached {@code hearer} today, and what it does to their regard for the character. */
    public record Heard(UUID hearer, Word word, int regard) {
    }

    public static boolean worthTelling(int regard) {
        return Math.abs(regard) >= MIN_TOLD;
    }

    /** How much of a deed's regard a word carries at {@code hops}: all of it first-hand, the teller's share, then half. */
    public static double share(Closeness teller, int hops) {
        if (hops <= 0) return 1;
        if (hops > MAX_HOPS) return 0;
        return teller.share / (1 << (hops - 1));
    }

    public static int heardRegard(int regard, Closeness teller, int hops) {
        return (int) Math.round(regard * share(teller, hops));
    }

    /** Still passed on: no more than {@link #FRESH_DAYS} old. */
    public static boolean fresh(Word w, long day) {
        return day - w.day() <= FRESH_DAYS;
    }

    /** Still known: no more than {@link #KEEP_DAYS} old. */
    public static boolean kept(Word w, long day) {
        return day - w.day() <= KEEP_DAYS;
    }

    public static boolean knows(List<Word> held, Word w) {
        for (Word o : held) if (o.sameDeed(w)) return true;
        return false;
    }

    /**
     * One day of talk. Each teller passes every fresh word they hold that is under {@link #MAX_HOPS} to each of their
     * kin and friends who doesn't know that deed yet. A word goes one step a day: what is heard today is passed on
     * tomorrow. When two tell one person of the same deed, the word that carries more is the one heard. Pure: returns
     * what was heard, by hearer.
     *
     * @param known what each person knows now, by id: every teller and everyone they are linked to (missing: nothing)
     * @param links each teller's people
     */
    public static List<Heard> spread(Map<UUID, List<Word>> known, Map<UUID, List<Link>> links, long day) {
        Map<UUID, List<Heard>> byHearer = new TreeMap<>();
        for (Map.Entry<UUID, List<Link>> e : new TreeMap<>(links).entrySet()) {
            UUID teller = e.getKey();
            List<Word> words = known.getOrDefault(teller, List.of());
            for (Link link : e.getValue()) {
                UUID hearer = link.other();
                if (link.closeness() == Closeness.RIVAL || hearer.equals(teller)) continue;
                List<Word> theirs = known.getOrDefault(hearer, List.of());
                for (Word w : words) {
                    if (!fresh(w, day) || w.hops() >= MAX_HOPS || w.subject().equals(hearer) || knows(theirs, w)) continue;
                    Heard h = new Heard(hearer, w.passedOn(teller), heardRegard(w.regard(), link.closeness(), w.hops() + 1));
                    List<Heard> got = byHearer.computeIfAbsent(hearer, k -> new ArrayList<>());
                    int at = indexOf(got, w);
                    if (at < 0) got.add(h);
                    else if (Math.abs(h.regard()) > Math.abs(got.get(at).regard())) got.set(at, h);
                }
            }
        }
        List<Heard> out = new ArrayList<>();
        byHearer.values().forEach(out::addAll);
        return out;
    }

    /**
     * Word by road: what a merchant takes out of a town when they leave. Every fresh word its people hold that can
     * still go a step ({@code hops} under {@link #MAX_HOPS}), each deed once (the fewest hops kept), the weightiest
     * {@link #CARRIED} of them, then the latest. Pure.
     *
     * @param townsWords the words each of the town's people hold
     */
    public static List<Word> carried(Iterable<List<Word>> townsWords, long day) {
        List<Word> out = new ArrayList<>();
        for (List<Word> held : townsWords) {
            for (Word w : held) {
                if (!fresh(w, day) || w.hops() >= MAX_HOPS) continue;
                int at = -1;
                for (int i = 0; i < out.size() && at < 0; i++) if (out.get(i).sameDeed(w)) at = i;
                if (at < 0) out.add(w);
                else if (w.hops() < out.get(at).hops()) out.set(at, w);
            }
        }
        out.sort(Comparator.comparingDouble(Grapevine::weight).thenComparingLong(Word::day).reversed());
        return List.copyOf(out.subList(0, Math.min(CARRIED, out.size())));
    }

    /**
     * Word by road: a merchant reaches a town's square and says what they carry. Each of the town's people who
     * doesn't know a deed hears it from the merchant, as a friend's word ({@link Closeness#FRIEND}'s share of the
     * deed, a step further than the word was). The one it was done to is never told their own deed, and words gone
     * stale on the road are dropped. Pure: returns what was heard, by hearer.
     *
     * @param carried  what the merchant carries ({@link #carried})
     * @param known    what each of the town's people knows now, by id
     * @param merchant the merchant, who becomes the words' teller
     */
    public static List<Heard> handOver(List<Word> carried, Map<UUID, List<Word>> known, UUID merchant, long day) {
        List<Heard> out = new ArrayList<>();
        for (Map.Entry<UUID, List<Word>> e : new TreeMap<>(known).entrySet()) {
            UUID hearer = e.getKey();
            for (Word w : carried) {
                if (!fresh(w, day) || w.hops() >= MAX_HOPS || w.subject().equals(hearer) || knows(e.getValue(), w)) continue;
                out.add(new Heard(hearer, w.passedOn(merchant), heardRegard(w.regard(), Closeness.FRIEND, 1)));
            }
        }
        return out;
    }

    private static int indexOf(List<Heard> got, Word w) {
        for (int i = 0; i < got.size(); i++) if (got.get(i).word().sameDeed(w)) return i;
        return -1;
    }

    /**
     * Regard after hearsay: {@code now} moved by {@code delta}, but no further than {@link #HEARSAY_CAP} from the first
     * impression ({@code base}). Hearsay never pulls back regard that deeds already took past the cap.
     */
    public static int hearsay(int now, int base, int delta) {
        if (delta == 0) return now;
        int moved = delta > 0 ? Math.max(now, Math.min(now + delta, base + HEARSAY_CAP))
                : Math.min(now, Math.max(now + delta, base - HEARSAY_CAP));
        return Math.max(-100, Math.min(100, moved));
    }

    /**
     * What someone holds after learning {@code w}: forgotten words dropped, a deed they already hold kept once (the
     * fewer hops kept), and no more than {@link #HELD}, the oldest and then the faintest going first.
     */
    public static List<Word> remember(List<Word> held, Word w, long day) {
        List<Word> out = new ArrayList<>(forget(held, day));
        for (int i = 0; i < out.size(); i++) {
            if (!out.get(i).sameDeed(w)) continue;
            if (w.hops() < out.get(i).hops()) out.set(i, w);
            return out;
        }
        if (!kept(w, day)) return out;
        out.add(w);
        while (out.size() > HELD) {
            out.stream().min(Comparator.comparingLong(Word::day).thenComparingDouble(Grapevine::weight))
                    .ifPresent(out::remove);
        }
        return out;
    }

    public static List<Word> forget(List<Word> held, long day) {
        return held.stream().filter(w -> kept(w, day)).toList();
    }

    /** How much a held word weighs when they choose what to say: its regard, halved for each hop. */
    public static double weight(Word w) {
        return Math.abs(w.regard()) / (double) (1 << Math.min(w.hops(), 8));
    }

    /** The word they haven't yet said to this character: the weightiest, then the latest. Others' words are never said. */
    public static Optional<Word> toSay(List<Word> held, UUID player, long day) {
        return held.stream().filter(w -> w.player().equals(player) && !w.told() && kept(w, day))
                .max(Comparator.comparingDouble(Grapevine::weight).thenComparingLong(Word::day));
    }

    /**
     * Spin Doctor (Gossip): the worst word about this character a town holds, the one it is talked out of. The bad deed
     * (regard under 0) that weighs most as first done, then the latest; still known. Pure.
     *
     * @param townsWords the words each of the town's people hold
     */
    public static Optional<Word> worst(Iterable<List<Word>> townsWords, UUID player, long day) {
        Word worst = null;
        for (List<Word> held : townsWords) {
            for (Word w : held) {
                if (!w.player().equals(player) || w.regard() >= 0 || !kept(w, day)) continue;
                if (worst == null || w.regard() < worst.regard() || w.regard() == worst.regard() && w.day() > worst.day()) worst = w;
            }
        }
        return Optional.ofNullable(worst);
    }

    /** The same words without {@code deed}, however it reached them: talked out of it. */
    public static List<Word> dropped(List<Word> held, Word deed) {
        return held.stream().filter(w -> !w.sameDeed(deed)).toList();
    }

    /** The same words, with {@code said} marked as told. */
    public static List<Word> said(List<Word> held, Word said) {
        return held.stream().map(w -> w.equals(said) ? w.saidAloud() : w).toList();
    }
}
