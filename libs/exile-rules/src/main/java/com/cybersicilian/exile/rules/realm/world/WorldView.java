package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.util.List;

/**
 * What the realm layer reads but never owns: the land, the towns' ledgers, the ties between towns, sieges fought
 * on-screen since the last turn, shocks, player orders, the players' companies, the deeds players did in
 * undertakings since the last turn (#1662) and the gifts given between houses since then (#1918). Lists are sorted by
 * id (companies by key, their members by character, deeds by {@link PlayerDeed#ORDER}, gifts by {@link Gift#ORDER}).
 */
public record WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                        List<Shock> shocks, List<PlayerOrder> orders, @Tree.Sparse List<CompanyView> companies,
                        @Tree.Sparse List<PlayerDeed> deeds, @Tree.Sparse List<Gift> gifts) {
    public WorldView {
        lands = List.copyOf(lands);
        towns = List.copyOf(towns);
        ties = List.copyOf(ties);
        fought = List.copyOf(fought);
        shocks = List.copyOf(shocks);
        orders = List.copyOf(orders);
        companies = List.copyOf(companies);
        deeds = deeds.stream().sorted(PlayerDeed.ORDER).toList();
        gifts = gifts.stream().sorted(Gift.ORDER).toList();
    }

    /** A world without gifts. */
    public WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                     List<Shock> shocks, List<PlayerOrder> orders, List<CompanyView> companies, List<PlayerDeed> deeds) {
        this(lands, towns, ties, fought, shocks, orders, companies, deeds, List.of());
    }

    /** A world without players' deeds. */
    public WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                     List<Shock> shocks, List<PlayerOrder> orders, List<CompanyView> companies) {
        this(lands, towns, ties, fought, shocks, orders, companies, List.of(), List.of());
    }

    /** A world without players' companies (histories, and readers older than them). */
    public WorldView(List<Land> lands, List<TownView> towns, List<TieView> ties, List<SiegeOutcome> fought,
                     List<Shock> shocks, List<PlayerOrder> orders) {
        this(lands, towns, ties, fought, shocks, orders, List.of(), List.of(), List.of());
    }

    /** The next season's view: the same land and companies, with what was fought, ordered, done and given read already. */
    public WorldView withTowns(List<TownView> t, List<TieView> tie) {
        return new WorldView(lands, t, tie, List.of(), List.of(), List.of(), companies, List.of(), List.of());
    }

    public WorldView withShocks(List<Shock> s) {
        return new WorldView(lands, towns, ties, fought, s, orders, companies, deeds, gifts);
    }

    /** The same season with these deeds of players' to read. */
    public WorldView withDeeds(List<PlayerDeed> d) {
        return new WorldView(lands, towns, ties, fought, shocks, orders, companies, d, gifts);
    }

    /** The same season with these gifts between houses to read. */
    public WorldView withGifts(List<Gift> g) {
        return new WorldView(lands, towns, ties, fought, shocks, orders, companies, deeds, g);
    }
}
