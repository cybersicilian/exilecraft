package com.cybersicilian.exile_command.role.growth;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Who settles a sky settlement (#3589, docs/sky-cities.md § The winged peoples). Ian, 2026-12-18: "sky cities, of
 * course should have predominantly, if not completely, flying races". So only species that fly are drawn: today the
 * creation sheet has one, the Aviari ({@code aerieborn}, whose verb is wings), and a sky town is wholly theirs. A new
 * winged species joins by a line in {@link #FLYERS}; the town's mix is then drawn from these weights as any town's is
 * ({@code Folk.weighted}, through {@code CommonsTowns.people}), and Peoples names them as it names anyone.
 */
public final class SkyPeoples {
    public static final String AERIEBORN = "aerieborn";
    /** The species that fly, each with its weight in a sky town's draw; kept in order, so the draw is the same every run. */
    static final Map<String, Integer> FLYERS = flyers();

    private SkyPeoples() {
    }

    private static Map<String, Integer> flyers() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put(AERIEBORN, 4);
        return java.util.Collections.unmodifiableMap(m);
    }

    /** Each flying species' weight in a sky settlement of this size (the size changes nothing yet). */
    public static Map<String, Integer> weights(Settlements.Size size) {
        return weights();
    }

    /** The flyers' weights whatever the size (no game class: its test's way in). */
    static Map<String, Integer> weights() {
        return FLYERS;
    }

    /** The people who lead every sky settlement: the first of the flyers. */
    public static String lead() {
        return FLYERS.keySet().iterator().next();
    }
}
