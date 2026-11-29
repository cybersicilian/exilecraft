package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The reeve and their asks (Living world, idea 9). From village tier up the town picks a reeve: the townsperson
 * best thought of, by players and by their neighbours. The reeve posts up to {@link #MAX_ASKS} asks for what the
 * town is actually short of (commodity stock below Commons' target). Pure Java.
 */
public final class ReeveRules {
    public static final int MAX_ASKS = 3;
    /** Days an ask stands before it lapses. */
    public static final int ASK_DAYS = 8;
    public static final int MIN_AMOUNT = 4;
    public static final int MAX_AMOUNT = 64;
    /** A neighbour's tie counts this much toward being picked, next to players' regard. */
    public static final int TIE_WEIGHT = 5;

    private ReeveRules() {}

    public static boolean hasReeve(Settlement s) {
        return s.tier.ordinal() >= Tier.VILLAGE.ordinal();
    }

    /**
     * The reeve: the highest sum of players' warm regard (positive relationships) plus {@link #TIE_WEIGHT} per tie
     * to a neighbour. The sitting reeve keeps the post on a tie. Empty below village tier or with nobody in town.
     */
    public static Optional<UUID> pickReeve(Settlement s, Map<UUID, Integer> tiesByPerson, UUID sitting) {
        if (!hasReeve(s) || s.people.isEmpty()) return Optional.empty();
        Comparator<Townsperson> by = Comparator.comparingInt((Townsperson p) -> score(p, tiesByPerson))
                .thenComparing(p -> p.id.equals(sitting))
                .thenComparing(p -> p.id, Comparator.reverseOrder());
        return s.people.stream().max(by).map(p -> p.id);
    }

    static int score(Townsperson p, Map<UUID, Integer> ties) {
        int regard = p.relationships.values().stream().mapToInt(v -> Math.max(0, v)).sum();
        return regard + TIE_WEIGHT * ties.getOrDefault(p.id, 0);
    }

    /** What the town is short of, worst first: commodities it wants (target above zero) held below target. */
    public static List<String> shortages(Settlement s, CommodityRegistry goods) {
        record Short(String id, double ratio) {}
        List<Short> out = new ArrayList<>();
        for (Commodity c : goods.all()) {
            double target = s.target(c);
            if (target <= 0) continue;
            double have = s.market.stock(c.id());
            if (have < target) out.add(new Short(c.id(), have / target));
        }
        out.sort(Comparator.comparingDouble(Short::ratio).thenComparing(Short::id));
        return out.stream().map(Short::id).collect(Collectors.toList());
    }

    /** How many to ask for: the shortfall rounded up to a multiple of four, between four and sixty-four. */
    public static int amount(Settlement s, Commodity c) {
        double shortfall = s.target(c) - s.market.stock(c.id());
        int n = (int) Math.ceil(Math.max(0, shortfall) / 4.0) * 4;
        return Math.max(MIN_AMOUNT, Math.min(MAX_AMOUNT, n));
    }

    /**
     * Posts new asks for the worst shortages not already asked for, until {@code MAX_ASKS} stand. Returns the new
     * ones (the caller adds them to the board).
     */
    public static List<Ask> post(Settlement s, CommodityRegistry goods, List<Ask> open, long day, Supplier<String> ids) {
        List<Ask> made = new ArrayList<>();
        if (!hasReeve(s)) return made;
        Set<String> asked = open.stream().map(a -> a.commodity).collect(Collectors.toSet());
        int room = MAX_ASKS - open.size();
        for (String id : shortages(s, goods)) {
            if (room <= 0) break;
            if (asked.contains(id)) continue;
            Commodity c = goods.require(id);
            made.add(new Ask(ids.get(), s.id, id, amount(s, c), day, day + ASK_DAYS));
            room--;
        }
        return made;
    }

    /** Takes up to {@code offered} units toward an ask; returns how many it took. */
    public static int deliver(Ask ask, int offered) {
        int took = Math.max(0, Math.min(offered, ask.remaining()));
        ask.delivered += took;
        return took;
    }

    private static final String[] ONES = {"no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty",
            "ninety"};

    /** A count in words, as a notice is written: "twelve", "twenty-four". Past ninety-nine, digits. */
    public static String words(int n) {
        if (n < 0 || n > 99) return Integer.toString(n);
        if (n < 20) return ONES[n];
        return TENS[n / 10] + (n % 10 == 0 ? "" : "-" + ONES[n % 10]);
    }
}
