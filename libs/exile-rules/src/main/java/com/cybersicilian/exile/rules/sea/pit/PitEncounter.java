package com.cybersicilian.exile.rules.sea.pit;

import java.util.Objects;
import java.util.UUID;

/** Binds a bout to one spawned opponent; stale or unrelated deaths cannot advance it. */
public record PitEncounter(PitBout bout, UUID opponent) {
    public PitEncounter {
        Objects.requireNonNull(bout);
        Objects.requireNonNull(opponent);
    }

    public PitEncounter opponentDefeated(UUID defeated, UUID actor) {
        if (!opponent.equals(defeated)) return this;
        PitBout next = bout.opponentDefeated(actor, bout.round());
        return next == bout ? this : new PitEncounter(next, opponent);
    }

    public PitEncounter abandon() {
        PitBout next = bout.defeat();
        return next == bout ? this : new PitEncounter(next, opponent);
    }
}
