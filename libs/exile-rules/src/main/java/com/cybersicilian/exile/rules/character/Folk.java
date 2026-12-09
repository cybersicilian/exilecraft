package com.cybersicilian.exile.rules.character;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SplittableRandom;

/**
 * Who lives in a place, by species (docs/characters.md § Home settlements). Every town and every settlement the history
 * left holds a mix of species: one of its builders' people leads it, and one to three other kinds live there too. A
 * newcomer is whichever kind is furthest below its share ({@link #next}), so a town's folk follow its mix as it grows.
 * A new character is offered homes among the places where its species is a decent share ({@link #offer}).
 */
public final class Folk {
    /** A share this big (percent) or more is a decent population of a species. */
    public static final int DECENT = 20;
    /** How many homes the creation sheet offers. */
    public static final int OFFERED = 3;
    private static final long SALT = 0x5EEDF01CL;

    private Folk() {}

    /** One kind of folk in a place and its share of the people there, in percent. */
    public record Share(String species, int percent) {}

    /**
     * A place a character could call home: its key ({@code town:<uuid>} for a town, {@code site:<id>} for a settlement
     * of the history), its name, where it stands, and its folk, largest share first.
     */
    public record Place(String key, String name, String dimension, int x, int z, List<Share> folk) {
        public Place {
            folk = List.copyOf(folk);
        }

        /** The share of {@code species} here, in percent; 0 when none live here. */
        public int share(String species) {
            return Folk.share(folk, species);
        }
    }

    /** The seed of a place's mix, from the world's seed and the place's own number. */
    public static long seed(long world, long place) {
        long h = world ^ SALT ^ place * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 33) * 0xFF51AFD7ED558CCDL;
        return h ^ h >>> 33;
    }

    /**
     * The folk of a place built by the people {@code culture}: a lead species of that people with no kin faction (a
     * faction's race never leads a town) holding 50 to 70 percent, and one to three others of any species sharing the
     * rest, each at least 5. The same seed and species always give the same mix.
     */
    public static List<Share> mix(long seed, String culture, Collection<Species> species) {
        List<Species> all = new ArrayList<>(species);
        if (all.isEmpty()) return List.of();
        all.sort(Comparator.comparing(Species::id));
        SplittableRandom rng = new SplittableRandom(seed);
        List<Species> leaders = all.stream().filter(s -> !s.hasKin() && s.culture() != null && s.culture().equals(culture)).toList();
        if (leaders.isEmpty()) leaders = all.stream().filter(s -> !s.hasKin()).toList();
        if (leaders.isEmpty()) leaders = all;
        Species lead = leaders.get(rng.nextInt(leaders.size()));
        int leadShare = 50 + 5 * rng.nextInt(5);
        List<Species> pool = new ArrayList<>(all);
        pool.remove(lead);
        int roll = rng.nextInt(6), others = Math.min(pool.size(), roll < 3 ? 1 : roll < 5 ? 2 : 3);
        List<Share> out = new ArrayList<>();
        out.add(new Share(lead.id(), others == 0 ? 100 : leadShare));
        int rest = 100 - leadShare, left = rest;
        int[] weights = new int[others];
        int total = 0;
        for (int i = 0; i < others; i++) total += weights[i] = 1 + rng.nextInt(3);
        for (int i = 0; i < others; i++) {
            Species s = pool.remove(rng.nextInt(pool.size()));
            int after = others - 1 - i;
            int share = after == 0 ? left : Math.max(5, Math.round(rest * weights[i] / (float) total / 5f) * 5);
            share = Math.min(share, left - 5 * after);
            out.add(new Share(s.id(), share));
            left -= share;
        }
        out.sort(Comparator.comparingInt(Share::percent).reversed());
        return List.copyOf(out);
    }

    /**
     * The folk of a place drawn to it by what stands there (a cavern town's deep peoples by its site, #2662): each
     * species weighted (0 or less: never), a lead drawn by weight among those with no kin faction holding 50 to 70
     * percent, and one to three others drawn by weight without repeats sharing the rest, each at least 5. Empty when no
     * species has weight; one with weight leads it alone. The same seed and weights always give the same mix.
     */
    public static List<Share> weighted(long seed, Map<Species, Integer> weights) {
        return weighted(seed, weights, null);
    }

    /**
     * As {@link #weighted(long, Map)}, with the lead already chosen (a cavern town's kit is cut for its lead people at
     * generation, #2759): {@code leader} leads when it has weight and no kin faction, else the lead is drawn as usual.
     * The draws are taken the same either way, so the others and the shares match the unled mix's stream.
     */
    public static List<Share> weighted(long seed, Map<Species, Integer> weights, String leader) {
        List<Species> pool = new ArrayList<>(weights.keySet().stream().filter(s -> weights.get(s) > 0).toList());
        if (pool.isEmpty()) return List.of();
        pool.sort(Comparator.comparing(Species::id));
        SplittableRandom rng = new SplittableRandom(seed);
        List<Species> leaders = pool.stream().filter(s -> !s.hasKin()).toList();
        Species drawn = draw(rng, leaders.isEmpty() ? pool : leaders, weights);
        Species lead = leaders.stream().filter(s -> s.id().equals(leader)).findFirst().orElse(drawn);
        pool.remove(lead);
        int leadShare = 50 + 5 * rng.nextInt(5);
        int roll = rng.nextInt(6), others = Math.min(pool.size(), roll < 3 ? 1 : roll < 5 ? 2 : 3);
        List<Share> out = new ArrayList<>();
        out.add(new Share(lead.id(), others == 0 ? 100 : leadShare));
        int rest = 100 - leadShare, left = rest, total = 0;
        List<Species> picked = new ArrayList<>();
        for (int i = 0; i < others; i++) {
            Species s = draw(rng, pool, weights);
            pool.remove(s);
            picked.add(s);
            total += weights.get(s);
        }
        for (int i = 0; i < others; i++) {
            Species s = picked.get(i);
            int after = others - 1 - i;
            int share = after == 0 ? left : Math.max(5, Math.round(rest * weights.get(s) / (float) total / 5f) * 5);
            share = Math.min(share, left - 5 * after);
            out.add(new Share(s.id(), share));
            left -= share;
        }
        out.sort(Comparator.comparingInt(Share::percent).reversed());
        return List.copyOf(out);
    }

    private static Species draw(SplittableRandom rng, List<Species> from, Map<Species, Integer> weights) {
        int sum = 0;
        for (Species s : from) sum += weights.get(s);
        int r = rng.nextInt(sum);
        for (Species s : from) {
            r -= weights.get(s);
            if (r < 0) return s;
        }
        return from.get(from.size() - 1);
    }

    /** The share of {@code species} in a mix, in percent; 0 when it has none. */
    public static int share(List<Share> mix, String species) {
        for (Share s : mix) if (s.species().equals(species)) return s.percent();
        return 0;
    }

    /**
     * The species of the next person to settle a place whose folk now number {@code counts}: the kind furthest below its
     * share of one more person. Empty when the mix is.
     */
    public static String next(List<Share> mix, Map<String, Integer> counts) {
        int n = counts.values().stream().mapToInt(Integer::intValue).sum();
        String best = "";
        long most = Long.MIN_VALUE;
        for (Share s : mix) {
            long behind = (long) s.percent() * (n + 1) - 100L * counts.getOrDefault(s.species(), 0);
            if (behind > most) {
                most = behind;
                best = s.species();
            }
        }
        return best;
    }

    /**
     * Up to {@code n} homes for a character of {@code species}: drawn at random by {@code seed} from the places where it is
     * a {@link #DECENT} share. A world with too few of those tops up with the places where most of its kind live.
     */
    public static List<Place> offer(Collection<Place> places, String species, long seed, int n) {
        List<Place> decent = new ArrayList<>(places.stream().filter(p -> p.share(species) >= DECENT)
                .sorted(Comparator.comparing(Place::key)).toList());
        Collections.shuffle(decent, new Random(seed));
        List<Place> out = new ArrayList<>(decent.subList(0, Math.min(n, decent.size())));
        if (out.size() < n) {
            places.stream().filter(p -> p.share(species) > 0 && p.share(species) < DECENT)
                    .sorted(Comparator.comparingInt((Place p) -> -p.share(species)).thenComparing(Place::key))
                    .limit(n - out.size()).forEach(out::add);
        }
        return List.copyOf(out);
    }
}
