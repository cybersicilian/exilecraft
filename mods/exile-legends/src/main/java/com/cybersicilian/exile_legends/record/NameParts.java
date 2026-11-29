package com.cybersicilian.exile_legends.record;

import java.util.List;
import java.util.Random;

/**
 * The syllables names are built from (data/exile_legends/legends/names/*.json, merged by key). No Minecraft types.
 * Every list must be non-empty; {@link #DEFAULTS} fills any list a data pack leaves out.
 */
public record NameParts(List<String> givenStart, List<String> givenEnd, List<String> familyStart,
                        List<String> familyEnd, List<String> placeStart, List<String> placeEnd) {
    public NameParts {
        givenStart = List.copyOf(givenStart);
        givenEnd = List.copyOf(givenEnd);
        familyStart = List.copyOf(familyStart);
        familyEnd = List.copyOf(familyEnd);
        placeStart = List.copyOf(placeStart);
        placeEnd = List.copyOf(placeEnd);
    }

    /** Built-in parts, used when no data is loaded (tests, a broken data pack). The shipped JSON is a superset. */
    public static final NameParts DEFAULTS = new NameParts(
            List.of("Ar", "Bel", "Cor", "Dav", "Ed", "Fen", "Gar", "Hal", "Ise", "Jor", "Kel", "Lin", "Mar", "Ned",
                    "Orr", "Per", "Ros", "Sel", "Tam", "Ulf", "Ves", "Wen", "Yar", "Bri", "Tov"),
            List.of("a", "en", "ic", "ith", "o", "as", "el", "wyn", "ra", "is", "an", "et", "ett", "un"),
            List.of("Ash", "Brack", "Cold", "Dun", "Fallow", "Gray", "Holt", "Kettle", "Lamp", "Pike", "Rook",
                    "Tarn", "Wick", "Flint", "Moss", "Hearth", "Tallow", "Sedge"),
            List.of("well", "ford", "wright", "more", "ley", "by", "ward", "cote", "stead", "er", "hand"),
            List.of("Bell", "Copper", "Ember", "Gale", "Heron", "Lantern", "Mill", "Quarry", "Reed", "Slate",
                    "Thorn", "Weir", "Cinder", "Fern", "Rill"),
            List.of("hollow", "reach", "mere", "ridge", "stead", "ford", "cross", "holm", "gate", "fold", "brook"));

    /** Fills empty lists from the defaults. */
    public NameParts orDefaults() {
        return new NameParts(or(givenStart, DEFAULTS.givenStart), or(givenEnd, DEFAULTS.givenEnd),
                or(familyStart, DEFAULTS.familyStart), or(familyEnd, DEFAULTS.familyEnd),
                or(placeStart, DEFAULTS.placeStart), or(placeEnd, DEFAULTS.placeEnd));
    }

    private static List<String> or(List<String> a, List<String> b) {
        return a.isEmpty() ? b : a;
    }

    public String given(Random r) {
        return pick(r, givenStart) + pick(r, givenEnd);
    }

    public String family(Random r) {
        return pick(r, familyStart) + pick(r, familyEnd);
    }

    public String place(Random r) {
        return pick(r, placeStart) + pick(r, placeEnd);
    }

    static String pick(Random r, List<String> list) {
        return list.get(r.nextInt(list.size()));
    }
}
