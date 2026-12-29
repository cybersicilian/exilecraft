package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile.rules.Progress;
import java.util.function.Predicate;

/** Personal rows only. A borrowed pack or a temporary operator override never changes a draft. */
public final class RowOffers implements Predicate<Draft.Card> {
    private final boolean room;

    public RowOffers(Progress progress, int tailoringRows) {
        // The next deal can happen before character effects refresh after the last pick.
        room = Inventory.openRows(tailoringRows + (progress.hasFeat("packrat") ? 1 : 0)) < Inventory.MAIN_ROWS;
    }

    @Override
    public boolean test(Draft.Card card) {
        if (room) return true;
        // Pouches also opens ammo slots and the branch leading to Glider. Only remove row-only rewards.
        return switch (card.kind()) {
            case PERK -> !card.id().equals("tailoring.expedition_kit");
            case FEAT -> !card.id().equals("packrat");
            default -> true;
        };
    }
}
