package com.cybersicilian.exile_commons.room;

/** What a room is for. Each type opens jobs or lifts a need. */
public enum RoomType {
    BEDROOM, KITCHEN, TAVERN, WORKSHOP, FARMHOUSE, STOREHOUSE, SHOP, STUDY, SHRINE, CLINIC, GUARDHOUSE, TOWN_HALL,
    /** A burial chamber: one coffin, a headstone, a light kept. */
    GRAVE,
    /** An enclosed stone vault holding two or more coffins. */
    TOMB,
    /** A high room with a command post (Exile Command), from which a player directs the townspeople they can see. */
    COMMAND_POST,
    /**
     * A large hall with a Trading Post, where the town's shopkeepers and travelling merchants trade under one roof
     * (Ian, 2026-11-29). The post works only here, and only with the merchants standing in the hall.
     */
    MARKET_HALL,
    /** Exhibits on show: hunt trophies, mounted fish, fossils, photographs (#365). */
    MUSEUM,
    /** A town's jail cell: a small room with a bed behind iron bars or an iron door (docs/crime/watch.md, #1427). */
    CELL,
    // Rooms the pack's own systems already judge, named for them (2026-12-09). Each counts as its parent for a town.
    /** The smithy workroom family's anvils and vises. */
    SMITHY(WORKSHOP),
    /** The joinery family's benches and carpenter's table. */
    JOINERY(WORKSHOP),
    /** The apothecary: Alchemy's bench, cauldrons and drying racks. */
    APOTHECARY(CLINIC),
    /** The Chemist's lab family. */
    LABORATORY(WORKSHOP),
    /** The textile family: the loom table, dye vats, the sewing kit. */
    WEAVING_ROOM(WORKSHOP),
    /** Crops under enough lit grow lamps, or under glass. */
    GREENHOUSE(FARMHOUSE),
    /** A room the clean room passes: precision parts are made here. */
    CLEAN_ROOM(WORKSHOP),
    /** Hives and apiaries in a room whose climate the bees read. */
    APIARY(FARMHOUSE),
    /** A room that keeps food as a cellar, icebox or cold room does. */
    COLD_STORE(STOREHOUSE),
    /** A table laid with seats and tableware, and no bar: meals, not drinks. */
    DINING_ROOM,
    /** Walls of bookshelves and a seat to read in. */
    LIBRARY(STUDY),
    /** A sink and a toilet. */
    BATHROOM,
    /** Farm animals kept indoors, with hay or a trough. */
    STABLE(FARMHOUSE),
    /** A narrow way dug through raw rock: a tunnel or a mine, named so it isn't mistaken for a room anyone lives in. */
    MINE,
    // The long list (Ian, 2026-12-10): rooms written as data, scored from RoomCatalog
    // (data/exile_commons/exile/room_types.json). A parent is the town type it also counts as, so its trades work there.
    // Homes
    BUNKROOM(BEDROOM), PARLOUR, DRESSING_ROOM, PANTRY(STOREHOUSE),
    // Crafts and stations, by act
    KILN_HOUSE(WORKSHOP), SMELTERY(WORKSHOP), SAWMILL(WORKSHOP), MASONRY(WORKSHOP), STAMP_MILL(WORKSHOP),
    GRISTMILL(FARMHOUSE), FLETCHERY(WORKSHOP), GLASSWORKS(WORKSHOP), BREWHOUSE, SMOKEHOUSE(KITCHEN), SALTERY(KITCHEN),
    DARKROOM, MAP_ROOM(STUDY), DRAFTING_ROOM(WORKSHOP), OBSERVATORY(STUDY), RITUAL_CHAMBER(STUDY),
    ENGINE_HOUSE(WORKSHOP), FACTORY_FLOOR(WORKSHOP), COMPUTER_ROOM,
    // Civic
    ARMOURY(GUARDHOUSE), BARRACKS(GUARDHOUSE), SCHOOLHOUSE, POST_HOUSE, TOLL_HOUSE, WELL_HOUSE,
    FEAST_HALL(DINING_ROOM), MUSIC_ROOM, DANCE_HALL, GALLERY, MENAGERIE(MUSEUM),
    /** Live critters kept at home: jars, cages or tanks among plants (#1181). A small menagerie, so its own kind of one. */
    TERRARIUM(MENAGERIE),
    // Shops and services
    STRONGROOM(STOREHOUSE), TACKLE_ROOM(FARMHOUSE),
    // Faith
    CHAPEL(SHRINE), OSSUARY(SHRINE), MORTUARY,
    // Storage and farm
    GRANARY(STOREHOUSE), TOOL_SHED(STOREHOUSE), DRIVE_ROOM(STOREHOUSE), HAYLOFT(STABLE), POTTING_SHED(FARMHOUSE),
    // Six more from fitting the structures to their rooms (2026-12-10, #3198)
    BAKERY(KITCHEN), TANNERY(WEAVING_ROOM), DYE_WORKS(WEAVING_ROOM), BATHHOUSE(BATHROOM), PRAYER_HALL(SHRINE), PRISON_BLOCK(CELL),
    // Themes the structures showed with no room to read as (2026-12-11, #3217): the default pick
    BELL_TOWER, SCRIPTORIUM(STUDY), PRESS_HOUSE(FARMHOUSE),
    /** A lectern among six shelves: in a town, the lectern opens the Chronicle as bound volumes (Legends' Archive, #1428). */
    ARCHIVE(LIBRARY),
    // Ian's pick from the rest (2026-12-11, #3217); the bathhouse already here reads a hamam or onsen too
    MESS_HALL(DINING_ROOM), FISHERS_HUT(FARMHOUSE),
    /** A room of mounted trophies (Hunting's Hunting Lodge perk, #1818). Counts as a museum for a town. */
    HUNTING_LODGE(MUSEUM),
    /** A harbour's store: a cargo hoist among its crates (calls dashboard csea-2, 2026-12-14). A storehouse to the town. */
    QUAY_HOUSE(STOREHOUSE),
    /** A heated pan beside a bench. Water on the pan turns a hot room into a steam bath. */
    SAUNA(BATHROOM),
    /** Valid room the rules and judge couldn't place. */
    UNKNOWN;

    private final RoomType parent;

    RoomType() { this(null); }

    RoomType(RoomType parent) { this.parent = parent; }

    /** The town type it also counts as (a smithy is a workshop to the town's smith), or null. */
    public RoomType parent() { return parent; }

    /** Whether this is {@code type} or counts as it through its parents (a Prison Block is a Cell). */
    public boolean is(RoomType type) {
        for (RoomType t = this; t != null; t = t.parent) if (t == type) return true;
        return false;
    }

    public String id() {
        return name().toLowerCase();
    }

    public static RoomType byId(String id) {
        for (RoomType t : values()) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return null;
    }
}
