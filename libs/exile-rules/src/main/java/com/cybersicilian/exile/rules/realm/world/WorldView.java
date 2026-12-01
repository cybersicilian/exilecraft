package com.cybersicilian.exile.rules.realm.world;

import java.util.List;

/**
 * What the realm layer reads but never owns: the land, the towns' ledgers, the ties between towns, sieges fought
 * on-screen since the last turn, shocks and player orders. Lists are sorted by id.
 */
public record WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                        List<Shock> shocks, List<PlayerOrder> orders) {
    public WorldView {
        lands = List.copyOf(lands);
        towns = List.copyOf(towns);
        ties = List.copyOf(ties);
        fought = List.copyOf(fought);
        shocks = List.copyOf(shocks);
        orders = List.copyOf(orders);
    }

    public WorldView withTowns(List<TownView> t, List<TieView> tie) {
        return new WorldView(lands, t, tie, List.of(), List.of(), List.of());
    }

    public WorldView withShocks(List<Shock> s) {
        return new WorldView(lands, towns, ties, fought, s, orders);
    }
}
