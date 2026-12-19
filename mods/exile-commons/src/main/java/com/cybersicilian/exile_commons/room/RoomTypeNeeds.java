package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTraits;
import com.cybersicilian.exile.rules.RoomTyper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What each room type asks of a room, as a checklist the room card shows (+ has, x lacks): what an untyped room could
 * become and what it lacks, and what a typed room also reads as. The checks say in plain words what
 * {@link RoomTypeRules} scores; they decide nothing. Names are {@code exile_commons.room_need.<id>}.
 */
public final class RoomTypeNeeds {
    /** A second type this near the room's own score (as a share of it) splits the room's use. */
    public static final double CLOSE_SHARE = 0.75;

    /** @param passive met by leaving something out (no bar, small enough, lit): never on its own a reason to list the type */
    record Need(String id, Predicate<RoomSummary> has, boolean passive) {
        RoomTyper.Check check(RoomSummary room) { return new RoomTyper.Check("exile_commons.room_need." + id, has.test(room)); }
    }

    /** Ids of the passive needs. */
    private static final java.util.Set<String> PASSIVE = java.util.Set.of("no_bar", "small", "kept_light", "big_hall");

    private static final Map<RoomType, List<Need>> NEEDS = new EnumMap<>(RoomType.class);

    private static Need n(String id, Predicate<RoomSummary> has) { return new Need(id, has, PASSIVE.contains(id)); }

    private static Need count(String category, int at) { return n(at == 1 ? category : category + "_" + at, r -> r.count(category) >= at); }

    private static Need trait(String id, String trait) { return n(id, r -> r.trait(trait) > 0); }

    static {
        NEEDS.put(RoomType.BEDROOM, List.of(count("bed", 1)));
        NEEDS.put(RoomType.KITCHEN, List.of(n("stove", r -> r.count("stove") > 0 || r.count("hearth") > 0 && r.count("pot") > 0 || r.hasAnyWork("smoker")
                || r.hasAnyWork("farmersdelight:stove") || r.trait(RoomTraits.workroom("kitchen")) > 0), count("counter", 1)));
        NEEDS.put(RoomType.TAVERN, List.of(count("bar", 1), count("table", 1), count("seat", 4)));
        NEEDS.put(RoomType.WORKSHOP, List.of(n("workbench", r -> r.count("workbench") + r.count("anvil") > 0
                || r.hasAnyWork("create:") || r.hasAnyWork("tconstruct:"))));
        NEEDS.put(RoomType.FARMHOUSE, List.of(n("composter", r -> r.count("composter") + r.count("trough") > 0), n("crops", r -> r.crops() > 0 || r.count("fodder") > 0)));
        NEEDS.put(RoomType.STOREHOUSE, List.of(n("storage_3", r -> r.count("storage") + r.count("crate") >= 3)));
        NEEDS.put(RoomType.SHOP, List.of(count("counter", 1), n("display", r -> r.count("display") + r.count("register") > 0)));
        NEEDS.put(RoomType.STUDY, List.of(n("desk", r -> r.count("desk") > 0 || r.hasAnyWork("lectern")), count("shelf", 1)));
        NEEDS.put(RoomType.SHRINE, List.of(count("altar", 1)));
        NEEDS.put(RoomType.CLINIC, List.of(n("basin", r -> r.count("basin") + r.count("flask_shelf") > 0), count("bed", 1)));
        NEEDS.put(RoomType.GUARDHOUSE, List.of(count("weapon_rack", 1), count("armor_stand", 1)));
        NEEDS.put(RoomType.TOWN_HALL, List.of(n("town_ledger", r -> r.count("town_ledger") > 0 || r.has("exile_commons:town_ledger")),
                // a meeting table: one made as such, or any table with two seats at it (a generated Town Hall's, Ian 2026-12-11)
                n("meeting_table", r -> r.count("meeting_table") > 0 || r.count("table") > 0 && r.count("seat") >= 2)));
        NEEDS.put(RoomType.GRAVE, List.of(count("coffin", 1), count("headstone", 1), n("kept_light", r -> r.light() >= 4)));
        NEEDS.put(RoomType.TOMB, List.of(count("coffin", 2), count("headstone", 1), n("kept_light", r -> r.light() >= 4)));
        NEEDS.put(RoomType.COMMAND_POST, List.of(count("command_post", 1)));
        NEEDS.put(RoomType.MARKET_HALL, List.of(count("trading_post", 1), n("big_hall", r -> r.volume() >= RoomTypeRules.MARKET_HALL_MIN_VOLUME)));
        NEEDS.put(RoomType.MUSEUM, List.of(n("exhibits_2", r -> r.count("trophy") + r.count("fish_mount") + r.count("fossil") + r.count("photo") >= 2)));
        NEEDS.put(RoomType.CELL, List.of(count("bed", 1), n("iron_bars", r -> r.materials().getOrDefault("iron_bars", 0) >= RoomTypeRules.CELL_MIN_BARS
                || r.materials().containsKey("iron_door")), n("small", r -> r.volume() <= RoomTypeRules.CELL_MAX_VOLUME)));
        NEEDS.put(RoomType.SMITHY, List.of(trait("smithy_station", RoomTraits.workroom("smithy"))));
        NEEDS.put(RoomType.JOINERY, List.of(trait("joinery_station", RoomTraits.workroom("joinery"))));
        NEEDS.put(RoomType.APOTHECARY, List.of(trait("apothecary_station", RoomTraits.workroom("apothecary"))));
        NEEDS.put(RoomType.LABORATORY, List.of(trait("lab_station", RoomTraits.workroom("lab"))));
        NEEDS.put(RoomType.WEAVING_ROOM, List.of(trait("textile_station", RoomTraits.workroom("textile"))));
        NEEDS.put(RoomType.GREENHOUSE, List.of(n("crops_4", r -> r.crops() >= RoomTypeRules.GREENHOUSE_MIN_CROPS),
                n("grow_light", r -> r.trait(RoomTraits.GROW_LIT) > 0 || r.windows() >= RoomTypeRules.GLASSHOUSE_MIN_WINDOWS)));
        NEEDS.put(RoomType.CLEAN_ROOM, List.of(trait("clean", RoomTraits.CLEAN)));
        NEEDS.put(RoomType.APIARY, List.of(trait("hive", RoomTraits.HIVE)));
        NEEDS.put(RoomType.COLD_STORE, List.of(trait("keeps_cold", RoomTraits.COLD_STORE), n("storage", r -> r.count("storage") + r.count("food_storage") > 0)));
        NEEDS.put(RoomType.DINING_ROOM, List.of(count("table", 1), count("seat", 2), count("tableware", 1), n("no_bar", r -> r.count("bar") == 0)));
        NEEDS.put(RoomType.LIBRARY, List.of(count("shelf", RoomTypeRules.LIBRARY_MIN_SHELVES), count("seat", 1)));
        NEEDS.put(RoomType.BATHROOM, List.of(count("sink", 1), count("toilet", 1)));
        NEEDS.put(RoomType.STABLE, List.of(n("animals_2", r -> r.trait(RoomTraits.ANIMAL) >= 2), count("trough", 1)));
        for (RoomType t : RoomCatalog.types()) {
            NEEDS.put(t, RoomCatalog.get(t).needs().stream().map(e -> new Need(e.getKey(), e.getValue(), false)).toList());
        }
    }

    private RoomTypeNeeds() {}

    /** The checklist of one type for this room; empty for a type with none (a mine, unknown). */
    public static List<RoomTyper.Check> checks(RoomType type, RoomSummary room) {
        return NEEDS.getOrDefault(type, List.of()).stream().map(n -> n.check(room)).toList();
    }

    /**
     * The types nearest this room besides {@code own}, nearest first: most of their checklist met, then the higher
     * score. A type with no piece of its checklist met is left out (leaving a bar out makes nothing a dining room). A
     * mine is never something to become.
     */
    public static List<RoomTyper.Progress> progress(RoomSummary room, RoomType own, int limit) {
        RoomTypeRules.Verdict v = RoomTypeRules.classify(room);
        double ownScore = v.ranked().stream().filter(s -> s.type() == own).mapToDouble(RoomTypeRules.Score::score).findFirst().orElse(0);
        List<RoomTyper.Progress> out = new ArrayList<>();
        for (RoomTypeRules.Score s : v.ranked()) {
            if (s.type() == own || !NEEDS.containsKey(s.type())) continue;
            List<Need> needs = NEEDS.get(s.type());
            if (needs.stream().noneMatch(n -> !n.passive() && n.has().test(room))) continue;
            List<RoomTyper.Check> checks = checks(s.type(), room);
            boolean close = own != RoomType.UNKNOWN && ownScore >= RoomTypeRules.MIN_SCORE && s.score() >= ownScore * CLOSE_SHARE;
            out.add(new RoomTyper.Progress(s.type().id(), s.score(), close, checks));
        }
        out.sort(Comparator.comparingDouble((RoomTyper.Progress p) -> -(double) p.done() / p.checks().size())
                .thenComparingDouble(p -> -p.score()));
        return out.subList(0, Math.min(limit, out.size()));
    }
}
