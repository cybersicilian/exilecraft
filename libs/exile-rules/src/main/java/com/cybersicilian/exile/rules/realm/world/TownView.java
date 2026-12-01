package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;

/**
 * A settlement's ledger in aggregate (Commons maps {@code Settlement} to this). Fed and mood are permille; walls
 * 0..3; {@code nearPlayers} means a siege here is fought on-screen.
 */
public record TownView(TownId id, LandId land, TownRank rank, int population, long treasuryCopper, long incomeCopper,
                       int fedPermille, int moodPermille, int guards, int walls, int stockDays, boolean player,
                       boolean nearPlayers) {
}
