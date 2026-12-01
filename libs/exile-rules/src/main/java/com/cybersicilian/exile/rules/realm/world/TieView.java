package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.TownId;

/** Standing between two towns, -100..100, a &lt; b (Legends' {@code relief.TownTies}). */
public record TieView(TownId a, TownId b, int standing) {
}
