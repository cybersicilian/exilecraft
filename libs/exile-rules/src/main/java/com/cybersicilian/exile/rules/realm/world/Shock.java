package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;

/**
 * Something that falls on the realms from outside this season: a plague, a famine, a flood, the Starfall. {@code severity} is
 * permille: an extra death chance per person (plague, flood), or the share of seats struck (the Starfall). An empty land list
 * means everywhere.
 */
public record Shock(Kind kind, List<LandId> lands, int severity) {
    public enum Kind { PLAGUE, FAMINE, STARFALL, FLOOD }

    public Shock {
        lands = List.copyOf(lands);
    }

    public boolean covers(LandId land) {
        return lands.isEmpty() || lands.contains(land);
    }
}
