package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTraits;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rule-based room typing from furniture, work blocks and make-up. Decides most rooms; only close calls go to
 * the judge. Weights are per furniture category (Core's furniture table) and per work-block id fragment.
 */
public final class RoomTypeRules {
    /** A clear winner needs at least this score... */
    public static final double MIN_SCORE = 4.0;
    /** ...and this lead over the runner-up, as a share of its own score (at least 2 points). */
    public static final double MIN_LEAD_SHARE = 0.25;
    /** Weight of one Core furniture-table hint toward its type. */
    public static final double HINT_WEIGHT = 3.0;
    /** Open blocks a Market Hall needs: a proper building, about a 7 by 6 floor three blocks high. */
    public static final int MARKET_HALL_MIN_VOLUME = 120;
    /**
     * Types that score nothing without their fixture: a Town Hall's ledger, a Market Hall's Trading Post, a cell's bars,
     * and every type named for a system's verdict or a condition (2026-12-09): the judge may pick one only when the
     * rules scored it, so it never calls a room a clean room that failed the test.
     */
    public static final java.util.Set<RoomType> NEEDS_FIXTURE = java.util.EnumSet.of(RoomType.TOWN_HALL, RoomType.MARKET_HALL,
            RoomType.CELL, RoomType.SMITHY, RoomType.JOINERY, RoomType.APOTHECARY, RoomType.LABORATORY, RoomType.WEAVING_ROOM,
            RoomType.GREENHOUSE, RoomType.CLEAN_ROOM, RoomType.APIARY, RoomType.COLD_STORE, RoomType.DINING_ROOM,
            RoomType.LIBRARY, RoomType.BATHROOM, RoomType.STABLE, RoomType.MINE, RoomType.BEDROOM, RoomType.STUDY,
            RoomType.TAVERN);
    static {
        NEEDS_FIXTURE.addAll(RoomCatalog.types()); // every catalogued room needs its fixture (room_types.json)
    }
    /** A cell is at most this many open blocks, with a bed and this many iron bars in its walls (one beside an iron door). */
    public static final int CELL_MAX_VOLUME = 40, CELL_MIN_BARS = 3;
    /** A cell's score standing in for the bed a bedless cell lacks: an iron door and bars are enough (#3216). */
    public static final double BEDLESS_CELL = 4.0;

    /** A library needs this many shelves; fewer is a study's. */
    public static final int LIBRARY_MIN_SHELVES = 6;
    /** A mine is at least this rough and this narrow, in percent ({@link RoomTraits#ROUGH}, {@link RoomTraits#NARROW}). */
    public static final int MINE_MIN_ROUGH = 50, MINE_MIN_NARROW = 60;
    /** A greenhouse lit by the sun needs crops and this much glass. */
    public static final int GLASSHOUSE_MIN_WINDOWS = 8, GREENHOUSE_MIN_CROPS = 4;

    private static final Map<RoomType, Map<String, Double>> FURNITURE = new EnumMap<>(RoomType.class);
    private static final Map<RoomType, Map<String, Double>> WORK = new EnumMap<>(RoomType.class);
    /** Weight per counted trait ({@link RoomTraits}), each trait's count capped at {@link #TRAIT_CAP}. */
    private static final Map<RoomType, Map<String, Double>> TRAITS = new EnumMap<>(RoomType.class);
    static final int TRAIT_CAP = 4;

    static {
        FURNITURE.put(RoomType.BEDROOM, Map.of("bed", 4.0, "storage", 0.5, "wardrobe", 1.0, "lamp", 0.5));
        // A campfire or fire pit is a hearth, not a stove: it cooks only with a pot over it (special, #3216).
        FURNITURE.put(RoomType.KITCHEN, Map.of("stove", 4.0, "counter", 1.0, "food_storage", 1.5, "sink", 1.5));
        FURNITURE.put(RoomType.TAVERN, Map.of("seat", 0.75, "table", 1.5, "barrel", 1.5, "bar", 3.0));
        FURNITURE.put(RoomType.WORKSHOP, Map.of("tool_rack", 1.5, "workbench", 2.0, "anvil", 3.0));
        // Hay is fodder, not a trough (#3216): a loft of bales is a Hayloft, not a farmhouse.
        FURNITURE.put(RoomType.FARMHOUSE, Map.of("composter", 3.0, "trough", 3.0, "fodder", 0.25));
        FURNITURE.put(RoomType.STOREHOUSE, Map.of("storage", 1.0, "crate", 1.0));
        FURNITURE.put(RoomType.SHOP, Map.of("counter", 2.0, "display", 2.5, "register", 3.0));
        // Categories are Exile Core's furniture table vocabulary (data/<ns>/exile/furniture/*.json); Commons adds its
        // own in data/exile_commons/exile/furniture/commons.json. Every category weighed here is carried by at least one
        // row (#3055): wardrobes, larders (kitchen cabinets), Brewery's barrels and bar, toolboxes, crates, displays and
        // tills, altars, basins, the armory's racks and stands, the brew shelf, fish mounts, fossils, photographs. Work blocks are only blocks with a block entity
        // (Core's RoomSummaries), so anvils and composters count as furniture, not work blocks.
        FURNITURE.put(RoomType.STUDY, Map.of("desk", 3.0, "shelf", 1.0));
        // Resonance shows through its work blocks (WORK below): no placeable lamp carries it (#3055).
        FURNITURE.put(RoomType.SHRINE, Map.of("altar", 4.0, "candle", 0.5));
        FURNITURE.put(RoomType.CLINIC, Map.of("basin", 3.0, "flask_shelf", 3.0, "bed", 0.75));
        FURNITURE.put(RoomType.GUARDHOUSE, Map.of("weapon_rack", 3.0, "armor_stand", 2.0, "bed", 0.5));
        FURNITURE.put(RoomType.TOWN_HALL, Map.of("meeting_table", 3.0, "table", 1.5, "seat", 0.25, "banner", 0.5, "trophy", 0.5,
                "town_ledger", 10.0));
        // Exile Legends' coffin and headstone (data/exile_legends/exile/furniture/legends.json).
        FURNITURE.put(RoomType.GRAVE, Map.of("coffin", 3.0, "headstone", 2.0, "candle", 0.5, "lamp", 0.5));
        // Exile Command's command post (data/exile_commons/exile/furniture/commons.json).
        FURNITURE.put(RoomType.COMMAND_POST, Map.of("command_post", 6.0));
        // Exhibits: hunt trophies (Core's hunt.json also hints "museum"), display cases, skulls; fish mounts, fossils
        // and photographs are the rows the angling, rockhounding and camera furniture fill (#365).
        FURNITURE.put(RoomType.MUSEUM, Map.of("trophy", 2.0, "fish_mount", 2.0, "fossil", 2.0, "photo", 1.0));
        FURNITURE.put(RoomType.TOMB, Map.of("coffin", 2.5, "headstone", 1.0, "candle", 0.5, "lamp", 0.5));
        // A cell's bars and iron door are walls, not furniture: cell() reads them from the room's materials.
        FURNITURE.put(RoomType.CELL, Map.of("bed", 4.0, "toilet", 1.0));
        // Fuzs' Trading Post (data/exile_commons/exile/furniture/commons.json). A shop's fittings count as much here as
        // in a shop, so a room with the post always reads as the hall once it is big enough.
        FURNITURE.put(RoomType.MARKET_HALL, Map.of("trading_post", 6.0, "counter", 2.0, "display", 2.5, "register", 3.0,
                "seat", 0.25, "table", 0.5));

        // The rooms the pack's systems judge (2026-12-09): a workroom family's blocks outweigh the generic workshop's
        // anvil and workbench, so a smithy reads as a smithy; the kitchen and the Arcana study keep their own names.
        TRAITS.put(RoomType.SMITHY, Map.of(RoomTraits.workroom("smithy"), 5.0));
        TRAITS.put(RoomType.JOINERY, Map.of(RoomTraits.workroom("joinery"), 5.0));
        TRAITS.put(RoomType.APOTHECARY, Map.of(RoomTraits.workroom("apothecary"), 5.0));
        TRAITS.put(RoomType.LABORATORY, Map.of(RoomTraits.workroom("lab"), 5.0));
        TRAITS.put(RoomType.WEAVING_ROOM, Map.of(RoomTraits.workroom("textile"), 5.0));
        TRAITS.put(RoomType.KITCHEN, Map.of(RoomTraits.workroom("kitchen"), 3.0));
        TRAITS.put(RoomType.STUDY, Map.of(RoomTraits.workroom("arcana"), 3.0));
        TRAITS.put(RoomType.GREENHOUSE, Map.of(RoomTraits.GROW_LIT, 8.0));
        TRAITS.put(RoomType.CLEAN_ROOM, Map.of(RoomTraits.CLEAN, 12.0));
        TRAITS.put(RoomType.APIARY, Map.of(RoomTraits.HIVE, 4.0));
        TRAITS.put(RoomType.COLD_STORE, Map.of(RoomTraits.COLD_STORE, 3.0));
        TRAITS.put(RoomType.STABLE, Map.of(RoomTraits.ANIMAL, 1.5));
        FURNITURE.put(RoomType.COLD_STORE, Map.of("storage", 0.5, "food_storage", 1.0));
        FURNITURE.put(RoomType.DINING_ROOM, Map.of("table", 2.0, "seat", 0.75, "tableware", 1.5));
        FURNITURE.put(RoomType.LIBRARY, Map.of("shelf", 1.25, "seat", 0.5, "desk", 0.5));
        FURNITURE.put(RoomType.BATHROOM, Map.of("sink", 3.0, "toilet", 4.0, "bath", 3.0));
        FURNITURE.put(RoomType.STABLE, Map.of("trough", 2.0, "fodder", 0.5));

        WORK.put(RoomType.WORKSHOP, Map.of("smeltery", 5.0, "minecraft:crafter", 3.0, "create:mechanical_crafter", 4.0,
                "create:", 1.5, "tconstruct:", 2.0));
        WORK.put(RoomType.KITCHEN, Map.of("smoker", 4.0, "farmersdelight:stove", 4.0, "farmersdelight:cooking_pot", 3.0));
        WORK.put(RoomType.STOREHOUSE, Map.of("exile_core:stockpile", 4.0, "exile_core:storehouse", 4.0));
        WORK.put(RoomType.STUDY, Map.of("lectern", 3.0));
        WORK.put(RoomType.SHRINE, Map.of("resonance", 3.0));
        WORK.put(RoomType.TOWN_HALL, Map.of("exile_commons:town_ledger", 10.0));
        WORK.put(RoomType.SHOP, Map.of("exile_commons:market_stall", 5.0, "exile_commons:trade_post", 5.0));
        WORK.put(RoomType.MARKET_HALL, Map.of("exile_commons:market_stall", 5.0));
    }

    private RoomTypeRules() {
    }

    public record Score(RoomType type, double score) {
    }

    /** Result of the rules: ranked scores and whether the winner is clear. */
    public record Verdict(List<Score> ranked, boolean confident) {
        public RoomType best() {
            return ranked.isEmpty() || ranked.get(0).score() <= 0 ? RoomType.UNKNOWN : ranked.get(0).type();
        }

        public RoomType second() {
            return ranked.size() < 2 || ranked.get(1).score() <= 0 ? RoomType.UNKNOWN : ranked.get(1).type();
        }
    }

    /**
     * A grave needs a coffin, a headstone and a light kept (block light 4 or more); a tomb is the same with two or
     * more coffins in a room walled mostly in stone. Without them the score is nothing.
     */
    private static double burial(RoomType type, RoomSummary room, double s) {
        int coffins = room.count("coffin");
        if (coffins == 0 || room.count("headstone") == 0 || room.light() < 4) {
            return 0;
        }
        if (type == RoomType.GRAVE) {
            return coffins == 1 ? s : s * 0.5;
        }
        int walls = room.materials().values().stream().mapToInt(Integer::intValue).sum();
        int stone = room.materials().entrySet().stream()
                .filter(e -> e.getKey().contains("stone") || e.getKey().contains("brick") || e.getKey().contains("deepslate"))
                .mapToInt(Map.Entry::getValue).sum();
        return coffins >= 2 && walls > 0 && stone * 2 >= walls ? s + 2.0 : 0;
    }

    /**
     * A cell (docs/crime/watch.md): a small room with a bed and {@link #CELL_MIN_BARS} iron bars in its walls, or an
     * iron door and one bar. Each bar (up to four) and the iron door add to the bed's score, so it outranks a bedroom.
     */
    private static double cell(RoomSummary room, double s) {
        int bars = room.materials().getOrDefault("iron_bars", 0);
        boolean ironDoor = room.materials().containsKey("iron_door");
        boolean barred = bars >= CELL_MIN_BARS || ironDoor && bars >= 1;
        // A holding cell has no bed (stronghold and catacomb prisons, #3216): its iron door and bars make it one.
        boolean bed = room.count("bed") > 0;
        if (!barred || !bed && !ironDoor || room.volume() > CELL_MAX_VOLUME) {
            return 0;
        }
        return s + (bed ? 0 : BEDLESS_CELL) + Math.min(bars, 4) * 0.75 + (ironDoor ? 2.0 : 0);
    }

    /** Whether the room is a mine: rough walls and a narrow floor, whatever stands in it. */
    public static boolean mine(RoomSummary room) {
        return room.trait(RoomTraits.ROUGH) >= MINE_MIN_ROUGH && room.trait(RoomTraits.NARROW) >= MINE_MIN_NARROW;
    }

    /** The newer types' conditions (2026-12-09): what makes a score count, or adds to it, beyond the weights. */
    private static double special(RoomType type, RoomSummary room, double s) {
        return switch (type) {
            // Outranks whatever a miner leaves in the tunnel: a chest and a torch don't make it a storehouse.
            case MINE -> mine(room) ? 6.0 + s : 0;
            case LIBRARY -> room.count("shelf") >= LIBRARY_MIN_SHELVES ? s : 0;
            // A bar makes it a tavern, a stove a kitchen; a table and two seats is the least that dines.
            case DINING_ROOM -> room.count("bar") > 0 || room.count("table") == 0 || room.count("seat") < 2 ? 0 : s;
            case GREENHOUSE -> room.crops() >= GREENHOUSE_MIN_CROPS && (room.trait(RoomTraits.GROW_LIT) > 0
                    || room.windows() >= GLASSHOUSE_MIN_WINDOWS) ? s + Math.min(room.crops(), 16) * 0.25 + 2.0 : 0;
            case STABLE -> room.trait(RoomTraits.ANIMAL) >= 2 ? s : 0;
            case APIARY -> room.trait(RoomTraits.HIVE) > 0 ? s : 0;
            case BATHROOM -> room.count("sink") > 0 ? s : 0;
            // Rooms that read alike kept swapping names (Ian, 2026-12-10: "Bedroom vs Study, ... vs Tavern"). Each
            // now needs its own fixture: a bedroom a bed; a study a desk, a lectern or an Arcana block, and every bed
            // in it counts against the study; a tavern a bar or a barrel, so seats and tables alone read as dining.
            case BEDROOM -> room.count("bed") > 0 ? s : 0;
            // A study needs its desk, lectern or Arcana block. Walls of shelves round a desk or two are a library: every
            // bookshelf hints at a study, so without this a library never outscored one (2026-12-10, #3198).
            case STUDY -> {
                long desks = room.count("desk") + room.trait(RoomTraits.workroom("arcana"))
                        + room.workBlocks().stream().filter(b -> b.contains("lectern")).count();
                // A room people cook in is a kitchen, whatever table or desk stands in it (Ian, 2026-12-11).
                boolean cooking = room.trait(RoomTraits.workroom("kitchen")) > 0 || room.count("stove") >= desks
                        || room.workBlocks().stream().anyMatch(b -> WORK.get(RoomType.KITCHEN).keySet().stream().anyMatch(b::contains));
                yield desks == 0 || cooking || room.count("shelf") >= Math.max(LIBRARY_MIN_SHELVES, 3 * desks) ? 0
                        : Math.max(0, s - 3.0 * Math.min(room.count("bed"), 2));
            }
            case TAVERN -> room.count("bar") + room.count("barrel") > 0 ? s : 0;
            // Hints alone never make a workshop (a lamp-lit hall, #3216): it needs a bench, an anvil, a tool rack or a
            // work block of its own.
            case WORKSHOP -> room.count("workbench") + room.count("anvil") + room.count("tool_rack") > 0
                    || room.workBlocks().stream().anyMatch(b -> WORK.get(RoomType.WORKSHOP).keySet().stream().anyMatch(b::contains)) ? s : 0;
            // A hearth cooks only with a pot over it; then it counts nearly as a stove.
            case KITCHEN -> room.count("pot") > 0 ? s + room.count("hearth") * 4.0 : s;
            default -> s;
        };
    }

    public static Verdict classify(RoomSummary room) {
        List<Score> scores = new ArrayList<>();
        for (RoomType type : RoomType.values()) {
            if (type == RoomType.UNKNOWN) {
                continue;
            }
            if (RoomCatalog.has(type)) {
                scores.add(new Score(type, RoomCatalog.get(type).score(room)));
                continue;
            }
            if (type == RoomType.TOWN_HALL && room.count("town_ledger") == 0
                    && room.workBlocks().stream().noneMatch(b -> b.equals("exile_commons:town_ledger"))) {
                scores.add(new Score(type, 0));
                continue;
            }
            if (type == RoomType.MARKET_HALL && (room.count("trading_post") == 0 || room.volume() < MARKET_HALL_MIN_VOLUME)) {
                scores.add(new Score(type, 0)); // a post in a small room is a stall, not a hall
                continue;
            }
            double s = 0;
            for (Map.Entry<String, Double> w : FURNITURE.getOrDefault(type, Map.of()).entrySet()) {
                s += room.count(w.getKey()) * w.getValue();
            }
            for (Map.Entry<String, Double> w : WORK.getOrDefault(type, Map.of()).entrySet()) {
                for (String block : room.workBlocks()) {
                    if (block.contains(w.getKey())) {
                        s += w.getValue();
                    }
                }
            }
            s += room.hints().getOrDefault(type.id(), 0) * HINT_WEIGHT;
            for (Map.Entry<String, Double> w : TRAITS.getOrDefault(type, Map.of()).entrySet()) {
                s += Math.min(room.trait(w.getKey()), TRAIT_CAP) * w.getValue();
            }
            if (type == RoomType.FARMHOUSE) {
                s += Math.min(room.crops(), 16) * 0.25;
            }
            s = special(type, room, s);
            if (type == RoomType.SHRINE) {
                s += room.materials().entrySet().stream()
                        .filter(e -> e.getKey().contains("stained_glass")).mapToInt(Map.Entry::getValue).sum() * 0.1;
            }
            if (type == RoomType.GRAVE || type == RoomType.TOMB) {
                s = burial(type, room, s);
            }
            if (type == RoomType.CELL) {
                s = cell(room, s);
            }
            if (type == RoomType.TAVERN && room.count("seat") < 4) {
                s *= 0.5; // a table and two chairs is a dining nook, not a tavern
            }
            scores.add(new Score(type, s));
        }
        // A catalogued room that has its fixture is the specific kind of its parent (three beds are a Bunkroom, an altar
        // and pews a Chapel): the parent steps aside, so its furniture hints don't outvote the child (2026-12-10). A coded
        // child does the same once it plainly matches, a score of 4 (a joiner's shop is no mere Workshop, 2026-12-11).
        java.util.Set<RoomType> outranked = java.util.EnumSet.noneOf(RoomType.class);
        for (Score sc : scores) if (sc.type().parent() != null && sc.score() >= (RoomCatalog.has(sc.type()) ? Double.MIN_VALUE : 4)) outranked.add(sc.type().parent());
        scores.replaceAll(sc -> outranked.contains(sc.type()) ? new Score(sc.type(), 0) : sc);
        scores.sort(Comparator.comparingDouble(Score::score).reversed());
        double top = scores.get(0).score();
        double second = scores.size() > 1 ? scores.get(1).score() : 0;
        boolean confident = top >= MIN_SCORE && top - second >= Math.max(2.0, top * MIN_LEAD_SHARE);
        return new Verdict(List.copyOf(scores), confident);
    }
}
