package com.cybersicilian.exile.rules.leads;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * One player's leads: which are written in (open, in the order they were written), which are closed, the count on
 * every step (kept for leads not yet open too, so a step done early is already ticked when its lead is written in),
 * the flags learned, and the lead pinned with the ribbon. Plain data; the game side saves it on the player.
 */
public final class LeadProgress {
    private final Set<String> open = new LinkedHashSet<>();
    private final Set<String> closed = new LinkedHashSet<>();
    private final Set<String> chaptersClosed = new LinkedHashSet<>();
    private final Set<String> learned = new LinkedHashSet<>();
    private final Map<String, int[]> counts = new HashMap<>();
    private String pinned;

    public Set<String> open() { return Collections.unmodifiableSet(open); }

    public Set<String> closed() { return Collections.unmodifiableSet(closed); }

    public Set<String> chaptersClosed() { return Collections.unmodifiableSet(chaptersClosed); }

    public Set<String> learned() { return Collections.unmodifiableSet(learned); }

    public boolean isOpen(String lead) { return open.contains(lead); }

    public boolean isClosed(String lead) { return closed.contains(lead); }

    public boolean knows(String flag) { return learned.contains(flag); }

    public String pinned() { return pinned; }

    /** Pins a lead (or unpins with null). Only an open, unclosed lead can be pinned. */
    public boolean pin(String lead) {
        if (lead != null && (!open.contains(lead) || closed.contains(lead))) return false;
        pinned = lead;
        return true;
    }

    /** The count on step {@code i} of a lead (0 when never counted). */
    public int count(String lead, int i) {
        int[] c = counts.get(lead);
        return c == null || i >= c.length ? 0 : c[i];
    }

    /** Sets a step's count; the array grows as needed. */
    public void setCount(String lead, int i, int value) {
        int[] c = counts.get(lead);
        if (c == null || c.length <= i) {
            int[] grown = new int[i + 1];
            if (c != null) System.arraycopy(c, 0, grown, 0, c.length);
            c = grown;
            counts.put(lead, c);
        }
        c[i] = Math.max(0, value);
    }

    /** All counts, by lead (a copy for saving). */
    public Map<String, int[]> counts() {
        Map<String, int[]> out = new HashMap<>();
        counts.forEach((k, v) -> out.put(k, v.clone()));
        return out;
    }

    void markOpen(String lead) { open.add(lead); }

    void markClosed(String lead) {
        closed.add(lead);
        if (lead.equals(pinned)) pinned = null;
    }

    void markChapterClosed(String chapter) { chaptersClosed.add(chapter); }

    public void learn(String flag) { learned.add(flag); }

    // ---- loading (the game side restores saved state through these) ---------------------------------------------

    public void restoreOpen(String lead) { open.add(lead); }

    public void restoreClosed(String lead) { closed.add(lead); }

    public void restoreChapterClosed(String chapter) { chaptersClosed.add(chapter); }

    public void restorePinned(String lead) { pinned = lead; }

    /** Forgets everything (the {@code /exile leads reset} command). */
    public void clear() {
        open.clear();
        closed.clear();
        chaptersClosed.clear();
        learned.clear();
        counts.clear();
        pinned = null;
    }

    /** Forgets one lead: its counts and whether it is open or closed (the {@code /exile leads forget} command). */
    public void forget(String lead) {
        open.remove(lead);
        closed.remove(lead);
        counts.remove(lead);
        if (lead.equals(pinned)) pinned = null;
    }
}
