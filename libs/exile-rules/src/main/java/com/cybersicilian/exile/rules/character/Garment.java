package com.cybersicilian.exile.rules.character;

import java.util.List;
import java.util.regex.Pattern;

/**
 * A cosmetic a new character starts with in a vanity place (docs/characters.md, The Clothes page): an item, the dye
 * colour it is in ("" for undyed), for a cloak the banner pattern on it ("" for none), and for a piece with a second
 * colour (a pointed hat's stars) the dye that part is in ("" for its own), and for a cloak its cut (Exile Core's
 * {@code CloakItem.Cut} by name, "" for the plain cape; #2151). Which items, colours, patterns and cuts may be picked
 * is the game's data.
 */
public record Garment(String item, String colour, String design, String second, String cut) {
    /** The vanity places, in slot order (Exile Core's {@code VanityItems.Place}). */
    public static final List<String> PLACES = List.of("head", "chest", "legs", "feet", "cape", "face", "neck", "waist", "hands");
    public static final Garment NONE = new Garment("", "", "", "", "");
    public static final int MAX_ID = 96;
    private static final Pattern ID = Pattern.compile("([a-z0-9_.-]+:[a-z0-9_./-]+)?"), COLOUR = Pattern.compile("[a-z_]{0,32}");

    public Garment {
        item = item == null ? "" : item;
        colour = colour == null ? "" : colour;
        design = design == null ? "" : design;
        second = second == null ? "" : second;
        cut = cut == null ? "" : cut;
    }

    /** One without a cut (anything but a cloak, or a plain cape). */
    public Garment(String item, String colour, String design, String second) { this(item, colour, design, second, ""); }

    /** One in a single colour (or a cloak). */
    public Garment(String item, String colour, String design) { this(item, colour, design, ""); }

    public boolean isNone() { return item.isEmpty(); }

    /** Whether its ids could name anything: the shape only. */
    public boolean wellFormed() {
        return item.length() <= MAX_ID && design.length() <= MAX_ID && ID.matcher(item).matches()
                && COLOUR.matcher(colour).matches() && ID.matcher(design).matches() && COLOUR.matcher(second).matches()
                && COLOUR.matcher(cut).matches();
    }

    public Garment withItem(String v) { return new Garment(v, colour, design, second, cut); }

    public Garment withColour(String v) { return new Garment(item, v, design, second, cut); }

    public Garment withDesign(String v) { return new Garment(item, colour, v, second, cut); }

    public Garment withSecond(String v) { return new Garment(item, colour, design, v, cut); }

    public Garment withCut(String v) { return new Garment(item, colour, design, second, v); }
}
