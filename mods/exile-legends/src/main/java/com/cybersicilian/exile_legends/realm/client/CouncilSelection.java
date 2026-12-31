package com.cybersicilian.exile_legends.realm.client;

import com.cybersicilian.exile_legends.realm.CouncilNetwork.Line;
import java.util.List;

/** All navigation stays on server-provided rows. The verb only tells us whether review is available. */
final class CouncilSelection {
    private CouncilSelection() {}

    static int decision(List<Line> lines, int current, int direction) {
        for (int delta = 1; delta <= lines.size(); delta++) {
            int index = Math.floorMod(current + delta * direction, lines.size());
            if (!lines.get(index).verb().isEmpty()) return index;
        }
        return -1;
    }

    static int restore(List<Line> fresh, Line old, int fallback) {
        int previous = -1;
        for (int i = 0; i < fresh.size(); i++) {
            Line candidate = fresh.get(i);
            if (!candidate.title().equals(old.title()) || !candidate.verb().equals(old.verb())) continue;
            if (previous != -1) return fallback;
            previous = i;
        }
        return previous >= 0 ? previous : fallback;
    }

    static boolean canSign(boolean review, boolean waiting, boolean uncertain, boolean offered, int page, int pages) {
        return review && !waiting && !uncertain && offered && pages > 0 && page == pages - 1;
    }
}
