package com.cybersicilian.exile.rules.character;

import java.util.List;
import java.util.regex.Pattern;

/**
 * A cosmetic a new character starts with in a vanity place (docs/characters.md, The Clothes page): an item, the dye
 * colour it is in ("" for undyed) and, for a cloak, the banner pattern on it ("" for none). Which items, colours and
 * patterns may be picked is the game's data.
 */
public record Garment(String item, String colour, String design) {
    /** The vanity places, in slot order (Exile Core's {@code VanityItems.Place}). */
    public static final List<String> PLACES = List.of("head", "chest", "legs", "feet", "cape", "face", "neck", "waist", "hands");
    public static final Garment NONE = new Garment("", "", "");
    public static final int MAX_ID = 96;
    private static final Pattern ID = Pattern.compile("([a-z0-9_.-]+:[a-z0-9_./-]+)?"), COLOUR = Pattern.compile("[a-z_]{0,32}");

    public Garment {
        item = item == null ? "" : item;
        colour = colour == null ? "" : colour;
        design = design == null ? "" : design;
    }

    public boolean isNone() { return item.isEmpty(); }

    /** Whether its ids could name anything: the shape only. */
    public boolean wellFormed() {
        return item.length() <= MAX_ID && design.length() <= MAX_ID && ID.matcher(item).matches()
                && COLOUR.matcher(colour).matches() && ID.matcher(design).matches();
    }

    public Garment withItem(String v) { return new Garment(v, colour, design); }

    public Garment withColour(String v) { return new Garment(item, v, design); }

    public Garment withDesign(String v) { return new Garment(item, colour, v); }
}
