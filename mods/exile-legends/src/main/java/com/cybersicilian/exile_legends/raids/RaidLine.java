package com.cybersicilian.exile_legends.raids;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** A raid's Chronicle entry: its kind and what fills that kind's template (data {@code legends/chronicle/raids.json}). */
public record RaidLine(String kind, Map<String, String> args) {
    /**
     * A band sets out, saying what drew it. A cause has its own kinds ({@code raid_begun_drawn}), so lines written
     * before causes were told still read whole.
     */
    public static RaidLine begun(RaidLeader leader, String town, int count, boolean returning, Optional<RaidCause> cause) {
        Map<String, String> args = new HashMap<>(Map.of("who", leader.name, "town", town, "count", String.valueOf(count)));
        if (returning) args.put("trick", trick(leader.trick));
        cause.ifPresent(c -> args.put("drew", c.words));
        return new RaidLine((returning ? "raid_returned" : "raid_begun") + (cause.isPresent() ? "_drawn" : ""), args);
    }

    /** The trick as a thing carried: "it will bring {trick}". */
    static String trick(Trick t) {
        return switch (t) {
            case FIRE_WARD -> "raiders warded against fire";
            case CLIMBERS -> "climbers for the walls";
            case SHIELDS -> "shields against arrows";
            case RANGED -> "bows, to stay out of reach of blades";
            case SAPPERS -> "sappers for the walls";
            case NONE -> "nothing new";
        };
    }
}
