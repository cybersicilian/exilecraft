package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.realm.model.Rank;

import java.util.Collection;
import java.util.List;

/**
 * A people's words for its titles and its naming stock, all lang keys or plain words in the Starfall voice. The core
 * picks entries by seeded index and stores the picked entry itself (a person's {@code given}, a house's
 * {@code nameKey}), so a later change to these lists never renames anyone; the glue renders what is stored.
 */
public record RankNames(String barony, String duchy, String kingdom, String baron, String duke, String king,
                        List<String> given, List<String> houses) {
    public RankNames {
        given = List.copyOf(given);
        houses = List.copyOf(houses);
    }

    public String title(Rank r) {
        return switch (r) {
            case BARONY -> barony;
            case DUCHY -> duchy;
            case KINGDOM -> kingdom;
        };
    }

    public String ruler(Rank r) {
        return switch (r) {
            case BARONY -> baron;
            case DUCHY -> duke;
            case KINGDOM -> king;
        };
    }

    /** The given name at a seeded pick (any int; wrapped onto the list), or "" when the people has none. */
    public String givenAt(int pick) {
        return given.isEmpty() ? "" : given.get(Math.floorMod(pick, given.size()));
    }

    /**
     * A house key {@code house.<name>} no house in {@code used} bears, walking on from the seeded pick. When every
     * name is taken it is the first free cadet key {@code house.<name>.<n>} (n ≥ 2): the nth house of that name.
     */
    public String houseKey(int pick, Collection<String> used) {
        List<String> stock = houses.isEmpty() ? List.of("nameless") : houses;
        for (int n = 1; ; n++) {
            for (int i = 0; i < stock.size(); i++) {
                String key = "house." + stock.get(Math.floorMod(pick + i, stock.size())) + (n == 1 ? "" : "." + n);
                if (!used.contains(key)) return key;
            }
        }
    }
}
