package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.realm.model.Rank;

import java.util.List;

/**
 * A people's words for its titles and its naming stock, all lang keys or plain words in the Starfall voice. The core
 * only picks entries by seeded index; the glue renders them.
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
}
