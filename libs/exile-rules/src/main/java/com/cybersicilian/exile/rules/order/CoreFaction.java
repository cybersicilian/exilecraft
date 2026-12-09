package com.cybersicilian.exile.rules.order;

import com.cybersicilian.exile.rules.judge.Json;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A core faction as data (docs/factions.md § The four, § Joining and ranks, #2112): the Crown, the Starwatch, the
 * Hollowed and the living Vigil. Unlike the peoples (Legends {@code legends/factions/}, a town's standing with an
 * invasion force), a core faction is joined by a character: standing and rank are kept per character
 * ({@link CoreStandings}). Read from Exile Legends {@code legends/core_factions/<id>.json}. Pure data, no Minecraft.
 *
 * @param id       the faction id, the same as its order file's ({@code legends/orders/<id>.json})
 * @param people   the peoples' faction file it fronts, if any ({@code exile_legends:hollowed}), else empty
 * @param ranks    ranks 1 to 4 in order, each with its title, its power and the standing it needs
 * @param stock    the quartermaster's goods, each opening at a rank
 * @param oaths    the ways a character swears to a faction locked to towns (the Hollowed); empty for one joined freely
 * @param hidden   members carry a mark only another member, or the law's inquiry, can see (the Vigil)
 */
public record CoreFaction(String id, String people, List<Rank> ranks, List<Stock> stock, List<Oath> oaths,
                          boolean hidden) {
    /** The highest rank: who leads the faction. */
    public static final int LEAD = 4;

    /**
     * One rank: its title's text key, the power it gives (an id of a power the pack already has: {@code tolls_waived},
     * {@code envoy}, {@code rumour_letters}, {@code command_squads} and so on, read by the adapter) and the standing a
     * character must keep to use it.
     */
    public record Rank(int level, String title, String power, int standing) {
    }

    /** A quartermaster's good, an item id (a prefab), open from a rank. */
    public record Stock(String item, int rank) {
    }

    /** How a character swears to a faction that stays locked to towns (docs/factions.md § Joining and ranks). */
    public enum Oath {
        /** A kin species of the faction (Illager for the Hollowed). */
        KINSHIP,
        /** Walking in with the defector (#557). */
        DEFECTOR,
        /** A bargain struck at the faction's seat. */
        BARGAIN
    }

    public CoreFaction {
        ranks = List.copyOf(ranks);
        stock = List.copyOf(stock);
        oaths = List.copyOf(oaths);
        if (ranks.size() != LEAD) throw new IllegalArgumentException(id + ": " + LEAD + " ranks, not " + ranks.size());
        for (int i = 0; i < ranks.size(); i++) {
            Rank r = ranks.get(i);
            if (r.level() != i + 1) throw new IllegalArgumentException(id + ": rank " + r.level() + " out of order");
            if (r.title().isEmpty() || r.power().isEmpty()) throw new IllegalArgumentException(id + ": rank " + r.level()
                    + " needs a title and a power");
            if (i > 0 && r.standing() < ranks.get(i - 1).standing()) {
                throw new IllegalArgumentException(id + ": rank " + r.level() + " needs less standing than the one below");
            }
        }
        for (Stock s : stock) {
            if (s.rank() < 1 || s.rank() > LEAD) throw new IllegalArgumentException(id + ": " + s.item() + " at rank "
                    + s.rank());
        }
    }

    /** True for a faction a character swears to rather than joins (the Hollowed). */
    public boolean sworn() {
        return !oaths.isEmpty();
    }

    public Rank rank(int level) {
        return ranks.get(level - 1);
    }

    /** The goods open at a rank (0 for none). */
    public List<String> stockAt(int rank) {
        return stock.stream().filter(s -> s.rank() <= rank).map(Stock::item).toList();
    }

    /** Reads one file. */
    public static CoreFaction parse(String id, String json) {
        Map<String, Object> o = obj(Json.parse(json));
        List<Rank> ranks = new ArrayList<>();
        int level = 1;
        for (Object x : list(o.get("ranks"))) {
            Map<String, Object> r = obj(x);
            ranks.add(new Rank(level++, str(r, "title"), str(r, "power"), num(r.get("standing"))));
        }
        List<Stock> stock = list(o.get("stock")).stream().map(x -> {
            Map<String, Object> s = obj(x);
            return new Stock(str(s, "item"), num(s.get("rank")));
        }).toList();
        List<Oath> oaths = list(o.get("oaths")).stream().map(x -> Oath.valueOf(String.valueOf(x))).toList();
        return new CoreFaction(id, Optional.ofNullable(o.get("people")).map(String::valueOf).orElse(""), ranks, stock,
                oaths, Boolean.TRUE.equals(o.get("hidden")));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object v) {
        if (!(v instanceof Map<?, ?> m)) throw new IllegalArgumentException(v + " is not an object");
        return (Map<String, Object>) m;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object v) {
        if (v == null) return List.of();
        if (!(v instanceof List<?> l)) throw new IllegalArgumentException(v + " is not a list");
        return (List<Object>) l;
    }

    private static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (!(v instanceof String s)) throw new IllegalArgumentException("missing " + k);
        return s;
    }

    private static int num(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }
}
