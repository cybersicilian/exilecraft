package com.cybersicilian.exile_commons.economy;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The commodities in play. Defaults here; the mod replaces them from data on reload. */
public final class CommodityRegistry {
    private final Map<String, Commodity> byId = new LinkedHashMap<>();

    public CommodityRegistry add(Commodity c) {
        byId.put(c.id(), c);
        return this;
    }

    public Optional<Commodity> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Commodity require(String id) {
        Commodity c = byId.get(id);
        if (c == null) {
            throw new IllegalArgumentException("unknown commodity " + id);
        }
        return c;
    }

    public Collection<Commodity> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    /** The plan's starting commodity list, prices in copper. */
    public static CommodityRegistry defaults() {
        return new CommodityRegistry()
                .add(new Commodity("grain", 2, 0.5, true, Tier.HAMLET))
                .add(new Commodity("produce", 3, 0.3, true, Tier.HAMLET))
                .add(new Commodity("meat", 6, 0.2, true, Tier.HAMLET))
                .add(new Commodity("fish", 5, 0.2, true, Tier.HAMLET))
                .add(new Commodity("meals", 15, 0.5, true, Tier.VILLAGE))
                .add(new Commodity("wool", 4, 0.05, false, Tier.HAMLET))
                .add(new Commodity("timber", 3, 0.3, false, Tier.HAMLET))
                .add(new Commodity("stone", 2, 0.3, false, Tier.HAMLET))
                .add(new Commodity("ore", 8, 0.1, false, Tier.VILLAGE))
                .add(new Commodity("ingots", 25, 0.1, false, Tier.VILLAGE))
                .add(new Commodity("cloth", 12, 0.05, false, Tier.VILLAGE))
                .add(new Commodity("glass", 6, 0.05, false, Tier.VILLAGE))
                .add(new Commodity("fuel", 4, 0.2, false, Tier.HAMLET))
                .add(new Commodity("tools", 60, 0.02, false, Tier.HAMLET))
                .add(new Commodity("furniture", 80, 0.01, false, Tier.VILLAGE))
                .add(new Commodity("create_parts", 120, 0.02, false, Tier.TOWN))
                .add(new Commodity("armor_parts", 150, 0.02, false, Tier.TOWN))
                .add(new Commodity("blade_parts", 150, 0.02, false, Tier.TOWN))
                .add(new Commodity("arrow_parts", 30, 0.05, false, Tier.HAMLET))
                .add(new Commodity("flasks", 200, 0.01, false, Tier.TOWN))
                .add(new Commodity("paper", 5, 0.02, false, Tier.VILLAGE))
                .add(new Commodity("deeds", 2_000, 0.0, false, Tier.VILLAGE))
                .add(new Commodity("resonance_goods", 1_000, 0.01, false, Tier.CITY));
    }
}
