package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.RealmState;

import java.util.List;

/**
 * One season's outcome. The server applies {@code next} only if its ledger is still at {@code baseTurn} and its
 * config hash matches; otherwise it reruns. {@code Apply.fold(state, events).equals(next)} always holds.
 */
public record TurnResult(int baseTurn, long configHash, RealmState next, List<RealmEvent> events) {
    public TurnResult {
        events = List.copyOf(events);
    }
}
