package com.cybersicilian.exile.rules.realm.codec;

import com.cybersicilian.exile.rules.realm.RealmVersion;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.TurnResult;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The realm records as a {@code Map<String,Object>} tree, for Legends' NBT and the simulation server (#1442). Decoding
 * migrates old versions forward and rejects a state whose lists are out of order.
 */
public final class RealmCodec {
    private RealmCodec() {
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> encode(RealmState s) {
        return (Map<String, Object>) Tree.encode(s);
    }

    public static RealmState decode(Map<String, Object> tree) {
        return ((RealmState) Tree.decode(migrate(tree), RealmState.class)).checkSorted();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> encode(WorldView w) {
        return (Map<String, Object>) Tree.encode(w);
    }

    public static WorldView decodeWorld(Map<String, Object> tree) {
        Map<String, Object> t = new LinkedHashMap<>(tree);
        t.putIfAbsent("deeds", List.of());
        return (WorldView) Tree.decode(t, WorldView.class);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> encode(TurnConfig c) {
        return (Map<String, Object>) Tree.encode(c);
    }

    public static TurnConfig decodeConfig(Map<String, Object> tree) {
        Map<String, Object> t = new LinkedHashMap<>(tree);
        t.putIfAbsent("beasts", List.of());
        return (TurnConfig) Tree.decode(t, TurnConfig.class);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> encode(TurnResult r) {
        return (Map<String, Object>) Tree.encode(r);
    }

    @SuppressWarnings("unchecked")
    public static TurnResult decodeResult(Map<String, Object> tree) {
        Map<String, Object> t = new LinkedHashMap<>(tree);
        t.put("next", migrate((Map<String, Object>) tree.get("next")));
        TurnResult r = (TurnResult) Tree.decode(t, TurnResult.class);
        r.next().checkSorted();
        return r;
    }

    /**
     * Brings an old tree to {@link RealmVersion#CURRENT}. Version 0 predates elevation: its holdings lack
     * {@code outgrowSeasons}, which starts at 0. Version 1 predates regnal names: its people and lineages lack
     * {@code ordinal}, and each was the first of its name. Version 2 predates the site ledger: it starts with none.
     * Version 3 predates site names: its sites bore none. Version 4 predates beasts: it knows none (and a config from
     * then has no roster). Version 5 predates plots: nobody was plotting.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> migrate(Map<String, Object> tree) {
        int version = ((Number) tree.getOrDefault("version", 0)).intValue();
        if (version > RealmVersion.CURRENT) throw new IllegalArgumentException("realm data from a newer version");
        Map<String, Object> t = new LinkedHashMap<>(tree);
        if (version < 1) {
            t.put("holdings", withDefault(t.get("holdings"), "outgrowSeasons", 0));
        }
        if (version < 2) {
            for (String list : List.of("people", "lineages")) t.put(list, withDefault(t.get(list), "ordinal", 1));
        }
        if (version < 3) t.putIfAbsent("sites", List.of());
        if (version < 4) t.put("sites", withDefault(t.get("sites"), "names", List.of()));
        if (version < 5) t.putIfAbsent("beasts", List.of());
        if (version < 6) t.putIfAbsent("plots", List.of());
        t.put("version", RealmVersion.CURRENT);
        return t;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> withDefault(Object rows, String field, Object value) {
        List<Object> out = new ArrayList<>();
        for (Object o : rows == null ? List.of() : (List<Object>) rows) {
            Map<String, Object> m = new LinkedHashMap<>((Map<String, Object>) o);
            m.putIfAbsent(field, value);
            out.add(m);
        }
        return out;
    }
}
