package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.story.Past;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What Legends knows of one Commons townsperson (same UUID): a name, two or three traits, likes, memories and ties.
 * No Minecraft types; saved by the world glue as exile_legends_folk.
 */
public final class Folk {
    /** Memories kept at once; the faintest goes first. */
    public static final int MEMORY_CAP = 12;
    /** Memories together move mood at most this far either way. */
    public static final double MEMORY_MOOD_CAP = 15;

    public final UUID id;
    public final PersonalStories stories = new PersonalStories();
    /** The town they live in; null while they are on the road between two. */
    public UUID town;
    public String name;
    /** The family name in {@link #name} as their people's custom drew it, "" when it gave none (#2516); passes to a child. */
    public String family = "";
    public final List<String> traits = new ArrayList<>();
    public Likes likes = Likes.NONE;
    private final List<Memory> memories = new ArrayList<>();
    public final Map<UUID, Tie> ties = new LinkedHashMap<>();
    /** The one player they won't deal with after a black mood, until {@link #refuseUntil}. */
    public UUID refuses;
    public long refuseUntil = -1;
    /** Sulking: no work and short answers, until this day. */
    public long sulkUntil = -1;
    public long lastBlackDay = -100;
    /** What they have half a mind to do, or null. */
    public Breaks.Looming looming;
    /** The fight or the drinking they are in the middle of, or null. */
    public Breaks.Breaking breaking;
    /** Times they took the road to another town; an entity saved before the last one is stale. */
    public int moves;
    /** What they know players' characters did, first-hand or heard ({@link WordHooks}); replaced, never edited. */
    public List<com.cybersicilian.exile.rules.folk.Word> words = List.of();
    /** Seen days lived grown (#1898, {@link com.cybersicilian.exile.rules.folk.Ageing}); an elder from 168. */
    public int age;
    /** The Legends day they last aged, so a day counts once. */
    public long agedOn = -1;
    /** Ledger-backed origin and life event (#1721), or null for children or worlds without history. */
    public Past.Facts past;
    /** The one thing they hope for (#1899, {@link com.cybersicilian.exile.rules.folk.Wants}), or null between hopes. */
    public com.cybersicilian.exile.rules.folk.Wants.Want want;
    /** The Legends day their last want was met, -1 for never: the next is drawn a season on. */
    public long wantMetOn = -1;

    public Folk(UUID id, UUID town, String name) {
        this.id = id;
        this.town = town;
        this.name = name;
    }

    public List<Memory> memories() {
        return java.util.Collections.unmodifiableList(memories);
    }

    /** Adds a memory, replacing an older one of the same kind about the same one, dropping faded and faintest. */
    public void remember(Memory m, long today) {
        memories.removeIf(o -> o.faded(today) || o.sameAs(m));
        memories.add(m);
        while (memories.size() > MEMORY_CAP) {
            memories.stream().min(Comparator.comparingDouble(o -> Math.abs(o.strength(today))))
                    .ifPresent(memories::remove);
        }
    }

    /** Replaces a memory in place (grief easing); used by the rules. */
    void replace(Memory old, Memory now) {
        int i = memories.indexOf(old);
        if (i >= 0) memories.set(i, now);
    }

    /** Restores a saved memory as it was (load path). */
    public void restore(Memory m) {
        memories.add(m);
    }

    public void forgetFaded(long today) {
        memories.removeIf(m -> m.faded(today));
    }

    public double memoryMood(long today) {
        double sum = memories.stream().mapToDouble(m -> m.strength(today)).sum();
        return Math.max(-MEMORY_MOOD_CAP, Math.min(MEMORY_MOOD_CAP, sum));
    }

    public Optional<Memory> strongest(long today) {
        return memories.stream().filter(m -> !m.faded(today))
                .max(Comparator.comparingDouble(m -> Math.abs(m.strength(today))));
    }

    public Optional<Memory> memory(String kind, UUID about) {
        return memories.stream().filter(m -> m.kind().equals(kind) && java.util.Objects.equals(m.about(), about))
                .findFirst();
    }

    public boolean has(String trait) {
        return traits.contains(trait);
    }

    public boolean refuses(UUID player, long today) {
        return player.equals(refuses) && today <= refuseUntil;
    }

    public boolean sulking(long today) {
        return today <= sulkUntil;
    }

    public Optional<Tie> tie(UUID other) {
        return Optional.ofNullable(ties.get(other));
    }
}
