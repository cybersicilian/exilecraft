package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Lookups over the site ledger of one frozen state: a site by id, the sites on a land, the settlement there. */
public final class Sites {
    private final Map<Integer, Site> byId = new HashMap<>();
    private final Map<Integer, List<Site>> byLand = new HashMap<>();
    private final Map<Integer, List<Site>> byHouse = new HashMap<>();

    public Sites(List<Site> all) {
        for (Site s : all) {
            byId.put(s.id().v(), s);
            byLand.computeIfAbsent(s.land().v(), k -> new ArrayList<>()).add(s);
            s.house().ifPresent(h -> byHouse.computeIfAbsent(h.v(), k -> new ArrayList<>()).add(s));
        }
    }

    public Site get(SiteId id) {
        return byId.get(id.v());
    }

    /** The sites on a land, oldest first. */
    public List<Site> on(LandId land) {
        return byLand.getOrDefault(land.v(), List.of());
    }

    /** Where the land's events happen ({@link Site#dwelling()}); of equals, the newest. */
    public Optional<Site> dwelling(LandId land) {
        Site best = null;
        for (Site s : on(land)) {
            if (s.dwelling() >= 0 && (best == null || s.dwelling() <= best.dwelling())) best = s;
        }
        return Optional.ofNullable(best);
    }

    /** The sites a house built, oldest first. */
    public List<Site> builtBy(HouseId house) {
        return byHouse.getOrDefault(house.v(), List.of());
    }

    /** The house's standing site of this kind (an order's house, a camp), the oldest if it has several. */
    public Optional<Site> of(HouseId house, Site.Kind kind) {
        return builtBy(house).stream().filter(s -> s.kind() == kind && s.standing()).findFirst();
    }

    /** The site this plan names, if it is made already. */
    public Optional<Site> find(Site.Plan p) {
        return on(p.land()).stream().filter(p::is).findFirst();
    }
}
