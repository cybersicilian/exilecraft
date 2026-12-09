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
    /** Valid room the rules and judge couldn't place. */
    UNKNOWN;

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
