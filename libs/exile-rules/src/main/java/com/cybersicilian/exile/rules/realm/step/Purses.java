package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PeaceMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.HashMap;
import java.util.Map;

/**
 * Each town's purse over one season: its frozen treasury less every draw made on it so far (tithes, loot, tribute).
 * Later draws are priced from what is left, so a season's draws on a town never sum past its starting treasury.
 * Credits are not spendable until the next season: coins only move, and never twice.
 */
public final class Purses {
    private final Map<Integer, Long> drawn = new HashMap<>();

    /** What the town can still pay this season. */
    public long left(TownView t) {
        return Math.max(0, t.treasuryCopper() - drawn.getOrDefault(t.id().v(), 0L));
    }

    /** Records the draw an event makes, if it moves coin out of a town ({@link Ctx#emit} calls it). */
    public void record(RealmEvent e) {
        switch (e) {
            case TitheMoved t -> draw(t.fromTown(), t.copper());
            case SiegeSettled s -> {
                if (s.lootTo().isPresent()) draw(s.town(), s.lootCopper());
            }
            case PeaceMade p -> p.tributeFrom().ifPresent(from -> draw(from, p.tributeCopper()));
            default -> { }
        }
    }

    private void draw(TownId town, long copper) {
        if (copper > 0) drawn.merge(town.v(), copper, Long::sum);
    }
}
