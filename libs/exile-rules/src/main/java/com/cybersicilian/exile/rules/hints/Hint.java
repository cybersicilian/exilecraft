package com.cybersicilian.exile.rules.hints;

/**
 * One first-steps hint (Exile Core, {@code data/<ns>/exile/hints/*.json}): a line written into the Ledger's Diary the
 * first time its trigger happens to a player, and never again. A hint about a diegetic process (a stump, a bow drill,
 * a world board) is also a {@code tooltip}: that once, it shows on screen beside the crosshair, by the thing.
 *
 * @param id       namespaced id, {@code <file namespace>:<key>}; what the player's seen-set remembers
 * @param trigger  what fires it, such as {@code pickup}, {@code place}, {@code look}, {@code night}, {@code hungry},
 *                 {@code respawn}, or a trigger another mod fires ({@code exile_frontier:wake})
 * @param match    what the trigger's subject must match, or null for any: an id, a glob with {@code *}
 *                 ({@code *:*_crafting_stump}), or a {@code #tag} the game side resolves; several
 *                 alternatives may be joined with {@code |}
 * @param text     the translation key of the line
 * @param delay    ticks to wait after the trigger before showing it
 * @param order    tie-break when several hints fire together (lower first)
 * @param replaces another hint's id this one stands in for (that hint is dropped from the book), or null
 * @param tooltip  whether the line also shows on screen as a tooltip the first time (diegetic processes)
 */
public record Hint(String id, String trigger, String match, String text, int delay, int order, String replaces,
                   boolean tooltip) {
    public Hint {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("hint needs an id");
        if (trigger == null || trigger.isBlank()) throw new IllegalArgumentException("hint " + id + " needs a trigger");
        if (text == null || text.isBlank()) throw new IllegalArgumentException("hint " + id + " needs a text");
        if (delay < 0) throw new IllegalArgumentException("hint " + id + " has a negative delay");
        if (match != null && match.isBlank()) match = null;
        if (replaces != null && replaces.isBlank()) replaces = null;
    }

    /** A hint for the Diary only. */
    public Hint(String id, String trigger, String match, String text, int delay, int order, String replaces) {
        this(id, trigger, match, text, delay, order, replaces, false);
    }

    /**
     * How long a tooltip of {@code words} words stays up while its thing is in view, in milliseconds: about three
     * words a second after a moment to notice it, never under five seconds or over twenty-two.
     */
    public static long readingMillis(int words) {
        return Math.max(5_000L, Math.min(22_000L, 2_500L + 330L * Math.max(0, words)));
    }

    /** The number of words in a line, for {@link #readingMillis}. */
    public static int words(String line) {
        if (line == null) return 0;
        int n = 0;
        boolean in = false;
        for (int i = 0; i < line.length(); i++) {
            boolean letter = !Character.isWhitespace(line.charAt(i));
            if (letter && !in) n++;
            in = letter;
        }
        return n;
    }
}
