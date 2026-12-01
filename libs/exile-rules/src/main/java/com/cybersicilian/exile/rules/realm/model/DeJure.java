package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The fixed map of what duchies and kingdoms could be, drawn at genesis: 3 to 6 adjoining lands per duchy, 2 to 5
 * duchies per kingdom. Its ids are reserved holding ids; a title exists only once someone creates it.
 */
public record DeJure(SortedMap<HoldingId, List<LandId>> duchies, SortedMap<HoldingId, List<HoldingId>> kingdoms) {
    public DeJure {
        duchies = Collections.unmodifiableSortedMap(new TreeMap<>(duchies));
        kingdoms = Collections.unmodifiableSortedMap(new TreeMap<>(kingdoms));
    }

    /** The lands of a de jure duchy or kingdom, sorted. */
    public List<LandId> lands(HoldingId title) {
        if (duchies.containsKey(title)) return duchies.get(title);
        List<LandId> out = new ArrayList<>();
        for (HoldingId d : kingdoms.getOrDefault(title, List.of())) out.addAll(duchies.get(d));
        Collections.sort(out);
        return out;
    }

    public Optional<HoldingId> duchyOf(LandId land) {
        for (var e : duchies.entrySet()) if (e.getValue().contains(land)) return Optional.of(e.getKey());
        return Optional.empty();
    }

    public Optional<HoldingId> kingdomOf(HoldingId duchy) {
        for (var e : kingdoms.entrySet()) if (e.getValue().contains(duchy)) return Optional.of(e.getKey());
        return Optional.empty();
    }

    public Rank rankOf(HoldingId title) {
        return kingdoms.containsKey(title) ? Rank.KINGDOM : Rank.DUCHY;
    }

    /** Every de jure title id, duchies first. */
    public List<HoldingId> titles() {
        List<HoldingId> out = new ArrayList<>(duchies.keySet());
        out.addAll(kingdoms.keySet());
        return out;
    }
}
