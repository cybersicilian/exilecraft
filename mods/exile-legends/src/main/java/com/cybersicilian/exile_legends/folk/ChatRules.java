package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile.rules.folk.Word;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Talk you can see (#1903), the parts that need no world ({@link Chats} is the world side): which pairs talk, what
 * kind of talk it is, who speaks first, and what news an eavesdropper hears. Pure, so Legends' unit tests load it.
 */
public final class ChatRules {
    /** Scenes a town has at once. */
    public static final int MOST_A_TOWN = 2;
    /** Lines of each kind of talk in the lang file: {@code exile_legends.chat.<kind>.<n>} and {@code .reply.<n>}. */
    public static final int LINES = 3;

    private ChatRules() {}

    /** What a talk between two is: what they are to each other, or an argument when a fight between them looms. */
    public enum Kind {
        FRIEND, COUPLE, RIVAL, MENTOR, ARGUE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** A pair stopped to talk: who speaks first, who answers, and what kind of talk it is. */
    public record Pair(Folk first, Folk second, Kind kind) {}

    /**
     * The talk between {@code a} and {@code b}, if they have one: they must be tied. A fight looming between them
     * ({@link Breaks.Looming}, coming to blows) is an argument first, the one with half a mind to it speaking first; a
     * mentor gives the advice and the apprentice answers; else {@code a} speaks first.
     */
    public static Optional<Pair> talk(Folk a, Folk b) {
        if (looms(a, b)) return Optional.of(new Pair(a, b, Kind.ARGUE));
        if (looms(b, a)) return Optional.of(new Pair(b, a, Kind.ARGUE));
        Optional<Tie> tie = a.tie(b.id).or(() -> b.tie(a.id).map(t -> new Tie(b.id, mirror(t.kind()), t.since())));
        return tie.map(t -> switch (t.kind()) {
            case FRIEND -> new Pair(a, b, Kind.FRIEND);
            case COUPLE -> new Pair(a, b, Kind.COUPLE);
            case RIVAL -> new Pair(a, b, Kind.RIVAL);
            case MENTOR -> new Pair(a, b, Kind.MENTOR);
            case APPRENTICE -> new Pair(b, a, Kind.MENTOR);
        });
    }

    /** {@code a} has half a mind to come to blows with {@code b}. */
    static boolean looms(Folk a, Folk b) {
        return a.looming != null && a.looming.what() == FolkRules.BlackMood.COME_TO_BLOWS && b.id.equals(a.looming.other());
    }

    /** The other end of a tie, as the other side holds it. */
    static Tie.Kind mirror(Tie.Kind k) {
        return switch (k) {
            case MENTOR -> Tie.Kind.APPRENTICE;
            case APPRENTICE -> Tie.Kind.MENTOR;
            default -> k;
        };
    }

    /** A town with this many scenes under way may start another. */
    public static boolean room(int held) {
        return held < MOST_A_TOWN;
    }

    /** The line's key: {@code exile_legends.chat.<kind>.<n>}, or {@code .reply.<n>} for the answer. */
    public static String key(Kind kind, boolean reply, int n) {
        return "exile_legends.chat." + kind.id() + (reply ? ".reply." : ".") + Math.floorMod(n, LINES);
    }

    /**
     * Eavesdrop (Gossip): the news two talking townsfolk pass between them, as an eavesdropper hears it. The weightiest
     * word either holds that is still known, about a character in {@code named} (those awake, whose names can be
     * said; the eavesdropper may hear what is said of them behind their back).
     */
    public static Optional<Word> news(Folk a, Folk b, Set<UUID> named, long day) {
        return Stream.concat(a.words.stream(), b.words.stream())
                .filter(w -> Grapevine.kept(w, day) && named.contains(w.player()))
                .max(Comparator.comparingDouble(Grapevine::weight).thenComparingLong(Word::day));
    }

    /** The overheard line's key: {@code exile_legends.word.<deed>.told}; %1$s the character, %2$s who to, %3$s where. */
    public static String toldKey(String deed) {
        return "exile_legends.word." + deed + ".told";
    }
}
