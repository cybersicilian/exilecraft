package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.realm.model.Rank;

import java.util.Collection;
import java.util.List;

/**
 * A people's words for its titles and its naming stock, all lang keys or plain words in the Starfall voice. The core
 * picks entries by seeded index and stores the picked entry itself (a person's {@code given}, a house's
 * {@code nameKey}), so a later change to these lists never renames anyone; the glue renders what is stored.
 *
 * <p>{@code houses} are the founding names; once they are all borne, a new house's name is coined from
 * {@code houseHeads} and {@code houseTails} joined ({@code Hart} + {@code moor}, {@code the Ashen } + {@code Lantern}),
 * so a house never carries a number.
 */
public record RankNames(String barony, String duchy, String kingdom, String baron, String duke, String king,
                        List<String> given, List<String> houses, List<String> houseHeads, List<String> houseTails) {
    public RankNames {
        given = List.copyOf(given);
        houses = List.copyOf(houses);
        houseHeads = List.copyOf(houseHeads);
        houseTails = List.copyOf(houseTails);
        if (houseHeads.isEmpty() || houseTails.isEmpty()) throw new IllegalArgumentException("a people coins names");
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
     * The first given name, walking on from the seeded pick, that no {@code living} member bears: a name the house
     * has never {@code borne} first, then one it has (that bearer gets an ordinal), then the pick itself.
     */
    public String givenFree(int pick, Collection<String> living, Collection<String> borne) {
        for (Collection<String> also : List.of(borne, List.<String>of())) {
            for (int i = 0; i < given.size(); i++) {
                String g = givenAt(pick + i);
                if (!living.contains(g) && !also.contains(g)) return g;
            }
        }
        return givenAt(pick);
    }

    /**
     * A house key {@code house.<name>} no house in {@code used} bears: a founding name walking on from the seeded
     * pick, else a coined head-and-tail name walking the pairs from the pick, else (tables exhausted) two coined
     * names joined, as an old house joins two lines ({@code Hartmoor-Coldfell}).
     */
    public String houseKey(int pick, Collection<String> used) {
        for (int i = 0; i < houses.size(); i++) {
            String key = "house." + houses.get(Math.floorMod(pick + i, houses.size()));
            if (!used.contains(key)) return key;
        }
        int h = houseHeads.size();
        int t = houseTails.size();
        for (int i = 0; i < h * t; i++) {
            int k = Math.floorMod(pick + i * 7919, h * t); // a stride coprime with most tables walks every pair
            String key = "house." + coin(k / t, k % t);
            if (!used.contains(key)) return key;
        }
        for (long i = 0; ; i++) {
            int a = (int) Math.floorMod(pick + i, (long) h * t);
            int b = (int) Math.floorMod(pick + i / ((long) h * t) + 1, (long) h * t);
            String key = "house." + coin(a / t, a % t) + "-" + coin(b / t, b % t);
            if (!used.contains(key)) return key;
        }
    }

    private String coin(int head, int tail) {
        return houseHeads.get(head) + houseTails.get(tail);
    }
}
