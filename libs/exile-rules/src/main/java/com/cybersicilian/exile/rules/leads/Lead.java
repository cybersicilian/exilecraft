package com.cybersicilian.exile.rules.leads;

import java.util.List;

/**
 * One lead: a page of the Ledger's Leads spread, in the player's own voice, with the steps that close it. The
 * book only knows what the player knows, so a lead is written in (opened) when every lead in {@code after} is
 * closed, or earlier when its {@code early} step happens (picking up native copper opens the copper lead). A lead
 * with no {@code after} and no {@code early} is open from the start.
 *
 * <p>What closing a lead gives is never a number (one-mod rule: verbs, not numbers). It opens what comes
 * after it, writes its {@code notes} (first-steps hint ids) into Notes, sets its {@code learn} flags that other
 * systems read to allow a verb ({@code Leads.knows(player, flag)}), gives its rare {@code give} items (a key,
 * a page).
 *
 * @param id      namespaced id, {@code <file namespace>:<key>}
 * @param chapter the chapter id it is written under
 * @param order   its place in the chapter (lower first)
 * @param title   translation key of the heading
 * @param body    translation key of the entry, written when it opens
 * @param closing translation key of the line added when it closes, or null
 * @param steps   what it asks, at least one
 * @param ordered whether the steps must be done in order (only the first open one counts)
 * @param after   leads that must be closed before this one opens
 * @param early   a step that opens it ahead of {@code after}, or null
 * @param notes   hint ids written into Notes when it closes
 * @param learn   flags set when it closes
 * @param give    items given when it closes, {@code id} or {@code id*count}
 */
public record Lead(String id, String chapter, int order, String title, String body, String closing, List<Step> steps,
                   boolean ordered, List<String> after, Step early, List<String> notes, List<String> learn,
                   List<String> give) {
    public Lead {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("lead needs an id");
        if (chapter == null || chapter.isBlank()) throw new IllegalArgumentException("lead " + id + " needs a chapter");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("lead " + id + " needs a title");
        if (steps == null || steps.isEmpty()) throw new IllegalArgumentException("lead " + id + " needs a step");
        steps = List.copyOf(steps);
        after = after == null ? List.of() : List.copyOf(after);
        notes = notes == null ? List.of() : List.copyOf(notes);
        learn = learn == null ? List.of() : List.copyOf(learn);
        give = give == null ? List.of() : List.copyOf(give);
        if (body != null && body.isBlank()) body = null;
        if (closing != null && closing.isBlank()) closing = null;
        if (after.contains(id)) throw new IllegalArgumentException("lead " + id + " waits on itself");
    }

    /** Whether it is open from the start. */
    public boolean root() { return after.isEmpty() && early == null; }
}
