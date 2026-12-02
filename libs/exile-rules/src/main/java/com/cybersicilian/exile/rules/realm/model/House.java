package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

/** A family that holds (or once held) titles. Houses are never removed; an ended house keeps its row. */
public record House(HouseId id, CultureId culture, String nameKey, long bannerSeed, boolean player, int foundedTurn,
                    int endedTurn) {
    public boolean living() {
        return endedTurn == 0;
    }

    public House ended(int turn) {
        return new House(id, culture, nameKey, bannerSeed, player, foundedTurn, turn);
    }
}
