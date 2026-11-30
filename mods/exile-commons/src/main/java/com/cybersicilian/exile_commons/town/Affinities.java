package com.cybersicilian.exile_commons.town;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Terraria-style likes for each kind of townsperson: the neighbours and the land they like or dislike. An entry is a
 * neighbour key (a specialist id such as {@code exile_frontier:mender}, or a trade such as {@code fisher}) or a biome
 * tag written with a leading {@code #} ({@code #minecraft:is_ocean}). Kinds, not people: the same fisher likes the
 * sea in every town. Personal tastes (a favourite food, a liked room) are Exile Legends' traits and stack with these.
 *
 * <p>The offset reaches prices through mood ({@link Mood#priceFactor}), so a happy specialist sells cheaper, as in
 * Terraria. No Minecraft types: the world glue reports the town's biome tags into {@link Settlement#biomes}.
 */
public final class Affinities {
    /** Mood per liked (or minus per disliked) neighbour kind living in town, counting at most two of each. */
    public static final double PER_NEIGHBOUR = 4;
    public static final int NEIGHBOURS_COUNTED = 2;
    /** Mood for living in a liked biome, or minus for a disliked one. */
    public static final double BIOME = 6;

    public record Affinity(Set<String> likes, Set<String> dislikes) {
        public static final Affinity NONE = new Affinity(Set.of(), Set.of());

        public Affinity {
            likes = Set.copyOf(likes);
            dislikes = Set.copyOf(dislikes);
        }

        public boolean isEmpty() {
            return likes.isEmpty() && dislikes.isEmpty();
        }
    }

    private static volatile Map<String, Affinity> specialists = Map.of();
    private static volatile Map<String, Affinity> trades = Map.of();

    private Affinities() {
    }

    /** Set by the specialist loader on each reload. */
    public static void setSpecialists(Map<String, Affinity> bySpecialist) {
        specialists = Map.copyOf(bySpecialist);
    }

    /** Set by the workplace loader on each reload. */
    public static void setTrades(Map<String, Affinity> byTrade) {
        trades = Map.copyOf(byTrade);
    }

    public static Affinity of(String key) {
        if (key == null) return Affinity.NONE;
        Affinity a = specialists.get(key);
        return a != null ? a : trades.getOrDefault(key, Affinity.NONE);
    }

    /** The mood offset for one person in one town; registered with {@link MoodModifiers}. */
    public static double offset(Settlement town, Townsperson person) {
        return offset(of(person.likesKey()), town, person);
    }

    static double offset(Affinity a, Settlement town, Townsperson person) {
        if (a.isEmpty()) return 0;
        Set<String> here = here(town, person);
        double mood = PER_NEIGHBOUR * (Math.min(NEIGHBOURS_COUNTED, count(a.likes(), here, false))
                - Math.min(NEIGHBOURS_COUNTED, count(a.dislikes(), here, false)));
        if (count(a.likes(), here, true) > 0) mood += BIOME;
        if (count(a.dislikes(), here, true) > 0) mood -= BIOME;
        return mood;
    }

    /**
     * What a person feels about where they live, for their Happiness button: the liked and disliked kinds of
     * neighbour living in town (in id order) and whether they like or dislike the land.
     */
    public record Feelings(List<String> likedNear, List<String> dislikedNear, boolean likesLand, boolean dislikesLand) {
    }

    public static Feelings feelings(Settlement town, Townsperson person) {
        return feelings(of(person.likesKey()), town, person);
    }

    static Feelings feelings(Affinity a, Settlement town, Townsperson person) {
        Set<String> here = here(town, person);
        return new Feelings(near(a.likes(), here), near(a.dislikes(), here),
                count(a.likes(), here, true) > 0, count(a.dislikes(), here, true) > 0);
    }

    private static List<String> near(Set<String> wanted, Set<String> here) {
        return wanted.stream().filter(k -> !k.startsWith("#") && here.contains(k)).sorted().toList();
    }

    /** The neighbour kinds living in town besides {@code person}, and the town's biome tags with a leading {@code #}. */
    private static Set<String> here(Settlement town, Townsperson person) {
        Set<String> here = new HashSet<>();
        for (Townsperson other : town.people) {
            if (other != person && other.likesKey() != null) here.add(other.likesKey());
        }
        for (String tag : town.biomes) here.add("#" + tag);
        return here;
    }

    private static int count(Set<String> wanted, Set<String> here, boolean biomes) {
        int n = 0;
        for (String key : wanted) if (key.startsWith("#") == biomes && here.contains(key)) n++;
        return n;
    }
}
