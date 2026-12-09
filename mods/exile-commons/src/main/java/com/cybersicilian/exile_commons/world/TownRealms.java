package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.world.FeederTree;
import java.util.List;
import java.util.UUID;

/**
 * The realms over Commons' towns, as the roads read them (Ian, 2026-12-03: "Settlements in the same realm should be
 * generally connected to each other, feeding in to the capital of the parent"). Each realm is a {@link FeederTree.Group}
 * of town ids: a barony's towns under its capital town, a duchy's baronies under the duchy's capital, up to the
 * independent holding. {@link TownLinks} opens a realm road along every feed. Legends' {@code realm/RealmRoads}
 * installs the live one while a world with a history is open; without it no town is in a realm, and links open only
 * between towns within reach, as before.
 */
@FunctionalInterface
public interface TownRealms {
    /** The independent realms over these towns, each with every town it holds; towns in no realm are left out. */
    List<FeederTree.Group<UUID>> realms(SettlementData data);

    /** No realms. */
    TownRealms NONE = data -> List.of();
}
