package com.cybersicilian.exile.rules.hints;

/**
 * One first-steps hint (Exile Core, {@code data/<ns>/exile/hints/*.json}): a one-line action-bar text shown the
 * first time its trigger happens to a player, and never again.
 *
 * @param id       namespaced id, {@code <file namespace>:<key>}; what the player's seen-set remembers
 * @param trigger  what fires it, such as {@code pickup}, {@code place}, {@code night}, {@code hungry},
 *                 {@code respawn}, or a trigger another mod fires ({@code exile_frontier:wake})
 * @param match    what the trigger's subject must match, or null for any: an id, a glob with {@code *}
 *                 ({@code *:*_crafting_stump}), or a {@code #tag} the game side resolves; several
 *                 alternatives may be joined with {@code |}
 * @param text     the translation key of the line
 * @param delay    ticks to wait after the trigger before showing it
 * @param order    tie-break when several hints fire together (lower first)
 * @param replaces another hint's id this one stands in for (that hint is dropped from the book), or null
 */
public record Hint(String id, String trigger, String match, String text, int delay, int order, String replaces) {
    public Hint {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("hint needs an id");
        if (trigger == null || trigger.isBlank()) throw new IllegalArgumentException("hint " + id + " needs a trigger");
        if (text == null || text.isBlank()) throw new IllegalArgumentException("hint " + id + " needs a text");
        if (delay < 0) throw new IllegalArgumentException("hint " + id + " has a negative delay");
        if (match != null && match.isBlank()) match = null;
        if (replaces != null && replaces.isBlank()) replaces = null;
    }
}
