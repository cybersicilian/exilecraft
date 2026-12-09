package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.util.List;

/**
 * What the realm layer reads but never owns: the land, the towns' ledgers, the ties between towns, sieges fought
 * on-screen since the last turn, shocks, player orders and the players' companies. Lists are sorted by id (companies by
 * key, their members by character).
 */
public record WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                        List<Shock> shocks, List<PlayerOrder> orders, @Tree.Sparse List<CompanyView> companies) {
    public WorldView {
        lands = List.copyOf(lands);
        towns = List.copyOf(towns);
        ties = List.copyOf(ties);
        fought = List.copyOf(fought);
        shocks = List.copyOf(shocks);
        orders = List.copyOf(orders);
        companies = List.copyOf(companies);
    }

    /** A world without players' companies (histories, and readers older than them). */
    public WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                     List<Shock> shocks, List<PlayerOrder> orders) {
        this(lands, towns, ties, fought, shocks, orders, List.of());
    }

    public WorldView withTowns(List<TownView> t, List<TieView> tie) {
        return new WorldView(lands, t, tie, List.of(), List.of(), List.of(), companies);
    }

    public WorldView withShocks(List<Shock> s) {
        return new WorldView(lands, towns, ties, fought, s, orders, companies);
    }
}
