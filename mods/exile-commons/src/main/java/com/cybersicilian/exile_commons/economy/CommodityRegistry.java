package com.cybersicilian.exile_commons.economy;

import static com.cybersicilian.exile_commons.economy.CommodityKind.CRAFTED;
import static com.cybersicilian.exile_commons.economy.CommodityKind.PEOPLES;
import static com.cybersicilian.exile_commons.economy.CommodityKind.REGIONAL;
import static com.cybersicilian.exile_commons.economy.CommodityKind.STAPLE;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The commodities in play. Defaults here; the mod replaces them from data on reload. */
public final class CommodityRegistry {
    private final Map<String, Commodity> byId = new LinkedHashMap<>();

    private WorkshopCatalog workshops = new WorkshopCatalog();

    public WorkshopCatalog workshops() { return workshops; }

    void workshops(WorkshopCatalog value) { workshops = java.util.Objects.requireNonNull(value); }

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
                .add(new Commodity("grain", 2, 0.5, true, Tier.HAMLET, STAPLE))
                .add(new Commodity("produce", 3, 0.3, true, Tier.HAMLET, STAPLE))
                .add(new Commodity("meat", 6, 0.2, true, Tier.HAMLET, STAPLE))
                .add(new Commodity("fish", 5, 0.2, true, Tier.HAMLET, REGIONAL))
                .add(new Commodity("meals", 15, 0.5, true, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("wool", 4, 0.05, false, Tier.HAMLET, REGIONAL))
                .add(new Commodity("timber", 3, 0.3, false, Tier.HAMLET, STAPLE))
                .add(new Commodity("stone", 2, 0.3, false, Tier.HAMLET, STAPLE))
                .add(new Commodity("ore", 8, 0.1, false, Tier.VILLAGE, REGIONAL))
                .add(new Commodity("ingots", 25, 0.1, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("cloth", 12, 0.05, false, Tier.VILLAGE, STAPLE))
                .add(new Commodity("glass", 6, 0.05, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("fuel", 4, 0.2, false, Tier.HAMLET, STAPLE))
                .add(new Commodity("tools", 60, 0.02, false, Tier.HAMLET, CRAFTED))
                .add(new Commodity("furniture", 80, 0.01, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("create_parts", 120, 0.02, false, Tier.TOWN, CRAFTED))
                .add(new Commodity("armor_parts", 150, 0.02, false, Tier.TOWN, CRAFTED))
                .add(new Commodity("blade_parts", 150, 0.02, false, Tier.TOWN, CRAFTED))
                .add(new Commodity("arrow_parts", 30, 0.05, false, Tier.HAMLET, CRAFTED))
                .add(new Commodity("flasks", 200, 0.01, false, Tier.TOWN, CRAFTED))
                .add(new Commodity("paper", 5, 0.02, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("deeds", 2_000, 0.0, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("resonance_goods", 1_000, 0.01, false, Tier.CITY, CRAFTED))
                // trade goods (#1422): a staple every town uses, regional goods, crafted wares, peoples' goods
                .add(new Commodity("salt", 3, 0.05, false, Tier.HAMLET, STAPLE))
                .add(new Commodity("hides", 5, 0.03, false, Tier.HAMLET, REGIONAL))
                .add(new Commodity("gems", 40, 0.005, false, Tier.TOWN, REGIONAL))
                .add(new Commodity("dyes", 4, 0.02, false, Tier.VILLAGE, CRAFTED))
                .add(new Commodity("books", 30, 0.005, false, Tier.TOWN, CRAFTED))
                .add(new Commodity("abyssal_goods", 90, 0.005, false, Tier.TOWN, PEOPLES))
                .add(new Commodity("grove_goods", 70, 0.005, false, Tier.TOWN, PEOPLES));
    }
}
