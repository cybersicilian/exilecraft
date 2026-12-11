package com.cybersicilian.exile_command.role.growth;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which peoples build in which style (#3339; Ian 2026-12-11, "we need more variety in villager structures"). Every
 * Commons town is Settler-built, so before this only the biome chose its look, and two towns of different peoples in
 * one meadow looked alike. Now the two go together, both ways:
 *
 * <ul>
 *   <li>A town that has folk and no layout yet (a converted village, a town founded by hand) draws its layout among
 *   the styles its leading species prefers, first one that suits the ground ({@link Blueprints#choose}).</li>
 *   <li>A settlement laid out at generation already has its style, so its folk are drawn from the species who build in
 *   it ({@link #weights}): an Indian-style town on the savanna is mostly Ignari and Bastari, a Norman one on the
 *   plains mostly Adami and Pipkins.</li>
 * </ul>
 *
 * The biome still rules: a preference never puts a town on ground its style doesn't suit, it only picks among the
 * styles that do (on the plains Norman or Byzantine, on the savanna Byzantine, Indian or Seljuk). Only Settler species
 * lead Commons towns; the others keep their own places.
 */
final class PeopleStyles {
    /** Each species' styles, most preferred first. */
    static final Map<String, List<String>> PREFER = prefer();

    private PeopleStyles() {
    }

    private static Map<String, List<String>> prefer() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("human", List.of("norman", "byzantines", "seljuk"));
        m.put("smallfolk", List.of("norman", "japanese"));
        m.put("mosskin", List.of("japanese", "norman"));
        m.put("tidekin", List.of("byzantines", "seljuk"));
        m.put("duskfolk", List.of("byzantines", "norman"));
        m.put("cinderborn", List.of("seljuk", "indian"));
        m.put("deep_one", List.of("inuits"));
        m.put("kobold", List.of("indian", "seljuk"));
        m.put("umvuthana", List.of("indian"));
        m.put("piglin", List.of("seljuk"));
        m.put("grimalkin", List.of("indian", "seljuk"));
        m.put("marshling", List.of("indian", "mayan"));
        m.put("aurochs", List.of("seljuk", "byzantines"));
        m.put("mantlefolk", List.of("byzantines"));
        m.put("fenhulk", List.of("norman"));
        m.put("scentfolk", List.of("indian"));
        m.put("shellback", List.of("byzantines"));
        m.put("sporeling", List.of("japanese"));
        m.put("floekin", List.of("inuits"));
        m.put("capran", List.of("japanese", "byzantines"));
        m.put("ursan", List.of("norman", "inuits"));
        m.put("gnawling", List.of("norman"));
        m.put("possumkin", List.of("norman", "byzantines"));
        m.put("ringtail", List.of("japanese"));
        return java.util.Collections.unmodifiableMap(m);   // kept in order, so a town's folk draw is the same every run
    }

    /** A species' styles, most preferred first; empty for one with no preference (the biome alone decides). */
    static List<String> of(String species) {
        return PREFER.getOrDefault(species, List.of());
    }

    /**
     * The species who build in {@code style}, weighted for drawing a town's folk: 3 where it is their first style, 1
     * where it is a later one. Empty for a style nobody prefers (the town keeps the usual Settler mix).
     */
    static Map<String, Integer> weights(String style) {
        Map<String, Integer> out = new LinkedHashMap<>();
        PREFER.forEach((species, styles) -> {
            int at = styles.indexOf(style);
            if (at >= 0) out.put(species, at == 0 ? 3 : 1);
        });
        return out;
    }
}
