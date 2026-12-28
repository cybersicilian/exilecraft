package com.cybersicilian.exile.rules.character;

import java.util.HashMap;
import java.util.Map;

/**
 * How a character looks (docs/characters.md, The Look page): the account's own skin, or a look built on the creation
 * sheet from the look kit ({@link com.cybersicilian.exile.rules.look.LookKit}). A built look is a body (broad, or
 * slender with the slim arms), a skin tone and eyes, and one {@link Pick} in each of the kit's slots the player filled
 * (hair, beard, scars, paint, clothes, ...), by slot id. Ids are the kit's. Ian, 1 Dec 2026, by card: a sleeper's built
 * look replaces the account skin on that character for everyone; wearing the own skin is one choice on the page.
 */
public record Appearance(boolean own, boolean slender, String tone, String eyes, Map<String, Pick> picks) {
    /** The account's own skin: players from before characters, and anyone who picks it. */
    public static final Appearance OWN = new Appearance(true, false, "", "", Map.of());
    public static final int MAX_ID = 32;
    /** The most slots a look may fill: a bound on what is saved and sent, above any kit's slot count. */
    public static final int MAX_PICKS = 32;

    /** What fills a slot: a part ("" for none) and its colour ("" for the one the part takes by itself). */
    public record Pick(String part, String colour) {
        public static final Pick NONE = new Pick("", "");

        public Pick {
            part = part == null ? "" : part;
            colour = colour == null ? "" : colour;
        }

        public boolean isNone() { return part.isEmpty(); }

        public Pick withPart(String v) { return new Pick(v, colour); }

        public Pick withColour(String v) { return new Pick(part, v); }
    }

    public Appearance {
        tone = tone == null ? "" : tone;
        eyes = eyes == null ? "" : eyes;
        picks = picks == null ? Map.of() : Map.copyOf(picks);
    }

    /**
     * A look saved before the kit had slots (2 Dec 2026): one hair style, its colour and one outfit. The two styles
     * that were drawn with a beard become the bare style and the full beard.
     */
    public static Appearance beforeSlots(boolean slender, String tone, String eyes, String hair, String hairColour,
                                         String outfit) {
        boolean bearded = hair.equals("cropped_beard") || hair.equals("balding");
        String bare = hair.equals("cropped_beard") ? "cropped" : hair.equals("balding") ? "receding" : hair;
        Appearance a = new Appearance(false, slender, tone, eyes, Map.of()).with("hair", new Pick(bare, hairColour))
                .with("outfit", new Pick(outfit, ""));
        return bearded ? a.with("beard", new Pick("full", "")) : a;
    }

    /** Whether every id is a plain short id, and a built look has the body it is drawn on (a tone and eyes). */
    public boolean wellFormed() {
        if (!validId(tone) || !validId(eyes) || picks.size() > MAX_PICKS) return false;
        for (var e : picks.entrySet()) {
            if (e.getKey().isEmpty() || !validId(e.getKey()) || !validId(e.getValue().part())
                    || !validId(e.getValue().colour())) return false;
        }
        return own || (!tone.isEmpty() && !eyes.isEmpty());
    }

    private static boolean validId(String value) {
        if (value.length() > MAX_ID) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c < 'a' || c > 'z') && (c < '0' || c > '9') && c != '_') return false;
        }
        return true;
    }

    /** What fills a slot, {@link Pick#NONE} when nothing does. */
    public Pick pick(String slot) { return picks.getOrDefault(slot, Pick.NONE); }

    /** The look with a slot filled; a pick with neither part nor colour empties it. */
    public Appearance with(String slot, Pick pick) {
        Map<String, Pick> next = new HashMap<>(picks);
        if (pick.equals(Pick.NONE)) next.remove(slot);
        else next.put(slot, pick);
        return new Appearance(own, slender, tone, eyes, next);
    }

    public Appearance withOwn(boolean v) { return new Appearance(v, slender, tone, eyes, picks); }

    public Appearance withSlender(boolean v) { return new Appearance(own, v, tone, eyes, picks); }

    public Appearance withTone(String v) { return new Appearance(own, slender, v, eyes, picks); }

    public Appearance withEyes(String v) { return new Appearance(own, slender, tone, v, picks); }
}
