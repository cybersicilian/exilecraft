package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.room.RoomType;
import java.util.Map;

/**
 * A job. Townspeople take the one that pays best among those with a workplace in town.
 *
 * @param id        e.g. "farmer"
 * @param workRoom  the room type that counts as its workplace
 * @param product   commodity it makes
 * @param output    units a level-1 worker makes per day at mood 50 (factor 1)
 * @param inputs    commodity units used per unit made
 * @param skill     the Exile Core skill it levels
 * @param offSeason a trade from the land: what it makes when its own product is out of season (null: none;
 *                  docs/seasons.md § N1, a farmer fells timber in winter)
 * @param surplus   it takes its inputs only above the town's target stock of them (the preserver, § N2)
 */
public record Profession(String id, RoomType workRoom, String product, double output, Map<String, Double> inputs,
                         String skill, String offSeason, boolean surplus) {
    public static final int MAX_LEVEL = com.cybersicilian.exile.rules.work.StationPace.MAX_LEVEL;

    /** A trade with no seasons of its own. */
    public Profession(String id, RoomType workRoom, String product, double output, Map<String, Double> inputs,
                      String skill) {
        this(id, workRoom, product, output, inputs, skill, null, false);
    }

    /** Whether it makes from the land, so the season's yield is on its product. */
    public boolean fromLand() {
        return inputs.isEmpty();
    }

    /** Output multiplier for a skill level: +2% a level, so level 99 makes about three times level 1. Shared with
     *  station work's pace ({@link com.cybersicilian.exile.rules.work.StationPace#levelFactor}). */
    public static double levelFactor(int level) {
        return com.cybersicilian.exile.rules.work.StationPace.levelFactor(level);
    }

    /** Exile Core's skill curve, shared with players' skills. */
    public static long xpForLevel(int level) {
        return com.cybersicilian.exile.rules.XpCurve.xpForLevel(level);
    }

    public static int levelForXp(long xp) {
        return com.cybersicilian.exile.rules.XpCurve.levelForXp(xp);
    }

    /** A saved trade under its current id: the herder folded into the butcher (#701). */
    public static String renamed(String id) {
        return "herder".equals(id) ? "butcher" : id;
    }

    public static Map<String, Profession> defaults() {
        return Map.of(
                "farmer", new Profession("farmer", RoomType.FARMHOUSE, "grain", 3.0, Map.of(), "farming"),
                "fisher", new Profession("fisher", RoomType.FARMHOUSE, "fish", 1.5, Map.of(), "farming"),
                "cook", new Profession("cook", RoomType.KITCHEN, "meals", 3.0,
                        Map.of("grain", 0.5, "meat", 0.25), "cooking"),
                "miner", new Profession("miner", RoomType.WORKSHOP, "ore", 2.0, Map.of("tools", 0.01), "mining"),
                "smith", new Profession("smith", RoomType.WORKSHOP, "ingots", 1.0,
                        Map.of("ore", 1.0, "fuel", 0.5), "smithing"),
                "mechanic", new Profession("mechanic", RoomType.WORKSHOP, "create_parts", 0.5,
                        Map.of("ingots", 1.0), "engineering"),
                "builder", new Profession("builder", RoomType.WORKSHOP, "furniture", 0.5,
                        Map.of("timber", 4.0), "construction"),
                "scribe", new Profession("scribe", RoomType.STUDY, "paper", 2.0, Map.of("timber", 0.5), "arcana"));
    }
}
