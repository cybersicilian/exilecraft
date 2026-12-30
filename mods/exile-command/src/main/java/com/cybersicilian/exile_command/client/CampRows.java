package com.cybersicilian.exile_command.client;

import java.util.ArrayList;
import java.util.List;

/** Keep a single ordered list for the keyboard, hit testing, narration and painting.
 * No paid invitation competes with Settle unless the player can actually pay it. */
enum CampRows {
    ARRIVALS, INVITATION, YARD, WOODLOT, PIT, FIELD, LODGE, CROFT, SHOP, WORKS, GATHERING,
    BUILDERS, CREW, GROWTH, WATCH, PERSON;

    static List<CampRows> choose(boolean empty, boolean pioneer, boolean spaceLeft, boolean canPay) {
        var rows = new ArrayList<CampRows>();
        if (empty || pioneer && spaceLeft) rows.add(ARRIVALS);
        if (!empty && (!pioneer || !spaceLeft) || canPay) rows.add(INVITATION);
        rows.addAll(List.of(YARD, WOODLOT, PIT));
        if (pioneer) rows.add(GATHERING);
        if (empty || pioneer) rows.addAll(List.of(FIELD, LODGE, CROFT, SHOP));
        else rows.addAll(List.of(SHOP, LODGE));
        rows.addAll(List.of(WORKS, BUILDERS));
        if (!empty) rows.addAll(List.of(CREW, GROWTH, WATCH));
        return List.copyOf(rows);
    }
}
