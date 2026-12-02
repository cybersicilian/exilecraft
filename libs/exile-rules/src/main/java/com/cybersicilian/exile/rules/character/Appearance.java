package com.cybersicilian.exile.rules.character;

import java.util.regex.Pattern;

/**
 * How a character looks (docs/characters.md, The Look page): the account's own skin, or a look built on the creation
 * sheet from the look kit ({@link com.cybersicilian.exile.rules.look.LookKit}). A built look is a body (broad, or
 * slender with the slim arms), a skin tone and eyes from the species' palette, a hair style and colour, and clothes.
 * Fields are the kit's ids; "" is none (no hair, no clothes). Ian, 1 Dec 2026, by card: a sleeper's built look replaces
 * the account skin on that character for everyone; wearing the own skin is one choice on the page.
 */
public record Appearance(boolean own, boolean slender, String tone, String eyes, String hair, String hairColour,
                         String outfit) {
    /** The account's own skin: players from before characters, and anyone who picks it. */
    public static final Appearance OWN = new Appearance(true, false, "", "", "", "", "");
    public static final int MAX_ID = 32;
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{0," + MAX_ID + "}");

    public Appearance {
        tone = tone == null ? "" : tone;
        eyes = eyes == null ? "" : eyes;
        hair = hair == null ? "" : hair;
        hairColour = hairColour == null ? "" : hairColour;
        outfit = outfit == null ? "" : outfit;
    }

    /** Whether every id is a plain short id, and a built look has the body it is drawn on (a tone and eyes). */
    public boolean wellFormed() {
        for (String id : new String[] {tone, eyes, hair, hairColour, outfit}) if (!ID.matcher(id).matches()) return false;
        return own || (!tone.isEmpty() && !eyes.isEmpty());
    }

    public Appearance withOwn(boolean v) { return new Appearance(v, slender, tone, eyes, hair, hairColour, outfit); }

    public Appearance withSlender(boolean v) { return new Appearance(own, v, tone, eyes, hair, hairColour, outfit); }

    public Appearance withTone(String v) { return new Appearance(own, slender, v, eyes, hair, hairColour, outfit); }

    public Appearance withEyes(String v) { return new Appearance(own, slender, tone, v, hair, hairColour, outfit); }

    public Appearance withHair(String v) { return new Appearance(own, slender, tone, eyes, v, hairColour, outfit); }

    public Appearance withHairColour(String v) { return new Appearance(own, slender, tone, eyes, hair, v, outfit); }

    public Appearance withOutfit(String v) { return new Appearance(own, slender, tone, eyes, hair, hairColour, v); }
}
