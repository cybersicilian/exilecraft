package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;

/** How an on-screen siege (an invasion near players) ended; it overrides the off-screen roll. */
public record SiegeOutcome(WarId war, TownId town, boolean attackerWon) {
}
