package com.cybersicilian.exile.rules.hints;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The last hints a player met, for the journal at the screen's edge (docs/feedback.md, "The hint journal"). */
public final class RecentHints {
    /** Lines the journal keeps. */
    public static final int MOST = 4;

    private RecentHints() {}

    /**
     * The text keys of the newest {@link #MOST} hints among {@code seen} (ids, oldest first), newest first. A hint no
     * longer in the book is passed over, and two hints that say the same line count once.
     */
    public static List<String> of(Collection<String> seen, HintBook book) {
        List<String> ids = new ArrayList<>(seen);
        Collections.reverse(ids);
        Set<String> out = new LinkedHashSet<>();
        for (String id : ids) {
            Hint h = book.byId(id);
            if (h != null) out.add(h.text());
            if (out.size() == MOST) break;
        }
        return List.copyOf(out);
    }
}
